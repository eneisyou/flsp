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
 * 【L1 文件定位】访客留言、面试邀约与互动统计 REST 接口控制器（纯 JPA 版，端口 8082）
 * <p>
 * - 契约对称承诺：本控制器暴露的全部 8 个 HTTP 端点、路径前缀 {@code /api/v1/visitor}、入参结构与返回信封
 *   都与 {@code sp_svc_visitor_mybatis}（端口 8182）保持 100% 逐字节一致，前端与上游服务切换端口即可无缝互换！
 * - 上下游引用：
 *   * 上游调用方：Flutter 前端 {@code fl_app_client}（留言墙与点赞）、数字分身 {@code sp_svc_twin}（代发面试邀约）
 *     以及管理后台 {@code sp_svc_admin}（查看全量留言、审核通过与删除）；
 *   * 下游业务层：统一委派给 {@link VisitorService} 执行限流、事务与数据持久化，并在提交入口开启 Java 25 {@link ScopedValue} 追踪作用域。
 */
// 【注解】@RestController：把 @Controller 和 @ResponseBody 合二为一的接口控制器声明注解，说明本类所有方法都直接输出 JSON 数据而不是跳 HTML 页面。
//   当 HTTP 请求穿过内嵌 Tomcat 虚拟线程进入 Spring MVC 分发器后，返回值会自动经 Jackson 序列化成统一 ApiResponse 信封回给前端。
@RestController
// 【注解】@RequestMapping：给本控制器里全部 8 个接口统一加上版本化路径前缀 /api/v1/visitor，避免每个方法反复手写重复路径。
//   保持与 sp_svc_visitor_mybatis 完全相同的 URL 前缀，让网关、Flutter 前端和后台管理服务可以无感切换底层持久层实现。
@RequestMapping("/api/v1/visitor")
// 【注解】@RequiredArgsConstructor：Lombok 编译期注解，为下方唯一的 final 字段 visitorService 自动生成构造器，交给 Spring 执行构造器注入。
//   用构造器注入代替字段注入可以让依赖关系一目了然，也方便后续在不启动整套容器的情况下编写轻量级单元测试。
@RequiredArgsConstructor
// 【注解】@Tag：SpringDoc OpenAPI 3 接口文档分组注解，在本地 Swagger UI（http://localhost:8082/swagger-ui.html）里把这些接口归到一个折叠分组下。
//   同时在描述中标明当前访问的是纯 Spring Data JPA 对照实现，方便联调时一眼分清 8082 和 8182 两个端口。
@Tag(name = "Visitor API (JPA)", description = "访客留言、面试邀约与项目互动统计接口（纯 Spring Data JPA 实现）")
public class VisitorController {

    private final VisitorService visitorService;

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/messages 请求路由到本只读方法，专门向外部访客展示已经过审核的公开留言。
    //   所有尚未通过管理员审核的留言和私密面试邀约都不会从这里漏出去，保证主页内容安全。
    @GetMapping("/messages")
    // 【注解】@Operation：为本查询接口补充 OpenAPI 中文摘要说明，让前端工程师和联调者在 Swagger 页面上直接看懂接口用途。
    //   返回的数据外壳是公共库 ja_lib_common 的 ApiResponse，保证所有微服务返回格式高度统一。
    @Operation(summary = "查询公开展示（已审核）的访客留言")
    public ApiResponse<List<VisitorMessageDto>> listApprovedMessages() {
        return ApiResponse.ok(visitorService.listApprovedMessages());
    }

    /**
     * 接收访客留言或面试邀约提交请求，并在进入业务层前通过 Java 25 {@link ScopedValue} 设置本次请求的只读追踪码。
     * 等业务调用退出花括号作用域时，追踪码会自动清空回收，不需要像老式 {@code ThreadLocal} 那样战战兢兢手写 {@code finally remove()}。
     */
    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/messages 写请求路由到本方法，同时接待前台表单留言与数字分身代发的面试邀约。
    //   成功落库后不仅返回刚创建的留言 DTO，还会把本次请求的 trace_id 一起放进响应信封方便前后端对齐日志。
    @PostMapping("/messages")
    // 【注解】@Operation：在 Swagger 在线文档里注明本写接口内置了 Java 25 ScopedValue 链路追踪与每分钟防刷限流保护。
    //   如果客户端在请求头里带上 X-Trace-Id，服务端会沿用它串联全链路；没带就会自动生成短随机追踪码。
    @Operation(summary = "提交访客留言或面试邀约（内置 JDK 25 ScopedValue 追踪与 REQUIRES_NEW 审计）")
    public ApiResponse<VisitorMessageDto> submitMessage(
            // 【注解】@Valid：指示 Spring MVC 在把 JSON 转成 CreateVisitorMessageRequest 之后立刻触发 Jakarta 参数校验规则。
            //   只要访客姓名或正文为空、或超过长度限制，请求根本不会进入业务层，直接由公共库全局异常处理器统一返回 400 错误信封。
            @Valid
            // 【注解】@RequestBody：告诉 Spring MVC 从 HTTP 请求正文中读取 JSON 文本，并通过 Jackson 反序列化为不可变的 Java 25 record 入参。
            //   得益于 record 上配好的 @JsonAlias，前端发来的蛇形字段和内部服务发来的驼峰字段在这里都能顺利解析。
            @RequestBody CreateVisitorMessageRequest request,
            HttpServletRequest httpRequest
    ) {
        // 经过云平台网关或 Nginx 反向代理时，X-Forwarded-For 可能带多个逗号分隔地址，最前面一段才是真实来访客户端地址。
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String clientKey = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].trim()
                : httpRequest.getRemoteAddr();
        String traceId = VisitorTraceContext.resolveOrGenerate(httpRequest.getHeader("X-Trace-Id"));

        // 开启 Java 25 ScopedValue 受控只读作用域：作用域内的业务层与独立事务审计都能零参数读到 traceId，出块立刻自动释放。
        VisitorMessageDto saved = ScopedValue.where(VisitorTraceContext.TRACE_ID, traceId)
                .call(() -> visitorService.submitMessage(request, clientKey));
        return ApiResponse.ok(saved, traceId);
    }

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/messages/all 路由到本方法，返回含未审核项在内的全量留言清单。
    //   该端点主要供 sp_svc_admin 管理后台调用，让博主能够在一个列表里集中审核最新收到的访客留言和面试邀约。
    @GetMapping("/messages/all")
    // 【注解】@Operation：在 Swagger 文档中清晰标注这是供管理后台使用的全量查询接口，与上面的公开列表形成明确区分。
    //   数据按最新提交时间倒序排列，便于管理员优先处理刚刚进来的待审核记录。
    @Operation(summary = "查询全部访客留言（供 sp_svc_admin 管理后台审核使用）")
    public ApiResponse<List<VisitorMessageDto>> listAllMessages() {
        return ApiResponse.ok(visitorService.listAllMessages());
    }

    // 【注解】@PatchMapping：把 HTTP PATCH /api/v1/visitor/messages/{id}/approve 路由到本方法，用于执行局部状态更新。
    //   这里只把单条留言的 approved 标志从 false 改成 true，不覆盖留言正文，用 PATCH 比用全量替换的 PUT 更符合 REST 设计规范。
    @PatchMapping("/messages/{id}/approve")
    // 【注解】@Operation：在 Swagger 页面说明本接口用于把指定编号的待审核留言放行到前台公开墙展示。
    //   如果传入的留言主键不存在，业务层会抛出 404 业务异常并由统一异常处理器转成标准 404 JSON。
    @Operation(summary = "审核通过指定留言")
    public ApiResponse<VisitorMessageDto> approveMessage(
            // 【注解】@PathVariable：从 URL 路径模板占位符 {id} 中提取留言主键并自动转成长整型 Long 传给业务层。
            //   因为根构建脚本开启了 -parameters 编译参数，Spring Boot 4 能直接根据形参名 id 精准匹配路径变量。
            @PathVariable Long id) {
        return ApiResponse.ok(visitorService.approveMessage(id));
    }

    // 【注解】@DeleteMapping：把 HTTP DELETE /api/v1/visitor/messages/{id} 路由到本方法，供管理员清理垃圾留言或过期测试数据。
    //   删除成功后返回 code 为 200、data 为 null 的标准空载荷成功信封，方便前端判断操作完成。
    @DeleteMapping("/messages/{id}")
    // 【注解】@Operation：在 OpenAPI 文档中注明本接口按主键删除单条留言，不存在时同样返回规范的 404 错误提示。
    //   底层由 VisitorService 的读写事务保证存在性检查与删除动作干净落盘。
    @Operation(summary = "删除指定留言")
    public ApiResponse<Void> deleteMessage(
            // 【注解】@PathVariable：从请求 URL 路径里提取出待删除留言的主键编号 {id}，交给业务层执行校验与删除。
            //   使用强类型 Long 还能提前挡住非法字母路径输入，避免无效参数流进持久层。
            @PathVariable Long id) {
        visitorService.deleteMessage(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：把 HTTP GET /api/v1/visitor/stats 路由到本方法，一次性拉回全部作品的累计点赞数和浏览数榜单。
    //   前端作品集页面在首屏渲染时会拉取这份榜单，再按 project_slug 与简历服务返回的项目详情拼装展示。
    @GetMapping("/stats")
    // 【注解】@Operation：在接口文档中描述本只读端点用于获取全部作品的实时互动统计，结果按点赞数降序返回。
    //   响应里的字段名通过公共库契约统一输出为 project_slug、like_count 和 view_count 等蛇形命名。
    @Operation(summary = "获取所有项目点赞与浏览统计")
    public ApiResponse<List<ProjectLikeStatsDto>> listStats() {
        return ApiResponse.ok(visitorService.listProjectStats());
    }

    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/stats/{slug}/like 路由到本方法，用于给指定作品原子点赞加一。
    //   底层走数据库行锁原子递增 SQL，高并发场景下多个访客同时点赞也能精准累加不丢赞。
    @PostMapping("/stats/{slug}/like")
    // 【注解】@Operation：在 Swagger 文档中说明本接口会原子递增目标作品的点赞数并返回最新统计快照，方便前端立即刷新数字。
    //   如果是全新作品首次被点赞，服务端会自动为其初始化一行统计记录并记下第 1 个赞。
    @Operation(summary = "为指定项目点赞（数据库原子递增防并发丢赞）")
    public ApiResponse<ProjectLikeStatsDto> likeProject(
            // 【注解】@PathVariable：从 URL 路径占位符 {slug} 提取作品短标识（如 flsp-monorepo），传给业务层规范化后执行原子递增。
            //   前端与简历服务之间只靠这个轻量级短标识松耦合关联，完全不需要跨库外键。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementLike(slug));
    }

    // 【注解】@PostMapping：把 HTTP POST /api/v1/visitor/stats/{slug}/view 路由到本方法，用于给指定作品原子增加一次浏览量。
    //   当访客进入作品详情页时由前端静默上报，底层与点赞接口一样采用原子 UPDATE 防止高并发丢计数。
    @PostMapping("/stats/{slug}/view")
    // 【注解】@Operation：在 Swagger 页面说明本接口负责累加作品浏览量并返回更新后的最新点赞与浏览总数。
    //   如果传入尚未建立统计行的全新 slug，服务端会自动补建一行初始统计记录。
    @Operation(summary = "为指定项目增加浏览数（数据库原子递增）")
    public ApiResponse<ProjectLikeStatsDto> viewProject(
            // 【注解】@PathVariable：从路径占位符 {slug} 拿到目标作品短标识，交给 VisitorService 执行浏览计数原子加一。
            //   业务层会自动去除多余空白并转成小写，防止大小写差异制造重复统计记录。
            @PathVariable String slug) {
        return ApiResponse.ok(visitorService.incrementView(slug));
    }
}
