package me.eneisyou.jaxp.lib_config.autoconfigure;

// 导入公共强类型配置属性类：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入 Spring Boot 4 自动配置与条件装配注解
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
// 导入 Spring Bean 注册与过滤链优先级排序注解
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
// 导入 HTTP 方法枚举与 Spring Security 7 过滤链构建 API
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 【文件定位】模块化单体 REST API 与云推送端点按需安全过滤链自动配置（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring Boot 4 自动装配层（供双静态模块化单体共享，消除重复安全代码）。
 * - 【作用与原理】
 *   在双静态模块化单体（{@code app_mybatis} 与 {@code app_jpa}）中，同一个进程同时对外提供两类认证方式完全不同的端点：
 *   1. React Web 公开 REST API、Swagger、健康探针与云事件推送回调 -&gt; 无状态 JSON、需跨域、无表单 CSRF（由本类注册的 {@code @Order(1)} 过滤链负责）；
 *   2. {@code /admin/**} Thymeleaf 管理后台 -&gt; 有状态表单登录、Redis Spring Session、严格 CSRF（由管理台模块的 {@code @Order(2)} 过滤链负责）。
 *   为了不干扰 8 个独立 {@code svc_*} 业务域库的单测与切片测试，本自动配置<b>默认关闭</b>（不写 {@code matchIfMissing = true}），
 *   只在两个静态总装入口的 {@code application.yml} 显式配置 {@code me.eneisyou.jaxp.config.monolith-security.enabled: true} 后才激活。
 * - 【多对多关联文件】
 *   - 自动发现清单：spring/lib_config/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *   - 显式开启本配置的双单体入口配置：
 *     1. spring/app_mybatis/src/main/resources/application.yml（me.eneisyou.jaxp.config.monolith-security.enabled=true）
 *     2. spring/app_jpa/src/main/resources/application.yml（me.eneisyou.jaxp.config.monolith-security.enabled=true）
 *   - 协同配合的 {@code @Order(2)} 管理台安全配置（提供 {@code UserDetailsService} 管理员账号并守护 {@code /admin/**}）：
 *     1. spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminSecurityConfig.java
 *     2. spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/config/AdminSecurityConfig.java
 *   - 协同配合的跨域配置与云推送鉴权守卫：
 *     - spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java
 *     - spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/messaging/EventPushGuard.java
 *   - 单元测试与装配测试：
 *     - spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java
 *     - spring/app_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/app_mybatis/MybatisMonolithWiringTest.java
 *     - spring/app_jpa/vmodel/d_put/java/me/eneisyou/jaxp/app_jpa/JpaMonolithWiringTest.java
 * - 【规则级别】《框架强制》 同一应用注册多条 {@link SecurityFilterChain} 时，必须同时标明 {@code @Order} 优先级和互斥的 {@code securityMatcher}。
 */
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：声明为自动配置类，由 AutoConfiguration.imports 加载。
@AutoConfiguration
// 【注解】@ConditionalOnWebApplication(type = Type.SERVLET)：仅在 Servlet Web 环境下生效。
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
// 【注解】@ConditionalOnClass({SecurityFilterChain.class, HttpSecurity.class})：
//   - 效果：仅当下游模块实际引入了 spring-boot-starter-security（本库中为 compileOnly）时才评估本配置类，防止非安全模块报 ClassNotFoundException。
@ConditionalOnClass({SecurityFilterChain.class, HttpSecurity.class})
// 【注解】@ConditionalOnProperty（来自 Spring Boot）：
//   - 效果：仅当配置项 `me.eneisyou.jaxp.config.monolith-security.enabled` 显式等于 `"true"` 时激活；
//   - 关键点：这里刻意省略 `matchIfMissing`（其默认值为 `false`），确保 8 个独立业务域模块测试时不会意外启用本安全链。
@ConditionalOnProperty(
        prefix = "me.eneisyou.jaxp.config.monolith-security",
        name = "enabled",
        havingValue = "true"
)
// 【注解】@EnableConfigurationProperties(JaxpConfigProperties.class)：确保强类型配置属性类在容器内完成绑定并可被测试或业务读取。
@EnableConfigurationProperties(JaxpConfigProperties.class)
public class MonolithApiSecurityAutoConfiguration {

    // =========================================================================
    // 【分区】高优先级无状态 REST API / 探针 / 云事件回调安全过滤链（@Order(1)）
    // =========================================================================

    /**
     * 【作用与原理】构建专职管辖公开与管理级 REST API、健康探针、Swagger 文档与云事件推送回调的 {@link SecurityFilterChain}。
     * 【参数】http 由 Spring Security 为每条过滤链独立创建的原型（Prototype）构建器对象。
     */
    // 【注解】@Bean（来自 Spring Framework）：将构建完成的 SecurityFilterChain 注册为名为 monolithApiSecurityFilterChain 的容器 Bean。
    @Bean
    // 【注解】@Order(1)（来自 Spring Core）：
    //   - 效果：数值越小优先级越高；设为 1 确保本过滤链排在管理台 AdminSecurityConfig 的 @Order(2) 之前优先匹配请求路径。
    //   - 等效写法：实现 org.springframework.core.Ordered 接口并返回 1 效果等效，但在 @Bean 方法上直接贴 @Order(1) 更简洁直观。
    @Order(1)
    // 【注解】@ConditionalOnMissingBean(name = "monolithApiSecurityFilterChain")：
    //   - 效果：必须按精确 Bean 名称判断（不能按类型 SecurityFilterChain.class 判断！），因为同一个容器里必然同时存在
    //     管理台注册的另一条 SecurityFilterChain；如果按类型判断，一旦管理台先注册，本 API 安全链就会被跳过导致全站权限失效。
    @ConditionalOnMissingBean(name = "monolithApiSecurityFilterChain")
    public SecurityFilterChain monolithApiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                // 作用：限定本过滤链只匹配以下路径前缀；未命中本列表的路径（如 /admin/**、/css/**、/js/**）
                // 会自动流转到下一条 @Order(2) 的管理台 AdminSecurityConfig 过滤链处理。
                .securityMatcher(
                        "/",
                        "/api/**",
                        "/internal/events/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/actuator/**"
                )
                // 作用：关闭浏览器表单 CSRF 令牌校验（REST API 不靠浏览器 Session Cookie 鉴权，而是无状态 JSON / HTTP Basic 通信）。
                .csrf(AbstractHttpConfigurer::disable)
                // 作用：在 Spring Security 过滤层开启 CORS 跨域处理，自动委托给 WebCommonAutoConfiguration 注册的跨域白名单规则，
                // 确保浏览器预检 OPTIONS 请求不会被 Spring Security 提前拦掉。
                .cors(Customizer.withDefaults())
                // 作用：设为 STATELESS 无状态会话策略，禁止本过滤链下的公开 API、健康探针和爬虫创建 HTTP Session，
                // 防止在云托管 Redis（Spring Session）里写入大量无意义的空会话键耗尽内存。
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 作用：启用 HTTP Basic 认证，供运维脚本、Swagger 调试或集成测试携带管理员账号密码调用下方受保护的管理级 REST 写接口。
                .httpBasic(Customizer.withDefaults())
                // 作用：按从具体到兜底的顺序声明 URL 与 HTTP 方法级访问授权规则（最先匹配的规则生效）。
                .authorizeHttpRequests(auth -> auth
                        // -------------------------------------------------------------
                        // 1. 管理级 REST 写/全量查接口：严格要求具备 ROLE_ADMIN 角色，防止公网匿名篡改简历或审核留言
                        // -------------------------------------------------------------
                        // 简历域写操作（新增/全量更新/局部更新/删除档案、项目、技能）仅管理员可调用
                        .requestMatchers(HttpMethod.POST, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/resume/**").hasRole("ADMIN")
                        // 访客域后台全量查看（含未审核留言及联系方式）、审核通过与删除操作仅管理员可调用
                        .requestMatchers(HttpMethod.GET, "/api/v1/visitor/messages/all").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/visitor/messages/*/approve").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/visitor/messages/*").hasRole("ADMIN")
                        // -------------------------------------------------------------
                        // 2. 公开只读接口、访客互动接口、跨域预检、探针与云事件推送回调
                        // -------------------------------------------------------------
                        // 放行全部浏览器的 CORS 跨域预检请求
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // 放行根路径及 Actuator 存活探针（供 Cloud Run、阿里云 FC 3.0 与 sit.yml / uat.yml UAT-0 探活）
                        .requestMatchers("/", "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // 放行 OpenAPI 3 JSON 与 Swagger UI 调试页
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // 放行云端事件推送入口（由控制器内部调用 EventPushGuard.verifyToken() 执行 X-Event-Token / ?token= 常量时间验签）
                        .requestMatchers("/internal/events/**").permitAll()
                        // 放行简历域全部公开 GET 只读接口（bundle、profile、projects、skills、analytics）
                        .requestMatchers(HttpMethod.GET, "/api/v1/resume/**").permitAll()
                        // 放行访客域公开已审核留言墙与项目点赞统计查询
                        .requestMatchers(HttpMethod.GET, "/api/v1/visitor/messages", "/api/v1/visitor/stats", "/api/v1/visitor/stats/**").permitAll()
                        // 放行访客公开提交留言、给项目点赞与记录项目浏览量
                        .requestMatchers(HttpMethod.POST, "/api/v1/visitor/messages", "/api/v1/visitor/stats/*/like", "/api/v1/visitor/stats/*/view").permitAll()
                        // 放行 AI 数字分身对话与会话查询接口
                        .requestMatchers("/api/v1/twin/**").permitAll()
                        // -------------------------------------------------------------
                        // 3. 最小权限安全兜底：凡落入本过滤链但未被上方显式放行的敏感端点（如其余 /actuator/**）一律要求 ROLE_ADMIN
                        // -------------------------------------------------------------
                        .anyRequest().hasRole("ADMIN")
                );
        // 构建并返回不可变的 SecurityFilterChain 实例交由 Spring Security FilterChainProxy 托管
        return http.build();
    }
}
