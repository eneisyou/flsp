package me.eneisyou.sp_svc_resume_mybatis.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.annotation.AuditLog;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillCategoryStatDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/// 【文件定位】纯 MyBatis 4.0.1 版简历核心业务逻辑层（sp_svc_resume_mybatis/.../service/ResumeMybatisService.java）
///
/// - 所属层级：简历业务域模块（纯 MyBatis 默认主线） -> 业务逻辑（Service）层。
/// - 【作用与原理】
///   负责完整简历聚合读取、个人档案修改、精选项目增删改查（含手写 CAS 乐观锁）、技能条件筛选与增删改查，
///   以及基于原生 `GROUP BY` 的统计报表；所有写操作在数据库成功后都会清除托管 Redis 缓存并发布进程内 [ResumeUpdatedLocalEvent] 刷新同进程降级快照。
/// - 【依赖来源】
///   本类通过 Lombok `@RequiredArgsConstructor` 生成单构造器并由 Spring 自动注入 6 个依赖：
///   - 4 个数据访问接口（[ProfileMapper]、[ExperienceMapper]、[ProjectMapper]、[SkillMapper]）：
///     定义在 `mapper/` 包下，没有手写实现类，由 `mybatis-spring-boot-starter` 在启动时扫描 `@Mapper`，
///     借助 `MapperFactoryBean` 生成 JDK 动态代理 Bean 注册进容器；
///   - [ResumeCacheManager]：定义在 `manager/` 包下的声明式缓存代理组件；
///   - [ApplicationEventPublisher]：Spring 容器内置事件发布器，用于写后发布进程内 [ResumeUpdatedLocalEvent] 清理同进程降级快照。
/// - 【调用链路】
///   HTTP 请求或跨模块契约 [ResumeModuleApi] -> 本类业务方法
///   -> [ResumeCacheManager]（读缓存或写后删缓存） + 4 个 MyBatis `@Mapper`（JDBC 访问 `resume` Schema）
///   -> [ApplicationEventPublisher]（写后发进程内事件） -> 返回不可变 DTO。
/// - 【对比学习】与 `sp_svc_resume_jpa` 的 `ResumeJpaService` 对比，重点差异有 3 处：
///   1. 新增记录时，MyBatis 会通过 `useGeneratedKeys = true` 原地把自增主键写回入参对象的 `id`，而 JPA `save()` 返回受管实体；
///   2. 更新和删除技能时，MyBatis 直接发一条 SQL 并通过受影响行数是否为 `0` 判定 404，比 JPA 少一次前置查询；
///   3. 更新项目时，MyBatis 调用 [ProjectMapper#updateWithOptimisticLock] 执行显式 `WHERE id = #{id} AND version = #{version}`，
///      受影响行数为 `0` 时手动抛出 409 冲突异常，与 JPA 的 `@Version` 自动检查形成直接对照。
// 【注解】@Service（Spring 业务层组件注解）：把本类注册为 Spring 单例 Bean，使其支持声明式事务（`@Transactional`）与 `@AuditLog` 切面拦截。
@Service
// 【注解】@RequiredArgsConstructor（Lombok 构造器注解）：为下方全部 `private final` 字段自动生成全参构造器，由 Spring 自动完成构造器注入。
@RequiredArgsConstructor
public class ResumeMybatisService implements ResumeModuleApi {

    private static final String MODULE_NAME = "sp_svc_resume_mybatis";

    // 乐观锁版本冲突对应的标准 HTTP 409 状态码（当手写 CAS SQL 受影响行数为 0 时抛出，提示调用方刷新最新版本后重试）
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【分区】一、构造器注入依赖（4 个 MyBatis Mapper 动态代理 + 缓存管理 + 事件发布）
    // =========================================================================

    private final ProfileMapper profileMapper;
    private final ExperienceMapper experienceMapper;
    private final ProjectMapper projectMapper;
    private final SkillMapper skillMapper;
    private final ResumeCacheManager cacheManager;
    private final ApplicationEventPublisher applicationEventPublisher;

    // =========================================================================
    // 【分区】二、首屏完整简历聚合查询（走独立缓存管理组件，未命中时查 4 张表）
    // =========================================================================

    /// 【作用与原理】优先从 [ResumeCacheManager] 读取缓存好的完整简历数据包；
    /// 缓存未命中时依次调用 4 个 MyBatis Mapper 查询个人档案、履历、技能和项目并组装返回，随后自动写入缓存。
    /// 【数据流向】Redis/内存缓存（未命中时查 4 张表） -> 4 个实体列表转 DTO -> [ResumeBundleDto]。
    // 【注解】@AuditLog（来自 `ja_lib_common`）：由 `sp_lib_config` 自动注册的日志切面拦截，自动打印模块名、动作名、耗时和成功状态。
    @Override
    @AuditLog(module = "resume-mybatis", action = "加载完整简历聚合数据")
    // 【注解】@Transactional(readOnly = true)（Spring 事务注解）：开启只读 JDBC 事务，减少写锁和脏检查开销，并保证四张表读取一致。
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
    // 【分区】三、个人档案读取与更新（显式区分首次插入与按主键更新）
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取第一条个人档案记录。
    @Override
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        ProfileEntity entity = profileMapper.findFirstOrdered()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        return toProfileDto(entity);
    }

    /// 【作用与原理】更新站主个人档案；如果表里还没有记录则先插入并回填主键，已有记录则按主键定向更新，
    /// 写入成功后清除简历整包缓存并发送更新通知。
    /// 【避坑提醒】Spring 默认的 `@Transactional` 仅在遇到非受检异常（`RuntimeException`）时才回滚，
    /// 写明 `rollbackFor = Exception.class` 能保证所有受检异常也触发安全回滚。
    // 【注解】@AuditLog：记录更新个人档案的操作审计日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "更新个人档案")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚的读写 JDBC 事务，确保数据库写入的原子性。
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

        // 与 JPA `save()` 自动判断新增或更新不同，MyBatis 需要显式分支：空表走 INSERT 回填主键，已有记录走定向 UPDATE
        if (entity.getId() == null) {
            profileMapper.insert(entity);
        } else {
            profileMapper.updateById(entity);
        }

        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("profile_updated:" + entity.getId());
        return toProfileDto(entity);
    }

    /// 【作用与原理】模块化单体进程内契约实现：供管理后台通过 [ResumeModuleApi] 直接更新个人档案，免去跨网 HTTP 调用。
    @Override
    @AuditLog(module = "resume-mybatis", action = "更新个人档案（进程内模块契约）")
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(UpdateProfileCommand command) {
        return updateProfile(new UpsertProfileRequest(
                command.fullName(),
                command.headline(),
                command.bio(),
                command.location(),
                command.email(),
                command.githubUrl(),
                command.avatarModelUrl(),
                command.openToWork()
        ));
    }

    // =========================================================================
    // 【分区】四、精选项目作品增删改查（含手写 CAS SQL 乐观锁）
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务按排序权重查询全部项目列表。
    @Override
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        return projectMapper.findAllOrdered()
                .stream().map(this::toProjectDto).toList();
    }

    // 【注解】@AuditLog：记录按唯一标识查询项目详情的操作日志。
    @AuditLog(module = "resume-mybatis", action = "查询单个项目详情")
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务按 `slug` 查询项目详情。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(String slug) {
        ProjectEntity entity = projectMapper.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        return toProjectDto(entity);
    }

    /// 【作用与原理】按主键读取项目实体（含乐观锁版本号 `version`），供集成测试或内部流程核对当前版本号使用。
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取项目实体及最新版本号。
    @Transactional(readOnly = true)
    public ProjectEntity getProjectEntityById(Long id) {
        return projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));
    }

    // 【注解】@AuditLog：记录通过 MyBatis 新增项目作品的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "新增项目作品（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚的读写事务，保证查重与插入在同一事务中完成。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(UpsertProjectRequest req) {
        if (projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        ProjectEntity entity = buildProjectEntity(null, req, Instant.now(), 0L);
        // 执行插入后，MyBatis 通过 `@Options(useGeneratedKeys = true)` 原地把自增主键写回 `entity.id`
        projectMapper.insert(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_created:" + entity.getSlug());
        return toProjectDto(entity);
    }

    /// 【作用与原理】模块化单体进程内契约实现：供管理后台通过 [ResumeModuleApi] 直接创建项目，避免同进程 HTTP 自调用。
    @Override
    @AuditLog(module = "resume-mybatis", action = "新增项目作品（MyBatis 进程内模块契约）")
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(CreateProjectCommand command) {
        return createProject(new UpsertProjectRequest(
                command.slug(),
                command.title(),
                command.subtitle(),
                command.category(),
                command.summary(),
                command.content(),
                command.coverUrl(),
                command.techStack(),
                command.repoUrl(),
                command.demoUrl(),
                command.highlight(),
                command.displayOrder()
        ));
    }

    /// 【作用与原理】执行手写 CAS SQL 乐观锁更新项目：先确认记录存在并校验修改后的 `slug` 是否重复，
    /// 再把期望版本号填入 `ProjectEntity#setVersion(Long)` 后调用 [ProjectMapper#updateWithOptimisticLock]；
    /// 当 SQL 返回受影响行数为 `0` 时，说明版本号已被其他并发请求修改，立即抛出 409 冲突异常阻止旧数据覆盖新数据。
    /// 【对比学习】与 `sp_svc_resume_jpa` 中依赖 Hibernate `@Version` 自动拦截抛 `ObjectOptimisticLockingFailureException` 形成一一对照。
    // 【注解】@AuditLog：记录手写 CAS 乐观锁更新项目的操作耗时和结果。
    @AuditLog(module = "resume-mybatis", action = "更新项目作品（MyBatis 手写 CAS 乐观锁）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚的读写事务，保护查重和 CAS 更新。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(Long id, UpsertProjectRequest req, Long expectedVersion) {
        ProjectEntity current = projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 若本次修改了 `slug`，先检查新值是否已被其他项目占用，提前返回清晰的 400 业务提示
        if (!current.getSlug().equals(req.slug()) && projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 若调用方显式传入期望版本号则按该版本做 CAS 比对；未传时使用刚才查到的当前版本号，同样能防止读后写期间被抢改
        long versionToMatch = (expectedVersion != null) ? expectedVersion : current.getVersion();
        ProjectEntity toUpdate = buildProjectEntity(id, req, current.getCreatedAt(), versionToMatch);

        // 核心 CAS 乐观锁校验：把版本比对和加 1 放到单条原子 UPDATE SQL 中，返回 0 行即说明发生并发冲突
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
        publishLocalResumeUpdated("project_updated:" + toUpdate.getSlug());
        return toProjectDto(toUpdate);
    }

    // 【注解】@AuditLog：记录按主键删除项目作品的操作日志。
    @Override
    @AuditLog(module = "resume-mybatis", action = "删除项目作品（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long id) {
        // 直接发一条 DELETE 并根据受影响行数是否为 0 判断记录是否存在，省去多余的前置 SELECT 查询
        int affectedRows = projectMapper.deleteById(id);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【分区】五、技能条目增删改查、动态 SQL 筛选与原生 GROUP BY 统计报表
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务执行 `<script><where><if>` 动态条件查询。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(String category, Integer minProficiency) {
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        return skillMapper.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务按主键查询单个技能条目。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(Long id) {
        SkillEntity entity = skillMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：记录新增技能条目的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "新增技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护技能插入与主键回填。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(UpsertSkillRequest req) {
        SkillEntity entity = SkillEntity.builder()
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 插入完成后，`entity.getId()` 已被 MyBatis 自动填入数据库生成的自增主键
        skillMapper.insert(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_created:" + entity.getId());
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：记录使用 MyBatis 动态 `<set>` 语句更新技能条目的操作日志。
    @AuditLog(module = "resume-mybatis", action = "更新技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护技能更新。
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
        // 直接发送动态 UPDATE 并按受影响行数判断是否命中，受影响行数为 0 即抛出 404，比先查后改少一次数据库往返
        int affectedRows = skillMapper.updateDynamic(entity);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_updated:" + id);
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog：记录按主键删除技能条目的操作日志。
    @AuditLog(module = "resume-mybatis", action = "删除技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(Long id) {
        int affectedRows = skillMapper.deleteById(id);
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_deleted:" + id);
    }

    /// 【作用与原理】调用 [SkillMapper#aggregateByCategory] 执行原生 `GROUP BY` 分组聚合 SQL，
    /// 再结合 [ProjectMapper#countAll] 与 [ProjectMapper#countByHighlightTrue] 汇总生成简历统计报表。
    // 【注解】@AuditLog：记录查询简历聚合统计报表的耗时，方便观察 MyBatis 原生 `GROUP BY` 查询性能。
    @AuditLog(module = "resume-mybatis", action = "查询简历聚合分析统计（MyBatis GROUP BY）")
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务，使多项统计查询在同一读视图下保持口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        long totalSkills = skillMapper.countAll();
        List<SkillCategoryStatDto> categoryStats = skillMapper.aggregateByCategory();
        long totalProjects = projectMapper.countAll();
        long highlightedProjects = projectMapper.countByHighlightTrue();
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【分区】六、内部实体组装、分隔字符串拆分与 DTO 转换辅助方法
    // =========================================================================

    private void publishLocalResumeUpdated(String reason) {
        applicationEventPublisher.publishEvent(ResumeUpdatedLocalEvent.of(MODULE_NAME, reason));
    }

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
