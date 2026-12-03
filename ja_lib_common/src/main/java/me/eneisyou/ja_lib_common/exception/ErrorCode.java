package me.eneisyou.ja_lib_common.exception;

import lombok.Getter;

/**
 * 【L1 文件定位】全系统标准业务错误码枚举（HTTP 语义对齐）
 * <p>
 * - 职责：将常见业务失败原因收敛为有限的强类型枚举常量，杜绝在业务代码中到处散落魔法数字（如 404、429）。
 * - 上下游引用：
 *   <ul>
 *     <li>被 {@link BusinessException} 构造器消费；</li>
 *     <li>被 {@code sp_lib_config/.../GlobalExceptionHandler} 按 {@code code} 映射为对应的 HTTP Status，
 *         并封装为 {@link me.eneisyou.ja_lib_common.model.ApiResponse} 返回给前端；</li>
 *     <li>前端 {@code da_pkg_common/lib/src/model/api_exception.dart} 解析同款 {@code code} 与 {@code message}。</li>
 *   </ul>
 */
// 【注解】@Getter：Lombok 编译期注解，自动为枚举字段（code、defaultMessage）生成 getCode() / getDefaultMessage()。
// 【原理】Java 枚举天然不可变且由 JVM 单例管理，若误用 @Data 会试图生成 setter 并覆写已由 Enum 锁死的 equals/hashCode，引发编译警告或反模式。
// 【性质】[Lombok 最佳实践] 枚举类只允许使用 @Getter，严禁加 @Setter 或 @Data。
// 【联动】供 BusinessException 构造器与 GlobalExceptionHandler 提取标准状态码和默认错误提示。
@Getter
public enum ErrorCode {

    // =========================================================================
    // 【L2 标准错误码枚举常量（与 RESTful HTTP 状态码语义 1:1 对齐）】
    // =========================================================================

    /** 【作用】客户端入参格式、校验或业务唯一约束冲突（映射 HTTP 400） */
    BAD_REQUEST(400, "请求参数校验失败"),
    /** 【作用】未登录或会话/Token 已过期（映射 HTTP 401） */
    UNAUTHORIZED(401, "未登录或凭证已失效"),
    /** 【作用】已认证但角色或权限不足（映射 HTTP 403） */
    FORBIDDEN(403, "无权限访问该资源"),
    /** 【作用】按 ID / slug 查询目标资源不存在（映射 HTTP 404） */
    NOT_FOUND(404, "目标资源不存在"),
    /** 【作用】并发修改导致乐观锁版本号冲突或资源状态冲突（映射 HTTP 409，供 JPA @Version 与 MyBatis CAS SQL 乐观锁使用） */
    CONFLICT(409, "数据已被其他请求修改，请刷新页面后重试"),
    /** 【作用】触发访客限流或并发保护阈值（映射 HTTP 429，由 sp_svc_visitor 抛出） */
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    /** 【作用】下游微服务宕机或熔断器开启（映射 HTTP 503，由 sp_svc_twin / sp_svc_admin 降级场景使用） */
    DOWNSTREAM_UNAVAILABLE(503, "下游微服务暂时不可用，已触发降级"),
    /** 【作用】未预期系统异常兜底错误码（映射 HTTP 500，隐藏内部堆栈细节防止信息泄露） */
    INTERNAL_ERROR(500, "服务器内部异常");

    // =========================================================================
    // 【L2 不可变状态字段与枚举私有构造器】
    // =========================================================================

    // 数值错误码（同时作为 HTTP Status 映射依据与 ApiResponse.code）
    private final int code;
    // 未指定自定义消息时的兜底中文错误文案
    private final String defaultMessage;

    // 【性质】[Java 语法强制] 枚举构造器隐式为 private，不允许外部通过 new 实例化。
    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
