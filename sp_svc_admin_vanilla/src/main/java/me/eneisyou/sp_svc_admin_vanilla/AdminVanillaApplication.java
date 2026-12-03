package me.eneisyou.sp_svc_admin_vanilla;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】纯原生 SSR 管理后台微服务启动入口（{@code sp_svc_admin_vanilla}，默认端口 8184）
 * <p>
 * - 职责：拉起采用「纯原生模块化 CSS + 原生现代 ES JS（零第三方前端框架）」路线的 Thymeleaf SSR 管理后台，
 *   以无数据库直连的 BFF（Backend for Frontend）形态管理 {@code sp_svc_resume}（8081）与 {@code sp_svc_visitor}（8082）。
 * - 上下游联动：
 *   * 安全防线：{@code AdminSecurityConfig}（Spring Security 7 表单登录、BCrypt 哈希与 Session/Cookie CSRF 防护）；
 *   * 韧性容错：{@code AdminResilienceConfig} + {@code AdminGatewayService}（Spring Framework 7 原生零外部依赖 {@code @Retryable}）；
 *   * 业务域模板：{@code src/main/resources/templates/{common,auth,dashboard,projects,visitors}/*.html}。
 * - 架构对照：与兄弟模块 {@code sp_svc_admin_vendor}（端口 8084）在后端架构、功能与模板业务域目录上 100% 对称，
 *   专门用于对比「零第三方前端依赖的纯原生 Web 标准方案」与「Tailwind v4 + HTMX + Alpine 方案」的研发取舍。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解，扫描 me.eneisyou.sp_svc_admin_vanilla 根包下的全部组件，
// 并自动装配 Tomcat、Thymeleaf 视图引擎、Spring Security 7 与 Actuator 健康探针；专项开关保持独立在对应配置类中。
@SpringBootApplication
public class AdminVanillaApplication {

    /**
     * 【作用】JVM 程序入口方法，启动 {@code sp_svc_admin_vanilla} 纯原生管理后台微服务（默认监听 8184 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(AdminVanillaApplication.class, args);
    }
}
