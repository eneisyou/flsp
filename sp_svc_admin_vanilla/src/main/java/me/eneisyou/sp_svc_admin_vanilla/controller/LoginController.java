package me.eneisyou.sp_svc_admin_vanilla.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【L1 文件定位】根路径跳转与独立管理员登录页渲染控制器（认证业务域 {@code templates/auth/login.html}）
 * <p>
 * - 职责：将站点根路径重定向至控制台首页，并为 Spring Security 7 表单登录渲染纯原生 CSS 风格的登录页面。
 * - 上下游联动：与 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminSecurityConfig} 的 {@code .loginPage("/admin/login")} 精确配对。
 */
// 【注解】@Controller：声明本类为 Thymeleaf SSR 视图控制器，返回逻辑视图名或 Spring MVC 重定向指令。
@Controller
public class LoginController {

    /**
     * 【作用】访问根路径 {@code /} 时直接 302 跳转至 {@code /admin}，未登录时再被安全链引导到登录页。
     */
    // 【注解】@GetMapping：将 HTTP GET / 映射至根路径重定向处理方法。
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/admin";
    }

    /**
     * 【作用】渲染认证业务域下的登录页模板 {@code templates/auth/login.html}。
     */
    // 【注解】@GetMapping：将 HTTP GET /admin/login 映射至登录页面渲染（该路径已在安全白名单中匿名放行）。
    @GetMapping("/admin/login")
    public String loginPage() {
        return "auth/login";
    }
}
