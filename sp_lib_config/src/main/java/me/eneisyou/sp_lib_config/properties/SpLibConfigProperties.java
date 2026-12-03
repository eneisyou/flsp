package me.eneisyou.sp_lib_config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 【L1 文件定位】公共自动配置强类型属性映射对象（Java 25 Record + Spring Boot 4 {@code @ConfigurationProperties}）
 * <p>
 * - 职责：把 YAML 文件或环境变量里 {@code me.eneisyou.sp-lib-config.*} 分组下的配置项自动读进来并封装成不可变的强类型 Java 对象，
 *   彻底替代零散易错的 {@code @Value("${...}")} 字符串硬编码。
 * - 上下游引用：
 *   <ul>
 *     <li>激活方：{@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration} 通过 {@code @EnableConfigurationProperties} 启用；</li>
 *     <li>消费方：{@code WebCommonAutoConfiguration#spLibConfigCorsConfigurer} 读取 CORS 允许域名列表；</li>
 *     <li>配置源：各微服务 {@code application.yaml} 与云端环境变量（Spring 的宽松命名匹配机制会自动把
 *         {@code ME_ENEISYOU_SP_LIB_CONFIG_CORS_ALLOWED_ORIGIN_PATTERNS} 映射到本 Record！）。</li>
 *   </ul>
 */
// 【注解】@ConfigurationProperties：告诉 Spring Boot 自动读取 application.yaml 或环境变量里以 `me.eneisyou.sp-lib-config` 开头的所有配置项，并按字段名一一填进下面这个 Record 对象中。
// 【原理/命名强制】Spring Boot 的配置读取器支持宽松命名匹配（Relaxed Binding），会自动把中划线、小驼峰和全大写环境变量对应到同一个 Java 字段，
//         且 prefix **严格禁止出现下划线 `_`**，必须采用规范 kebab-case（小写字母 + `-`），否则启动直接抛 InvalidConfigurationPropertyNameException！
// 【性质】[Spring Boot 强制规范] 与本仓库「模块/包名用下划线、配置前缀与镜像名用中划线」规范对齐，且完全解耦项目名 flsp。
// 【联动】由 WebCommonAutoConfiguration 上的 `@EnableConfigurationProperties(SpLibConfigProperties.class)` 激活注册。
@ConfigurationProperties(prefix = "me.eneisyou.sp-lib-config")
public record SpLibConfigProperties(
        Cors cors,
        Audit audit
) {

    // =========================================================================
    // 【L2 紧凑构造器：缺省配置安全兜底（Null-Safe）】
    // =========================================================================

    /**
     * 【作用】Java Record 紧凑构造器（Compact Constructor）：在 Spring 把外部配置值读入本 Record 后，统一检查并补齐安全默认值。
     * 【原理】如果下游微服务在 {@code application.yaml} 中完全没写 {@code me.eneisyou.sp-lib-config} 节点，
     *         Spring 传入的 {@code cors} / {@code audit} 会是 {@code null}；在此统一兜底，确保消费方永远免判空（Null-Safe）。
     * 【性质】[Java 25 Record 最佳实践]
     */
    public SpLibConfigProperties {
        cors = cors == null ? new Cors(List.of("http://localhost:*", "http://127.0.0.1:*")) : cors;
        audit = audit == null ? new Audit(true) : audit;
    }

    // =========================================================================
    // 【L2 嵌套强类型配置分组（CORS 白名单与审计切面开关）】
    // =========================================================================

    /**
     * 【作用】CORS 跨域白名单嵌套配置分组（对应 YAML {@code me.eneisyou.sp-lib-config.cors.allowed-origin-patterns}）。
     */
    public record Cors(List<String> allowedOriginPatterns) {
        public Cors {
            // 【作用】默认放行本机任意端口（适配 Flutter Web Chrome 调试时的随机端口），生产环境通过环境变量覆盖为线上域名
            allowedOriginPatterns = (allowedOriginPatterns == null || allowedOriginPatterns.isEmpty())
                    ? List.of("http://localhost:*", "http://127.0.0.1:*")
                    : allowedOriginPatterns;
        }
    }

    /**
     * 【作用】审计切面开关分组（对应 YAML {@code me.eneisyou.sp-lib-config.audit.enabled}）。
     */
    public record Audit(boolean enabled) {
    }
}
