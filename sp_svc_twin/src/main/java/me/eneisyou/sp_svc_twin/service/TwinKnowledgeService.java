package me.eneisyou.sp_svc_twin.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin.client.ResumeHttpClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 【L1 文件定位】数字分身知识源服务（Resilience4j 2.4.0 {@code @CircuitBreaker} 断路器状态机教学标杆）
 * <p>
 * - 职责：优先通过 Spring 7 {@link ResumeHttpClient}（{@code @HttpExchange}）实时拉取 {@code sp_svc_resume} 最新数据；
 *   一旦下游超时、宕机或返回空包，由 **Resilience4j 断路器** 统计失败率并自动切换到 {@link #fallbackResumeKnowledge} 兜底。
 * - 容错韧性对照（本项目核心设计）：
 *   * <b>方案 A（Spring 7 原生零依赖）</b>：{@code sp_svc_visitor} 的 {@code @ConcurrencyLimit} 与 {@code sp_svc_admin} 的 {@code @Retryable}；
 *   * <b>方案 B（Resilience4j 2.4.0）</b>：本类的 {@code @CircuitBreaker} —— 具备完整三态状态机（{@code CLOSED -> OPEN -> HALF_OPEN}），
 *     在下游持续故障时直接短路熔断（Fail-Fast），不再把大量超时请求打向已垂死的下游服务，防止雪崩！
 * - 上下游引用：
 *   * 熔断规则配置：{@code application.yaml} 中的 {@code resilience4j.circuitbreaker.instances.resumeService}；
 *   * 缓存联动：当 {@code sp_svc_resume} 广播 {@code resume.updated} 时，{@code TwinResumeSyncListener} 调用 {@link #evictCache()}。
 */
// 【注解】@Slf4j：Lombok 日志注解，用于输出断路器降级原因与缓存失效轨迹
@Slf4j
// 【注解】@Service：注册本知识源服务为 Spring 业务单例 Bean（必须由容器托管才能被 Resilience4j AOP 切面代理）
@Service
// 【注解】@RequiredArgsConstructor：Lombok 自动为 final 字段生成构造器，注入 ResumeHttpClient 声明式代理
@RequiredArgsConstructor
public class TwinKnowledgeService {

    public static final String TOOL_LIVE_RESUME = "resume_http_client.get_bundle";
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    private final ResumeHttpClient resumeHttpClient;
    // 【原理】使用线程安全的 AtomicReference 缓存最近一次成功拉取的快照，供断路器降级时优先提供“次新真实数据”
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    /**
     * 【作用】受 Resilience4j 断路器保护的跨服务拉取入口。
     * 【高频踩坑警告】[Resilience4j 强制原则]
     *   标注了 {@code @CircuitBreaker} 的方法内部<b>绝对不能</b>把异常用 {@code try-catch} 吞掉！
     *   必须让异常原样抛出给 Resilience4j AOP 代理，代理才能把本次记为一次失败（推动滑动窗口统计失败率并在达标时跳闸进入 OPEN），
     *   然后由代理自动反射路由到下方同签名的 {@link #fallbackResumeKnowledge(Throwable)} 方法！
     * 【性质】[Resilience4j 机制强制]
     */
    // 【注解】@CircuitBreaker：Resilience4j 2.4.0 断路器状态机注解，绑定 application.yaml 中名为 "resumeService" 的熔断实例
    //   - 底层机制：由 CircuitBreakerAspect 环绕拦截，维护 CLOSED -> OPEN -> HALF_OPEN 三态滑动窗口；异常抛出或断路器处于 OPEN 时自动路由至 fallbackMethod；
    //   - [强制] 方法内部绝不可吞掉异常，且 fallbackMethod 必须同处本类、返回值一致、末尾多一个 Throwable 参数；
    //   - [对照] 对比 Spring 7 原生 @ConcurrencyLimit（并发舱壁，见 sp_svc_visitor）和 @Retryable（瞬态重试，见 sp_svc_admin），
    //     Resilience4j @CircuitBreaker 专攻“下游雪崩熔断与快速失败（Fail-Fast）”。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeKnowledge")
    public KnowledgeSnapshot loadResumeKnowledge() {
        ApiResponse<ResumeBundleDto> response = resumeHttpClient.getBundle();
        if (response == null || response.data() == null) {
            // 主动抛出异常以触发断路器计数与降级回调
            throw new IllegalStateException("下游简历服务返回空响应体");
        }
        lastKnownBundle.set(response.data());
        return new KnowledgeSnapshot(response.data(), false, TOOL_LIVE_RESUME);
    }

    /**
     * 【作用】Resilience4j 熔断/异常统一降级方法（两级优雅降级：最近实时快照 -> 静态内置档案）。
     * 【性质】[Resilience4j 签名强制]
     *   1) 必须与原方法在同一个类中，返回值类型必须完全一致（{@link KnowledgeSnapshot}）；
     *   2) 参数列表必须与原方法一致，且末尾额外接收一个 {@link Throwable}（同时兼容业务异常与断路器跳闸时的 {@code CallNotPermittedException}）。
     */
    public KnowledgeSnapshot fallbackResumeKnowledge(Throwable cause) {
        log.warn("[TwinKnowledge][CircuitBreaker] 下游 sp_svc_resume 不可用或已熔断，触发优雅降级 cause={}",
                cause == null ? "unknown" : cause.getMessage());

        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /**
     * 【联动】由 {@code TwinResumeSyncListener} 收到 RabbitMQ {@code resume.updated} 事件后调用，清除陈旧快照。
     */
    public void evictCache() {
        lastKnownBundle.set(null);
        log.info("[TwinKnowledge] 已清除数字分身简历缓存快照");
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
                        "auto_awesome", List.of("构建 flsp 平铺式双栈 Monorepo", "落地 GraalVM Native 与数字分身微服务"),
                        "closeup_upward", 1)
        );
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "虚拟线程、自定义 Starter、Spring Security 7、@HttpExchange", 1),
                new SkillDto(2L, "Flutter / Dart", "Flutter Web & 3D 交互", 90,
                        "Pub Workspaces、Bloc & Cubit、Freezed、go_router", 2)
        );
        List<ProjectDto> projects = List.of(
                new ProjectDto(1L, "flsp-monorepo", "flsp 全栈 3D 叙事作品集平台",
                        "Java 25 微服务 + Flutter Web 3D 滚轮交互", "全栈架构",
                        "平铺式双栈 Monorepo，集成 4 个 Spring Boot 4 微服务与 Flutter Web 3D 叙事前端。",
                        null, null, List.of("Java 25", "Spring Boot 4", "Flutter Web", "GraalVM Native"),
                        "https://github.com/eneisyou/flsp", "https://eneisyou.me", true, 1)
        );
        return new ResumeBundleDto(profile, experiences, skills, projects);
    }

    public record KnowledgeSnapshot(
            ResumeBundleDto bundle,
            boolean degraded,
            String toolUsed
    ) {
    }
}
