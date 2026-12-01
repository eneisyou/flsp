package me.eneisyou.sp_svc_visitor.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_visitor.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor.service.VisitorService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【L1 文件定位】访客留言、面试邀约与互动统计 REST 控制器
 * <p>
 * - 上下游引用：
 *   * 前台展示端：{@code fl_app_client} 的「03 访客互动」（调用公开列表、提交留言、点赞）；
 *   * 数字分身端：{@code sp_svc_twin/.../VisitorHttpClient}（代发面试邀约调用 {@code POST /messages}）；
 *   * 管理后台端：{@code sp_svc_admin/.../VisitorAdminClient}（审核与删除调用 {@code /messages/all}、{@code PATCH /approve}、{@code DELETE}）。
 */
// 【注解】@RestController：组合注解（@Controller + @ResponseBody），声明本类为 RESTful HTTP 接口控制器
//   - 底层机制：Spring MVC 通过 HttpMessageConverter（Jackson）将所有方法返回值直接序列化为 JSON 响应体，而非解析 HTML 模板视图；
//   - [对照] sp_svc_admin 的管理后台页面使用 @Controller 渲染 Thymeleaf HTML，本服务对外提供纯 JSON API 供 Flutter 前端与跨服务调用。
@RestController
// 【注解】@RequestMapping：定义本控制器下所有接口的统一 URL 路径前缀 "/api/v1/visitor"
//   - [规范] 使用 "/api/v1/<域>" 版本化前缀，既便于前端网关路由分发，也为未来 v2 契约平滑演进留出空间。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor：Lombok 编译期注解，为所有 private final 字段自动生成构造器
//   - 底层机制：Spring 4.3+ 对单构造器类自动执行构造器依赖注入（无需再写 @Autowired），保证依赖不可变且易于纯 Java 单测；
//   - [规范] 构造器注入优于字段注入，能显式暴露依赖关系并杜绝空指针与循环依赖隐患。
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 文档分组注解，在 Swagger UI（/swagger-ui.html）中将本类所有端点归类到 "Visitor API" 折叠面板下
@Tag(name = "Visitor API", description = "访客留言、面试邀约与项目互动点赞统计接口")
public class VisitorController {

    private final VisitorService visitorService;

    // 【注解】@GetMapping：将 HTTP GET /api/v1/visitor/messages 映射到本方法（幂等只读查询）
    //   - 底层机制：是 @RequestMapping(method = RequestMethod.GET) 的语义化快捷注解。
    @GetMapping("/messages")
    // 【注解】@Operation：OpenAPI 3 单接口摘要说明，供 Swagger UI 展示与前端联调查阅
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 【作用】提交访客留言或面试邀约，并在入口绑定 Java 25 {@link ScopedValue} 全链路追踪 ID。
     * 【原理】
     *   1) 兼容反向代理（Cloud Run / Nginx / Cloudflare）场景：优先取 {@code X-Forwarded-For} 首个真实客户端 IP 做限流键；
     *   2) 通过 {@code ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId).call(...)} 开启受控只读作用域：
     *      作用域内的 {@code VisitorService} 与领域事件发布都能零参读取 {@code traceId}，方法退出瞬间自动销毁解绑，零泄漏！
     *   3) 返回的 {@link ApiResponse#ok(Object, String)} 同步回传 {@code trace_id} 方便前端/排查对齐日志。
     */
    // 【注解】@PostMapping：将 HTTP POST /api/v1/visitor/messages 映射到本方法（创建新留言资源的非幂等写接口）
    //   - [联动] 同时接收前台 fl_app_client 的留言表单与 sp_svc_twin 数字分身代发的面试邀约。
    @PostMapping("/messages")
    // 【注解】@Operation：标注写接口在 Swagger UI 中的摘要说明
    @Operation(summary = "提交访客留言或面试邀约（绑定 JDK 25 ScopedValue 链路追踪）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@Valid：触发 Jakarta Bean Validation 级联校验（校验 CreateVisitorMessageRequest 上的 @NotBlank / @Size），失败时抛出 MethodArgumentNotValidException 并由公共库 GlobalExceptionHandler 统一转为 400 JSON
            // 【注解】@RequestBody：指示 Spring MVC 通过 Jackson 读取 HTTP 请求体 JSON 并反序列化为 Java Record 入参
            @Valid @RequestBody CreateVisitorMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        // 反向代理透传链路可能包含多个逗号分隔的 IP（"客户端真实IP, 代理1, 代理2"），取首段作为限流键
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 【JDK 25 ScopedValue 实战】绑定 -> 调用业务 -> 退出块自动清理（无需 try-finally remove）
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        return ApiResponse.ok(saved, traceId);
    }

    // 【注解】@GetMapping：暴露全量留言查询接口（包含未审核项），供 sp_svc_admin 后台渲染审核列表
    @GetMapping("/messages/all")
    // 【注解】@Operation：标注后台全量留言查询接口说明
    @Operation(summary = "查询全部访客留言（供 sp_svc_admin 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    // 【注解】@PatchMapping：将 HTTP PATCH /api/v1/visitor/messages/{id}/approve 映射到本方法
    //   - [REST 语义规范] PATCH 表示对资源的局部状态变更（此处仅把 approved 改为 true），相比 PUT 全量替换更贴合语义。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation：标注留言审核通过接口说明
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：将 URL 路径模板占位符 {id} 自动类型转换并绑定到方法形参 id
            @PathVariable Long id) {
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    // 【注解】@DeleteMapping：将 HTTP DELETE /api/v1/visitor/messages/{id} 映射到本方法（幂等删除指定留言）
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation：标注留言删除接口说明
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：提取路径参数 {id} 定位待删除留言主键
            @PathVariable Long id) {
        visitorService.deleteMessage(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：暴露所有作品的点赞/浏览统计榜单接口
    @GetMapping("/stats")
    // 【注解】@Operation：标注作品统计列表接口说明
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    // 【注解】@PostMapping：暴露指定项目点赞数 +1 的写接口
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation：标注项目点赞接口说明
    @Operation(summary = "为指定项目点赞")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 【注解】@PathVariable：提取路径中的项目唯一业务标识 {slug}
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    // 【注解】@PostMapping：暴露指定项目浏览数 +1 的写接口
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation：标注项目浏览计数接口说明
    @Operation(summary = "为指定项目增加浏览数")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 【注解】@PathVariable：提取路径中的项目唯一业务标识 {slug}
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
