package me.eneisyou.sp_svc_resume_jpa.service;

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
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_jpa.entity.ExperienceEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.ProfileEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.ProjectEntity;
import me.eneisyou.sp_svc_resume_jpa.entity.SkillEntity;
import me.eneisyou.sp_svc_resume_jpa.manager.ResumeCacheManager;
import me.eneisyou.sp_svc_resume_jpa.repository.ExperienceRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.ProfileRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.ProjectRepository;
import me.eneisyou.sp_svc_resume_jpa.repository.SkillRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/// 【文件定位】纯 Spring Data JPA 版简历与作品集核心业务服务（sp_svc_resume_jpa/.../service/ResumeJpaService.java）
///
/// - 所属层级：业务逻辑层（Service 层）。
/// - 【作用与原理】
///   负责串联全部简历核心业务，包括：首屏四表聚合查询、个人档案读写、精选项目作品全套增删改查（含 `@Version` 乐观锁防覆盖）、
///   技能矩阵全套增删改查（含 JPQL 动态筛选与分类聚合统计）、写后清理缓存以及发布双云 Serverless CloudEvents 变更通知。
/// - 【调用链路】
///   [me.eneisyou.sp_svc_resume_jpa.controller.ResumeController]
///   -> 本 `ResumeJpaService`（经过 Spring 事务代理与 `sp_lib_config` 的 `AuditAspect` 审计代理）
///   -> [ResumeCacheManager]（读写本地内存或 Redis 缓存）
///   -> 4 个 Spring Data JPA Repository（访问 PostgreSQL `resume` Schema / H2 数据库）
///   -> Spring [ApplicationEventPublisher]（写操作成功后发布进程内 [ResumeUpdatedLocalEvent]，瞬时通知同进程 AI 分身清空降级快照）。
/// - 【数据流向】
///   写请求：HTTP JSON -> `Upsert*Request` DTO -> 复制字段到受管 JPA `*Entity` -> Hibernate 生成 SQL 写入数据库 ->
///   清缓存并发布事件 -> 转换为 `ja_lib_common` 的不可变 `*Dto` -> `ApiResponse` JSON 返回；
///   读请求：优先经 `ResumeCacheManager` 命中缓存，未命中时查询 JPA 实体并转换成 `*Dto` 写回缓存再返回。
/// - 【对比学习】
///   本类 100% 使用 4 个 Spring Data JPA 仓储，与 `sp_svc_resume_mybatis` 中的 `ResumeMybatisService`
///   保持完全相同的业务规则、事务边界和返回格式，便于逐方法对比 JPA 脏检查/自动乐观锁与 MyBatis 显式 SQL/手写 CAS 的区别。
// 【注解】@Service（来自 Spring Framework）：将本类注册为 Spring 业务层单例 Bean，
//   容器会自动为它生成代理对象，使方法上的 `@Transactional` 事务管理和 `@AuditLog` 耗时审计拦截生效。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期自动生成包含下方 6 个 `private final` 字段的全参构造器；
//   Spring 发现本类只有这一个构造器后，会自动从容器取出对应的 6 个 Bean 注入进来，无需手写 `@Autowired`。
@RequiredArgsConstructor
public class ResumeJpaService implements ResumeModuleApi {

    private static final String MODULE_NAME = "sp_svc_resume_jpa";

    // 【作用与原理】乐观锁版本冲突对应的标准 HTTP 409 状态码，用于在跨请求并发修改项目时提示客户端刷新后重试。
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【分区】构造器注入依赖（4 个 JPA 仓储 + 缓存管理器 + 事件发布器）
    // =========================================================================

    // 【依赖来源】`ProfileRepository` 接口定义在 `sp_svc_resume_jpa/.../repository/ProfileRepository.java`；
    //   Spring Data JPA 启动时扫描到它继承自 `JpaRepository`，自动创建基于 `SimpleJpaRepository` 的动态代理 Bean，
    //   再由 `@RequiredArgsConstructor` 生成的构造器注入本字段。
    private final ProfileRepository profileRepository;

    // 【依赖来源】`ExperienceRepository` 接口定义在 `sp_svc_resume_jpa/.../repository/ExperienceRepository.java`；
    //   由 Spring Data JPA 自动生成动态代理 Bean 并通过构造器注入。
    private final ExperienceRepository experienceRepository;

    // 【依赖来源】`ProjectRepository` 接口定义在 `sp_svc_resume_jpa/.../repository/ProjectRepository.java`；
    //   由 Spring Data JPA 自动生成动态代理 Bean（同时代理派生查询与 `@Query` JPQL 方法）并通过构造器注入。
    private final ProjectRepository projectRepository;

    // 【依赖来源】`SkillRepository` 接口定义在 `sp_svc_resume_jpa/.../repository/SkillRepository.java`；
    //   由 Spring Data JPA 自动生成动态代理 Bean（同时代理 JPQL 动态条件筛选与 `GROUP BY` 投影方法）并通过构造器注入。
    private final SkillRepository skillRepository;

    // 【依赖来源】`ResumeCacheManager` 定义在 `sp_svc_resume_jpa/.../manager/ResumeCacheManager.java`，
    //   类上标注 `@Component` 被组件扫描注册为 Bean，并由 `ResumeCacheConfig` 开启的 `@EnableCaching` 套上缓存代理后通过构造器注入。
    private final ResumeCacheManager cacheManager;

    // 【依赖来源】Spring 容器内置的 [ApplicationEventPublisher]，用于在写库并清理 Redis 缓存后发布进程内 [ResumeUpdatedLocalEvent]。
    private final ApplicationEventPublisher applicationEventPublisher;

    // =========================================================================
    // 【分区】一、首屏聚合查询（先查声明式缓存，未命中再查四张 JPA 表）
    // =========================================================================

    /// 【作用与原理】
    /// 一次性读取并组装首屏展示所需的完整简历数据包（个人档案、履历时间线、技能矩阵与精选项目）。
    /// 【避坑提醒】
    /// 这里必须调用独立组件 [ResumeCacheManager#getOrLoadBundle]，而不能把 `@Cacheable` 直接贴在本类其他方法上再用 `this.xxx()` 调用，
    /// 否则 Spring AOP 同类自调用会绕过代理对象导致缓存静默失效。
    /// 另外，Lambda 内调用的 `getProfile()` 虽然属于同类自调用，但当前 `getBundle()` 外层已经开启了 `@Transactional(readOnly = true)`，
    /// 所以整个 Lambda 依然运行在同一个只读事务里。
    // 【注解】@AuditLog（来自 ja_lib_common）：自定义操作审计注解，调用时会被 `sp_lib_config` 自动注册的 `AuditAspect` 切面拦截，记录模块名、动作名、耗时与执行结果。
    @Override
    @AuditLog(module = "resume-jpa", action = "加载完整简历聚合数据")
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读数据库事务，
    //   通知 Hibernate 跳过实体脏检查快照创建以节省内存和 CPU，并允许主从数据库把只读请求路由到只读副本。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        // 先经独立缓存管理器查找 resumeBundle::default；只有缓存未命中时才执行 Lambda 查四张表并把结果写回缓存
        return cacheManager.getOrLoadBundle(() -> {
            // 第一步：读取个人名片主表，如果表里还没有初始化档案会抛出 404 BusinessException
            ProfileDto profile = getProfile();
            // 第二步：按展示权重升序读取履历时间线，并转换成不可变 DTO
            List<ExperienceDto> experiences = experienceRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toExperienceDto).toList();
            // 第三步：按展示权重升序读取全部技能条目（纯 JPA 仓储查询）
            List<SkillDto> skills = skillRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toSkillDto).toList();
            // 第四步：按展示权重升序读取全部精选项目，并把技术栈 CSV 拆回字符串数组
            List<ProjectDto> projects = projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toProjectDto).toList();
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【分区】二、个人档案读写（纯 Spring Data JPA 受管实体脏检查模式）
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务查询第一条个人档案，省去 Hibernate 脏检查快照开销。
    @Override
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        return toProfileDto(entity);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录更新个人档案的审计日志与方法耗时。
    @AuditLog(module = "resume-jpa", action = "更新个人档案")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务；
    //   默认只对 `RuntimeException` 回滚，显式设置 `rollbackFor = Exception.class` 后，受检异常也能触发完整回滚。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(UpsertProfileRequest req) {
        // 查到已有档案就直接修改其字段；若表里尚无记录则新建一个 ProfileEntity 插入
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

        // 交给 JPA 保存：新对象会发 INSERT 并回填自增主键，已有受管实体则由 Hibernate 脏检查发 UPDATE
        ProfileEntity saved = profileRepository.save(entity);
        // 遵循 Cache-Aside 顺序：先写数据库成功，再清理统一缓存，最后发布进程内刷新事件
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("profile_updated:" + saved.getId());
        return toProfileDto(saved);
    }

    /// 【作用与原理】模块化单体进程内契约实现：供管理后台通过 [ResumeModuleApi] 直接更新个人档案，免去跨网 HTTP 调用。
    @Override
    @AuditLog(module = "resume-jpa", action = "更新个人档案（进程内模块契约）")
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
    // 【分区】三、精选项目作品全套 CRUD（含 JPA @Version 自动乐观锁防并发覆盖）
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务有序读取全部项目作品列表。
    @Override
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        return projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                .stream().map(this::toProjectDto).toList();
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录按 `slug` 查询单个项目详情的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "查询单个项目详情")
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务按唯一标识查询项目详情。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(String slug) {
        ProjectEntity entity = projectRepository.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        return toProjectDto(entity);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录新增项目作品的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "新增项目作品（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务，保证唯一性预检和写入操作在同一事务内完成。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(UpsertProjectRequest req) {
        // 先用轻量存在性查询给出清晰的 400 中文提示，数据库 t_project.slug 的 UNIQUE 约束作为并发兜底防线
        if (projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        ProjectEntity entity = new ProjectEntity();
        applyProjectFields(entity, req);
        // 保存后 JPA 返回带有数据库自增主键 id 与初始版本号 version=0 的受管实体
        ProjectEntity saved = projectRepository.save(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_created:" + saved.getSlug());
        return toProjectDto(saved);
    }

    /// 【作用与原理】模块化单体进程内契约实现：供管理后台通过 [ResumeModuleApi] 直接创建项目，避免同进程 HTTP 自调用。
    @Override
    @AuditLog(module = "resume-jpa", action = "新增项目作品（JPA 进程内模块契约）")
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

    /// 【作用与原理】
    /// 按主键更新指定项目作品，并配合 `ProjectEntity` 上的 JPA `@Version` 乐观锁防止多端并发写覆盖。
    /// 1. 若调用方传入了 `expectedVersion`（例如编辑页最初读到的版本号），先与当前数据库版本号比对；
    ///    如果不一致，说明期间已被他人抢先修改，立刻抛出 HTTP 409 业务冲突异常阻止覆盖；
    /// 2. 校验通过后调用 `saveAndFlush` 立即发出 `UPDATE` 语句，触发 Hibernate 生成带
    ///    `SET ..., version = version + 1 WHERE id = ? AND version = ?` 的乐观锁更新 SQL。
    /// 【避坑提醒】
    /// 这里刻意调用 `saveAndFlush` 而不是普通 `save`：因为普通 `save` 会把 `UPDATE` 推迟到事务提交瞬间才发，
    /// 提前 `flush` 可以立刻在方法内拿到递增后的新版本号，并在发生数据库级并发冲突时尽早发现、避免继续执行后续清缓存和发事件。
    /// 【对比学习】
    /// 在 `sp_svc_resume_mybatis` 中，这里由 `ProjectMapper#updateWithOptimisticLock` 手写带 `AND version = #{expectedVersion}` 的 SQL 并检查影响行数是否等于 0。
    // 【注解】@AuditLog（来自 ja_lib_common）：记录更新项目与乐观锁校验的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "更新项目作品（JPA @Version 乐观锁）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务，保证版本校验与实体刷盘原子执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(Long id, UpsertProjectRequest req, Long expectedVersion) {
        ProjectEntity entity = projectRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 若修改了 slug 且新的 slug 已被别的项目占用，提前返回 400 明确提示
        if (!entity.getSlug().equals(req.slug()) && projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 若调用方传入了期望版本号且与当前数据库版本不一致，直接抛出 409 冲突异常提示刷新重试
        if (expectedVersion != null && !expectedVersion.equals(entity.getVersion())) {
            throw new BusinessException(
                    HTTP_CONFLICT_CODE,
                    "项目已被其他请求并发修改，乐观锁版本冲突 id=" + id
                            + ", expectedVersion=" + expectedVersion
                            + ", actualVersion=" + entity.getVersion()
            );
        }

        applyProjectFields(entity, req);
        // 立刻刷盘发出 UPDATE 语句，由 Hibernate @Version 自动将 version 加 1 并校验并发版本
        ProjectEntity saved = projectRepository.saveAndFlush(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_updated:" + saved.getSlug());
        return toProjectDto(saved);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录按主键删除项目作品的审计日志与耗时。
    @Override
    @AuditLog(module = "resume-jpa", action = "删除项目作品（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务保护存在性检查与删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(Long id) {
        // 先判断记录是否存在，避免直接 deleteById 对不存在的主键静默返回成功误导调用方
        if (!projectRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        projectRepository.deleteById(id);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【分区】四、技能矩阵全套 CRUD 与 JPQL 分类聚合报表（纯 JPA 实现）
    // =========================================================================

    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务执行 JPQL 可选多条件动态筛选查询。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(String category, Integer minProficiency) {
        // 将空白字符串统一整理成 null，使 SkillRepository#searchByCondition 中的 (:category IS NULL OR ...) 判断行为一致
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        return skillRepository.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务按主键查询单个技能条目。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(Long id) {
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        return toSkillDto(entity);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录新增技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "新增技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务，确保写库成功后才清缓存与发事件。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(UpsertSkillRequest req) {
        SkillEntity entity = new SkillEntity();
        applySkillFields(entity, req);
        // JPA save 执行 INSERT 并返回带有数据库自增主键的受管实体（对比 MyBatis 原地回填入参对象的 id）
        SkillEntity saved = skillRepository.save(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_created:" + saved.getId());
        return toSkillDto(saved);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录更新技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "更新技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务，让 Hibernate 自动对比实体改动并发出 UPDATE。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(Long id, UpsertSkillRequest req) {
        // JPA 常规更新步骤：先按主键查出受管实体（查不到抛 404），修改属性后保存
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        applySkillFields(entity, req);
        SkillEntity saved = skillRepository.save(entity);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_updated:" + saved.getId());
        return toSkillDto(saved);
    }

    // 【注解】@AuditLog（来自 ja_lib_common）：记录删除技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "删除技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Framework）：开启读写事务保护存在性检查与删除动作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(Long id) {
        if (!skillRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        skillRepository.deleteById(id);
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("skill_deleted:" + id);
    }

    /// 【作用与原理】
    /// 纯 Spring Data JPA 聚合统计报表：调用 [SkillRepository#aggregateByCategory] 的 JPQL `GROUP BY`
    /// 统计每个技能分类的数量、平均熟练度（在 Java 层统一四舍五入保留 1 位小数）与最高熟练度，并汇总项目总数与精选项目数。
    /// 【对比学习】
    /// 输出的 [ResumeAnalyticsDto] 字段和小数精度与 `sp_svc_resume_mybatis` 完全一致，前端看板可直接无感切换后端服务。
    // 【注解】@AuditLog（来自 ja_lib_common）：记录查询简历统计报表的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "查询简历聚合分析统计（JPA JPQL）")
    // 【注解】@Transactional(readOnly = true)（来自 Spring Framework）：开启只读事务，确保技能计数、分类聚合和项目计数在同一事务快照内保持统计口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        long totalSkills = skillRepository.count();
        // 把 Spring Data 接口投影转换成不可变的 SkillCategoryStatDto，并对平均熟练度统一保留 1 位小数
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
    // 【分区】五、内部字段复制、分隔文本拆装与实体转 DTO 辅助方法
    // =========================================================================

    private void applyProjectFields(ProjectEntity entity, UpsertProjectRequest req) {
        entity.setSlug(req.slug());
        entity.setTitle(req.title());
        entity.setSubtitle(req.subtitle());
        entity.setCategory(req.category());
        entity.setSummary(req.summary());
        entity.setContent(req.content());
        entity.setCoverUrl(req.coverUrl());
        // 空安全处理：调用方未传技术栈数组时写入空字符串，非空时按逗号拼接存入 tech_stack_csv 列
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
        // 正则表达式里竖线 `|` 表示「或者」，必须转义成 `"\\|"` 才能按字面竖线拆分履历亮点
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

    private void publishLocalResumeUpdated(String reason) {
        applicationEventPublisher.publishEvent(ResumeUpdatedLocalEvent.of(MODULE_NAME, reason));
    }

    private double roundToOneDecimal(Double value) {
        if (value == null) {
            return 0.0;
        }
        return Math.round(value * 10.0) / 10.0;
    }
}
