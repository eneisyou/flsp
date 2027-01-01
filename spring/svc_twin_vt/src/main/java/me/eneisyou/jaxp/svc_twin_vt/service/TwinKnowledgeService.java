package me.eneisyou.jaxp.svc_twin_vt.service;

// 导入 Resilience4j 2.4.0 断路器注解，用于统计调用失败率、跳闸熔断并路由到 fallbackMethod
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
// 导入 Lombok 构造器生成注解，自动生成包含 final 字段的构造器以支持 Spring 构造器注入
import lombok.RequiredArgsConstructor;
// 导入 Lombok 日志注解，编译期自动生成 SLF4J log 字段
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的同进程简历域调用接口（定义于 lib_common/.../api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 导入简历域跨模块不可变 DTO（均定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 导入简历数据变更后的进程内本地事件（定义于 lib_common/.../event/ResumeUpdatedLocalEvent.java）
import me.eneisyou.jaxp.lib_common.event.ResumeUpdatedLocalEvent;
// 导入本模块的 Java 25 ScopedValue 请求追踪号上下文，在日志中自动输出当前请求的 traceId
import me.eneisyou.jaxp.svc_twin_vt.context.TwinTraceContext;
// 导入 Spring 进程内事件监听注解，用于接收简历写库后发布的 ResumeUpdatedLocalEvent 并清空内存降级快照
import org.springframework.context.event.EventListener;
// 导入 Spring Framework 7 内置原生重试注解（由 config/TwinResilienceConfig.java 的 @EnableResilientMethods 激活）
import org.springframework.resilience.annotation.Retryable;
// 导入 Spring 业务层组件注解，使容器为本类生成包含断路器与重试拦截器的动态代理 Bean
import org.springframework.stereotype.Service;

// 导入 Java 不可变列表工厂与无锁原子引用容器（用于线程安全地保存最近一次成功拉回的简历快照）
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 【文件定位】受断路器与 Spring 7 原生重试协同保护的简历知识源服务（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   专门负责通过同进程 Java 契约接口 {@link ResumeModuleApi} 读取最新全量简历，并在底层数据库或 Redis 出现故障时提供两级容错保护：
 *   1. <b>内层 Spring Framework 7 原生 `@Retryable`</b>：吸收短暂的数据库连接波动或缓存超时
 *      （首次调用失败后再重试最多 2 次，共计最多 3 次；首次退避 150ms、每次按 2.0 倍增长并叠加 ±30ms 随机抖动）；
 *   2. <b>外层 Resilience4j `@CircuitBreaker`</b>：按 {@code application.yml} 中 {@code resumeService} 规则统计滑动窗口失败率；
 *      当内层 3 次尝试全部失败后计入失败率并触发 [#fallbackResumeBundle(Throwable)]；一旦达到熔断阈值跳闸为 {@code OPEN}，
 *      后续请求由外层直接快速失败走降级，不再放进内层重试；
 *   3. <b>两级降级策略</b>：降级时优先返回内存原子引用 {@code lastKnownBundle} 中保留的最近一次实时简历，
 *      若进程启动后从未成功拉取过（或刚被 [#onResumeUpdated(ResumeUpdatedLocalEvent)] 清理），则返回内置静态默认简历，保证数字分身始终可用。
 * - 【对比学习】
 *   对照组 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java} 使用的是 Resilience4j {@code @Retry}，
 *   其在 {@code spring/app_jpa/src/main/resources/application.yml} 中配置 {@code max-attempts: 3} 表示“总尝试次数为 3 次”；
 *   而本模块使用的 Spring 7 {@code @Retryable(maxRetries = 2)} 表示“首次失败后再额外重试 2 次”，同样是 {@code 1 + 2 = 3} 次总尝试，阅读配置时切勿混淆。
 * - 【避坑提醒】
 *   1. 本类必须配合 {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java} 将 {@code beforeExistingAdvisors} 改为 {@code false}，
 *      确保执行链为“外层 Resilience4j {@code @CircuitBreaker} → 内层 Spring 7 {@code @Retryable} → 目标方法”，否则内层断路器会提前吞掉异常导致重试一次都不触发；
 *   2. [#loadResumeBundle()] 内部严禁自行 {@code try-catch} 吞掉异常，必须原样抛出异常才能让内层重试和外层断路器感知失败。
 * - 【多对多关联文件】
 *   * 下游同进程简历实现：{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}（实现 {@code ResumeModuleApi} 并发布 {@code ResumeUpdatedLocalEvent}）
 *   * 切面顺序配置：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/config/TwinResilienceConfig.java}
 *   * 断路器参数来源：{@code spring/app_mybatis/src/main/resources/application.yml}、{@code spring/svc_twin_vt/vmodel/d_put/resources/application.yml}
 *   * 上游调用方：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java}
 *   * 测试验证：{@code TwinVtChatServiceTest.java}、{@code TwinVtResilienceIntegrationTest.java}、{@code TwinVtRedisIT.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：编译期生成静态 SLF4J 日志字段 log，用于输出带 traceId 的降级告警和缓存清理记录。
//   等效说明：与手写 private static final Logger log = LoggerFactory.getLogger(TwinKnowledgeService.class) 完全等效。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：
//   作用与效果：将本类注册为业务层单例 Bean，使 Spring AOP 能为其生成外层 @CircuitBreaker + 内层 @Retryable 双重动态代理，并自动注册 @EventListener 事件监听器。
//   等效说明：底层与 @Component 等效，但 @Service 明确标识本类属于业务逻辑服务层（service/）。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：自动生成包含全部未初始化 final 字段（即 resumeModuleApi）的 public 构造器，Spring 自动通过该唯一构造器完成依赖注入（无需额外贴 @Autowired）。
//   等效说明：与手写 public TwinKnowledgeService(ResumeModuleApi resumeModuleApi) { this.resumeModuleApi = resumeModuleApi; } 完全等效。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    // =========================================================================
    // 【分区】数据源工具标识常量、跨模块契约依赖与内存降级快照引用
    // =========================================================================

    // 作用：标识本次问答使用了通过同进程 ResumeModuleApi 实时拉取到的最新简历数据（未降级），写入 TwinChatResponseDto.toolsUsed 返回给前端与测试断言
    public static final String TOOL_LIVE_RESUME = "resume_module_api.get_bundle";
    // 作用：标识本次问答触发了第一级降级，命中内存中缓存的最近一次成功简历快照（degraded = true）
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    // 作用：标识本次问答触发了第二级降级，命中代码内置的静态默认简历快照（degraded = true）
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    // 作用：同进程简历域契约接口依赖（接口定义在 lib_common/.../api/ResumeModuleApi.java）；
    // 在 app_mybatis 运行时由 Spring 注入 spring/svc_resume_mybatis/.../service/ResumeMybatisService 实例（测试时注入 @MockitoBean）。
    private final ResumeModuleApi resumeModuleApi;

    // 作用：使用无锁线程安全的 AtomicReference 缓存最近一次成功拉回的不可变 ResumeBundleDto；
    // 当同进程简历库暂时异常时，作为优先于静态默认数据的第一级高保真降级数据。
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    // =========================================================================
    // 【分区】受混合容错代理保护的简历拉取、两级降级兜底与进程内事件清缓存
    // =========================================================================

    /**
     * 【作用与原理】调用同进程 {@link ResumeModuleApi#getBundle()} 拉取最新简历聚合包；
     * 成功时同步刷新 {@code lastKnownBundle} 内存快照并返回非降级结果；
     * 若下游返回 {@code null} 或底层 PostgreSQL / Redis 抛出运行时异常，方法不自行捕获，直接抛出交由内层 {@code @Retryable} 重试和外层 {@code @CircuitBreaker} 统计熔断。
     *
     * @return 包含简历聚合数据、降级标志与数据源标识的 {@link KnowledgeSnapshot}
     */
    // 【注解】@CircuitBreaker（来自 Resilience4j 2.4.0）：
    //   作用与效果：绑定配置名 "resumeService"（定义于 spring/app_mybatis/src/main/resources/application.yml 与 vmodel/d_put/resources/application.yml）；
    //   经 config/TwinResilienceConfig.java 调整后处于外层：统计最近 6 次调用（至少 3 次）失败率达到 50% 即跳闸为 OPEN（持续 15 秒），
    //   无论是内层重试耗尽抛出的异常，还是 OPEN 状态直接拒绝抛出的 CallNotPermittedException，都统一路由到 fallbackResumeBundle 执行两级降级。
    //   等效说明：与编程式 CircuitBreaker.decorateSupplier(...) + try/catch 降级等效；声明式注解把容错策略与业务读取逻辑彻底解耦。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retryable（来自 Spring Framework 7，由 config/TwinResilienceConfig.java 的 @EnableResilientMethods 激活并固定在内层）：
    //   作用与效果：首次调用抛出异常后最多再重试 2 次（maxRetries = 2，总计最多 3 次尝试）；
    //   重试间隔从 150ms 起步（delay = 150），按 2.0 倍指数递增（multiplier = 2.0，即约 150ms、300ms），并叠加 30ms 随机抖动（jitter = 30）分散并发重试峰值。
    //   等效说明：总尝试次数等价于对照组 svc_twin_r4j 中 Resilience4j 的 @Retry(name = "resumeService") 配合 max-attempts: 3；
    //   选用 Spring 7 原生 @Retryable 无需额外维护 Resilience4j Retry 配置段，且原生支持随机抖动 jitter 参数。
    @Retryable(maxRetries = 2, delay = 150, multiplier = 2.0, jitter = 30)
    public KnowledgeSnapshot loadResumeBundle() {
        // 通过同进程 Java 接口直接拉取简历数据（生产对应 spring/svc_resume_mybatis/.../ResumeMybatisService#getBundle）
        ResumeBundleDto bundle = resumeModuleApi.getBundle();
        // 防御性校验：即使下游未抛异常但返回了 null，也视作不可用并主动抛异常，驱动内层重试与外层断路器统计
        if (bundle == null) {
            throw new IllegalStateException("简历模块返回空数据");
        }
        // 原子更新内存中的最近成功快照，供后续故障时第一级降级使用
        lastKnownBundle.set(bundle);
        // 返回实时非降级快照（degraded = false）
        return new KnowledgeSnapshot(bundle, false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用与原理】外层 Resilience4j {@code @CircuitBreaker} 捕获异常或处于 {@code OPEN} 熔断状态时自动回调的降级方法：
     * 打印附带 {@code ScopedValue} {@code traceId} 的告警日志，优先返回 {@code lastKnownBundle} 中最近一次成功拉回的实时简历；
     * 如果从未成功拉取过或已被清缓存，则退回到内置静态默认简历 [#defaultFallbackBundle()]。
     *
     * 【规则级别】《框架强制》 Resilience4j 要求 {@code fallbackMethod} 与原方法位于同一个类、返回类型完全一致，
     * 并且方法形参须与原方法一致外加末尾 1 个 {@link Throwable} 参数，以便同时接住底层异常（如数据库/Redis 错误、{@code IllegalStateException}）以及断路器跳闸后的 {@code CallNotPermittedException}。
     *
     * @param cause 触发本次降级的根本异常对象（由 Resilience4j 断路器切面在捕获原方法异常或拦截 {@code OPEN} 状态请求时自动传入，极端情况下可能为 {@code null}）
     * @return 标记 {@code degraded = true} 的两级降级 {@link KnowledgeSnapshot}（{@code TOOL_FALLBACK_CACHE} 或 {@code TOOL_FALLBACK_STATIC}）
     */
    public KnowledgeSnapshot fallbackResumeBundle(
            // 参数含义：导致本次降级的异常原因，由 Resilience4j @CircuitBreaker 代理自动传入（可能是底层调用异常或 CallNotPermittedException）
            Throwable cause
    ) {
        // 打印降级告警日志，直接从 context/TwinTraceContext.java 读取当前请求的 traceId 便于线上关联排查
        log.warn("[TwinKnowledge][VT][traceId={}] 简历模块不可用或断路器已熔断，触发两级优雅降级 cause={}",
                TwinTraceContext.currentTraceId(),
                cause == null ? "unknown" : cause.getMessage());

        // 第一级降级：优先读取最近一次成功拉取并缓存在内存中的实时简历快照
        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            // 命中内存缓存快照，标记 degraded = true 并注明来源为 fallback_cached_resume
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        // 第二级降级：内存为空时返回代码内置的静态默认档案，确保对话服务始终不返回 500 错误
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /**
     * 【作用与原理】监听同进程简历模块写库后发布的 {@link ResumeUpdatedLocalEvent} 本地事件，零网络开销即时清空内存中的 {@code lastKnownBundle} 降级快照，
     * 防止简历更新后一旦发生故障仍展示过期旧资料。
     *
     * @param event 同进程简历变更事件对象（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java}，
     *              由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 在更新简历后通过 {@code ApplicationEventPublisher} 发布）
     */
    // 【注解】@EventListener（来自 Spring Framework）：
    //   作用与效果：将本方法注册为 Spring ApplicationEventMulticaster 的同步事件监听器；只要容器内发布 ResumeUpdatedLocalEvent 实例，Spring 会自动回调本方法。
    //   等效说明：与让本类实现 ApplicationListener<ResumeUpdatedLocalEvent> 接口效果完全等效；注解方式支持在同一类内监听多种事件且代码更轻量。
    @EventListener
    public void onResumeUpdated(
            // 参数含义：同进程简历变更事件载体，包含触发来源模块名（sourceModule）与变更原因（reason），定义见 lib_common/.../event/ResumeUpdatedLocalEvent.java
            ResumeUpdatedLocalEvent event
    ) {
        // 立刻清空内存降级快照，强制下一次故障降级不会读到变更前的旧简历
        evictCache();
        // 输出清缓存确认日志，附带 ScopedValue traceId 与事件元数据
        log.info("[TwinKnowledge][VT][traceId={}] 收到进程内简历变更事件 source={} reason={}，已清空降级快照",
                TwinTraceContext.currentTraceId(), event.sourceModule(), event.reason());
    }

    /**
     * 【作用与原理】将内存原子引用 {@code lastKnownBundle} 重置为 {@code null}，供 [#onResumeUpdated(ResumeUpdatedLocalEvent)] 及测试类前置清理（{@code TwinVtResilienceIntegrationTest#setUp}）调用。
     */
    public void evictCache() {
        // 原子置空缓存引用，保证多线程并发读写的可见性
        lastKnownBundle.set(null);
        // 记录内存快照已清除的信息日志
        log.info("[TwinKnowledge][VT][traceId={}] 已清除数字分身内存中的最近简历缓存快照",
                TwinTraceContext.currentTraceId());
    }

    // 作用：构造静态兜底简历聚合包（数据契约全部来自 lib_common/.../dto/ResumeContracts.java）；
    // 仅在进程启动后尚未成功访问过简历模块且此时发生故障（或缓存刚被清空且下游宕机）时使用。
    private ResumeBundleDto defaultFallbackBundle() {
        // 构造静态个人基础资料 ProfileDto（字段顺序：id, fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork）
        ProfileDto profile = new ProfileDto(
                0L,
                "Eneisyou",
                "Full-Stack Engineer · Java 25 / Spring Boot 4 / React 19",
                "专注日本 SIer 模块化单体与云原生架构、跨端 React 3D 交互体验与 Spring AI 工程落地的全栈开发者。",
                "Tokyo / Remote",
                "hello@eneisyou.me",
                "https://github.com/eneisyou/jaxp",
                "assets/models/avatar.glb",
                true
        );
        // 构造静态工作履历列表 ExperienceDto（对应前端时间线展示与数字分身经历类问答）
        List<ExperienceDto> experiences = List.of(
                new ExperienceDto(1L, "2024 - 至今", "全栈与 AI 工程实践", "Java 25 + React 19 架构研发",
                        "auto_awesome", List.of("构建 jaxp 平铺式双栈 Monorepo 模块化单体", "落地 Java 25 虚拟线程、ScopedValue 与 Spring 7 原生韧性"),
                        "closeup_upward", 1)
        );
        // 构造静态技能熟练度列表 SkillDto（涵盖后端 Java/Spring 与前端 React/JavaScript 两大主线）
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "模块化单体、虚拟线程、ScopedValue、Spring 7 原生韧性、StringRedisTemplate、进程内模块契约", 1),
                new SkillDto(2L, "React / JavaScript", "React Web & 3D 交互", 90,
                        "React 19、Vite+、Zustand / Redux Toolkit、React Router v8", 2)
        );
        // 构造静态代表项目列表 ProjectDto（用于项目与架构相关提问兜底）
        List<ProjectDto> projects = List.of(
                new ProjectDto(1L, "jaxp-monorepo", "jaxp 全栈 3D 叙事作品集平台",
                        "Java 25 模块化单体 + React Web 3D 滚轮交互", "全栈架构",
                        "平铺式双栈 Monorepo，集成可切换装配的 Spring Boot 4 模块化单体对照实现与 React Web 3D 叙事前端。",
                        null, null, List.of("Java 25", "Spring Boot 4", "Modular Monolith", "React Web"),
                        "https://github.com/eneisyou/jaxp", "https://eneisyou.me", true, 1)
        );
        // 聚合组装为完整不可变 ResumeBundleDto 返回
        return new ResumeBundleDto(profile, experiences, skills, projects);
    }

    /**
     * 【作用与原理】封装一次简历知识读取的不可变返回结果，同时携带简历数据、是否触发了降级以及实际命中的数据源标识，
     * 供 {@code service/TwinChatService.java#chat} 决定是否在回答末尾追加降级说明并填充 {@code TwinChatResponseDto}。
     *
     * @param bundle   本次返回的简历全量聚合对象（定义于 {@code lib_common/.../dto/ResumeContracts.java#ResumeBundleDto}）
     * @param degraded 是否来自降级通道（{@code false} 表示实时读取成功，{@code true} 表示来自内存快照或静态兜底）
     * @param toolUsed 实际命中的数据源标识常量（本类的 {@code TOOL_LIVE_RESUME}、{@code TOOL_FALLBACK_CACHE} 或 {@code TOOL_FALLBACK_STATIC}）
     */
    public record KnowledgeSnapshot(
            // 参数含义：读取到的全量简历聚合数据，类型定义于 lib_common/.../dto/ResumeContracts.java
            ResumeBundleDto bundle,
            // 参数含义：降级状态标志，true 表示本次返回来自 fallbackResumeBundle 兜底通道
            boolean degraded,
            // 参数含义：实际执行的数据源工具名，将写入 TwinChatResponseDto.toolsUsed 列表中透传给前端
            String toolUsed
    ) {
    }
}
