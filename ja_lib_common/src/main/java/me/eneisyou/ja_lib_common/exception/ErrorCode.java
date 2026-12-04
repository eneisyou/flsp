package me.eneisyou.ja_lib_common.exception;

import lombok.Getter;

/**
 * 【文件定位】全后端统一业务错误码枚举（ja_lib_common/.../exception/ErrorCode.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 异常定义层。
 * - 【作用与原理】
 *   把系统中常见的业务失败原因整理成有限的强类型枚举常量，避免在各个微服务的业务代码里到处手写
 *   {@code 404}、{@code 409}、{@code 429} 这类含义不明的数字。每个枚举项同时保存了数字错误码和默认中文提示语。
 * - 【调用链路】
 *   <ul>
 *     <li>构造异常方：被 {@link BusinessException} 的构造器读取错误码与默认提示语；</li>
 *     <li>HTTP 映射方：{@code sp_lib_config/.../web/GlobalExceptionHandler} 根据这里的 {@code code} 选出对应的 HTTP 状态码，
 *         再包装成 {@link me.eneisyou.ja_lib_common.model.ApiResponse} 返回给调用方；</li>
 *     <li>前端解析方：前端 {@code da_pkg_common/lib/src/model/api_exception.dart} 读取相同的 {@code code} 和 {@code message} 展示错误。</li>
 *   </ul>
 */
// 【注解】@Getter（来自 Lombok）：在编译期为枚举字段 `code` 和 `defaultMessage` 自动生成 `getCode()` 与 `getDefaultMessage()`。
// 【作用与原理】Java 枚举实例在程序运行期间都是固定不变的，如果误贴 `@Data`，Lombok 会试图生成 setter 和覆写已经被 `Enum` 锁死的 `equals`/`hashCode`，直接触发告警或报错。
// 【避坑提醒】枚举类最多只允许贴 `@Getter`，绝对不要贴 `@Setter` 或 `@Data`。
// 【调用链路】`BusinessException` 构造器和 `GlobalExceptionHandler` 都依赖这里生成的两个 getter 方法读取错误码和文案。
@Getter
public enum ErrorCode {

    // =========================================================================
    // 【分区】标准业务错误码列表（数值与 HTTP 状态码一一对应）
    // =========================================================================

    /** 【作用与原理】客户端提交的参数格式不对、校验未通过，或者新增数据触发了唯一约束冲突（对应 HTTP 400）。 */
    BAD_REQUEST(400, "请求参数校验失败"),
    /** 【作用与原理】用户尚未登录，或者会话/凭证已经过期（对应 HTTP 401）。 */
    UNAUTHORIZED(401, "未登录或凭证已失效"),
    /** 【作用与原理】用户已经登录，但账号角色没有权限访问目标接口（对应 HTTP 403）。 */
    FORBIDDEN(403, "无权限访问该资源"),
    /** 【作用与原理】根据编号 ID 或项目短标识 slug 找不到目标记录（对应 HTTP 404）。 */
    NOT_FOUND(404, "目标资源不存在"),
    /** 【作用与原理】多人同时修改同一条记录时触发了乐观锁版本号冲突（对应 HTTP 409，供 JPA `@Version` 与 MyBatis 条件更新语句使用）。 */
    CONFLICT(409, "数据已被其他请求修改，请刷新页面后重试"),
    /** 【作用与原理】访客短时间内提交过于频繁，触发了访客服务的限流保护（对应 HTTP 429）。 */
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    /** 【作用与原理】下游微服务暂时连不上或断路器已打开，触发了降级处理（对应 HTTP 503，供 AI 分身与管理后台使用）。 */
    DOWNSTREAM_UNAVAILABLE(503, "下游微服务暂时不可用，已触发降级"),
    /** 【作用与原理】发生未预料的系统级异常时使用的通用错误码（对应 HTTP 500，避免把服务器内部堆栈直接暴露给外部用户）。 */
    INTERNAL_ERROR(500, "服务器内部异常");

    // =========================================================================
    // 【分区】不可变字段与枚举构造器
    // =========================================================================

    // 数字错误码（同时用来决定 HTTP 响应状态码，并写入返回 JSON 的 `code` 字段）
    private final int code;
    // 当业务代码没有传入自定义错误文案时使用的默认中文提示
    private final String defaultMessage;

    // 【规则级别】[框架强制] Java 语法规定枚举的构造器天然是私有的，禁止外部通过 `new ErrorCode(...)` 额外创建新实例。
    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
