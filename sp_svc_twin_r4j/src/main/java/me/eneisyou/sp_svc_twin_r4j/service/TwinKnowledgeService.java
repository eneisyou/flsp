package me.eneisyou.sp_svc_twin_r4j.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ExperienceDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/// 【文件定位】受断路器与重试保护的简历知识源服务（sp_svc_twin_r4j/.../service/TwinKnowledgeService.java）
///
/// - 所属层级：后端业务服务层（service/）。
/// - 【作用与原理】
///   专门负责经同进程契约 [ResumeModuleApi] 向简历模块拉取实时数据，并用 Resilience4j 的外层 `@CircuitBreaker` + 内层 `@Retry` 做好双层保护：
///   遇到瞬时数据库或 Redis 抖动时，由内层重试自动重试恢复；如果持续故障或全部重试都失败，
///   则由外层断路器统计失败率、达标后跳闸（后续请求直接快速失败），并转去执行 [#fallbackResumeBundle(Throwable)]
///   按“最近一次成功的内存缓存 → 内置静态默认简历”两级兜底，确保数字分身永远不会直接报错白屏。
/// - 【依赖来源】
///   构造器注入的 `resumeModuleApi` 接口定义在 `ja_lib_common/.../api/ResumeModuleApi.java`，
///   在模块化单体 `sp_app_flsp_jpa` 中由同进程 `sp_svc_resume_jpa` 直连提供。
/// - 【避坑提醒】
///   1. 在 `application.yaml` 中必须把 `circuit-breaker-aspect-order` 设为 1（外层）、`retry-aspect-order` 设为 2（内层），
///      否则默认顺序下断路器的 `fallbackMethod` 会在第 1 次失败时就把异常吞掉，导致外层的 `@Retry` 彻底失效！
///   2. [#loadResumeBundle()] 内部绝对不要自己用 `try-catch` 把异常吃掉，必须把异常抛给外层 AOP 代理，
///      重试切面和断路器切面才能感知到失败。
/// - 【调用链路】
///   `TwinChatService` / `TwinResumeAiTools` → 本服务代理（`@CircuitBreaker` → `@Retry`） →
///   [ResumeModuleApi#getBundle()] → 失败时转交 [#fallbackResumeBundle(Throwable)]；
///   当同进程简历模块写库后，会发布 [ResumeUpdatedLocalEvent]，由本类 [#onResumeUpdated(ResumeUpdatedLocalEvent)] 瞬时清空本地降级快照。
// 【注解】@Slf4j（来自 Lombok）：生成日志对象 `log`，记录断路器降级原因和缓存清理日志。
@Slf4j
// 【注解】@Service（来自 Spring Framework）：注册为业务层单例 Bean，由 Spring AOP 为它生成包含熔断与重试切面的动态代理。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：生成包含 `final` 字段的构造器，由 Spring 自动注入 `ResumeModuleApi` 契约实现。
@RequiredArgsConstructor
public class TwinKnowledgeService {

    // =========================================================================
    // 【分区】工具标识常量、注入客户端与内存缓存引用
    // =========================================================================

    public static final String TOOL_LIVE_RESUME = "resume_module_api.get_bundle";
    public static final String TOOL_FALLBACK_CACHE = "fallback_cached_resume";
    public static final String TOOL_FALLBACK_STATIC = "fallback_static_knowledge";

    // 【依赖来源】同进程简历业务模块契约接口 Bean（定义于 `ja_lib_common/.../api/ResumeModuleApi.java`）
    private final ResumeModuleApi resumeModuleApi;
    // 【作用与原理】使用无锁线程安全的 AtomicReference 保留最近一次成功拉回的简历快照，作为下游断连时的第一级高保真兜底数据
    private final AtomicReference<ResumeBundleDto> lastKnownBundle = new AtomicReference<>();

    // =========================================================================
    // 【分区】受双层容错保护的简历拉取方法、降级兜底与缓存清理
    // =========================================================================

    /// 【作用与原理】经同进程 [ResumeModuleApi] 向简历模块拉取全量简历包；成功后刷新本地缓存快照，失败或返回空数据时抛出异常交给外层重试与断路器接管。
    // 【注解】@CircuitBreaker（来自 Resilience4j 2.4.0）：读取 `application.yaml` 中 `"resumeService"` 熔断规则（order=1 外层）；
    //   当断路器已跳闸为 OPEN 或内层重试全部耗尽后，自动调用同类的 `fallbackResumeBundle` 返回两级兜底数据。
    @CircuitBreaker(name = "resumeService", fallbackMethod = "fallbackResumeBundle")
    // 【注解】@Retry（来自 Resilience4j 2.4.0）：读取 `application.yaml` 中 `"resumeService"` 重试规则（order=2 内层），
    //   对这个幂等只读接口在遇到瞬时数据库/缓存抖动时按指数退避最多尝试 3 次（首次 + 2 次重试）。
    @Retry(name = "resumeService")
    public KnowledgeSnapshot loadResumeBundle() {
        ResumeBundleDto bundle = resumeModuleApi.getBundle();
        if (bundle == null) {
            // 下游返回空对象同样算调用失败，必须主动抛异常才能触发内层重试和外层断路器统计
            throw new IllegalStateException("简历模块返回空数据");
        }
        lastKnownBundle.set(bundle);
        return new KnowledgeSnapshot(bundle, false, TOOL_LIVE_RESUME);
    }

    /// 【作用与原理】断路器触发降级时的兜底方法：优先返回内存中保存的最近一次实时简历，若从未拉取成功过则返回内置静态档案。
    /// 【规则级别】《框架强制》 降级方法必须与原方法位于同一个类、返回值类型相同，并在末尾多加一个 [Throwable] 参数，
    /// 这样才能同时接住远程网络异常和断路器跳闸后抛出的 `CallNotPermittedException`。
    public KnowledgeSnapshot fallbackResumeBundle(Throwable cause) {
        log.warn("[TwinKnowledge][R4J][CircuitBreaker] 简历模块不可用或断路器已跳闸，自动切换两级优雅降级 cause={}",
                cause == null ? "unknown" : cause.getMessage());

        ResumeBundleDto cached = lastKnownBundle.get();
        if (cached != null) {
            return new KnowledgeSnapshot(cached, true, TOOL_FALLBACK_CACHE);
        }
        return new KnowledgeSnapshot(defaultFallbackBundle(), true, TOOL_FALLBACK_STATIC);
    }

    /// 【作用与原理】监听同进程简历模块发布的 [ResumeUpdatedLocalEvent]，零网络开销瞬时清空本地降级快照。
    // 【注解】@EventListener（来自 Spring Framework）：订阅同进程内简历写库后发布的轻量事件。
    @EventListener
    public void onResumeUpdated(ResumeUpdatedLocalEvent event) {
        evictCache();
        log.info("[TwinKnowledge][R4J] 收到进程内简历变更事件 source={} reason={}，已清空降级快照",
                event.sourceModule(), event.reason());
    }

    /// 【作用与原理】清空内存中缓存的最近一次简历快照。
    public void evictCache() {
        lastKnownBundle.set(null);
        log.info("[TwinKnowledge][R4J] 已清除数字分身内存中的最近简历缓存快照");
    }

    private ResumeBundleDto defaultFallbackBundle() {
        ProfileDto profile = new ProfileDto(
                0L,
                "Eneisyou",
                "Full-Stack Engineer · Java 25 / Spring Boot 4 / Flutter",
                "专注日本 SIer 模块化单体与云原生架构、跨端 Flutter 3D 交互体验与 Spring AI 工程落地的全栈开发者。",
                "Tokyo / Remote",
                "hello@eneisyou.me",
                "https://github.com/eneisyou/flsp",
                "assets/models/avatar.glb",
                true
        );
        List<ExperienceDto> experiences = List.of(
                new ExperienceDto(1L, "2024 - 至今", "全栈与 AI 工程实践", "Java 25 + Flutter 架构研发",
                        "auto_awesome", List.of("构建 flsp 平铺式双栈 Monorepo 模块化单体", "落地 Resilience4j 四件套与双路线数字分身模块"),
                        "closeup_upward", 1)
        );
        List<SkillDto> skills = List.of(
                new SkillDto(1L, "Java / Spring", "Java 25 & Spring Boot 4", 92,
                        "模块化单体、虚拟线程、Resilience4j 容错四件套、StringRedisTemplate、Spring Security 7", 1),
                new SkillDto(2L, "Flutter / Dart", "Flutter Web & 3D 交互", 90,
                        "Pub Workspaces、Riverpod / Bloc / Cubit、Freezed、go_router", 2)
        );
        List<ProjectDto> projects = List.of(
                new ProjectDto(1L, "flsp-monorepo", "flsp 全栈 3D 叙事作品集平台",
                        "Java 25 模块化单体 + Flutter Web 3D 滚轮交互", "全栈架构",
                        "平铺式双栈 Monorepo，集成可切换装配的 Spring Boot 4 模块化单体对照实现与 Flutter Web 3D 叙事前端。",
                        null, null, List.of("Java 25", "Spring Boot 4", "Modular Monolith", "Flutter Web"),
                        "https://github.com/eneisyou/flsp", "https://eneisyou.me", true, 1)
        );
        return new ResumeBundleDto(profile, experiences, skills, projects);
    }

    /// 【作用与原理】封装一次简历读取的结果，同时附带“是否处于降级模式”和“实际命中的数据源标识”，方便上层构造返回内容。
    public record KnowledgeSnapshot(
            ResumeBundleDto bundle,
            boolean degraded,
            String toolUsed
    ) {
    }
}
