package me.eneisyou.jaxp.svc_admin_vendor;

// 导入 Spring Boot 组合启动注解，为本管理后台模块的独立自动化测试提供上下文扫描根
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 【文件定位】{@code svc_admin_vendor} 独立测试专用启动引导类（spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorTestApplication.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 测试引导层（仅位于 {@code put/java}，绝不打入生产 JAR）。
 * - 【作用与原理】
 *   {@code svc_admin_vendor} 是纯 {@code java-library} 业务域实现库，正式生产环境由静态模块化单体入口
 *   {@code spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java} 统一装配启动；
 *   为了让本模块可以独立运行零浏览器安全测试（{@code *Test.java}）和真实 Chromium Playwright 测试（{@code *IT.java}），
 *   在测试源码集根包下提供本启动类，并显式指定 {@code scanBasePackages} 同时扫描本模块与公共基座 {@code lib_config}。
 * - 【多对多关联文件】
 *   * 复用本启动类的测试类：
 *     - {@code spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java}
 *     - {@code spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java}（同在 {@code put/java} 目录下直接复用本类）
 *   * 配套测试基础配置：{@code spring/svc_admin_vendor/vmodel/d_put/resources/application.yml}
 */
// 【注解】@SpringBootApplication(scanBasePackages = ...)（来自 Spring Boot）：
//   作用与效果：组合注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
//   显式把扫描范围设为 me.eneisyou.jaxp.svc_admin_vendor（本模块全部配置、控制器与服务）与 me.eneisyou.jaxp.lib_config（公共基座组件），
//   确保测试环境下安全过滤链、Thymeleaf、Spring 7 重试代理与公共异常处理边界均按真实方式装配。
@SpringBootApplication(scanBasePackages = {"me.eneisyou.jaxp.svc_admin_vendor", "me.eneisyou.jaxp.lib_config"})
public class AdminVendorTestApplication {
    // 仅作为 @SpringBootTest 启动测试上下文的配置根使用，无需编写 main() 方法
}
