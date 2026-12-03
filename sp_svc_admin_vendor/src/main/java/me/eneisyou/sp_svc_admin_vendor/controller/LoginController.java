package me.eneisyou.sp_svc_admin_vendor.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 【L1 文件定位】根路径重定向与独立管理员登录页渲染控制器（认证业务域 {@code templates/auth/login.html}）
 * <p>
 * - 职责：将站点根路径 {@code /} 引导至管理控制台，并为 Spring Security 7 表单登录渲染专属登录页面。
 * - 上下游联动：
 *   * 与 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminSecurityConfig} 中声明的 {@code .loginPage("/admin/login")} 精确配对；
 *   * 登录表单提交的 {@code POST /admin/login} 由 Spring Security 过滤链直接拦截处理，控制器无需重复编写登录校验逻辑。
 */
// 【注解】@Controller：声明本类为 Spring MVC 服务端渲染视图控制器，返回逻辑视图名交由 Thymeleaf 解析。
@Controller
public class LoginController {

    /**
     * 【作用】访问根路径 {@code /} 时返回 302 重定向到 {@code /admin}，未登录状态下会继续被安全过滤链导向登录页。
     */
    // 【注解】@GetMapping：将 HTTP GET / 映射至根路径跳转方法。
    @GetMapping("/")
    public String rootRedirect() {
        return "redirect:/admin";
    }

    /**
     * 【作用】渲染位于认证业务域目录下的自定义管理员登录模板 {@code templates/auth/login.html}。
     */
    // 【注解】@GetMapping：将 HTTP GET /admin/login 映射至登录页渲染方法（该路径已在 AdminSecurityConfig 白名单放行）。
    @GetMapping("/admin/login")
    public String loginPage() {
        return "auth/login";
    }
}
