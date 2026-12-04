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
 * 【文件定位】声明式 HTTP 服务代理装配配置类（sp_svc_twin_vt/.../config/TwinHttpClientConfig.java）
 * <p>
 * - 所属层级：后端基础设施配置层（config/）。
 * - 【作用与原理】
 *   从 {@code application.yaml}（可由云端环境变量覆盖）读取下游简历服务与访客服务的根地址，
 *   使用 Spring Boot 4 同步流式客户端 {@link RestClient} 搭配 {@link HttpServiceProxyFactory}，
 *   分别为 {@link ResumeHttpClient} 和 {@link VisitorHttpClient} 生成受 Spring 容器管理的动态代理单例 Bean。
 * - 【对比学习】为什么开启 Java 25 虚拟线程后，同步 {@code RestClient} 比响应式 {@code WebClient} 更顺手？
 *   在虚拟线程模式下，{@code RestClient} 发起同步网络调用并在等待对端回包时会自动挂起虚拟线程、释放底层操作系统线程；
 *   开发者无需编写复杂的 {@code Mono}/{@code Flux} 响应式链式代码，就能以最直观的同步顺序代码获得接近响应式的高并发能力，
 *   并且出错时的异常堆栈也清晰可读。
 * - 【依赖来源】
 *   <ul>
 *     <li>配置项 {@code me.eneisyou.clients.resume-url}（环境变量 {@code RESUME_SERVICE_URL}，默认 {@code http://localhost:8081}）；</li>
 *     <li>配置项 {@code me.eneisyou.clients.visitor-url}（环境变量 {@code VISITOR_SERVICE_URL}，默认 {@code http://localhost:8082}）。</li>
 *   </ul>
 * - 【调用链路】
 *   Spring 启动加载本配置类 → 创建并注册 {@code ResumeHttpClient} 与 {@code VisitorHttpClient} 代理 Bean →
 *   注入到 {@code TwinKnowledgeService}、{@code TwinChatService} 和 {@code TwinResumeAiTools} 中发起跨微服务调用。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明本类为 Spring 配置类，集中创建并管理跨服务 HTTP 代理 Bean，保持主启动类简洁。
@Configuration
public class TwinHttpClientConfig {

    // =========================================================================
    // 【分区】下游微服务声明式 HTTP 代理 Bean 定义
    // =========================================================================

    /**
     * 【作用与原理】构建并注册简历微服务声明式客户端代理，供 {@code TwinKnowledgeService} 在外层断路器与内层重试保护下拉取实时简历。
     */
    // 【注解】@Bean（来自 Spring Framework）：把方法返回的 `ResumeHttpClient` 动态代理注册为容器单例；
    //   业务代码只面向接口编程，自动化集成测试里也可以直接用 `@MockitoBean` 无缝替换掉这个代理。
    @Bean
    public ResumeHttpClient resumeHttpClient(
            // 【注解】@Value（来自 Spring Framework）：读取下游简历服务根地址，未配置环境变量时回退到 `http://localhost:8081`。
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
     * 【作用与原理】构建并注册访客微服务声明式客户端代理，供 {@code TwinChatService} 与 {@code TwinResumeAiTools} 代面试官发送正式邀约。
     */
    // 【注解】@Bean（来自 Spring Framework）：把方法返回的 `VisitorHttpClient` 动态代理注册为容器单例，集中管理发往访客服务的写请求。
    @Bean
    public VisitorHttpClient visitorHttpClient(
            // 【注解】@Value（来自 Spring Framework）：读取下游访客服务根地址，未配置环境变量时回退到 `http://localhost:8082`。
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
