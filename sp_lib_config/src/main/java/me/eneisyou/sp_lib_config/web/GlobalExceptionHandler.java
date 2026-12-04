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
 * 【文件定位】全局 REST 接口异常统一拦截处理器（sp_lib_config/.../web/GlobalExceptionHandler.java）
 * <p>
 * - 所属层级：后端基础设施公共库 -> Web 控制层全局异常处理组件。
 * - 【作用与原理】
 *   当任意微服务的 {@code @RestController} 链路中抛出业务异常、参数校验异常、JSON 格式解析异常或未预料的系统异常时，
 *   Spring MVC 会自动把异常交给本类对应的 {@code @ExceptionHandler} 方法处理，统一包装成带有准确 HTTP 状态码和
 *   {@link ApiResponse} 结构的 JSON 返回给调用方，避免直接把难看的默认报错页面或敏感服务器堆栈暴露出去。
 * - 【依赖来源】
 *   本类没有贴 {@code @Component}，而是由 {@link me.eneisyou.sp_lib_config.autoconfigure.WebCommonAutoConfiguration#globalExceptionHandler()}
 *   通过 {@code @Bean} 条件装配进全部 8 个微服务的 Spring 容器。
 * - 【数据流向】
 *   Controller / Service 抛出异常 → Spring MVC {@code DispatcherServlet} 捕获并转交本类 →
 *   按异常类型匹配最具体的 {@code @ExceptionHandler} 方法 → 读出请求头 {@code X-Trace-Id} 并包装成 {@code ResponseEntity<ApiResponse<Void>>} →
 *   序列化为 JSON 返回前端 {@code FlspApiClient} 翻译成 {@code ApiException}。
 */
// 【注解】@Slf4j（来自 Lombok）：编译期自动生成静态日志对象 `log`，供下方兜底异常处理记录完整的服务端堆栈信息。
@Slf4j
// 【注解】@RestControllerAdvice(annotations = RestController.class)（来自 Spring MVC）：
//   全局 REST 异常增强器（等价于 `@ControllerAdvice` + `@ResponseBody`），返回值会自动转为 JSON。
// 【避坑提醒】这里必须显式写上 `annotations = RestController.class` 限定拦截范围！
//   因为本仓库里既有返回 JSON 的 REST 微服务（简历、访客、AI 分身），也有返回 Thymeleaf HTML 网页的管理后台
//   （`sp_svc_admin_vendor` 和 `sp_svc_admin_vanilla` 用的是普通 `@Controller`）。
//   如果不做这个限定，管理后台渲染 HTML 页面时一旦出错，也会被本类强行改成返回一串 JSON 文本，破坏后台网页错误提示体验！
// 【规则级别】[框架强制] 在同一套公共库同时服务 REST 接口和 SSR 网页后台的架构中，必须按控制器注解做作用域隔离。
@RestControllerAdvice(annotations = RestController.class)
public class GlobalExceptionHandler {

    // =========================================================================
    // 【分区】一、可预期的业务异常（BusinessException -> 精确对应 4xx / 503）
    // =========================================================================

    /**
     * 【作用与原理】拦截业务服务层主动抛出的 {@link BusinessException}（如找不到项目 404、乐观锁版本冲突 409、限流 429），
     * 用 Java 25 的 {@code switch} 表达式把业务错误码精确转换成同义的标准 HTTP 状态码返回。
     */
    // 【注解】@ExceptionHandler(BusinessException.class)（来自 Spring MVC）：声明本方法专门处理 `BusinessException` 及其子类。
    // 【作用与原理】Spring 的异常解析器会按“最具体的异常子类优先”规则路由，所以 `BusinessException` 会优先命中本方法，而不会落入最下面的 `Exception` 兜底方法。
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(
            BusinessException ex,
            HttpServletRequest request
    ) {
        // 读取上游传入的链路追踪编号并原样带回响应，方便前后端对照同一条日志排查问题
        String traceId = request.getHeader("X-Trace-Id");
        // 把业务错误码转成对应的标准 HTTP 状态码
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
    // 【分区】二、请求参数校验失败与 JSON 解析失败（统一返回 HTTP 400）
    // =========================================================================

    /**
     * 【作用与原理】拦截 Controller 入参上贴了 {@code @Valid} 或 {@code @Validated} 后校验不通过抛出的异常，
     * 把所有不合法字段上的中文错误提示用分号一次性拼接返回，避免用户改完一个字段才被告知下一个字段也不对。
     */
    // 【注解】@ExceptionHandler(MethodArgumentNotValidException.class)（来自 Spring MVC）：专门拦截表单或 JSON 请求体的参数校验失败异常。
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        // 收集每一个校验失败字段上写的中文提示（例如“项目标题不能为空; 页码不能小于 1”）并用分号拼在一起
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        String traceId = request.getHeader("X-Trace-Id");
        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ErrorCode.BAD_REQUEST.getCode(), detail, traceId));
    }

    /**
     * 【作用与原理】拦截客户端发来损坏的 JSON 文本、字段类型不匹配，或必填基本类型字段收到 {@code null} 时抛出的解析异常。
     * 【避坑提醒】Spring Boot 4 默认升级到了 Jackson 3，对 JSON 字段类型和基本类型（如 {@code int}、{@code boolean}）的检查更加严格；
     * 必须显式拦截本异常并返回 HTTP 400，明确告诉客户端“请求数据格式不对”，而不能放任它掉进下面的 500 系统异常里误报服务器故障。
     * 【规则级别】[工程规范] 明确区分 400（调用方参数错）和 500（服务端程序错），监控告警才不会误报。
     */
    // 【注解】@ExceptionHandler(HttpMessageNotReadableException.class)（来自 Spring MVC）：专门拦截请求体 JSON 反序列化失败异常。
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
    // 【分区】三、未预料系统异常的最终安全兜底（服务端留全量堆栈 + 对外脱敏返回 500）
    // =========================================================================

    /**
     * 【作用与原理】兜底拦截前面未覆盖的所有未知异常（例如数据库临时断连、空指针等）。
     * 【避坑提醒】服务端日志必须把完整异常对象 {@code ex} 打印出来方便开发人员定位根因，
     * 但返回给外部客户端的响应体只能给脱敏后的通用提示“服务繁忙，请稍后再试”，绝不能把 SQL 语句、类名或内网地址泄露出去！
     * 【规则级别】[工程规范] 服务端留痕、对外脱敏是生产接口的基本安全底线。
     */
    // 【注解】@ExceptionHandler(Exception.class)（来自 Spring MVC）：最低优先级兜底，接住所有未被前面方法处理的异常。
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request
    ) {
        String traceId = request.getHeader("X-Trace-Id");
        // 在服务端记录 ERROR 级别日志并保留完整堆栈 ex，方便运维按 path 和 traceId 快速排查
        log.error("[GlobalExceptionHandler] path={} traceId={} error={}",
                request.getRequestURI(), traceId, ex.getMessage(), ex);
        // 对外返回脱敏后的 HTTP 500 统一错误 JSON
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(ErrorCode.INTERNAL_ERROR.getCode(), "服务繁忙，请稍后再试", traceId));
    }
}
