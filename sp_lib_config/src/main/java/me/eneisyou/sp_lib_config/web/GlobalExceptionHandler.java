package me.eneisyou.sp_lib_config.web;

// 导入 Servlet HTTP 请求对象，用于提取上游透传的 X-Trace-Id 请求头与当前请求路径 URI
import jakarta.servlet.http.HttpServletRequest;
// 导入 Lombok 日志注解，编译期自动生成 SLF4J Logger 字段 log
import lombok.extern.slf4j.Slf4j;
// 导入纯 Java 公共契约库中的统一业务异常、错误码枚举与响应外层包装
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.ja_lib_common.model.ApiResponse;
// 导入 Spring HTTP 状态码、响应实体与 JSON 解析失败异常
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
// 导入参数校验字段错误模型与 @Valid 校验失败异常
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
// 导入 Spring MVC 异常捕获注解、REST 控制器标记注解与全局增强器注解
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// 导入 Stream 收集器，用于将多个字段校验错误文案用分号拼成一条完整提示
import java.util.stream.Collectors;

/**
 * 【文件定位】全局 REST 接口异常统一拦截处理器（sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java）
 *
 * - 所属层级：后端基础设施公共库 -&gt; Web 控制层全局异常处理组件。
 * - 【作用与原理】
 *   统一接管双静态模块化单体（{@code sp_app_flsp_mybatis} / {@code sp_app_flsp_jpa}）中所有 {@code @RestController} 抛出的 4 类异常
 *   （可预期业务异常、{@code @Valid} 校验失败、损坏 JSON 解析失败、未知系统异常），自动映射精确的 HTTP 状态码并包装为统一
 *   {@link ApiResponse} JSON，既免去每个控制器重复写 {@code try/catch}，又杜绝向公网泄露内部异常堆栈。
 * - 【多对多关联文件】
 *   - 注册入口：sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/autoconfigure/WebCommonAutoConfiguration.java 中的 globalExceptionHandler()
 *     （本类刻意不贴 {@code @Component}，由自动配置类按 {@code @ConditionalOnMissingBean} 条件装配）
 *   - 被拦截的全部 REST 控制器：
 *     - sp_svc_resume_{mybatis,jpa}/.../controller/ResumeController.java
 *     - sp_svc_visitor_{mybatis,jpa}/.../controller/VisitorController.java 与 VisitorEventPushController.java
 *     - sp_svc_twin_{vt,r4j}/.../controller/TwinController.java
 *   - 前端对应错误解析方：js_lib_common/src/data/client/flspApiClient.js（解析 {@code code}/{@code message} 为 {@code ApiException}）
 *   - 单元测试验证：sp_lib_config/vmodel/d_put/java/me/eneisyou/sp_lib_config/AutoConfigurationTest.java 中的 shouldMapExceptionsToStandardApiResponses()
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志记录器 log，用于未知系统异常时记录完整堆栈。
@Slf4j
// 【注解】@RestControllerAdvice(annotations = RestController.class)（来自 Spring MVC）：
//   - 效果：声明一个全局 REST 异常切面增强器，方法返回值直接通过 Jackson 序列化为 JSON 响应体。
//   - 等效写法：底层本身是一个组合注解，完全等效于同时贴 @ControllerAdvice(annotations = RestController.class) + @ResponseBody。
//   - 为什么必须加 annotations = RestController.class 限定：
//     同一单体进程里除了返回 JSON 的 @RestController 外，还有返回 Thymeleaf HTML 网页的管理台控制器
//     （sp_svc_admin_{vendor,vanilla}/.../controller/*，贴的是普通 @Controller）。
//     如果不加此限定，管理台渲染 HTML 出错时也会被本类强行改写成 JSON 响应，破坏网页错误提示流程！
// 【规则级别】《框架强制》 同一进程混排 REST 接口与 SSR 网页控制器时，必须按控制器注解做作用域隔离。
@RestControllerAdvice(annotations = RestController.class)
public class GlobalExceptionHandler {

    // =========================================================================
    // 【分区】一、可预期业务异常拦截（BusinessException -> 精确 4xx / 503 HTTP 状态码）
    // =========================================================================

    /**
     * 【作用与原理】拦截业务层主动抛出的 {@link BusinessException}（如 404 不存在、409 乐观锁冲突、429 限流、503 降级），
     * 通过 Java 25 {@code switch} 表达式映射标准 HTTP 状态码并原样透传请求头中的 {@code X-Trace-Id}。
     */
    // 【注解】@ExceptionHandler(BusinessException.class)（来自 Spring MVC）：
    //   - 效果：声明本方法专门捕获 BusinessException 及其子类；Spring 按“最具体异常类型优先”原则路由，
    //     因此 BusinessException 会优先命中这里，不会落入最下方 Exception.class 兜底方法。
    //   - 等效写法：因为方法第一个参数已经是 BusinessException，省略括号里的参数写成 @ExceptionHandler 同样生效，
    //     但显式写出 BusinessException.class 可读性更直观。
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(
            // 【参数】业务层主动抛出的可预期业务异常（来自 `ja_lib_common/.../exception/BusinessException.java`），携带精确数字错误码与面向用户的中文说明
            BusinessException ex,
            // 【参数】当前 HTTP 请求对象（由 Spring MVC 自动注入），用于读取上游透传的 `X-Trace-Id` 链路追踪头
            HttpServletRequest request
    ) {
        // 读取上游传入的链路追踪请求头（若未传则为 null，序列化时被 ApiResponse 的 @JsonInclude(NON_NULL) 自动省略）
        String traceId = request.getHeader("X-Trace-Id");
        // 将数字业务错误码精确转换为 Spring HttpStatus 枚举，未列出的兜底为 500
        HttpStatus status = switch (ex.getCode()) {
            case 400 -> HttpStatus.BAD_REQUEST;
            case 401 -> HttpStatus.UNAUTHORIZED;
            case 403 -> HttpStatus.FORBIDDEN;
            case 404 -> HttpStatus.NOT_FOUND;
            case 409 -> HttpStatus.CONFLICT;
            case 429 -> HttpStatus.TOO_MANY_REQUESTS;
            case 503 -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        // 返回带精确 HTTP 状态码与统一 ApiResponse 错误 JSON 的响应实体
        return ResponseEntity.status(status)
                .body(ApiResponse.error(ex.getCode(), ex.getMessage(), traceId));
    }

    // =========================================================================
    // 【分区】二、@Valid 参数校验失败与损坏 JSON 解析失败（统一返回 HTTP 400）
    // =========================================================================

    /**
     * 【作用与原理】拦截 Controller 参数贴 {@code @Valid} / {@code @Validated} 后校验失败抛出的 {@link MethodArgumentNotValidException}，
     * 将所有不合法字段上的中文 {@code message} 用分号一次性合并返回，方便前端一次性提示用户修正全部字段。
     */
    // 【注解】@ExceptionHandler(MethodArgumentNotValidException.class)：专门处理 Jakarta Bean Validation 参数绑定校验失败异常。
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            // 【参数】Controller 入参 `@Valid` 校验失败时由 Spring MVC 抛出的异常，内含 `BindingResult` 全部字段级错误列表
            MethodArgumentNotValidException ex,
            // 【参数】当前 HTTP 请求对象（由 Spring MVC 自动注入），用于读取 `X-Trace-Id` 并回填到统一错误 JSON
            HttpServletRequest request
    ) {
        // 从 BindingResult 取出全部字段级错误，提取每个注解（@NotBlank/@Size/@Email/@Min/@Max/@Pattern）的 message 并用 "; " 拼接
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        String traceId = request.getHeader("X-Trace-Id");
        // 固定返回 HTTP 400 Bad Request
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.BAD_REQUEST.getCode(), detail, traceId));
    }

    /**
     * 【作用与原理】拦截客户端发送语法损坏的 JSON、字段类型不匹配，或必填基本类型字段传 {@code null} 导致的反序列化异常，
     * 明确返回 HTTP 400 而不是落入 500 触发服务端告警误报（Spring Boot 4 升级 Jackson 3 后对基本类型反序列化校验更严格）。
     */
    // 【注解】@ExceptionHandler(HttpMessageNotReadableException.class)：专门处理 HTTP 请求体反序列化读取失败异常。
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableMessage(
            // 【参数】Jackson 3 反序列化 HTTP JSON 请求体失败（语法损坏、类型不匹配或基本类型缺省为 null）时抛出的异常
            HttpMessageNotReadableException ex,
            // 【参数】当前 HTTP 请求对象（由 Spring MVC 自动注入），用于提取 `X-Trace-Id`
            HttpServletRequest request
    ) {
        String traceId = request.getHeader("X-Trace-Id");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.BAD_REQUEST.getCode(), "请求体 JSON 格式错误或缺少必填字段", traceId));
    }

    // =========================================================================
    // 【分区】三、未预期系统异常的最终安全兜底（服务端留全量堆栈 + 对外脱敏返回 HTTP 500）
    // =========================================================================

    /**
     * 【作用与原理】兜底接住前面未覆盖的所有未知异常（如数据库瞬断、空指针等）：
     * 服务端用 {@code log.error} 打印完整堆栈便于运维排查，对外只返回固定脱敏文案“服务繁忙，请稍后再试”，严禁泄露 SQL、类名或内网地址。
     */
    // 【注解】@ExceptionHandler(Exception.class)：最低优先级兜底异常处理器，匹配所有未被上方具体处理器接住的 Exception 子类。
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(
            // 【参数】未被上方具体处理器捕获的未知运行时或受检异常（完整堆栈仅在服务端 `log.error` 打印，绝不暴露给公网客户端）
            Exception ex,
            // 【参数】当前 HTTP 请求对象（由 Spring MVC 自动注入），用于记录出错 URI 与透传 `X-Trace-Id`
            HttpServletRequest request
    ) {
        String traceId = request.getHeader("X-Trace-Id");
        // 最后一个参数传入 ex 会让 SLF4J/Logback 输出完整异常调用栈，同时记录请求路径与 traceId 方便关联检索
        log.error("[GlobalExceptionHandler] path={} traceId={} error={}",
                request.getRequestURI(), traceId, ex.getMessage(), ex);
        // 对外返回脱敏后的 HTTP 500 统一 JSON 响应
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ErrorCode.INTERNAL_ERROR.getCode(), "服务繁忙，请稍后再试", traceId));
    }
}
