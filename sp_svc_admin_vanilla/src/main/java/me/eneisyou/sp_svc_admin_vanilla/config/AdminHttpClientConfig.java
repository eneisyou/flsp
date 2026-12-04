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
 * 【文件定位】声明式 HTTP 客户端代理装配配置类（sp_svc_admin_vanilla/.../config/AdminHttpClientConfig.java）
 * <p>
 * - 所属层级：后端配置层（config/）。
 * - 【作用与原理】
 *   从 {@code application.yaml} 或环境变量读取下游 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）的基础地址，
 *   使用 Spring Boot 4 推荐的同步流式客户端 {@link RestClient} 与 {@link HttpServiceProxyFactory}，
 *   为 {@link ResumeAdminClient} 和 {@link VisitorAdminClient} 两个声明式接口在运行期生成代理对象并注册进 Spring 容器。
 * - 【依赖来源】
 *   本类两个 {@code @Bean} 方法创建的动态代理对象，正是 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService}、
 *   {@link me.eneisyou.sp_svc_admin_vanilla.controller.ResumeAdminController} 与
 *   {@link me.eneisyou.sp_svc_admin_vanilla.controller.VisitorAdminController} 构造器中自动注入的客户端实例来源。
 * - 【避坑提醒】
 *   必须显式传入 {@link JdkClientHttpRequestFactory}（底层使用 JDK 内置的 {@code java.net.http.HttpClient}），
 *   不要退回旧版 {@code SimpleClientHttpRequestFactory}（底层基于 {@code HttpURLConnection}），
 *   因为传统 {@code HttpURLConnection} 不支持 {@code PATCH} 动词，调用 {@code VisitorAdminClient#approveMessage} 时会直接报错。
 * - 【规则级别】[框架强制] 使用 {@code @PatchExchange} 且不引入第三方 HTTP 客户端库时，必须配备支持 HTTP PATCH 的现代 {@code ClientHttpRequestFactory}。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个 Spring 配置类，容器启动时会执行其中的 @Bean 方法并把返回的代理实例注册为单例 Bean。
@Configuration
public class AdminHttpClientConfig {

    // =========================================================================
    // 【分区】声明式下游微服务客户端动态代理 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】创建并注册 {@link ResumeAdminClient} 的动态代理实例，指向下游简历微服务的根地址。
     * 【调用链路】注册进 Spring 容器后，自动注入到 {@code AdminGatewayService}（只读重试）与 {@code ResumeAdminController}（增删改写操作）的构造器中。
     */
    // 【注解】@Bean（来自 Spring Framework）：把生成的 ResumeAdminClient 动态代理注册进 Spring 容器。
    @Bean
    public ResumeAdminClient resumeAdminClient(
            // 【注解】@Value（来自 Spring Framework）：从 application.yaml 或 RESUME_SERVICE_URL 环境变量读取简历服务地址；
            //   冒号后面的 http://localhost:8081 是本地联调时的默认值。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                // 使用 JDK 内置现代 HttpClient 请求工厂，统一支持 GET/POST/PUT/PATCH/DELETE，无需额外引入 Apache HttpClient 或 OkHttp
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        // 先用 RestClientAdapter 把 RestClient 包装成统一适配器，再由 HttpServiceProxyFactory 为接口生成可执行网络请求的代理类
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeAdminClient.class);
    }

    /**
     * 【作用与原理】创建并注册 {@link VisitorAdminClient} 的动态代理实例，指向下游访客微服务的根地址，并确保 {@code @PatchExchange} 正常发送 PATCH 请求。
     * 【调用链路】注册进 Spring 容器后，自动注入到 {@code AdminGatewayService}（留言与统计只读查询）与 {@code VisitorAdminController}（审核与删除操作）的构造器中。
     */
    // 【注解】@Bean（来自 Spring Framework）：把生成的 VisitorAdminClient 动态代理注册进 Spring 容器。
    @Bean
    public VisitorAdminClient visitorAdminClient(
            // 【注解】@Value（来自 Spring Framework）：从 application.yaml 或 VISITOR_SERVICE_URL 环境变量读取访客服务地址；
            //   冒号后面的 http://localhost:8082 是本地联调时的默认值。
            @Value("${me.eneisyou.clients.visitor-url:http://localhost:8082}") String visitorUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(visitorUrl)
                // 显式启用 JDK 内置 HttpClient 工厂，保证审核留言的 HTTP PATCH 请求能够正常发出
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(VisitorAdminClient.class);
    }
}
