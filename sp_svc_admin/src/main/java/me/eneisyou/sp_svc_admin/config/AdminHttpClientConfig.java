package me.eneisyou.sp_svc_admin.config;

import me.eneisyou.sp_svc_admin.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin.client.VisitorAdminClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】后台管理专用 {@code @HttpExchange} 代理配置（{@link JdkClientHttpRequestFactory} 避坑示范）
 * <p>
 * - 为什么这里必须显式指定 {@code .requestFactory(new JdkClientHttpRequestFactory())}？
 *   【原理/经典 HTTP PATCH 大坑】Java 传统底层 {@code HttpURLConnection}（{@code SimpleClientHttpRequestFactory}）
 *   不支持 HTTP {@code PATCH} 方法，调用 {@code VisitorAdminClient#approveMessage}（{@code @PatchExchange}）时会直接抛出
 *   {@code ProtocolException: Invalid HTTP method: PATCH}！
 *   切换为基于现代 {@code java.net.http.HttpClient}（JDK 11+/25 内置）的 {@link JdkClientHttpRequestFactory} 后，
 *   原生完美支持 HTTP/2 与全部 REST 动词（含 PATCH），且无需引入额外的 Apache HttpClient 依赖！
 *   【性质】[Spring Boot 4 + @PatchExchange 必避坑]
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，统一装配后台调用下游微服务的 @HttpExchange 动态代理 Bean
@Configuration
public class AdminHttpClientConfig {

    // 【注解】@Bean：注册 ResumeAdminClient 代理 Bean，底层使用现代 JDK HttpClient 工厂支持全量 HTTP 动词与 HTTP/2
    @Bean
    public ResumeAdminClient resumeAdminClient(
            // 【注解】@Value：注入下游简历服务地址（优先取环境变量 RESUME_SERVICE_URL，默认 http://localhost:8081）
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

    // 【注解】@Bean：注册 VisitorAdminClient 代理 Bean（显式配备 JdkClientHttpRequestFactory 以避免 @PatchExchange 抛 ProtocolException）
    @Bean
    public VisitorAdminClient visitorAdminClient(
            // 【注解】@Value：注入下游访客服务地址（优先取环境变量 VISITOR_SERVICE_URL，默认 http://localhost:8082）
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
