// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 控制层
package me.eneisyou.jaxp.svc_admin_vanilla.controller;

// 导入 Spring MVC @Controller 注解，声明本类为服务端模板视图控制器
import org.springframework.stereotype.Controller;
// 导入 @GetMapping 注解，用于将 HTTP GET 请求映射到具体的控制器方法
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【文件定位】站点根路径跳转与独立登录页渲染控制器（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/LoginController.java}）
 *
 * - 所属层级：后端 Web 控制层（{@code controller/}）→ 认证业务域。
 * - 【作用与原理】
 *   承担两项简洁的入口路由职责：
 *   1. 访客访问单体根路径 {@code /} 时直接返回 HTTP 302 重定向到 {@code /admin}，让已登录管理员直达总览页、未登录访客经安全过滤链自动跳往登录页；
 *   2. 响应 {@code GET /admin/login}，渲染独立登录模板 {@code spring/svc_admin_vanilla/src/main/resources/templates/auth/login.html}（不套用后台顶部导航母版）。
 * - 【调用链路】
 *   - 未登录访问 {@code GET /} → [#rootRedirect()] 返回 {@code redirect:/admin} → 被 {@link me.eneisyou.jaxp.svc_admin_vanilla.config.AdminSecurityConfig}
 *     的 {@code @Order(2)} 安全过滤链拦截并 302 重定向至 {@code /admin/login}；
 *   - {@code GET /admin/login} 命中 [#loginPage()] → Thymeleaf 解析并渲染 {@code templates/auth/login.html}（其中引入 {@code templates/common/head.html}）；
 *   - 管理员在登录页提交 {@code POST /admin/login} → 直接由 Spring Security 7 内置的 {@code UsernamePasswordAuthenticationFilter}
 *     校验账号与 BCrypt 密码哈希（配置在 {@code AdminSecurityConfig#adminSecurityFilterChain}），本控制器无需手写 {@code POST} 处理方法。
 * - 【避坑提醒】
 *   本类必须标注 {@code @Controller} 而非 {@code @RestController}：一方面让返回字符串按 Thymeleaf 逻辑视图名或 {@code redirect:} 指令解析，
 *   另一方面确保避开 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java}
 *   （仅匹配 {@code @RestController}）的 JSON 异常接管。
 */
// 【注解】@Controller（来自 Spring MVC）：
//   - 实际效果：将本类注册为 Spring MVC Web 控制器，方法返回 String 时交由 ViewResolver 解析为 Thymeleaf 模板或 RedirectView。
//   - 等效写法：不可改用 @RestController（它等于 @Controller + @ResponseBody，会把 "auth/login" 当纯文本直接输出而不是渲染页面）。
//   - 选择原因：服务端渲染登录页与 302 跳转必须走视图解析机制。
@Controller
public class LoginController {

    // =========================================================================
    // 【分区】根路径入口跳转与自定义登录页面路由
    // =========================================================================

    /**
     * 【作用与原理】当浏览器直接访问单体根地址（例如 {@code http://localhost:8080/} 或阿里云 FC 域名根路径）时，
     * 返回 Spring MVC 重定向指令，发出 HTTP 302 引导至管理控制台首页 {@code /admin}。
     *
     * @return Spring MVC 重定向逻辑视图名 {@code "redirect:/admin"}。
     */
    // 【注解】@GetMapping("/")（来自 Spring MVC）：
    //   - 实际效果：将站点根路径的 HTTP GET 请求映射到当前方法。
    //   - 等效写法：@RequestMapping(value = "/", method = RequestMethod.GET)。
    //   - 选择原因：@GetMapping 语义单一、可读性更高，是 Spring MVC 现代标准写法。
    @GetMapping("/")
    public String rootRedirect() {
        // 由 Spring MVC RedirectView 发出 HTTP 302 重定向到 /admin（未登录时由安全链继续引导至 /admin/login）
        return "redirect:/admin";
    }

    /**
     * 【作用与原理】响应 {@code GET /admin/login}，返回逻辑视图名 {@code "auth/login"}，
     * 由 Thymeleaf 视图解析器渲染 {@code spring/svc_admin_vanilla/src/main/resources/templates/auth/login.html}。
     *
     * @return Thymeleaf 逻辑视图名 {@code "auth/login"}。
     */
    // 【注解】@GetMapping("/admin/login")（来自 Spring MVC）：
    //   - 实际效果：映射登录页展示请求；该路径已在 AdminSecurityConfig#adminSecurityFilterChain 中声明 permitAll() 匿名放行。
    //   - 等效写法：@RequestMapping(value = "/admin/login", method = RequestMethod.GET)，也可通过 WebMvcConfigurer#addViewControllers 注册无控制器直通视图。
    //   - 选择原因：保留显式控制器方法便于阅读路由清单，并在需要时随时扩展登录页 Model 数据。
    @GetMapping("/admin/login")
    public String loginPage() {
        // 映射到 classpath:/templates/auth/login.html 独立登录页面模板
        return "auth/login";
    }
}
