package me.eneisyou.ja_lib_common.exception;

import lombok.Getter;

/**
 * 【文件定位】统一业务异常类（ja_lib_common/.../exception/BusinessException.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 异常定义层（不含任何 Spring 依赖）。
 * - 【作用与原理】
 *   当业务服务层遇到“可以预料的业务失败”（例如“查询的项目不存在”、“提交的项目 slug 已重复”、“触发访客限流”）时，
 *   直接 {@code throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在")} 即可，不用在 Controller 和 Service 之间
 *   层层写 {@code if/else} 返回错误对象。
 *   同时，本类特意继承自非受检异常 {@link RuntimeException} 而不是受检异常 {@link Exception}，有两个关键原因：
 *   1. Spring 的 {@code @Transactional} 声明式事务默认只在遇到 {@code RuntimeException} 或 {@code Error} 时自动回滚数据库修改，
 *      如果继承受检异常，一旦忘记写 {@code rollbackFor} 就会导致数据只写了一半却意外提交；
 *   2. 调用链上的每个方法都不用被迫在签名后面声明 {@code throws BusinessException}，代码更干净，也方便在 Lambda 表达式中使用。
 * - 【规则级别】[工程规范] 在 Spring 后端项目中，自定义业务异常统一继承 {@code RuntimeException} 是通行做法。
 * - 【调用链路】
 *   <ul>
 *     <li>抛出方：全部 8 个微服务中的业务服务层（如 {@code ResumeService}、{@code VisitorService}、{@code TwinChatService}）；</li>
 *     <li>捕获方：{@code sp_lib_config/.../web/GlobalExceptionHandler#handleBusinessException} 自动拦截并转换成统一的 JSON 错误返回；</li>
 *     <li>前端处理方：前端 {@code da_pkg_common/.../client/flsp_api_client.dart} 解析出对应的 {@code code} 和 {@code message} 并抛出 {@code ApiException}。</li>
 *   </ul>
 */
// 【注解】@Getter（来自 Lombok）：在编译阶段自动为当前类的字段（这里只有 `code`）生成 `public int getCode()` 方法。
// 【作用与原理】Lombok 通过 Java 编译期注解处理器直接把方法写进 `.class` 字节码文件，程序运行时没有任何反射开销。
// 【规则级别】[工程规范] 异常对象创建后错误码不应再被中途篡改，因此这里只贴 `@Getter`，绝对不贴 `@Setter` 或 `@Data`。
// 【调用链路】`sp_lib_config/.../web/GlobalExceptionHandler#handleBusinessException` 会调用 `ex.getCode()` 来决定返回哪个 HTTP 状态码。
@Getter
public class BusinessException extends RuntimeException {

    // =========================================================================
    // 【分区】异常状态字段
    // =========================================================================

    /**
     * 【作用与原理】保存结构化的业务错误码（数值与 {@link ErrorCode#getCode()} 以及 HTTP 状态码保持一致）。
     */
    private final int code;

    // =========================================================================
    // 【分区】三种常用构造器（标准默认提示、自定义详细提示、转发下游状态码）
    // =========================================================================

    /**
     * 【作用与原理】直接使用标准错误码枚举和它的默认中文提示语创建业务异常。
     */
    public BusinessException(ErrorCode errorCode) {
        // 把枚举里预设的默认中文提示传给父类 RuntimeException 保存为异常消息
        super(errorCode.getDefaultMessage());
        this.code = errorCode.getCode();
    }

    /**
     * 【作用与原理】复用标准错误码的数值，但换成带有具体业务上下文的提示语（例如 {@code "项目不存在: flsp-3d"}）。
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    /**
     * 【作用与原理】直接用数字错误码和错误提示构造异常，常用于网关或管理后台把下游微服务返回的错误原样转抛给上层。
     */
    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
