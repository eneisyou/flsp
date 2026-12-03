package me.eneisyou.sp_svc_admin_vendor.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 【L1 文件定位】Spring Security 7 后台表单鉴权、静态资源白名单与 CSRF 防护核心配置
 * <p>
 * - 职责：保护所有 {@code /admin/**} 管理端页面、表单提交与 HTMX 局部写操作端点，仅对登录页、本地静态资产与健康探针放行。
 * - 现代 Spring Security 7 关键设计：
 *   1) 采用组件化的 {@link SecurityFilterChain} Bean 与 Lambda DSL，彻底替代早已移除的 {@code WebSecurityConfigurerAdapter} 继承写法；
 *   2) <b>严格保留默认 CSRF 防护</b>：服务端渲染后台基于浏览器 Cookie + Session 维持登录态，必须开启 CSRF 令牌校验：
 *      普通 HTML 表单依靠 Thymeleaf {@code th:action} 自动注入隐藏域 {@code _csrf}，
 *      HTMX 异步局部请求依靠 {@code templates/common/head.html} 输出的 {@code <meta name="_csrf">} 配合 {@code static/js/admin-htmx-csrf.js} 自动填入请求头；
 *   3) 使用强哈希 {@link BCryptPasswordEncoder} 保护环境变量注入的管理员口令。
 * - 上下游联动：
 *   * 登录视图：{@code templates/auth/login.html}；
 *   * 退出登录表单：{@code templates/common/navbar.html}；
 *   * 安全与 HTMX 测试：{@code AdminVendorSecurityTest}。
 */
// 【注解】@Configuration：声明本类为 Spring Security 安全配置类，提供过滤链、密码编码器与管理员身份源 Bean。
@Configuration
// 【注解】@EnableWebSecurity：开启 Spring Security 7 Web 安全过滤链装配，将下方声明的 SecurityFilterChain 挂载到 Servlet 请求管线。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity：开启方法级安全切面支持，允许未来在任意 Service 或 Controller 方法上补充 @PreAuthorize 细粒度鉴权。
@EnableMethodSecurity
public class AdminSecurityConfig {

    /**
     * 【作用】构建 Spring Security 7 请求过滤链，遵循「最具体白名单在前、最小权限兜底在后」的顺序规则。
     */
    // 【注解】@Bean：注册自定义 SecurityFilterChain，取代 Spring Boot 默认的随机密码 Basic Auth 行为。
    @Bean
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：登录页面、本地静态 CSS/JS（含 vendor 目录）、图片资源以及云原生健康探针
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**", "/actuator/health").permitAll()
                        // 2. 管理后台全部业务页面、表单提交与 HTMX 局部交互端点均要求持有 ADMIN 角色（自动匹配 ROLE_ADMIN）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 其余任意未显式列出的路径一律要求已完成登录认证，实现最小权限安全兜底
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")          // 未登录访问受保护页面时，自动 302 跳转至自定义 Thymeleaf 登录页
                        .loginProcessingUrl("/admin/login") // Spring Security 过滤器拦截 POST /admin/login 并完成账号密码校验
                        .defaultSuccessUrl("/admin", true)  // 认证通过后固定进入控制台总览仪表盘
                        .failureUrl("/admin/login?error")   // 认证失败回跳登录页并附带 ?error 参数触发红字提示
                        .permitAll()
                )
                .logout(logout -> logout
                        // 退出登录只接受携带合法 CSRF 令牌的 POST 请求，防止恶意页面通过图片或链接诱导管理员被强制登出
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }

    /**
     * 【作用】声明 BCrypt 强哈希密码编码器（自带随机盐并可抵抗 GPU 离线暴力破解），杜绝明文或弱哈希口令校验。
     */
    // 【注解】@Bean：注册全局 PasswordEncoder，供 Spring Security 认证提供者在登录阶段比对提交口令与内存哈希值。
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用】构建基于环境变量注入的单管理员内存数据源，启动时即通过 BCrypt 加密托管口令。
     */
    // 【注解】@Bean：注册 InMemoryUserDetailsManager 作为单管理员身份数据源，既避免维护多余用户表，又适配 Serverless 环境变量注入。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value：注入管理员登录账号（优先读取环境变量 ADMIN_USERNAME，本地开发默认为 admin）。
            @Value("${me.eneisyou.sp-svc-admin-vendor.username:admin}") String username,
            // 【注解】@Value：注入管理员登录密码（优先读取环境变量 ADMIN_PASSWORD，生产环境必须通过 Secret Manager 覆盖）。
            @Value("${me.eneisyou.sp-svc-admin-vendor.password:admin2026}") String password,
            PasswordEncoder passwordEncoder
    ) {
        UserDetails admin = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN")
                .build();
        return new InMemoryUserDetailsManager(admin);
    }
}
