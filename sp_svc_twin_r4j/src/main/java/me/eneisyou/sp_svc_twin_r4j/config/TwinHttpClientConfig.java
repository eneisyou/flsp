package me.eneisyou.sp_svc_twin_r4j.config;

import me.eneisyou.sp_svc_twin_r4j.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_r4j.client.VisitorHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】声明式 HTTP 服务客户端代理装配配置类（{@code RestClient} + {@code HttpServiceProxyFactory}）
 * <p>
 * - 职责：从运行环境配置读取下游简历服务与访客服务的基础地址，使用 Spring Boot 4 现代流式客户端 {@code RestClient}
 *   分别为 {@link ResumeHttpClient} 和 {@link VisitorHttpClient} 生成受 Spring IoC 容器托管的动态代理 Bean。
 * - 为什么使用 {@code RestClient} 替代老旧的 {@code RestTemplate}？
 *   {@code RestTemplate} 已进入维护模式且 API 风格陈旧冗长；{@code RestClient} 不仅提供更流畅的链式构建体验，
 *   还与 {@code @HttpExchange} 声明式接口天然契合，同时便于在单元测试中通过 {@code @MockitoBean} 一键替换成可控替身。
 * - 上下游引用：
 *   * 配置来源：读取 {@code application.yaml} 中的 {@code me.eneisyou.clients.resume-url} 与 {@code visitor-url}；
 *   * 消费方：向 {@code TwinKnowledgeService}、{@code TwinChatService} 与 {@code TwinResumeAiTools} 注入代理实例。
 */
// 【注解】@Configuration：声明本类为 Spring 基础设施配置类，容器启动时会解析其中的 @Bean 工厂方法并将生成的 HTTP 代理客户端纳入依赖注入体系。
@Configuration
public class TwinHttpClientConfig {

    /**
     * 【作用】构建并注册简历微服务声明式 HTTP 客户端代理 Bean，供知识源服务在 Resilience4j 熔断与重试保护下实时拉取简历聚合包。
     */
    // 【注解】@Bean：将本工厂方法返回的 ResumeHttpClient 动态代理注册为容器单例 Bean，使下游业务服务无需感知底层 HTTP 细节即可像调用本地接口一样发起远程请求。
    @Bean
    public ResumeHttpClient resumeHttpClient(
            // 【注解】@Value：从配置文件或云端环境变量 RESUME_SERVICE_URL 动态注入简历服务根地址，本地未配置时安全回退到 http://localhost:8081。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                .build();
        // 先用 RestClientAdapter 把 RestClient 桥接成通用交换适配器，再由 HttpServiceProxyFactory 为接口生成可执行网络请求的代理对象
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeHttpClient.class);
    }

    /**
     * 【作用】构建并注册访客微服务声明式 HTTP 客户端代理 Bean，供数字分身编排服务与 Spring AI 工具集代发面试邀约。
     */
    // 【注解】@Bean：将本工厂方法返回的 VisitorHttpClient 动态代理注册为容器单例 Bean，统一收口所有发往访客微服务的出站 HTTP 调用。
    @Bean
    public VisitorHttpClient visitorHttpClient(
            // 【注解】@Value：从配置文件或云端环境变量 VISITOR_SERVICE_URL 动态注入访客服务根地址，本地未配置时安全回退到 http://localhost:8082。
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
