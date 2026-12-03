package me.eneisyou.sp_svc_visitor_mybatis.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_visitor_mybatis.context.VisitorTraceContext;
import me.eneisyou.sp_svc_visitor_mybatis.dto.CreateVisitorMessageRequest;
import me.eneisyou.sp_svc_visitor_mybatis.service.VisitorService;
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
 * 【L1 文件定位】访客留言、面试邀约与互动统计 REST 接口控制器（纯 MyBatis 版，端口 8182）
 * <p>
 * - 契约对称承诺：本控制器暴露的全部 8 个 HTTP 路径、请求方法、参数校验规则与 JSON 响应信封与
 *   {@code sp_svc_visitor_jpa}（端口 8082）100% 逐字节保持一致，确保两套持久层对照组对前端与下游服务完全透明可互换。
 * - 上下游引用：
 *   * 上游调用方：Flutter 前端 {@code fl_app_client}、数字分身 {@code sp_svc_twin} 以及管理后台 {@code sp_svc_admin}；
 *   * 下游业务层：统一交由 {@link VisitorService} 处理防刷限流、纯 MyBatis 读写与事务编排。
 */
// 【注解】@RestController：将 @Controller 与 @ResponseBody 组合声明，表明本控制器全部接口直接把对象序列化为 JSON 响应体。
//   HTTP 请求在 Java 25 虚拟线程中进入这里后，返回值会统一包装成公共库 ApiResponse 信封回给调用方。
@RestController
// 【注解】@RequestMapping：为本控制器下全部 8 个端点统一设定版本化路径前缀 /api/v1/visitor，与 JPA 版 8082 端口保持分毫不差。
//   这样前端或反向代理只需要把目标端口从 8082 切到 8182，就能零代码改动切到纯 MyBatis 实现。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor：Lombok 编译期注解，为下方唯一的 final 业务层依赖生成构造器，交给 Spring 自动完成构造器注入。
//   构造器注入能杜绝运行期依赖被意外篡改，也让控制层代码干净简短且方便单元测试。
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 文档分组注解，在本地 Swagger 页面（http://localhost:8182/swagger-ui.html）把本类端点归为一组。
//   分组名称明确标注 MyBatis 标识，方便研发人员同时打开 8082 与 8182 两个文档页面并排对比测试。
@Tag(name = "Visitor API (MyBatis)", description = "访客留言、面试邀约与项目互动统计接口（100% 纯 MyBatis 4.0.1 实现）")
public class VisitorController {

    private final VisitorService visitorService;

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/messages 路由到本方法，用于向前台展示所有已通过审核的公开留言。
    //   尚未审核的留言与面试邀约会在 SQL 查询阶段被 WHERE approved = TRUE 直接过滤掉，确保前台展示安全可控。
    @GetMapping("/messages")
    // 【注解】@Operation：在 Swagger 文档中提供清晰的中文接口说明，帮助前端开发与测试同学快速确认该只读端点的用途。
    //   返回值统一装入 ApiResponse 成功信封，字段全部按跨端蛇形协议输出。
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 接收访客留言或面试邀约提交请求，并在入口使用 Java 25 {@link ScopedValue} 设置只读链路追踪码。
     * 作用域结束后 JVM 会自动销毁这份追踪码，彻底省去手动清理且天然适配高并发虚拟线程。
     */
    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/messages 写请求路由到本方法，统一接待前台表单和数字分身代发邀约。
    //   成功写入后同步在响应信封里回传本次请求使用的 trace_id，方便前端或日志系统对齐排查。
    @PostMapping("/messages")
    // 【注解】@Operation：在 OpenAPI 文档中注明本写接口内置了 Java 25 ScopedValue 链路追踪、每分钟限流保护和独立事务审计。
    //   调用方若传入 X-Trace-Id 请求头会被直接沿用，未传入则自动分配短随机追踪编号。
    @Operation(summary = "提交访客留言或面试邀约（内置 JDK 25 ScopedValue 追踪与 REQUIRES_NEW 审计）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@Valid：触发 CreateVisitorMessageRequest 上的 Jakarta 校验注解（如 @NotBlank 与 @Size），拦截非法空白或超长输入。
            //   校验失败后会立刻由公共库 GlobalExceptionHandler 接管并输出标准 400 JSON 错误信封，不会把脏请求放进数据库。
            @Valid
            // 【注解】@RequestBody：让 Spring MVC 通过 Jackson 读取请求正文 JSON 并构造成不可变的 Java 25 record 入参。
            //   无论前端发蛇形 visitor_name 还是内部微服务发驼峰 visitorName，都能靠 @JsonAlias 无缝反序列化。
            @RequestBody CreateVisitorMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        // 兼容反向代理链路：若请求头带多个逗号分隔地址，最前面一段才是真实来访客户端地址，用来作为防刷限流键。
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 开启 Java 25 ScopedValue 受控作用域：在作用域内零参读取 traceId，退出花括号瞬间自动清理回收。
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        return ApiResponse.ok(saved, traceId);
    }

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/messages/all 路由到本方法，拉取包含未审核项在内的全量留言记录。
    //   该端点专门提供给 sp_svc_admin 管理后台使用，让管理员可以一站式查看并决定审核放行或删除。
    @GetMapping("/messages/all")
    // 【注解】@Operation：在接口文档中标明本端点返回全部状态留言，与前台公开列表 /messages 职责清晰分离。
    //   底层由 VisitorMessageMapper 按创建时间与主键倒序返回，保证最新提交永远排在最前。
    @Operation(summary = "查询全部访客留言（供 sp_svc_admin 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    // 【注解】@PatchMapping：把 HTTP PATCH /api/v1/visitor/messages/{id}/approve 路由到本方法，执行局部审核状态变更。
    //   仅修改 approved 标志位而不改动留言正文，使用 PATCH 方法准确传达局部更新的 HTTP 语义。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation：在 Swagger 文档里说明本接口把指定主键的留言审核状态置为已通过并返回最新记录详情。
    //   若编号不存在，底层会抛出 404 BusinessException 并由全局异常处理器转为标准 404 响应。
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：从 URL 路径占位符 {id} 提取待审核留言的自增主键，转成长整型 Long 后交给业务层处理。
            //   配合根工程开启的 -parameters 编译参数，框架能直接按形参名 id 精准匹配路径变量。
            @PathVariable Long id) {
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    // 【注解】@DeleteMapping：把 HTTP DELETE /api/v1/visitor/messages/{id} 路由到本方法，供后台删除垃圾留言或过期测试条目。
    //   删除完成后返回标准 200 空数据信封，目标不存在时返回 404 错误信封。
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation：在接口文档中说明本端点按主键精准删除单条留言，底层直接通过 MyBatis DELETE 受影响行数校验存在性。
    //   相比先查再删少一次往返，但对外错误码和响应结构与 JPA 版完全一致。
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：从路径占位符 {id} 中读取待删除留言编号，传入业务层执行事务删除操作。
            //   若路径传入非数字文本会在进入方法前被框架直接拦下返回 400 参数错误。
            @PathVariable Long id) {
        visitorService.deleteMessage(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/stats 路由到本方法，返回按点赞数降序排列的全部作品统计榜单。
    //   前端作品集页面通过该端点批量获取点赞数和浏览数，避免为每个作品卡片单独发一次请求。
    @GetMapping("/stats")
    // 【注解】@Operation：在 Swagger 页面注明本只读端点用于拉取所有作品的最新互动计数榜单。
    //   返回的列表项遵循统一蛇形字段协议 project_slug、like_count 与 view_count。
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/stats/{slug}/like 路由到本方法，为指定作品执行数据库原子点赞加一。
    //   底层直接跑单条 UPDATE like_count = like_count + 1 语句，确保并发点赞零丢失。
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation：在接口文档中说明本端点原子递增作品点赞总数并回传最新计数快照，全新作品会自动初始化首行记录。
    //   这样前端在用户点击爱心按钮后可以直接用响应里的新数字刷新界面。
    @Operation(summary = "为指定项目点赞（MyBatis 原子 SQL 递增防并发丢赞）")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 【注解】@PathVariable：提取路径占位符 {slug} 里的作品唯一短标识，交给业务层规范化后执行原子递增 SQL。
            //   该短标识是访客服务与简历服务之间的唯一松耦合逻辑关联键。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/stats/{slug}/view 路由到本方法，为指定作品执行数据库原子浏览加一。
    //   与点赞端点采用完全一致的原子递增与自动初始化策略，保证统计数据真实准确。
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation：在 Swagger 页面说明本接口用于累加作品浏览量并返回最新互动统计数据。
    //   如果传入大小写混合的 slug，业务层会统一转为小写避免建出重复统计行。
    @Operation(summary = "为指定项目增加浏览数（MyBatis 原子 SQL 递增）")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 【注解】@PathVariable：从路径占位符 {slug} 中取出目标作品短标识，传给 VisitorService 执行浏览计数原子加一。
            //   空白或纯空格的非法标识会被业务层直接拦截并返回 400 业务异常。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
