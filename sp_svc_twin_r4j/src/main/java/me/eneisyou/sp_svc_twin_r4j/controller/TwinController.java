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
 * 【L1 文件定位】传统 Resilience4j 路线数字分身对外 REST 接口控制器
 * <p>
 * - 职责：对外暴露与姐妹模块 {@code sp_svc_twin_vt} 100% 完全一致的 HTTP 路径、请求入参和统一响应信封契约，
 *   使前端 Flutter 应用或网关只需切换目标端口（8083 vs 8183）即可无缝在两套后端架构之间灰度验证与压测对比。
 * - 上下游引用：
 *   * 上游调用方：{@code fl_app_client} 客户端驱动「04 AI 数字分身」互动页面或 Swagger UI 在线调试；
 *   * 下游编排方：{@link TwinChatService}（挂有 Resilience4j 限流与信号量舱壁保护）。
 */
// 【注解】@RestController：Spring MVC 组合注解（等价于 @Controller + @ResponseBody），表示本类所有端点返回值都会经由 Jackson 3 直接序列化为标准 JSON 响应体。
@RestController
// 【注解】@RequestMapping：将本控制器全部对外接口统一锚定在 "/api/v1/twin" 版本化路由前缀下，与姐妹模块 sp_svc_twin_vt 保持完全一致的外部契约。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor：Lombok 自动生成包含所有 final 字段的构造器，由 Spring 容器通过构造器注入不可变的 TwinChatService 代理对象。
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 分组标注注解，用于在 Swagger UI 页面中归类展示本服务提供的数字分身对话与引导提问接口。
@Tag(name = "Digital Twin API (Resilience4j)", description = "个人数字分身对话（经典平台线程 + Resilience4j 完整四件套 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    private final TwinChatService twinChatService;

    /**
     * 【作用】接收前端提交的访客提问，触发入参合法性校验并交由受 Resilience4j 保护的核心对话编排服务生成回答。
     */
    // 【注解】@PostMapping：将 HTTP POST /api/v1/twin/chat 请求映射到本对话写端点（每次调用会触发外部工具编排与 Redis 会话记录续期）。
    @PostMapping("/chat")
    // 【注解】@Operation：OpenAPI 3 单接口摘要与行为说明注解，帮助前端开发者与测试同学快速理解接口背后的限流、舱壁与熔断策略。
    @Operation(summary = "与个人数字分身对话（Resilience4j 路线）", description = "入口受 Resilience4j 限流与信号量舱壁保护，下游简历拉取受断路器与重试保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid：激活 Jakarta Bean Validation 级联校验，一旦 TwinChatRequest 违反 @NotBlank 或 @Size 规则即由全局异常处理器统一返回 400 JSON。
            // 【注解】@RequestBody：指示 Spring MVC 使用 Jackson 3 将 HTTP POST 请求体中的 JSON 载荷反序列化为不可变的 TwinChatRequest 记录对象。
            @Valid @RequestBody TwinChatRequest request
    ) {
        return ApiResponse.ok(twinChatService.chat(request));
    }

    /**
     * 【作用】返回前端对话输入框上方的快捷引导提问清单，帮助初次访问的面试官快速发起多维度提问。
     */
    // 【注解】@GetMapping：将 HTTP GET /api/v1/twin/suggestions 幂等只读请求映射到本方法，返回预设的引导提问词列表。
    @GetMapping("/suggestions")
    // 【注解】@Operation：在 Swagger UI 中展示推荐提问接口的简明用途说明。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
