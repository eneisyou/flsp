package me.eneisyou.jaxp.svc_admin_vendor.controller;

// 导入 Spring MVC 服务端视图控制器标记注解（区别于 @RestController，返回值按视图名或重定向指令解析）
import org.springframework.stereotype.Controller;
// 导入 Spring MVC HTTP GET 路由映射注解
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【文件定位】站点根路径重定向与独立管理员登录页渲染控制器（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/LoginController.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 服务端渲染控制层（{@code controller/}）。
 * - 【作用与原理】
 *   承担两项最基础的页面入口路由职责：
 *   1. [#rootRedirect()]：将直接访问单体根路径 {@code GET /} 的浏览器 302 重定向到 {@code /admin}（未登录时由 {@code AdminSecurityConfig} 再 302 导向 {@code /admin/login}）；
 *   2. [#loginPage()]：响应 {@code GET /admin/login}，返回逻辑视图名 {@code "auth/login"}，交由 Thymeleaf 渲染不带后台导航栏的独立登录页面 {@code templates/auth/login.html}。
 *   真正的账号密码核验（{@code POST /admin/login}）完全由 {@link me.eneisyou.jaxp.svc_admin_vendor.config.AdminSecurityConfig} 中配置的 Spring Security {@code formLogin} 过滤器接管，本类不手写任何密码比对逻辑。
 * - 【避坑提醒】
 *   管理后台全部控制器必须使用 {@code @Controller} 而非 {@code @RestController}：
 *   一方面保证返回值 {@code "auth/login"} 与 {@code "redirect:/admin"} 被 Thymeleaf 视图解析器正确处理，
 *   另一方面确保公共基座 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java}
 *   （限定 {@code annotations = RestController.class}）不会把后台页面异常误转成 JSON。
 * - 【多对多关联文件】
 *   * 配套安全配置：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java}（{@code .loginPage("/admin/login")} 与匿名放行白名单）
 *   * 渲染目标模板：{@code spring/svc_admin_vendor/src/main/resources/templates/auth/login.html}
 *   * 自动化验证：{@code AdminVendorSecurityTest.java}、{@code AdminVendorPlaywrightIT.java}、{@code spring/app_mybatis/.../MybatisMonolithWiringTest.java}
 */
// 【注解】@Controller（来自 Spring MVC）：
//   作用与效果：声明本类为服务端渲染视图控制器并注册为单例 Bean，方法返回字符串默认作为 Thymeleaf 逻辑视图名或 redirect:/ 重定向指令。
//   等效说明：在 Spring 容器注册层面以 @Component 为元注解；与 @RestController 的本质区别在于本类不含 @ResponseBody，因此不会被 Jackson 3 直接序列化为纯字符串响应体。
@Controller
public class LoginController {

    // =========================================================================
    // 【分区】根路径引导与管理员登录页视图渲染
    // =========================================================================

    /**
     * 【作用与原理】处理对站点根路径 {@code GET /} 的访问，返回 {@code redirect:/admin} 指令触发 HTTP 302 跳转至控制台总览页；
     * 若浏览器尚未登录，{@code AdminSecurityConfig} 会自动拦截 {@code /admin} 并继续重定向至 {@code /admin/login}。
     *
     * @return Spring MVC 重定向视图指令 {@code "redirect:/admin"}
     */
    // 【注解】@GetMapping("/")（来自 Spring Web）：
    //   作用与效果：将 HTTP GET / 映射到本方法。
    //   等效说明：是 @RequestMapping(path = "/", method = RequestMethod.GET) 的简写形式。
    @GetMapping("/")
    public String rootRedirect() {
        // 返回 redirect: 前缀视图名，由 Spring MVC ViewResolver 发出 HTTP 302 指向 /admin
        return "redirect:/admin";
    }

    /**
     * 【作用与原理】响应 {@code GET /admin/login}（已在 {@code AdminSecurityConfig} 加入匿名白名单），交由 Thymeleaf 渲染 {@code src/main/resources/templates/auth/login.html}。
     * 登录失败时的 {@code ?error} 与安全退出后的 {@code ?logout} 查询参数直接在模板内通过 <code>${param.error}</code> / <code>${param.logout}</code> 读取，本方法无需额外拼装模型。
     *
     * @return 逻辑视图名 {@code "auth/login"}（对应 {@code templates/auth/login.html}）
     */
    // 【注解】@GetMapping("/admin/login")（来自 Spring Web）：
    //   作用与效果：将 HTTP GET /admin/login 路由到本方法，与 config/AdminSecurityConfig.java 中的 .loginPage("/admin/login") 精确对应。
    //   等效说明：等价于 @RequestMapping(path = "/admin/login", method = RequestMethod.GET)。
    @GetMapping("/admin/login")
    public String loginPage() {
        // 解析为 classpath:/templates/auth/login.html 独立登录页模板
        return "auth/login";
    }
}
