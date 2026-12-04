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
 * 【文件定位】现代虚拟线程路线数字分身对外 REST 接口控制器（sp_svc_twin_vt/.../controller/TwinController.java）
 * <p>
 * - 所属层级：后端控制层（controller/）。
 * - 【作用与原理】
 *   负责接收外部 HTTP 请求、触发入参校验、在入口处用 Java 25 {@link ScopedValue} 给当前虚拟线程作用域挂上请求追踪号 {@code traceId}，
 *   然后转交 {@link TwinChatService} 处理，最后把回答内容和同一个 {@code traceId} 一起放进公共库 {@link ApiResponse} 返回 JSON。
 * - 【依赖来源】
 *   构造器注入的 {@code twinChatService} 定义在 {@code service/TwinChatService.java}，
 *   由 Spring 扫描 {@code @Service} 创建并在外层套好 {@code @AuditLog} 与 Spring 7 {@code @ConcurrencyLimit(16)} 代理后注入进来。
 * - 【对比学习】
 *   本控制器暴露的接口路径（{@code POST /api/v1/twin/chat}、{@code GET /api/v1/twin/suggestions}）和 JSON 格式与传统路线
 *   {@code sp_svc_twin_r4j}（8083 端口）100% 一致；区别在于本模块每个请求都在独立 Java 25 虚拟线程中运行，
 *   并在 {@link #chat} 入口额外接入了 {@code ScopedValue} 全链路追踪。
 * - 【调用链路】
 *   Flutter 前端或网关请求（端口 8183，独立虚拟线程）→ {@link #chat} 挂载 {@code ScopedValue(TRACE_ID)} →
 *   {@link TwinChatService#chat}（{@code @AuditLog} → Spring 7 {@code @ConcurrencyLimit(16)}）→
 *   {@code TwinKnowledgeService}（外层 Resilience4j {@code @CircuitBreaker} → 内层 Spring 7 {@code @Retryable} → {@code @HttpExchange}）→
 *   {@code TwinSessionManager}（读取同一 {@code ScopedValue} 并写入 {@code StringRedisTemplate} + Jackson 3 JSON）→
 *   返回带 {@code trace_id} 的 {@link ApiResponse}。
 * - 【数据流向】
 *   HTTP 请求头 {@code X-Trace-Id} + 请求体 JSON → 校验为 {@link TwinChatRequest} + 解析 {@code traceId} →
 *   {@code ScopedValue.where(...).call(...)} 向下游传递上下文 → 组装 {@code ApiResponse<TwinChatResponseDto>} 序列化为 JSON 返回。
 */
// 【注解】@RestController（来自 Spring MVC）：组合注解（`@Controller` + `@ResponseBody`），
//   告诉 Spring MVC 本类所有方法的返回值直接由 Jackson 3 转成 JSON 写入 HTTP 响应体，而不是寻找页面模板。
@RestController
// 【注解】@RequestMapping("/api/v1/twin")（来自 Spring MVC）：为本控制器内全部接口统一加上 `/api/v1/twin` 路径前缀，
//   保证与 `sp_svc_twin_r4j` 对外路径完全一致。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动生成包含所有 `final` 字段的构造器，由 Spring 自动注入 `TwinChatService` 代理。
@RequiredArgsConstructor
// 【注解】@Tag（来自 SpringDoc OpenAPI 3）：在 Swagger UI 页面中为虚拟线程路线数字分身接口设置分组标题和简介。
@Tag(name = "Digital Twin API (Virtual Threads)", description = "个人数字分身对话（Java 25 虚拟线程 + ScopedValue + Spring 7 原生容错混搭熔断 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    // 【依赖来源】数字分身核心对话服务代理 Bean（定义在 `service/TwinChatService.java`，外层套有审计与 Spring 7 并发上限保护）
    private final TwinChatService twinChatService;

    // =========================================================================
    // 【分区】对外 REST 接口方法（ScopedValue 对话入口与推荐提问清单）
    // =========================================================================

    /**
     * 【作用与原理】接收访客提问，读取或生成本次请求的 {@code traceId}，通过 Java 25 {@link ScopedValue}
     * 在受控作用域内执行 {@link TwinChatService#chat(TwinChatRequest)}，并将结果与 {@code traceId} 一同包装返回。
     */
    // 【注解】@PostMapping("/chat")（来自 Spring MVC）：把 `POST /api/v1/twin/chat` 请求映射到当前方法，在独立虚拟线程中处理。
    @PostMapping("/chat")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：在 Swagger UI 中展示本接口的中文摘要与保护机制说明。
    @Operation(summary = "与个人数字分身对话（Java 25 虚拟线程路线）", description = "通过 JDK 25 ScopedValue 传递链路追踪号，受 Spring 7 @ConcurrencyLimit/@Retryable 与 Resilience4j @CircuitBreaker 协同保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：触发对 `TwinChatRequest` 上 `@NotBlank` 和 `@Size` 的校验，不合法时由全局异常处理器返回 HTTP 400。
            // 【注解】@RequestBody（来自 Spring MVC）：指示 Spring MVC 用 Jackson 3 把请求体 JSON 解析为不可变的 `TwinChatRequest` 对象。
            @Valid @RequestBody TwinChatRequest request,
            HttpServletRequest httpRequest
    ) {
        String traceId = TwinTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));
        // Java 25 ScopedValue 正式用法：把 traceId 放入当前虚拟线程的受控作用域里，lambda 退出瞬间由 JVM 自动清理，杜绝 ThreadLocal 内存泄漏
        TwinChatResponseDto response = ScopedValue.where(TwinTraceContext.TRACE_ID, traceId)
                .call(() -> twinChatService.chat(request));
        return ApiResponse.ok(response, traceId);
    }

    /**
     * 【作用与原理】返回前端聊天输入框上方的快捷推荐问题列表，路径和返回数据结构与传统路线服务完全一致。
     */
    // 【注解】@GetMapping("/suggestions")（来自 Spring MVC）：把 `GET /api/v1/twin/suggestions` 幂等只读请求映射到当前方法。
    @GetMapping("/suggestions")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：在 Swagger UI 中标注当前接口用于获取推荐提问引导列表。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
