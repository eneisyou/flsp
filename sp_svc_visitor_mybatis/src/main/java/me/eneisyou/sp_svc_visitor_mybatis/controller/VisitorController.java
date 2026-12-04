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
 * 【文件定位】访客留言、面试邀约与互动统计 REST 接口控制器（sp_svc_visitor_mybatis/.../controller/VisitorController.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 版，默认端口 8182）-> Web REST 接口控制层。
 * - 【作用与原理】
 *   对外暴露 8 个标准 REST 接口，覆盖公开留言浏览、提交留言或面试邀约（附带 Java 25 {@code ScopedValue} 全链路追踪）、
 *   管理后台全量查看/审核通过/删除，以及作品点赞、浏览原子累加与热度榜单查询。
 *   所有返回值都统一包装在公共库 {@link ApiResponse} 外层 JSON 对象中；任何参数校验错误或业务异常均由
 *   {@code sp_lib_config/.../web/GlobalExceptionHandler} 自动拦截并转成标准错误 JSON。
 * - 【依赖来源】
 *   1. 本类标注 {@code @RestController}，由启动类包扫描自动注册进 Spring MVC；
 *   2. 构造器依赖的 {@link VisitorService} 定义在 {@code service/VisitorService.java}，由 Spring 生成动态代理
 *      （附加 {@code @Transactional}、{@code @ConcurrencyLimit}、{@code @AuditLog} 拦截能力）后注入本控制器；
 *   3. 统一返回包装类 {@link ApiResponse} 与 DTO 定义在纯 Java 公共库 {@code ja_lib_common}。
 * - 【调用链路】
 *   Flutter 前端 {@code fl_app_client} / 数字分身 {@code sp_svc_twin} / 管理后台 {@code sp_svc_admin}
 *   -> Java 25 虚拟线程驱动的内嵌 Tomcat 接收 HTTP 请求 -> 本控制器解析路径参数、校验请求体并设置 {@code ScopedValue} 追踪编号
 *   -> 调用 {@link VisitorService} 执行限流、事务、MyBatis SQL 与事件发布 -> 返回 {@link ApiResponse} JSON。
 * - 【对比学习】
 *   本控制器的全部 8 个 URL 路径、HTTP 方法、请求体校验规则与 JSON 响应格式与 {@code sp_svc_visitor_jpa}（8082 端口）完全一致，
 *   调用方只需把地址从 8082 切换到 8182，即可在不改动任何调用代码的前提下无缝切换底层持久层实现。
 */
// 【注解】@RestController（Spring MVC）：组合了 @Controller 与 @ResponseBody，表示所有处理方法的返回值都会直接序列化为 JSON 响应体。
@RestController
// 【注解】@RequestMapping("/api/v1/visitor")（Spring MVC）：为本类全部 8 个接口统一加上版本化路径前缀 /api/v1/visitor。
// 【规则级别】[工程规范] 与 8082 端口的 JPA 版本保持路径完全一致，确保两套对照组可直接互换联调。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor（Lombok）：为下方的 final 字段 visitorService 生成构造器，由 Spring 自动完成构造器注入。
@RequiredArgsConstructor
// 【注解】@Tag（SpringDoc OpenAPI 3）：在 Swagger UI（http://localhost:8182/swagger-ui.html）中把本控制器的接口归类到统一分组。
@Tag(name = "Visitor API (MyBatis)", description = "访客留言、面试邀约与项目互动统计接口（100% 纯 MyBatis 4.0.1 实现）")
public class VisitorController {

    // 【依赖来源】定义在 service/VisitorService.java，由 @Service 注册并经 Spring 动态代理增强后自动注入。
    private final VisitorService visitorService;

    // =========================================================================
    // 【分区】一、访客留言与面试邀约接口（公开展示、提交、后台审核与删除）
    // =========================================================================

    /**
     * 【作用与原理】返回所有已通过管理员审核的公开访客留言列表，未审核条目在数据库查询阶段即被过滤。
     */
    // 【注解】@GetMapping("/messages")（Spring MVC）：映射 HTTP GET /api/v1/visitor/messages 到本方法。
    @GetMapping("/messages")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：为 Swagger 文档提供该只读接口的中文摘要说明。
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 【作用与原理】接收访客提交的留言或面试邀约，先从请求头解析客户端标识与链路追踪编号，
     * 再使用 Java 25 {@link ScopedValue} 开启受控作用域调用 {@link VisitorService#submitMessage}，
     * 退出作用域后追踪编号自动销毁，无需手动清理，同时将本次使用的 {@code traceId} 一并写入响应体 {@code trace_id} 字段返回。
     * 【数据流向】
     * HTTP JSON -> {@code CreateVisitorMessageRequest} -> {@code ScopedValue.where(TRACE_ID, traceId)}
     * -> {@code VisitorService#submitMessage}（限流 -> MyBatis 插库 -> {@code REQUIRES_NEW} 审计 -> {@code AFTER_COMMIT} 异步事件）
     * -> {@code ApiResponse.ok(saved, traceId)}。
     */
    // 【注解】@PostMapping("/messages")（Spring MVC）：映射 HTTP POST /api/v1/visitor/messages 写请求到本方法。
    @PostMapping("/messages")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：在在线文档中注明本写接口内置 Java 25 ScopedValue 追踪、限流保护与独立事务审计。
    @Operation(summary = "提交访客留言或面试邀约（内置 JDK 25 ScopedValue 追踪与 REQUIRES_NEW 审计）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@Valid（Jakarta Validation）：在进入方法体前触发 CreateVisitorMessageRequest 上的 @NotBlank、@Size 校验；
            //   校验失败立即抛出 MethodArgumentNotValidException，由 GlobalExceptionHandler 转为 HTTP 400 统一错误 JSON。
            @Valid
            // 【注解】@RequestBody（Spring MVC）：通过 Jackson 将 HTTP 请求正文 JSON 反序列化为不可变的 Java 25 record 参数。
            @RequestBody CreateVisitorMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        // 兼容反向代理链路：若 X-Forwarded-For 包含逗号分隔的多个地址，取最前面一段作为真实客户端标识用于每分钟防刷限流。
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 开启 Java 25 ScopedValue 受控作用域：下游服务与审计逻辑直接读取 TRACE_ID，离开此 lambda 作用域后自动回收不泄漏。
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        return ApiResponse.ok(saved, traceId);
    }

    /**
     * 【作用与原理】查询包含未审核项在内的全量留言列表，专供管理后台 {@code sp_svc_admin} 进行审核与清理操作。
     */
    // 【注解】@GetMapping("/messages/all")（Spring MVC）：映射 HTTP GET /api/v1/visitor/messages/all 到本方法。
    @GetMapping("/messages/all")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：注明本接口返回全部状态留言，与前台公开接口 /messages 区分开。
    @Operation(summary = "查询全部访客留言（供 sp_svc_admin 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    /**
     * 【作用与原理】将指定主键的留言标记为已审核通过，并返回最新记录详情；若编号不存在则由业务层抛出 404 异常。
     */
    // 【注解】@PatchMapping("/messages/{id}/approve")（Spring MVC）：映射 HTTP PATCH 请求，只局部修改 approved 标志位。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：说明本接口把指定留言置为已通过状态并返回最新数据。
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable（Spring MVC）：从 URL 路径占位符 {id} 中提取留言自增主键并转换为 Long。
            // 【作用与原理】根工程已开启 -parameters 编译参数，Spring 可直接按参数名 id 匹配路径变量。
            @PathVariable Long id) {
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    /**
     * 【作用与原理】按主键删除指定留言，供后台清理垃圾内容或测试数据；若记录不存在则由业务层抛出 404 异常。
     */
    // 【注解】@DeleteMapping("/messages/{id}")（Spring MVC）：映射 HTTP DELETE /api/v1/visitor/messages/{id} 到本方法。
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：说明本接口按主键删除单条留言，成功后返回标准 200 空数据响应。
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable（Spring MVC）：从路径占位符 {id} 提取待删除留言主键；传入非数字文本会被框架直接拦截返回 400。
            @PathVariable Long id) {
        visitorService.deleteMessage(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】二、项目作品互动统计接口（热度榜单、原子点赞、原子浏览）
    // =========================================================================

    /**
     * 【作用与原理】按点赞数降序返回全部作品的累计点赞与浏览统计榜单，方便前端一次拉取所有卡片热度数据。
     */
    // 【注解】@GetMapping("/stats")（Spring MVC）：映射 HTTP GET /api/v1/visitor/stats 到本方法。
    @GetMapping("/stats")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：说明本只读接口用于批量获取所有作品的点赞和浏览统计。
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    /**
     * 【作用与原理】为指定作品执行数据库级原子点赞加一并返回最新计数；若该作品尚无统计行，则自动初始化首行记录。
     */
    // 【注解】@PostMapping("/stats/{slug}/like")（Spring MVC）：映射 HTTP POST /api/v1/visitor/stats/{slug}/like 到本方法。
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：说明本接口使用 MyBatis 原子 SQL 递增点赞数，高并发下不丢赞。
    @Operation(summary = "为指定项目点赞（MyBatis 原子 SQL 递增防并发丢赞）")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 【注解】@PathVariable（Spring MVC）：提取路径占位符 {slug} 中的作品唯一短标识，传入业务层规整为小写后执行原子加一。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    /**
     * 【作用与原理】为指定作品执行数据库级原子浏览量加一并返回最新计数；若作品首次被访问，则自动新建统计记录。
     */
    // 【注解】@PostMapping("/stats/{slug}/view")（Spring MVC）：映射 HTTP POST /api/v1/visitor/stats/{slug}/view 到本方法。
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation（SpringDoc OpenAPI 3）：说明本接口通过 MyBatis 原子 SQL 递增作品浏览数并返回最新统计快照。
    @Operation(summary = "为指定项目增加浏览数（MyBatis 原子 SQL 递增）")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 【注解】@PathVariable（Spring MVC）：从路径占位符 {slug} 中读取作品短标识；空白字符会被业务层拦截并返回 400。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
