package me.eneisyou.sp_svc_twin_r4j.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * 【文件定位】简历微服务声明式 HTTP 客户端接口（sp_svc_twin_r4j/.../client/ResumeHttpClient.java）
 * <p>
 * - 所属层级：后端远程调用层（client/）。
 * - 【作用与原理】
 *   只声明接口方法和请求路径，不手写任何 HTTP 发包或 JSON 解析代码；运行期由 Spring 7 原生的
 *   {@code HttpServiceProxyFactory} 结合 {@code RestClient} 自动生成实现类代理，发起真正的 HTTP GET 请求。
 * - 【依赖来源】
 *   本接口本身不能直接 {@code new}；它的具体动态代理对象是在
 *   {@link me.eneisyou.sp_svc_twin_r4j.config.TwinHttpClientConfig#resumeHttpClient} 中用 {@code @Bean} 创建并注册进 Spring 容器的。
 * - 【对比学习】
 *   早年 Spring Cloud 项目常需要额外引入 OpenFeign 套件；在 Spring Boot 4 / Spring Framework 7 中，
 *   原生内置的 {@code @HttpExchange} + {@code RestClient} 零第三方依赖且天生兼容 GraalVM 原生镜像，已成为官方首选。
 * - 【调用链路】
 *   {@code TwinKnowledgeService#loadResumeBundle()} → 本接口动态代理 → HTTP {@code GET {resumeUrl}/api/v1/resume/bundle} →
 *   {@code sp_svc_resume_jpa}（8081）或 {@code sp_svc_resume_mybatis}（8181）。
 */
// 【注解】@HttpExchange("/api/v1/resume")（来自 Spring Framework 7）：类级别声明式 HTTP 路径前缀，
//   所有接口方法都会自动拼接在这个前缀和配置好的基础域名后面。
@HttpExchange("/api/v1/resume")
public interface ResumeHttpClient {

    /**
     * 【作用与原理】向简历微服务发送 {@code GET /api/v1/resume/bundle} 请求，并由 Jackson 3 自动把返回的 JSON 转为 {@code ApiResponse<ResumeBundleDto>}。
     * 【规则级别】[架构取舍] 这是一个幂等的只读查询请求，因此在调用它的 {@code TwinKnowledgeService#loadResumeBundle()} 上可以安全叠加自动重试。
     */
    // 【注解】@GetExchange("/bundle")（来自 Spring Framework 7）：声明该方法发送 HTTP GET 请求到 `/api/v1/resume/bundle`。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();
}
