package me.eneisyou.sp_svc_twin.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_twin.dto.TwinChatRequest;
import me.eneisyou.sp_svc_twin.service.TwinChatService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【L1 文件定位】AI 数字分身对外 REST 接口控制器
 * <p>
 * - 上下游引用：
 *   * 前端消费方：{@code fl_app_client/lib/features/twin/bloc/twin_chat_bloc.dart} 驱动「04 AI 数字分身」专栏交互；
 *   * 后端编排方：{@link TwinChatService}。
 */
// 【注解】@RestController：组合注解（@Controller + @ResponseBody），将所有端点返回值序列化为统一 JSON 响应体 ApiResponse
@RestController
// 【注解】@RequestMapping：定义本控制器统一版本化路径前缀 "/api/v1/twin"
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成构造器，由 Spring 通过构造器注入不可变的 TwinChatService
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 分组注解，在 Swagger UI（/swagger-ui.html）中归类展示数字分身接口
@Tag(name = "Digital Twin API", description = "个人数字分身对话（Spring AI 2.0 + Resilience4j + @RedisHash）与推荐提问接口")
public class TwinController {

    private final TwinChatService twinChatService;

    // 【注解】@PostMapping：暴露 POST /api/v1/twin/chat 对话编排写接口（会触发外部工具调用与 Redis 会话轮次写入）
    @PostMapping("/chat")
    // 【注解】@Operation：OpenAPI 3 单接口摘要与详细行为说明
    @Operation(summary = "与个人数字分身对话", description = "实时聚合简历与访客服务工具调用，并受 Resilience4j 断路器保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid：触发 TwinChatRequest 上的 @NotBlank / @Size 参数校验，不合法时统一由全局异常处理器返回 400
            // 【注解】@RequestBody：指示 Spring MVC 通过 Jackson 反序列化 JSON 请求体为 TwinChatRequest
            @Valid @RequestBody TwinChatRequest request) {
        return ApiResponse.ok(twinChatService.chat(request));
    }

    // 【注解】@GetMapping：暴露 GET /api/v1/twin/suggestions 只读接口，向前端提供快捷引导提问词列表
    @GetMapping("/suggestions")
    // 【注解】@Operation：标注推荐提问列表接口在 Swagger UI 中的摘要说明
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
