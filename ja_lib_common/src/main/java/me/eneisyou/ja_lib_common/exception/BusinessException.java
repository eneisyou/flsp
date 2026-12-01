package me.eneisyou.ja_lib_common.exception;

import lombok.Getter;

/**
 * 【L1 文件定位】统一非受检业务异常基类（纯 Java，零 Spring 依赖）
 * <p>
 * - 职责：在 Service 层遇到可预期的业务校验失败（如“项目 slug 已存在”、“触发限流”）时直接抛出，
 *   无需在 Controller 中层层写 {@code if/else} 返回错误码。
 * - 上下游引用：
 *   <ul>
 *     <li>抛出方：{@code ResumeService}、{@code VisitorService} 等业务服务；</li>
 *     <li>捕获方：{@code sp_lib_config/.../GlobalExceptionHandler#handleBusinessException} 自动拦截并转成统一 JSON；</li>
 *     <li>事务联动：因继承自 {@link RuntimeException}，Spring {@code @Transactional} 默认遇到本异常即自动回滚数据库事务！</li>
 *   </ul>
 */
// 【注解】@Getter：Lombok 编译期注解，自动为全部实例字段（此处仅 code）生成 public getter（getCode()）。
// 【原理】Lombok 通过 javac 注解处理器（APT）在编译期修改抽象语法树（AST）注入字节码，运行期零反射开销。
// 【性质】[生产规范] 异常对象的业务码应在构造后保持只读不可变，因此仅使用 @Getter 而绝不提供 @Setter。
// 【联动】供 sp_lib_config/.../GlobalExceptionHandler#handleBusinessException 读取错误码并映射 HTTP Status。
@Getter
// 【原理/为什么继承 RuntimeException 而不是 Exception？】
// 1) Spring `@Transactional` 默认只对 RuntimeException（非受检异常）和 Error 回滚，受检 Exception 不会自动回滚；
// 2) 避免上层调用链每个方法签名被迫声明 `throws BusinessException` 污染接口与 Lambda 表达式。
// 【性质】[Spring 企业开发最佳实践]
public class BusinessException extends RuntimeException {

    // =========================================================================
    // 【L2 异常状态字段】
    // =========================================================================

    /**
     * 【作用】结构化业务错误码（与 {@link ErrorCode#getCode()} 及 HTTP 状态码语义一致）。
     */
    private final int code;

    // =========================================================================
    // 【L2 构造器重载（覆盖标准码、自定义提示与跨服务错误码透传三种场景）】
    // =========================================================================

    /**
     * 【作用】使用标准错误码及其默认提示文案构造异常。
     */
    public BusinessException(ErrorCode errorCode) {
        // 将枚举默认中文提示传递给 RuntimeException.detailMessage
        super(errorCode.getDefaultMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 【作用】复用标准错误码，但覆盖为更精准的上下文提示（如 "项目不存在: flsp-3d"）。
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    /**
     * 【作用】支持透传下游微服务返回的自定义错误码（用于跨服务 @HttpExchange 转发场景）。
     */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
