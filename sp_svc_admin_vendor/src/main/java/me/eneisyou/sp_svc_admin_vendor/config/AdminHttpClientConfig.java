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

/// 【文件定位】管理后台声明式 HTTP 客户端代理装配配置类（sp_svc_admin_vendor/.../config/AdminHttpClientConfig.java）
///
/// - 所属层级：后端配置层（config/）。
/// - 【作用与原理】
///   读取 `application.yaml` 中的下游微服务根地址，利用 Spring Boot 4 推荐的同步流式客户端 [RestClient]
///   与 [HttpServiceProxyFactory]，在运行期为 [ResumeAdminClient] 和 [VisitorAdminClient]
///   接口生成真正能发网络请求的代理实例，并注册进 Spring 容器。
/// - 【依赖来源】
///   `AdminGatewayService`、`ResumeAdminController` 和 `VisitorAdminController`
///   构造器里注入的 `ResumeAdminClient` 与 `VisitorAdminClient` Bean，全部来源于本类的两个 `@Bean` 方法。
/// - 【避坑提醒】
///   为什么要显式指定 [JdkClientHttpRequestFactory]？
///   Java 传统的 `HttpURLConnection` 底层实现不支持 HTTP `PATCH` 方法，直接调用 `VisitorAdminClient#approveMessage`
///   上的 `@PatchExchange` 会抛出 `ProtocolException: Invalid HTTP method: PATCH`。
///   改用基于 JDK 11+/25 内置 `java.net.http.HttpClient` 的 [JdkClientHttpRequestFactory] 后，
///   就能原生支持 HTTP/2 和包括 `PATCH` 在内的全部标准请求方法，同时不需要额外引入 Apache HttpClient 依赖。
/// - 【规则级别】`[框架强制]` 使用 `@PatchExchange` 且未引入 Apache/OkHttp 客户端时，必须切换底层请求工厂以支持 PATCH 动词。
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个 Spring 配置类，启动时会执行其中的 @Bean 方法并把返回值放进容器。
@Configuration
public class AdminHttpClientConfig {

    // =========================================================================
    // 【分区】声明式 HTTP 客户端动态代理 Bean 注册
    // =========================================================================

    /// 【作用与原理】创建并注册 [ResumeAdminClient] 动态代理 Bean，指向下游 `sp_svc_resume` 的根地址。
    /// 【调用链路】注册后自动注入到 `AdminGatewayService`（只读重试查询）与 `ResumeAdminController`（写操作）。
    // 【注解】@Bean（来自 Spring Framework）：把动态生成的 ResumeAdminClient 代理对象注册为容器单例 Bean。
    @Bean
    public ResumeAdminClient resumeAdminClient(
            // 【注解】@Value（来自 Spring Framework）：从 application.yaml 或环境变量 RESUME_SERVICE_URL 读取简历服务根地址，未配置时默认指向 http://localhost:8081。
            @Value("${me.eneisyou.clients.resume-url:http://localhost:8081}") String resumeUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(resumeUrl)
                // 统一使用基于 JDK 内置 HttpClient 的请求工厂，支持 HTTP/2 与全部标准 HTTP 方法
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        // 先用 RestClientAdapter 包装 RestClient，再通过 HttpServiceProxyFactory 为接口生成可执行网络调用的代理类
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(ResumeAdminClient.class);
    }

    /// 【作用与原理】创建并注册 [VisitorAdminClient] 动态代理 Bean，指向下游 `sp_svc_visitor` 的根地址，
    /// 并显式启用 [JdkClientHttpRequestFactory] 以支持审核接口的 HTTP `PATCH` 请求。
    /// 【调用链路】注册后自动注入到 `AdminGatewayService`（只读重试查询）与 `VisitorAdminController`（审核与删除）。
    // 【注解】@Bean（来自 Spring Framework）：把动态生成的 VisitorAdminClient 代理对象注册为容器单例 Bean。
    @Bean
    public VisitorAdminClient visitorAdminClient(
            // 【注解】@Value（来自 Spring Framework）：从 application.yaml 或环境变量 VISITOR_SERVICE_URL 读取访客服务根地址，未配置时默认指向 http://localhost:8082。
            @Value("${me.eneisyou.clients.visitor-url:http://localhost:8082}") String visitorUrl
    ) {
        RestClient restClient = RestClient.builder()
                .baseUrl(visitorUrl)
                // 必须显式配置 JdkClientHttpRequestFactory，确保 @PatchExchange 发送 PATCH 请求不抛协议异常
                .requestFactory(new JdkClientHttpRequestFactory())
                .build();
        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(VisitorAdminClient.class);
    }
}
