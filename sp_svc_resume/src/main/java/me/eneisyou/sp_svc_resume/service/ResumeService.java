package me.eneisyou.sp_svc_resume.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillCategoryStatDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.sp_svc_resume.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume.entity.ExperienceEntity;
import me.eneisyou.sp_svc_resume.entity.ProfileEntity;
import me.eneisyou.sp_svc_resume.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume.manager.ResumeCacheManager;
import me.eneisyou.sp_svc_resume.mapper.SkillMapper;
import me.eneisyou.sp_svc_resume.mapper.SkillRecord;
import me.eneisyou.sp_svc_resume.mq.ResumeEventPublisher;
import me.eneisyou.sp_svc_resume.repository.ExperienceRepository;
import me.eneisyou.sp_svc_resume.repository.ProfileRepository;
import me.eneisyou.sp_svc_resume.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * 【L1 文件定位】简历与作品集核心业务编排层（Service 层）
 * <p>
 * - 职责：对外编排全站简历聚合查询、个人档案维护、精选项目作品（<b>纯 JPA 独立全套 CRUD</b>）、
 *   技能矩阵（<b>纯 MyBatis 独立全套 CRUD + 动态检索 + 聚合报表</b>）以及缓存失效与 MQ 变更广播。
 * - 上下游引用：
 *   <ul>
 *     <li>调用方：{@link me.eneisyou.sp_svc_resume.controller.ResumeController}；</li>
 *     <li>缓存层：{@link ResumeCacheManager}（独立 Bean，彻底规避 Spring AOP 自调用失效坑）；</li>
 *     <li>JPA 持久层：{@link ProfileRepository} / {@link ExperienceRepository} / {@link ProjectRepository}；</li>
 *     <li>MyBatis 持久层：{@link SkillMapper}（独立接管 {@code t_skill} 全生命周期）；</li>
 *     <li>切面联动：标注 {@link AuditLog} 的方法会被 {@code sp_lib_config/.../AuditAspect} 自动拦截记录耗时。</li>
 *   </ul>
 */
// 【注解】@Service：Spring 业务服务层组件注解（@Component 的语义特化），将本类注册为 IoC 单例 Bean，供 Spring AOP 事务代理与审计切面包裹。
// 【性质】[Spring 分层规范] 承载事务边界、缓存失效与跨持久层编排的核心层。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 编译期构造器注入注解，为全部 `private final` 依赖自动生成全参构造器（配合 Spring 单构造器隐式自动装配，无需 @Autowired）。
// 【原理/为什么推荐构造器注入而非字段 @Autowired？】
//   1) 依赖变为不可变 final，保证对象构造完成即处于合法状态；
//   2) 纯单元测试（如 Mockito）可直接 new Service(...) 传入 Mock 对象，彻底脱离反射；
//   3) 循环依赖在启动阶段即立刻暴露，而非藏到运行期。
// 【性质】[Spring 官方推荐最佳实践]
@RequiredArgsConstructor
public class ResumeService {

    // =========================================================================
    // 【L2 构造器注入依赖区（JPA 仓储 + MyBatis Mapper + 缓存 Manager + MQ 发布器）】
    // =========================================================================

    // --- JPA 持久层依赖（独立负责 Profile / Experience / Project 全套 CRUD）---
    private final ProfileRepository profileRepository;
    private final ExperienceRepository experienceRepository;
    private final ProjectRepository projectRepository;

    // --- MyBatis 持久层依赖（独立负责 Skill 全套 CRUD + 分类聚合统计）---
    private final SkillMapper skillMapper;

    // --- 通用缓存 Manager 与 MQ 广播器 ---
    private final ResumeCacheManager cacheManager;
    private final ResumeEventPublisher eventPublisher;

    // =========================================================================
    // 【L2 首屏聚合读链路（声明式缓存 + 只读事务跨引擎联合装配）】
    // =========================================================================

    /**
     * 【作用】加载首屏简历全量聚合包（先经 {@link ResumeCacheManager} 查缓存，未命中再开启只读事务聚合 JPA + MyBatis 四表数据）。
     * 【联动】缓存层已抽离为独立 Bean，调用 {@code cacheManager.getOrLoadBundle(...)} 100% 走 Spring Cache 代理。
     */
    // 【注解】@AuditLog：自定义操作审计元注解（定义于 ja_lib_common），标注后由 sp_lib_config/.../AuditAspect 环绕记录执行耗时与成功/失败状态。
    // 【原理】声明式 AOP 埋点，将可观测性日志与核心业务逻辑彻底解耦。
    // 【性质】[跨模块联动规范] 需在当前服务引入 `spring-boot-starter-aspectj` 方能生效。
    @AuditLog(module = "resume", action = "加载完整简历聚合数据")
    // 【注解】@Transactional：Spring 声明式事务管理注解，`readOnly = true` 开启只读事务优化模式。
    // 【原理】通知 Hibernate 跳过实体脏检查快照创建（大幅省内存）并将 flush 模式设为 MANUAL，同时允许数据库读写分离路由至只读副本。
    // 【性质】[Spring 事务性能优化规范] 所有纯查询事务方法均应显式加 `readOnly = true`。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        // 跨 Bean 调用独立 ResumeCacheManager：缓存命中直接短路返回；未命中才执行 Lambda 回源查库
        return cacheManager.getOrLoadBundle(() -> {
            // 1) JPA 查询个人档案主表
            ProfileDto profile = getProfile();
            // 2) JPA 查询履历时间线并通过 Stream 方法引用映射为不可变 DTO 列表
            List<ExperienceDto> experiences = experienceRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toExperienceDto).toList();
            // 3) MyBatis 查询技能列表（与 JPA 共享同一数据库连接与只读事务上下文）
            List<SkillDto> skills = skillMapper.findAllOrdered()
                    .stream().map(this::toSkillDto).toList();
            // 4) JPA 查询精选项目作品并转成对外契约 DTO
            List<ProjectDto> projects = projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toProjectDto).toList();
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【L2 模块 A：个人档案与精选项目作品 —— 纯 Spring Data JPA 全套 CRUD 流程】
    // =========================================================================

    // 【注解】@Transactional：开启只读事务查询首条个人档案记录，避免不必要的脏检查开销
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        // 若尚未初始化种子档案，抛出结构化 404 BusinessException 交由 GlobalExceptionHandler 转统一 JSON
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        return toProfileDto(entity);
    }

    // 【注解】@AuditLog：记录个人档案更新操作耗时与审计状态（module="resume"）
    @AuditLog(module = "resume", action = "更新个人档案")
    // 【注解】@Transactional：写事务注解，`rollbackFor = Exception.class` 将默认仅对 RuntimeException/Error 回滚扩展至全部受检异常，确保落库原子性。
    // 【性质】[企业级事务安全规范]
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(UpsertProfileRequest req) {
        // Upsert 语义：存在档案则就地更新受管实体，首次写入则新建实体
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc().orElseGet(ProfileEntity::new);
        // 批量映射不可变入参 DTO 字段到受管 JPA 实体
        entity.setFullName(req.fullName());
        entity.setHeadline(req.headline());
        entity.setBio(req.bio());
        entity.setLocation(req.location());
        entity.setEmail(req.email());
        entity.setGithubUrl(req.githubUrl());
        entity.setAvatarModelUrl(req.avatarModelUrl());
        entity.setOpenToWork(req.openToWork());
        entity.setUpdatedAt(Instant.now());

        // 持久化到数据库（新记录触发 INSERT，已有记录触发 UPDATE）
        ProfileEntity saved = profileRepository.save(entity);
        // Cache-Aside：先写库成功，再失效整包缓存，最后通知下游 AI 分身同步刷新
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("profile_updated:" + saved.getId());
        return toProfileDto(saved);
    }

    // 【注解】@Transactional：开启只读事务查询全部精选项目作品
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        // Stream 流水线：将 JPA 实体列表逐条映射为不可变对外 ProjectDto
        return projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                .stream().map(this::toProjectDto).toList();
    }

    // 【注解】@AuditLog：审计按 slug 查询项目详情操作
    @AuditLog(module = "resume", action = "查询单个项目详情")
    // 【注解】@Transactional：开启只读事务按唯一标识检索项目
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(String slug) {
        ProjectEntity entity = projectRepository.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        return toProjectDto(entity);
    }

    /**
     * 【作用】JPA 完整新增流程：先做唯一约束业务预检 -> 构造 Entity -> {@code save()} 持久化并回填主键 -> 清缓存广播事件。
     */
    // 【注解】@AuditLog：审计 JPA 新增项目作品操作
    @AuditLog(module = "resume", action = "新增项目作品（JPA）")
    // 【注解】@Transactional：开启读写事务（全异常回滚），保护项目新增原子性
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(UpsertProjectRequest req) {
        // 业务层唯一性前置检查：先走轻量 existsBySlug 给出友好 400 提示，数据库 UNIQUE 索引作为并发兜底防线
        if (projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        ProjectEntity entity = new ProjectEntity();
        applyProjectFields(entity, req);
        // JPA save 返回已绑定自增 id 与初始 version=0 的受管实例
        ProjectEntity saved = projectRepository.save(entity);
        // 驱动 Cache-Aside 缓存失效 + MQ 异步通知下游刷新
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_created:" + saved.getSlug());
        return toProjectDto(saved);
    }

    /**
     * 【作用】JPA 完整删除流程：先校验存在性（避免静默返回 200 误导调用方） -> 删除 -> 清缓存广播事件。
     */
    // 【注解】@AuditLog：审计 JPA 删除项目作品操作
    @AuditLog(module = "resume", action = "删除项目作品（JPA）")
    // 【注解】@Transactional：开启读写事务（全异常回滚），保护项目删除原子性
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long id) {
        if (!projectRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        projectRepository.deleteById(id);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【L2 模块 B：技能矩阵与分类统计 —— 纯 MyBatis 4.0.1 独立全套 CRUD 流程（教学对照）】
    // =========================================================================

    /**
     * 【作用】MyBatis 动态条件检索：当 {@code category} 与 {@code minProficiency} 均为空时返回全部有序技能，
     *         任一条件非空时由 {@link SkillMapper#searchByCondition} 的 {@code <where>/<if>} 动态拼接 SQL。
     */
    // 【注解】@Transactional：开启只读事务执行 MyBatis 动态 SQL 条件筛选
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(String category, Integer minProficiency) {
        return skillMapper.searchByCondition(category, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    // 【注解】@Transactional：开启只读事务通过 MyBatis 查询单条技能
    @Transactional(readOnly = true)
    public SkillDto getSkillById(Long id) {
        SkillRecord record = skillMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        return toSkillDto(record);
    }

    /**
     * 【作用】MyBatis 完整新增流程：构造可变 POJO -> {@code skillMapper.insert(record)} 执行原生 INSERT 并自动回填自增 ID -> 失效缓存。
     * 【教学对照】对比上方 {@link #createProject}（JPA {@code save} 返回新对象），MyBatis 是原地修改入参 {@code record.getId()}！
     */
    // 【注解】@AuditLog：审计 MyBatis 新增技能条目操作
    @AuditLog(module = "resume", action = "新增技能条目（MyBatis）")
    // 【注解】@Transactional：开启读写事务（全异常回滚），MyBatis 与 JPA 共用 Spring 同一事务管理器
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(UpsertSkillRequest req) {
        // 使用 Lombok @Builder 构造可变 MyBatis POJO，等待 DB 自增主键回填
        SkillRecord record = SkillRecord.builder()
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        skillMapper.insert(record); // 执行后 record.getId() 已被数据库自增主键自动填充
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_created:" + record.getId());
        return toSkillDto(record);
    }

    /**
     * 【作用】MyBatis 完整更新流程：直接定向执行动态 {@code UPDATE ... WHERE id = #{id}}，通过返回值（影响行数 == 0）判定记录是否存在。
     * 【教学对照】相比 JPA 的「先 SELECT 再 UPDATE」，MyBatis 少一次数据库往返查询！
     */
    // 【注解】@AuditLog：审计 MyBatis 动态更新技能条目操作
    @AuditLog(module = "resume", action = "更新技能条目（MyBatis）")
    // 【注解】@Transactional：开启读写事务（全异常回滚），确保更新与缓存/事件一致性
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(Long id, UpsertSkillRequest req) {
        SkillRecord record = SkillRecord.builder()
                .id(id)
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 受影响行数 == 0 说明主键不存在，直接抛 404 省去前置 SELECT
        int affectedRows = skillMapper.updateDynamic(record);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_updated:" + id);
        return toSkillDto(record);
    }

    /**
     * 【作用】MyBatis 完整删除流程：单条 {@code DELETE} 配合受影响行数检查，不存在则抛 404。
     */
    // 【注解】@AuditLog：审计 MyBatis 删除技能条目操作
    @AuditLog(module = "resume", action = "删除技能条目（MyBatis）")
    // 【注解】@Transactional：开启读写事务（全异常回滚）保护删除操作
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(Long id) {
        int affectedRows = skillMapper.deleteById(id);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_deleted:" + id);
    }

    /**
     * 【作用】跨持久化引擎联合报表：汇总 MyBatis {@code GROUP BY} 技能分类统计 + JPA 项目计数。
     * 【联动】对外暴露为 {@code GET /api/v1/resume/analytics}，供前端技能矩阵与管理后台看板消费。
     */
    // 【注解】@AuditLog：审计跨持久化引擎聚合分析报表查询
    @AuditLog(module = "resume", action = "查询简历聚合分析统计")
    // 【注解】@Transactional：开启只读事务，使 MyBatis 统计与 JPA 计数在同一事务视图下保持快照一致
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        // 1) MyBatis 原生 SQL 统计技能总数与按分类 GROUP BY 聚合明细
        long totalSkills = skillMapper.countAll();
        List<SkillCategoryStatDto> categoryStats = skillMapper.aggregateByCategory();
        // 2) Spring Data JPA 统计项目总数与精选高亮项目数
        long totalProjects = projectRepository.count();
        long highlightedProjects = projectRepository.countByHighlightTrue();
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【L2 内部 DTO 转换与文本拆装辅助区（严格隔离持久化模型与对外契约）】
    // =========================================================================

    /** 【作用】将新增项目入参 DTO 复制到 JPA 实体（同时把 techStack 数组序列化为逗号分隔 CSV） */
    private void applyProjectFields(ProjectEntity entity, UpsertProjectRequest req) {
        entity.setSlug(req.slug());
        entity.setTitle(req.title());
        entity.setSubtitle(req.subtitle());
        entity.setCategory(req.category());
        entity.setSummary(req.summary());
        entity.setContent(req.content());
        entity.setCoverUrl(req.coverUrl());
        // 空安全转换：null 列表存空串，非空列表按逗号拼接写入 tech_stack_csv 列
        entity.setTechStackCsv(req.techStack() == null ? "" : String.join(",", req.techStack()));
        entity.setRepoUrl(req.repoUrl());
        entity.setDemoUrl(req.demoUrl());
        entity.setHighlight(req.highlight());
        entity.setDisplayOrder(req.displayOrder());
    }

    /** 【作用】JPA ProfileEntity -> 不可变跨端契约 ProfileDto */
    private ProfileDto toProfileDto(ProfileEntity e) {
        return new ProfileDto(
                e.getId(), e.getFullName(), e.getHeadline(), e.getBio(),
                e.getLocation(), e.getEmail(), e.getGithubUrl(), e.getAvatarModelUrl(), e.isOpenToWork()
        );
    }

    /** 【作用】JPA ExperienceEntity -> 不可变 ExperienceDto（将 `|` 分隔高亮文本还原为字符串列表） */
    private ExperienceDto toExperienceDto(ExperienceEntity e) {
        // 正则中 `|` 是逻辑或元字符，因此必须双重转义为 `"\\|"` 按字面竖线拆分
        List<String> highlights = splitByDelimiter(e.getHighlightsCsv(), "\\|");
        return new ExperienceDto(
                e.getId(), e.getPeriod(), e.getOrganization(), e.getRole(),
                e.getIcon(), highlights, e.getCameraPreset(), e.getDisplayOrder()
        );
    }

    /** 【作用】MyBatis SkillRecord POJO -> 不可变跨端契约 SkillDto */
    private SkillDto toSkillDto(SkillRecord r) {
        return new SkillDto(r.getId(), r.getCategory(), r.getName(), r.getProficiency(), r.getSummary(), r.getDisplayOrder());
    }

    /** 【作用】JPA ProjectEntity -> 不可变 ProjectDto（将逗号分隔技术栈 CSV 还原为标签数组） */
    private ProjectDto toProjectDto(ProjectEntity e) {
        List<String> techStack = splitByDelimiter(e.getTechStackCsv(), ",");
        return new ProjectDto(
                e.getId(), e.getSlug(), e.getTitle(), e.getSubtitle(), e.getCategory(),
                e.getSummary(), e.getContent(), e.getCoverUrl(), techStack,
                e.getRepoUrl(), e.getDemoUrl(), e.isHighlight(), e.getDisplayOrder()
        );
    }

    /** 【作用】通用分隔文本拆分工具：安全处理 null/空白串，并用 Stream 裁剪前后空格及过滤空片段 */
    private List<String> splitByDelimiter(String raw, String regex) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        // Stream 流水线：按正则拆分 -> 去除首尾空白 -> 剔除连续分隔符产生的空项 -> 收集为不可变 List（Java 16+ toList()）
        return Arrays.stream(raw.split(regex))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
