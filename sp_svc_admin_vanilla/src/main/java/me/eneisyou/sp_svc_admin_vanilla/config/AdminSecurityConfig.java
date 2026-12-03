package me.eneisyou.sp_svc_admin_vanilla.config;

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
 * 【L1 文件定位】Spring Security 7 后台表单鉴权、静态资产白名单与 CSRF 防护核心配置（Vanilla 路线）
 * <p>
 * - 职责：保护所有 {@code /admin/**} 页面、传统表单提交与原生 {@code fetch()} 异步写端点，
 *   仅对登录页、纯原生 CSS/JS 静态资源与健康检查端点匿名放行。
 * - CSRF 与原生 {@code fetch()} 协同说明：
 *   * 传统 HTML 表单提交依赖 Thymeleaf {@code th:action} 自动生成的隐藏域 {@code _csrf}；
 *   * 原生 {@code static/js/visitor-actions.js} 发起 {@code fetch()} 请求时，通过 {@code static/js/admin-csrf.js}
 *     从 {@code templates/common/head.html} 的 {@code <meta name="_csrf">} 读取令牌并写入对应请求头，
 *     完整保留 Spring Security 7 默认 CSRF 防线！
 */
// 【注解】@Configuration：声明本类为 Spring Security 安全配置类，提供过滤链、BCrypt 编码器与用户数据源 Bean。
@Configuration
// 【注解】@EnableWebSecurity：开启 Spring Security 7 Web 安全过滤链装配，采用现代 Lambda DSL 替代旧版适配器继承。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity：开启方法级安全切面（支持 @PreAuthorize 等细粒度方法鉴权），形成纵深防御。
@EnableMethodSecurity
public class AdminSecurityConfig {

    /**
     * 【作用】构建 Spring Security 7 请求鉴权过滤链，遵循「具体放行规则在前、最小权限兜底在后」原则。
     */
    // 【注解】@Bean：注册自定义 SecurityFilterChain Bean，接管整站身份认证、角色鉴权、表单登录与安全退出流程。
    @Bean
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：自定义登录页、纯原生模块化 CSS/JS 静态资源、图片与云端健康探针
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**", "/actuator/health").permitAll()
                        // 2. 所有管理端页面、表单与原生 fetch 写端点均要求持有 ADMIN 角色（对应 ROLE_ADMIN）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 其余未显式匹配的路径一律要求完成登录认证，杜绝意外裸奔接口
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .defaultSuccessUrl("/admin", true)
                        .failureUrl("/admin/login?error")
                        .permitAll()
                )
                .logout(logout -> logout
                        // 退出登录仅接受携带 CSRF 令牌的 POST 请求，防跨站强制登出
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }

    /**
     * 【作用】注册 BCrypt 强哈希密码编码器，确保管理员口令在内存中不以明文留存。
     */
    // 【注解】@Bean：向容器暴露全局 BCryptPasswordEncoder，供登录认证器核验密码哈希。
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用】加载外部环境变量注入的单管理员账号，经 BCrypt 哈希后托管于内存态 {@link InMemoryUserDetailsManager}。
     */
    // 【注解】@Bean：注册管理员身份源，支持通过 ADMIN_USERNAME / ADMIN_PASSWORD 环境变量无状态配置。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value：注入管理员账号名（默认 admin，可通过 ADMIN_USERNAME 覆盖）。
            @Value("${me.eneisyou.sp-svc-admin-vanilla.username:admin}") String username,
            // 【注解】@Value：注入管理员口令（本地默认 admin2026，生产环境强制经由 Secret Manager 覆盖）。
            @Value("${me.eneisyou.sp-svc-admin-vanilla.password:admin2026}") String password,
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
