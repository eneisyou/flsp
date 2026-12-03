package me.eneisyou.sp_lib_config.web;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 【L1 文件定位】全系统 REST API 全局异常拦截与标准化包装器
 * <p>
 * - 职责：集中捕获 Controller/Service 抛出的业务异常、参数校验异常、JSON 解析异常与未知系统异常，
 *   统一转为带有准确 HTTP Status 与 {@link ApiResponse} JSON 结构的响应，避免把丑陋的 Whitelabel 堆栈泄露给前端。
 * - 上下游引用：
 *   <ul>
 *     <li>自动装配：{@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration#globalExceptionHandler}；</li>
 *     <li>上游抛出方：{@code ResumeService} / {@code VisitorService} / Bean Validation / Jackson 3；</li>
 *     <li>下游解析方：前端 {@code da_pkg_common/.../FlspApiClient} 拦截器解析 {@code code} 与 {@code message}。</li>
 *   </ul>
 */
// 【注解】@Slf4j：Lombok 日志门面注入注解，为本类生成 SLF4J `log` 静态实例，供兜底异常打印完整堆栈。
// 【性质】[生产规范] 便于在云端日志中心按 path 与 traceId 快速回溯 500 故障根因。
@Slf4j
// 【注解】@RestControllerAdvice：Spring MVC 全局 REST 异常增强切面注解（组合了 @ControllerAdvice + @ResponseBody）。
// 【原理/关键作用域隔离】为什么必须显式限定 `annotations = RestController.class`？
//   因为本仓库既有返回 JSON 的 REST 服务（resume/visitor/twin），也有返回 HTML 页面的 Thymeleaf SSR 后台
//   （sp_svc_admin 的普通 @Controller）！若不限定，SSR 后台表单异常也会被强行转为 JSON 而破坏错误页渲染。
// 【性质】[混合 REST + SSR 架构必避坑]
// 【联动】由 WebCommonAutoConfiguration 自动装配，全局兜底各微服务 @RestController 的全部异常。
@RestControllerAdvice(annotations = RestController.class)
public class GlobalExceptionHandler {

    // =========================================================================
    // 【L2 分区一：可预期业务异常（BusinessException -> 精准 4xx/503）】
    // =========================================================================

    /**
     * 【作用】处理所有可预期的业务异常（如资源不存在 404、重复提交 400、触发限流 429）。
     * 【原理】使用 Java 21/25 现代 {@code switch} 表达式精准映射业务码与 HTTP 状态码，
     *         同时保证 HTTP Status 与 JSON 内的 {@code code} 语义一致（RESTful 最佳实践）。
     */
    // 【注解】@ExceptionHandler：Spring MVC 异常路由注解，声明当前方法专门拦截并处理指定类型的异常（此处为 BusinessException）。
    // 【原理】DispatcherServlet 捕获异常后委托 ExceptionHandlerExceptionResolver 按异常继承树“最具体子类优先”匹配对应方法。
    // 【性质】[Spring MVC 规范] 返回 `ResponseEntity<ApiResponse<Void>>` 以同时精确控制 HTTP 状态码与 JSON 响应体。
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(
            BusinessException ex,
            HttpServletRequest request
    ) {
        // 从请求头透传全链路追踪 ID，方便前端报错弹窗与后端日志关联排查
        String traceId = request.getHeader("X-Trace-Id");
        // 将结构化业务错误码映射为等价的标准 HTTP 状态码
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
        return ResponseEntity.status(status)
                .body(ApiResponse.error(ex.getCode(), ex.getMessage(), traceId));
    }

    // =========================================================================
    // 【L2 分区二：入参校验与 JSON 反序列化异常（统一转 HTTP 400）】
    // =========================================================================

    /**
     * 【作用】处理 {@code @Valid} / {@code @Validated} 触发的 Jakarta Bean Validation 参数校验失败。
     * 【原理】从 {@link MethodArgumentNotValidException#getBindingResult()} 聚合所有字段的中文提示文案，
     *         用分号拼接后一次性告知前端，避免用户改完一个字段再报下一个的糟糕体验。
     */
    // 【注解】@ExceptionHandler：拦截 @Valid 触发的字段校验异常，聚合并返回 400 校验错误列表
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        // Stream 流水线：提取全部失败字段上的注解 message（如“项目标题不能为空”）并以分号拼接
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        String traceId = request.getHeader("X-Trace-Id");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.BAD_REQUEST.getCode(), detail, traceId));
    }

    /**
     * 【作用】处理客户端发送非法 JSON、类型不匹配或必填基本类型字段缺失时的反序列化错误。
     * 【原理/Spring Boot 4 + Jackson 3 关键变化】
     *   Spring Boot 4 默认升级到 Jackson 3，对基本类型（如 {@code int} / {@code boolean}）收到 {@code null}
     *   或字段类型不匹配时更加严格，会直接抛出 {@link HttpMessageNotReadableException}；
     *   显式拦截并返回 400（而不是落入下方 500 兜底），才能准确区分「客户端传错参」与「服务端故障」。
     * 【性质】[Spring Boot 4 生产规范]
     */
    // 【注解】@ExceptionHandler：拦截 Jackson 3 请求体 JSON 反序列化失败异常，明确返回 HTTP 400 而非 500
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableMessage(
            HttpMessageNotReadableException ex,
            HttpServletRequest request
    ) {
        String traceId = request.getHeader("X-Trace-Id");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.BAD_REQUEST.getCode(), "请求体 JSON 格式错误或缺少必填字段", traceId));
    }

    // =========================================================================
    // 【L2 分区三：未知系统异常最终安全兜底（服务端留痕 + 客户端脱敏 500）】
    // =========================================================================

    /**
     * 【作用】最终兜底处理器：拦截所有未预料的运行时异常（如数据库连接瞬断、空指针）。
     * 【性质】[安全强制规范] 服务端日志打印完整异常堆栈便于排查，但返回给外部客户端的响应体
     *         必须脱敏为通用文案“服务繁忙，请稍后再试”，绝不能把 SQL 语句、类名或内网 IP 暴露给前端！
     */
    // 【注解】@ExceptionHandler：按最低优先级兜底拦截其余所有未捕获 Exception，防止 Whitelabel 错误与内部堆栈泄露
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request
    ) {
        String traceId = request.getHeader("X-Trace-Id");
        // 服务端 ERROR 级别日志保留完整异常对象 ex（打印全量堆栈供运维排查）
        log.error("[GlobalExceptionHandler] path={} traceId={} error={}",
                request.getRequestURI(), traceId, ex.getMessage(), ex);
        // 对外仅返回脱敏后的统一 500 错误信封
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ErrorCode.INTERNAL_ERROR.getCode(), "服务繁忙，请稍后再试", traceId));
    }
}
