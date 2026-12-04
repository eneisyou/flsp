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
 * 【文件定位】Spring Security 7 后台表单登录、角色权限与 CSRF 防护核心配置类（sp_svc_admin_vendor/.../config/AdminSecurityConfig.java）
 * <p>
 * - 所属层级：后端安全配置层（config/）。
 * - 【作用与原理】
 *   保护全部 {@code /admin/**} 页面、表单提交和 HTMX 异步写接口，仅对登录页、本地静态文件与健康检查探针开放匿名访问：
 *   1. 使用现代组件化的 {@link SecurityFilterChain} Bean 与 Lambda DSL，替代早已废弃移除的 {@code WebSecurityConfigurerAdapter} 继承方式；
 *   2. 严格保留默认的 Session/Cookie CSRF 防护：普通表单通过 Thymeleaf {@code th:action} 自动生成隐藏字段 {@code _csrf}，
 *      HTMX 异步请求通过 {@code templates/common/head.html} 输出的 {@code <meta name="_csrf">} 配合 {@code static/js/admin-htmx-csrf.js}
 *      自动写入 {@code X-CSRF-TOKEN} 请求头；
 *   3. 使用带随机盐的 {@link BCryptPasswordEncoder} 加密环境变量传入的管理员口令。
 * - 【依赖来源】
 *   本类向 Spring Security 容器提供三个核心安全 Bean：{@link SecurityFilterChain}、{@link PasswordEncoder}
 *   与 {@link UserDetailsService}；管理员账号口令读取自 {@code application.yaml}（可由环境变量覆盖）。
 * - 【调用链路】
 *   浏览器请求 -> Spring Security 7 过滤链（校验 Session 登录态、{@code ROLE_ADMIN} 角色与 POST/PATCH/DELETE 的 CSRF 令牌）->
 *   未登录跳转 {@code /admin/login}（由 {@code LoginController} 渲染 {@code templates/auth/login.html}）；
 *   退出登录由 {@code templates/common/navbar.html} 发起带 CSRF 令牌的 {@code POST /admin/logout}；
 *   所有安全边界均由 {@code AdminVendorSecurityTest} 自动化回归验证。
 * - 【避坑提醒】
 *   后台管理界面依靠浏览器自动携带的 Session Cookie 维持登录态，因此千万不要为了方便 HTMX 调试就调用 {@code .csrf(AbstractHttpConfigurer::disable)} 关闭 CSRF 防护。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个配置类，向容器注册安全过滤链、密码编码器和用户认证源。
@Configuration
// 【注解】@EnableWebSecurity（来自 Spring Security）：开启 Spring Security 7 Web 安全过滤链装配，把下面定义的 SecurityFilterChain 接入 Servlet 请求流程。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity（来自 Spring Security）：启用方法级安全拦截支持，方便后续在 Service 或 Controller 方法上补充 @PreAuthorize 细粒度权限控制。
@EnableMethodSecurity
public class AdminSecurityConfig {

    // =========================================================================
    // 【分区】一、HTTP 请求权限控制与表单登录/退出过滤链
    // =========================================================================

    /**
     * 【作用与原理】装配 Spring Security 7 请求安全过滤链，按「精确白名单在前、角色限制在中、最小权限兜底在后」的顺序匹配路径。
     * 【规则级别】[框架强制] {@code authorizeHttpRequests} 从上到下按首次命中规则生效，更具体的公开路径必须写在 {@code /admin/**} 与 {@code anyRequest()} 之前。
     */
    // 【注解】@Bean（来自 Spring Framework）：注册自定义 SecurityFilterChain Bean，取代 Spring Boot 默认生成的随机密码 Basic Auth 登录。
    @Bean
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：登录页、本地静态 CSS/JS（含 vendor 目录）、图片资源以及 Actuator 健康探针允许匿名访问
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**", "/actuator/health").permitAll()
                        // 2. 全部管理后台页面、表单提交与 HTMX 局部写接口都要求持有 ADMIN 角色（Spring Security 会自动补全为 ROLE_ADMIN）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 其余未单独声明的路径一律要求先登录认证，实现最小权限兜底
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/admin/login")          // 未登录访问受保护路径时，返回 302 跳转到自定义 Thymeleaf 登录页
                        .loginProcessingUrl("/admin/login") // Spring Security 过滤器自动拦截 POST /admin/login 完成账号密码校验
                        .defaultSuccessUrl("/admin", true)  // 登录成功后固定进入控制台总览页
                        .failureUrl("/admin/login?error")   // 密码错误时跳回登录页并附带 ?error 参数，触发页面错误提示横幅
                        .permitAll()
                )
                .logout(logout -> logout
                        // 退出登录只接受带合法 CSRF 令牌的 POST 请求，防止外部恶意网页通过 GET 链接或图片标签诱导管理员被动登出
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }

    // =========================================================================
    // 【分区】二、BCrypt 密码哈希编码器与内存单管理员身份源
    // =========================================================================

    /**
     * 【作用与原理】创建 BCrypt 强哈希密码编码器（内置随机盐且计算耗时可控，可有效抵御离线暴力破解），杜绝明文保存或比对密码。
     * 【依赖来源】本方法注册的 {@link PasswordEncoder} Bean 会被下方 {@link #userDetailsService} 方法参数以及 Spring Security 认证提供者自动注入使用。
     */
    // 【注解】@Bean（来自 Spring Framework）：把 BCryptPasswordEncoder 注册为全局 PasswordEncoder Bean。
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用与原理】根据配置或环境变量创建单管理员内存身份源，在应用启动时立刻把明文口令编码为 BCrypt 哈希保存。
     * 【依赖来源】{@code username} 与 {@code password} 读取自 {@code application.yaml}（可由环境变量 {@code ADMIN_USERNAME}/{@code ADMIN_PASSWORD} 覆盖）；
     * 参数 {@code passwordEncoder} 由上方 {@link #passwordEncoder()} 方法注册进容器后自动注入。
     */
    // 【注解】@Bean（来自 Spring Framework）：注册 InMemoryUserDetailsManager 作为 UserDetailsService Bean，适合个人管理后台且无需额外维护用户数据库表。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value（来自 Spring Framework）：读取管理员登录用户名，优先取环境变量 ADMIN_USERNAME，本地开发默认为 admin。
            @Value("${me.eneisyou.sp-svc-admin-vendor.username:admin}") String username,
            // 【注解】@Value（来自 Spring Framework）：读取管理员登录口令，优先取环境变量 ADMIN_PASSWORD，线上部署必须通过密钥服务覆盖默认值。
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
