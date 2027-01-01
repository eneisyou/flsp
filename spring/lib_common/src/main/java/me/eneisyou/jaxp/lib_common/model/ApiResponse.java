package me.eneisyou.jaxp.lib_common.model;

// 导入 Jackson 序列化控制注解（由 spring/lib_common/pom.xml 引入的 jackson-annotations）
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

// 导入 UTC 时间戳类型，用于记录服务端产出响应的精确时刻
import java.time.Instant;

/**
 * 【文件定位】全后端统一 REST 接口 JSON 响应外层包装类（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 通用接口响应模型层（零 Spring 依赖）。
 * - 【作用与原理】
 *   统一双静态模块化单体全部 REST 接口（简历域、访客域、AI 数字分身域）的返回外壳结构：
 *   <code>{"code": 200, "message": "OK", "data": ..., "trace_id": "...", "timestamp": "..."}</code>。
 *   无论业务成功还是发生异常，外层 JSON 字段名称和类型完全固定，前端客户端只需编写一套通用拆包与错误处理逻辑即可适配所有接口。
 * - 【多对多关联文件】
 *   - 后端成功返回构造方（调用 {@code #ok(...)}）：
 *     - svc_resume_{mybatis,jpa}/.../controller/ResumeController.java
 *     - svc_visitor_{mybatis,jpa}/.../controller/VisitorController.java
 *     - svc_twin_{vt,r4j}/.../controller/TwinController.java
 *   - 后端异常返回构造方（调用 {@code #error(...)}）：
 *     - spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java
 *   - 前端 1:1 对应解析模型与网络客户端：
 *     - react/lib_common/src/data/model/apiResponse.js（泛型 {@code ApiResponse<T>}）
 *     - react/lib_common/src/data/client/jaxpApiClient.js（解包 {@code data} 与异常转换）
 * - 【语法与注解等效对比】
 *   1. 本类采用 Java 25 {@code record}，在不可变值对象效果上等效于普通类加 Lombok {@code @Value}（同样生成 {@code final} 字段、全参构造器、
 *      {@code equals}/{@code hashCode}/{@code toString}），但 {@code record} 由 javac 原生支持，访问器不带 {@code get} 前缀（如 {@code code()}、{@code data()}），
 *      且与 Spring Boot 4 默认 Jackson 3 和 GraalVM AOT 原生兼容；
 *   2. 同样地，Java 原生 {@code final var} 等效替代了旧版 Lombok {@code val}，{@code try-with-resources} 等效替代了旧版 Lombok {@code @Cleanup}。
 */
// 【注解】@JsonInclude(JsonInclude.Include.NON_NULL)（Jackson 类级别序列化注解）：
//   - 效果：Jackson 把本对象序列化为 JSON 时，自动忽略所有值为 null 的字段（例如错误返回时不输出 "data": null，无 traceId 时不输出 "trace_id": null）。
//   - 等效写法：等效于在每个可空字段上单独写 @JsonInclude(JsonInclude.Include.NON_NULL)，或在全局 Jackson 配置中开启 default-property-inclusion=non_null；
//     写在类上仅作用于本响应包装类，既简洁又不影响其他业务 DTO 的序列化规则。
// 【规则级别】《工程规范》
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        // 业务状态码：200 表示请求处理成功；4xx / 5xx 与 ErrorCode 枚举及 HTTP 状态码保持一致
        int code,
        // 简短结果文案：成功固定为 "OK"，失败时承载面向调用方的中文错误原因
        String message,
        // 泛型业务载荷：成功时携带具体 DTO、列表或统计结果；出错时为 null（序列化时被 @JsonInclude(NON_NULL) 省略）
        T data,
        // 【注解】@JsonProperty("trace_id")（Jackson 字段名映射注解）：
        //   - 效果：序列化时将驼峰属性 traceId 输出为蛇形键 "trace_id"，反序列化时按 "trace_id" 读取；
        //   - 跨端配对：与前端 react/lib_common/src/data/model/apiResponse.js 中的 trace_id 字段映射严格对应。
        @JsonProperty("trace_id") String traceId,
        // 【注解】@JsonFormat(shape = JsonFormat.Shape.STRING)（Jackson 日期格式注解）：
        //   - 效果：强制把 java.time.Instant 输出为标准 ISO-8601 字符串（如 "2026-12-01T12:00:00Z"）；
        //   - 为什么不能省略：若运行环境未关闭 WRITE_DATES_AS_TIMESTAMPS，Instant 可能被输出成浮点秒数（如 1764590400.123），
        //     导致前端 JavaScript 解析 ISO-8601 时间字符串（如 Date.parse）时报错。
        @JsonFormat(shape = JsonFormat.Shape.STRING) Instant timestamp
) {

    // =========================================================================
    // 【分区】静态工厂方法（统一构造成功与失败响应，避免业务处手动拼装 5 个参数）
    // =========================================================================

    /**
     * 【作用与原理】构造不带链路追踪编号的标准成功响应（固定填入 {@code code = 200}、{@code message = "OK"}、{@code traceId = null} 及当前 UTC 时间）。
     * 【参数】data 具体业务返回数据。
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(200, "OK", data, null, Instant.now());
    }

    /**
     * 【作用与原理】构造携带链路追踪编号（{@code traceId}）的标准成功响应，便于访客域或数字分身域通过 Java 25 {@code ScopedValue}
     * 将当前请求追踪 ID 一并返回给前端日志排查。
     * 【参数】data 具体业务返回数据；traceId 当前请求链路追踪 ID。
     */
    public static <T> ApiResponse<T> ok(T data, String traceId) {
        return new ApiResponse<>(200, "OK", data, traceId, Instant.now());
    }

    /**
     * 【作用与原理】构造统一错误响应，{@code data} 固定置为 {@code null}（输出 JSON 时自动省略）。
     * 【调用方】spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java 中的全部 {@code @ExceptionHandler} 方法。
     * 【参数】code 业务错误码；message 错误提示文案；traceId 链路追踪 ID（可为 null）。
     */
    public static <T> ApiResponse<T> error(int code, String message, String traceId) {
        return new ApiResponse<>(code, message, null, traceId, Instant.now());
    }
}
