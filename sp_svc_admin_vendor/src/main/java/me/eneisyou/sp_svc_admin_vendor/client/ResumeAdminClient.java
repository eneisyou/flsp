package me.eneisyou.sp_svc_admin_vendor.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.dto.ProfileUpdatePayload;
import me.eneisyou.sp_svc_admin_vendor.dto.ProjectCreatePayload;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import java.util.List;

/**
 * 【文件定位】简历服务管理端声明式 HTTP 客户端接口（sp_svc_admin_vendor/.../client/ResumeAdminClient.java）
 * <p>
 * - 所属层级：后端远程调用客户端层（client/）。
 * - 【作用与原理】
 *   把管理后台针对个人档案和作品集项目的全部跨服务 HTTP 请求（GET / PUT / POST / DELETE）写成强类型 Java 接口方法，
 *   不需要在业务类里手写零散的 URL 拼接和 JSON 反序列化代码。
 * - 【依赖来源】
 *   本接口本身没有手写实现类；它的运行期动态代理实例由
 *   {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#resumeAdminClient(String)} 基于 {@code RestClient} 创建并注册为 Spring Bean。
 * - 【调用链路】
 *   <ul>
 *     <li>只读查询方法（{@code getBundle}、{@code listProjects}）先经过 {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService} 加上 Spring 7 原生 {@code @Retryable} 重试保护，再发往 {@code sp_svc_resume}（默认端口 8081）；</li>
 *     <li>写操作方法（{@code updateProfile}、{@code createProject}、{@code deleteProject}）由 {@link me.eneisyou.sp_svc_admin_vendor.controller.ResumeAdminController} 直接调用，避免对非幂等写请求误加重试；</li>
 *     <li>远端接口前缀：指向 {@code sp_svc_resume} 的 {@code /api/v1/resume} 接口组。</li>
 *   </ul>
 * - 【对比学习】
 *   相比引入第三方 OpenFeign，Spring 6/7 原生 {@code @HttpExchange} 零额外依赖，并且对 Spring Boot 4 AOT 与 GraalVM Native Image 原生可执行程序支持更好。
 */
// 【注解】@HttpExchange（来自 Spring Framework Web Service）：声明本接口为声明式 HTTP 客户端，并为所有方法统一加上 "/api/v1/resume" 路径前缀。
@HttpExchange("/api/v1/resume")
public interface ResumeAdminClient {

    // =========================================================================
    // 【分区】一、个人档案与完整简历聚合包读写接口
    // =========================================================================

    /**
     * 【作用与原理】向简历服务发送 {@code GET /api/v1/resume/bundle}，一次性拉取个人档案、工作经历、技能列表与作品集聚合数据。
     */
    // 【注解】@GetExchange（来自 Spring Framework）：声明该方法发送 HTTP GET 请求到 "/api/v1/resume/bundle"。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();

    /**
     * 【作用与原理】向简历服务发送 {@code GET /api/v1/resume/profile}，单独查询当前个人名片档案信息。
     */
    // 【注解】@GetExchange（来自 Spring Framework）：声明该方法发送 HTTP GET 请求到 "/api/v1/resume/profile"。
    @GetExchange("/profile")
    ApiResponse<ProfileDto> getProfile();

    /**
     * 【作用与原理】向简历服务发送 {@code PUT /api/v1/resume/profile}，全量更新个人档案并在下游触发缓存刷新。
     */
    // 【注解】@PutExchange（来自 Spring Framework）：声明该方法发送 HTTP PUT 请求到 "/api/v1/resume/profile"。
    @PutExchange("/profile")
    ApiResponse<ProfileDto> updateProfile(
            // 【注解】@RequestBody（来自 Spring Web）：指示 RestClient 把不可变 Java 25 Record 请求数据序列化为 JSON 请求体发往下游简历服务。
            @RequestBody ProfileUpdatePayload payload);

    // =========================================================================
    // 【分区】二、作品集项目列表查询、新建与删除接口
    // =========================================================================

    /**
     * 【作用与原理】向简历服务发送 {@code GET /api/v1/resume/projects}，拉取全部作品集项目供后台列表页展示。
     */
    // 【注解】@GetExchange（来自 Spring Framework）：声明该方法发送 HTTP GET 请求到 "/api/v1/resume/projects"。
    @GetExchange("/projects")
    ApiResponse<List<ProjectDto>> listProjects();

    /**
     * 【作用与原理】向简历服务发送 {@code POST /api/v1/resume/projects}，新增一条作品集项目记录。
     * 【规则级别】[工程规范] 新建项目属于非幂等写操作，不放在 {@code @Retryable} 网关中自动重试，防止网络超时时重复插入两条相同记录。
     */
    // 【注解】@PostExchange（来自 Spring Framework）：声明该方法发送 HTTP POST 请求到 "/api/v1/resume/projects"。
    @PostExchange("/projects")
    ApiResponse<ProjectDto> createProject(
            // 【注解】@RequestBody（来自 Spring Web）：把表单转换后的不可变新建项目对象序列化为 JSON 请求体发送给下游服务。
            @RequestBody ProjectCreatePayload payload);

    /**
     * 【作用与原理】向简历服务发送 {@code DELETE /api/v1/resume/projects/{id}}，按主键删除指定作品集项目。
     */
    // 【注解】@DeleteExchange（来自 Spring Framework）：声明该方法发送 HTTP DELETE 请求到 "/api/v1/resume/projects/{id}"。
    @DeleteExchange("/projects/{id}")
    ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable（来自 Spring Web）：把传入的参数 id 填入请求路径模板中的 {id} 占位符，拼出完整的删除接口地址。
            @PathVariable("id") Long id);
}
