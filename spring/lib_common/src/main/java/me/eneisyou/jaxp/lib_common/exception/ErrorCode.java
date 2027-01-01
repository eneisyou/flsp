package me.eneisyou.jaxp.lib_common.exception;

// 导入 Lombok @Getter 注解，在编译期为枚举字段自动生成只读读取方法
import lombok.Getter;

/**
 * 【文件定位】全后端统一业务错误码枚举（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/ErrorCode.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 错误码字典层（零 Spring 依赖）。
 * - 【作用与原理】
 *   把全系统可预期的业务错误收口为有限个强类型枚举常量，消除代码里四处散落的魔法数字（如裸写 {@code 404}、{@code 409}、{@code 429}）。
 *   每个枚举项同时绑定一个数字错误码（与 HTTP 状态码对齐）和一句兜底中文提示语。
 * - 【多对多关联文件】
 *   - 直接消费方：spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/exception/BusinessException.java
 *   - HTTP 响应组装方：spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java
 *   - 抛出错误码的各业务 Service：svc_resume_*、svc_visitor_*、svc_twin_*
 *   - 前端对应错误解析：react/lib_common/src/data/model/apiException.js 与 react/lib_common/src/data/client/jaxpApiClient.js
 */
// 【注解】@Getter（来自 Lombok）：
//   - 效果：编译期自动生成 public int getCode() 和 public String getDefaultMessage() 两个只读方法；
//   - 等效写法：等效于手写两个 getter 方法；
//   - 为什么严禁在枚举上贴 @Setter 或 @Data：Java 枚举常量是全局单例且不可变，贴 @Setter 会破坏单例状态安全，
//     贴 @Data 还会试图生成 equals/hashCode 与 java.lang.Enum 中被 final 锁死的同名方法冲突导致告警或报错。
@Getter
public enum ErrorCode {

    // =========================================================================
    // 【分区】一、标准业务错误码枚举常量（数值与标准 HTTP 状态码一一对应）
    // =========================================================================

    /**
     * 【作用与原理】客户端参数格式错误、Bean Validation 校验失败或唯一键冲突（对应 HTTP 400）。
     */
    BAD_REQUEST(400, "请求参数校验失败"),
    /**
     * 【作用与原理】访问受保护资源时未登录，或认证令牌/Session 已过期（对应 HTTP 401）。
     */
    UNAUTHORIZED(401, "未登录或凭证已失效"),
    /**
     * 【作用与原理】已认证身份但账号权限不足，或入站云事件推送令牌校验不通过（对应 HTTP 403）。
     */
    FORBIDDEN(403, "无权限访问该资源"),
    /**
     * 【作用与原理】按主键 ID 或项目 slug 未查询到目标记录（对应 HTTP 404）。
     */
    NOT_FOUND(404, "目标资源不存在"),
    /**
     * 【作用与原理】并发更新同一记录时触发乐观锁版本号冲突（对应 HTTP 409，供 JPA {@code @Version} 与 MyBatis <code>WHERE version = #{version}</code> 使用）。
     */
    CONFLICT(409, "数据已被其他请求修改，请刷新页面后重试"),
    /**
     * 【作用与原理】单访客短时间内提交过于频繁，触发限流保护（对应 HTTP 429）。
     */
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),
    /**
     * 【作用与原理】关联业务模块、托管中间件或外部大模型暂时不可用并触发熔断/降级（对应 HTTP 503）。
     */
    DOWNSTREAM_UNAVAILABLE(503, "下游模块或外部依赖暂时不可用，已触发降级"),
    /**
     * 【作用与原理】兜底系统级未预期异常错误码（对应 HTTP 500，防止向客户端暴露内部异常堆栈）。
     */
    INTERNAL_ERROR(500, "服务器内部异常");

    // =========================================================================
    // 【分区】二、不可变字段与枚举私有构造器
    // =========================================================================

    // 作用：保存数字错误码（用于设置 HTTP 响应状态码及填充 ApiResponse.code 字段）
    private final int code;
    // 作用：保存业务层未传自定义消息时的默认中文错误提示（用于填充 ApiResponse.message 字段）
    private final String defaultMessage;

    // 作用：枚举实例初始化构造器，在类加载时仅由上方 8 个常量各调用一次。
    // 【规则级别】《框架强制》 Java 语法规定枚举构造器默认且只能是 private（写 private 与省略修饰符完全等效，禁止写成 public）。
    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
