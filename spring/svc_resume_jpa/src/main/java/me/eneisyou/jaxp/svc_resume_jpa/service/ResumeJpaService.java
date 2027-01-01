// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的业务逻辑（Service）包下
package me.eneisyou.jaxp.svc_resume_jpa.service;

// 引入 Lombok 必需参数构造器注解，为所有 private final 依赖字段生成全参构造器供 Spring 自动注入
import lombok.RequiredArgsConstructor;
// 引入公共方法级审计日志注解（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/annotation/AuditLog.java）
import me.eneisyou.jaxp.lib_common.annotation.AuditLog;
// 引入跨模块同进程直调契约接口（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 引入不可变履历 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ExperienceDto;
// 引入不可变个人档案 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 引入不可变项目作品 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 引入不可变简历统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入不可变技能分类统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillCategoryStatDto;
// 引入不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入进程内简历变更本地事件（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java）
import me.eneisyou.jaxp.lib_common.event.ResumeUpdatedLocalEvent;
// 引入公共可预期业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入标准业务错误码枚举（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/ErrorCode.java）
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
// 引入个人档案 HTTP 请求入参 record（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProfileRequest;
// 引入项目作品 HTTP 请求入参 record（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProjectRequest;
// 引入技能条目 HTTP 请求入参 record（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertSkillRequest;
// 引入履历时间线 JPA 实体（同模块 entity/ExperienceEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ExperienceEntity;
// 引入个人档案 JPA 实体（同模块 entity/ProfileEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ProfileEntity;
// 引入项目作品 JPA 实体（同模块 entity/ProjectEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ProjectEntity;
// 引入技能条目 JPA 实体（同模块 entity/SkillEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.SkillEntity;
// 引入声明式缓存管理组件（同模块 manager/ResumeCacheManager.java）
import me.eneisyou.jaxp.svc_resume_jpa.manager.ResumeCacheManager;
// 引入履历表 JPA 仓储接口（同模块 repository/ExperienceRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.ExperienceRepository;
// 引入档案表 JPA 仓储接口（同模块 repository/ProfileRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.ProfileRepository;
// 引入项目表 JPA 仓储接口（同模块 repository/ProjectRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.ProjectRepository;
// 引入技能表 JPA 仓储接口（同模块 repository/SkillRepository.java）
import me.eneisyou.jaxp.svc_resume_jpa.repository.SkillRepository;
// 引入 Spring 容器进程内事件发布器，用于写库后广播 ResumeUpdatedLocalEvent
import org.springframework.context.ApplicationEventPublisher;
// 引入 Spring 业务层组件注册注解
import org.springframework.stereotype.Service;
// 引入 Spring 声明式事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK UTC 时间戳类，用于记录个人档案更新时间
import java.time.Instant;
// 引入 JDK 数组工具类，用于流式拆分竖线/逗号拼接字符串
import java.util.Arrays;
// 引入 JDK List 集合接口
import java.util.List;

/**
 * 【文件定位】纯 Spring Data JPA 版简历业务核心服务层（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 业务逻辑（Service）层。
 * - 【作用与原理】
 *   同时承担两个入口的真实业务执行：
 *   1. 外部 REST 接口入口：供同模块 {@code controller/ResumeController.java} 调用，完成首屏四表聚合查询、个人档案读写、
 *      精选项目增删改查（含 {@code @Version} 乐观锁防并发覆盖）、技能动态筛选与增删改查以及 JPQL {@code GROUP BY} 聚合报表；
 *   2. 进程内模块契约入口：实现 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}，
 *      供同进程 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java} 和
 *      {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java} 直接通过 Java 接口调用。
 *   所有数据库写操作成功后都会按顺序执行两件事：
 *   - 调用 {@link ResumeCacheManager#evictResumeBundle()} 清空 Redis/内存中的首屏整包缓存；
 *   - 调用 [#publishLocalResumeUpdated(String)] 通过 Spring {@link ApplicationEventPublisher} 发布进程内本地事件
 *     {@link ResumeUpdatedLocalEvent}（注意：简历更新走同进程事件刷新数字分身降级快照，不发送外部 CloudEvents）。
 * - 【调用链路】
 *   {@link me.eneisyou.jaxp.svc_resume_jpa.controller.ResumeController} 或跨模块 {@link ResumeModuleApi}
 *   -&gt; 本 {@code ResumeJpaService}（经 Spring {@code @Transactional} 事务代理与 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aspect/AuditAspect.java} 审计代理）
 *   -&gt; {@link ResumeCacheManager}（缓存读写与失效） + 4 个 JPA Repository（Hibernate 访问 PostgreSQL {@code resume} Schema / H2）
 *   -&gt; {@link ApplicationEventPublisher}（发布进程内 {@link ResumeUpdatedLocalEvent}）。
 * - 【对比学习】
 *   本类 100% 使用 4 个 Spring Data JPA 仓储，与对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *   保持完全一致的业务规则、事务边界和返回 DTO，便于逐方法对比：
 *   - 受管实体脏检查 + {@code @Version} 自动乐观锁（JPA） vs 显式 SQL + 手写 CAS <code>WHERE version = #{version}</code>（MyBatis）；
 *   - {@code findById} / {@code existsById} 前置检查再写（JPA） vs 单条 {@code UPDATE}/{@code DELETE} 凭受影响行数判定 404（MyBatis）；
 *   - 闭式接口投影 + Java 层 {@code roundToOneDecimal}（JPA） vs 原生 {@code ROUND(CAST(AVG(...) AS NUMERIC), 1)} 直接构造 {@code record}（MyBatis）。
 */
// 【注解】@Service（来自 Spring Framework）：
//   1. 作用与效果：注册为 Spring 业务层单例 Bean，使其接受 `@Transactional` 与 `AuditAspect` 代理拦截，并作为 `ResumeModuleApi` 的唯一实现注入同进程其他模块。
//   2. 等效替代：`@Component`（元注解相同，运行期注册机制一致）；`@Service` 明确表达业务服务层语义。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   1. 作用与效果：编译期生成包含下方 6 个 `private final` 字段的全参构造器，Spring 检测到唯一构造器后自动执行依赖注入。
//   2. 等效替代：手工编写 6 参数构造器；构造器注入优于字段 `@Autowired`，能保证依赖不可变。
@RequiredArgsConstructor
public class ResumeJpaService implements ResumeModuleApi {

    // 当前模块名称常量，作为进程内事件 ResumeUpdatedLocalEvent 的 sourceModule 来源字段
    private static final String MODULE_NAME = "svc_resume_jpa";

    // HTTP 409 Conflict 状态码常量：检测到乐观锁期望版本号与当前库中版本不一致时填入 BusinessException
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【分区】一、构造器注入依赖（4 个 JPA Repository 动态代理 + 缓存管理 + 进程内事件发布）
    // =========================================================================

    // 个人档案表 `resume.t_profile` JPA 仓储代理（同模块 repository/ProfileRepository.java）
    private final ProfileRepository profileRepository;
    // 履历时间线表 `resume.t_experience` JPA 仓储代理（同模块 repository/ExperienceRepository.java）
    private final ExperienceRepository experienceRepository;
    // 精选项目表 `resume.t_project` JPA 仓储代理（同模块 repository/ProjectRepository.java）
    private final ProjectRepository projectRepository;
    // 技能条目表 `resume.t_skill` JPA 仓储代理（同模块 repository/SkillRepository.java）
    private final SkillRepository skillRepository;
    // 独立声明式缓存管理 Bean（同模块 manager/ResumeCacheManager.java），拆分出来避免同类自调用绕过 @Cacheable 代理
    private final ResumeCacheManager cacheManager;
    // Spring 内置进程内事件发布器，用于写库成功后广播 `lib_common/.../event/ResumeUpdatedLocalEvent.java`
    private final ApplicationEventPublisher applicationEventPublisher;

    // =========================================================================
    // 【分区】二、首屏完整简历聚合查询（先查声明式缓存，未命中再查 4 张 JPA 表）
    // =========================================================================

    /**
     * 【作用与原理】优先从 {@link ResumeCacheManager} 读取缓存键 {@code resumeBundle::default}；
     * 命中时零 SQL 直接返回，未命中时执行 Lambda 回调顺序查询 4 张 JPA 表并组装 {@link ResumeBundleDto} 自动回填缓存。
     * 【避坑提醒】必须外部调用独立 Bean {@link ResumeCacheManager#getOrLoadBundle} 以保证经过 Spring Cache 代理；
     * 内部 Lambda 调用本类 {@code getProfile()} 虽属同类自调用，但外层 {@code getBundle()} 已开启 {@code @Transactional(readOnly = true)}，因此仍在同一只读事务中执行。
     *
     * @return 包含个人档案、履历列表、技能列表和项目列表的完整简历聚合数据包
     */
    // 【注解】@Override：编译期校验严格实现 `ResumeModuleApi#getBundle()` 契约方法。
    @Override
    // 【注解】@AuditLog（自定义注解，定义于 `lib_common/.../annotation/AuditLog.java`）：
    //   被 `spring/lib_config/.../aspect/AuditAspect.java` 环绕拦截，自动打印模块名、动作名、耗时和成功状态；等效于手工埋点计时日志。
    @AuditLog(module = "resume-jpa", action = "加载完整简历聚合数据")
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：
    //   1. 作用与效果：开启只读事务，指示 Hibernate 关闭持久化上下文脏检查快照（FlushMode.MANUAL）以节省内存与 CPU，并让 4 次查询共享同一连接与读视图。
    //   2. 等效替代：编程式 `TransactionTemplate` 设置 `readOnly = true`。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        // 调用独立缓存代理 Bean；仅当缓存未命中时才会执行下方 Lambda 查库逻辑
        return cacheManager.getOrLoadBundle(() -> {
            // 第一步：读取个人档案主表（表为空时抛 404 BusinessException）
            ProfileDto profile = getProfile();
            // 第二步：按 displayOrder ASC, id ASC 读取履历时间线并逐条转为只读 ExperienceDto
            List<ExperienceDto> experiences = experienceRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toExperienceDto).toList();
            // 第三步：按 displayOrder ASC, id ASC 读取全部技能条目并转为只读 SkillDto
            List<SkillDto> skills = skillRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toSkillDto).toList();
            // 第四步：按 displayOrder ASC, id ASC 读取全部项目作品并把技术栈 CSV 拆回列表转为 ProjectDto
            List<ProjectDto> projects = projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                    .stream().map(this::toProjectDto).toList();
            // 组装并返回对外只读四表聚合包（定义于 lib_common/.../ResumeContracts.java）
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【分区】三、个人档案读写（纯 Spring Data JPA 受管实体脏检查模式）
    // =========================================================================

    /**
     * 【作用与原理】按主键升序读取第一条个人档案，记录不存在时抛出 HTTP 404 {@link BusinessException}。
     *
     * @return 对外只读个人档案 {@link ProfileDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#getProfile()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读事务跳过 Hibernate 脏检查快照开销。
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        // 查询第一条档案记录，空表时立即抛出 404 业务异常
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        // 转换为不可变只读 ProfileDto 返回
        return toProfileDto(entity);
    }

    /**
     * 【作用与原理】新增或更新站主个人档案：查到已有记录时直接修改受管实体字段触发 Hibernate 脏检查 {@code UPDATE}，
     * 空表时新建 {@code ProfileEntity} 触发 {@code INSERT} 并返回回填自增主键后的受管实例；写库成功后清空缓存并发布本地刷新事件。
     *
     * @param req 经过 {@code @Valid} 校验的更新档案请求对象（定义于同模块 {@code dto/UpsertProfileRequest.java}）
     * @return 落库后的最新个人档案 {@link ProfileDto}
     */
    // 【注解】@AuditLog：由 `AuditAspect.java` 记录个人档案更新耗时与执行结果。
    @AuditLog(module = "resume-jpa", action = "更新个人档案")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Transactions）：
    //   1. 作用与效果：开启读写事务并在遇到任意受检或非受检异常时回滚，保证实体查询与写入原子性。
    //   2. 等效替代：编程式 `TransactionTemplate` 捕获 `Exception` 后调用 `setRollbackOnly()`。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(
            // 更新个人档案请求入参，类型 `UpsertProfileRequest` 定义于 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java`，
            // 来自 `ResumeController#updateProfile` 或下方进程内契约重载方法 `updateProfile(UpdateProfileCommand)`
            UpsertProfileRequest req
    ) {
        // 若表里已有记录则取回受管实体直接修改，表为空则新建瞬态 ProfileEntity 等待插入
        ProfileEntity entity = profileRepository.findFirstByOrderByIdAsc().orElseGet(ProfileEntity::new);
        // 逐项写入最新档案字段
        entity.setFullName(req.fullName());
        entity.setHeadline(req.headline());
        entity.setBio(req.bio());
        entity.setLocation(req.location());
        entity.setEmail(req.email());
        entity.setGithubUrl(req.githubUrl());
        entity.setAvatarModelUrl(req.avatarModelUrl());
        entity.setOpenToWork(req.openToWork());
        // 使用服务器当前 UTC 时间戳记录更新时间，避免依赖客户端时间
        entity.setUpdatedAt(Instant.now());

        // 委托 JPA 保存：新实体发 INSERT 回填主键，已有受管实体经 Hibernate 脏检查发 UPDATE
        ProfileEntity saved = profileRepository.save(entity);
        // 遵循旁路缓存规范：先写库成功、再清缓存，防止事务失败误删旧缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地事件，通知同进程 `spring/svc_twin_r4j/.../TwinKnowledgeService.java` 清理降级快照
        publishLocalResumeUpdated("profile_updated:" + saved.getId());
        // 转换为对外只读 ProfileDto 返回
        return toProfileDto(saved);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link ResumeModuleApi#updateProfile(UpdateProfileCommand)}，
     * 供同进程管理后台 {@code spring/svc_admin_vanilla/.../AdminGatewayService.java} 直接调用更新档案，无需经过 HTTP 回环。
     *
     * @param command 跨模块更新档案命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}）
     * @return 更新后的个人档案 {@link ProfileDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi` 跨模块写接口。
    @Override
    // 【注解】@AuditLog：区分记录“进程内模块契约”调用来源的审计日志。
    @AuditLog(module = "resume-jpa", action = "更新个人档案（进程内模块契约）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：确保跨模块直调同样享有全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(
            // 跨模块更新档案命令，类型 `ResumeModuleApi.UpdateProfileCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java`，
            // 由 `spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java` 传入
            UpdateProfileCommand command
    ) {
        // 转换为本模块请求对象，复用同一套写入、清缓存与本地事件发布流程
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
    // 【分区】四、精选项目作品全套 CRUD（含 JPA @Version 自动乐观锁防并发覆盖）
    // =========================================================================

    /**
     * 【作用与原理】按 {@code displayOrder ASC, id ASC} 查询全部精选项目列表，供 REST 接口与 {@code ResumeModuleApi} 共用。
     *
     * @return 有序只读 {@link ProjectDto} 列表
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#listProjects()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读事务查询项目全表。
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        // 查询全部有序项目实体并逐条转换为对外只读 ProjectDto
        return projectRepository.findAllByOrderByDisplayOrderAscIdAsc()
                .stream().map(this::toProjectDto).toList();
    }

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 读取单条项目详情，不存在时抛出 HTTP 404 {@link BusinessException}。
     *
     * @param slug 项目 URL 唯一标识（对应列 {@code resume.t_project.slug}，源自 {@code ResumeController#getProjectBySlug}）
     * @return 命中的只读 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录按 `slug` 查询项目详情的操作日志与耗时。
    @AuditLog(module = "resume-jpa", action = "查询单个项目详情")
    // 【注解】@Transactional(readOnly = true)：开启只读事务精准检索项目详情。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(
            // 项目 URL 唯一标识（对应列 `resume.t_project.slug`，类型为 JDK String，源自 `ResumeController#getProjectBySlug` 或单元测试）
            String slug
    ) {
        // 按 slug 查询数据库，未命中时抛出 404 业务异常
        ProjectEntity entity = projectRepository.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        // 转换为对外只读 ProjectDto 返回
        return toProjectDto(entity);
    }

    /**
     * 【作用与原理】新增精选项目作品：先调用 {@code ProjectRepository#existsBySlug} 提前检查唯一性（重复抛 400），
     * 再写入新 {@code ProjectEntity}（初始 {@code version = 0L}）并经 {@code save()} 获取回填自增主键后的受管实体，随后清缓存并广播刷新事件。
     *
     * @param req 经过 {@code @Valid} 校验的新增项目请求对象（定义于同模块 {@code dto/UpsertProjectRequest.java}）
     * @return 包含回填后自增主键的只读 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录新增项目作品的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "新增项目作品（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务，保证查重与插入在同一事务内执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(
            // 新增项目请求对象，类型 `UpsertProjectRequest` 定义于 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java`，
            // 来自 `ResumeController#createProject` 或下方重载方法 `createProject(CreateProjectCommand)`
            UpsertProjectRequest req
    ) {
        // 先用轻量存在查询提前返回清晰的 HTTP 400 提示，数据库 `t_project.slug` 的 UNIQUE 约束作为并发兜底防线
        if (projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        // 创建新瞬态实体（构造时默认 createdAt = Instant.now(), version = 0L）并复制请求字段
        ProjectEntity entity = new ProjectEntity();
        applyProjectFields(entity, req);
        // 持久化并返回带有数据库自增主键 id 与初始 version=0 的受管实体
        ProjectEntity saved = projectRepository.save(entity);
        // 写库成功后清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 广播进程内本地刷新事件
        publishLocalResumeUpdated("project_created:" + saved.getSlug());
        // 转换为只读 ProjectDto 返回
        return toProjectDto(saved);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link ResumeModuleApi#createProject(CreateProjectCommand)}，
     * 供同进程管理后台 {@code spring/svc_admin_vanilla/.../AdminGatewayService.java} 直接创建项目，避免回环 HTTP 调用。
     *
     * @param command 跨模块新增项目命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}）
     * @return 新建项目对应的只读 {@link ProjectDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi` 跨模块新增项目契约。
    @Override
    // 【注解】@AuditLog：区分记录进程内模块契约创建项目的审计日志。
    @AuditLog(module = "resume-jpa", action = "新增项目作品（JPA 进程内模块契约）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：保证契约入口调用受全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(
            // 跨模块新增项目命令，类型 `ResumeModuleApi.CreateProjectCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java`，
            // 由 `spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java` 传入
            CreateProjectCommand command
    ) {
        // 转换为本模块请求对象，复用同一套查重、入库、清缓存与本地事件发布流程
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

    /**
     * 【作用与原理】按主键更新指定项目作品，结合客户端版本号校验与 Hibernate {@code @Version} 自动乐观锁双重防止并发覆盖：
     * 1. 若调用方传入了 {@code expectedVersion}（客户端最初加载页面时读到的版本号）且与库中当前 {@code entity.getVersion()} 不一致，
     *    立即抛出 HTTP 409 {@link BusinessException} 阻止过期编辑提交覆盖最新数据；
     * 2. 通过后复制新字段并调用 {@code projectRepository.saveAndFlush(entity)} 立即刷盘，触发 Hibernate 生成带
     *    {@code SET ..., version = version + 1 WHERE id = ? AND version = ?} 的原子乐观锁更新 SQL。
     * 【避坑提醒】这里刻意使用 {@code saveAndFlush} 而非普通 {@code save}：普通 {@code save} 会把 {@code UPDATE} 延迟到方法返回、事务提交瞬间才发，
     * 提前 {@code flush} 能在当前方法内立即暴露数据库级并发冲突，避免冲突时误执行后面的清缓存和广播事件。
     *
     * @param id 待修改项目的主键 ID（对应列 {@code resume.t_project.id}，源自 {@code ResumeController#updateProject}）
     * @param req 经过 {@code @Valid} 校验的项目更新请求对象（定义于同模块 {@code dto/UpsertProjectRequest.java}）
     * @param expectedVersion 可选的客户端期望乐观锁版本号（源自查询参数 {@code ?expectedVersion=...}，为 {@code null} 时仅由当前事务 {@code @Version} 保护）
     * @return 更新成功后的只读 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录更新项目与乐观锁校验的耗时与结果。
    @AuditLog(module = "resume-jpa", action = "更新项目作品（JPA @Version 乐观锁）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务保护查重、版本校验与刷盘原子执行。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(
            // 待更新项目主键 ID（对应列 `resume.t_project.id`，类型为 JDK Long，源自 `ResumeController#updateProject`）
            Long id,
            // 项目更新请求对象，类型 `UpsertProjectRequest` 定义于 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java`
            UpsertProjectRequest req,
            // 客户端期望匹配的乐观锁版本号（对应列 `resume.t_project.version`，类型为可空 JDK Long，源自查询参数 `?expectedVersion=...`）
            Long expectedVersion
    ) {
        // 1. 先按主键查出受管实体，记录不存在时直接抛 404
        ProjectEntity entity = projectRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 2. 若修改了 `slug` 且新 `slug` 已被其他项目占用，提前抛出 HTTP 400 业务提示
        if (!entity.getSlug().equals(req.slug()) && projectRepository.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 3. 若调用方传入了期望版本号且与当前数据库版本不匹配，立即抛出 HTTP 409 冲突异常要求刷新后重试
        if (expectedVersion != null && !expectedVersion.equals(entity.getVersion())) {
            throw new BusinessException(
                    HTTP_CONFLICT_CODE,
                    "项目已被其他请求并发修改，乐观锁版本冲突 id=" + id
                            + ", expectedVersion=" + expectedVersion
                            + ", actualVersion=" + entity.getVersion()
            );
        }

        // 4. 将新字段写入受管实体并立即刷盘，由 Hibernate @Version 自动追加版本条件并将 version 递增 1
        applyProjectFields(entity, req);
        ProjectEntity saved = projectRepository.saveAndFlush(entity);
        // 5. 刷盘确认无冲突后再清除缓存并广播进程内刷新事件
        cacheManager.evictResumeBundle();
        publishLocalResumeUpdated("project_updated:" + saved.getSlug());
        // 转换为对外只读 ProjectDto 返回
        return toProjectDto(saved);
    }

    /**
     * 【作用与原理】按主键删除项目作品：先调用 {@code existsById} 确认记录存在（否则抛 404，避免 Spring Data JPA 对不存在主键静默成功），
     * 再执行删除、清除缓存并广播刷新事件。同时供 REST 接口与 {@code ResumeModuleApi#deleteProject} 共用。
     *
     * @param id 待删除项目的主键 ID（对应列 {@code resume.t_project.id}，源自 {@code ResumeController#deleteProject} 或 {@code AdminGatewayService}）
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#deleteProject(Long)` 跨模块删除契约。
    @Override
    // 【注解】@AuditLog：记录删除项目作品的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "删除项目作品（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务保护存在性校验与删除。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(
            // 待删除项目主键 ID（对应列 `resume.t_project.id`，类型为 JDK Long，源自 `ResumeController#deleteProject` 或 `AdminGatewayService.java`）
            Long id
    ) {
        // 先检查主键是否存在，避免 JPA `deleteById` 对不存在记录静默返回 200 误导调用方
        if (!projectRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        // 执行删除操作
        projectRepository.deleteById(id);
        // 清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地刷新事件
        publishLocalResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【分区】五、技能条目全套 CRUD、JPQL 动态条件筛选与 GROUP BY 聚合统计报表
    // =========================================================================

    /**
     * 【作用与原理】规范化可选分类参数（将 {@code null} 或纯空格统一转为 {@code null}，有效分类去除首尾空格），
     * 调用 {@link SkillRepository#searchByCondition} 执行 JPQL 可选多条件过滤。
     *
     * @param category 可选技能分类精准匹配条件（源自 {@code ResumeController#listSkills} 的 {@code ?category=...}）
     * @param minProficiency 可选最低熟练度下限（源自 {@code ResumeController#listSkills} 的 {@code ?minProficiency=...}）
     * @return 符合筛选条件的有序只读 {@link SkillDto} 列表
     */
    // 【注解】@Transactional(readOnly = true)：开启只读事务执行 JPQL 条件筛选查询。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(
            // 可选技能分类筛选条件（对应列 `resume.t_skill.category`，类型为可空 JDK String，源自 `ResumeController#listSkills`）
            String category,
            // 可选最低熟练度下限（对应列 `resume.t_skill.proficiency`，类型为可空 JDK Integer，源自 `ResumeController#listSkills`）
            Integer minProficiency
    ) {
        // 将空白字符串统一整理为 null，使 JPQL `(:category IS NULL OR s.category = :category)` 放行逻辑稳定
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        // 执行 JPQL 查询并逐条转换为对外只读 SkillDto
        return skillRepository.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    /**
     * 【作用与原理】按主键查询单条技能条目，未找到时抛出 HTTP 404 {@link BusinessException}。
     *
     * @param id 待查询技能主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#getSkillById}）
     * @return 命中的只读 {@link SkillDto}
     */
    // 【注解】@Transactional(readOnly = true)：开启只读事务按主键读取技能。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(
            // 技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#getSkillById` 或单元测试）
            Long id
    ) {
        // 按主键查库，未命中时抛出 404 业务异常
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        // 转换为对外只读 SkillDto 返回
        return toSkillDto(entity);
    }

    /**
     * 【作用与原理】新增一条技能条目，经 {@code SkillRepository#save} 写入并获取回填自增主键后的受管实体，随后清缓存并广播刷新事件。
     *
     * @param req 经过 {@code @Valid} 校验的新增技能请求对象（定义于同模块 {@code dto/UpsertSkillRequest.java}）
     * @return 包含回填后自增主键的只读 {@link SkillDto}
     */
    // 【注解】@AuditLog：记录新增技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "新增技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务保护技能保存。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(
            // 新增技能请求对象，类型 `UpsertSkillRequest` 定义于 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java`
            UpsertSkillRequest req
    ) {
        // 实例化新技能实体并复制请求字段
        SkillEntity entity = new SkillEntity();
        applySkillFields(entity, req);
        // JPA save 发出 INSERT 并返回带数据库自增主键的受管实体（对比 MyBatis 原地回填入参 id）
        SkillEntity saved = skillRepository.save(entity);
        // 清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地刷新事件
        publishLocalResumeUpdated("skill_created:" + saved.getId());
        // 转换为对外只读 SkillDto 返回
        return toSkillDto(saved);
    }

    /**
     * 【作用与原理】按主键查出受管 {@code SkillEntity}（不存在抛 404），修改字段后交由 {@code save()} 触发 Hibernate 脏检查 {@code UPDATE}，
     * 随后清除缓存并发布本地刷新事件。
     *
     * @param id 待修改技能主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#updateSkill}）
     * @param req 经过 {@code @Valid} 校验的技能更新请求对象（定义于同模块 {@code dto/UpsertSkillRequest.java}）
     * @return 更新成功后的只读 {@link SkillDto}
     */
    // 【注解】@AuditLog：记录更新技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "更新技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务，使受管实体在事务内完成脏检查更新。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(
            // 待更新技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#updateSkill`）
            Long id,
            // 技能更新请求对象，类型 `UpsertSkillRequest` 定义于 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java`
            UpsertSkillRequest req
    ) {
        // 先按主键查出受管实体（比 MyBatis 单条动态 UPDATE 多一次 SELECT），不存在时抛 404
        SkillEntity entity = skillRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        // 原地覆盖可变字段并保存
        applySkillFields(entity, req);
        SkillEntity saved = skillRepository.save(entity);
        // 清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地刷新事件
        publishLocalResumeUpdated("skill_updated:" + saved.getId());
        // 转换为对外只读 SkillDto 返回
        return toSkillDto(saved);
    }

    /**
     * 【作用与原理】先检查技能主键是否存在（不存在抛 404），再按主键删除、清除缓存并广播刷新事件。
     *
     * @param id 待删除技能主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#deleteSkill}）
     */
    // 【注解】@AuditLog：记录删除技能条目的审计日志与耗时。
    @AuditLog(module = "resume-jpa", action = "删除技能条目（JPA）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启读写事务保护存在性检查与删除。
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(
            // 待删除技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#deleteSkill` 或单元测试）
            Long id
    ) {
        // 先确认记录存在，避免 JPA 对不存在主键静默成功
        if (!skillRepository.existsById(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        // 删除数据库记录
        skillRepository.deleteById(id);
        // 清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地刷新事件
        publishLocalResumeUpdated("skill_deleted:" + id);
    }

    /**
     * 【作用与原理】调用 {@link SkillRepository#aggregateByCategory} 执行 JPQL {@code GROUP BY} 闭式接口投影查询，
     * 在 Java 层经 [#roundToOneDecimal(Double)] 统一将平均熟练度四舍五入保留 1 位小数，并结合项目计数组装 {@link ResumeAnalyticsDto}。
     * 【对比学习】与 {@code spring/svc_resume_mybatis/.../ResumeMybatisService.java} 的 {@code getAnalytics()} 返回完全相同的字段结构与数值精度。
     *
     * @return 包含技能总数、项目总数、精选项目数与分类统计列表的只读 {@link ResumeAnalyticsDto}
     */
    // 【注解】@AuditLog：记录聚合报表查询耗时，便于与 MyBatis 原生 `GROUP BY` 对比。
    @AuditLog(module = "resume-jpa", action = "查询简历聚合分析统计（JPA JPQL）")
    // 【注解】@Transactional(readOnly = true)：在同一个只读事务中连续执行 4 次聚合查询，保证统计口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        // 统计技能总条数
        long totalSkills = skillRepository.count();
        // 把 Spring Data 接口投影转换为对外不可变 SkillCategoryStatDto，并统一保留 1 位小数
        List<SkillCategoryStatDto> categoryStats = skillRepository.aggregateByCategory()
                .stream()
                .map(stat -> new SkillCategoryStatDto(
                        stat.getCategory(),
                        stat.getSkillCount(),
                        roundToOneDecimal(stat.getAvgProficiency()),
                        stat.getMaxProficiency()
                ))
                .toList();
        // 统计项目总条数与精选高亮项目数
        long totalProjects = projectRepository.count();
        long highlightedProjects = projectRepository.countByHighlightTrue();
        // 组装并返回对外只读统计报表（定义于 lib_common/.../ResumeContracts.java）
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【分区】六、内部字段复制、分隔文本拆装、实体转 DTO 与本地事件广播辅助方法
    // =========================================================================

    // 将请求入参字段统一复制到受管或新建的 `ProjectEntity`（不触碰服务端控制的 id、createdAt 与 @Version version）
    private void applyProjectFields(
            // 目标项目实体对象（定义于同模块 `entity/ProjectEntity.java`）
            ProjectEntity entity,
            // 经过校验的项目请求对象（定义于同模块 `dto/UpsertProjectRequest.java`）
            UpsertProjectRequest req
    ) {
        entity.setSlug(req.slug());
        entity.setTitle(req.title());
        entity.setSubtitle(req.subtitle());
        entity.setCategory(req.category());
        entity.setSummary(req.summary());
        entity.setContent(req.content());
        entity.setCoverUrl(req.coverUrl());
        // 空安全处理：未传技术栈列表时存空串，非空时以英文逗号拼接存入 `tech_stack_csv` 列
        entity.setTechStackCsv(req.techStack() == null ? "" : String.join(",", req.techStack()));
        entity.setRepoUrl(req.repoUrl());
        entity.setDemoUrl(req.demoUrl());
        entity.setHighlight(req.highlight());
        entity.setDisplayOrder(req.displayOrder());
    }

    // 将请求入参字段统一复制到受管或新建的 `SkillEntity`（不触碰主键 id）
    private void applySkillFields(
            // 目标技能实体对象（定义于同模块 `entity/SkillEntity.java`）
            SkillEntity entity,
            // 经过校验的技能请求对象（定义于同模块 `dto/UpsertSkillRequest.java`）
            UpsertSkillRequest req
    ) {
        entity.setCategory(req.category());
        entity.setName(req.name());
        entity.setProficiency(req.proficiency());
        entity.setSummary(req.summary());
        entity.setDisplayOrder(req.displayOrder());
    }

    // 将受管 JPA 实体 `ProfileEntity` 转为对外只读 `ProfileDto`（隔离持久化上下文与内部 `updatedAt` 字段）
    private ProfileDto toProfileDto(
            // 个人档案 JPA 实体（定义于同模块 `entity/ProfileEntity.java`）
            ProfileEntity e
    ) {
        return new ProfileDto(
                e.getId(), e.getFullName(), e.getHeadline(), e.getBio(),
                e.getLocation(), e.getEmail(), e.getGithubUrl(), e.getAvatarModelUrl(), e.isOpenToWork()
        );
    }

    // 将受管 JPA 实体 `ExperienceEntity` 转为对外只读 `ExperienceDto`（按转义竖线 `\\|` 拆分亮点列表）
    private ExperienceDto toExperienceDto(
            // 履历时间线 JPA 实体（定义于同模块 `entity/ExperienceEntity.java`）
            ExperienceEntity e
    ) {
        // 正则表达式中 `|` 代表逻辑“或”，必须写 `"\\|"` 按字面竖线拆分
        List<String> highlights = splitByDelimiter(e.getHighlightsCsv(), "\\|");
        return new ExperienceDto(
                e.getId(), e.getPeriod(), e.getOrganization(), e.getRole(),
                e.getIcon(), highlights, e.getCameraPreset(), e.getDisplayOrder()
        );
    }

    // 将受管 JPA 实体 `SkillEntity` 转为对外只读 `SkillDto`
    private SkillDto toSkillDto(
            // 技能条目 JPA 实体（定义于同模块 `entity/SkillEntity.java`）
            SkillEntity e
    ) {
        return new SkillDto(e.getId(), e.getCategory(), e.getName(), e.getProficiency(), e.getSummary(), e.getDisplayOrder());
    }

    // 将受管 JPA 实体 `ProjectEntity` 转为对外只读 `ProjectDto`（按逗号拆回技术栈列表并隐藏内部 `version`/`createdAt`）
    private ProjectDto toProjectDto(
            // 项目作品 JPA 实体（定义于同模块 `entity/ProjectEntity.java`）
            ProjectEntity e
    ) {
        List<String> techStack = splitByDelimiter(e.getTechStackCsv(), ",");
        return new ProjectDto(
                e.getId(), e.getSlug(), e.getTitle(), e.getSubtitle(), e.getCategory(),
                e.getSummary(), e.getContent(), e.getCoverUrl(), techStack,
                e.getRepoUrl(), e.getDemoUrl(), e.isHighlight(), e.getDisplayOrder()
        );
    }

    // 通用分隔字符串拆分辅助方法：空值或纯空白返回空列表，非空按正则切分、去空白并过滤空项
    private List<String> splitByDelimiter(
            // 数据库读取出的原始拼接字符串（来源于 `ExperienceEntity#highlightsCsv` 或 `ProjectEntity#techStackCsv`）
            String raw,
            // 传给 `String#split` 的正则表达式分隔符（履历亮点传 `"\\|"`，项目技术栈传 `","`）
            String regex
    ) {
        // 防御 null 与纯空白，避免 `"".split(",")` 返回含一个空串的列表
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(regex))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    // 统一广播进程内 `ResumeUpdatedLocalEvent`（定义于 lib_common/.../event/ResumeUpdatedLocalEvent.java），
    // 由同进程 `spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java` 的 `@EventListener` 监听消费
    private void publishLocalResumeUpdated(
            // 本次变更原因摘要字符串（如 `"project_updated:jaxp-monorepo"`），写入事件 `reason` 字段供日志追踪
            String reason
    ) {
        applicationEventPublisher.publishEvent(ResumeUpdatedLocalEvent.of(MODULE_NAME, reason));
    }

    // 将 JPQL `AVG` 返回的原始双精度均值四舍五入保留 1 位小数，保证与 MyBatis SQL `ROUND(CAST(AVG(...) AS NUMERIC), 1)` 精度一致
    private double roundToOneDecimal(
            // 来自 `SkillRepository.SkillCategoryAggregateProjection#getAvgProficiency()` 的可空双精度平均值
            Double value
    ) {
        // 空分组或空值防御，返回 0.0 避免自动拆箱空指针
        if (value == null) {
            return 0.0;
        }
        // 放大 10 倍取整再除以 10.0，精确保留 1 位小数
        return Math.round(value * 10.0) / 10.0;
    }
}
