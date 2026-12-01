package me.eneisyou.sp_svc_admin.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin.client.VisitorAdminClient;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 【L1 文件定位】后台下游读取网关服务（Spring Framework 7 原生 {@code @Retryable} 教学标杆）
 * <p>
 * - 职责：集中封装对下游 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的<b>幂等只读 GET</b> 聚合调用，
 *   并在遇到瞬时网络抖动时自动指数退避重试，提升后台打开成功率。
 * - 为什么只给 GET 读方法加 {@code @Retryable}，绝不随意给 POST 新增项目加自动重试？
 *   【原理/分布式幂等性铁律】GET 查询天然幂等（重放 10 次结果一致）；若给非幂等的 POST 盲目重试，
 *   遇到“服务端已入库但响应超时”时会造成重复数据或二次报错！
 * - Spring Framework 7 vs 旧版 Spring Retry 核心差异：
 *   * <b>零额外依赖</b>：直接内置在 {@code spring-core/spring-context}（由 {@code AdminResilienceConfig} 的 {@code @EnableResilientMethods} 激活）；
 *   * <b>参数语义变化</b>：{@code maxRetries = 2} 表示「首次失败后再重试 2 次（总共最多执行 1 + 2 = 3 次）」，
 *     区别于旧版 {@code spring-retry} 的 {@code maxAttempts}！
 *   * <b>自带退避与抖动</b>：{@code delay} + {@code multiplier} 指数退避 + {@code jitter} 随机抖动防惊群效应。
 */
// 【注解】@Service：注册本下游读取网关为 Spring 业务单例 Bean（容器为其创建动态代理以织入 Spring 7 @Retryable 拦截器）
@Service
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器，注入两个 @HttpExchange 下游客户端代理
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeAdminClient resumeAdminClient;
    private final VisitorAdminClient visitorAdminClient;

    /**
     * 【作用】带 Spring 7 原生自动重试的简历聚合包拉取（1 次首次 + 最多 2 次指数退避重试）。
     */
    // 【注解】@Retryable：Spring Framework 7 原生零外部依赖重试注解（由 AdminResilienceConfig 的 @EnableResilientMethods 激活）
    //   - 底层机制：抛出未捕获异常时自动按指数退避重试（maxRetries=2 表示最多共执行 1+2=3 次；delay=100ms 初始等待；multiplier=2.0 倍增；jitter=20ms 随机抖动防惊群）；
    //   - [强制/幂等原则] 仅用于幂等只读 GET，绝不用于非幂等 POST 写操作；
    //   - [对照] 与 sp_svc_visitor 的 @ConcurrencyLimit（并发舱壁）和 sp_svc_twin 的 Resilience4j @CircuitBreaker（熔断状态机）形成完整容错对照。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<ResumeBundleDto> fetchResumeBundle() {
        return resumeAdminClient.getBundle();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的项目列表拉取（验证用例见 {@code AdminSecurityTest#shouldRetryTransientReadFailureViaSpring7Retryable}）。
     */
    // 【注解】@Retryable：项目列表幂等读取重试（首次失败后最多重试 2 次，初始退避 50ms + 10ms 随机抖动）
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public ApiResponse<List<ProjectDto>> fetchProjects() {
        return resumeAdminClient.listProjects();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的全量访客留言拉取。
     */
    // 【注解】@Retryable：全量访客留言幂等读取重试（对抗 sp_svc_visitor 冷启动或瞬时网络抖动）
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<VisitorMessageDto>> fetchAllMessages() {
        return visitorAdminClient.listAllMessages();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的项目点赞统计拉取。
     */
    // 【注解】@Retryable：项目点赞统计幂等读取重试（最多重试 2 次，指数退避）
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<ProjectLikeStatsDto>> fetchProjectStats() {
        return visitorAdminClient.listStats();
    }
}
