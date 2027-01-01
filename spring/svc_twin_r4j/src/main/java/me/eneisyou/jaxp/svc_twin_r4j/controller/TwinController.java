package me.eneisyou.jaxp.svc_twin_r4j.controller;

// 导入 OpenAPI 3 纯注解包中的接口摘要与分组标签注解（依赖来自 swagger-annotations-jakarta）
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
// 导入 Jakarta Bean Validation 级联校验触发注解
import jakarta.validation.Valid;
// 导入 Lombok 构造器生成注解，自动生成包含 twinChatService 的构造器
import lombok.RequiredArgsConstructor;
// 导入公共契约库中的数字分身响应 DTO 与统一 JSON 响应信封（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.TwinChatResponseDto;
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 导入本模块的请求入参 DTO 与核心对话编排服务
import me.eneisyou.jaxp.svc_twin_r4j.dto.TwinChatRequest;
import me.eneisyou.jaxp.svc_twin_r4j.service.TwinChatService;
// 导入 Spring MVC 路由映射与请求体反序列化注解
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 导入 Java 列表接口，作为推荐提问列表的返回载荷类型
import java.util.List;

/**
 * 【文件定位】Resilience4j 路线数字分身对外 REST 控制器（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/controller/TwinController.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; Web 接口控制层（{@code controller/}）。
 * - 【作用与原理】
 *   暴露两个公开 REST 接口（无需管理台登录，已由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/autoconfigure/MonolithApiSecurityAutoConfiguration.java}
 *   对 {@code /api/v1/twin/**} 配置 {@code permitAll()}）：
 *   1. {@code POST /api/v1/twin/chat}：接收并校验 {@link TwinChatRequest}，直接委托 {@link TwinChatService#chat(TwinChatRequest)} 处理并包装为 {@link ApiResponse} 返回 JSON；
 *   2. {@code GET /api/v1/twin/suggestions}：返回前端聊天输入框上方的 5 条快捷推荐提问列表。
 *   控制层本身不包含业务规则与容错逻辑，所有限流、并发舱壁与审计均由服务层动态代理承担。
 * - 【对比学习】
 *   本控制器的路由路径与 JSON 契约和对照组 {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/controller/TwinController.java} 完全一致；
 *   区别在于对照组在 {@code #chat} 入口额外读取 {@code X-Trace-Id} 并绑定 Java 25 {@code ScopedValue} 作用域，而本类（装入 {@code app_jpa}）保持简洁直接委派；
 *   此外独立单测配置（{@code vmodel/d_put/resources/application.yml}）显式关闭了虚拟线程以对照经典平台线程行为，而在生产总装 {@code spring/app_jpa/src/main/resources/application.yml} 中虚拟线程开关通过环境变量 {@code SPRING_THREADS_VIRTUAL_ENABLED} 控制（默认 {@code true}）。
 * - 【多对多关联文件】
 *   * 上游前端调用方：
 *     - {@code react/lib_common/src/data/client/jaxpApiClient.js}（{@code askDigitalTwin()}、{@code fetchSuggestedQuestions()}）
 *     - {@code react/lib_common/src/data/repository/twinRepository.js}
 *   * 安全放行与全局异常处理：{@code spring/lib_config/.../MonolithApiSecurityAutoConfiguration.java}、{@code spring/lib_config/.../web/GlobalExceptionHandler.java}
 *   * 下游服务层：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java}
 *   * 联调测试：{@code spring/app_jpa/.../JpaMonolithWiringTest.java}、{@code spring/app_jpa/.../JpaMonolithFullStackIT.java}
 */
// 【注解】@RestController（来自 Spring MVC）：
//   作用与效果：组合注解（等价于同时贴 @Controller + @ResponseBody），使本类全部接口返回值经 Jackson 3 序列化为 JSON 响应体，而不进行页面视图解析。
@RestController
// 【注解】@RequestMapping("/api/v1/twin")（来自 Spring MVC）：
//   作用与效果：为本控制器所有方法统一加上 /api/v1/twin 路径前缀，与前端 JaxpApiClient 及对照组 svc_twin_vt 保持一致。
@RequestMapping("/api/v1/twin")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：生成包含 final 字段 twinChatService 的唯一构造器，由 Spring 自动注入已套好 @AuditLog、@RateLimiter 与 @Bulkhead 代理的 Bean。
//   等效说明：与手写单参构造器完全等效。
@RequiredArgsConstructor
// 【注解】@Tag（来自 OpenAPI 3 / swagger-annotations-jakarta）：
//   作用与效果：在总装单体 app_jpa 暴露的 /swagger-ui.html 页面中设置本控制器的分组标题与说明文字。
@Tag(name = "Digital Twin API (Resilience4j)", description = "个人数字分身对话（经典平台线程 + Resilience4j 完整四件套 + StringRedisTemplate）与推荐提问接口")
public class TwinController {

    // 作用：数字分身核心业务服务代理 Bean（定义于 service/TwinChatService.java，已包裹审计、限流与信号量并发舱壁切面）
    private final TwinChatService twinChatService;

    // =========================================================================
    // 【分区】对外公开 REST 接口（发起对话 + 获取推荐提问列表）
    // =========================================================================

    /**
     * 【作用与原理】接收访客提问 JSON，校验通过后委托 {@link TwinChatService#chat(TwinChatRequest)} 生成回答并封装进统一响应信封 {@link ApiResponse}。
     *
     * @param request 从 HTTP 请求体 JSON 反序列化并经 {@code @Valid} 校验的对话请求对象（定义于 {@code dto/TwinChatRequest.java}）
     * @return 包含 {@code code=200} 与 {@link TwinChatResponseDto} 载荷的统一响应信封 {@link ApiResponse}
     */
    // 【注解】@PostMapping("/chat")（来自 Spring MVC）：
    //   作用与效果：将 HTTP POST /api/v1/twin/chat 路由到当前方法。
    //   等效说明：是 @RequestMapping(path = "/chat", method = RequestMethod.POST) 的简写形式。
    @PostMapping("/chat")
    // 【注解】@Operation（来自 OpenAPI 3）：在 Swagger UI 中展示本接口的中文摘要与保护机制说明。
    @Operation(summary = "与个人数字分身对话（Resilience4j 路线）", description = "入口受 Resilience4j 限流与信号量舱壁保护，下游简历拉取受断路器与重试保护")
    public ApiResponse<TwinChatResponseDto> chat(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：
            //   作用与效果：自动触发 dto/TwinChatRequest.java 上的 @NotBlank 与 @Size 校验，校验不通过时抛出 MethodArgumentNotValidException 由 GlobalExceptionHandler 返回 HTTP 400。
            //   等效说明：在无需校验分组时与 Spring 的 @Validated 等效。
            // 【注解】@RequestBody（来自 Spring MVC）：
            //   作用与效果：指示 Spring MVC 使用 Jackson 3 将 HTTP 请求体 JSON 解析为不可变的 TwinChatRequest 实例。
            // 参数含义：校验通过后的访客提问及可选身份信息 DTO（定义于 dto/TwinChatRequest.java）
            @Valid @RequestBody TwinChatRequest request
    ) {
        // 委托给带 Resilience4j 代理的 TwinChatService#chat 执行问答，并用公共 ApiResponse.ok 包装返回
        return ApiResponse.ok(twinChatService.chat(request));
    }

    /**
     * 【作用与原理】返回前端聊天输入框上方的 5 条快捷推荐问题列表，帮助访客一键点选发起提问。
     *
     * @return 包含 5 条中文引导提问的统一响应信封 {@link ApiResponse}
     */
    // 【注解】@GetMapping("/suggestions")（来自 Spring MVC）：
    //   作用与效果：将幂等只读请求 HTTP GET /api/v1/twin/suggestions 路由到当前方法。
    //   等效说明：是 @RequestMapping(path = "/suggestions", method = RequestMethod.GET) 的简写形式。
    @GetMapping("/suggestions")
    // 【注解】@Operation（来自 OpenAPI 3）：在 Swagger UI 中展示推荐提问接口的用途说明。
    @Operation(summary = "获取推荐提问引导列表")
    public ApiResponse<List<String>> suggestions() {
        // 委托 service/TwinChatService.java#getSuggestions 获取固定 5 条引导问题并用 ApiResponse.ok 包装返回
        return ApiResponse.ok(twinChatService.getSuggestions());
    }
}
