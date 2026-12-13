package me.eneisyou.sp_lib_config.autoconfigure;

import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/// 【文件定位】模块化单体 REST API 与云推送端点可选安全过滤链自动配置（sp_lib_config/.../autoconfigure/MonolithApiSecurityAutoConfiguration.java）
///
/// - 所属层级：后端基础设施公共库 -> Spring Boot 4 自动装配层（供 `sp_app_flsp_mybatis` 与 `sp_app_flsp_jpa` 共享）。
/// - 【作用与原理】
///   模块化单体把「Flutter Web 公开 REST API」和「Thymeleaf 后台管理台 SSR 页面」装进了同一个进程，
///   但这两种客户端的认证方式截然不同（API 走无状态 JSON + 跨域 CORS，管理台走有状态表单登录 + Redis Session + CSRF 防护）。
///   为了防止两条安全规则打架，同时避免在两个启动模块里复制两份一模一样的安全配置，系统将其下沉到 `sp_lib_config` 作为按需自动装配：
///   1. **默认关闭（`matchIfMissing = false`）**：8 个独立 `sp_svc_*` 业务库跑单元测试/集成测试时不会误触发本配置；
///   2. **双总装显式开启**：`sp_app_flsp_mybatis` 与 `sp_app_flsp_jpa` 的 `application.yaml` 中设置
///      `me.eneisyou.sp-lib-config.monolith-security.enabled: true` 后自动激活；
///   3. **双过滤链互斥分工**：
///      - 本类注册 `@Order(1)` 高优先级过滤链，精准接管 `/api/**`、`/internal/events/**`、`/swagger-ui/**`、`/v3/api-docs/**`、`/actuator/**` 与 `/`：
///        无状态（`STATELESS`）、关闭浏览器表单 CSRF、开启 CORS（联动 [WebCommonAutoConfiguration]）、放行公开接口与云回调（内部由 `EventPushGuard` 验签），
///        并将管理级 REST 写接口锁死为 `ROLE_ADMIN`（HTTP Basic）；
///      - 管理台模块（`sp_svc_admin_vendor` 或 `sp_svc_admin_vanilla`）的 `AdminSecurityConfig` 注册 `@Order(2)` 过滤链，
///        专职接管 `/admin/**`、`/css/**`、`/js/**` 的表单登录、Redis Session 与严格 CSRF 校验。
/// - 【依赖来源】
///   - 开关属性：[SpLibConfigProperties.MonolithSecurity]（`me.eneisyou.sp-lib-config.monolith-security.enabled`）；
///   - 管理员账号密码与 `UserDetailsService`：复用当前装配管理台模块 `AdminSecurityConfig` 注册的 Bean；
///   - CORS 跨域白名单：[WebCommonAutoConfiguration]；
///   - 云事件回调验签：[me.eneisyou.sp_lib_config.messaging.EventPushGuard]。
/// - 【调用链路】
///   `AutoConfiguration.imports` 发现本类 → 校验 `enabled=true` 且类路径含 Spring Security →
///   注册 `@Order(1)` [SecurityFilterChain] → 优先于管理台 `@Order(2)` 过滤链执行请求匹配。
/// - 【规则级别】《框架强制》 在同一 Spring Boot 应用中注册多条 [SecurityFilterChain] 时，
///   必须同时指定 `@Order` 与互斥的 `securityMatcher`，否则两条过滤链重叠会导致请求误拦截或启动冲突。
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({SecurityFilterChain.class, HttpSecurity.class})
@ConditionalOnProperty(
        prefix = "me.eneisyou.sp-lib-config.monolith-security",
        name = "enabled",
        havingValue = "true"
)
@EnableConfigurationProperties(SpLibConfigProperties.class)
public class MonolithApiSecurityAutoConfiguration {

    // =========================================================================
    // 【分区】高优先级无状态 API / 探针 / 云事件回调安全过滤链（@Order(1)）
    // =========================================================================

    /// 【作用与原理】构建专用于模块化单体 REST API、健康探针与云事件推送回调的 [SecurityFilterChain]，
    /// 保证公开接口畅通无阻、管理级 REST 写接口绝不裸奔，且与 `/admin/**` 管理台表单安全链彻底隔离。
    /// 【验证测试】见 `AutoConfigurationTest`（开关条件装配）与双启动模块的 `*MonolithWiringTest`。
    @Bean
    @Order(1)
    @ConditionalOnMissingBean(name = "monolithApiSecurityFilterChain")
    public SecurityFilterChain monolithApiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                // 【作用与原理】精准划定本条过滤链的管辖边界；不在此列表里的路径（例如 `/admin/**`）直接交由 `@Order(2)` 管理台过滤链处理。
                .securityMatcher(
                        "/",
                        "/api/**",
                        "/internal/events/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/actuator/**"
                )
                // REST API 采用无状态 JSON 通信，不依赖浏览器自动附带的 Session Cookie 鉴权，因此关闭表单 CSRF 校验
                .csrf(AbstractHttpConfigurer::disable)
                // 【依赖来源】开启 Spring Security 层的 CORS 支持，自动委托给 `WebCommonAutoConfiguration` 的跨域白名单规则
                .cors(Customizer.withDefaults())
                // 【规则级别】《架构取舍》 无状态策略确保公开接口与健康探针不会在云托管 Redis 里写入垃圾 Session 键
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 允许运维脚本或自动化测试携带 HTTP Basic 管理员凭证调用受保护的管理级 REST 接口
                .httpBasic(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        // -------------------------------------------------------------
                        // 1. 管理级 REST 写/查接口（严格要求 ROLE_ADMIN，防止公网匿名篡改数据）
                        // -------------------------------------------------------------
                        .requestMatchers(HttpMethod.POST, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/resume/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/visitor/messages/all").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/visitor/messages/*/approve").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/v1/visitor/messages/*").hasRole("ADMIN")
                        // -------------------------------------------------------------
                        // 2. 公开接口、跨域预检、基础设施探针与云事件推送回调
                        // -------------------------------------------------------------
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/", "/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/internal/events/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/resume/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/visitor/messages", "/api/v1/visitor/stats", "/api/v1/visitor/stats/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/visitor/messages", "/api/v1/visitor/stats/*/like", "/api/v1/visitor/stats/*/view").permitAll()
                        .requestMatchers("/api/v1/twin/**").permitAll()
                        // -------------------------------------------------------------
                        // 3. 最小权限兜底：其余未显式放行的敏感端点一律要求 ROLE_ADMIN
                        // -------------------------------------------------------------
                        .anyRequest().hasRole("ADMIN")
                );
        return http.build();
    }
}
