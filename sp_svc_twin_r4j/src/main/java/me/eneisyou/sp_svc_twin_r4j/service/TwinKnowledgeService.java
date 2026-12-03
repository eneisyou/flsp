package me.eneisyou.sp_svc_twin_r4j.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.client.ResumeHttpClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 【L1 文件定位】数字分身简历知识源服务（Resilience4j 2.4.0 {@code @CircuitBreaker} + {@code @Retry} 双层协同实战）
 * <p>
 * - 职责：优先通过声明式客户端 {@link ResumeHttpClient} 实时拉取下游简历微服务的全量数据；当遇到短暂网络抖动时，
 *   由内层 Resilience4j {@code @Retry} 自动进行指数退避重试；当下游持续宕机或全部重试耗尽时，
 *   由外层 Resilience4j {@code @CircuitBreaker} 统计失败率、在达标后跳闸熔断（Fail-Fast）并统一路由至
 *   {@link #fallbackResumeBundle(Throwable)} 执行两级优雅降级（优先返回最近实时缓存快照，其次返回内置静态档案）。
 * - 生产切面顺序铁律：
 *   本服务在 {@code application.yaml} 中明确将 {@code circuit-breaker-aspect-order} 设为 1（外层）、
 *   {@code retry-aspect-order} 设为 2（内层），确保断路器处于 {@code OPEN} 状态时直接秒级降级而不浪费重试次数，
 *   且断路器闭合时先给足内层重试恢复的机会，只有全部重试都失败才会触发外层熔断计数与降级回调。
 * - 上下游引用：
 *   * 上游调用方：{@link TwinChatService} 与 {@link me.eneisyou.sp_svc_twin_r4j.ai.TwinResumeAiTools}；
 *   * 下游远程依赖：{@link ResumeHttpClient#getBundle()}；
 *   * 缓存联动方：当简历微服务通过 RabbitMQ 广播 {@code resume.updated} 事件时，{@code TwinResumeSyncListener} 调用 {@link #evictCache()} 失效陈旧快照。
 */
// 【注解】@Slf4j：Lombok 日志注解，编译期自动生成 Logger 字段用于输出断路器降级原因与缓存清理轨迹，方便线上回溯故障时间点。
@Slf4j
// 【注解】@Service：将本知识源服务注册为 Spring 业务层单例 Bean，只有经由容器托管生成代理的对象才能让 Resilience4j 熔断与重试切面正常生效。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 编译期为所有 final 字段生成构造器，使 Spring 自动采用不可变构造器注入 ResumeHttpClient。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    public static final String TOOL_LIVE_RESUME = "resume_http_client.get_bundle";
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    private final ResumeHttpClient resumeHttpClient;
    // 使用无锁线程安全的 AtomicReference 持有最近一次成功拉取到的实时简历快照，供下游短暂不可用时作为一级高保真降级数据
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    /**
     * 【作用】受外层断路器与内层重试双重保护的跨服务简历知识拉取入口，返回当前可用简历数据及是否处于降级态的完整元信息。
     * 【高频踩坑提醒】本方法内部绝对不能用 {@code try-catch} 把远程调用异常悄悄吞掉，必须将异常原样抛给 Resilience4j AOP 代理，
     * 否则内层 {@code @Retry} 无法感知失败并重试，外层 {@code @CircuitBreaker} 也无法累计失败率或路由到降级方法。
     */
    // 【注解】@CircuitBreaker：Resilience4j 2.4.0 断路器状态机注解，让框架读取并套用 application.yaml 中名为 "resumeService" 的熔断规则（位于第 1 层外侧），当失败率达到阈值跳闸为 OPEN 或内层重试全部耗尽抛出异常时，自动转去执行同类的 fallbackResumeBundle 兜底方法。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retry：Resilience4j 2.4.0 自动重试注解，让框架读取并套用 application.yaml 中名为 "resumeService" 的重试规则（位于第 2 层内侧），对幂等只读拉取遇到瞬时网络抖动时按指数退避最多执行 3 次尝试（首次调用加上 2 次重试）。
    @Retry(name = "resumeService")
    public KnowledgeSnapshot loadResumeBundle() {
        ApiResponse<ResumeBundleDto> response = resumeHttpClient.getBundle();
        if (response == null || response.data() == null) {
            // 下游返回空信封同样属于不可用故障，主动抛出异常交给 Resilience4j 重试与断路器接管
            throw new IllegalStateException("下游简历服务返回空响应体");
        }
        lastKnownBundle.set(response.data());
        return new KnowledgeSnapshot(response.data(), false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用】Resilience4j 断路器熔断与异常统一降级兜底方法，按照「最近一次实时缓存快照 -> 静态内置高可用档案」两级策略保障数字分身始终有话可答。
     * 【签名约定】必须与 {@link #loadResumeBundle()} 位于同一个类中、返回值类型完全一致，且参数列表末尾额外追加一个 {@link Throwable}
     * 参数，以便同时接住真实远程调用异常以及断路器跳闸后抛出的 {@code CallNotPermittedException}。
     */
    public KnowledgeSnapshot fallbackResumeBundle(Throwable cause) {
        log.warn("[TwinKnowledge][R4J][CircuitBreaker] 下游简历服务不可用或断路器已跳闸，自动切换两级优雅降级 cause={}",
                cause == null ? "unknown" : cause.getMessage());

        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /**
     * 【作用】清除内存中缓存的最近一次简历快照，由 RabbitMQ 监听器在收到下游简历更新广播后触发，确保下一次问答拉取最新真实数据。
     */
    public void evictCache() {
        lastKnownBundle.set(null);
        log.info("[TwinKnowledge][R4J] 已清除数字分身内存中的最近简历缓存快照");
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
                        "auto_awesome", List.of("构建 flsp 平铺式双栈 Monorepo", "落地 GraalVM Native 与双路线数字分身微服务"),
                        "closeup_upward", 1)
        );
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "虚拟线程、Resilience4j 容错四件套、StringRedisTemplate、Spring Security 7、@HttpExchange", 1),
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
     * 【作用】封装单次知识读取的结果快照，同时携带简历数据、是否处于降级态以及实际命中的工具标识名，方便上游拼接应答元数据。
     */
    public record KnowledgeSnapshot(
            ResumeBundleDto bundle,
            boolean degraded,
            String toolUsed
    ) {
    }
}
