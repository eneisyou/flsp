package me.eneisyou.ja_lib_common.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/**
 * 【文件定位】全后端统一的 REST 接口 JSON 返回包装类（ja_lib_common/.../model/ApiResponse.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 通用响应模型层。
 * - 【作用与原理】
 *   让全部 REST 后端微服务（简历双服务、访客双服务、AI 分身双服务）不管请求成功还是出错，
 *   都返回结构完全一致的外层 JSON 对象：{@code {"code": 200, "message": "OK", "data": ..., "trace_id": "...", "timestamp": "..."}}。
 *   这样前端网络客户端只需要写一套统一的拆包与错误处理逻辑，就能对接全部后端接口。
 * - 【调用链路】
 *   <ul>
 *     <li>后端成功返回方：各微服务的 {@code @RestController} 调用 {@link #ok(Object)} 或 {@link #ok(Object, String)}；</li>
 *     <li>后端异常返回方：{@code sp_lib_config/.../web/GlobalExceptionHandler} 捕获异常后统一调用 {@link #error(int, String, String)}；</li>
 *     <li>前端解析方：{@code da_pkg_common/lib/src/model/api_response.dart} 中的 {@code ApiResponse<T>} 与本类 JSON 字段一一对应，
 *         由 {@code da_pkg_common/lib/src/client/flsp_api_client.dart} 负责把里面的 {@code data} 取出给仓储层。</li>
 *   </ul>
 * - 【对比学习】为什么这里用 Java 25 的 {@code record}，而不用传统普通类搭配 Lombok {@code @Value} 或 {@code @Data}？
 *   <ul>
 *     <li><b>Java 25 {@code record} 直接替代旧版 Lombok {@code @Value}</b>：
 *         旧写法需要写 {@code @Value public class ApiResponse<T> { int code; String message; ... }}；
 *         Java 25 直接写成 {@code public record ApiResponse<T>(int code, String message, ...)}，
 *         编译器原生生成不可变字段、全参构造器、无 {@code get} 前缀的读取方法（如 {@code code()}、{@code data()}）以及 {@code equals/hashCode/toString}，
 *         而且 Spring Boot 4 默认的 Jackson 3 和 GraalVM 原生镜像对 {@code record} 都有更好的原生支持。</li>
 *     <li><b>{@code final var} / {@code var} 替代 Lombok {@code val}</b>：
 *         旧写法 {@code val resp = ApiResponse.ok("hello");}，Java 25 直接写 {@code final var resp = ApiResponse.ok("hello");}。</li>
 *     <li><b>{@code try-with-resources} 替代 Lombok {@code @Cleanup}</b>：
 *         旧写法 {@code @Cleanup BufferedReader r = ...;}，Java 25 直接写 {@code try (var r = ...) { ... }}，退出大括号自动安全关闭资源。</li>
 *   </ul>
 */
// 【注解】@JsonInclude(JsonInclude.Include.NON_NULL)（Jackson 类级别序列化注解）：
//   告诉 Jackson 在把这个对象转成 JSON 字符串时，如果某个字段的值是 `null`，就直接省略该字段，不要写出 `"data": null`。
// 【作用与原理】当接口报错调用 `ApiResponse.error(...)` 时，`data` 是 `null`，省略它既能缩小响应体大小，
//   也能与前端 Dart 的可空字段（`T? data`、`String? traceId`）干净配合。
// 【规则级别】[工程规范] 统一的 JSON 外层包装类通常开启 `NON_NULL`，保持接口返回整洁。
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        // 【作用与原理】业务状态码：200 表示处理成功，4xx/5xx 与 ErrorCode 枚举保持一致。
        int code,
        // 【作用与原理】面向调用方或用户的简短结果说明：成功固定返回 "OK"，失败则返回具体错误提示。
        String message,
        // 【作用与原理】泛型业务数据内容：成功时装着具体的 DTO 或列表，出错时为 null。
        T data,
        // 【注解】@JsonProperty("trace_id")（Jackson 字段改名注解）：把 Java 驼峰字段 `traceId` 对应到 JSON 的蛇形键名 `"trace_id"`。
        // 【作用与原理】序列化时写出 `"trace_id"`，反序列化时按 `"trace_id"` 读取，与前端 `da_pkg_common/.../api_response.dart` 的 `@JsonKey(name: 'trace_id')` 严格配对。
        // 【规则级别】[工程规范] 对外 JSON 字段统一采用小写蛇形命名，Java 与 Dart 内部代码各自保持驼峰命名。
        @JsonProperty("trace_id") String traceId,
        // 【注解】@JsonFormat(shape = JsonFormat.Shape.STRING)（Jackson 日期格式注解）：强制把 `java.time.Instant` 输出为标准 ISO-8601 时间字符串（例如 `"2026-12-01T12:00:00Z"`）。
        // 【避坑提醒】如果不显式指定 `Shape.STRING`，部分 Jackson 配置会把 `Instant` 序列化成浮点秒数时间戳（例如 `1764590400.123`），导致前端 Dart 的 `DateTime.parse(...)` 直接解析失败。
        // 【规则级别】[工程规范] 跨端接口传输时间字段应显式锁定为 ISO-8601 字符串格式。
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant timestamp
) {

    // =========================================================================
    // 【分区】静态工厂方法（统一构造成功返回与错误返回）
    // =========================================================================

    /**
     * 【作用与原理】构造不带链路追踪编号的标准成功响应，自动填入状态码 {@code 200}、文案 {@code "OK"} 和当前 UTC 时间戳，
     * 省去每个 Controller 手动拼装 5 个构造参数的麻烦，也避免填错默认值。
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, "OK", data, null, Instant.now());
    }

    /**
     * 【作用与原理】构造携带链路追踪编号（{@code traceId}）的成功响应。
     * 【调用链路】当访客服务或全局过滤器通过 Java 25 {@code ScopedValue} 生成追踪编号后，可传入本方法一并返回给前端方便排查日志。
     */
    public static <T> ApiResponse<T> ok(T data, String traceId) {
        return new ApiResponse<>(200, "OK", data, traceId, Instant.now());
    }

    /**
     * 【作用与原理】构造统一错误响应，业务数据固定传 {@code null}（输出 JSON 时会被类上的 {@code @JsonInclude(NON_NULL)} 自动省略）。
     * 【调用链路】由 {@code sp_lib_config/.../web/GlobalExceptionHandler} 中的各个异常处理方法统一调用。
     */
    public static <T> ApiResponse<T> error(int code, String message, String traceId) {
        return new ApiResponse<>(code, message, null, traceId, Instant.now());
    }
}
