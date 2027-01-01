package me.eneisyou.jaxp.svc_twin_vt.controller;

// 导入 OpenAPI 3 纯注解包中的接口摘要与分组标签注解（依赖来自 swagger-annotations-jakarta）
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
// 导入 Jakarta Servlet 11 请求对象，用于读取调用方传入的 X-Trace-Id 请求头
import jakarta.servlet.http.HttpServletRequest;
// 导入 Jakarta Bean Validation 级联校验触发注解
import jakarta.validation.Valid;
// 导入 Lombok 构造器生成注解，自动生成包含 twinChatService 的构造器
import lombok.RequiredArgsConstructor;
// 导入公共契约库中的数字分身响应 DTO 与统一 JSON 响应信封（分别定义于 lib_common/.../ResumeContracts.java 与 ApiResponse.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 导入本模块的 Java 25 ScopedValue 追踪号上下文工具
import me.eneisyou.jaxp.svc_twin_vt.context.TwinTraceContext;
// 导入本模块的对话入参 DTO
import me.eneisyou.jaxp.svc_twin_vt.dto.TwinChatRequest;
// 导入本模块的核心对话编排服务
import me.eneisyou.jaxp.svc_twin_vt.service.TwinChatService;
// 导入 Spring MVC 路由映射与请求体反序列化注解
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 导入 Java 列表接口，作为推荐提问列表的返回载荷类型
import java.util.List;

/**
 * 【文件定位】Java 25 虚拟线程路线数字分身对外 REST 控制器（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; Web 接口控制层（{@code controller/}）。
 * - 【作用与原理】
 *   暴露两个公开 REST 接口（无需登录，已由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *   对 {@code /api/v1/twin/**} 配置 {@code permitAll()}）：
 *   1. {@code POST /api/v1/twin/chat}：反序列化并校验 {@link TwinChatRequest}，解析或生成 {@code traceId}，
 *      通过 Java 25 {@link ScopedValue} 在当前虚拟线程作用域内执行 {@link TwinChatService#chat(TwinChatRequest)}，
 *      最后把回答内容和同一个 {@code traceId} 一并封装为 {@link ApiResponse} 返回 JSON；
 *   2. {@code GET /api/v1/twin/suggestions}：返回前端聊天输入框上方的 5 条快捷推荐提问列表。
 * - 【对比学习】
 *   本控制器的路由路径、请求体与响应 JSON 格式和对照组 {@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/controller/TwinController.java} 完全一致；
 *   差异在于本模块（装入 {@code app_mybatis}）在 {@code #chat} 入口绑定了 Java 25 {@code ScopedValue} 请求追踪作用域并将 {@code trace_id} 写入响应，
 *   而 {@code svc_twin_r4j}（装入 {@code app_jpa}）不绑定 {@code ScopedValue}，直接委托给 Resilience4j 保护的服务方法。
 * - 【多对多关联文件】
 *   * 上游前端调用方：
 *     - {@code react/lib_common/src/data/client/jaxpApiClient.js}（{@code askDigitalTwin()} 调用 {@code /api/v1/twin/chat}、{@code fetchSuggestedQuestions()} 调用 {@code /api/v1/twin/suggestions}）
 *     - {@code react/lib_common/src/data/repository/twinRepository.js}
 *   * 安全放行配置：{@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}（{@code /api/v1/twin/**} 放行）
 *   * 全局异常兜底：{@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java}（拦截 {@code @Valid} 校验失败返回 400）
 *   * 下游编排与上下文：
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/context/TwinTraceContext.java}
 *     - {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java}
 *   * 接口测试覆盖：{@code TwinVtResilienceIntegrationTest.java}、{@code spring/app_mybatis/.../MybatisMonolithWiringTest.java}、{@code spring/app_mybatis/.../MybatisMonolithFullStackIT.java}
 */
// 【注解】@RestController（来自 Spring MVC）：
//   作用与效果：组合注解（等价于同时贴 @Controller + @ResponseBody），告诉 Spring MVC 本类所有处理方法的返回值均直接经 Jackson 3 序列化为 JSON 写入 HTTP 响应体，而不走 Thymeleaf 模板视图解析。
@RestController
// 【注解】@RequestMapping("/api/v1/twin")（来自 Spring MVC）：
//   作用与效果：为本控制器全部接口方法统一挂载路径前缀 /api/v1/twin，保证与前端 JaxpApiClient 及对照组 svc_twin_r4j 路径一致。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：生成包含 final 字段 twinChatService 的唯一构造器，由 Spring 自动注入已套好 @AuditLog 与 @ConcurrencyLimit 代理的 TwinChatService Bean。
//   等效说明：与手写单参构造器完全等效。
@RequiredArgsConstructor
// 【注解】@Tag（来自 OpenAPI 3 / swagger-annotations-jakarta）：
//   作用与效果：在单体总装入口 app_mybatis 提供的 /swagger-ui.html 页面中，为当前控制器接口设置独立的分组标题与说明。
@Tag(name = "Digital Twin API (Virtual Threads)", description = "个人数字分身对话（Java 25 虚拟线程 + ScopedValue + Spring 7 原生容错混搭熔断 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    // 作用：数字分身核心对话编排服务代理 Bean（定义于 service/TwinChatService.java，已包裹 @AuditLog 与 @ConcurrencyLimit(16) 代理）
    private final TwinChatService twinChatService;

    // =========================================================================
    // 【分区】对外公开 REST 接口（ScopedValue 对话入口 + 推荐提问列表）
    // =========================================================================

    /**
     * 【作用与原理】接收访客对话请求，解析或自动生成链路追踪号 {@code traceId}，
     * 通过 Java 25 {@link ScopedValue} 把 {@code traceId} 绑定到当前虚拟线程作用域后执行 {@link TwinChatService#chat(TwinChatRequest)}，
     * 并将业务结果与同一个 {@code traceId} 封装进 {@link ApiResponse#ok(Object, String)} 返回。
     *
     * @param request     从 HTTP 请求体 JSON 反序列化并经 {@code @Valid} 校验的对话入参（定义于 {@code dto/TwinChatRequest.java}）
     * @param httpRequest 当前请求的 Jakarta Servlet 对象，由 Tomcat 容器自动注入，用于读取可选的 {@code X-Trace-Id} 请求头
     * @return 包含 {@code code=200}、{@code data}（{@link TwinChatResponseDto}）与 {@code trace_id} 字段的统一响应信封 {@link ApiResponse}
     */
    // 【注解】@PostMapping("/chat")（来自 Spring MVC）：
    //   作用与效果：将 HTTP POST /api/v1/twin/chat 请求路由到本方法（在 app_mybatis 开启虚拟线程时由独立虚拟线程执行）。
    //   等效说明：是 @RequestMapping(path = "/chat", method = RequestMethod.POST) 的简写形式，语义更直观。
    @PostMapping("/chat")
    // 【注解】@Operation（来自 OpenAPI 3）：在 Swagger UI 中展示本接口的中文摘要与保护机制说明。
    @Operation(summary = "与个人数字分身对话（Java 25 虚拟线程路线）", description = "通过 JDK 25 ScopedValue 传递链路追踪号，受 Spring 7 @ConcurrencyLimit/@Retryable 与 Resilience4j @CircuitBreaker 协同保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：
            //   作用与效果：在进入方法体之前自动触发 dto/TwinChatRequest.java 上的 @NotBlank 与 @Size 校验；不通过时抛出 MethodArgumentNotValidException，由 GlobalExceptionHandler 返回 HTTP 400。
            //   等效说明：与 Spring 提供的 @Validated 在无校验分组时效果等效；此处无分组需求，使用标准 Jakarta @Valid。
            // 【注解】@RequestBody（来自 Spring MVC）：
            //   作用与效果：指示 Spring MVC 读取 HTTP 请求体字节流，由 Jackson 3 反序列化为不可变的 TwinChatRequest 实例。
            // 参数含义：校验通过后的访客提问及可选身份信息 DTO（定义于 dto/TwinChatRequest.java）
            @Valid @RequestBody TwinChatRequest request,
            // 参数含义：当前 HTTP 请求对象，由 Spring MVC / Tomcat 自动注入，此处仅用于读取 X-Trace-Id 请求头
            HttpServletRequest httpRequest
    ) {
        // 优先沿用上游传入的 X-Trace-Id 请求头；未传时生成 "twin-xxxxxxxx" 格式短随机编号（定义见 context/TwinTraceContext.java）
        String traceId = TwinTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));
        // 使用 Java 25 正式特性 ScopedValue 将 traceId 绑定到当前虚拟线程受控作用域；
        // lambda 内部执行的 TwinChatService、TwinKnowledgeService、TwinSessionManager 均可免传参读取该值，lambda 退出后 JVM 自动清理绑定
        TwinChatResponseDto response = ScopedValue.where(TwinTraceContext.TRACE_ID, traceId)
                .call(() -> twinChatService.chat(request));
        // 将业务响应与本次追踪号一并装入公共响应信封（JSON 中 traceId 按 ApiResponse 定义序列化为 trace_id）
        return ApiResponse.ok(response, traceId);
    }

    /**
     * 【作用与原理】返回前端聊天抽屉首屏展示的 5 条快捷引导提问，接口路径与响应数据结构与对照组 {@code svc_twin_r4j} 完全一致。
     *
     * @return 包含 5 条中文推荐提问的统一响应信封 {@link ApiResponse}
     */
    // 【注解】@GetMapping("/suggestions")（来自 Spring MVC）：
    //   作用与效果：将幂等只读请求 HTTP GET /api/v1/twin/suggestions 路由到本方法。
    //   等效说明：是 @RequestMapping(path = "/suggestions", method = RequestMethod.GET) 的简写形式。
    @GetMapping("/suggestions")
    // 【注解】@Operation（来自 OpenAPI 3）：在 Swagger UI 中展示本接口用途说明。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        // 委托 service/TwinChatService.java#getSuggestions 获取固定 5 条引导问题并用 ApiResponse.ok 包装返回
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
