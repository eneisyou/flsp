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
 * 【L1 文件定位】现代虚拟线程路线简历知识源服务（Spring 7 原生 {@code @Retryable} + Resilience4j {@code @CircuitBreaker} 官方推荐生产混搭）
 * <p>
 * - 职责：通过 {@link ResumeHttpClient} 在 Java 25 虚拟线程中实时拉取下游简历微服务的全量数据包，并以 Spring Boot 4
 *   官方主推的混搭容错方案保障高可用：
 *   1) <b>内层使用 Spring Framework 7 原生 {@code @Retryable}</b>：零第三方依赖处理短暂网络闪断或下游容器冷启动抖动，
 *      采用 {@code maxRetries = 2}（总共最多执行 1 次首次 + 2 次重试）、150ms 初始延迟、2.0 倍指数退避与 30ms 随机抖动防惊群；
 *   2) <b>外层使用 Resilience4j 2.4.0 {@code @CircuitBreaker}</b>：补齐 Spring 7 刻意未内置的分布式断路器状态机，
 *      配合 {@link me.eneisyou.sp_svc_twin_vt.config.TwinResilienceConfig} 编排好的内外层顺序，当重试全部耗尽或断路器处于
 *      {@code OPEN} 熔断态时立即路由至 {@link #fallbackResumeBundle(Throwable)} 返回两级优雅降级数据！
 * - 与传统路线 {@code sp_svc_twin_r4j} 的核心语义差异提醒：
 *   Resilience4j 的 {@code max-attempts: 3} 指“总共尝试 3 次”；而 Spring 7 原生 {@code @Retryable(maxRetries = 2)}
 *   指的是“首次失败后再额外重试 2 次”，两者最终最大执行次数完全等价（均为 3 次），但在阅读配置时切忌混淆语义！
 * - 上下游引用：
 *   * 上游调用方：{@link TwinChatService} 与 {@link me.eneisyou.sp_svc_twin_vt.ai.TwinResumeAiTools}；
 *   * 切面编排方：{@link me.eneisyou.sp_svc_twin_vt.config.TwinResilienceConfig}；
 *   * 缓存联动方：{@code TwinResumeSyncListener} 收到 RabbitMQ 广播后调用 {@link #evictCache()} 清除陈旧内存快照。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期注入 Logger 并在日志中结合 TwinTraceContext.currentTraceId() 输出完整虚拟线程链路追踪信息。
@Slf4j
// 【注解】@Service：将本知识源服务注册为 Spring 业务层单例 Bean，这样容器才能为它生成代理对象，在方法外层自动包上 Resilience4j 断路器保护、在内层自动包上 Spring 7 重试拦截器。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 自动为 final 字段生成构造器，由 Spring 容器注入声明式 ResumeHttpClient 动态代理。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    public static final String TOOL_LIVE_RESUME = "resume_http_client.get_bundle";
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    private final ResumeHttpClient resumeHttpClient;
    // 使用无锁 AtomicReference 保存最近一次成功拉取到的实时简历包，一旦下游故障可优先降级返回最近真实数据
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    /**
     * 【作用】受外层 Resilience4j 断路器与内层 Spring 7 原生指数退避重试协同保护的简历数据拉取入口。
     * 【关键注意】本方法内部严禁捕获并吞掉下游调用异常，必须把异常原样抛给内层 {@code @Retryable} 触发重试，
     * 并在全部重试失败后继续上抛给外层 {@code @CircuitBreaker} 完成故障统计、跳闸判定与降级路由。
     */
    // 【注解】@CircuitBreaker：Resilience4j 2.4.0 断路器状态机注解（由 TwinResilienceConfig 保证位于外层），让框架读取并套用 application.yaml 中名为 "resumeService" 的滑动窗口规则，负责在重试耗尽或已熔断时秒级转去调用 fallbackResumeBundle 降级兜底。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retryable：Spring Framework 7 原生零外部依赖重试注解（位于断路器内侧，由 TwinResilienceConfig 上的 @EnableResilientMethods 激活），首次失败后最多再重试 2 次（共 3 次尝试），以 150ms 起步、2.0 倍指数退避并叠加 30ms 随机抖动避免重试惊群。
    @Retryable(maxRetries = 2, delay = 150, multiplier = 2.0, jitter = 30)
    public KnowledgeSnapshot loadResumeBundle() {
        ApiResponse<ResumeBundleDto> response = resumeHttpClient.getBundle();
        if (response == null || response.data() == null) {
            throw new IllegalStateException("下游简历服务返回空响应体");
        }
        lastKnownBundle.set(response.data());
        return new KnowledgeSnapshot(response.data(), false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用】Resilience4j 断路器降级回调方法，同时记录当前 {@code ScopedValue} 的 {@code traceId}，
     * 并按「最近一次成功缓存的实时简历 -> 静态高可用兜底简历」顺序返回降级快照。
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
     * 【作用】主动清空进程内保留的最近简历快照，供 RabbitMQ 监听到简历更新事件或测试初始化阶段调用。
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
     * 【作用】封装单次知识拉取结果、降级标志以及所命中的工具来源名称，供对话编排层拼接完整响应。
     */
    public record KnowledgeSnapshot(
            ResumeBundleDto bundle,
            boolean degraded,
            String toolUsed
    ) {
    }
}
