package me.eneisyou.jaxp.lib_common.exception;

// 导入 Lombok @Getter 注解，在编译期为本类字段生成只读 getter 方法
import lombok.Getter;

/**
 * 【文件定位】全后端统一业务异常类（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 业务异常模型层（零 Spring 依赖）。
 * - 【作用与原理】
 *   当业务层遇到预期内的业务失败（如“资源不存在 404”、“乐观锁版本冲突 409”、“限流 429”）时，
 *   直接抛出本异常，交给全局异常处理器统一转换为标准 JSON 错误响应，省去在 Service 和 Controller 之间层层判断返回码。
 *   本类刻意继承非受检异常 {@link RuntimeException} 而不是受检异常 {@link Exception}：
 *   1. Spring {@code @Transactional} 默认只对 {@code RuntimeException} 与 {@code Error} 自动回滚数据库事务，继承 {@code RuntimeException} 可防止忘写 {@code rollbackFor} 导致数据半提交；
 *   2. 方法签名无需层层声明 {@code throws BusinessException}，也便于在 Java Stream / Lambda 中直接抛出。
 * - 【多对多关联文件】
 *   - 依赖错误码定义：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/ErrorCode.java
 *   - 抛出本异常的业务层：
 *     - spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java
 *     - spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java
 *     - svc_twin_{vt,r4j}/.../service/TwinChatService.java
 *   - 全局捕获与 HTTP 转换方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java 中的 handleBusinessException()
 *   - 前端对应异常类：react/lib_common/src/data/model/apiException.js（ApiException）
 * - 【规则级别】《工程规范》 Spring 项目中的自定义业务异常统一继承 RuntimeException。
 */
// 【注解】@Getter（来自 Lombok）：
//   - 效果：编译期自动生成 public int getCode() 方法（异常消息 getMessage() 已由父类 Throwable 提供），运行期零反射开销；
//   - 等效写法：完全等效于在类体内手写 `public int getCode() { return this.code; }`；
//   - 为什么只贴 @Getter 不贴 @Data：异常对象创建后错误码不可修改（final），且 @Data 会生成不必要的 equals/hashCode/toString 覆写父类 Throwable 行为。
@Getter
public class BusinessException extends RuntimeException {

    // =========================================================================
    // 【分区】一、不可变业务错误码字段
    // =========================================================================

    /**
     * 【作用与原理】保存结构化数字错误码（数值与 {@link ErrorCode} 的 {@code getCode()} 及 HTTP 响应状态码一一对应），
     * 被 {@code spring/lib_config/.../web/GlobalExceptionHandler.java} 的 {@code handleBusinessException()} 读取并决定 HTTP 状态码。
     */
    private final int code;

    // =========================================================================
    // 【分区】二、三种重载构造器（满足默认文案、定制上下文文案与透传数字错误码场景）
    // =========================================================================

    /**
     * 【作用与原理】使用 {@link ErrorCode} 枚举预设的数字码与默认中文提示构造业务异常。
     * 【参数】errorCode 标准错误码枚举项。
     */
    public BusinessException(ErrorCode errorCode) {
        // 调用父类 RuntimeException(String message) 保存默认中文错误文案（后续通过 getMessage() 读取）
        super(errorCode.getDefaultMessage());
        // 记录对应的数字错误码（后续通过 Lombok 生成的 getCode() 读取）
        this.code = errorCode.getCode();
    }

    /**
     * 【作用与原理】复用标准错误码的数字值，但替换为带具体业务上下文的提示文案（例如 {@code "项目不存在: jaxp-3d"}）。
     * 【参数】errorCode 标准错误码枚举项；message 面向调用方的具体错误说明。
     */
    public BusinessException(ErrorCode errorCode, String message) {
        // 将自定义详细中文错误说明存入父类 Throwable.detailMessage
        super(message);
        // 保留枚举对应的标准状态码数字
        this.code = errorCode.getCode();
    }

    /**
     * 【作用与原理】直接通过数字状态码和提示文案构造异常，适用于网关、管理台或外部适配器透传非枚举自定义状态码。
     * 【参数】code HTTP/业务数字错误码；message 错误说明。
     */
    public BusinessException(int code, String message) {
        // 保存错误提示信息
        super(message);
        // 保存原始数字状态码
        this.code = code;
    }
}
