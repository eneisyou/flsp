package me.eneisyou.sp_svc_twin_vt.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 【文件定位】简历微服务声明式 HTTP 客户端接口（sp_svc_twin_vt/.../client/ResumeHttpClient.java）
 * <p>
 * - 所属层级：后端跨服务客户端层（client/）。
 * - 【作用与原理】
 *   使用 Spring Framework 7 原生 {@code @HttpExchange} 声明下游简历微服务的查询接口，开发者无需手写 URL 拼接和 JSON 解析代码。
 *   底层由同步 {@code RestClient} 发起请求；在 Java 25 虚拟线程开启后，等待网络返回时会自动释放底层操作系统线程，
 *   因此无需引入复杂的响应式 {@code WebClient} 或第三方 OpenFeign 就能获得高并发吞吐。
 * - 【依赖来源】
 *   本文件只定义接口，运行时的动态代理对象由 {@link me.eneisyou.sp_svc_twin_vt.config.TwinHttpClientConfig#resumeHttpClient}
 *   通过 {@code HttpServiceProxyFactory} 创建并注册为 Spring 单例 Bean。
 * - 【调用链路】
 *   {@link me.eneisyou.sp_svc_twin_vt.service.TwinKnowledgeService#loadResumeBundle()}（外挂 Resilience4j {@code @CircuitBreaker} 与 Spring 7 {@code @Retryable}）→
 *   本接口代理 → 下游简历微服务 {@code GET /api/v1/resume/bundle}。
 */
// 【注解】@HttpExchange（来自 Spring Web）：声明式 HTTP 客户端类级路径前缀注解，
//   告诉代理工厂本接口里所有方法都要自动拼上下游简历服务的 `/api/v1/resume` 前缀。
@HttpExchange("/api/v1/resume")
public interface ResumeHttpClient {

    /**
     * 【作用与原理】以幂等只读方式拉取下游简历微服务的最新全量聚合包（个人简介、工作经历、技能与作品集），
     * 并由 Jackson 3 自动反序列化为统一返回包装对象 {@link ApiResponse}。
     */
    // 【注解】@GetExchange（来自 Spring Web）：声明该方法对应 `HTTP GET /api/v1/resume/bundle`；
    //   因为只读 GET 接口天然幂等，上层可以安全叠加 Spring 7 `@Retryable` 指数退避重试，不会产生重复数据。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();
}
