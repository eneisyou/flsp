package me.eneisyou.sp_svc_twin_vt.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_vt.context.TwinTraceContext;
import me.eneisyou.sp_svc_twin_vt.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_vt.service.TwinChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【L1 文件定位】现代虚拟线程路线数字分身对外 REST 接口控制器（集成 Java 25 {@link ScopedValue} 请求链路追踪）
 * <p>
 * - 职责：对外暴露与传统路线 {@code sp_svc_twin_r4j} 完全一致的 REST 路径（{@code POST /api/v1/twin/chat} 与
 *   {@code GET /api/v1/twin/suggestions}），并在对话入口处通过 Java 25 {@code ScopedValue} 给当前请求临时挂上全链路追踪 ID 并写回响应。
 * - {@link ScopedValue} 实战流程：
 *   1) 读取网关或前端传入的 {@code X-Trace-Id} 请求头（若缺失则自动生成 {@code twin-xxxxxxxx}）；
 *   2) 通过 {@code ScopedValue.where(TwinTraceContext.TRACE_ID, traceId).call(...)} 在受控作用域内执行 {@code twinChatService.chat(request)}，
 *      使得整条调用链（Service、KnowledgeService、SessionManager）都能零形参读取同一个只读 {@code traceId}，并在方法退出时自动销毁零泄漏；
 *   3) 通过 {@link ApiResponse#ok(Object, String)} 将该 {@code traceId} 同步写回 JSON 响应信封的 {@code trace_id} 字段，方便前端与运维日志精准对齐。
 * - 上下游引用：
 *   * 上游调用方：{@code fl_app_client} 客户端或网关路由（默认 8183 端口）；
 *   * 下游编排方：{@link TwinChatService}（挂有 Spring 7 原生 {@code @ConcurrencyLimit(16)} 虚拟线程并发闸门）。
 */
// 【注解】@RestController：Spring MVC 组合注解（@Controller + @ResponseBody），指示容器将本类所有端点返回值经 Jackson 3 序列化为标准 JSON 响应体。
@RestController
// 【注解】@RequestMapping：将本控制器下全部端点统一挂载到 "/api/v1/twin" 路径前缀下，确保与传统路线模块 sp_svc_twin_r4j 具备 100% 一致的外部 REST 契约。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor：Lombok 自动为 final 字段生成构造器，由 Spring 容器通过构造器注入受代理保护的 TwinChatService 实例。
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 文档分组注解，在 Swagger UI 页面中归类展示虚拟线程路线数字分身接口。
@Tag(name = "Digital Twin API (Virtual Threads)", description = "个人数字分身对话（Java 25 虚拟线程 + ScopedValue + Spring 7 原生韧性混搭熔断 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    private final TwinChatService twinChatService;

    /**
     * 【作用】接收访客提问，通过 Java 25 {@link ScopedValue} 给当前请求临时挂上链路追踪号并在受控作用域内调度虚拟线程对话编排服务，最后将结果与追踪号一并封包返回。
     */
    // 【注解】@PostMapping：将 HTTP POST /api/v1/twin/chat 对话请求映射到本方法，每次请求都会在独立 Java 25 虚拟线程中执行并写入会话快照。
    @PostMapping("/chat")
    // 【注解】@Operation：OpenAPI 3 单接口摘要与行为说明，标注本端点集成了 ScopedValue 链路追踪、Spring 7 并发限流重试与 Resilience4j 熔断补位。
    @Operation(summary = "与个人数字分身对话（Java 25 虚拟线程路线）", description = "绑定 JDK 25 ScopedValue 链路追踪，受 Spring 7 @ConcurrencyLimit/@Retryable 与 Resilience4j @CircuitBreaker 协同保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid：触发 Jakarta Bean Validation 参数校验，若提问为空或超长则交由全局异常处理器返回标准化 400 错误响应。
            // 【注解】@RequestBody：指示 Spring MVC 使用 Jackson 3 将请求体 JSON 反序列化为不可变的 TwinChatRequest 记录对象。
            @Valid @RequestBody TwinChatRequest request,
            HttpServletRequest httpRequest
    ) {
        String traceId = TwinTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));
        // Java 25 ScopedValue 正式用法：把 traceId 临时挂在当前虚拟线程的受控作用域里，退出 lambda 代码块就会立刻自动清理，彻底告别 ThreadLocal 内存泄漏风险
        TwinChatResponseDto response = ScopedValue.where(TwinTraceContext.TRACE_ID, traceId)
                .call(() -> twinChatService.chat(request));
        return ApiResponse.ok(response, traceId);
    }

    /**
     * 【作用】返回面向前端展示的引导提问建议清单，接口路径与响应数据结构与姐妹服务完全一致。
     */
    // 【注解】@GetMapping：将 HTTP GET /api/v1/twin/suggestions 幂等只读请求映射到本方法，返回预设的快捷引导提问词。
    @GetMapping("/suggestions")
    // 【注解】@Operation：给 Swagger UI 接口文档写上清楚的中文标题，告诉调试人员这个 GET 接口专门用来获取推荐提问引导列表。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
