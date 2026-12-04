package me.eneisyou.sp_lib_config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 【文件定位】公共自动配置强类型属性类（sp_lib_config/.../properties/SpLibConfigProperties.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> 外部化配置读取层。
 * - 【作用与原理】
 *   把各个微服务 {@code application.yaml} 或云端环境变量中以 {@code me.eneisyou.sp-lib-config} 开头的配置项，
 *   统一读进这个不可变的 Java 25 {@code record} 对象中，替代零散且容易拼错字符串键名的 {@code @Value("${...}")}。
 * - 【依赖来源】
 *   本类虽然定义了配置结构，但自己上面没有贴 {@code @Component}；
 *   它是由 {@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration} 上的
 *   {@code @EnableConfigurationProperties(SpLibConfigProperties.class)} 激活后，由 Spring Boot 自动实例化并注册进容器的。
 * - 【数据流向】
 *   YAML 文件或系统环境变量（例如 {@code ME_ENEISYOU_SP_LIB_CONFIG_CORS_ALLOWED_ORIGIN_PATTERNS}） →
 *   Spring Boot 宽松命名规则自动转换并填充本 {@code record} → 经过下方紧凑构造器补齐安全默认值 →
 *   注入到 {@code WebCommonAutoConfiguration#spLibConfigCorsConfigurer} 配置 CORS 规则。
 */
// 【注解】@ConfigurationProperties(prefix = "me.eneisyou.sp-lib-config")（来自 Spring Boot）：
//   告诉 Spring Boot 从外部配置源里找出所有以 `me.eneisyou.sp-lib-config` 开头的配置项，按字段名自动填进下面这个 record。
// 【避坑提醒】Spring Boot 强制规定 `prefix` 里只能使用小写字母、数字和连字符 `-`（kebab-case），
//   绝对不能出现下划线 `_`，否则服务启动时会直接抛出 `InvalidConfigurationPropertyNameException`！
// 【规则级别】[框架强制] 配置前缀必须采用中划线风格，并且不与具体项目仓库名 `flsp` 写死在一起。
@ConfigurationProperties(prefix = "me.eneisyou.sp-lib-config")
public record SpLibConfigProperties(
        Cors cors,
        Audit audit
) {

    // =========================================================================
    // 【分区】紧凑构造器：缺省配置项的安全兜底
    // =========================================================================

    /**
     * 【作用与原理】Java 25 {@code record} 的紧凑构造器会在对象实例化时自动执行。
     * 如果某个微服务在 {@code application.yaml} 里压根没有写 {@code me.eneisyou.sp-lib-config} 节点，
     * Spring 传进来的 {@code cors} 或 {@code audit} 会是 {@code null}；
     * 在这里统一补齐安全默认值后，下游代码无论何时调用 {@code properties.cors()} 都绝不会遇到空指针异常。
     * 【规则级别】[工程规范] 用 Java {@code record} 写配置属性类时，在紧凑构造器里补齐默认值是最稳妥的做法。
     */
    public SpLibConfigProperties {
        cors = cors == null ? new Cors(List.of("http://localhost:*", "http://127.0.0.1:*")) : cors;
        audit = audit == null ? new Audit(true) : audit;
    }

    // =========================================================================
    // 【分区】嵌套配置分组：CORS 跨域白名单与审计开关
    // =========================================================================

    /**
     * 【作用与原理】对应 YAML 中的 {@code me.eneisyou.sp-lib-config.cors.allowed-origin-patterns} 列表。
     * 本地开发默认放行本机任意端口（兼容 Flutter Web 在 Chrome 中调试时随机分配的端口）；
     * 部署到线上环境时，通过环境变量覆盖为正式前端域名即可收紧权限。
     */
    public record Cors(List<String> allowedOriginPatterns) {
        public Cors {
            allowedOriginPatterns = (allowedOriginPatterns == null || allowedOriginPatterns.isEmpty())
                    ? List.of("http://localhost:*", "http://127.0.0.1:*")
                    : allowedOriginPatterns;
        }
    }

    /**
     * 【作用与原理】对应 YAML 中的 {@code me.eneisyou.sp-lib-config.audit.enabled} 布尔开关。
     */
    public record Audit(boolean enabled) {
    }
}
