package me.eneisyou.sp_svc_twin.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 【L1 文件定位】简历微服务声明式 HTTP 客户端接口（Spring 6/7 {@code @HttpExchange} 实战）
 * <p>
 * - 为什么在 Spring Boot 4 中优先用 {@code @HttpExchange} 而不是历史包袱沉重的 Spring Cloud OpenFeign？
 *   【原理】{@code @HttpExchange} 是 Spring Framework 原生内置的声明式 HTTP 接口规范：
 *   1) 零额外第三方依赖，底层直接复用 Spring 现代同步客户端 {@code RestClient}（兼容 Java 25 虚拟线程）；
 *   2) 原生支持 GraalVM AOT 提前编译（静态生成代理类，无运行期动态字节码反射开销）。
 * - 上下游联动：
 *   * 代理实例化：{@link me.eneisyou.sp_svc_twin.config.TwinHttpClientConfig#resumeHttpClient}；
 *   * 目标端点：{@code sp_svc_resume/.../ResumeController#getBundle}（{@code GET /api/v1/resume/bundle}）。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端类级前缀注解（类似服务端 @RequestMapping，取代旧版 Spring Cloud OpenFeign）
//   - 底层机制：由 TwinHttpClientConfig 通过 HttpServiceProxyFactory + RestClientAdapter 生成动态代理，自动拼接 baseUrl + "/api/v1/resume"；
//   - [取舍] 零第三方依赖、原生兼容 GraalVM AOT 编译与 Java 25 虚拟线程。
@HttpExchange("/api/v1/resume")
public interface ResumeHttpClient {

    /**
     * 【作用】声明发送 {@code GET {baseUrl}/api/v1/resume/bundle} 并自动经 Jackson 3 反序列化为 {@code ApiResponse<ResumeBundleDto>}。
     */
    // 【注解】@GetExchange：声明式 HTTP GET 方法注解（@HttpExchange(method = "GET") 的语义化变体）
    //   - [联动] 对应下游 sp_svc_resume/.../ResumeController#getBundle，由 TwinKnowledgeService 在 Resilience4j 断路器保护下调用。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();
}
