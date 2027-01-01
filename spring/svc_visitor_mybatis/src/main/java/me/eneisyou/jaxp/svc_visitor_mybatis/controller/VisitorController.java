// 声明本类所属包路径，位于纯 MyBatis 访客业务模块的 Web 控制器（Controller）包下
package me.eneisyou.jaxp.svc_visitor_mybatis.controller;

// 引入 OpenAPI 3 单接口文档描述注解，用于 Swagger UI 展示摘要
import io.swagger.v3.oas.annotations.Operation;
// 引入 OpenAPI 3 控制器分组标签注解
import io.swagger.v3.oas.annotations.tags.Tag;
// 引入 Servlet HTTP 请求对象，用于读取 X-Forwarded-For、远端 IP 和 X-Trace-Id 请求头
import jakarta.servlet.http.HttpServletRequest;
// 引入 Jakarta Bean Validation 级联校验触发注解
import jakarta.validation.Valid;
// 引入 Lombok 必需参数构造器注解，自动生成构造器注入 VisitorService
import lombok.RequiredArgsConstructor;
// 引入公共不可变作品互动统计 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 引入公共不可变访客留言 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 引入全局统一 HTTP JSON 响应外层包装对象（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 引入 Java 25 ScopedValue 全链路追踪上下文工具类（同模块 context/VisitorTraceContext.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.context.VisitorTraceContext;
// 引入提交留言/邀约 HTTP 请求入参 record（同模块 dto/CreateVisitorMessageRequest.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
// 引入纯 MyBatis 访客业务核心服务（同模块 service/VisitorService.java）
import me.eneisyou.jaxp.svc_visitor_mybatis.service.VisitorService;
// 引入 Spring MVC HTTP DELETE 路由映射注解
import org.springframework.web.bind.annotation.DeleteMapping;
// 引入 Spring MVC HTTP GET 路由映射注解
import org.springframework.web.bind.annotation.GetMapping;
// 引入 Spring MVC HTTP PATCH 局部更新路由映射注解
import org.springframework.web.bind.annotation.PatchMapping;
// 引入 Spring MVC URL 路径占位符参数绑定注解
import org.springframework.web.bind.annotation.PathVariable;
// 引入 Spring MVC HTTP POST 路由映射注解
import org.springframework.web.bind.annotation.PostMapping;
// 引入 Spring MVC HTTP 请求体 JSON 反序列化注解
import org.springframework.web.bind.annotation.RequestBody;
// 引入 Spring MVC 控制器统一路径前缀注解
import org.springframework.web.bind.annotation.RequestMapping;
// 引入 Spring MVC REST 控制器组合注解
import org.springframework.web.bind.annotation.RestController;

// 引入 JDK List 集合，承载留言列表与作品统计榜单返回值
import java.util.List;

/**
 * 【文件定位】纯 MyBatis 版访客留言、面试邀约与互动统计 REST 控制器
 *            （{@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/controller/VisitorController.java}）
 *
 * - 所属层级：访客互动域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Web REST 接口（Controller）层。
 * - 【作用与原理】
 *   对外暴露 {@code /api/v1/visitor/**} 共 8 个 REST 端点，涵盖：
 *   1. 公开已审核留言查询与访客提交留言/面试邀约（内置 Java 25 {@code ScopedValue} 全链路追踪作用域）；
 *   2. 管理员全量留言查看、局部 {@code PATCH} 审核通过与按主键删除；
 *   3. 作品热度榜单查询、数据库行锁内原子点赞加一与原子浏览加一。
 *   所有响应统一封装在 {@link ApiResponse} JSON 中；校验失败（400）、记录不存在（404）、频次超限（429）等异常
 *   均交由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 统一拦截转换。
 * - 【调用链路】
 *   1. 外部客户端：React 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js} 经单体 {@code app_mybatis} 访问 {@code /api/v1/visitor/**}
 *      -&gt; 本控制器 -&gt; {@link VisitorService} -&gt; MyBatis {@code @Mapper} + {@code VisitorAuditManager}（{@code REQUIRES_NEW}） + {@code VisitorEventPublisher}（{@code AFTER_COMMIT}） -&gt; {@link ApiResponse} JSON；
 *   2. 同进程模块：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java} 和
 *      {@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/ai/TwinResumeAiTools.java} 不经过本控制器，
 *      直接经 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java} 进程内调用 {@link VisitorService}。
 * - 【对比学习】
 *   全部 8 个 URL 路径、HTTP 动词、请求体约束和响应字段，与对照组
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/controller/VisitorController.java} 100% 一致。
 */
// 【注解】@RestController（来自 Spring WebMVC）：等价于 `@Controller + @ResponseBody`，所有方法返回值直接经 Jackson 3 转为 JSON 响应体。
@RestController
// 【注解】@RequestMapping("/api/v1/visitor")（来自 Spring WebMVC）：为本类全部 8 个接口统一加上版本化根路径 `/api/v1/visitor`；
//   等效替代为在每个方法映射注解中完整写全路径。
// 【规则级别】《工程规范》 与对照组 `svc_visitor_jpa` 保持路径 100% 对称。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：为 `private final VisitorService visitorService` 生成单参构造器，由 Spring 自动完成构造器注入；
//   等效于手工编写构造器。
@RequiredArgsConstructor
// 【注解】@Tag（来自 Swagger / OpenAPI 3）：在 Swagger UI 中归类本组接口并标明底层为纯 MyBatis 实现。
@Tag(name = "Visitor API (MyBatis)", description = "访客留言、面试邀约与项目互动统计接口（100% 纯 MyBatis 4.0.1 实现）")
public class VisitorController {

    // 访客核心业务服务（定义于同模块 service/VisitorService.java），经 Spring 套上 `@Transactional`、`@ConcurrencyLimit(20)` 与 `@AuditLog` 代理后注入
    private final VisitorService visitorService;

    // =========================================================================
    // 【分区】一、访客留言与面试邀约接口（公开展示、提交、后台审核与删除）
    // =========================================================================

    /**
     * 【作用与原理】返回所有已通过管理员审核（{@code approved = TRUE}）的前台公开留言，未审核记录在 SQL 查询阶段即过滤。
     *
     * @return 包含已审核留言列表的统一成功响应
     */
    // 【注解】@GetMapping("/messages")（来自 Spring WebMVC）：映射 `GET /api/v1/visitor/messages`；等效于 `@RequestMapping(path = "/messages", method = RequestMethod.GET)`。
    @GetMapping("/messages")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        // 调用 Service 查询已审核留言并包装为 code=200 统一响应
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 【作用与原理】接收访客提交的留言或面试邀约：
     * 1. 从请求头解析客户端来源标识 {@code clientKey}（优先取反向代理头 {@code X-Forwarded-For} 第一段 IP，缺失则回退直连远端 IP）；
     * 2. 解析或生成链路追踪编号 {@code traceId}（优先沿用 {@code X-Trace-Id}，缺失则生成 {@code vis-xxxxxxxx}）；
     * 3. 使用 Java 25 {@code ScopedValue.where(TRACE_ID, traceId).call(...)} 开启受控作用域调用 {@link VisitorService#submitMessage}，
     *    作用域结束自动解绑无泄漏，并将 {@code traceId} 写入 {@link ApiResponse} 的 {@code trace_id} 字段一并返回。
     *
     * @param request 经过 {@code @Valid} 校验的访客留言/邀约请求对象（定义于同模块 {@code dto/CreateVisitorMessageRequest.java}）
     * @param httpRequest 当前 Servlet HTTP 请求对象，用于读取 {@code X-Forwarded-For}、远端 IP 和 {@code X-Trace-Id} 请求头
     * @return 包含落库后留言 DTO 及本次追踪编号 {@code traceId} 的统一成功响应
     */
    // 【注解】@PostMapping("/messages")（来自 Spring WebMVC）：映射 `POST /api/v1/visitor/messages`；等效于 `@RequestMapping(path = "/messages", method = RequestMethod.POST)`。
    @PostMapping("/messages")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明本接口内置 Java 25 `ScopedValue` 追踪、滑动窗口限流与 `REQUIRES_NEW` 独立审计。
    @Operation(summary = "提交访客留言或面试邀约（内置 JDK 25 ScopedValue 追踪与 REQUIRES_NEW 审计）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 客户端提交的访客留言/邀约请求体，类定义见 `spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/dto/CreateVisitorMessageRequest.java`
            // 【注解】@Valid（来自 Jakarta Bean Validation）：进入方法体前触发 `@NotBlank`/`@Size` 校验，不合法时转 HTTP 400；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody（来自 Spring WebMVC）：将 HTTP 请求正文 JSON（兼容蛇形与驼峰键）反序列化为 Java 25 `record`。
            @Valid @RequestBody CreateVisitorMessageRequest request,
            // Spring MVC 自动注入的当前 Jakarta Servlet 请求对象，用于读取反向代理头 `X-Forwarded-For`、直连 `remoteAddr` 与追踪头 `X-Trace-Id`
            HttpServletRequest httpRequest
    ) {
        // 兼容 GCP Cloud Run / 阿里云 FC 3.0 网关透传：若 X-Forwarded-For 存在逗号分隔多段 IP，取最左侧真实源客户端地址作为限流键
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        // 解析或自动生成本次请求的全链路追踪编号（逻辑见 context/VisitorTraceContext.java）
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 开启 Java 25 ScopedValue 受控作用域：下游 Service 与 REQUIRES_NEW 审计直接读取 TRACE_ID，离开此 lambda 后自动销毁不串号
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        // 将落库后的留言 DTO 与本次 `traceId` 一并封装在统一响应中返回给前端
        return ApiResponse.ok(saved, traceId);
    }

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言列表，供管理后台（如 {@code svc_admin_vendor} 或调试接口）审核与清理使用。
     *
     * @return 包含全量留言列表的统一成功响应
     */
    // 【注解】@GetMapping("/messages/all")（来自 Spring WebMVC）：映射 `GET /api/v1/visitor/messages/all`；等效于 `@RequestMapping(path = "/messages/all", method = RequestMethod.GET)`。
    @GetMapping("/messages/all")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：注明本接口返回全部状态留言。
    @Operation(summary = "查询全部访客留言（供 svc_admin_vendor 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        // 调用 Service 查询全表留言并包装为统一响应返回
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    /**
     * 【作用与原理】将指定主键的留言标记为已审核通过（{@code approved = true}），返回最新留言详情；主键不存在时抛 HTTP 404。
     *
     * @param id 待审核通过的留言主键 ID（对应列 {@code visitor.t_visitor_message.id}，来自 URL 路径占位符 <code>{id}</code>）
     * @return 更新为已审核状态后的留言 DTO 统一响应
     */
    // 【注解】@PatchMapping("/messages/{id}/approve")（来自 Spring WebMVC）：映射 `PATCH /api/v1/visitor/messages/{id}/approve`（使用 PATCH 精确表达仅局部修改 `approved` 状态位）；
    //   等效于 `@RequestMapping(path = "/messages/{id}/approve", method = RequestMethod.PATCH)`。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注审核通过接口摘要。
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 待审核留言的主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自请求路径 `/messages/{id}/approve`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 占位符 `{id}` 提取并转换为 `Long`；依赖 `put-tool` 的 `-parameters` 按形参名匹配，等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 调用 Service 执行定向 UPDATE 并回查最新记录返回
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    /**
     * 【作用与原理】按主键删除指定留言，记录不存在时抛 HTTP 404。
     *
     * @param id 待删除留言的主键 ID（对应列 {@code visitor.t_visitor_message.id}，来自 URL 路径占位符 <code>{id}</code>）
     * @return 无业务数据的 code=200 统一成功响应
     */
    // 【注解】@DeleteMapping("/messages/{id}")（来自 Spring WebMVC）：映射 `DELETE /api/v1/visitor/messages/{id}`；等效于 `@RequestMapping(path = "/messages/{id}", method = RequestMethod.DELETE)`。
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注删除留言接口摘要。
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 待删除留言主键 ID（对应列 `visitor.t_visitor_message.id`，类型为 JDK Long，源自请求路径 `/messages/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{id}` 并转换为 `Long`；传入非数字字符串时框架直接返回 400。
            @PathVariable Long id
    ) {
        // 调用 Service 按主键直接删除（受影响行数为 0 时抛 404）
        visitorService.deleteMessage(id);
        // 返回无载荷的 code=200 统一成功响应
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】二、项目作品互动统计接口（热度榜单、原子点赞加一、原子浏览加一）
    // =========================================================================

    /**
     * 【作用与原理】按点赞数降序返回全部作品的累计点赞与浏览统计榜单，方便前端一次性拉取所有卡片热度数据。
     *
     * @return 包含作品热度统计榜单的统一成功响应
     */
    // 【注解】@GetMapping("/stats")（来自 Spring WebMVC）：映射 `GET /api/v1/visitor/stats`；等效于 `@RequestMapping(path = "/stats", method = RequestMethod.GET)`。
    @GetMapping("/stats")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注作品统计榜单接口摘要。
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        // 调用 Service 查询全量作品统计榜单并包装为统一响应
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    /**
     * 【作用与原理】为指定作品执行数据库行锁内原子点赞加一并返回最新计数；新作品首次点赞时自动初始化首条统计记录。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，来自 URL 路径占位符 <code>{slug}</code>）
     * @return 包含最新点赞数与浏览数的统计 DTO 统一响应
     */
    // 【注解】@PostMapping("/stats/{slug}/like")（来自 Spring WebMVC）：映射 `POST /api/v1/visitor/stats/{slug}/like`；等效于 `@RequestMapping(path = "/stats/{slug}/like", method = RequestMethod.POST)`。
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明通过 MyBatis 原子 SQL 递增点赞数防高并发丢赞。
    @Operation(summary = "为指定项目点赞（MyBatis 原子 SQL 递增防并发丢赞）")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自请求路径 `/stats/{slug}/like`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{slug}` 传入业务层规整为小写后执行原子加一。
            @PathVariable String slug
    ) {
        // 委托 Service 执行数据库原子加一并回查最新计数返回
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    /**
     * 【作用与原理】为指定作品执行数据库行锁内原子浏览量加一并返回最新计数；新作品首次访问时自动初始化首条统计记录。
     *
     * @param slug 项目唯一短标识（对应列 {@code visitor.t_project_stats.project_slug}，来自 URL 路径占位符 <code>{slug}</code>）
     * @return 包含最新点赞数与浏览数的统计 DTO 统一响应
     */
    // 【注解】@PostMapping("/stats/{slug}/view")（来自 Spring WebMVC）：映射 `POST /api/v1/visitor/stats/{slug}/view`；等效于 `@RequestMapping(path = "/stats/{slug}/view", method = RequestMethod.POST)`。
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明通过 MyBatis 原子 SQL 递增浏览数。
    @Operation(summary = "为指定项目增加浏览数（MyBatis 原子 SQL 递增）")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 作品唯一短标识（对应列 `visitor.t_project_stats.project_slug`，类型为 JDK String，源自请求路径 `/stats/{slug}/view`；纯空白会被业务层拦回 400）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{slug}` 绑定到本形参。
            @PathVariable String slug
    ) {
        // 委托 Service 执行数据库原子浏览加一并回查最新计数返回
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
