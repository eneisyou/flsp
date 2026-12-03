package me.eneisyou.ja_lib_common.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * 【L1 文件定位】全后端统一 REST JSON 响应信封（Java 25 Record + Jackson 注解）
 * <p>
 * - 职责：让所有 REST 微服务（{@code sp_svc_resume} / {@code sp_svc_visitor} / {@code sp_svc_twin}）
 *   无论成功还是异常，都返回完全一致的 JSON 外壳结构，极大简化前端统一拦截器解析。
 * - 上下游引用：
 *   <ul>
 *     <li>后端生产方：各 REST Controller 成功返回 {@link #ok(Object)}，{@code GlobalExceptionHandler} 异常返回 {@link #error(int, String, String)}；</li>
 *     <li>前端镜像方：{@code da_pkg_common/lib/src/model/api_response.dart} 中的 {@code ApiResponse<T>} 与本类字段 1:1 映射；</li>
 *     <li>HTTP 客户端：{@code da_pkg_common/lib/src/client/flsp_api_client.dart} 统一拆包 {@code data} 字段。</li>
 *   </ul>
 * - 为什么使用 Java {@code record} 而非普通 {@code class} + Lombok {@code @Data} / {@code @Value}？
 *   【原理】Java 16+ / 25 的 {@code record} 原生提供：全参构造器、不可变 final 字段、值语义 {@code equals/hashCode/toString}
 *   以及紧凑字节码，且 Jackson 3（Spring Boot 4 默认）对 Record 具备原生零反射障碍支持，完美契合 GraalVM Native Image！
 *   【性质】[Java 25 + Spring Boot 4 现代最佳实践]
 * - 【Java 25 原生语法替代旧版 Lombok 注解一览】
 *   <ul>
 *     <li><b>{@code record} 替代 Lombok {@code @Value}</b>：
 *         旧写法：{@code @Value public class ApiResponse<T> { int code; String message; ... }}；
 *         Java 25 写法：{@code public record ApiResponse<T>(int code, String message, ...)}。
 *         两者都能生成不可变的值对象，但 {@code record} 是语言原生特性，无需编译期字节码魔法，字段读取方法直接叫 {@code code()}、{@code data()}。</li>
 *     <li><b>{@code final var} / {@code var} 替代 Lombok {@code val}</b>：
 *         旧写法：{@code val resp = ApiResponse.ok("hello");}；
 *         Java 25 写法：{@code final var resp = ApiResponse.ok("hello");}（需要重新赋值时写成 {@code var}）。
 *         直接依赖 JDK 原生局部类型推断，所有工具链和代码审查工具都能无障碍识别。</li>
 *     <li><b>{@code try-with-resources} 替代 Lombok {@code @Cleanup}</b>：
 *         旧写法：{@code @Cleanup BufferedReader reader = Files.newBufferedReader(path);}；
 *         Java 25 写法：{@code try (var reader = Files.newBufferedReader(path)) { ... }}。
 *         代码块结束时 JVM 会自动调用 {@code close()} 释放文件句柄或网络连接，语义清晰且自带异常抑制保护。</li>
 *   </ul>
 */
// 【注解】@JsonInclude：Jackson 类级序列化过滤注解，配置 Include.NON_NULL 后自动忽略值为 null 的字段。
// 【原理】Jackson 3 序列化器在写出每个 Record 组件前检测其值是否为 null，若为 null 则直接跳过该键（如错误响应省略 `"data": null`，未传链路 ID 省略 `"trace_id"`），缩小载荷体积。
// 【性质】[生产规范] 配合前端 Dart nullable 字段（`T? data`, `String? traceId`）实现干净的跨端契约。
// 【联动】与下方 ApiResponse#error(code, message, traceId) 传入 data=null 配合生效。
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        // 【作用】业务状态码（200 表示成功，4xx/5xx 对齐 ErrorCode 枚举）
        int code,
        // 【作用】面向用户或调用方的提示文案（成功固定 "OK"，失败为具体错误原因）
        String message,
        // 【作用】泛型业务数据载荷（支持单个 DTO、List 或失败时的 null）
        T data,
        // 【注解】@JsonProperty：Jackson 属性名映射注解，将 Java 驼峰字段 `traceId` 序列化/反序列化为 JSON 蛇形键 `"trace_id"`。
        // 【原理】在 Record 规范构造器参数上标注后，Jackson 同时用于序列化键名输出与反序列化字段匹配，解耦 Java 驼峰规范与 JSON 蛇形协议。
        // 【性质】[跨端契约规范] 与前端 Dart `da_pkg_common/.../api_response.dart` 的 `@JsonKey(name: 'trace_id')` 严格配对。
        @JsonProperty("trace_id") String traceId,
        // 【注解】@JsonFormat：Jackson 日期时间格式控制注解，指定 `shape = JsonFormat.Shape.STRING` 强制以 ISO-8601 字符串输出。
        // 【原理】`java.time.Instant` 在不同 Jackson 配置下可能被序列化为浮点 Epoch 秒（如 `1764590400.123`），显式锁定为 STRING（如 `"2026-12-01T12:00:00Z"`）可避免受全局配置漂移影响。
        // 【性质】[跨端兼容性最佳实践] 确保前端 Dart `DateTime.parse(...)` 与浏览器 JS `new Date(...)` 100% 稳定解析。
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant timestamp
) {

    // =========================================================================
    // 【L2 静态工厂方法区（统一封装成功与失败响应信封）】
    // =========================================================================

    /**
     * 【作用】静态工厂方法：构造标准成功响应（自动填充 200、"OK" 与当前 UTC 时间戳）。
     * 【原理】相比外部直接 {@code new ApiResponse<>(200, "OK", data, null, Instant.now())}，静态工厂可读性更强且防传错默认值。
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, "OK", data, null, Instant.now());
    }

    /**
     * 【作用】静态工厂方法：携带链路追踪 ID 构造成功响应（与 {@code sp_svc_visitor} 的 ScopedValue traceId 联动）。
     */
    public static <T> ApiResponse<T> ok(T data, String traceId) {
        return new ApiResponse<>(200, "OK", data, traceId, Instant.now());
    }

    /**
     * 【作用】静态工厂方法：构造统一错误响应（{@code data} 固定为 null，会被类上 {@code @JsonInclude(NON_NULL)} 自动省略）。
     * 【联动】由 {@code sp_lib_config/.../GlobalExceptionHandler} 各 {@code @ExceptionHandler} 方法统一调用。
     */
    public static <T> ApiResponse<T> error(int code, String message, String traceId) {
        return new ApiResponse<>(code, message, null, traceId, Instant.now());
    }
}
