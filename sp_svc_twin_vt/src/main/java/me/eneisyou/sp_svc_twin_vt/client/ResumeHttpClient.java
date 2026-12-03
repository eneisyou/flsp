package me.eneisyou.sp_svc_twin_vt.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 【L1 文件定位】简历微服务声明式 HTTP 客户端接口（Spring Framework 7 {@code @HttpExchange} + 虚拟线程同步 I/O 实战）
 * <p>
 * - 职责：向本服务提供类型安全的下游简历全量聚合包拉取接口，底层由 {@code RestClient} 在 Java 25 虚拟线程中同步发起 HTTP 调用，
 *   网络等待期间自动卸载载体线程，彻底消除引入响应式 {@code WebClient} 或重型 OpenFeign 的复杂度。
 * - 上下游引用：
 *   * 代理装配方：{@link me.eneisyou.sp_svc_twin_vt.config.TwinHttpClientConfig#resumeHttpClient}；
 *   * 业务调用方：{@link me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService#loadResumeBundle()}（外挂 Spring 7 {@code @Retryable} 与 Resilience4j {@code @CircuitBreaker}）；
 *   * 远端目标端点：简历微服务对外暴露的 {@code GET /api/v1/resume/bundle} 接口。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端类级路径前缀注解，告诉框架本接口里所有远程调用都要自动拼上下游简历服务的 "/api/v1/resume" 基础路径。
@HttpExchange("/api/v1/resume")
public interface ResumeHttpClient {

    /**
     * 【作用】以幂等只读方式向下游简历微服务请求最新个人档案、履历、技能与作品集聚合包，并由 Jackson 3 自动反序列化为统一响应信封。
     */
    // 【注解】@GetExchange：声明式 HTTP GET 方法注解，标识本远程调用为安全幂等的只读拉取操作，因此可以放心叠加 Spring 7 原生 @Retryable 指数退避重试。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();
}
