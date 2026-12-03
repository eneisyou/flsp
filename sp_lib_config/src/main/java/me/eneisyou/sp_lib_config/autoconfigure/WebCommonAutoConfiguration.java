package me.eneisyou.sp_lib_config.autoconfigure;

import me.eneisyou.sp_lib_config.aot.SpLibConfigRuntimeHints;
import me.eneisyou.sp_lib_config.properties.SpLibConfigProperties;
import me.eneisyou.sp_lib_config.web.GlobalExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 【L1 文件定位】Servlet Web 公共基础设施自动配置类
 * <p>
 * - 职责：一键为所有 Servlet 微服务（{@code sp_svc_resume} / {@code visitor} / {@code twin} / {@code admin}）装配：
 *   1) {@link GlobalExceptionHandler}：REST 接口异常统一转 {@code ApiResponse} JSON；
 *   2) {@link WebMvcConfigurer}：集中配置跨端 Flutter Web（及云端独立域名）的 CORS 跨域白名单；
 *   3) {@link SpLibConfigRuntimeHints}：挂载 GraalVM Native Image 静态资源白名单。
 * - 上下游引用：
 *   <ul>
 *     <li>自动注册清单：{@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}；</li>
 *     <li>配置属性源：{@link SpLibConfigProperties}（读取 {@code me.eneisyou.sp-lib-config.cors.*}）；</li>
 *     <li>验证测试：{@code AutoConfigurationTest#shouldRegisterGlobalExceptionHandlerInWebApp}。</li>
 *   </ul>
 */
// 【注解】@AutoConfiguration：Spring Boot 3/4 自动配置主注解（默认 proxyBeanMethods=false，面向 GraalVM AOT 友好）。
// 【性质】[Spring Boot 3/4 强制规范] 通过 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 自动发现。
@AutoConfiguration
// 【注解】@ConditionalOnWebApplication：运行环境条件注解，限定仅在传统阻塞式 Servlet Web 应用（Spring MVC）中生效。
// 【原理】检查当前应用上下文是否为 WebApplicationContext 且类型为 SERVLET；若为 Reactive WebFlux 或非 Web 批处理服务则静默跳过。
// 【性质】[Spring Boot 条件装配规范] 防止在非 Servlet 环境下装配 WebMvcConfigurer 引发启动异常。
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
// 【注解】@EnableConfigurationProperties：显式告诉 Spring Boot 把 YAML 里的配置项读取并组装成 SpLibConfigProperties 强类型对象，同时注册为一个可注入的 Spring Bean。
// 【原理】公共自动配置库不能假设主应用已经开启了 @ConfigurationPropertiesScan，必须由自身的 @AutoConfiguration 主动开启这个配置对象的读取与注册。
// 【性质】[Spring Boot Starter 强制规范] 注册完成后的配置 Bean 可以直接作为下方 `@Bean` 工厂方法的入参自动注入进来。
@EnableConfigurationProperties(SpLibConfigProperties.class)
// 【注解】@ImportRuntimeHints：Spring 6/7 AOT 注解，将 SpLibConfigRuntimeHints 资源白名单注册器挂载到当前配置生命周期中。
// 【原理】在 `nativeCompile` / `processAot` 编译阶段触发 `registerHints`，确保 Liquibase YAML 与 Thymeleaf 模板打进原生镜像。
// 【性质】[Spring Boot 4 Native 最佳实践]
@ImportRuntimeHints(SpLibConfigRuntimeHints.class)
public class WebCommonAutoConfiguration {

    // =========================================================================
    // 【L2 分区一：全局 REST 异常处理器自动装配】
    // =========================================================================

    /**
     * 【作用】注册全局 REST 异常拦截器（支持下游微服务自定义同名/同类型 Bean 覆盖）。
     */
    // 【注解】@Bean：将默认 GlobalExceptionHandler 实例注册到 Spring 容器，全局拦截 @RestController 抛出的异常。
    @Bean
    // 【注解】@ConditionalOnMissingBean：若下游微服务已自定义 GlobalExceptionHandler Bean，则自动退让避免冲突。
    // 【性质】[Spring Boot Starter 最佳实践]
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    // =========================================================================
    // 【L2 分区二：跨端 Flutter Web CORS 跨域策略自动装配】
    // =========================================================================

    /**
     * 【作用】统一为所有 {@code /api/**} 路径开启跨域资源共享（CORS），让运行在不同端口/域名的 Flutter Web SPA
     *         （如本地 Chrome 随机端口 {@code http://localhost:52341} 或线上 Cloudflare Pages 域名）能合法调用后端 API。
     * 【原理/为什么用 allowedOriginPatterns 而不是 allowedOrigins("*")？】
     *   浏览器 W3C CORS 规范强制规定：当 {@code allowCredentials(true)} 开启（允许携带 Cookie/认证头）时，
     *   严禁返回 {@code Access-Control-Allow-Origin: *}！Spring 提供的 {@code allowedOriginPatterns}
     *   既支持通配符（如 {@code http://localhost:*}），又会在响应头动态回写请求的真实 Origin，完美合规。
     * 【性质】[Web 安全规范] 注意用 {@code name = "spLibConfigCorsConfigurer"} 做缺失判断，
     *         避免因为容器里已有其他 {@code WebMvcConfigurer}（如 Spring MVC 内置配置）导致本 Bean 被误跳过！
     */
    // 【注解】@Bean：注册定制化 WebMvcConfigurer Bean，Spring MVC 启动时自动回调其 addCorsMappings 合并跨域规则
    @Bean
    // 【注解】@ConditionalOnMissingBean：按精确 Bean 名称判断是否缺失，避免被容器中其他 WebMvcConfigurer 误短路
    @ConditionalOnMissingBean(name = "spLibConfigCorsConfigurer")
    public WebMvcConfigurer spLibConfigCorsConfigurer(SpLibConfigProperties properties) {
        return new WebMvcConfigurer() {
            // 【注解】@Override：声明实现 WebMvcConfigurer#addCorsMappings 回调，向全局 CORS 注册表追加路径规则
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                // 【联动】只放开 /api/** REST 接口；sp_svc_admin 的 /admin/** SSR 后台不开放跨域，严防 CSRF 跨站攻击
                registry.addMapping("/api/**")
                        // 从强类型配置 Record 提取允许的 Origin 通配模式数组（默认放行本机任意端口，云端通过环境变量覆盖）
                        .allowedOriginPatterns(properties.cors().allowedOriginPatterns().toArray(String[]::new))
                        // 显式允许标准 REST 读写动词与浏览器 CORS 预检方法 OPTIONS
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        // 允许前端透传自定义请求头（如 Authorization、X-Trace-Id、Content-Type）
                        .allowedHeaders("*")
                        // 允许跨站携带凭证（Cookie / Authorization 头），配合上方 allowedOriginPatterns 满足 W3C 安全规范
                        .allowCredentials(true)
                        // 【作用】浏览器预检请求（OPTIONS Preflight）缓存 1 小时（3600 秒），显著减少网络往返延迟
                        .maxAge(3600);
            }
        };
    }
}
