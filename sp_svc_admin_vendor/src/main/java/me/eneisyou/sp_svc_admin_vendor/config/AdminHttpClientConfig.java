package me.eneisyou.sp_svc_admin_vendor.config;

import me.eneisyou.sp_svc_admin_vendor.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vendor.client.VisitorAdminClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】后台管理专用 {@code @HttpExchange} 客户端代理装配配置
 * <p>
 * - 职责：将 {@link ResumeAdminClient} 与 {@link VisitorAdminClient} 两个声明式接口装配为 Spring 单例 Bean，
 *   分别指向下游 {@code sp_svc_resume}（默认 8081）与 {@code sp_svc_visitor}（默认 8082）。
 * - 关键避坑说明（为什么必须显式配置 {@link JdkClientHttpRequestFactory}）：
 *   Java 传统的 {@code HttpURLConnection} 底层实现不认识 HTTP {@code PATCH} 方法，直接调用 {@code @PatchExchange}
 *   会抛出 {@code ProtocolException: Invalid HTTP method: PATCH}。改用基于 JDK 11+/25 内置 {@code java.net.http.HttpClient}
 *   的 {@link JdkClientHttpRequestFactory} 后，就能原生支持 HTTP/2 与包含 {@code PATCH} 在内的全量标准动词，且无需引入额外的 Apache HttpClient 依赖。
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，容器启动时会解析内部所有 @Bean 方法并注册下游 HTTP 客户端代理。
@Configuration
public class AdminHttpClientConfig {

    // 【注解】@Bean：将动态生成的 ResumeAdminClient 代理注册进 Spring 容器，供 AdminGatewayService 与 ResumeAdminController 注入使用。
    @Bean
    public ResumeAdminClient resumeAdminClient(
            // 【注解】@Value：从 application.yaml 或环境变量 RESUME_SERVICE_URL 读取下游简历服务根地址，未配置时回退到 http://localhost:8081。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeAdminClient.class);
    }

    // 【注解】@Bean：将动态生成的 VisitorAdminClient 代理注册进 Spring 容器，并显式配置 JdkClientHttpRequestFactory 以稳定支持 PATCH 审核请求。
    @Bean
    public VisitorAdminClient visitorAdminClient(
            // 【注解】@Value：从 application.yaml 或环境变量 VISITOR_SERVICE_URL 读取下游访客服务根地址，未配置时回退到 http://localhost:8082。
            @Value("${me.eneisyou.clients.visitor-url:http://localhost:8082}") String visitorUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(visitorUrl)
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(VisitorAdminClient.class);
    }
}
