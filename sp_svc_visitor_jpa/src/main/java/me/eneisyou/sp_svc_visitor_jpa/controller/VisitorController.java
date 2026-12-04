package me.eneisyou.sp_svc_visitor_jpa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_visitor_jpa.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_jpa.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_jpa.service.VisitorService;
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
 * 【文件定位】访客留言、面试邀约与作品互动统计 REST 控制器（sp_svc_visitor_jpa/.../controller/VisitorController.java）
 * <p>
 * - 所属层级：微服务 Web 接入层（纯 JPA 版，默认端口 8082）。
 * - 【作用与原理】
 *   对外暴露全部 8 个 {@code /api/v1/visitor/**} HTTP 接口，负责请求路由、参数校验触发、客户端来源解析、
 *   Java 25 {@code ScopedValue} 请求追踪作用域开启，以及将业务层返回值包装为全后端统一的 {@link ApiResponse} JSON 对象。
 * - 【依赖来源】
 *   通过 Lombok {@code @RequiredArgsConstructor} 构造器注入 {@link VisitorService}（定义在同模块
 *   {@code service/VisitorService.java}，由类上的 {@code @Service} 注册为 Spring 单例 Bean 并套上事务、并发限流与审计代理）。
 * - 【调用链路】
 *   <ul>
 *     <li>上游调用方：Flutter 前端 {@code fl_app_client}（留言墙查询、提交与作品点赞/浏览）、数字分身服务 {@code sp_svc_twin}
 *         （代发面试邀约）以及管理后台 {@code sp_svc_admin}（查询全量留言、审核通过与删除）；</li>
 *     <li>下游处理链：内嵌 Tomcat 虚拟线程 -> Spring MVC 路由到本控制器 -> {@link VisitorService} 读写事务
 *         -> {@code VisitorAuditManager} 独立 {@code REQUIRES_NEW} 审计子事务 -> {@code VisitorEventPublisher} 事务提交后虚拟线程异步通知；</li>
 *     <li>异常处理链：本控制器不手写 {@code try-catch}，参数校验失败（400）或业务异常（404/429）统一交由
 *         {@code sp_lib_config/.../web/GlobalExceptionHandler} 捕获并转为标准 {@code ApiResponse} 错误 JSON。</li>
 *   </ul>
 * - 【对比学习】
 *   与 {@code sp_svc_visitor_mybatis/.../VisitorController.java}（端口 8182）对外暴露的 8 个 URL 路径、
 *   HTTP 方法、请求参数和返回 JSON 结构完全一致，前端与调用方只需切换端口即可在纯 JPA 与纯 MyBatis 两种实现之间无缝切换。
 */
// 【注解】@RestController（来自 Spring MVC）：组合了 `@Controller` 与 `@ResponseBody`，表示本类所有方法的返回值
//   都直接由 Jackson 序列化为 JSON 写入 HTTP 响应体，而不是跳转到 HTML 模板页面。
@RestController
// 【注解】@RequestMapping("/api/v1/visitor")（来自 Spring MVC）：为本控制器内全部 8 个接口统一加上版本化路径前缀，
//   与 8182 端口的 `sp_svc_visitor_mybatis` 保持完全相同的 URL 结构。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：在编译期自动生成包含 `final` 字段 `visitorService` 的构造方法，
//   Spring 容器发现本类只有一个构造方法时会自动执行构造器注入，无需额外贴 `@Autowired`。
// 【规则级别】[工程规范] 生产代码统一使用构造器注入代替字段注入，保证依赖不可变且易于编写单元测试。
@RequiredArgsConstructor
// 【注解】@Tag（来自 SpringDoc OpenAPI 3）：在 Swagger UI（`http://localhost:8082/swagger-ui.html`）中将这 8 个接口归入同一个分组，
//   并清晰标明当前是纯 Spring Data JPA 实现。
@Tag(name = "Visitor API (JPA)", description = "访客留言、面试邀约与项目互动统计接口（纯 Spring Data JPA 实现）")
public class VisitorController {

    // 【依赖来源】定义在 `sp_svc_visitor_jpa/.../service/VisitorService.java`，由 `@Service` 注册进 Spring 容器并经由上方构造器注入。
    private final VisitorService visitorService;

    // =========================================================================
    // 【分区】一、访客留言与面试邀约接口（公开查询、提交、后台全量查询、审核、删除）
    // =========================================================================

    /**
     * 【作用与原理】返回所有已经过管理员审核通过（{@code approved = true}）的公开留言列表，供前台留言墙展示。
     * 未审核留言和待确认的私密面试邀约不会在此接口返回，保障首页展示内容安全。
     */
    // 【注解】@GetMapping("/messages")（来自 Spring MVC）：将 HTTP `GET /api/v1/visitor/messages` 请求映射到本只读查询方法。
    @GetMapping("/messages")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：为 Swagger 在线文档补充接口中文说明。
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 【作用与原理】接收访客提交的留言或面试邀约请求，在调用业务层之前提取客户端来源标识与追踪编号，
     * 并通过 Java 25 {@link ScopedValue} 开启受控的只读追踪作用域。当业务方法执行结束走出作用域代码块时，
     * 追踪编号会自动清除回收，彻底避免传统 {@code ThreadLocal} 忘记清理导致的内存泄漏和跨请求串号问题。
     * 【数据流向】HTTP JSON -> {@link CreateVisitorMessageRequest}（触发 {@code @Valid} 校验）
     * -> {@code ScopedValue} 写入 {@code traceId} -> {@code VisitorService#submitMessage} 写入数据库并触发独立审计与提交后异步事件
     * -> 返回包含最新记录和 {@code trace_id} 的 {@link ApiResponse}。
     */
    // 【注解】@PostMapping("/messages")（来自 Spring MVC）：将 HTTP `POST /api/v1/visitor/messages` 写请求映射到本方法，
    //   同时接收前台访客留言表单和数字分身服务代发的面试邀约。
    @PostMapping("/messages")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：在在线文档中注明本接口包含 `ScopedValue` 追踪与 `REQUIRES_NEW` 独立事务审计。
    @Operation(summary = "提交访客留言或面试邀约（内置 JDK 25 ScopedValue 追踪与 REQUIRES_NEW 审计）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@Valid（来自 Jakarta Validation）：要求 Spring MVC 在反序列化 JSON 后立即执行 `CreateVisitorMessageRequest` 上的校验注解；
            //   只要姓名或正文为空白或超过长度限制，请求会立刻被拦截并交由全局异常处理器返回 400 错误 JSON。
            @Valid
            // 【注解】@RequestBody（来自 Spring MVC）：读取 HTTP 请求体 JSON 并由 Jackson 反序列化为不可变的 Java 25 record 参数对象。
            @RequestBody CreateVisitorMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        // 【作用与原理】经过网关或 Nginx 反向代理时，`X-Forwarded-For` 可能包含逗号分隔的多跳代理地址，最左侧第一段才是真实客户端地址。
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 【作用与原理】开启 Java 25 `ScopedValue` 只读作用域：作用域内的 `VisitorService` 无需增加参数就能直接读到 `traceId`，
        // 退出 `.call(...)` Lambda 后框架自动释放上下文，不会污染复用线程。
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        return ApiResponse.ok(saved, traceId);
    }

    /**
     * 【作用与原理】返回包含未审核与已审核在内的全部访客留言列表（按创建时间倒序），专门供 {@code sp_svc_admin} 管理后台审核使用。
     */
    // 【注解】@GetMapping("/messages/all")（来自 Spring MVC）：将 HTTP `GET /api/v1/visitor/messages/all` 请求映射到本方法。
    @GetMapping("/messages/all")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明该端点为管理后台专用全量列表查询接口，与前台公开接口区分开。
    @Operation(summary = "查询全部访客留言（供 sp_svc_admin 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    /**
     * 【作用与原理】审核通过指定主键的访客留言，将其 {@code approved} 状态更新为 {@code true} 使其在前台公开展示。
     * 如果指定主键不存在，业务层会抛出 404 {@code BusinessException} 并由全局异常处理器转为标准 404 JSON。
     */
    // 【注解】@PatchMapping("/messages/{id}/approve")（来自 Spring MVC）：将 HTTP `PATCH` 局部更新请求映射到本方法。
    // 【规则级别】[工程规范] 这里只修改 `approved` 单个布尔状态位，不覆盖整条留言正文，因此采用 `PATCH` 比全量替换的 `PUT` 更贴切。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明本接口用于将待审核留言审核放行。
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：从 URL 路径占位符 `{id}` 提取留言主键并转换为 `Long`；
            //   因为根构建脚本开启了 `-parameters` 编译选项，Spring 可以按参数名 `id` 自动匹配占位符。
            @PathVariable Long id) {
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    /**
     * 【作用与原理】按主键删除指定留言，供管理员清理垃圾留言或过期测试记录；删除成功后返回 {@code code = 200}、{@code data = null} 的成功响应。
     */
    // 【注解】@DeleteMapping("/messages/{id}")（来自 Spring MVC）：将 HTTP `DELETE /api/v1/visitor/messages/{id}` 删除请求映射到本方法。
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明本接口按主键删除指定留言，目标不存在时返回 404 错误提示。
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable（来自 Spring MVC）：提取 URL 路径中的留言主键 `{id}` 传给业务层执行校验与删除。
            @PathVariable Long id) {
        visitorService.deleteMessage(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】二、作品互动统计接口（查询榜单、原子点赞、原子浏览计数）
    // =========================================================================

    /**
     * 【作用与原理】查询全部作品的累计点赞数和浏览数榜单（按点赞数降序排列），供前端作品集页面首屏渲染时按 {@code project_slug} 拼装展示。
     */
    // 【注解】@GetMapping("/stats")（来自 Spring MVC）：将 HTTP `GET /api/v1/visitor/stats` 查询请求映射到本方法。
    @GetMapping("/stats")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明本接口返回所有作品的实时点赞与浏览统计列表。
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    /**
     * 【作用与原理】为指定作品短标识原子增加一次点赞数并返回最新统计快照。
     * 底层直接执行数据库级原子 {@code UPDATE}，防止高并发下多个访客同时点赞造成计数覆盖丢失。
     */
    // 【注解】@PostMapping("/stats/{slug}/like")（来自 Spring MVC）：将 HTTP `POST /api/v1/visitor/stats/{slug}/like` 请求映射到本方法。
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明本接口使用数据库原子递增为作品点赞加一。
    @Operation(summary = "为指定项目点赞（数据库原子递增防并发丢赞）")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 【注解】@PathVariable（来自 Spring MVC）：提取 URL 路径占位符 `{slug}`（例如 `flsp-monorepo`），
            //   通过轻量级业务短标识与简历服务里的作品数据松耦合关联，无需跨库物理外键。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    /**
     * 【作用与原理】为指定作品短标识原子增加一次浏览量并返回最新统计快照，通常在访客打开作品详情页时由前端静默上报。
     */
    // 【注解】@PostMapping("/stats/{slug}/view")（来自 Spring MVC）：将 HTTP `POST /api/v1/visitor/stats/{slug}/view` 请求映射到本方法。
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation（来自 SpringDoc OpenAPI 3）：说明本接口使用数据库原子递增累加作品浏览数。
    @Operation(summary = "为指定项目增加浏览数（数据库原子递增）")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 【注解】@PathVariable（来自 Spring MVC）：提取路径占位符 `{slug}` 交给业务层规范化（去空白转小写）后执行原子加一。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
