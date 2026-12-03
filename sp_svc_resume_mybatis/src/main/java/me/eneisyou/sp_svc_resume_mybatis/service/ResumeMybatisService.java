package me.eneisyou.sp_svc_resume_mybatis.service;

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
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_mybatis.entity.ExperienceEntity;
import me.eneisyou.sp_svc_resume_mybatis.entity.ProfileEntity;
import me.eneisyou.sp_svc_resume_mybatis.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume_mybatis.entity.SkillEntity;
import me.eneisyou.sp_svc_resume_mybatis.manager.ResumeCacheManager;
import me.eneisyou.sp_svc_resume_mybatis.mapper.ExperienceMapper;
import me.eneisyou.sp_svc_resume_mybatis.mapper.ProfileMapper;
import me.eneisyou.sp_svc_resume_mybatis.mapper.ProjectMapper;
import me.eneisyou.sp_svc_resume_mybatis.mapper.SkillMapper;
import me.eneisyou.sp_svc_resume_mybatis.mq.ResumeEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】纯 MyBatis 4.0.1 版简历与作品集核心业务编排层（Service 层）
 * <p>
 * - 核心职责：与 {@code sp_svc_resume_jpa} 的 {@code ResumeJpaService} 保持 100% 相同的业务规则、缓存失效时机、事件广播与返回契约，
 *   但底层 100% 使用 4 个 MyBatis {@code @Mapper} 接口（{@link ProfileMapper}、{@link ExperienceMapper}、{@link ProjectMapper}、{@link SkillMapper}）
 *   执行显式 SQL，彻底不依赖任何 JPA 或 Hibernate 机制。
 * - 核心对照亮点：
 *   1) 新增写入时 MyBatis 会把数据库自增主键原地写回到入参 POJO 的 {@code id} 属性里，而 JPA 是返回一个新的受管实例；
 *   2) 更新和删除技能时 MyBatis 直接发一条定向 SQL 并根据受影响行数是否等于 0 决定是否抛 404，比 JPA 少一次前置查询；
 *   3) 更新精选项目时调用 {@link ProjectMapper#updateWithOptimisticLock} 执行手写 CAS SQL（{@code WHERE id = #{id} AND version = #{version}}），
 *      如果影响行数为 0 就抛出 409 乐观锁冲突异常，与 JPA 的 {@code @Version} 自动乐观锁形成硬核 1:1 教学对照！
 * - 上下游引用：由 {@link me.eneisyou.sp_svc_resume_mybatis.controller.ResumeController} 调用；标注 {@link AuditLog} 的方法由 {@code sp_lib_config} 审计切面记录耗时。
 */
// 【注解】@Service：将本类注册为 Spring 容器管理的业务逻辑层单例组件，使容器能够为本类自动启用 JDBC 声明式事务与 @AuditLog 审计日志拦截。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 编译期自动为下方全部 private final 字段生成全参构造器，配合 Spring 单构造器自动装配机制实现不可变依赖注入。
@RequiredArgsConstructor
public class ResumeMybatisService {

    // 乐观锁版本冲突对应的标准 HTTP 409 状态码（当手写 CAS SQL 影响行数为 0 时抛出，提醒调用方刷新最新版本号后重试）
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【L2 构造器注入依赖区（4 个纯 MyBatis Mapper + 缓存管理器 + 事件发布器）】
    // =========================================================================

    private final ProfileMapper profileMapper;
    private final ExperienceMapper experienceMapper;
    private final ProjectMapper projectMapper;
    private final SkillMapper skillMapper;
    private final ResumeCacheManager cacheManager;
    private final ResumeEventPublisher eventPublisher;

    // =========================================================================
    // 【L2 首屏聚合查询链路（经独立缓存管理器读取，未命中时查四张表）】
    // =========================================================================

    /**
     * 【作用】加载首屏所需的完整简历聚合包（档案、履历、技能与项目），优先命中声明式缓存，未命中时再通过四个 Mapper 查库组装。
     */
    // 【注解】@AuditLog：来自 ja_lib_common 的操作审计注解，进入本方法时由 sp_lib_config 的审计切面自动记录模块名、操作名与耗时。
    @AuditLog(module = "resume-mybatis", action = "加载完整简历聚合数据")
    // 【注解】@Transactional：开启只读 JDBC 事务（readOnly = true），通知数据库驱动与连接池本次聚合读取不会修改数据，保证四张表读取一致且开销最低。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        return cacheManager.getOrLoadBundle(() -> {
            ProfileDto profile = getProfile();
            List<ExperienceDto> experiences = experienceMapper.findAllOrdered()
                    .stream().map(this::toExperienceDto).toList();
            List<SkillDto> skills = skillMapper.findAllOrdered()
                    .stream().map(this::toSkillDto).toList();
            List<ProjectDto> projects = projectMapper.findAllOrdered()
                    .stream().map(this::toProjectDto).toList();
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【L2 个人档案读写操作（纯 MyBatis 显式 INSERT / UPDATE 路由）】
    // =========================================================================

    // 【注解】@Transactional：开启只读 JDBC 事务查询首条个人档案记录。
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        ProfileEntity entity = profileMapper.findFirstOrdered()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        return toProfileDto(entity);
    }

    // 【注解】@AuditLog：记录个人档案更新操作的所属模块、动作说明、执行耗时和成功状态，方便后续运维审计追踪。
    @AuditLog(module = "resume-mybatis", action = "更新个人档案")
    // 【注解】@Transactional：开启全异常回滚的读写 JDBC 事务，保证档案写入的原子性。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(UpsertProfileRequest req) {
        Optional<ProfileEntity> existing = profileMapper.findFirstOrdered();
        ProfileEntity entity = ProfileEntity.builder()
                .id(existing.map(ProfileEntity::getId).orElse(null))
                .fullName(req.fullName())
                .headline(req.headline())
                .bio(req.bio())
                .location(req.location())
                .email(req.email())
                .githubUrl(req.githubUrl())
                .avatarModelUrl(req.avatarModelUrl())
                .openToWork(req.openToWork())
                .updatedAt(Instant.now())
                .build();

        // 与 JPA 自动判定新增或更新不同，MyBatis 需要显式分支：空表走 INSERT 回填主键，已有记录走定向 UPDATE
        if (entity.getId() == null) {
            profileMapper.insert(entity);
        } else {
            profileMapper.updateById(entity);
        }

        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("profile_updated:" + entity.getId());
        return toProfileDto(entity);
    }

    // =========================================================================
    // 【L2 精选项目作品全套 CRUD（含手写 CAS SQL 乐观锁对照实现）】
    // =========================================================================

    // 【注解】@Transactional：开启只读 JDBC 事务有序读取全部精选项目列表。
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        return projectMapper.findAllOrdered()
                .stream().map(this::toProjectDto).toList();
    }

    // 【注解】@AuditLog：审计按唯一标识 slug 查询单个项目详情的调用。
    @AuditLog(module = "resume-mybatis", action = "查询单个项目详情")
    // 【注解】@Transactional：开启只读 JDBC 事务按唯一标识查询项目详情。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(String slug) {
        ProjectEntity entity = projectMapper.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        return toProjectDto(entity);
    }

    /**
     * 【作用】按主键查询单条项目底层持久化实体（包含乐观锁版本号 {@code version}），供集成测试或内部校验读取当前版本使用。
     */
    // 【注解】@Transactional：开启只读 JDBC 事务读取项目实体及其当前乐观锁版本号。
    @Transactional(readOnly = true)
    public ProjectEntity getProjectEntityById(Long id) {
        return projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));
    }

    // 【注解】@AuditLog：审计通过 MyBatis 新增项目作品的写操作并统计耗时。
    @AuditLog(module = "resume-mybatis", action = "新增项目作品（MyBatis）")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保唯一性检查与插入处于同一数据库事务内。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(UpsertProjectRequest req) {
        if (projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        ProjectEntity entity = buildProjectEntity(null, req, Instant.now(), 0L);
        // 执行原生 INSERT 后，MyBatis 会通过 @Options(useGeneratedKeys = true) 原地把自增 ID 写回 entity.id
        projectMapper.insert(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_created:" + entity.getSlug());
        return toProjectDto(entity);
    }

    /**
     * 【作用】手写 CAS SQL 乐观锁更新精选项目（与 JPA {@code @Version} 自动乐观锁形成 1:1 硬核对照）：
     *         先确认目标项目存在，再把期望版本号塞进 {@link ProjectEntity#setVersion(Long)} 后调用
     *         {@link ProjectMapper#updateWithOptimisticLock} 执行 {@code SET ..., version = version + 1 WHERE id = #{id} AND version = #{version}}；
     *         只要数据库返回的影响行数为 {@code 0}，就说明版本号已经被并发请求改写，立刻抛出 409 乐观锁冲突异常阻止覆盖！
     */
    // 【注解】@AuditLog：记录手写 CAS 乐观锁更新项目的操作耗时与结果状态。
    @AuditLog(module = "resume-mybatis", action = "更新项目作品（MyBatis 手写 CAS 乐观锁）")
    // 【注解】@Transactional：开启全异常回滚读写事务，确保查重校验与 CAS 原子更新在同一事务中执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(Long id, UpsertProjectRequest req, Long expectedVersion) {
        ProjectEntity current = projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 若本次修改了 slug，先检查新 slug 是否被其他项目占用，避免触发不友好的数据库唯一索引报错
        if (!current.getSlug().equals(req.slug()) && projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 若调用方显式传了期望版本号就拿它去做 CAS 比对；未传时默认使用刚才读出的当前版本号，同样能防御写期间的并发抢改
        long versionToMatch = (expectedVersion != null) ? expectedVersion : current.getVersion();
        ProjectEntity toUpdate = buildProjectEntity(id, req, current.getCreatedAt(), versionToMatch);

        // 核心 CAS 乐观锁判断：把版本比对和版本加一完全交给单条原子 UPDATE SQL，返回 0 行说明发生并发冲突
        int affectedRows = projectMapper.updateWithOptimisticLock(toUpdate);
        if (affectedRows == 0) {
            throw new BusinessException(
                    HTTP_CONFLICT_CODE,
                    "项目已被其他请求并发修改，手写 CAS 乐观锁冲突 id=" + id
                            + ", expectedVersion=" + versionToMatch
                            + ", actualVersion=" + current.getVersion()
            );
        }

        toUpdate.setVersion(versionToMatch + 1);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_updated:" + toUpdate.getSlug());
        return toProjectDto(toUpdate);
    }

    // 【注解】@AuditLog：审计通过 MyBatis 按主键删除项目作品的操作。
    @AuditLog(module = "resume-mybatis", action = "删除项目作品（MyBatis）")
    // 【注解】@Transactional：开启全异常回滚读写事务保护项目删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long id) {
        // MyBatis 典型省查询写法：直接发一条 DELETE，通过影响行数为 0 判定目标不存在并抛 404
        int affectedRows = projectMapper.deleteById(id);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【L2 技能矩阵全套 CRUD、动态 SQL 检索与原生 GROUP BY 聚合报表】
    // =========================================================================

    // 【注解】@Transactional：开启只读 JDBC 事务执行 MyBatis <script><where><if> 动态条件筛选。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(String category, Integer minProficiency) {
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        return skillMapper.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    // 【注解】@Transactional：开启只读 JDBC 事务按主键查询单条技能条目。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(Long id) {
        SkillEntity entity = skillMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：审计通过 MyBatis 新增技能条目的操作与耗时。
    @AuditLog(module = "resume-mybatis", action = "新增技能条目（MyBatis）")
    // 【注解】@Transactional：开启全异常回滚读写事务保护技能新增与主键回填。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(UpsertSkillRequest req) {
        SkillEntity entity = SkillEntity.builder()
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 执行插入后，entity.getId() 已被 MyBatis 自动填充为数据库生成的自增主键值
        skillMapper.insert(entity);
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_created:" + entity.getId());
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：审计通过 MyBatis 动态 <set> 语句更新技能条目的操作。
    @AuditLog(module = "resume-mybatis", action = "更新技能条目（MyBatis）")
    // 【注解】@Transactional：开启全异常回滚读写事务确保技能更新原子生效。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(Long id, UpsertSkillRequest req) {
        SkillEntity entity = SkillEntity.builder()
                .id(id)
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 直接发一条动态 UPDATE，如果影响行数为 0 说明主键不存在直接抛出 404，比先查后改少一次数据库往返
        int affectedRows = skillMapper.updateDynamic(entity);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        eventPublisher.publishResumeUpdated("skill_updated:" + id);
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：审计通过 MyBatis 按主键删除技能条目的操作耗时与执行结果，确保关键删除动作全程留痕。
    @AuditLog(module = "resume-mybatis", action = "删除技能条目（MyBatis）")
    // 【注解】@Transactional：开启全异常回滚读写事务保护技能删除操作。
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
     * 【作用】纯 MyBatis 聚合分析报表：直接执行 {@link SkillMapper#aggregateByCategory} 原生 {@code GROUP BY} SQL 产出分类统计，
     *         再联合 {@link ProjectMapper#countAll} 与 {@link ProjectMapper#countByHighlightTrue} 返回完整看板数据。
     */
    // 【注解】@AuditLog：审计查询简历聚合分析报表的操作耗时与执行状态，便于监控 MyBatis 原生分组统计查询性能。
    @AuditLog(module = "resume-mybatis", action = "查询简历聚合分析统计（MyBatis GROUP BY）")
    // 【注解】@Transactional：开启只读 JDBC 事务，使技能聚合与项目统计在同一事务读视图内口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        long totalSkills = skillMapper.countAll();
        List<SkillCategoryStatDto> categoryStats = skillMapper.aggregateByCategory();
        long totalProjects = projectMapper.countAll();
        long highlightedProjects = projectMapper.countByHighlightTrue();
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【L2 内部 POJO 组装、文本拆装与 DTO 转换辅助区】
    // =========================================================================

    private ProjectEntity buildProjectEntity(Long id, UpsertProjectRequest req, Instant createdAt, Long version) {
        return ProjectEntity.builder()
                .id(id)
                .slug(req.slug())
                .title(req.title())
                .subtitle(req.subtitle())
                .category(req.category())
                .summary(req.summary())
                .content(req.content())
                .coverUrl(req.coverUrl())
                .techStackCsv(req.techStack() == null ? "" : String.join(",", req.techStack()))
                .repoUrl(req.repoUrl())
                .demoUrl(req.demoUrl())
                .highlight(req.highlight())
                .displayOrder(req.displayOrder())
                .createdAt(createdAt)
                .version(version)
                .build();
    }

    private ProfileDto toProfileDto(ProfileEntity e) {
        return new ProfileDto(
                e.getId(), e.getFullName(), e.getHeadline(), e.getBio(),
                e.getLocation(), e.getEmail(), e.getGithubUrl(), e.getAvatarModelUrl(), e.isOpenToWork()
        );
    }

    private ExperienceDto toExperienceDto(ExperienceEntity e) {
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
}
