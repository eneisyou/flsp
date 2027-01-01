package me.eneisyou.jaxp.svc_twin_r4j.service;

// 导入 Resilience4j 2.4.0 断路器与重试注解，共同保护同进程简历读取调用
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
// 导入 Lombok 构造器与日志注解
import lombok.RequiredArgsConstructor;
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
// 导入 Spring 进程内事件监听注解与业务层组件注解
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

// 导入不可变列表与无锁原子引用容器
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 【文件定位】受 Resilience4j 断路器与重试双重保护的简历知识源服务（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   专门负责通过同进程 Java 契约接口 {@link ResumeModuleApi} 读取最新全量简历，并在底层数据库或 Redis 出现故障时通过纯 Resilience4j 双切面保障可用性：
 *   1. <b>内层 Resilience4j `@Retry`（`retry-aspect-order: 2`）</b>：遇到短暂数据库/Redis 故障时按配置自动指数退避重试，最多尝试 3 次（首次 1 次 + 重试 2 次）；
 *   2. <b>外层 Resilience4j `@CircuitBreaker`（`circuit-breaker-aspect-order: 1`）</b>：在 Spring AOP 中 {@code order} 数值越小越靠外层；
 *      断路器闭合（{@code CLOSED}）时先放行给内层重试，全部 3 次尝试都失败后异常才抛回外层计入滑动窗口失败率并触发 [#fallbackResumeBundle(Throwable)]；
 *      一旦达标跳闸为 {@code OPEN}，后续请求由外层直接快速失败走降级，不再穿透进入内层空转重试；
 *   3. <b>两级降级策略</b>：降级时优先返回内存原子引用 {@code lastKnownBundle} 保存的最近一次实时简历，
 *      若进程启动后从未成功拉取过（或刚被 [#onResumeUpdated(ResumeUpdatedLocalEvent)] 清理），则返回内置静态默认简历。
 * - 【对比学习】
 *   对照组 {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java} 使用 Spring 7 原生 {@code @Retryable(maxRetries = 2)}
 *   并配合 {@code TwinResilienceConfig} 修改 {@code beforeExistingAdvisors = false} 来保证顺序；
 *   而本模块的两个切面全部来自 Resilience4j，因此无需额外配置类，直接在 {@code application.yml} 里把 {@code circuit-breaker-aspect-order} 设为 {@code 1}、{@code retry-aspect-order} 设为 {@code 2} 即可，
 *   同时注意 Resilience4j 的 {@code max-attempts: 3} 是“包含首次在内的总尝试次数”（等价于 Spring 7 的 {@code maxRetries = 2}）。
 * - 【避坑提醒】
 *   1. 若不覆写 {@code circuit-breaker-aspect-order}（1）和 {@code retry-aspect-order}（2），Resilience4j 默认优先级会把 {@code @Retry} 放在 {@code @CircuitBreaker} 外层，
 *      导致第 1 次失败就被内层断路器的 {@code fallbackMethod} 吞掉，外层重试一次都不会执行；
 *   2. [#loadResumeBundle()] 内部严禁自行 {@code try-catch} 吞掉异常，必须把异常原样抛给内层 {@code @Retry} 与外层 {@code @CircuitBreaker} 代理。
 * - 【多对多关联文件】
 *   * 下游同进程简历实现：{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}（实现 {@code ResumeModuleApi} 并发布 {@code ResumeUpdatedLocalEvent}）
 *   * 容错参数配置来源：{@code spring/app_jpa/src/main/resources/application.yml}、{@code spring/svc_twin_r4j/vmodel/d_put/resources/application.yml}
 *   * 上游调用方：
 *     - {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java}
 *     - {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/ai/TwinResumeAiTools.java}
 *   * 测试验证：{@code TwinR4jChatServiceTest.java}、{@code TwinR4jResilienceIntegrationTest.java}、{@code TwinR4jRedisIT.java}
 */
// 【注解】@Slf4j（来自 Lombok）：
//   作用与效果：编译期自动生成静态日志字段 log，用于记录熔断降级原因和清缓存日志。
//   等效说明：与手写 SLF4J LoggerFactory.getLogger(TwinKnowledgeService.class) 完全等效。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：
//   作用与效果：将本类注册为业务层单例 Bean，由 Spring AOP 生成包裹外层 @CircuitBreaker 与内层 @Retry 的动态代理，并自动注册 @EventListener。
//   等效说明：底层与 @Component 等效，但按分层规范业务服务类统一贴 @Service。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：自动生成包含 final 字段 resumeModuleApi 的唯一 public 构造器，Spring 自动通过该构造器完成依赖注入。
//   等效说明：与手写单参构造器完全等效。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    // =========================================================================
    // 【分区】数据源工具标识常量、跨模块契约依赖与内存降级快照引用
    // =========================================================================

    // 作用：标识本次问答使用了通过同进程 ResumeModuleApi 实时拉取的最新简历数据（未降级）
    public static final String TOOL_LIVE_RESUME = "resume_module_api.get_bundle";
    // 作用：标识本次问答触发第一级降级，命中内存中保留的最近一次成功简历快照（degraded = true）
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    // 作用：标识本次问答触发第二级降级，命中代码内置的静态默认简历快照（degraded = true）
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    // 作用：同进程简历域契约接口依赖（定义于 lib_common/.../api/ResumeModuleApi.java）；
    // 在 app_jpa 运行时由 Spring 注入 spring/svc_resume_jpa/.../service/ResumeJpaService 实例（测试时注入 @MockitoBean）。
    private final ResumeModuleApi resumeModuleApi;

    // 作用：使用无锁线程安全的 AtomicReference 缓存最近一次成功拉回的不可变 ResumeBundleDto，作为故障时的第一级降级数据源
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    // =========================================================================
    // 【分区】受双层 Resilience4j 代理保护的简历拉取、两级降级兜底与事件清缓存
    // =========================================================================

    /**
     * 【作用与原理】调用同进程 {@link ResumeModuleApi#getBundle()} 拉取最新简历聚合包；
     * 成功时原子刷新 {@code lastKnownBundle} 并返回非降级快照；
     * 若返回 {@code null} 或底层 JPA / PostgreSQL / Redis 抛出异常，方法不自行捕获，原样抛出给内层 {@code @Retry} 与外层 {@code @CircuitBreaker} 处理。
     *
     * @return 包含简历聚合数据、降级标志与数据源标识的 {@link KnowledgeSnapshot}
     */
    // 【注解】@CircuitBreaker（来自 Resilience4j 2.4.0）：
    //   作用与效果：绑定配置名 "resumeService"（定义于 spring/app_jpa/src/main/resources/application.yml 与 vmodel/d_put/resources/application.yml，aspect-order = 1 居于外层）；
    //   统计最近 6 次调用（至少 3 次）失败率 >= 50% 即跳闸为 OPEN 持续 15 秒；内层重试耗尽或处于 OPEN 拒放时均路由到同类 fallbackResumeBundle 返回两级兜底数据。
    //   等效说明：与编程式 CircuitBreaker.decorateSupplier(...) + try/catch 降级等效；声明式注解把容错规则外置到 YAML 便于运行期调参。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retry（来自 Resilience4j 2.4.0）：
    //   作用与效果：绑定配置名 "resumeService"（aspect-order = 2 居于内层），按 YAML 配置 max-attempts: 3（首次 1 次 + 重试 2 次）、
    //   wait-duration: 150ms、exponential-backoff-multiplier: 2.0 对幂等只读简历查询执行指数退避重试。
    //   等效说明：在总尝试次数上等价于对照组 svc_twin_vt 中的 Spring 7 原生 @Retryable(maxRetries = 2, delay = 150, multiplier = 2.0)。
    @Retry(name = "resumeService")
    public KnowledgeSnapshot loadResumeBundle() {
        // 通过同进程 Java 接口直接拉取简历数据（生产对应 spring/svc_resume_jpa/.../ResumeJpaService#getBundle）
        ResumeBundleDto bundle = resumeModuleApi.getBundle();
        // 下游返回空对象同样视作不可用，主动抛出异常以触发内层重试和外层断路器失败统计
        if (bundle == null) {
            throw new IllegalStateException("简历模块返回空数据");
        }
        // 原子更新内存中的最近成功简历快照，供后续异常时第一级降级使用
        lastKnownBundle.set(bundle);
        // 返回实时非降级快照（degraded = false）
        return new KnowledgeSnapshot(bundle, false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用与原理】外层 Resilience4j {@code @CircuitBreaker} 捕获异常或处于 {@code OPEN} 状态时自动回调的两级降级方法：
     * 优先返回内存中保留的最近一次实时简历，若从未拉取成功或刚被清空缓存，则返回内置静态默认简历。
     *
     * 【规则级别】《框架强制》 Resilience4j 要求 {@code fallbackMethod} 必须与原方法在同一个类、返回类型完全一致，
     * 且形参列表为原方法参数末尾追加 1 个 {@link Throwable}，从而同时接住底层数据库/Redis 异常、{@code IllegalStateException} 以及断路器 {@code OPEN} 抛出的 {@code CallNotPermittedException}。
     *
     * @param cause 触发本次降级的异常对象（由 Resilience4j 断路器切面自动传入，极端情况下可能为 {@code null}）
     * @return 标记 {@code degraded = true} 的两级降级 {@link KnowledgeSnapshot}（{@code TOOL_FALLBACK_CACHE} 或 {@code TOOL_FALLBACK_STATIC}）
     */
    public KnowledgeSnapshot fallbackResumeBundle(
            // 参数含义：导致本次降级的异常原因，由 Resilience4j @CircuitBreaker 切面自动传入（可能是底层调用异常或 CallNotPermittedException）
            Throwable cause
    ) {
        // 打印熔断降级告警日志，记录失败原因摘要
        log.warn("[TwinKnowledge][R4J][CircuitBreaker] 简历模块不可用或断路器已跳闸，自动切换两级优雅降级 cause={}",
                cause == null ? "unknown" : cause.getMessage());

        // 第一级降级：优先读取内存中保留的最近一次实时简历快照
        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            // 命中高保真内存快照，标记 degraded = true 并注明来源为 fallback_cached_resume
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        // 第二级降级：内存为空时退回代码内置静态默认档案，确保对话服务不返 500
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /**
     * 【作用与原理】监听同进程简历模块写库后发布的 {@link ResumeUpdatedLocalEvent} 本地事件，零网络开销立即清空内存中的 {@code lastKnownBundle} 降级快照。
     *
     * @param event 同进程简历变更事件对象（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java}，
     *              由 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 在更新简历后通过 {@code ApplicationEventPublisher} 发布）
     */
    // 【注解】@EventListener（来自 Spring Framework）：
    //   作用与效果：将本方法注册为 Spring 同步事件监听器，容器内发布 ResumeUpdatedLocalEvent 时立即自动回调。
    //   等效说明：与实现 ApplicationListener<ResumeUpdatedLocalEvent> 接口效果完全等效；注解形式更简洁。
    @EventListener
    public void onResumeUpdated(
            // 参数含义：同进程简历变更事件载体，携带 sourceModule（来源模块名）与 reason（变更原因），定义见 lib_common/.../event/ResumeUpdatedLocalEvent.java
            ResumeUpdatedLocalEvent event
    ) {
        // 立刻清空内存降级快照，避免故障降级时读到变更前的过期简历
        evictCache();
        // 打印清缓存确认日志，记录事件来源模块与触发原因
        log.info("[TwinKnowledge][R4J] 收到进程内简历变更事件 source={} reason={}，已清空降级快照",
                event.sourceModule(), event.reason());
    }

    /**
     * 【作用与原理】将内存原子引用 {@code lastKnownBundle} 清空为 {@code null}，供 [#onResumeUpdated(ResumeUpdatedLocalEvent)] 及测试前置复位（{@code TwinR4jResilienceIntegrationTest#resetResilienceState}）调用。
     */
    public void evictCache() {
        // 原子置空缓存引用，保证并发可见性
        lastKnownBundle.set(null);
        // 记录内存快照已清空的信息日志
        log.info("[TwinKnowledge][R4J] 已清除数字分身内存中的最近简历缓存快照");
    }

    // 作用：构造静态兜底简历聚合包（全部 DTO 定义在 lib_common/.../dto/ResumeContracts.java）；
    // 仅在进程启动后尚未成功拉取过实时简历且发生故障（或缓存刚被清空且下游宕机）时返回。
    private ResumeBundleDto defaultFallbackBundle() {
        // 构造静态个人基础资料 ProfileDto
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
        // 构造静态工作经历列表 ExperienceDto
        List<ExperienceDto> experiences = List.of(
                new ExperienceDto(1L, "2024 - 至今", "全栈与 AI 工程实践", "Java 25 + React 19 架构研发",
                        "auto_awesome", List.of("构建 jaxp 平铺式双栈 Monorepo 模块化单体", "落地 Resilience4j 四件套与双路线数字分身模块"),
                        "closeup_upward", 1)
        );
        // 构造静态技能列表 SkillDto
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "模块化单体、虚拟线程、Resilience4j 容错四件套、StringRedisTemplate、Spring Security 7", 1),
                new SkillDto(2L, "React / JavaScript", "React Web & 3D 交互", 90,
                        "React 19、Vite+、Zustand / Redux Toolkit、React Router v8", 2)
        );
        // 构造静态代表项目列表 ProjectDto
        List<ProjectDto> projects = List.of(
                new ProjectDto(1L, "jaxp-monorepo", "jaxp 全栈 3D 叙事作品集平台",
                        "Java 25 模块化单体 + React Web 3D 滚轮交互", "全栈架构",
                        "平铺式双栈 Monorepo，集成可切换装配的 Spring Boot 4 模块化单体对照实现与 React Web 3D 叙事前端。",
                        null, null, List.of("Java 25", "Spring Boot 4", "Modular Monolith", "React Web"),
                        "https://github.com/eneisyou/jaxp", "https://eneisyou.me", true, 1)
        );
        // 组装不可变 ResumeBundleDto 返回
        return new ResumeBundleDto(profile, experiences, skills, projects);
    }

    /**
     * 【作用与原理】封装一次简历知识读取的不可变返回结果，同时携带简历数据、是否触发了降级与命中的数据源标识，
     * 供 {@code service/TwinChatService.java#chat} 拼接回答和组装 {@code TwinChatResponseDto}。
     *
     * @param bundle   本次返回的简历全量聚合对象（定义于 {@code lib_common/.../dto/ResumeContracts.java#ResumeBundleDto}）
     * @param degraded 是否来自降级通道（{@code false} 表示实时读取成功，{@code true} 表示来自内存快照或静态兜底）
     * @param toolUsed 实际命中的数据源标识常量（本类的 {@code TOOL_LIVE_RESUME}、{@code TOOL_FALLBACK_CACHE} 或 {@code TOOL_FALLBACK_STATIC}）
     */
    public record KnowledgeSnapshot(
            // 参数含义：读取到的全量简历聚合数据，类型定义于 lib_common/.../dto/ResumeContracts.java
            ResumeBundleDto bundle,
            // 参数含义：降级状态标志，true 表示本次结果来自 fallbackResumeBundle 兜底通道
            boolean degraded,
            // 参数含义：命中的数据源标识常量，将写入 TwinChatResponseDto.toolsUsed 返回给前端
            String toolUsed
    ) {
    }
}
