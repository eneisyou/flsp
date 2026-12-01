package me.eneisyou.sp_svc_twin.config;

import me.eneisyou.sp_svc_twin.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin.client.VisitorHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】声明式 HTTP 服务代理装配工厂（{@code RestClient} + {@code HttpServiceProxyFactory}）
 * <p>
 * - 职责：读取 {@code application.yaml} 中可被云端环境变量覆盖的下游地址（{@code RESUME_SERVICE_URL} / {@code VISITOR_SERVICE_URL}），
 *   为 {@link ResumeHttpClient} 和 {@link VisitorHttpClient} 生成受 Spring IoC 容器托管的动态代理 Bean。
 * - 为什么使用 {@code RestClient} 而不是已进入维护模式的 {@code RestTemplate}？
 *   【原理】{@code RestClient} 是 Spring 6.1+ / Boot 4 现代流式同步 HTTP 客户端，配合 Java 25 虚拟线程可获得媲美响应式
 *   {@code WebClient} 的高吞吐，却保留了极其直观的同步栈追踪调试体验！
 *   【性质】[Spring Boot 4 官方推荐标准]
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，集中定义并装配跨微服务 @HttpExchange 动态代理 Bean
@Configuration
public class TwinHttpClientConfig {

    // 【注解】@Bean：将方法返回值注册为 Spring 容器单例 Bean（按类型 ResumeHttpClient 供 TwinKnowledgeService 注入）
    //   - 底层机制：RestClientAdapter 将现代同步 RestClient 桥接至 HttpServiceProxyFactory，从而把纯接口变成可执行真实 HTTP 调用的代理。
    @Bean
    public ResumeHttpClient resumeHttpClient(
            // 【注解】@Value：从 application.yaml / RESUME_SERVICE_URL 注入下游简历服务根地址（默认本地 http://localhost:8081）
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                .build();
        // 【原理】将 RestClient 适配为通用 HttpExchangeAdapter，再通过代理工厂把纯接口变成可注入的 HTTP 客户端 Bean
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeHttpClient.class);
    }

    // 【注解】@Bean：装配访客微服务声明式 HTTP 客户端代理 Bean（供 TwinChatService 与 TwinResumeAiTools 注入）
    @Bean
    public VisitorHttpClient visitorHttpClient(
            // 【注解】@Value：从 application.yaml / VISITOR_SERVICE_URL 注入下游访客服务根地址（默认本地 http://localhost:8082）
            @Value("${me.eneisyou.clients.visitor-url:http://localhost:8082}") String visitorUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(visitorUrl)
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(VisitorHttpClient.class);
    }
}
