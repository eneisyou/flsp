package me.eneisyou.sp_svc_admin_vendor.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【文件定位】根路径跳转与独立管理员登录页渲染控制器（sp_svc_admin_vendor/.../controller/LoginController.java）
 * <p>
 * - 所属层级：后端服务端渲染控制器层（controller/）。
 * - 【作用与原理】
 *   负责两件简单的入口引导工作：把站点根路径 {@code /} 重定向到 {@code /admin}，以及为 Spring Security 7 表单登录
 *   渲染位于认证目录下的独立登录模板 {@code templates/auth/login.html}。
 * - 【调用链路】
 *   <ul>
 *     <li>未登录访问 {@code GET /} -> 本类返回 {@code redirect:/admin} -> Spring Security 7 拦截并 302 跳转至 {@code /admin/login} -> 本类返回视图名 {@code "auth/login"} -> Thymeleaf 渲染登录卡片；</li>
 *     <li>管理员在登录页提交 {@code POST /admin/login} 时，请求会被 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminSecurityConfig} 的 {@code formLogin} 过滤器直接拦截校验，本控制器不需要再手写密码比对逻辑。</li>
 *   </ul>
 * - 【避坑提醒】
 *   管理后台控制器必须使用 {@code @Controller} 而不是 {@code @RestController}：一方面是为了让返回值按 Thymeleaf 视图名和重定向指令解析，
 *   另一方面可以避免触发公共库 {@code sp_lib_config} 里只拦截 {@code @RestController} 的 {@code GlobalExceptionHandler} 把页面异常转成 JSON。
 */
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染视图控制器，返回值作为逻辑视图名或 redirect 指令交给视图解析器处理。
@Controller
public class LoginController {

    // =========================================================================
    // 【分区】根路径引导与自定义登录页渲染
    // =========================================================================

    /**
     * 【作用与原理】访问站点根路径 {@code /} 时返回 302 重定向到 {@code /admin}；若尚未登录，Spring Security 过滤链会继续把浏览器导向登录页。
     */
    // 【注解】@GetMapping（来自 Spring Web）：把 HTTP GET / 请求交给本方法处理。
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/admin";
    }

    /**
     * 【作用与原理】渲染位于认证目录下的自定义管理员登录页面 {@code templates/auth/login.html}。
     * 【依赖来源】该路径已在 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminSecurityConfig} 中加入匿名白名单，未登录用户可以直接打开。
     */
    // 【注解】@GetMapping（来自 Spring Web）：把 HTTP GET /admin/login 请求交给本方法处理，与安全配置中的 .loginPage("/admin/login") 严格对应。
    @GetMapping("/admin/login")
    public String loginPage() {
        return "auth/login";
    }
}
