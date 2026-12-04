package me.eneisyou.sp_svc_admin_vanilla.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【文件定位】站点根路径跳转与独立登录页渲染控制器（sp_svc_admin_vanilla/.../controller/LoginController.java）
 * <p>
 * - 所属层级：后端 Web 控制层（controller/） -> 认证业务域。
 * - 【作用与原理】
 *   负责两件简单而明确的入口路由工作：
 *   1. 访问根路径 {@code /} 时直接 302 重定向到 {@code /admin}，让已登录管理员直达总览页、未登录访客由安全链引导至登录页；
 *   2. 响应 {@code GET /admin/login}，渲染独立登录页面 {@code templates/auth/login.html}。
 * - 【调用链路】
 *   <ul>
 *     <li>未登录访问 {@code GET /} 或 {@code GET /admin} → Spring Security 7 拦截并 302 跳转至 {@code /admin/login}；</li>
 *     <li>{@code GET /admin/login} 命中本类 {@link #loginPage()} → Thymeleaf 渲染 {@code auth/login.html}（引入 {@code common/head.html}）；</li>
 *     <li>用户提交登录表单 {@code POST /admin/login} → 直接由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminSecurityConfig} 配置的表单登录过滤器接管校验，本类无需手写 POST 处理方法。</li>
 *   </ul>
 * - 【避坑提醒】
 *   使用 {@code @Controller} 而非 {@code @RestController}，既让返回值按 Thymeleaf 视图名和 {@code redirect:} 语法解析，
 *   也确保避开 {@code sp_lib_config} 中 {@code GlobalExceptionHandler} 只针对 {@code @RestController} 的 JSON 异常接管。
 */
// 【注解】@Controller（来自 Spring MVC）：声明本类为服务端渲染页面控制器，支持返回 Thymeleaf 逻辑视图名和 "redirect:" 重定向指令。
@Controller
public class LoginController {

    // =========================================================================
    // 【分区】根路径入口跳转与自定义登录页面路由
    // =========================================================================

    /**
     * 【作用与原理】当用户直接打开后台根地址 {@code http://localhost:8184/} 时，发出 HTTP 302 重定向到 {@code /admin}。
     */
    // 【注解】@GetMapping("/")（来自 Spring MVC）：映射站点根路径 HTTP GET 请求。
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/admin";
    }

    /**
     * 【作用与原理】渲染认证业务域下的独立登录模板 {@code templates/auth/login.html}（不继承后台顶部导航母版）。
     */
    // 【注解】@GetMapping("/admin/login")（来自 Spring MVC）：映射登录页展示请求，该路径已在 AdminSecurityConfig 白名单中匿名放行。
    @GetMapping("/admin/login")
    public String loginPage() {
        return "auth/login";
    }
}
