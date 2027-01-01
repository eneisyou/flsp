package me.eneisyou.jaxp.svc_admin_vendor.config;

// 导入 Spring 配置属性注入注解，用于读取管理员账号与初始口令（支持环境变量覆盖）
import org.springframework.beans.factory.annotation.Value;
// 导入 Spring Bean 注册与配置类声明注解
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
// 导入 Spring 优先级排序注解，确保本管理台过滤链（@Order(2)）排在公共 API 过滤链（@Order(1)）之后
import org.springframework.core.annotation.Order;
// 导入 Spring Security 7 方法级与 Web 级安全配置注解与构建器
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
// 导入 Spring Security 用户模型、密码编码器与内存单管理员身份源实现
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 【文件定位】Spring Security 7 管理后台表单登录、角色权限与 CSRF 防护配置类（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 安全配置层（{@code config/}）。
 * - 【作用与原理】
 *   通过 {@code @Order(2)} 的独立 {@link SecurityFilterChain}，精准接管 {@code /admin/**}、{@code /css/**}、{@code /js/**}、{@code /images/**} 四类后台与静态资源路径：
 *   1. 与公共基座 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *      注册的 {@code @Order(1)} API 过滤链明确分工：{@code @Order(1)} 管 {@code /api/**}、{@code /internal/events/**}、{@code /actuator/**} 与 Swagger UI（无状态 + 禁用 CSRF），
 *      本类 {@code @Order(2)} 专管管理后台（有状态 Session 登录 + 严格保留默认 CSRF 防护）；
 *   2. 仅对 {@code /admin/login} 与本地静态资源目录（{@code /css/**}、{@code /js/**}、{@code /images/**}）放行匿名访问，其余 {@code /admin/**} 页面与写操作一律校验 {@code ROLE_ADMIN}；
 *   3. 严格保留 Spring Security 默认 CSRF 保护：普通表单依赖 Thymeleaf {@code th:action} 自动注入隐藏域 {@code _csrf}，
 *      HTMX 异步请求依赖 {@code templates/common/head.html} 输出的 {@code <meta name="_csrf">} 配合 {@code static/js/admin-htmx-csrf.js} 自动写入 {@code X-CSRF-TOKEN} 请求头；
 *   4. 启动时使用带随机盐的 {@link BCryptPasswordEncoder} 将配置的管理员口令哈希后存入 {@link InMemoryUserDetailsManager}，不落盘明文密码。
 * - 【避坑提醒】
 *   因为管理台依靠浏览器自动携带的 Session Cookie（生产经 Spring Session 存入云托管 Redis）维持登录态，
 *   绝不能为了方便 HTMX 调试而调用 {@code .csrf(AbstractHttpConfigurer::disable)} 关闭 CSRF 防护。
 * - 【多对多关联文件】
 *   * 协同工作的 {@code @Order(1)} API 安全链：{@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *   * 管理员账号口令配置来源：
 *     - 生产总装：{@code spring/app_mybatis/src/main/resources/application.yml}（{@code me.eneisyou.jaxp.admin.username/password}）
 *     - 独立测试：{@code spring/svc_admin_vendor/vmodel/d_put/resources/application.yml}
 *   * 配套登录/登出与 CSRF 模板脚本：
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/LoginController.java}
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/auth/login.html}
 *     - {@code spring/svc_admin_vendor/src/main/resources/templates/common/head.html}、{@code navbar.html}
 *     - {@code spring/svc_admin_vendor/src/main/resources/static/js/admin-htmx-csrf.js}
 *   * 自动化安全回归验证：{@code AdminVendorSecurityTest.java}、{@code AdminVendorPlaywrightIT.java}、{@code spring/app_mybatis/.../MybatisMonolithWiringTest.java}
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   作用与效果：声明本类为 Spring 配置类，容器启动时执行下方 3 个 @Bean 方法注册安全过滤链、密码编码器与用户身份源。
@Configuration
// 【注解】@EnableWebSecurity（来自 Spring Security）：
//   作用与效果：启用 Spring Security 7 Web 安全基础设施并将注册的 SecurityFilterChain 接入 Servlet FilterChainProxy。
//   等效说明：Spring Boot 自动配置在类路径存在 Spring Security 时也会默认启用 WebSecurity，但显式贴 @EnableWebSecurity 可让独立切片测试与代码阅读意图一目了然。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity（来自 Spring Security）：
//   作用与效果：开启方法级安全拦截（默认启用 @PreAuthorize / @PostAuthorize / @PreFilter / @PostFilter），便于后续在控制器或服务方法上按需叠加细粒度权限表达式。
//   等效说明：替代旧版 Spring Security 5 中已移除的 @EnableGlobalMethodSecurity(prePostEnabled = true)。
@EnableMethodSecurity
public class AdminSecurityConfig {

    // =========================================================================
    // 【分区】一、管理台专属 HTTP 权限控制、表单登录与安全登出过滤链（@Order(2)）
    // =========================================================================

    /**
     * 【作用与原理】构建仅匹配管理后台与静态资源的 {@link SecurityFilterChain} Bean（优先级 {@code @Order(2)}），
     * 启用有状态 Session 表单登录、退出登录与默认 CSRF 校验，与 {@code lib_config} 的 {@code @Order(1)} 无状态 API 过滤链互不干扰。
     *
     * @param http Spring Security 7 自动注入并配置好默认防线（含默认 CSRF、安全响应头与 Session 固定攻击防护）的 {@link HttpSecurity} 构建器
     * @return 构建完成的管理台专属 {@link SecurityFilterChain} 实例，注册进 Spring Security {@code FilterChainProxy}
     * @throws Exception 当 {@code HttpSecurity} 安全链构建配置出现非法规则时向上抛出
     */
    // 【注解】@Bean（来自 Spring Framework）：把构建好的 SecurityFilterChain 注册进容器，替代旧版继承 WebSecurityConfigurerAdapter 的写法。
    @Bean
    // 【注解】@Order(2)（来自 Spring Core）：
    //   作用与效果：在多条 SecurityFilterChain 共存的模块化单体中指定匹配顺序（数值越小越先匹配）；
    //   排在 spring/lib_config/.../MonolithApiSecurityAutoConfiguration.java 的 @Order(1) 之后，确保 /api/**、/actuator/**、/internal/events/** 先被 API 链拦截，
    //   而 /admin/** 与后台静态资源由本链处理。
    //   等效说明：可改用 Ordered 接口常量，但直接在 @Bean 上写 @Order(2) 最直观清晰。
    @Order(2)
    public SecurityFilterChain adminSecurityFilterChain(
            // 参数含义：Spring Security 自动装配并传入的 HttpSecurity 链式配置构建器（每个 SecurityFilterChain Bean 获分独立原型实例）
            HttpSecurity http
    ) throws Exception {
        http
                // 限定本过滤链仅拦截管理台页面及配套静态资源路径；其余路径（如 /api/**、/actuator/**）不命中本链，避免两条安全链规则打架
                .securityMatcher("/admin/**", "/css/**", "/js/**", "/images/**")
                // 配置上述命中路径内部的 URL 级授权规则（按声明顺序自上而下首次命中生效）
                .authorizeHttpRequests(auth -> auth
                        // 1. 匿名白名单：允许未登录访问自定义登录页与全部本地静态 CSS/JS（含 vendor 目录）及图片，防止登录页样式丢失
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**").permitAll()
                        // 2. 其余所有 /admin/** 页面、表单提交与 HTMX 写接口必须持有 ROLE_ADMIN 角色（hasRole("ADMIN") 自动拼接 ROLE_ 前缀）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 兜底守卫：在 securityMatcher 范围内若未来新增未列举路径，默认要求已认证才可访问
                        .anyRequest().authenticated()
                )
                // 配置有状态表单登录流程（默认保留 Spring Security CSRF 校验，登录表单必须带 _csrf 隐藏字段）
                .formLogin(form -> form
                        // 未登录访问受保护 /admin/** 时返回 302 重定向到自定义登录页（由 controller/LoginController.java#loginPage 渲染）
                        .loginPage("/admin/login")
                        // 指定提交账号密码的 POST 处理地址，由 UsernamePasswordAuthenticationFilter 自动拦截校验，无需手写 Controller POST 方法
                        .loginProcessingUrl("/admin/login")
                        // 认证成功后始终跳转至控制台总览页（第二个参数 true 表示强制跳转，不跳回登录前偶然缓存的局部碎片 URL）
                        .defaultSuccessUrl("/admin", true)
                        // 账号或密码校验失败时重定向回登录页并附带 ?error，驱动 templates/auth/login.html 显示红色错误横幅
                        .failureUrl("/admin/login?error")
                        // 允许未登录用户访问登录页与提交登录请求
                        .permitAll()
                )
                // 配置安全退出登录流程（仅接受携带合法 CSRF 令牌的 POST 请求，阻止跨站 GET 强制登出）
                .logout(logout -> logout
                        // 对应 templates/common/navbar.html 中的 POST 登出表单路径
                        .logoutUrl("/admin/logout")
                        // 清理 Session 与 SecurityContext 后跳转回登录页并附带 ?logout，驱动显示绿色安全退出横幅
                        .logoutSuccessUrl("/admin/login?logout")
                        // 允许调用登出端点
                        .permitAll()
                );
        // 固化配置并生成最终不可变 SecurityFilterChain 实例返回容器
        return http.build();
    }

    // =========================================================================
    // 【分区】二、BCrypt 密码编码器与单管理员内存身份源
    // =========================================================================

    /**
     * 【作用与原理】向容器注册 {@link BCryptPasswordEncoder} 强哈希密码编码器（内置随机盐与慢哈希工作因子，可抵御彩虹表与离线暴力破解），
     * 供下方 [#userDetailsService] 加密初始口令以及 Spring Security 登录认证时比对提交密码。
     *
     * @return 全局共享的 {@link BCryptPasswordEncoder} 实例
     */
    // 【注解】@Bean（来自 Spring Framework）：注册 PasswordEncoder 单例 Bean；同时也可被其他依赖 PasswordEncoder 的认证组件（如测试或未来扩展）复用。
    @Bean
    public PasswordEncoder passwordEncoder() {
        // 使用默认强度因子（strength = 10）创建 BCrypt 密码编码器，兼顾安全性与登录响应速度
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用与原理】基于配置项或环境变量构建单管理员内存身份源，在应用启动阶段即用 {@link PasswordEncoder} 将明文口令编码为 BCrypt 哈希保存。
     * 本项目作为个人作品集管理台仅需单一站主账号，采用 {@link InMemoryUserDetailsManager} 可免去额外维护用户权限表，
     * 同时在生产单体 {@code app_mybatis} 中由 {@code MonolithApiSecurityAutoConfiguration}（{@code @Order(1)}）的 HTTP Basic 管理写接口与本后台表单登录共享同一份 {@code UserDetailsService}。
     *
     * @param username        管理员登录用户名；按 3 级回退读取：{@code me.eneisyou.jaxp.admin.username}（YAML）→ {@code ADMIN_USERNAME}（环境变量）→ {@code "admin"}（默认值）
     * @param password        管理员登录明文口令（启动时立即转为 BCrypt 哈希）；按 3 级回退读取：{@code me.eneisyou.jaxp.admin.password} → {@code ADMIN_PASSWORD} → {@code "admin2026"}（生产务必由云密钥注入覆盖）
     * @param passwordEncoder 由上方 [#passwordEncoder()] 注册进容器并由 Spring 自动注入的 {@link PasswordEncoder} Bean
     * @return 包含唯一 {@code ADMIN} 管理员账号的 {@link InMemoryUserDetailsManager} 实例
     */
    // 【注解】@Bean（来自 Spring Framework）：向 Spring Security 注册全局唯一的 UserDetailsService Bean。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value（来自 Spring Framework）：嵌套占位符解析——先查配置项 me.eneisyou.jaxp.admin.username（见 spring/app_mybatis/src/main/resources/application.yml），
            //   若未定义则查环境变量 ADMIN_USERNAME，仍未定义则回落为默认账号 "admin"。
            // 参数含义：管理员登录账号名称
            @Value("${me.eneisyou.jaxp.admin.username:${ADMIN_USERNAME:admin}}") String username,
            // 【注解】@Value（来自 Spring Framework）：先查配置项 me.eneisyou.jaxp.admin.password，其次查环境变量 ADMIN_PASSWORD，兜底默认值 "admin2026"（线上由 Secret Manager 覆写）。
            // 参数含义：管理员初始明文口令（仅在启动瞬间用于生成 BCrypt 哈希，不以明文存入 UserDetails）
            @Value("${me.eneisyou.jaxp.admin.password:${ADMIN_PASSWORD:admin2026}}") String password,
            // 参数含义：上方 passwordEncoder() 方法注册的 BCryptPasswordEncoder Bean，由 Spring 自动按类型注入
            PasswordEncoder passwordEncoder
    ) {
        // 构造管理员账号详情：对口令执行 BCrypt 单向哈希并赋予 ADMIN 角色（Spring Security 内部自动存储为权限 ROLE_ADMIN）
        UserDetails admin = User.builder()
                .username(username)
                .password(passwordEncoder.encode(password))
                .roles("ADMIN")
                .build();
        // 装入内存用户管理器返回容器，供表单登录与单体 API Basic 认证共享校验
        return new InMemoryUserDetailsManager(admin);
    }
}
