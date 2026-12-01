package me.eneisyou.sp_svc_admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【L1 文件定位】根路径跳转与自定义登录页渲染控制器
 * <p>
 * - 上下游联动：与 {@code AdminSecurityConfig} 中的 {@code .loginPage("/admin/login")} 精确配对；
 *   实际的 {@code POST /admin/login} 账密核验由 Spring Security 过滤器链自动拦截处理，无需手写 POST Controller！
 */
// 【注解】@Controller：声明本类为 Thymeleaf SSR 视图控制器，支持返回视图逻辑名与 "redirect:" 重定向指令
@Controller
public class LoginController {

    /** 【作用】访问根路径 `/` 时直接 302 重定向到 `/admin`（未登录时再被 Security 链导向 `/admin/login`） */
    // 【注解】@GetMapping：映射 HTTP GET /，通过 Spring MVC 重定向前缀 "redirect:/admin" 自动发出 302 跳转
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/admin";
    }

    /** 【作用】渲染自定义暗黑流光风格的 Thymeleaf 登录视图（{@code templates/login.html}） */
    // 【注解】@GetMapping：映射 HTTP GET /admin/login（已在 AdminSecurityConfig 白名单中 permitAll 放行）
    @GetMapping("/admin/login")
    public String loginPage() {
        return "login";
    }
}
