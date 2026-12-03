package me.eneisyou.sp_svc_twin_r4j.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 【L1 文件定位】简历微服务声明式 HTTP 客户端接口（基于 Spring Framework 7 原生 {@code @HttpExchange}）
 * <p>
 * - 职责：以纯接口方式声明对下游简历微服务全量聚合包的只读拉取契约，彻底告别早期需要引入庞大 Spring Cloud OpenFeign 套件的繁重做法。
 * - 为什么在 Spring Boot 4 中统一采用 {@code @HttpExchange} 配合 {@code RestClient}？
 *   因为它是 Spring 框架自身原生内置的声明式客户端标准，零第三方依赖、与 GraalVM AOT 原生镜像完美兼容，
 *   并且在本服务中可与 Resilience4j 断路器及重试切面无缝协作，保持清晰直观的同步调用栈。
 * - 上下游引用：
 *   * 动态代理装配方：{@link me.eneisyou.sp_svc_twin_r4j.config.TwinHttpClientConfig#resumeHttpClient}；
 *   * 业务调用方：{@link me.eneisyou.sp_svc_twin_r4j.service.TwinKnowledgeService#loadResumeBundle}；
 *   * 远端目标端点：简历微服务对外暴露的 {@code GET /api/v1/resume/bundle} 接口。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端类级路径前缀注解，告诉代理工厂将本接口下所有方法统一挂载到 "/api/v1/resume" 路径前缀下，并自动与配置好的 baseUrl 拼接。
@HttpExchange("/api/v1/resume")
public interface ResumeHttpClient {

    /**
     * 【作用】向下游简历微服务发起 {@code GET {resumeUrl}/api/v1/resume/bundle} 请求，并由 Spring Boot 4 默认装配的 Jackson 3 自动反序列化为统一信封对象。
     */
    // 【注解】@GetExchange：声明式 HTTP GET 请求方法注解，指示 RestClient 代理以幂等只读方式拉取候选人最新简历聚合包，适合在调用外层安全叠加自动重试与熔断保护。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();
}
