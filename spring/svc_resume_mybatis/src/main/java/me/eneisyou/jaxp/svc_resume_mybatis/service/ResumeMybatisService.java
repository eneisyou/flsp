// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的业务逻辑（Service）包下
package me.eneisyou.jaxp.svc_resume_mybatis.service;

// 引入 Lombok 必需参数构造器注解，为所有 private final 依赖字段生成单参构造器供 Spring 自动注入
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
// 引入不可变简历聚合统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入不可变技能分类统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillCategoryStatDto;
// 引入不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入进程内简历变更本地事件（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java）
import me.eneisyou.jaxp.lib_common.event.ResumeUpdatedLocalEvent;
// 引入可预期业务异常类（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
// 引入标准业务错误码枚举（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/ErrorCode.java）
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
// 引入个人档案 HTTP 请求入参 record（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProfileRequest;
// 引入项目作品 HTTP 请求入参 record（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProjectRequest;
// 引入技能条目 HTTP 请求入参 record（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertSkillRequest;
// 引入履历时间线实体类（同模块 entity/ExperienceEntity.java）
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ExperienceEntity;
// 引入个人档案实体类（同模块 entity/ProfileEntity.java）
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ProfileEntity;
// 引入项目作品实体类（同模块 entity/ProjectEntity.java）
import me.eneisyou.jaxp.svc_resume_mybatis.entity.ProjectEntity;
// 引入技能条目实体类（同模块 entity/SkillEntity.java）
import me.eneisyou.jaxp.svc_resume_mybatis.entity.SkillEntity;
// 引入声明式缓存管理组件（同模块 manager/ResumeCacheManager.java）
import me.eneisyou.jaxp.svc_resume_mybatis.manager.ResumeCacheManager;
// 引入履历表 MyBatis Mapper 动态代理接口（同模块 mapper/ExperienceMapper.java）
import me.eneisyou.jaxp.svc_resume_mybatis.mapper.ExperienceMapper;
// 引入档案表 MyBatis Mapper 动态代理接口（同模块 mapper/ProfileMapper.java）
import me.eneisyou.jaxp.svc_resume_mybatis.mapper.ProfileMapper;
// 引入项目表 MyBatis Mapper 动态代理接口（同模块 mapper/ProjectMapper.java）
import me.eneisyou.jaxp.svc_resume_mybatis.mapper.ProjectMapper;
// 引入技能表 MyBatis Mapper 动态代理接口（同模块 mapper/SkillMapper.java）
import me.eneisyou.jaxp.svc_resume_mybatis.mapper.SkillMapper;
// 引入 Spring 容器进程内事件发布器，用于写库后广播 ResumeUpdatedLocalEvent
import org.springframework.context.ApplicationEventPublisher;
// 引入 Spring 业务层组件注册注解
import org.springframework.stereotype.Service;
// 引入 Spring 声明式数据库事务注解
import org.springframework.transaction.annotation.Transactional;

// 引入 JDK UTC 时间戳类，用于记录档案更新时间和项目创建时间
import java.time.Instant;
// 引入 JDK 数组工具类，用于流式拆分逗号/竖线分隔字符串
import java.util.Arrays;
// 引入 JDK List 集合接口
import java.util.List;
// 引入 JDK Optional 容器类
import java.util.Optional;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版简历业务核心服务层（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 业务逻辑（Service）层。
 * - 【作用与原理】
 *   同时承担两个入口的真实业务执行：
 *   1. 外部 REST 接口入口：供同模块 {@code controller/ResumeController.java} 调用，完成首屏聚合查询、档案修改、项目增删改查（含手写 CAS 乐观锁）、
 *      技能动态筛选与增删改查以及原生 {@code GROUP BY} 统计报表；
 *   2. 进程内模块契约入口：实现 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}，
 *      供同进程 {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java} 和
 *      {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java} 直接通过 Java 方法调用，严禁走回环 HTTP。
 *   所有数据库写操作成功后都会按固定顺序执行两件事：
 *   - 调用 {@link ResumeCacheManager#evictResumeBundle()} 清空 Redis/内存中的首屏整包缓存；
 *   - 调用 [#publishLocalResumeUpdated(String)] 发布进程内 {@link ResumeUpdatedLocalEvent}，通知同进程
 *     {@code spring/svc_twin_vt/.../TwinKnowledgeService.java} 刷新其本地降级快照。
 * - 【依赖来源】
 *   由 Lombok {@code @RequiredArgsConstructor} 生成 6 参数构造器，Spring 自动注入：
 *   - 4 个 MyBatis {@code @Mapper} 动态代理 Bean（{@link ProfileMapper}、{@link ExperienceMapper}、{@link ProjectMapper}、{@link SkillMapper}），由 {@code mybatis-spring-boot-starter} 自动注册；
 *   - {@link ResumeCacheManager}：同模块 {@code manager/ResumeCacheManager.java}；
 *   - {@link ApplicationEventPublisher}：Spring 容器内置事件发布接口。
 * - 【对比学习】与对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 对比的 3 处关键差异：
 *   1. 新增回填主键：MyBatis 依靠 {@code @Options(useGeneratedKeys = true)} 原地把数据库自增 ID 写回入参实体；JPA 依靠 {@code save()} 返回持久化后的受管实体；
 *   2. 技能更新与删除：MyBatis 直接发一条 {@code UPDATE}/{@code DELETE} SQL 并凭受影响行数是否为 {@code 0} 判断 404，比 JPA 先 {@code findById} 再写少一次数据库往返；
 *   3. 项目并发乐观锁：MyBatis 调用 {@link ProjectMapper#updateWithOptimisticLock} 执行手写 <code>WHERE id = #{id} AND version = #{version}</code>，
 *      受影响行数为 {@code 0} 时手动抛出 HTTP 409 {@link BusinessException}；JPA 则依赖 {@code @Version} 由 Hibernate 抛出 {@code ObjectOptimisticLockingFailureException} 再由全局异常处理器转 409。
 */
// 【注解】@Service（来自 Spring Framework）：
//   1. 作用与效果：把本类注册为 Spring 单例业务 Bean，使其可被 `@Transactional` 事务代理、`AuditAspect` 切面代理包裹，并作为 `ResumeModuleApi` 的唯一实现注入同进程其他模块。
//   2. 等效替代：`@Component`（`@Service` 本身以 `@Component` 为元注解，运行时装配机制完全相同）；使用 `@Service` 能清晰标明业务逻辑层职责。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   1. 作用与效果：自动生成接收下方全部 6 个 `private final` 字段的构造器，由 Spring 唯一构造器规则自动完成依赖注入。
//   2. 等效替代：手工编写 6 参数构造器；不建议使用字段 `@Autowired` 注入，以免破坏字段 `final` 不可变性。
@RequiredArgsConstructor
public class ResumeMybatisService implements ResumeModuleApi {

    // 当前模块标识常量，作为进程内事件 ResumeUpdatedLocalEvent 的 sourceModule 来源标记
    private static final String MODULE_NAME = "svc_resume_mybatis";

    // HTTP 409 Conflict 状态码常量：手写 CAS 乐观锁更新返回受影响行数 0 时填入 BusinessException，提示调用方刷新最新版本后重试
    private static final int HTTP_CONFLICT_CODE = 409;

    // =========================================================================
    // 【分区】一、构造器注入依赖（4 个 MyBatis Mapper 动态代理 + 缓存管理 + 进程内事件发布）
    // =========================================================================

    // 个人档案表 `resume.t_profile` 数据访问代理（同模块 mapper/ProfileMapper.java）
    private final ProfileMapper profileMapper;
    // 履历时间线表 `resume.t_experience` 数据访问代理（同模块 mapper/ExperienceMapper.java）
    private final ExperienceMapper experienceMapper;
    // 精选项目表 `resume.t_project` 数据访问代理（同模块 mapper/ProjectMapper.java）
    private final ProjectMapper projectMapper;
    // 技能条目表 `resume.t_skill` 数据访问代理（同模块 mapper/SkillMapper.java）
    private final SkillMapper skillMapper;
    // 独立声明式缓存管理 Bean（同模块 manager/ResumeCacheManager.java），隔离拆分以防类内自调用导致 @Cacheable 失效
    private final ResumeCacheManager cacheManager;
    // Spring 内置进程内事件发布器，用于发布 `lib_common/.../event/ResumeUpdatedLocalEvent.java`
    private final ApplicationEventPublisher applicationEventPublisher;

    // =========================================================================
    // 【分区】二、首屏完整简历聚合查询（走独立缓存组件，未命中时查 4 张表）
    // =========================================================================

    /**
     * 【作用与原理】优先从 {@link ResumeCacheManager} 读取缓存键 {@code resumeBundle::default}；
     * 缓存命中时零 SQL 直接返回，未命中时执行 Lambda 回调顺序查询 4 张表组装 {@link ResumeBundleDto} 并自动回填缓存。
     * 【数据流向】{@code ResumeCacheManager}（未命中时查 4 个 Mapper） -&gt; 实体转不可变 DTO -&gt; {@link ResumeBundleDto}。
     *
     * @return 包含个人档案、履历列表、技能列表和项目列表的完整简历聚合数据包
     */
    // 【注解】@Override（Java 标准注解）：编译期校验本方法严格实现 `ResumeModuleApi#getBundle()` 契约签名，防止接口变更后遗漏。
    @Override
    // 【注解】@AuditLog（自定义注解，定义于 `lib_common/.../annotation/AuditLog.java`）：
    //   1. 作用与效果：被 `spring/lib_config/.../aspect/AuditAspect.java` 环绕拦截，自动记录模块名、操作名、执行耗时与成功/异常结果日志。
    //   2. 等效替代：在每个业务方法首尾手工写 `System.nanoTime()` 和 `log.info(...)`；使用切面注解可避免日志样板代码侵入业务逻辑。
    @AuditLog(module = "resume-mybatis", action = "加载完整简历聚合数据")
    // 【注解】@Transactional(readOnly = true)（来自 Spring Transactions）：
    //   1. 作用与效果：开启只读 JDBC 事务，使 4 次查询复用同一数据库连接并保持一致的只读视图，同时提示底层驱动/连接池按只读优化。
    //   2. 等效替代：使用 `TransactionTemplate` 编程式事务并调用 `setReadOnly(true)`；声明式注解更简洁统一。
    @Transactional(readOnly = true)
    public ResumeBundleDto getBundle() {
        // 外部调用独立 Bean `cacheManager`，确保经过 Spring Cache 动态代理；仅缓存未命中时才会执行内部 Lambda 回源查库
        return cacheManager.getOrLoadBundle(() -> {
            // 读取个人档案（直接复用下方 getProfile 逻辑，空表时统一抛 404 BusinessException）
            ProfileDto profile = getProfile();
            // 查询有序履历实体列表并逐条转换为对外只读 ExperienceDto（含竖线亮点拆分）
            List<ExperienceDto> experiences = experienceMapper.findAllOrdered()
                    .stream().map(this::toExperienceDto).toList();
            // 查询有序技能实体列表并逐条转换为对外只读 SkillDto
            List<SkillDto> skills = skillMapper.findAllOrdered()
                    .stream().map(this::toSkillDto).toList();
            // 查询有序项目实体列表并逐条转换为对外只读 ProjectDto（含逗号技术栈拆分）
            List<ProjectDto> projects = projectMapper.findAllOrdered()
                    .stream().map(this::toProjectDto).toList();
            // 组装并返回不可变四表聚合数据包（定义于 lib_common/.../ResumeContracts.java）
            return new ResumeBundleDto(profile, experiences, skills, projects);
        });
    }

    // =========================================================================
    // 【分区】三、个人档案读取与更新（显式区分首次插入与按主键定向更新）
    // =========================================================================

    /**
     * 【作用与原理】读取 {@code resume.t_profile} 中按主键升序排列的第一条个人档案，记录不存在时抛出 HTTP 404 {@link BusinessException}。
     *
     * @return 对外只读个人档案 {@link ProfileDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#getProfile()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取单条档案；等效于编程式只读 `TransactionTemplate`。
    @Transactional(readOnly = true)
    public ProfileDto getProfile() {
        // 查询第一条档案记录，表为空时立即抛出带 ErrorCode.NOT_FOUND（404）的可预期业务异常
        ProfileEntity entity = profileMapper.findFirstOrdered()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "个人档案尚未初始化"));
        // 将可变持久化实体转换为对外只读 ProfileDto 返回
        return toProfileDto(entity);
    }

    /**
     * 【作用与原理】新增或更新站主个人档案：表为空时调用 {@code ProfileMapper#insert} 插入并回填自增主键，
     * 已有记录时调用 {@code ProfileMapper#updateById} 定向更新；写库成功后清空简历整包缓存并发布进程内刷新事件。
     * 【避坑提醒】Spring 默认 {@code @Transactional} 仅遇到 {@code RuntimeException} 和 {@code Error} 才回滚，
     * 显式写 {@code rollbackFor = Exception.class} 能保证任何受检异常同样触发事务回滚。
     *
     * @param req 经过 {@code @Valid} 校验的更新档案请求对象（定义于同模块 {@code dto/UpsertProfileRequest.java}）
     * @return 落库后的最新个人档案 {@link ProfileDto}
     */
    // 【注解】@AuditLog：由 `spring/lib_config/.../AuditAspect.java` 记录档案更新操作耗时与结果。
    @AuditLog(module = "resume-mybatis", action = "更新个人档案")
    // 【注解】@Transactional(rollbackFor = Exception.class)（来自 Spring Transactions）：
    //   1. 作用与效果：开启读写 JDBC 事务，所有受检与非受检异常均回滚数据库修改，确保查询与插入/更新的原子性。
    //   2. 等效替代：编程式 `TransactionTemplate` 在 `catch (Exception e)` 中手动调用 `status.setRollbackOnly()`。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(
            // 更新个人档案请求入参，类型 `UpsertProfileRequest` 定义于 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProfileRequest.java`，
            // 来自 `ResumeController#updateProfile` 或下方重载方法 `updateProfile(UpdateProfileCommand)`
            UpsertProfileRequest req
    ) {
        // 先查询库中是否已经存在档案记录，用于决定走首次 INSERT 还是已有主键 UPDATE
        Optional<ProfileEntity> existing = profileMapper.findFirstOrdered();
        // 使用 Lombok 生成的 Builder 按字段名组装待入库实体，避免多参数位置传错
        ProfileEntity entity = ProfileEntity.builder()
                // 若已有记录则复用原主键 ID，空表时设为 null 交由数据库自增生成
                .id(existing.map(ProfileEntity::getId).orElse(null))
                // 写入姓名
                .fullName(req.fullName())
                // 写入个人职业定位标题
                .headline(req.headline())
                // 写入个人简介正文
                .bio(req.bio())
                // 写入所在城市及办公模式
                .location(req.location())
                // 写入公开联系邮箱
                .email(req.email())
                // 写入 GitHub 主页链接
                .githubUrl(req.githubUrl())
                // 写入 3D 形象模型地址
                .avatarModelUrl(req.avatarModelUrl())
                // 写入是否开放求职沟通开关
                .openToWork(req.openToWork())
                // 使用服务器当前 UTC 时间作为最后更新时间，避免信任客户端时钟
                .updatedAt(Instant.now())
                // 完成实体构建
                .build();

        // 与 JPA `save()` 自动判别不同，MyBatis 显式分支：空表走 INSERT 回填主键，已有记录走定向 UPDATE
        if (entity.getId() == null) {
            // 插入新记录，MyBatis `@Options(useGeneratedKeys = true)` 会将自增主键原地写回 `entity.id`
            profileMapper.insert(entity);
        } else {
            // 按既有主键定向更新全部可编辑列
            profileMapper.updateById(entity);
        }

        // 先写数据库成功、再清缓存，避免事务失败时误删有效缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地事件，通知同进程 `spring/svc_twin_vt/.../TwinKnowledgeService.java` 清理降级快照
        publishLocalResumeUpdated("profile_updated:" + entity.getId());
        // 返回包含真实主键与最新字段的只读 DTO
        return toProfileDto(entity);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link ResumeModuleApi#updateProfile(UpdateProfileCommand)}，
     * 供同进程管理后台 {@code spring/svc_admin_vendor/.../AdminGatewayService.java} 直接调用更新档案，无需经过 HTTP 网络。
     *
     * @param command 跨模块公共更新档案命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}）
     * @return 更新后的个人档案 {@link ProfileDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi` 跨模块写接口。
    @Override
    // 【注解】@AuditLog：区分记录“进程内模块契约”调用来源的审计日志。
    @AuditLog(module = "resume-mybatis", action = "更新个人档案（进程内模块契约）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：确保契约入口调用同样受全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public ProfileDto updateProfile(
            // 跨模块更新档案命令对象，类型 `ResumeModuleApi.UpdateProfileCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java`，
            // 由 `spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java` 传入
            UpdateProfileCommand command
    ) {
        // 将公共契约命令转换为本模块请求对象，复用同一套数据库写入、缓存清理与事件发布逻辑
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

    /**
     * 【作用与原理】按 {@code display_order ASC, id ASC} 查询全部精选项目列表，供 REST 接口与同进程 {@code ResumeModuleApi} 共用。
     *
     * @return 有序的只读 {@link ProjectDto} 列表
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#listProjects()`。
    @Override
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务查询项目全表。
    @Transactional(readOnly = true)
    public List<ProjectDto> listProjects() {
        // 查询全量有序项目实体并逐条转换为对外只读 ProjectDto
        return projectMapper.findAllOrdered()
                .stream().map(this::toProjectDto).toList();
    }

    /**
     * 【作用与原理】按 URL 唯一标识 {@code slug} 查询单条项目详情，未找到时抛出 HTTP 404 {@link BusinessException}。
     *
     * @param slug 项目唯一路径标识（源自 {@code ResumeController#getProjectBySlug} 的 {@code @PathVariable String slug}）
     * @return 命中的项目详情 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录按 `slug` 查询项目详情的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "查询单个项目详情")
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务按 `slug` 精准读取项目。
    @Transactional(readOnly = true)
    public ProjectDto getProjectBySlug(
            // 项目 URL 唯一标识（对应列 `resume.t_project.slug`，类型为 JDK String，源自 `ResumeController#getProjectBySlug` 或单元测试）
            String slug
    ) {
        // 按 slug 查询数据库，未命中时抛出 404 业务异常由 GlobalExceptionHandler 转为标准 JSON
        ProjectEntity entity = projectMapper.findBySlug(slug)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在: " + slug));
        // 转换为对外只读 ProjectDto 返回
        return toProjectDto(entity);
    }

    /**
     * 【作用与原理】按主键读取完整持久化实体（包含乐观锁版本号 {@code version}），主要供单元测试 {@code ResumeMybatisServiceTest.java}
     * 或内部排错流程核对数据库当前版本号使用。
     *
     * @param id 项目主键 ID（对应列 {@code resume.t_project.id}，由测试或内部调用方传入）
     * @return 包含最新 {@code version} 字段的 {@link ProjectEntity}
     */
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取项目实体及版本号。
    @Transactional(readOnly = true)
    public ProjectEntity getProjectEntityById(
            // 项目主键 ID（对应列 `resume.t_project.id`，类型为 JDK Long，由调用方或 `ResumeMybatisServiceTest.java` 传入）
            Long id
    ) {
        // 按主键查库，不存在时抛出 404 业务异常
        return projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));
    }

    /**
     * 【作用与原理】新增一条精选项目：先用 {@code ProjectMapper#existsBySlug} 预检唯一性（重复则抛 400），
     * 随后构造初始版本号为 {@code 0L} 的实体调用 {@code ProjectMapper#insert} 回填自增主键，最后清除缓存并广播本地更新事件。
     *
     * @param req 经过 {@code @Valid} 校验的新增项目请求对象（定义于同模块 {@code dto/UpsertProjectRequest.java}）
     * @return 包含回填后自增主键的只读 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录新增项目作品的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "新增项目作品（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务，保证查重与插入在同一个事务边界内完成。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(
            // 新增项目请求对象，类型 `UpsertProjectRequest` 定义于 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java`，
            // 来自 `ResumeController#createProject` 或下方重载方法 `createProject(CreateProjectCommand)`
            UpsertProjectRequest req
    ) {
        // 先执行轻量查重 SQL，若 `slug` 已被占用则提前返回清晰的 HTTP 400 提示，而不是等数据库抛唯一约束异常
        if (projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }
        // 构造待插入实体：id 传 null 由数据库自增，createdAt 取服务端当前 UTC 时间，乐观锁初始 version 设为 0L
        ProjectEntity entity = buildProjectEntity(null, req, Instant.now(), 0L);
        // 执行插入；`@Options(useGeneratedKeys = true)` 会将数据库自增主键原地回填到 `entity.id`
        projectMapper.insert(entity);
        // 写库成功后清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内更新事件，通知同进程数字分身模块刷新本地简历快照
        publishLocalResumeUpdated("project_created:" + entity.getSlug());
        // 转换为对外只读 ProjectDto 返回（含刚回填的真实 id）
        return toProjectDto(entity);
    }

    /**
     * 【作用与原理】进程内模块契约适配方法：实现 {@link ResumeModuleApi#createProject(CreateProjectCommand)}，
     * 供同进程管理后台 {@code spring/svc_admin_vendor/.../AdminGatewayService.java} 直接创建项目，避免回环 HTTP 调用。
     *
     * @param command 跨模块创建项目命令（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}）
     * @return 创建完成后的只读 {@link ProjectDto}
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi` 跨模块新增项目契约。
    @Override
    // 【注解】@AuditLog：区分记录进程内模块契约创建项目的审计日志。
    @AuditLog(module = "resume-mybatis", action = "新增项目作品（MyBatis 进程内模块契约）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：保证契约入口调用具备全异常回滚事务保护。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto createProject(
            // 跨模块新增项目命令，类型 `ResumeModuleApi.CreateProjectCommand` 定义于 `spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java`，
            // 由 `spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java` 传入
            CreateProjectCommand command
    ) {
        // 将跨模块命令转换为本模块请求对象，复用同一套查重、主键回填、清缓存和事件发布流程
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
     * 【作用与原理】执行手写 CAS SQL 乐观锁更新项目：
     * 1. 先按主键查出当前记录（不存在直接抛 404）；
     * 2. 如果修改了 {@code slug}，查重确认新 {@code slug} 未被其他项目占用（占用抛 400）；
     * 3. 确定待比对的版本号 {@code versionToMatch}（调用方显式传入则用传入值，未传则用刚查到的当前版本号），组装实体后调用
     *    {@link ProjectMapper#updateWithOptimisticLock} 执行原子 <code>UPDATE ... SET version = version + 1 WHERE id = #{id} AND version = #{version}</code>；
     * 4. 受影响行数为 {@code 0} 时说明数据库版本已变化，立即抛出 HTTP 409 {@link BusinessException} 阻止旧版本覆盖新版本；
     * 5. 更新成功后推进内存对象版本号、清除缓存并广播本地更新事件。
     * 【对比学习】与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 中
     * 借助 Hibernate {@code @Version} 自动抛 {@code ObjectOptimisticLockingFailureException} 形成对照。
     *
     * @param id 待修改项目的主键 ID（对应列 {@code resume.t_project.id}，源自 {@code ResumeController#updateProject} 的 {@code @PathVariable Long id}）
     * @param req 经过 {@code @Valid} 校验的项目更新请求对象（定义于同模块 {@code dto/UpsertProjectRequest.java}）
     * @param expectedVersion 可选的期望乐观锁版本号（源自查询参数 {@code ?expectedVersion=...}；为 {@code null} 时回退取当前数据库版本号）
     * @return 更新成功后的只读 {@link ProjectDto}
     */
    // 【注解】@AuditLog：记录手写 CAS 乐观锁更新项目的耗时与结果。
    @AuditLog(module = "resume-mybatis", action = "更新项目作品（MyBatis 手写 CAS 乐观锁）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务，保护存在性查询、查重与 CAS 更新。
    @Transactional(rollbackFor = Exception.class)
    public ProjectDto updateProject(
            // 待更新项目主键 ID（对应列 `resume.t_project.id`，类型为 JDK Long，源自 `ResumeController#updateProject` 的路径参数）
            Long id,
            // 项目更新请求对象，类型 `UpsertProjectRequest` 定义于 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java`
            UpsertProjectRequest req,
            // 调用方期望匹配的乐观锁版本号（对应列 `resume.t_project.version`，类型为可空 JDK Long，源自查询参数 `?expectedVersion=...`）
            Long expectedVersion
    ) {
        // 1. 先按主键查询当前项目快照，用于存在性校验、保留原 `createdAt` 和读取当前版本号
        ProjectEntity current = projectMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id));

        // 2. 若本次修改了 `slug`，必须检查新 `slug` 是否已被其他项目占用，提前返回清晰的 HTTP 400 提示
        if (!current.getSlug().equals(req.slug()) && projectMapper.existsBySlug(req.slug())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "项目 slug 已存在: " + req.slug());
        }

        // 3. 计算本次 CAS 比对使用的期望版本号：调用方显式传了则按客户端版本比对，未传则用刚查到的当前版本防止读写间隙被并发抢改
        long versionToMatch = (expectedVersion != null) ? expectedVersion : current.getVersion();
        // 组装待更新实体：保留原 `id` 与原 `createdAt`，填入待比对的 `versionToMatch`
        ProjectEntity toUpdate = buildProjectEntity(id, req, current.getCreatedAt(), versionToMatch);

        // 4. 执行核心 CAS 乐观锁 SQL：仅当数据库行同时满足 id 与 version 条件时才更新并原子把 version 加 1
        int affectedRows = projectMapper.updateWithOptimisticLock(toUpdate);
        // 若受影响行数为 0，说明期间已有并发请求抢先提交并推进了版本号，立刻抛出 HTTP 409 冲突异常
        if (affectedRows == 0) {
            throw new BusinessException(
                    HTTP_CONFLICT_CODE,
                    "项目已被其他请求并发修改，手写 CAS 乐观锁冲突 id=" + id
                            + ", expectedVersion=" + versionToMatch
                            + ", actualVersion=" + current.getVersion()
            );
        }

        // 5. 数据库已将 `version` 加 1，同步更新内存实体对象中的版本号保持一致
        toUpdate.setVersion(versionToMatch + 1);
        // 写库成功后清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内更新事件刷新同进程数字分身降级快照
        publishLocalResumeUpdated("project_updated:" + toUpdate.getSlug());
        // 返回更新后的只读 ProjectDto
        return toProjectDto(toUpdate);
    }

    /**
     * 【作用与原理】按主键直接删除项目作品：单条 {@code DELETE} 返回受影响行数 {@code 0} 时直接抛 404，省去前置 {@code SELECT} 查询；
     * 删除成功后清除首屏缓存并发布进程内刷新事件。同时供 REST 接口与 {@code ResumeModuleApi#deleteProject} 共用。
     *
     * @param id 待删除项目的主键 ID（对应列 {@code resume.t_project.id}，源自 {@code ResumeController#deleteProject} 或 {@code AdminGatewayService}）
     */
    // 【注解】@Override：声明实现 `ResumeModuleApi#deleteProject(Long)` 跨模块删除契约。
    @Override
    // 【注解】@AuditLog：记录删除项目作品的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "删除项目作品（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteProject(
            // 待删除项目主键 ID（对应列 `resume.t_project.id`，类型为 JDK Long，源自 `ResumeController#deleteProject` 或 `AdminGatewayService.java`）
            Long id
    ) {
        // 直接发一条 DELETE 并凭受影响行数判断记录是否存在，相比“先查再删”减少一次数据库往返
        int affectedRows = projectMapper.deleteById(id);
        // 未删除任何行说明主键不存在，立即抛出 HTTP 404 业务异常
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在 id=" + id);
        }
        // 删除成功后清空首屏整包缓存
        cacheManager.evictResumeBundle();
        // 广播进程内本地刷新事件
        publishLocalResumeUpdated("project_deleted:" + id);
    }

    // =========================================================================
    // 【分区】五、技能条目增删改查、动态 SQL 条件筛选与原生 GROUP BY 统计报表
    // =========================================================================

    /**
     * 【作用与原理】规范化可选分类参数（将 {@code null} 或纯空格统一转为 {@code null}，有效文本去除首尾空格），
     * 随后调用 {@link SkillMapper#searchByCondition} 执行 {@code <script><where><if>} 动态条件查询。
     *
     * @param category 可选技能分类精准匹配条件（源自 {@code ResumeController#listSkills} 的 {@code ?category=...}）
     * @param minProficiency 可选最低熟练度下限（源自 {@code ResumeController#listSkills} 的 {@code ?minProficiency=...}）
     * @return 符合条件的有序只读 {@link SkillDto} 列表
     */
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务执行技能动态筛选查询。
    @Transactional(readOnly = true)
    public List<SkillDto> listSkills(
            // 可选技能分类筛选条件（对应列 `resume.t_skill.category`，类型为可空 JDK String，源自 `ResumeController#listSkills`）
            String category,
            // 可选最低熟练度下限（对应列 `resume.t_skill.proficiency`，类型为可空 JDK Integer，源自 `ResumeController#listSkills`）
            Integer minProficiency
    ) {
        // 把纯空白分类统一归一化为 null，确保 `<if test="category != null and category != ''">` 正确跳过该过滤条件
        String normalizedCategory = (category == null || category.isBlank()) ? null : category.trim();
        // 执行动态 SQL 查询并将实体列表逐条转为对外只读 SkillDto
        return skillMapper.searchByCondition(normalizedCategory, minProficiency)
                .stream().map(this::toSkillDto).toList();
    }

    /**
     * 【作用与原理】按主键查询单条技能条目，未找到时抛出 HTTP 404 {@link BusinessException}。
     *
     * @param id 技能主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#getSkillById}）
     * @return 命中的只读 {@link SkillDto}
     */
    // 【注解】@Transactional(readOnly = true)：开启只读 JDBC 事务读取单条技能记录。
    @Transactional(readOnly = true)
    public SkillDto getSkillById(
            // 技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#getSkillById` 或单元测试）
            Long id
    ) {
        // 按主键查库，未命中时抛出 HTTP 404 业务异常
        SkillEntity entity = skillMapper.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id));
        // 转换为只读 SkillDto 返回
        return toSkillDto(entity);
    }

    /**
     * 【作用与原理】新增一条技能条目，通过 MyBatis 自增主键回填机制拿到数据库生成的主键，随后清缓存并发布本地刷新事件。
     *
     * @param req 经过 {@code @Valid} 校验的新增技能请求对象（定义于同模块 {@code dto/UpsertSkillRequest.java}）
     * @return 包含回填后自增主键的只读 {@link SkillDto}
     */
    // 【注解】@AuditLog：记录新增技能条目的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "新增技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护插入操作。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto createSkill(
            // 新增技能请求对象，类型 `UpsertSkillRequest` 定义于 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertSkillRequest.java`，
            // 来自 `ResumeController#createSkill` 或单元测试
            UpsertSkillRequest req
    ) {
        // 按字段名构造待插入的可变技能实体（主键 `id` 留空等待数据库自增回填）
        SkillEntity entity = SkillEntity.builder()
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 执行插入；`@Options(useGeneratedKeys = true)` 会在返回前把自增主键原地写入 `entity.id`
        skillMapper.insert(entity);
        // 写库成功后清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内本地事件通知数字分身刷新简历快照
        publishLocalResumeUpdated("skill_created:" + entity.getId());
        // 转换为只读 SkillDto 返回
        return toSkillDto(entity);
    }

    /**
     * 【作用与原理】使用 {@link SkillMapper#updateDynamic} 执行 {@code <script><set>} 动态更新 SQL，
     * 直接凭受影响行数是否为 {@code 0} 判定目标主键是否存在（不存在则抛 404），比 JPA 先查再改少一次数据库往返。
     *
     * @param id 待修改技能的主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#updateSkill}）
     * @param req 经过 {@code @Valid} 校验的技能更新请求对象（定义于同模块 {@code dto/UpsertSkillRequest.java}）
     * @return 更新成功后的只读 {@link SkillDto}
     */
    // 【注解】@AuditLog：记录使用动态 `<set>` SQL 更新技能条目的操作日志。
    @AuditLog(module = "resume-mybatis", action = "更新技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护技能更新。
    @Transactional(rollbackFor = Exception.class)
    public SkillDto updateSkill(
            // 待修改技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#updateSkill`）
            Long id,
            // 技能更新请求对象，类型 `UpsertSkillRequest` 定义于 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertSkillRequest.java`
            UpsertSkillRequest req
    ) {
        // 组装携带目标主键与新字段值的技能实体
        SkillEntity entity = SkillEntity.builder()
                .id(id)
                .category(req.category())
                .name(req.name())
                .proficiency(req.proficiency())
                .summary(req.summary())
                .displayOrder(req.displayOrder())
                .build();
        // 直接发一条动态 UPDATE SQL 并检查受影响行数，省去更新前多余的 SELECT 查询
        int affectedRows = skillMapper.updateDynamic(entity);
        // 受影响行数为 0 表示目标主键不存在，立即抛出 HTTP 404 业务异常
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        // 写库成功后清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内更新事件
        publishLocalResumeUpdated("skill_updated:" + id);
        // 返回更新后的只读 SkillDto
        return toSkillDto(entity);
    }

    /**
     * 【作用与原理】按主键直接删除技能条目，受影响行数为 {@code 0} 时抛出 404，删除成功后清缓存并发布本地刷新事件。
     *
     * @param id 待删除技能的主键 ID（对应列 {@code resume.t_skill.id}，源自 {@code ResumeController#deleteSkill}）
     */
    // 【注解】@AuditLog：记录删除技能条目的操作日志与耗时。
    @AuditLog(module = "resume-mybatis", action = "删除技能条目（MyBatis）")
    // 【注解】@Transactional(rollbackFor = Exception.class)：开启全异常回滚读写事务保护删除操作。
    @Transactional(rollbackFor = Exception.class)
    public void deleteSkill(
            // 待删除技能主键 ID（对应列 `resume.t_skill.id`，类型为 JDK Long，源自 `ResumeController#deleteSkill` 或单元测试）
            Long id
    ) {
        // 单条 DELETE 按主键删除并检查受影响行数
        int affectedRows = skillMapper.deleteById(id);
        // 未删除任何行说明主键不存在，抛出 HTTP 404 业务异常
        if (affectedRows == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "技能条目不存在 id=" + id);
        }
        // 清除首屏整包缓存
        cacheManager.evictResumeBundle();
        // 发布进程内刷新事件
        publishLocalResumeUpdated("skill_deleted:" + id);
    }

    /**
     * 【作用与原理】组合调用 {@link SkillMapper#countAll}、{@link SkillMapper#aggregateByCategory}（原生 {@code GROUP BY} 直接构造 Java {@code record}）、
     * {@link ProjectMapper#countAll} 和 {@link ProjectMapper#countByHighlightTrue}，汇总生成简历分析报表。
     *
     * @return 包含技能总数、项目总数、精选项目数与分类聚合统计列表的只读 {@link ResumeAnalyticsDto}
     */
    // 【注解】@AuditLog：记录聚合报表查询耗时，方便与 JPA 接口投影版本做性能对比。
    @AuditLog(module = "resume-mybatis", action = "查询简历聚合分析统计（MyBatis GROUP BY）")
    // 【注解】@Transactional(readOnly = true)：在同一个只读事务中连续执行 4 条统计查询，保持读视图口径一致。
    @Transactional(readOnly = true)
    public ResumeAnalyticsDto getAnalytics() {
        // 统计全表技能总条数
        long totalSkills = skillMapper.countAll();
        // 执行原生 GROUP BY 分组查询并直接映射为不可变 SkillCategoryStatDto 列表
        List<SkillCategoryStatDto> categoryStats = skillMapper.aggregateByCategory();
        // 统计全表项目作品总条数
        long totalProjects = projectMapper.countAll();
        // 统计精选高亮项目条数
        long highlightedProjects = projectMapper.countByHighlightTrue();
        // 组装并返回对外只读统计报表（定义于 lib_common/.../ResumeContracts.java）
        return new ResumeAnalyticsDto(totalSkills, totalProjects, highlightedProjects, categoryStats);
    }

    // =========================================================================
    // 【分区】六、内部事件广播、实体组装、分隔字符串拆分与 DTO 转换辅助方法
    // =========================================================================

    // 统一发布进程内 `ResumeUpdatedLocalEvent`（定义于 lib_common/.../event/ResumeUpdatedLocalEvent.java），
    // 由同进程 `spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java` 的 `@EventListener` 消费
    private void publishLocalResumeUpdated(
            // 本次变更原因摘要字符串（格式如 `"project_updated:jaxp-monorepo"`），写入事件对象的 `reason` 字段供日志追踪
            String reason
    ) {
        // 构造携带来源模块名、变更原因和当前时间戳的本地事件并通过 Spring 容器同步广播
        applicationEventPublisher.publishEvent(ResumeUpdatedLocalEvent.of(MODULE_NAME, reason));
    }

    // 将请求 DTO 与服务端控制的 id/createdAt/version 统一组装为持久化实体 ProjectEntity，供 createProject 和 updateProject 复用
    private ProjectEntity buildProjectEntity(
            // 项目主键 ID（新增时传 null，更新时传目标记录真实主键，对应列 `resume.t_project.id`）
            Long id,
            // 项目请求入参（定义于同模块 `dto/UpsertProjectRequest.java`）
            UpsertProjectRequest req,
            // 项目首次创建 UTC 时间戳（新增时取 `Instant.now()`，更新时保留数据库原有 `createdAt`）
            Instant createdAt,
            // CAS 乐观锁版本号（新增时固定传 `0L`，更新时传本次期望比对的版本号 `versionToMatch`）
            Long version
    ) {
        // 使用 Lombok Builder 逐字段构造 `ProjectEntity`（同模块 `entity/ProjectEntity.java`）
        return ProjectEntity.builder()
                .id(id)
                .slug(req.slug())
                .title(req.title())
                .subtitle(req.subtitle())
                .category(req.category())
                .summary(req.summary())
                .content(req.content())
                .coverUrl(req.coverUrl())
                // 将前端传入的技术栈字符串列表用英文逗号拼接存入 `tech_stack_csv` 列，未传时存空串避免后续拆分为 null
                .techStackCsv(req.techStack() == null ? "" : String.join(",", req.techStack()))
                .repoUrl(req.repoUrl())
                .demoUrl(req.demoUrl())
                .highlight(req.highlight())
                .displayOrder(req.displayOrder())
                .createdAt(createdAt)
                .version(version)
                .build();
    }

    // 将数据库可变实体 `ProfileEntity` 转换为对外只读 `ProfileDto`（屏蔽内部 `updatedAt` 字段）
    private ProfileDto toProfileDto(
            // 个人档案持久化实体（定义于同模块 `entity/ProfileEntity.java`）
            ProfileEntity e
    ) {
        // 逐字段复制构造不可变 record `ProfileDto`（定义于 `lib_common/.../ResumeContracts.java`）
        return new ProfileDto(
                e.getId(), e.getFullName(), e.getHeadline(), e.getBio(),
                e.getLocation(), e.getEmail(), e.getGithubUrl(), e.getAvatarModelUrl(), e.isOpenToWork()
        );
    }

    // 将数据库可变实体 `ExperienceEntity` 转换为对外只读 `ExperienceDto`（把竖线拼接亮点拆回列表）
    private ExperienceDto toExperienceDto(
            // 履历时间线持久化实体（定义于同模块 `entity/ExperienceEntity.java`）
            ExperienceEntity e
    ) {
        // 按正则 `\\|` 拆分 `highlights_csv` 列（竖线在正则中为元字符“或”，必须双反斜杠转义）
        List<String> highlights = splitByDelimiter(e.getHighlightsCsv(), "\\|");
        // 构造不可变 record `ExperienceDto`（定义于 `lib_common/.../ResumeContracts.java`）
        return new ExperienceDto(
                e.getId(), e.getPeriod(), e.getOrganization(), e.getRole(),
                e.getIcon(), highlights, e.getCameraPreset(), e.getDisplayOrder()
        );
    }

    // 将数据库可变实体 `SkillEntity` 转换为对外只读 `SkillDto`
    private SkillDto toSkillDto(
            // 技能条目持久化实体（定义于同模块 `entity/SkillEntity.java`）
            SkillEntity e
    ) {
        // 构造不可变 record `SkillDto`（定义于 `lib_common/.../ResumeContracts.java`）
        return new SkillDto(e.getId(), e.getCategory(), e.getName(), e.getProficiency(), e.getSummary(), e.getDisplayOrder());
    }

    // 将数据库可变实体 `ProjectEntity` 转换为对外只读 `ProjectDto`（把逗号拼接技术栈拆回列表，并隐藏内部 `version` 与 `createdAt`）
    private ProjectDto toProjectDto(
            // 项目作品持久化实体（定义于同模块 `entity/ProjectEntity.java`）
            ProjectEntity e
    ) {
        // 按英文逗号拆分 `tech_stack_csv` 列为干净的技术栈标签列表
        List<String> techStack = splitByDelimiter(e.getTechStackCsv(), ",");
        // 构造不可变 record `ProjectDto`（定义于 `lib_common/.../ResumeContracts.java`）
        return new ProjectDto(
                e.getId(), e.getSlug(), e.getTitle(), e.getSubtitle(), e.getCategory(),
                e.getSummary(), e.getContent(), e.getCoverUrl(), techStack,
                e.getRepoUrl(), e.getDemoUrl(), e.isHighlight(), e.getDisplayOrder()
        );
    }

    // 通用分隔字符串拆分辅助方法：空值或纯空白返回不可变空列表，否则按正则切分、去除每项首尾空格并过滤空项
    private List<String> splitByDelimiter(
            // 数据库读取出的原始拼接字符串（来源于 `ExperienceEntity#highlightsCsv` 或 `ProjectEntity#techStackCsv`）
            String raw,
            // 用于 `String#split` 的正则表达式分隔符（履历亮点传 `"\\|"`，项目技术栈传 `","`）
            String regex
    ) {
        // 防御空值与纯空白，避免 `"".split(",")` 产生包含一个空字符串的伪列表 `[""]`
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        // 流式切分、清洗首尾空格、过滤空白项并返回 Java 16+ 不可变 List
        return Arrays.stream(raw.split(regex))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
