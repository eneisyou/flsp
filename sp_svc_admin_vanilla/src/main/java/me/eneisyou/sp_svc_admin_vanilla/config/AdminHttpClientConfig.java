package me.eneisyou.sp_svc_admin_vanilla.config;

import me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.client.VisitorAdminClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】纯原生后台专用 {@code @HttpExchange} 声明式代理配置
 * <p>
 * - 职责：构建指向 {@code sp_svc_resume}（8081）与 {@code sp_svc_visitor}（8082）的 {@link RestClient} 声明式代理 Bean。
 * - 关键原理说明：显式配置 {@link JdkClientHttpRequestFactory}（底层基于 JDK 内置 {@code java.net.http.HttpClient}），
 *   彻底解决传统 {@code HttpURLConnection} 无法发送 HTTP {@code PATCH} 动词的经典问题，同时免引入额外 HTTP 客户端库。
 */
// 【注解】@Configuration：声明本类为 Spring 客户端装配配置类，统一注册两个下游微服务代理 Bean。
@Configuration
public class AdminHttpClientConfig {

    // 【注解】@Bean：将 ResumeAdminClient 动态代理注册到 Spring 容器，供 AdminGatewayService 与 ResumeAdminController 注入。
    @Bean
    public ResumeAdminClient resumeAdminClient(
            // 【注解】@Value：读取环境变量 RESUME_SERVICE_URL 或配置项，默认指向本地 http://localhost:8081。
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

    // 【注解】@Bean：将 VisitorAdminClient 动态代理注册到 Spring 容器，配备 JdkClientHttpRequestFactory 保障 @PatchExchange 正常执行。
    @Bean
    public VisitorAdminClient visitorAdminClient(
            // 【注解】@Value：读取环境变量 VISITOR_SERVICE_URL 或配置项，默认指向本地 http://localhost:8082。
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
