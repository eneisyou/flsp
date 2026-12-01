package me.eneisyou.sp_svc_admin.config;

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
 * 【L1 文件定位】Spring Security 7 后台表单鉴权与 CSRF 防护核心配置
 * <p>
 * - 职责：保护所有 {@code /admin/**} 管理端页面与表单提交端点，仅放行登录页、静态资源与云端健康探针。
 * - Spring Security 6/7 现代写法要点：
 *   1) 彻底告别已移除的 {@code WebSecurityConfigurerAdapter} 继承写法，改为声明 {@link SecurityFilterChain} Bean；
 *   2) 全部配置统一采用 Lambda DSL（{@code .authorizeHttpRequests(auth -> ...)}），链式层级更清晰且免写 {@code .and()}；
 *   3) <b>默认开启 CSRF 保护</b>：因为本服务采用浏览器 Cookie + Session 的传统表单登录（SSR），
 *      必须保留 CSRF 防护！Thymeleaf 只要写 {@code th:action="@{...}"} 就会自动在表单内注入隐藏域 {@code _csrf}！
 * - 上下游联动：
 *   * 视图配合：{@code templates/login.html}（表单提交至 {@code /admin/login}）、{@code templates/layout.html}（POST 登出）；
 *   * 测试验证：{@code AdminSecurityTest}（验证未登录 302、匿名访问登录页 200、USER 角色 403、ADMIN + CSRF 302）。
 */
// 【注解】@Configuration：声明本类为 Spring Security 安全配置源，提供过滤链、密码编码器与用户数据源 Bean
@Configuration
// 【注解】@EnableWebSecurity：开启 Spring Security 7 Web 安全过滤链装配（创建 springSecurityFilterChain 挂载到 Servlet 容器）
//   - 底层机制：替代已移除的 WebSecurityConfigurerAdapter 继承方式，配合下方 @Bean SecurityFilterChain 使用 Lambda DSL 配置规则。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity：开启方法级安全切面拦截（支持在任意 Bean 方法上标注 @PreAuthorize / @PostAuthorize / @Secured）
//   - [规范] 与 URL 级鉴权形成纵深防御（Defense in Depth），即使未来新增接口也容易施加细粒度方法权限保护。
@EnableMethodSecurity
public class AdminSecurityConfig {

    /**
     * 【作用】构建 Spring Security 7 过滤链，按“最具体规则在前、兜底规则在后”的顺序执行 URL 鉴权匹配。
     * 【性质】[Spring Security 强制原则] 匹配顺序自上而下，一旦命中即停止；若把 {@code anyRequest()} 写在最前会导致编译/启动报错！
     */
    // 【注解】@Bean：向容器注册自定义 SecurityFilterChain Bean，覆盖 Spring Boot 默认的“全局随机密码 + Basic Auth”行为
    @Bean
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：登录页、CSS/JS 静态资源、以及云端 Serverless 存活探针 /actuator/health
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**", "/actuator/health").permitAll()
                        // 2. 管理后台全部路径要求持有 ADMIN 角色（Spring 自动补齐 "ROLE_" 前缀检查 ROLE_ADMIN）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 其余任意未匹配路径一律要求已登录认证（最小权限安全兜底）
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")          // 未登录时自动 302 跳转至自定义 Thymeleaf 登录页
                        .loginProcessingUrl("/admin/login") // Security 过滤器拦截 POST /admin/login 执行账密核验
                        .defaultSuccessUrl("/admin", true)  // 登录成功后强制跳转至总览仪表盘
                        .failureUrl("/admin/login?error")   // 失败回跳并携带 ?error，触发 login.html 中的 th:if="${param.error}"
                        .permitAll()
                )
                .logout(logout -> logout
                        // 【安全规范】退出登录默认只接受带 CSRF 令牌的 POST 请求（见 layout.html 中的退出 <form>），防跨站强制登出攻击
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }

    /**
     * 【作用】声明强哈希口令编码器（BCrypt 自带随机盐且计算耗时可调，能有效抵御彩虹表与 GPU 暴力破解）。
     * 【性质】[安全强制规范] 严禁明文存储或使用 MD5/SHA-1 校验密码。
     */
    // 【注解】@Bean：向容器注册全局 BCryptPasswordEncoder，供 DaoAuthenticationProvider 在登录校验时核对密码哈希
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用】构建单管理员用户数据源（账号密码全部从外部环境变量注入，启动时经 BCrypt 加密存入内存）。
     * 【设计取舍】个人作品集后台仅作者 1 个管理员，使用环境变量 + {@link InMemoryUserDetailsManager} 既零额外用户表维护，
     *             又符合 Serverless 无状态配置规范；多租户系统可平滑替换为读取数据库的自定义 {@link UserDetailsService}。
     */
    // 【注解】@Bean：注册内存态 UserDetailsService，加载环境变量配置的管理员账号并赋予 ROLE_ADMIN 权限
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value：注入管理员登录名（对应 ADMIN_USERNAME，本地默认 admin）
            @Value("${me.eneisyou.sp-svc-admin.username:admin}") String username,
            // 【注解】@Value：注入管理员口令（对应 ADMIN_PASSWORD，线上必须通过 Secret Manager 覆盖）
            @Value("${me.eneisyou.sp-svc-admin.password:admin2026}") String password,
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
