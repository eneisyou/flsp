package me.eneisyou.sp_svc_resume_jpa.service;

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
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_jpa.entity.ExperienceEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.ProfileEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.SkillEntity;
import me.eneisyou.sp_svc_resume_jpa.manager.ResumeCacheManager;
import me.eneisyou.sp_svc_resume_jpa.mq.ResumeEventPublisher;
import me.eneisyou.sp_svc_resume_jpa.repository.ExperienceRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.ProfileRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.ProjectRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.SkillRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * 【L1 文件定位】纯 Spring Data JPA 版简历与作品集核心业务编排层（Service 层）
 * <p>
 * - 核心职责：统一编排简历聚合查询、个人档案维护、精选项目作品全套增删改查（含 {@code @Version} 乐观锁保护）、
 *   技能矩阵全套增删改查（含 JPQL 动态筛选与分类聚合统计）、旁路缓存失效以及 RabbitMQ 事件广播。
 * - 控制变量对照说明：
 *   本类 100% 依赖 4 个 Spring Data JPA 仓储（{@link ProfileRepository}、{@link ExperienceRepository}、
 *   {@link ProjectRepository}、{@link SkillRepository}），与 {@code sp_svc_resume_mybatis} 中的 {@code ResumeMybatisService}
 *   保持完全一致的业务规则、事务边界与对外返回数据，便于逐行对比 JPA 脏检查/自动乐观锁与 MyBatis 显式 SQL/手写 CAS 的异同。
 * - 上下游引用：上游由 {@link me.eneisyou.sp_svc_resume_jpa.controller.ResumeController} 调用；
 *   标注 {@link AuditLog} 的核心方法会自动被 {@code sp_lib_config} 的 {@code AuditAspect} 拦截记录耗时日志。
 */
// 【注解】@Service：将本类注册为 Spring 容器管理的业务逻辑层单例组件，使容器能够为本类自动生成声明式事务代理和 @AuditLog 审计日志代理。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 编译期自动为下方全部 private final 依赖字段生成全参构造器，配合 Spring 单构造器自动装配机制，免去字段级 @Autowired 并保证所有依赖不可变。
@RequiredArgsConstructor
public class ResumeJpaService {

    // 乐观锁版本冲突对应的标准 HTTP 409 状态码，用于在跨请求更新项目时明确告知客户端数据已被他人修改
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【L2 构造器注入依赖区（4 个纯 JPA 仓储 + 缓存管理器 + 事件发布器）】
    // =========================================================================

    private final ProfileRepository profileRepository;
    private final ExperienceRepository experienceRepository;
    private final ProjectRepository projectRepository;
    private final SkillRepository skillRepository;
    private final ResumeCacheManager cacheManager;
    private final ResumeEventPublisher eventPublisher;

    // =========================================================================
    // 【L2 首屏聚合查询链路（先查声明式缓存，未命中再开启只读事务查四张 JPA 表）】
    // =========================================================================

    /**
     * 【作用】一次性组装首屏展示所需的完整简历数据包（个人档案、履历时间线、技能矩阵与精选项目）；
     *         通过调用独立组件 {@link ResumeCacheManager#getOrLoadBundle} 确保缓存代理 100% 生效。
     */
    // 【注解】@AuditLog：来自 ja_lib_common 的自定义操作审计注解，调用本方法时会被 sp_lib_config 的审计切面自动拦截，记录所属模块、操作名称、执行耗时和成功与否。
    @AuditLog(module = "resume-jpa", action = "加载完整简历聚合数据")
    // 【注解】@Transactional：声明本方法运行在只读数据库事务中（readOnly = true），通知 Hibernate 跳过实体变更快照创建从而省内存、提速度，并允许数据库把只读流量分流到只读节点。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        // 先经独立缓存管理器查 resumeBundle::default；缓存未命中时才执行 Lambda 查库组装并自动写入缓存
        return cacheManager.getOrLoadBundle(() -> {
            // 第一步：查询个人名片主表，未初始化时给出结构化 404 提示
            ProfileDto profile = getProfile();
            // 第二步：查询按展示权重升序排列的履历时间线，并逐条转换成不可变对外契约 DTO
            List<ExperienceDto> experiences = experienceRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toExperienceDto).toList();
            // 第三步：查询按展示权重升序排列的全部技能条目（纯 JPA 仓储查询）
            List<SkillDto> skills = skillRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toSkillDto).toList();
            // 第四步：查询按展示权重升序排列的精选项目列表，把技术栈 CSV 还原为字符串数组
            List<ProjectDto> projects = projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toProjectDto).toList();
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【L2 个人档案读写操作（纯 Spring Data JPA 托管实体脏检查模式）】
    // =========================================================================

    // 【注解】@Transactional：开启只读事务查询首条个人档案记录，省去 Hibernate 为只读对象保存脏检查副本的额外开销。
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        return toProfileDto(entity);
    }

    // 【注解】@AuditLog：记录个人档案修改操作的审计日志与耗时信息，便于后台操作留痕排查。
    @AuditLog(module = "resume-jpa", action = "更新个人档案")
    // 【注解】@Transactional：开启读写数据库事务，并将 rollbackFor 扩大到所有 Exception，确保写库过程无论遇到运行时异常还是受检异常都能完整回滚。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(UpsertProfileRequest req) {
        // 查到已有档案就地修改字段，如果表里还没有任何记录则新建一个 ProfileEntity 插入
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc().orElseGet(ProfileEntity::new);
        entity.setFullName(req.fullName());
        entity.setHeadline(req.headline());
        entity.setBio(req.bio());
        entity.setLocation(req.location());
        entity.setEmail(req.email());
        entity.setGithubUrl(req.githubUrl());
        entity.setAvatarModelUrl(req.avatarModelUrl());
        entity.setOpenToWork(req.openToWork());
        entity.setUpdatedAt(Instant.now());

        // 交由 JPA 持久化：首次写入会发 INSERT 并回填主键，已有记录则通过脏检查发 UPDATE
        ProfileEntity saved = profileRepository.save(entity);
        // 遵循 Cache-Aside 策略：先确保数据库写入成功，再清除旧的简历整包缓存，最后异步广播通知下游刷新
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("profile_updated:" + saved.getId());
        return toProfileDto(saved);
    }

    // =========================================================================
    // 【L2 精选项目作品全套 CRUD（含 JPA @Version 自动乐观锁防并发覆盖）】
    // =========================================================================

    // 【注解】@Transactional：开启只读事务有序读取全部精选项目列表，降低连接占用与内存快照开销。
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        return projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                .stream().map(this::toProjectDto).toList();
    }

    // 【注解】@AuditLog：审计按唯一标识 slug 查询单个项目详情的调用行为。
    @AuditLog(module = "resume-jpa", action = "查询单个项目详情")
    // 【注解】@Transactional：开启只读事务按唯一标识检索单条项目记录。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(String slug) {
        ProjectEntity entity = projectRepository.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        return toProjectDto(entity);
    }

    // 【注解】@AuditLog：审计通过 JPA 新增精选项目作品的写操作并统计方法执行耗时。
    @AuditLog(module = "resume-jpa", action = "新增项目作品（JPA）")
    // 【注解】@Transactional：开启全异常回滚的读写事务，确保项目保存与唯一约束校验处于同一事务边界。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(UpsertProjectRequest req) {
        // 先做轻量存在性预检，提前给出清晰的 400 中文提示，数据库层面的 UNIQUE 约束再作为高并发兜底防线
        if (projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        ProjectEntity entity = new ProjectEntity();
        applyProjectFields(entity, req);
        // 保存后 JPA 返回带有数据库自增主键 id 与初始乐观锁版本号 version=0 的受管实体
        ProjectEntity saved = projectRepository.save(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_created:" + saved.getSlug());
        return toProjectDto(saved);
    }

    /**
     * 【作用】更新指定项目作品，并与 {@code ProjectEntity} 上的 JPA {@code @Version} 乐观锁配合防止多端并发静默覆盖。
     * 【控制变量对照】当调用方传入 {@code expectedVersion}（例如编辑页面最初读到的版本号）时，先核对当前数据库版本号是否一致；
     *                 若不一致说明期间已被其他人抢先修改，立刻抛出 409 冲突异常阻止覆盖；校验通过后调用 {@code saveAndFlush}
     *                 立即刷盘，触发 Hibernate 生成带 {@code version = version + 1 WHERE id = ? AND version = ?} 的自动乐观锁更新语句！
     */
    // 【注解】@AuditLog：记录更新精选项目及乐观锁校验的操作耗时与结果状态。
    @AuditLog(module = "resume-jpa", action = "更新项目作品（JPA @Version 乐观锁）")
    // 【注解】@Transactional：开启全异常回滚读写事务，保证乐观锁版本比对与实体刷盘在同一事务内原子执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(Long id, UpsertProjectRequest req, Long expectedVersion) {
        ProjectEntity entity = projectRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 如果修改了 slug 且新 slug 已被其他项目占用，提前返回清晰的 400 冲突提示
        if (!entity.getSlug().equals(req.slug()) && projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 若调用方显式携带了期望版本号且与当前数据库版本不一致，直接抛出 409 乐观锁冲突异常提醒刷新重试
        if (expectedVersion != null && !expectedVersion.equals(entity.getVersion())) {
            throw new BusinessException(
                    HTTP_CONFLICT_CODE,
                    "项目已被其他请求并发修改，乐观锁版本冲突 id=" + id
                            + ", expectedVersion=" + expectedVersion
                            + ", actualVersion=" + entity.getVersion()
            );
        }

        applyProjectFields(entity, req);
        // 调用 saveAndFlush 强制立即发出 UPDATE 语句，由 Hibernate @Version 自动把数据库 version 加 1 并防并发覆盖
        ProjectEntity saved = projectRepository.saveAndFlush(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_updated:" + saved.getSlug());
        return toProjectDto(saved);
    }

    // 【注解】@AuditLog：记录按主键删除项目作品的操作模块、动作名称、执行耗时和成功状态，供管理后台审计追踪。
    @AuditLog(module = "resume-jpa", action = "删除项目作品（JPA）")
    // 【注解】@Transactional：开启全异常回滚读写事务，保护存在性检查与删除动作的原子性。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long id) {
        // 先检查记录是否存在，避免直接调用 deleteById 对不存在的主键静默返回成功误导前端
        if (!projectRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        projectRepository.deleteById(id);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【L2 技能矩阵全套 CRUD 与 JPQL 分组聚合报表（纯 Spring Data JPA 实现）】
    // =========================================================================

    // 【注解】@Transactional：开启只读事务执行 JPQL 可选多条件动态筛选查询。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(String category, Integer minProficiency) {
        // 将空白字符串统一规整为 null，让 SkillRepository#searchByCondition 中的 (:category IS NULL OR ...) 逻辑清晰一致
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        return skillRepository.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    // 【注解】@Transactional：开启只读数据库事务按主键读取单条技能记录，通知 Hibernate 跳过变更快照创建以降低内存开销。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(Long id) {
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：记录通过纯 JPA 新增技能条目的审计日志与执行耗时。
    @AuditLog(module = "resume-jpa", action = "新增技能条目（JPA）")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保技能入库后才触发缓存失效。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(UpsertSkillRequest req) {
        SkillEntity entity = new SkillEntity();
        applySkillFields(entity, req);
        // JPA save 执行 INSERT 并返回带有数据库自增主键的受管实例（对比 MyBatis 原地回填入参对象）
        SkillEntity saved = skillRepository.save(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_created:" + saved.getId());
        return toSkillDto(saved);
    }

    // 【注解】@AuditLog：记录通过 JPA 脏检查更新技能条目的操作耗时与审计状态，便于排查技能矩阵编辑历史。
    @AuditLog(module = "resume-jpa", action = "更新技能条目（JPA）")
    // 【注解】@Transactional：开启全异常回滚读写事务，让 Hibernate 在事务提交前自动对比实体改动并发出 UPDATE。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(Long id, UpsertSkillRequest req) {
        // JPA 标准更新范式：先按主键查出受管实体（查不到直接抛 404），再修改字段交由脏检查落库
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        applySkillFields(entity, req);
        SkillEntity saved = skillRepository.save(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_updated:" + saved.getId());
        return toSkillDto(saved);
    }

    // 【注解】@AuditLog：记录按主键删除技能条目的审计日志、执行耗时与结果状态，确保删除操作全程留痕可追踪。
    @AuditLog(module = "resume-jpa", action = "删除技能条目（JPA）")
    // 【注解】@Transactional：开启全异常回滚读写事务保护技能删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(Long id) {
        if (!skillRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        skillRepository.deleteById(id);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_deleted:" + id);
    }

    /**
     * 【作用】纯 Spring Data JPA 聚合分析报表：通过 {@link SkillRepository#aggregateByCategory} 的 JPQL {@code GROUP BY}
     *         计算每个技能分类的数量、平均熟练度（统一四舍五入保留 1 位小数）与最高熟练度，再汇总项目总数与精选项目数。
     * 【控制变量对照】输出 JSON 字段与精度和 {@code sp_svc_resume_mybatis} 完全一致，确保前端看板无感切换后端实现。
     */
    // 【注解】@AuditLog：审计简历聚合分析报表的查询操作与执行耗时，帮助监控 JPQL 分组统计接口的性能表现。
    @AuditLog(module = "resume-jpa", action = "查询简历聚合分析统计（JPA JPQL）")
    // 【注解】@Transactional：开启只读事务，确保技能统计、分类聚合与项目计数在同一事务读视图下保持口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        long totalSkills = skillRepository.count();
        // 将 Spring Data 接口投影逐条映射为对外不可变 SkillCategoryStatDto，并对平均熟练度统一保留 1 位小数
        List<SkillCategoryStatDto> categoryStats = skillRepository.aggregateByCategory()
                .stream()
                .map(stat -> new SkillCategoryStatDto(
                        stat.getCategory(),
                        stat.getSkillCount(),
                        roundToOneDecimal(stat.getAvgProficiency()),
                        stat.getMaxProficiency()
                ))
                .toList();
        long totalProjects = projectRepository.count();
        long highlightedProjects = projectRepository.countByHighlightTrue();
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【L2 内部字段拷贝、文本拆装与 DTO 转换辅助区（彻底隔离内部实体与对外契约）】
    // =========================================================================

    private void applyProjectFields(ProjectEntity entity, UpsertProjectRequest req) {
        entity.setSlug(req.slug());
        entity.setTitle(req.title());
        entity.setSubtitle(req.subtitle());
        entity.setCategory(req.category());
        entity.setSummary(req.summary());
        entity.setContent(req.content());
        entity.setCoverUrl(req.coverUrl());
        // 空安全转换：当客户端未传技术栈数组时写入空字符串，非空时用逗号拼接存入 tech_stack_csv 列
        entity.setTechStackCsv(req.techStack() == null ? "" : String.join(",", req.techStack()));
        entity.setRepoUrl(req.repoUrl());
        entity.setDemoUrl(req.demoUrl());
        entity.setHighlight(req.highlight());
        entity.setDisplayOrder(req.displayOrder());
    }

    private void applySkillFields(SkillEntity entity, UpsertSkillRequest req) {
        entity.setCategory(req.category());
        entity.setName(req.name());
        entity.setProficiency(req.proficiency());
        entity.setSummary(req.summary());
        entity.setDisplayOrder(req.displayOrder());
    }

    private ProfileDto toProfileDto(ProfileEntity e) {
        return new ProfileDto(
                e.getId(), e.getFullName(), e.getHeadline(), e.getBio(),
                e.getLocation(), e.getEmail(), e.getGithubUrl(), e.getAvatarModelUrl(), e.isOpenToWork()
        );
    }

    private ExperienceDto toExperienceDto(ExperienceEntity e) {
        // 正则表达式里竖线符号代表“或者”，因此必须写成双反斜杠 "\\|" 才能按字面竖线拆分每条履历亮点
        List<String> highlights = splitByDelimiter(e.getHighlightsCsv(), "\\|");
        return new ExperienceDto(
                e.getId(), e.getPeriod(), e.getOrganization(), e.getRole(),
                e.getIcon(), highlights, e.getCameraPreset(), e.getDisplayOrder()
        );
    }

    private SkillDto toSkillDto(SkillEntity e) {
        return new SkillDto(e.getId(), e.getCategory(), e.getName(), e.getProficiency(), e.getSummary(), e.getDisplayOrder());
    }

    private ProjectDto toProjectDto(ProjectEntity e) {
        List<String> techStack = splitByDelimiter(e.getTechStackCsv(), ",");
        return new ProjectDto(
                e.getId(), e.getSlug(), e.getTitle(), e.getSubtitle(), e.getCategory(),
                e.getSummary(), e.getContent(), e.getCoverUrl(), techStack,
                e.getRepoUrl(), e.getDemoUrl(), e.isHighlight(), e.getDisplayOrder()
        );
    }

    private List<String> splitByDelimiter(String raw, String regex) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(regex))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private double roundToOneDecimal(Double value) {
        if (value == null) {
            return 0.0;
        }
        return Math.round(value * 10.0) / 10.0;
    }
}
