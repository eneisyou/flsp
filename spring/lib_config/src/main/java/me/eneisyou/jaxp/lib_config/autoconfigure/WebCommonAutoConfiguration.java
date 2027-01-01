package me.eneisyou.jaxp.lib_config.autoconfigure;

// 导入 GraalVM 静态资源白名单注册器：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/aot/JaxpConfigRuntimeHints.java
import me.eneisyou.jaxp.lib_config.aot.JaxpConfigRuntimeHints;
// 导入公共强类型配置属性类：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java
import me.eneisyou.jaxp.lib_config.properties.JaxpConfigProperties;
// 导入全局 REST 异常处理器：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java
import me.eneisyou.jaxp.lib_config.web.GlobalExceptionHandler;
// 导入 Spring Boot 4 自动配置、条件装配与配置属性激活注解
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
// 导入 Spring Bean 注册与 AOT 运行时提示挂载注解
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ImportRuntimeHints;
// 导入 Spring MVC 跨域注册器与扩展回调接口
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 【文件定位】Servlet Web 公共设施自动配置类（spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/WebCommonAutoConfiguration.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Spring Boot 4 自动装配层。
 * - 【作用与原理】
 *   在任意 Servlet Web 应用（双静态模块化单体 {@code app_mybatis} / {@code app_jpa} 及各 {@code svc_*} 测试上下文）启动时，
 *   自动装配 3 项 Web 公共能力：
 *   1. 注册 {@link GlobalExceptionHandler}：统一拦截全部 {@code @RestController} 异常并输出标准 {@code ApiResponse} JSON；
 *   2. 注册命名 {@code WebMvcConfigurer}：读取 {@code me.eneisyou.jaxp.config.cors.allowed-origin-patterns}，统一配置 {@code /api/**} 跨域白名单；
 *   3. 挂载 {@link JaxpConfigRuntimeHints}：在 AOT 与 GraalVM 原生编译时保护 Liquibase YAML 脚本与 Thymeleaf HTML 模板不被裁剪。
 * - 【多对多关联文件】
 *   - 自动发现清单：spring/lib_config/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
 *   - 配置属性来源：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java（Cors）
 *   - 下游协同配置：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java
 *     （其 {@code .cors(Customizer.withDefaults())} 会自动复用本类注册的 CORS 规则）
 *   - 单元测试验证：spring/lib_config/vmodel/d_put/java/me/eneisyou/jaxp/lib_config/AutoConfigurationTest.java
 */
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：声明本类由 AutoConfiguration.imports 自动加载，默认 proxyBeanMethods = false。
@AutoConfiguration
// 【注解】@ConditionalOnWebApplication(type = Type.SERVLET)（来自 Spring Boot 条件装配注解）：
//   - 效果：仅在传统 Servlet Web 应用（Spring MVC / Tomcat）下生效；若是响应式 WebFlux 或纯命令行批处理程序则自动跳过，
//     避免尝试注册 Servlet 专属的 WebMvcConfigurer 引发启动异常。
//   - 等效对比：省略 type 参数默认匹配 Type.ANY（Servlet 或 Reactive 均生效）；此处必须显式限定 SERVLET 因为 WebMvcConfigurer 仅属于 Servlet 栈。
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
// 【注解】@EnableConfigurationProperties(JaxpConfigProperties.class)（来自 Spring Boot）：
//   - 效果：主动将带有 @ConfigurationProperties 的 JaxpConfigProperties 绑定外部配置并注册为 Spring Bean，
//     使其可直接注入下方 jaxpConfigCorsConfigurer(JaxpConfigProperties) 参数。
//   - 等效写法：也可在宿主启动类贴 @ConfigurationPropertiesScan，但公共自动配置库不能依赖宿主应用主动扫描，必须在配置类上自带本注解。
// 【规则级别】《框架强制》
@EnableConfigurationProperties(JaxpConfigProperties.class)
// 【注解】@ImportRuntimeHints(JaxpConfigRuntimeHints.class)（来自 Spring Framework AOT）：
//   - 效果：在执行 processAot 或 nativeCompile 时，回调 JaxpConfigRuntimeHints#registerHints 写出 GraalVM 资源保留清单。
@ImportRuntimeHints(JaxpConfigRuntimeHints.class)
public class WebCommonAutoConfiguration {

    // =========================================================================
    // 【分区】一、全局 REST 异常处理器 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】注册默认 {@link GlobalExceptionHandler} 单例；Spring MVC 的 {@code ExceptionHandlerExceptionResolver}
     * 会自动发现容器中所有带 {@code @RestControllerAdvice} 的 Bean 并接管 {@code @RestController} 异常。
     */
    // 【注解】@Bean（来自 Spring Framework）：将方法返回值注册为容器单例 Bean（默认名 globalExceptionHandler）。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：默认按返回类型 GlobalExceptionHandler.class 判断，允许宿主应用自定义覆盖。
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    // =========================================================================
    // 【分区】二、React Web 跨源资源共享（CORS）规则 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】为 {@code /api/**} 接口配置浏览器跨域访问规则，使本地随机端口运行的 React Web 调试站与云端 CDN 静态站都能合法调用后端 REST 接口。
     * 【参数】properties 由顶部 {@code @EnableConfigurationProperties(JaxpConfigProperties.class)} 自动绑定并注入。
     */
    // 【注解】@Bean（来自 Spring Framework）：注册名为 jaxpConfigCorsConfigurer 的 WebMvcConfigurer Bean；
    //   Spring MVC 启动时会收集所有 WebMvcConfigurer Bean 并依次回调其 addCorsMappings(...)。
    @Bean
    // 【注解】@ConditionalOnMissingBean(name = "jaxpConfigCorsConfigurer")（来自 Spring Boot）：
    //   - 效果：严格按 Bean 名称检查是否已有同名覆盖 Bean，而不是按类型 WebMvcConfigurer.class 检查；
    //   - 为什么不能省略 name：Spring Boot 内部或其他模块经常已经注册了别的 WebMvcConfigurer Bean；
    //     如果不指定 name 而按类型判断，本跨域配置会被误判为“已存在 WebMvcConfigurer”从而静默跳过导致全站跨域报错！
    @ConditionalOnMissingBean(name = "jaxpConfigCorsConfigurer")
    public WebMvcConfigurer jaxpConfigCorsConfigurer(
            // 【参数】强类型公共配置对象（来自 `JaxpConfigProperties`），读取 `cors.allowedOriginPatterns` 跨域来源白名单
            JaxpConfigProperties properties
    ) {
        return new WebMvcConfigurer() {
            // 【注解】@Override（JDK 编译期检查注解）：确保准确实现 WebMvcConfigurer#addCorsMappings 回调。
            @Override
            public void addCorsMappings(
                    // 【参数】Spring MVC 启动时回调传入的跨域映射注册器，用于向 `/api/**` 路径绑定允许的来源、方法与凭据策略
                    CorsRegistry registry
            ) {
                // 仅对 /api/** REST 路径开启跨域；/admin/** 服务端渲染管理台严禁开放跨域，配合 Spring Security CSRF 防止跨站请求伪造
                registry.addMapping("/api/**")
                        // 使用 allowedOriginPatterns 而不是 allowedOrigins("*")：
                        // 浏览器 CORS 规范禁止 allowCredentials(true) 与通配符 Access-Control-Allow-Origin: * 同用；
                        // allowedOriginPatterns 会用通配模式匹配请求 Origin 后，在响应头动态回写该具体来源域名。
                        .allowedOriginPatterns(properties.cors().allowedOriginPatterns().toArray(String[]::new))
                        // 放行全部 REST 动词以及浏览器发送跨域预检请求必用的 OPTIONS 方法
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        // 允许前端发送自定义与标准请求头（如 Content-Type、Authorization、X-Trace-Id）
                        .allowedHeaders("*")
                        // 允许跨域请求携带凭据（如 HTTP Basic Authorization 头或 Cookie）
                        .allowCredentials(true)
                        // 指示浏览器缓存预检请求（OPTIONS）结果 3600 秒（1 小时），减少重复预检网络往返
                        .maxAge(3600);
            }
        };
    }
}
