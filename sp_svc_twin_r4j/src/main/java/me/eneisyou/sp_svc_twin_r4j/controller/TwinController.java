package me.eneisyou.sp_svc_twin_r4j.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin_r4j.service.TwinChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【文件定位】传统 Resilience4j 路线数字分身对外 REST 接口控制器（sp_svc_twin_r4j/.../controller/TwinController.java）
 * <p>
 * - 所属层级：后端控制层（controller/）。
 * - 【作用与原理】
 *   负责接收外部 HTTP 请求、触发入参合法性校验、把任务转交给业务层 {@link TwinChatService}，
 *   最后把结果包进公共库的 {@link ApiResponse} 统一返回 JSON。控制层本身不写任何业务规则或容错逻辑，保持轻薄清晰。
 * - 【依赖来源】
 *   构造器注入的 {@code twinChatService} 类型定义在 {@code service/TwinChatService.java}，
 *   由 Spring 扫描 {@code @Service} 实例化并在外层包好 Resilience4j {@code @RateLimiter}/{@code @Bulkhead} 及 {@code @AuditLog} 动态代理后注入进来。
 * - 【对比学习】
 *   本控制器暴露的路径（{@code POST /api/v1/twin/chat}、{@code GET /api/v1/twin/suggestions}）和 JSON 结构与姐妹服务
 *   {@code sp_svc_twin_vt}（8183 端口）100% 一致，前端只需改端口号即可在两套后端路线间无缝切换对照。
 * - 【数据流向】
 *   Flutter 前端（{@code TwinRepository}）或 Swagger UI 发出 HTTP 请求 → 本控制器反序列化并校验 {@link TwinChatRequest} →
 *   调用 {@link TwinChatService} 生成回复 → 包装为 {@code ApiResponse<TwinChatResponseDto>} 序列化成 JSON 返回。
 */
// 【注解】@RestController（来自 Spring MVC）：组合注解（`@Controller` + `@ResponseBody`），
//   告诉 Spring MVC 本类所有接口方法的返回值都直接由 Jackson 3 转成 JSON 写入 HTTP 响应体，而不是寻找 HTML 模板。
@RestController
// 【注解】@RequestMapping("/api/v1/twin")（来自 Spring MVC）：为本控制器内所有接口统一加上 `/api/v1/twin` 路径前缀。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：自动生成只包含 `final` 字段的构造器，由 Spring 容器自动完成不可变构造器注入。
@RequiredArgsConstructor
// 【注解】@Tag（来自 SpringDoc OpenAPI 3）：为 Swagger UI 界面设置接口分组标题与简介。
@Tag(name = "Digital Twin API (Resilience4j)", description = "个人数字分身对话（经典平台线程 + Resilience4j 完整四件套 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    // 【依赖来源】数字分身核心业务服务代理 Bean（定义在 `service/TwinChatService.java`，外层套有审计、限流与信号量舱壁切面）
    private final TwinChatService twinChatService;

    // =========================================================================
    // 【分区】对外 REST 接口方法（发起对话与获取推荐提问）
    // =========================================================================

    /**
     * 【作用与原理】接收前端发来的访客提问并交由 {@link TwinChatService#chat} 处理，返回 AI 或规则引擎生成的回答。
     */
    // 【注解】@PostMapping("/chat")（来自 Spring MVC）：把 `POST /api/v1/twin/chat` 请求路由到当前方法。
    @PostMapping("/chat")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：在 Swagger UI 中展示当前接口的中文摘要与保护机制说明。
    @Operation(summary = "与个人数字分身对话（Resilience4j 路线）", description = "入口受 Resilience4j 限流与信号量舱壁保护，下游简历拉取受断路器与重试保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：触发对 `TwinChatRequest` 上 `@NotBlank` 和 `@Size` 的检查，不通过时由 `GlobalExceptionHandler` 返回 HTTP 400。
            // 【注解】@RequestBody（来自 Spring MVC）：指示 Jackson 3 把 HTTP 请求体 JSON 解析成 `TwinChatRequest` 对象。
            @Valid @RequestBody TwinChatRequest request
    ) {
        return ApiResponse.ok(twinChatService.chat(request));
    }

    /**
     * 【作用与原理】返回前端聊天输入框上方的快捷推荐问题列表，帮助访客一键点选提问。
     */
    // 【注解】@GetMapping("/suggestions")（来自 Spring MVC）：把 `GET /api/v1/twin/suggestions` 幂等只读请求路由到当前方法。
    @GetMapping("/suggestions")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：在 Swagger UI 中展示推荐提问接口的用途说明。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
