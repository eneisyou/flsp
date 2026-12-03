package me.eneisyou.sp_svc_admin_vendor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】现代 SSR 管理后台微服务启动入口（{@code sp_svc_admin_vendor}，默认端口 8084）
 * <p>
 * - 职责：拉起采用「Tailwind CSS v4 Standalone CLI + 本地 Vendor 化 HTMX + Alpine.js」方案的 Thymeleaf SSR 管理后台，
 *   以无数据库直连的 BFF（Backend for Frontend）形态聚合管理 {@code sp_svc_resume}（8081）与 {@code sp_svc_visitor}（8082）。
 * - 上下游联动：
 *   * 安全防线：{@code AdminSecurityConfig}（Spring Security 7 表单登录、BCrypt 哈希与 Session/Cookie CSRF 防护）；
 *   * 韧性容错：{@code AdminResilienceConfig} + {@code AdminGatewayService}（Spring Framework 7 原生零外部依赖 {@code @Retryable}）；
 *   * 业务域模板：{@code src/main/resources/templates/{common,auth,dashboard,projects,visitors}/*.html}。
 * - 架构对照：与兄弟模块 {@code sp_svc_admin_vanilla}（端口 8184）提供完全相同的业务功能与后端能力，方便直观对比两种 SSR 前端资产路线。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
// 用于从 me.eneisyou.sp_svc_admin_vendor 根包开始扫描本模块的全部控制器、服务与配置类，并自动装配 Tomcat、Thymeleaf 与 Spring Security 7。
// 为了保持启动类职责单一，@EnableWebSecurity 与 @EnableResilientMethods 分别下沉到各自专属配置类中声明。
@SpringBootApplication
public class AdminVendorApplication {

    /**
     * 【作用】JVM 程序入口方法，启动 {@code sp_svc_admin_vendor} 管理后台微服务（默认监听 8084 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(AdminVendorApplication.class, args);
    }
}
