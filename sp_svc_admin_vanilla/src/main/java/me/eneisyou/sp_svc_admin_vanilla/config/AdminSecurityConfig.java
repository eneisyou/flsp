package me.eneisyou.sp_svc_admin_vanilla.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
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

/// 【文件定位】Spring Security 7 表单登录、角色权限与 CSRF 安全核心配置类（sp_svc_admin_vanilla/.../config/AdminSecurityConfig.java）
///
/// - 所属层级：后端安全配置层（config/）。
/// - 【作用与原理】
///   向 Spring 容器注册整套管理后台安全组件：
///   1. [SecurityFilterChain]：通过 `@Order(2)` 与 `securityMatcher` 精准收口于 `/admin/**` 及纯原生 CSS/JS 静态资源，
///      强制所有 `/admin/**` 页面、表单与原生 `fetch()` 写接口必须持有 `ADMIN` 角色，与 `sp_lib_config` 的 `@Order(1)` API 过滤链互不干扰；
///   2. [PasswordEncoder]：提供 BCrypt 强哈希密码编码器，确保口令不在内存中以明文存放；
///   3. [UserDetailsService]：读取统一环境变量或配置文件中的单管理员账号密码并托管在内存中。
/// - 【依赖来源】
///   - 配置项来源：`sp_app_flsp_jpa`（或独立测试）`application.yaml` 中的 `me.eneisyou.admin.username / password`（可被环境变量 `ADMIN_USERNAME / ADMIN_PASSWORD` 覆盖）；
///   - 内部协作：[#userDetailsService(String, String, PasswordEncoder)] 方法的第三个参数 `passwordEncoder` 直接注入本类上方 [#passwordEncoder()] 注册的 `BCryptPasswordEncoder` Bean；
///   - 模板协作：登录页面由 [me.eneisyou.sp_svc_admin_vanilla.controller.LoginController#loginPage()] 返回 `templates/auth/login.html`，安全过滤链自动处理 `POST /admin/login` 与 `POST /admin/logout`。
/// - 【数据流向】
///   浏览器请求 `/admin/**` → Spring Security `SecurityFilterChain` 校验 Session 登录态（生产托管在 Redis Spring Session）与 `ROLE_ADMIN` 权限 →
///   未登录则 302 跳转至 `/admin/login`；普通 `USER` 角色返回 403；合法管理员的写请求还需通过 CSRF 校验（普通表单靠 Thymeleaf 自动生成的隐藏字段 `_csrf`，
///   原生 `fetch()` 靠 `static/js/admin-csrf.js` 从 `<meta name="_csrf">` 读取令牌并放进请求头）→ 放行进入对应 `@Controller`。
/// - 【避坑提醒】
///   千万不要为了图省事在安全配置里关闭 `.csrf(...)`！因为本后台基于浏览器 Cookie + Session 维持登录态，一旦关闭 CSRF 防护，攻击者就能诱导已登录管理员在第三方网页静默删除项目或审核留言。
///   保留 Spring Security 7 默认 CSRF 防护，再让原生 `fetch()` 从 `<meta>` 读取令牌放入请求头，才是兼顾体验与安全的正确做法。
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个配置类，容器启动时会执行里面的三个 @Bean 方法并注册安全核心组件。
@Configuration
// 【注解】@EnableWebSecurity（来自 Spring Security 7）：启用 Web 安全过滤链配置，使用现代 Lambda DSL 风格装配 HttpSecurity。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity（来自 Spring Security 7）：开启方法级权限注解支持（如 @PreAuthorize），作为 URL 规则之外的第二道防线。
@EnableMethodSecurity
public class AdminSecurityConfig {

    // =========================================================================
    // 【分区】一、HTTP 请求安全过滤链（白名单、角色鉴权、表单登录与安全退出）
    // =========================================================================

    /// 【作用与原理】组装管理台专属 Spring Security 7 过滤链（`@Order(2)`），通过 `securityMatcher`
    /// 精准收口在 `/admin/**` 与纯原生静态资源路径，遵循“具体放行规则在前、角色限制居中、最小权限兜底在后”的顺序配置访问策略。
    /// 【规则级别】《框架强制》 路径匹配按声明顺序自上而下生效，必须把 `/admin/login` 放在 `/admin/**` 之前，否则未登录用户跳到登录页时会陷入无限重定向循环。
    // 【注解】@Bean + @Order(2)：让 sp_lib_config 的 API 过滤链（@Order(1)）优先处理 /api/** 与 /internal/events/**，本链专注管理台表单与 CSRF。
    @Bean
    @Order(2)
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/admin/**", "/css/**", "/js/**", "/images/**")
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：自定义登录页、纯原生 CSS/JS 静态资源与图片允许未登录直接访问
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**").permitAll()
                        // 2. 管理端保护区：所有 /admin/** 页面、普通表单提交与原生 fetch() 异步写接口都要求持有 ADMIN 角色（Spring 自动匹配 ROLE_ADMIN）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 最小权限兜底：其余未显式声明的路径一律要求先登录认证，防止新增接口意外对外暴露
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        // 指定自定义登录页地址（由 LoginController 渲染 templates/auth/login.html）
                        .loginPage("/admin/login")
                        // 指定登录表单 POST 提交目标，由 Spring Security 内置认证过滤器直接拦截校验，无需手写 POST 控制器
                        .loginProcessingUrl("/admin/login")
                        // 登录成功后始终跳转到控制台首页 /admin
                        .defaultSuccessUrl("/admin", true)
                        // 账号或密码错误时跳转回登录页并附带 ?error 参数，供 login.html 显示红色错误提示
                        .failureUrl("/admin/login?error")
                        .permitAll()
                )
                .logout(logout -> logout
                        // 退出登录仅接受携带有效 CSRF 令牌的 POST /admin/logout 请求，防止恶意网页通过图片标签发起 GET 强制登出
                        .logoutUrl("/admin/logout")
                        // 安全退出后跳回登录页并附带 ?logout 参数，供 login.html 显示绿色退出提示
                        .logoutSuccessUrl("/admin/login?logout")
                        .permitAll()
                );
        return http.build();
    }

    // =========================================================================
    // 【分区】二、BCrypt 密码哈希编码器与内存态单管理员身份源
    // =========================================================================

    /// 【作用与原理】向 Spring 容器注册 BCrypt 强哈希密码编码器；登录校验时 Spring Security 会自动取出这个 Bean，用加盐单向哈希比对用户输入密码与内存哈希值。
    // 【注解】@Bean（来自 Spring Framework）：注册全局唯一的 PasswordEncoder Bean，供认证管理器和下方 userDetailsService() 自动注入。
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /// 【作用与原理】读取外部配置的单个管理员账号与口令，立刻用 [PasswordEncoder] 计算 BCrypt 哈希后再交给 [InMemoryUserDetailsManager] 保管，避免在 JVM 内存中留存明文密码。
    /// 【依赖来源】形参 `passwordEncoder` 由 Spring 容器自动注入上方 [#passwordEncoder()] 创建的 `BCryptPasswordEncoder` 实例。
    // 【注解】@Bean（来自 Spring Framework）：注册 UserDetailsService Bean，为 Spring Security 表单登录与单体管理写接口 Basic Auth 共用管理员身份。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value（来自 Spring Framework）：读取统一管理员用户名配置，优先取环境变量 ADMIN_USERNAME。
            @Value("${me.eneisyou.admin.username:${ADMIN_USERNAME:admin}}") String username,
            // 【注解】@Value（来自 Spring Framework）：读取统一管理员初始口令，线上必须通过密钥服务覆盖默认值。
            @Value("${me.eneisyou.admin.password:${ADMIN_PASSWORD:admin2026}}") String password,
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
