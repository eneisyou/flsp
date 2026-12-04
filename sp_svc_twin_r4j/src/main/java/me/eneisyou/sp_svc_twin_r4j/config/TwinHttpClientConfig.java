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
 * 【文件定位】声明式 HTTP 客户端代理装配配置类（sp_svc_twin_r4j/.../config/TwinHttpClientConfig.java）
 * <p>
 * - 所属层级：后端配置层（config/）。
 * - 【作用与原理】
 *   读取 {@code application.yaml} 里配置的下游微服务基础地址，利用 Spring Boot 4 推荐的同步流式客户端
 *   {@link RestClient} 和 {@link HttpServiceProxyFactory}，为 {@link ResumeHttpClient} 与 {@link VisitorHttpClient}
 *   两个接口在运行期生成真正的 HTTP 代理实现类，并注册进 Spring 容器供业务服务注入。
 * - 【依赖来源】
 *   下游服务的业务类（{@code TwinKnowledgeService}、{@code TwinChatService}、{@code TwinResumeAiTools}）构造器里声明的
 *   {@code ResumeHttpClient} 和 {@code VisitorHttpClient} 实例，正是在本类的两个 {@code @Bean} 方法中创建出来的！
 * - 【对比学习】
 *   相比已经进入维护模式的旧版 {@code RestTemplate}，{@code RestClient} 写法更简洁流畅，能够直接驱动 {@code @HttpExchange}
 *   声明式接口，且在测试里可以一行 {@code @MockitoBean} 替换掉，无需手写冗长的 URL 拼接与响应拆包代码。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个配置类，Spring 启动时会执行里面的 `@Bean` 方法并把返回值放进 IoC 容器。
@Configuration
public class TwinHttpClientConfig {

    // =========================================================================
    // 【分区】声明式 HTTP 客户端动态代理 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】创建并注册 {@link ResumeHttpClient} 的动态代理实例，绑定下游简历服务的根地址。
     * 【调用链路】注册进 Spring 容器后，自动注入到 {@code TwinKnowledgeService} 的构造器中。
     */
    // 【注解】@Bean（来自 Spring Framework）：把生成的 `ResumeHttpClient` 代理对象注册为容器单例 Bean。
    @Bean
    public ResumeHttpClient resumeHttpClient(
            // 【注解】@Value（来自 Spring Framework）：从 `application.yaml` 或环境变量读取简历服务地址；
            //   冒号后面是兜底默认值 `http://localhost:8081`，确保未单独配置时本地联调也能直接跑通。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                .build();
        // 先用 RestClientAdapter 把 RestClient 包装成统一适配器，再交给 HttpServiceProxyFactory 为接口生成可执行网络请求的代理对象
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeHttpClient.class);
    }

    /**
     * 【作用与原理】创建并注册 {@link VisitorHttpClient} 的动态代理实例，绑定下游访客服务的根地址。
     * 【调用链路】注册进 Spring 容器后，自动注入到 {@code TwinChatService} 和 {@code TwinResumeAiTools} 的构造器中。
     */
    // 【注解】@Bean（来自 Spring Framework）：把生成的 `VisitorHttpClient` 代理对象注册为容器单例 Bean。
    @Bean
    public VisitorHttpClient visitorHttpClient(
            // 【注解】@Value（来自 Spring Framework）：从配置或环境变量读取访客服务地址，默认指向本机 `http://localhost:8082`。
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
