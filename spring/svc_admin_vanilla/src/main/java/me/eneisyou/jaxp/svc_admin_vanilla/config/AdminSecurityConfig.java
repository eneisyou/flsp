// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的安全配置层
package me.eneisyou.jaxp.svc_admin_vanilla.config;

// 导入 @Value 注解，用于从 Spring Environment 读取管理员账号与初始口令配置项
import org.springframework.beans.factory.annotation.Value;
// 导入 @Bean 注解，用于把方法返回值注册为 Spring 容器托管的单例 Bean
import org.springframework.context.annotation.Bean;
// 导入 @Configuration 注解，声明本类为配置类（默认开启 proxyBeanMethods 确保 @Bean 间依赖单例一致）
import org.springframework.context.annotation.Configuration;
// 导入 @Order 注解，用于精确排列多条 SecurityFilterChain 的匹配优先级顺序
import org.springframework.core.annotation.Order;
// 导入 @EnableMethodSecurity 注解，开启方法级权限校验切面（支持 @PreAuthorize 等）
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
// 导入 HttpSecurity 构建器，用于以 Lambda DSL 声明 URL 匹配、认证授权、登录退出和 CSRF 规则
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
// 导入 @EnableWebSecurity 注解，启用 Spring Security 7 Web 过滤器链装配机制
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
// 导入 User 构建工具类，用于以流式写法组装单条管理员身份记录
import org.springframework.security.core.userdetails.User;
// 导入 UserDetails 接口，代表 Spring Security 认证体系中的用户账号、密码哈希与权限集合
import org.springframework.security.core.userdetails.UserDetails;
// 导入 UserDetailsService 接口，Spring Security 表单登录和 Basic Auth 认证时都通过它按用户名查找用户
import org.springframework.security.core.userdetails.UserDetailsService;
// 导入 BCryptPasswordEncoder 实现类，使用加盐慢哈希算法存储与校验密码
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
// 导入 PasswordEncoder 接口，作为密码加密与比对的统一契约
import org.springframework.security.crypto.password.PasswordEncoder;
// 导入 InMemoryUserDetailsManager，将单管理员账号密码哈希保存在内存中供认证查询
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
// 导入 SecurityFilterChain 接口，代表一条按匹配路径生效的完整 HTTP 安全过滤链
import org.springframework.security.web.SecurityFilterChain;

/**
 * 【文件定位】Spring Security 7 表单登录、角色权限与 CSRF 安全核心配置类（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/config/AdminSecurityConfig.java}）
 *
 * - 所属层级：后端安全配置层（{@code config/}）。
 * - 【作用与原理】
 *   向 Spring 容器注册纯原生管理后台专属的 3 个核心安全组件：
 *   1. {@link SecurityFilterChain}（{@code @Order(2)}）：通过 {@code securityMatcher("/admin/**", "/css/**", "/js/**", "/images/**")}
 *      将本条过滤链严格限定在管理台页面与纯原生静态资源范围内，强制所有 {@code /admin/**} 页面、普通表单和原生 {@code fetch()}
 *      写接口必须持有 {@code ADMIN} 角色并通过 CSRF 防护校验，与 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *      中 {@code @Order(1)} 的无状态 API 过滤链（管辖 {@code /api/**}、{@code /internal/events/**}、{@code /actuator/**}、{@code /swagger-ui/**}、{@code /v3/api-docs/**}）
 *      分工清晰、互不冲突；
 *   2. {@link PasswordEncoder}：注册 {@code BCryptPasswordEncoder}，避免在内存中以明文保存管理员口令；
 *   3. {@link UserDetailsService}：读取外部注入的单管理员账号密码并托管在内存中，同时服务管理台表单登录与
 *      {@code MonolithApiSecurityAutoConfiguration} 开启的 REST 管理写接口 Basic Auth 认证。
 * - 【依赖来源】
 *   - 配置项来源：总装配置 {@code spring/app_jpa/src/main/resources/application.yml} 或单测配置
 *     {@code spring/svc_admin_vanilla/vmodel/d_put/resources/application.yml} 中的 {@code me.eneisyou.jaxp.admin.username} / {@code me.eneisyou.jaxp.admin.password}
 *     （可被环境变量 {@code ADMIN_USERNAME} / {@code ADMIN_PASSWORD} 覆盖）；
 *   - 内部协作：[#userDetailsService(String, String, PasswordEncoder)] 方法的第 3 个参数 {@code passwordEncoder}
 *     由 Spring 自动注入本类 [#passwordEncoder()] 注册的 {@code BCryptPasswordEncoder} Bean；
 *   - 模板协作：自定义登录页由 {@link me.eneisyou.jaxp.svc_admin_vanilla.controller.LoginController#loginPage()}
 *     返回 {@code spring/svc_admin_vanilla/src/main/resources/templates/auth/login.html}，{@code POST /admin/login} 与
 *     {@code POST /admin/logout} 直接由本过滤链内置过滤器接管。
 * - 【数据流向】
 *   浏览器请求 {@code /admin/**} → 本 {@code @Order(2)} 过滤链校验 Session 登录态（生产环境由 {@code app_jpa} 的 Spring Session
 *   托管在云托管 Redis 中实现多实例共享）与 {@code ROLE_ADMIN} 角色 → 未登录则 302 跳转 {@code /admin/login}，普通 {@code USER} 角色返回 403 →
 *   合法管理员的写请求再由默认启用的 CSRF 过滤器核验令牌（普通表单靠 Thymeleaf {@code th:action} 自动生成的隐藏字段 {@code _csrf}，
 *   原生 {@code fetch()} 靠 {@code spring/svc_admin_vanilla/src/main/resources/static/js/admin-csrf.js} 从 {@code <meta name="_csrf">} 读取令牌并放入请求头）→
 *   全部通过后放行进入对应 {@code @Controller}。
 * - 【避坑提醒】
 *   1. 千万不要关闭 {@code .csrf(...)}：本后台依赖浏览器 Cookie + Session 维持登录态，一旦关闭 CSRF 防护，
 *      恶意第三方网页就能在管理员不知情时伪造表单直接删除作品或审核留言；
 *   2. {@code /actuator/**} 健康检查探针由 {@code spring/lib_config/.../MonolithApiSecurityAutoConfiguration.java} 的 {@code @Order(1)} 链负责放行，
 *      不属于本 {@code @Order(2)} 管理台过滤链的匹配范围，因此不需要在本类重复写 {@code /actuator/**}。
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   - 实际效果：把本类注册为 Spring 配置源，容器启动时执行类中全部 @Bean 工厂方法并托管返回值。
//   - 等效写法：等效于 @Configuration(proxyBeanMethods = true)；不可写成 proxyBeanMethods = false 的轻量模式时直接内部互调 @Bean 方法，
//     当前通过方法参数注入 PasswordEncoder，在两种代理模式下都安全。
//   - 选择原因：Spring 官方标准安全配置载体，便于被 app_jpa 扫描或被 @WebMvcTest 精准 @Import。
@Configuration
// 【注解】@EnableWebSecurity（来自 Spring Security 7）：
//   - 实际效果：导入 WebSecurityConfiguration 与 HttpSecurityConfiguration，启用自定义 SecurityFilterChain 装配。
//   - 等效写法：在引入 spring-boot-starter-security 后，Spring Boot 的 SecurityAutoConfiguration 也会自动生效，
//     但显式标注能明确本类承担 Web 安全过滤链定义，且在 @WebMvcTest 切片导入时保证安全配置完整初始化。
//   - 选择原因：显式表达架构意图，避免切片测试或人工阅读时误以为未开启 Web 安全装配。
@EnableWebSecurity
// 【注解】@EnableMethodSecurity（来自 Spring Security 7）：
//   - 实际效果：开启方法级安全拦截器，使 @PreAuthorize / @PostAuthorize / @PreFilter / @PostFilter 注解生效。
//   - 等效写法：替代旧版 Spring Security 5 的 @EnableGlobalMethodSecurity(prePostEnabled = true)（已在 6/7 移除）。
//   - 选择原因：为 URL 级访问控制补上方法级第二道防线，遵循 Spring Security 7 官方推荐写法。
@EnableMethodSecurity
public class AdminSecurityConfig {

    // =========================================================================
    // 【分区】一、HTTP 请求安全过滤链（白名单、角色鉴权、表单登录与安全退出）
    // =========================================================================

    /**
     * 【作用与原理】组装纯原生管理台专属 Spring Security 7 过滤链（{@code @Order(2)}），通过 {@code securityMatcher}
     * 精准收口在 {@code /admin/**} 及本模块纯原生 CSS/JS/图片静态资源路径，遵循“具体公开白名单在前、角色限制居中、
     * 最小权限兜底在后”的规则顺序，并默认保留完整 CSRF 保护与有状态 Session 认证。
     * 【规则级别】《框架强制》 路径匹配规则按声明顺序自上而下短路生效，必须把 {@code /admin/login} 写在 {@code /admin/**} 之前，
     * 否则未登录访客重定向到 {@code /admin/login} 时会被再次拦截，造成浏览器无限重定向死循环。
     *
     * @param http 由 Spring Security 7（{@code HttpSecurityConfiguration}）为每条 {@code @Bean} 过滤链全新创建并注入的
     *             {@link HttpSecurity} 构建器实例，用于声明匹配范围、URL 授权规则、表单登录及登出行为。
     * @return 构造完成的管理台 {@link SecurityFilterChain} 实例，按 {@code @Order(2)} 排在
     *         {@code spring/lib_config/.../MonolithApiSecurityAutoConfiguration.java} 的 {@code @Order(1)} API 过滤链之后。
     * @throws Exception 当 {@code HttpSecurity} DSL 装配或底层 {@code http.build()} 初始化过滤器链失败时抛出。
     */
    // 【注解】@Bean（来自 Spring Framework）：
    //   - 实际效果：将组装好的 SecurityFilterChain 注册到容器，由 FilterChainProxy 按 @Order 顺序路由匹配每个 HTTP 请求。
    //   - 等效写法：可省略自定义 Bean 而退回 Spring Boot 默认全站保护链，但无法自定义登录页路径与多链路径隔离。
    //   - 选择原因：模块化单体必须区分无状态 /api/** 与有状态 /admin/**，独立 @Bean 过滤链是 Spring Security 7 标准方案。
    @Bean
    // 【注解】@Order(2)（来自 Spring Framework）：
    //   - 实际效果：规定本过滤链的匹配顺序排在 @Order(1) 的 MonolithApiSecurityAutoConfiguration 之后。
    //   - 等效写法：可让配置类实现 Ordered 接口返回 2，或使用 @Priority(2)。
    //   - 选择原因：方法级 @Order(2) 最直观，一眼能看出与 @Order(1) API 链的先后优先级关系。
    @Order(2)
    public SecurityFilterChain adminSecurityFilterChain(
            // 形参 http：Spring Security 7 自动注入的 HttpSecurity 构建器（源自框架内部 HttpSecurityConfiguration），
            // 用于链式配置路径范围、权限规则、登录页与退出处理
            HttpSecurity http) throws Exception {
        http
                // 声明本条过滤链仅接管管理台路由与纯原生静态资产，避免抢占 /api/**、/actuator/** 等路由
                .securityMatcher("/admin/**", "/css/**", "/js/**", "/images/**")
                // 配置各路径的 HTTP 访问权限矩阵，自上而下按首次命中原则执行
                .authorizeHttpRequests(auth -> auth
                        // 1. 公开白名单：登录页与三层原生 CSS（base/layout/components.css）、三个原生 JS（admin-csrf/confirm-dialog/visitor-actions.js）
                        //    及图片资源必须允许未登录访客加载，否则登录页无样式且无法提交
                        .requestMatchers("/admin/login", "/css/**", "/js/**", "/images/**").permitAll()
                        // 2. 管理端保护区：除 /admin/login 外的全部 /admin/** 页面、POST 表单及原生 fetch() 接口均要求具备 ROLE_ADMIN 权限
                        //    （hasRole("ADMIN") 会自动补齐 "ROLE_" 前缀去比对认证主体的 GrantedAuthority）
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 3. 最小权限兜底：落在 securityMatcher 范围内但未在上方列出的其余路径，一律要求至少已完成登录认证
                        .anyRequest().authenticated()
                )
                // 开启并定制基于表单与 HttpSession 的登录流程
                .formLogin(form -> form
                        // 指定自定义登录页 GET 地址，由 LoginController#loginPage 渲染 templates/auth/login.html
                        .loginPage("/admin/login")
                        // 指定登录表单 POST 提交地址，由 UsernamePasswordAuthenticationFilter 拦截并核对账号密码，无需手写 POST 控制器
                        .loginProcessingUrl("/admin/login")
                        // 第二个参数 true 表示无论登录前访问过什么地址，登录成功后始终统一跳转至控制台首页 /admin
                        .defaultSuccessUrl("/admin", true)
                        // 账号或密码校验失败时重定向回 /admin/login?error，触发 templates/auth/login.html 显示红色错误横幅
                        .failureUrl("/admin/login?error")
                        // 允许未登录用户访问登录页与登录处理端点
                        .permitAll()
                )
                // 配置安全登出流程（结合默认开启的 CSRF 防护，仅接受携带合法 _csrf 令牌的 POST 请求）
                .logout(logout -> logout
                        // 指定退出端点，与 templates/common/navbar.html 中的 <form th:action="@{/admin/logout}" method="post"> 对应
                        .logoutUrl("/admin/logout")
                        // 销毁当前 Session 并清理安全上下文后，重定向到 /admin/login?logout，触发登录页绿色退出提示
                        .logoutSuccessUrl("/admin/login?logout")
                        // 允许触发登出后跳转到公开的退出成功提示页
                        .permitAll()
                );
        // 构建并返回不可变的 DefaultSecurityFilterChain 实例交给容器托管
        return http.build();
    }

    // =========================================================================
    // 【分区】二、BCrypt 密码哈希编码器与内存态单管理员身份源
    // =========================================================================

    /**
     * 【作用与原理】向 Spring 容器注册基于 BCrypt 算法的 {@link PasswordEncoder} 实例；
     * 管理员登录时，{@code DaoAuthenticationProvider} 会自动取出本 Bean，用随机盐单向哈希比对输入密码与内存中的密文哈希。
     *
     * @return 默认强度（strength = 10）的 {@link BCryptPasswordEncoder} 实例，供本类 [#userDetailsService(String, String, PasswordEncoder)]
     *         以及 Spring Security 认证提供者共同使用。
     */
    // 【注解】@Bean（来自 Spring Framework）：
    //   - 实际效果：把 BCryptPasswordEncoder 注册为全局 PasswordEncoder Bean，供认证管理器和下方 userDetailsService 自动注入。
    //   - 等效写法：也可通过 PasswordEncoderFactories.createDelegatingPasswordEncoder() 注册带 {bcrypt} 前缀的多算法委托编码器。
    //   - 选择原因：本项目统一采用 BCrypt 存储单管理员内存哈希，直接返回 BCryptPasswordEncoder 结构更简洁且无需前缀约定。
    @Bean
    public PasswordEncoder passwordEncoder() {
        // 使用默认工作因子 10 创建 BCrypt 编码器，兼顾防暴力破解安全性与登录响应延迟
        return new BCryptPasswordEncoder();
    }

    /**
     * 【作用与原理】从外部配置或环境变量读取单个管理员账号和原始口令，立即调用 {@link PasswordEncoder#encode(CharSequence)}
     * 生成不可逆的 BCrypt 密文哈希，再构建 {@code ROLE_ADMIN} 身份交由 {@link InMemoryUserDetailsManager} 保管，确保运行期内存中不存明文口令。
     * 【依赖来源】
     * - {@code username} 与 {@code password} 来自 {@code spring/app_jpa/src/main/resources/application.yml}
     *   （或 {@code spring/svc_admin_vanilla/vmodel/d_put/resources/application.yml}）及生产环境变量 {@code ADMIN_USERNAME} / {@code ADMIN_PASSWORD}；
     * - {@code passwordEncoder} 由 Spring 自动注入上方 [#passwordEncoder()] 创建的 {@code BCryptPasswordEncoder} Bean。
     *
     * @param username        管理员登录账号名，通过 {@code @Value} 读取配置键 {@code me.eneisyou.jaxp.admin.username}
     *                        （兜底环境变量 {@code ADMIN_USERNAME}，最终默认值 {@code "admin"}）。
     * @param password        管理员原始口令，通过 {@code @Value} 读取配置键 {@code me.eneisyou.jaxp.admin.password}
     *                        （兜底环境变量 {@code ADMIN_PASSWORD}，本地默认值 {@code "admin2026"}，生产由阿里云 FC 环境变量注入）。
     * @param passwordEncoder 由本类 [#passwordEncoder()] 注册并自动注入的 {@link PasswordEncoder} 实例，用于计算 BCrypt 密码哈希。
     * @return 包含唯一 {@code ADMIN} 角色管理员账号的 {@link InMemoryUserDetailsManager} 实例，供表单登录与 REST Basic Auth 共用。
     */
    // 【注解】@Bean（来自 Spring Framework）：
    //   - 实际效果：注册全局唯一 UserDetailsService Bean，Spring Security 自动将其接入 DaoAuthenticationProvider，
    //     从而同时支撑本模块的表单登录与 spring/lib_config/.../MonolithApiSecurityAutoConfiguration.java 的 Basic Auth 鉴权。
    //   - 等效写法：若未来扩展多管理员数据库账号，可替换为自定义实现类（查 PostgreSQL 用户表）并标注 @Service。
    //   - 选择原因：个人简历网站只需要站主单管理员身份，内存态 + 环境变量密钥注入最轻量且零额外数据表运维负担。
    @Bean
    public UserDetailsService userDetailsService(
            // 【注解】@Value（来自 Spring Framework）：
            //   - 实际效果：按 Spring PropertySource 优先级解析嵌套占位符：优先读 me.eneisyou.jaxp.admin.username，
            //     未配置时读环境变量 ADMIN_USERNAME，仍未配置时回退默认字面量 "admin"。
            //   - 等效写法：可抽成 @ConfigurationProperties(prefix = "me.eneisyou.jaxp.admin") 记录类统一绑定。
            //   - 选择原因：这里仅涉及账号和密码两个标量项，在工厂方法形参上直接使用 @Value 代码最紧凑。
            // 形参 username：读取自 application.yml 或环境变量 ADMIN_USERNAME 的管理员登录名
            @Value("${me.eneisyou.jaxp.admin.username:${ADMIN_USERNAME:admin}}") String username,
            // 【注解】@Value（来自 Spring Framework）：
            //   - 实际效果：优先读 me.eneisyou.jaxp.admin.password，未配置时读环境变量 ADMIN_PASSWORD，本地测试回退 "admin2026"。
            //   - 等效写法：同上，可迁移为 @ConfigurationProperties 绑定类。
            //   - 选择原因：保持与 spring/svc_admin_vendor/.../AdminSecurityConfig.java 完全相同的配置键名与默认值，便于双云统一部署。
            // 形参 password：读取自 application.yml 或环境变量 ADMIN_PASSWORD 的管理员原始口令（随后立刻做 BCrypt 哈希）
            @Value("${me.eneisyou.jaxp.admin.password:${ADMIN_PASSWORD:admin2026}}") String password,
            // 形参 passwordEncoder：由本类上方 passwordEncoder() 方法注册并自动注入的 BCryptPasswordEncoder Bean
            PasswordEncoder passwordEncoder
    ) {
        // 构造单管理员 UserDetails 对象，密码经 BCrypt 编码后再写入，roles("ADMIN") 自动赋予权限 ROLE_ADMIN
        UserDetails admin = User.builder()
                // 设置登录用户名
                .username(username)
                // 对原始口令执行加盐 BCrypt 哈希，防止内存中滞留明文
                .password(passwordEncoder.encode(password))
                // 授予 ADMIN 角色，与上方 .requestMatchers("/admin/**").hasRole("ADMIN") 严格对应
                .roles("ADMIN")
                // 完成不可变 User 对象构建
                .build();
        // 返回仅包含该管理员账号的内存态身份管理器
        return new InMemoryUserDetailsManager(admin);
    }
}
