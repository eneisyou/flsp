package me.eneisyou.sp_svc_admin_vanilla;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】纯原生 SSR 管理后台微服务启动入口类（sp_svc_admin_vanilla/.../AdminVanillaApplication.java，默认端口 8184）
 * <p>
 * - 所属层级：微服务主启动入口层。
 * - 【作用与原理】
 *   负责拉起采用“纯原生模块化 CSS + 原生现代 JavaScript（零第三方前端框架）”路线的 Thymeleaf 服务端渲染管理后台。
 *   本服务不直接连接任何数据库，而是作为面向浏览器的聚合后端（BFF），通过 HTTP 客户端统一管理下游的
 *   {@code sp_svc_resume}（默认 8081 端口）与 {@code sp_svc_visitor}（默认 8082 端口）。
 * - 【调用链路】
 *   <ul>
 *     <li>安全防护：{@link me.eneisyou.sp_svc_admin_vanilla.config.AdminSecurityConfig}（Spring Security 7 表单登录、BCrypt 密码哈希与 Session CSRF 防护）；</li>
 *     <li>下游代理：{@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig}（创建 {@code ResumeAdminClient} 与 {@code VisitorAdminClient} 代理对象）；</li>
 *     <li>读操作重试：{@link me.eneisyou.sp_svc_admin_vanilla.config.AdminResilienceConfig} + {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService}（Spring Framework 7 原生 {@code @Retryable}）；</li>
 *     <li>页面模板：{@code src/main/resources/templates/{common,auth,dashboard,projects,visitors}/*.html}。</li>
 *   </ul>
 * - 【对比学习】
 *   与兄弟模块 {@code sp_svc_admin_vendor}（默认端口 8084）在后端接口能力、业务模块划分和模板目录结构上保持完全对称，
 *   专门用来直观对比“纯原生 Web 标准（CSS 自定义属性 + 原生 fetch() + HTML5 {@code <dialog>}）”与
 *   “Tailwind v4 + HTMX + Alpine.js 生态组合”在开发效率和长期维护成本上的取舍。
 */
// 【注解】@SpringBootApplication（来自 Spring Boot）：顶层组合启动注解，等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan。
// 【作用与原理】启动时自动扫描 me.eneisyou.sp_svc_admin_vanilla 包及其子包下的配置类、控制器与业务服务，
//   并自动装配内嵌 Tomcat、Thymeleaf 视图引擎、Spring Security 7、Actuator 健康检查以及 sp_lib_config 公共自动配置。
// 【规则级别】[工程规范] 启动类保持简洁，安全开关与重试开关分别放在 AdminSecurityConfig 与 AdminResilienceConfig 中，方便切片测试按需加载。
@SpringBootApplication
public class AdminVanillaApplication {

    // =========================================================================
    // 【分区】JVM 程序启动入口
    // =========================================================================

    /**
     * 【作用与原理】JVM 主入口方法，引导 Spring Boot 容器启动并开始在 8184 端口（或 {@code PORT} 环境变量指定端口）监听后台管理请求。
     */
    public static void main(String[] args) {
        SpringApplication.run(AdminVanillaApplication.class, args);
    }
}
