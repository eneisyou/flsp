package me.eneisyou.sp_svc_twin_vt.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_vt.context.TwinTraceContext;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 【文件定位】受断路器与 Spring 7 原生重试保护的简历知识源服务（sp_svc_twin_vt/.../service/TwinKnowledgeService.java）
 * <p>
 * - 所属层级：后端业务服务层（service/）。
 * - 【作用与原理】
 *   专门负责在 Java 25 虚拟线程中向下游简历微服务拉取实时数据，并采用 Spring Boot 4 官方推荐的混合容错方案：
 *   1. 内层用 Spring Framework 7 零额外依赖的 {@code @Retryable} 应对短暂网络闪断或下游容器冷启动抖动
 *      （首次失败后最多再重试 2 次、150ms 起步、2.0 倍指数退避加 30ms 随机抖动）；
 *   2. 外层用 Resilience4j 2.4.0 的 {@code @CircuitBreaker} 统计失败率并在达标后跳闸为 {@code OPEN}（后续请求直接快速失败），
 *      然后转去执行 {@link #fallbackResumeBundle(Throwable)} 按“最近一次成功的内存缓存 → 内置静态默认简历”两级兜底，确保数字分身永不报错白屏。
 * - 【依赖来源】
 *   构造器注入的 {@code resumeHttpClient} 接口定义在 {@code client/ResumeHttpClient.java}，
 *   它的动态代理实例在 {@code config/TwinHttpClientConfig#resumeHttpClient} 中由 {@code @Bean} 创建并注入进来。
 * - 【对比学习】
 *   相比传统路线 {@code sp_svc_twin_r4j}（用 Resilience4j {@code @Retry} 配置 {@code max-attempts: 3}），
 *   本模块使用 Spring 7 原生 {@code @Retryable(maxRetries = 2)}：
 *   Resilience4j 的 {@code max-attempts: 3} 表示“总共尝试 3 次”；而 Spring 7 的 {@code maxRetries = 2} 表示“首次失败后再额外重试 2 次”，
 *   两者最终最大调用次数完全等价（都是 3 次），但在阅读配置和排错时切忌把两个参数含义搞混！
 * - 【避坑提醒】
 *   1. <b>为什么还要引入 Resilience4j {@code @CircuitBreaker}？</b>
 *      Spring Framework 7 核心库故意只内置了 {@code @Retryable} 和 {@code @ConcurrencyLimit}，不包含分布式断路器状态机；
 *      因此官方生产实践明确推荐由 Resilience4j {@code @CircuitBreaker} 补齐三态熔断。
 *   2. <b>为什么必须配合 {@code TwinResilienceConfig} 修改重试切面顺序？</b>
 *      Spring 7 的 {@code RetryAnnotationBeanPostProcessor} 默认会把 {@code beforeExistingAdvisors} 设为 {@code true}，
 *      导致重试切面跑到断路器外层；一旦内层断路器配置了 {@code fallbackMethod}，第 1 次失败就会被直接接住返回兜底数据，
 *      外层重试彻底失效！{@link me.eneisyou.sp_svc_twin_vt.config.TwinResilienceConfig} 已把该属性显式改成 {@code false}，
 *      保证真实执行顺序为“外层 Resilience4j {@code @CircuitBreaker} → 内层 Spring 7 {@code @Retryable}”。
 *   3. {@link #loadResumeBundle()} 内部绝对不要自己用 {@code try-catch} 把异常吃掉，必须把异常原样抛给内层重试和外层断路器代理。
 * - 【调用链路】
 *   {@code TwinChatService} / {@code TwinResumeAiTools} → 本服务代理（外层 {@code @CircuitBreaker} → 内层 {@code @Retryable}）→
 *   {@link ResumeHttpClient#getBundle()} → 失败时转交 {@link #fallbackResumeBundle(Throwable)}；
 *   当简历微服务通过 CloudEvents 广播变更并经云端事件总线 HTTP Push 回调时，{@code TwinResumeEventController} 会调用 {@link #evictCache()} 清空内存快照。
 */
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，配合 `TwinTraceContext.currentTraceId()` 记录降级原因和缓存清理日志。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：注册为业务层单例 Bean，由 Spring 容器生成外层断路器 + 内层重试双重动态代理。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含 `final` 字段的构造器，由 Spring 自动注入 `ResumeHttpClient` 代理。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    // =========================================================================
    // 【分区】工具标识常量、注入客户端与内存缓存引用
    // =========================================================================

    public static final String TOOL_LIVE_RESUME = "resume_http_client.get_bundle";
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    // 【依赖来源】简历微服务声明式 HTTP 代理 Bean（由 `config/TwinHttpClientConfig#resumeHttpClient` 注册）
    private final ResumeHttpClient resumeHttpClient;
    // 【作用与原理】使用无锁线程安全的 AtomicReference 保留最近一次成功拉回的简历快照，作为下游断连时的第一级高保真兜底数据
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    // =========================================================================
    // 【分区】受混合容错保护的简历拉取方法、降级兜底与缓存清理
    // =========================================================================

    /**
     * 【作用与原理】请求下游简历微服务拉取全量简历包；成功后刷新本地缓存快照，失败或返回空数据时抛出异常交给内层重试与外层断路器接管。
     */
    // 【注解】@CircuitBreaker（来自 Resilience4j 2.4.0）：读取 `application.yaml` 中 `"resumeService"` 熔断规则（经 `TwinResilienceConfig` 确保处于外层）；
    //   当断路器已跳闸为 OPEN 或内层 Spring 7 重试全部耗尽后，自动调用同类的 `fallbackResumeBundle` 返回两级兜底数据。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retryable（来自 Spring Framework 7）：零外部依赖的原生重试注解（由 `TwinResilienceConfig` 上的 `@EnableResilientMethods` 激活并固定在内层），
    //   首次失败后最多再重试 2 次（共 3 次尝试），从 150ms 起步、按 2.0 倍指数退避并叠加 30ms 随机抖动防止重试雪崩。
    @Retryable(maxRetries = 2, delay = 150, multiplier = 2.0, jitter = 30)
    public KnowledgeSnapshot loadResumeBundle() {
        ApiResponse<ResumeBundleDto> response = resumeHttpClient.getBundle();
        if (response == null || response.data() == null) {
            // 下游返回空对象同样算调用失败，必须主动抛异常才能触发内层重试和外层断路器统计
            throw new IllegalStateException("下游简历服务返回空响应体");
        }
        lastKnownBundle.set(response.data());
        return new KnowledgeSnapshot(response.data(), false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用与原理】断路器触发降级时的兜底方法：附带当前 {@code ScopedValue} 的 {@code traceId} 打印告警日志，
     * 优先返回内存中保存的最近一次实时简历，若从未拉取成功过则返回内置静态档案。
     * 【规则级别】[框架强制] 降级方法必须与原方法位于同一个类、返回值类型相同，并在末尾多加一个 {@link Throwable} 参数，
     * 这样才能同时接住远程网络异常和断路器跳闸后抛出的 {@code CallNotPermittedException}。
     */
    public KnowledgeSnapshot fallbackResumeBundle(Throwable cause) {
        log.warn("[TwinKnowledge][VT][traceId={}] 下游简历服务不可用或已熔断，触发两级优雅降级 cause={}",
                TwinTraceContext.currentTraceId(),
                cause == null ? "unknown" : cause.getMessage());

        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /**
     * 【作用与原理】清空内存中缓存的最近一次简历快照。
     * 【调用链路】由 {@code TwinResumeEventController#onResumeUpdated} 在收到 CloudEvents HTTP Push 简历变更通知时调用，确保下一次问答拉取新数据。
     */
    public void evictCache() {
        lastKnownBundle.set(null);
        log.info("[TwinKnowledge][VT][traceId={}] 已清除数字分身内存中的最近简历缓存快照",
                TwinTraceContext.currentTraceId());
    }

    private ResumeBundleDto defaultFallbackBundle() {
        ProfileDto profile = new ProfileDto(
                0L,
                "Eneisyou",
                "Full-Stack Engineer · Java 25 / Spring Boot 4 / Flutter",
                "专注云原生微服务架构、跨端 Flutter 3D 交互体验与 Spring AI 工程落地的全栈开发者。",
                "Tokyo / Remote",
                "hello@eneisyou.me",
                "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb",
                true
        );
        List<ExperienceDto> experiences = List.of(
                new ExperienceDto(1L, "2024 - 至今", "全栈与 AI 工程实践", "Java 25 + Flutter 架构研发",
                        "auto_awesome", List.of("构建 flsp 平铺式双栈 Monorepo", "落地 Java 25 虚拟线程、ScopedValue 与 Spring 7 原生韧性"),
                        "closeup_upward", 1)
        );
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "虚拟线程、ScopedValue、Spring 7 原生韧性、StringRedisTemplate、@HttpExchange", 1),
                new SkillDto(2L, "Flutter / Dart", "Flutter Web & 3D 交互", 90,
                        "Pub Workspaces、Bloc & Cubit、Freezed、go_router", 2)
        );
        List<ProjectDto> projects = List.of(
                new ProjectDto(1L, "flsp-monorepo", "flsp 全栈 3D 叙事作品集平台",
                        "Java 25 微服务 + Flutter Web 3D 滚轮交互", "全栈架构",
                        "平铺式双栈 Monorepo，集成多路线 Spring Boot 4 微服务对照实现与 Flutter Web 3D 叙事前端。",
                        null, null, List.of("Java 25", "Spring Boot 4", "Flutter Web", "GraalVM Native"),
                        "https://github.com/eneisyou/flsp", "https://eneisyou.me", true, 1)
        );
        return new ResumeBundleDto(profile, experiences, skills, projects);
    }

    /**
     * 【作用与原理】封装一次简历读取的结果，同时附带“是否处于降级模式”和“实际命中的数据源标识”，方便上层构造返回内容。
     */
    public record KnowledgeSnapshot(
            ResumeBundleDto bundle,
            boolean degraded,
            String toolUsed
    ) {
    }
}
