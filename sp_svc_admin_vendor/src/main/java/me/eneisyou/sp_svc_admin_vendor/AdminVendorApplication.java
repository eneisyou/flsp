package me.eneisyou.sp_svc_admin_vendor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】现代服务端渲染管理后台微服务启动类（sp_svc_admin_vendor/.../AdminVendorApplication.java，默认端口 8084）
 * <p>
 * - 所属层级：后台管理微服务应用启动入口层。
 * - 【作用与原理】
 *   负责启动采用「Tailwind CSS v4 Standalone CLI + 本地静态化 HTMX + Alpine.js」方案的 Thymeleaf 服务端渲染管理后台。
 *   本服务不直接连接数据库，而是作为面向浏览器的聚合后台服务（BFF），通过声明式 HTTP 客户端统一管理
 *   {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）。
 * - 【调用链路】
 *   <ul>
 *     <li>安全过滤链：{@link me.eneisyou.sp_svc_admin_vendor.config.AdminSecurityConfig}（Spring Security 7 表单登录、BCrypt 密码哈希与 Session/Cookie CSRF 防护）；</li>
 *     <li>容错重试配置：{@link me.eneisyou.sp_svc_admin_vendor.config.AdminResilienceConfig} + {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService}（Spring Framework 7 原生 {@code @Retryable}）；</li>
 *     <li>页面模板目录：{@code src/main/resources/templates/{common,auth,dashboard,projects,visitors}/*.html}。</li>
 *   </ul>
 * - 【对比学习】
 *   本模块与兄弟模块 {@code sp_svc_admin_vanilla}（默认端口 8184）实现完全相同的后台业务能力，方便开发者对照学习「Tailwind + HTMX + Alpine 本地静态文件」与「纯原生 CSS + 原生 ES JS」两种服务端渲染路线。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：顶层组合启动注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
//   告诉 Spring 从 me.eneisyou.sp_svc_admin_vendor 根包开始扫描全部控制器、服务和配置类，并自动装配内嵌 Tomcat、Thymeleaf 模板引擎和 Spring Security 7。
// 【规则级别】[工程规范] 为了让启动类保持简洁，@EnableWebSecurity 与 @EnableResilientMethods 分别放在各自独立的配置类中声明，避免启动类堆满注解。
@SpringBootApplication
public class AdminVendorApplication {

    // =========================================================================
    // 【分区】JVM 启动主入口
    // =========================================================================

    /**
     * 【作用与原理】JVM 标准主入口方法，启动 {@code sp_svc_admin_vendor} 后台管理微服务（默认监听 8084 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(AdminVendorApplication.class, args);
    }
}
