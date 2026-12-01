package me.eneisyou.sp_svc_admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【L1 文件定位】管理后台微服务启动入口（{@code sp_svc_admin}，默认端口 8084）
 * <p>
 * - 无数据库直连设计（BFF / 控制面模式）：本服务本身不持有数据库表，全部读写均通过 Spring 7 {@code @HttpExchange}
 *   聚合调用 {@code sp_svc_resume}（8081）与 {@code sp_svc_visitor}（8082），严守微服务「各自私有数据库」铁律！
 * - 上下游联动：
 *   * 安全拦截：{@code AdminSecurityConfig}（Spring Security 7 表单登录 + CSRF）；
 *   * 容错重试：{@code AdminResilienceConfig} + {@code AdminGatewayService}（Spring 7 原生 {@code @Retryable}）；
 *   * 模板渲染：{@code src/main/resources/templates/*.html}（Thymeleaf SSR）。
 */
// 【注解】@SpringBootApplication：Spring Boot 顶层组合启动注解（@SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan）
//   - 底层机制：以 me.eneisyou.sp_svc_admin 为根扫描全部 Controller/Service/Config，并自动装配经典平台线程 Tomcat、
//     Thymeleaf 视图解析器、Spring Security 7 过滤链与 Actuator 健康探针；
//   - [规范] 主启动类保持零额外 @Enable* 注解，将 @EnableWebSecurity / @EnableResilientMethods 分别独立到对应配置类。
@SpringBootApplication
public class AdminApplication {

    /**
     * 【作用】JVM 启动入口，拉起管理后台 BFF 微服务（默认监听 8084 端口）。
     */
    public static void main(String[] args) {
        SpringApplication.run(AdminApplication.class, args);
    }
}
