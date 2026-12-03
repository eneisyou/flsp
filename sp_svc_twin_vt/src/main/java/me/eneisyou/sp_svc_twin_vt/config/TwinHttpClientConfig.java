package me.eneisyou.sp_svc_twin_vt.config;

import me.eneisyou.sp_svc_twin_vt.client.ResumeHttpClient;
import me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/**
 * 【L1 文件定位】声明式 HTTP 服务代理装配工厂（{@code RestClient} + {@code HttpServiceProxyFactory}）
 * <p>
 * - 职责：读取可由云端环境变量动态覆盖的下游微服务根地址，利用 Spring Boot 4 现代同步流式客户端 {@code RestClient}
 *   为 {@link ResumeHttpClient} 和 {@link VisitorHttpClient} 构建受 Spring 容器托管的声明式代理 Bean。
 * - 为什么在虚拟线程服务中同步 {@code RestClient} 是比响应式 {@code WebClient} 更舒适的选择？
 *   在 Java 25 虚拟线程开启后，{@code RestClient} 发起网络 I/O 阻塞等待时会自动让出底层操作系统载体线程，
 *   既能获得媲美响应式编程的极高并发吞吐，又完全保留了线性易读的同步代码风格与清晰直观的异常堆栈！
 * - 上下游引用：
 *   * 配置来源：读取 {@code application.yaml} 中的 {@code me.eneisyou.clients.resume-url} 与 {@code visitor-url}；
 *   * 消费方：向 {@code TwinKnowledgeService}、{@code TwinChatService} 与 {@code TwinResumeAiTools} 注入代理对象。
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，集中定义并装配面向下游微服务的声明式 HTTP 客户端代理 Bean，保持主启动类干净纯粹。
@Configuration
public class TwinHttpClientConfig {

    /**
     * 【作用】装配简历微服务声明式 HTTP 客户端代理 Bean，供知识源服务在 Spring 7 重试与 Resilience4j 断路器保护下实时拉取简历数据。
     */
    // 【注解】@Bean：将工厂方法生成的 ResumeHttpClient 动态代理注册为 Spring 容器单例，使业务代码仅需依赖接口即可发起远程 HTTP 调用且易于在测试中用 @MockitoBean 替换。
    @Bean
    public ResumeHttpClient resumeHttpClient(
            // 【注解】@Value：注入下游简历微服务根地址（优先读取环境变量 RESUME_SERVICE_URL，本地未设置时默认指向 http://localhost:8081）。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeHttpClient.class);
    }

    /**
     * 【作用】装配访客微服务声明式 HTTP 客户端代理 Bean，供对话编排服务与 Spring AI 工具集代面试官提交正式面试邀约。
     */
    // 【注解】@Bean：将工厂方法生成的 VisitorHttpClient 动态代理注册为 Spring 容器单例，统一收口发往访客微服务的跨服务写请求。
    @Bean
    public VisitorHttpClient visitorHttpClient(
            // 【注解】@Value：注入下游访客微服务根地址（优先读取环境变量 VISITOR_SERVICE_URL，本地未设置时默认指向 http://localhost:8082）。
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
