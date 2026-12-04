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
 * 【文件定位】Servlet Web 公共设施自动配置类（sp_lib_config/.../autoconfigure/WebCommonAutoConfiguration.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Spring Boot 4 自动配置层。
 * - 【作用与原理】
 *   为全部 8 个基于 Spring MVC 的微服务（简历双服务、访客双服务、AI 分身双服务、管理后台双服务）一次自动装好 3 项 Web 公共能力：
 *   1. 注册 {@link GlobalExceptionHandler}：自动拦截所有 {@code @RestController} 抛出的异常，转成统一的 {@code ApiResponse} JSON；
 *   2. 注册 {@link WebMvcConfigurer}：统一配置 {@code /api/**} 的浏览器跨域（CORS）白名单，让不同端口/域名的 Flutter Web 前端合法访问；
 *   3. 挂载 {@link SpLibConfigRuntimeHints}：向 GraalVM 原生编译报备数据库脚本与 HTML 模板资源白名单。
 * - 【调用链路】
 *   <ul>
 *     <li>自动发现入口：{@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}；</li>
 *     <li>读取配置来源：{@link SpLibConfigProperties}（读取 {@code me.eneisyou.sp-lib-config.cors.*}）；</li>
 *     <li>自动化测试：{@code sp_lib_config/.../AutoConfigurationTest#shouldRegisterGlobalExceptionHandlerInWebApp}。</li>
 *   </ul>
 */
// 【注解】@AutoConfiguration（来自 Spring Boot 3/4）：声明这是一个由 `AutoConfiguration.imports` 驱动加载的自动配置类。
@AutoConfiguration
// 【注解】@ConditionalOnWebApplication(type = SERVLET)（来自 Spring Boot）：限定仅在传统 Servlet Web 应用（Spring MVC）中生效。
// 【作用与原理】如果是响应式 WebFlux 应用或非 Web 命令行工具，这里会自动跳过，避免尝试注册 `WebMvcConfigurer` 导致启动报错。
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
// 【注解】@EnableConfigurationProperties(SpLibConfigProperties.class)（来自 Spring Boot）：
//   主动开启 `SpLibConfigProperties` 配置类的读取和容器注册。
// 【依赖来源】`SpLibConfigProperties` 类定义在 `sp_lib_config/.../properties/SpLibConfigProperties.java`；
//   正是靠这里贴的 `@EnableConfigurationProperties`，Spring Boot 才会把 YAML/环境变量读进它的实例并注册为 Bean，
//   进而才能自动注入到下方 `spLibConfigCorsConfigurer(SpLibConfigProperties properties)` 方法的参数里。
// 【规则级别】[框架强制] 公共自动配置库不能指望下游微服务自己去扫描配置类，必须由自己主动启用。
@EnableConfigurationProperties(SpLibConfigProperties.class)
// 【注解】@ImportRuntimeHints(SpLibConfigRuntimeHints.class)（来自 Spring Framework AOT）：
//   把静态资源白名单注册器挂载到当前配置类的生命周期中，在 AOT 编译或打原生镜像时自动执行 `registerHints(...)`。
@ImportRuntimeHints(SpLibConfigRuntimeHints.class)
public class WebCommonAutoConfiguration {

    // =========================================================================
    // 【分区】一、全局 REST 异常处理器 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】创建并注册默认的 {@link GlobalExceptionHandler} 实例。
     * 【依赖来源】{@link GlobalExceptionHandler} 定义在 {@code sp_lib_config/.../web/GlobalExceptionHandler.java}，
     * 通过本方法进入 Spring 容器后，Spring MVC 的异常解析器就会自动识别它并接管所有 REST 接口的异常处理。
     */
    // 【注解】@Bean（来自 Spring Framework）：把创建的默认 `GlobalExceptionHandler` 注册进 Spring 容器。
    @Bean
    // 【注解】@ConditionalOnMissingBean（来自 Spring Boot）：如果下游微服务自己注册了定制版 `GlobalExceptionHandler`，这里的默认实现自动退让。
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    // =========================================================================
    // 【分区】二、跨端 Flutter Web 跨域（CORS）策略 Bean 注册
    // =========================================================================

    /**
     * 【作用与原理】为所有 {@code /api/**} 接口配置跨域放行规则，让运行在不同端口（如本地 Chrome 调试随机端口
     * {@code http://localhost:52341}）或不同域名（如云端静态站点域名）的 Flutter Web 页面能合法调用后端接口。
     * 【依赖来源】参数 {@code properties} 的类型定义在 {@link SpLibConfigProperties}，
     * 由类顶部 {@code @EnableConfigurationProperties(SpLibConfigProperties.class)} 触发 Spring Boot 创建并自动注入到这里。
     * 【避坑提醒】
     * 1. 当开启 {@code allowCredentials(true)}（允许携带 Cookie 或认证请求头）时，浏览器 CORS 规范严禁返回 {@code Access-Control-Allow-Origin: *}，
     *    所以必须调用 Spring 的 {@code allowedOriginPatterns(...)} 而不是 {@code allowedOrigins("*")}；前者会按通配模式校验后动态回写请求的真实来源域名；
     * 2. 这里的 {@code @ConditionalOnMissingBean} 必须写成 {@code name = "spLibConfigCorsConfigurer"} 按名字判断，
     *    不能只按类型 {@code WebMvcConfigurer} 判断，因为 Spring 容器里往往已经存在其他模块或 Spring MVC 自带的 {@code WebMvcConfigurer}，
     *    按类型判断会导致本跨域配置被误跳过！
     */
    // 【注解】@Bean（来自 Spring Framework）：注册一个名字为 `spLibConfigCorsConfigurer` 的 `WebMvcConfigurer` Bean，
    //   Spring MVC 启动时会收集容器内所有 `WebMvcConfigurer` 并依次回调 `addCorsMappings(...)`。
    @Bean
    // 【注解】@ConditionalOnMissingBean(name = "spLibConfigCorsConfigurer")（来自 Spring Boot）：
    //   只按精确 Bean 名称检查是否已存在同名覆盖 Bean，防止被容器里其他用途的 `WebMvcConfigurer` 误拦截。
    @ConditionalOnMissingBean(name = "spLibConfigCorsConfigurer")
    public WebMvcConfigurer spLibConfigCorsConfigurer(SpLibConfigProperties properties) {
        return new WebMvcConfigurer() {
            // 【注解】@Override（Java 标准注解）：确认准确实现 `WebMvcConfigurer#addCorsMappings` 回调方法。
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                // 只对 `/api/**` REST 接口开放跨域；管理后台的 `/admin/**` 服务端渲染页面不开放跨域，严防跨站请求伪造（CSRF）攻击
                registry.addMapping("/api/**")
                        // 从强类型配置对象取出允许访问的来源通配列表（默认允许本机任意端口，线上部署通过环境变量改为真实前端域名）
                        .allowedOriginPatterns(properties.cors().allowedOriginPatterns().toArray(String[]::new))
                        // 放行常规 REST 请求方法以及浏览器发跨域预检用的 OPTIONS 方法
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        // 允许前端发送常见和自定义请求头（例如 Authorization、X-Trace-Id、Content-Type）
                        .allowedHeaders("*")
                        // 允许跨域请求携带 Cookie 或认证头，配合上面的 allowedOriginPatterns 符合浏览器安全规范
                        .allowCredentials(true)
                        // 告知浏览器把这次预检结果缓存 3600 秒（1 小时），避免每次请求前都多发一次 OPTIONS 预检拖慢接口速度
                        .maxAge(3600);
            }
        };
    }
}
