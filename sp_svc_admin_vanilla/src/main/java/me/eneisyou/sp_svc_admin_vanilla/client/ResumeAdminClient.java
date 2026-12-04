package me.eneisyou.sp_svc_admin_vanilla.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProfileUpdatePayload;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProjectCreatePayload;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

import java.util.List;

/**
 * 【文件定位】简历服务管理端声明式 HTTP 客户端接口（sp_svc_admin_vanilla/.../client/ResumeAdminClient.java）
 * <p>
 * - 所属层级：后端远程调用层（client/）。
 * - 【作用与原理】
 *   通过 Spring 6/7 原生声明式 HTTP 客户端注解，把对下游 {@code sp_svc_resume}（默认端口 8081）的
 *   GET、PUT、POST、DELETE 四类 REST 请求描述成强类型 Java 接口方法，开发者只需调用普通接口方法，
 *   无需手动拼接 URL、处理请求头或反序列化 {@link ApiResponse} JSON。
 * - 【依赖来源】
 *   本接口本身没有手写实现类，而是在 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig#resumeAdminClient(String)}
 *   中通过 {@code RestClient} 与 {@code HttpServiceProxyFactory} 在运行期生成动态代理并注册为 Spring Bean。
 * - 【调用链路】
 *   <ul>
 *     <li>只读查询（{@code getBundle}、{@code listProjects}）：由 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 包装并叠加 Spring 7 {@code @Retryable} 自动重试后再供控制器调用；</li>
 *     <li>写操作（{@code updateProfile}、{@code createProject}、{@code deleteProject}）：由 {@link me.eneisyou.sp_svc_admin_vanilla.controller.ResumeAdminController} 直接调用，避免非幂等写请求误重试造成重复写入。</li>
 *   </ul>
 */
// 【注解】@HttpExchange("/api/v1/resume")（来自 Spring Framework Web）：声明式 HTTP 服务根路径注解，
//   自动为本接口内所有方法的相对路径统一拼上 "/api/v1/resume" 前缀。
@HttpExchange("/api/v1/resume")
public interface ResumeAdminClient {

    // =========================================================================
    // 【分区】一、个人档案与简历聚合读取与更新接口
    // =========================================================================

    /**
     * 【作用与原理】请求下游简历服务获取完整简历聚合包（包含个人档案、项目列表、技能与工作经历），供后台控制台总览页统计数量和回显档案表单。
     */
    // 【注解】@GetExchange("/bundle")（来自 Spring Framework Web）：声明向下游发送 HTTP GET /api/v1/resume/bundle 请求，并将响应 JSON 自动反序列化为 ApiResponse<ResumeBundleDto>。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();

    /**
     * 【作用与原理】单独请求下游简历服务查询候选人个人名片档案信息。
     */
    // 【注解】@GetExchange("/profile")（来自 Spring Framework Web）：声明向下游发送 HTTP GET /api/v1/resume/profile 请求。
    @GetExchange("/profile")
    ApiResponse<ProfileDto> getProfile();

    /**
     * 【作用与原理】把后台表单校验通过后的个人档案数据发往下游简历服务执行全量更新，同时触发下游清除对应的简历缓存。
     */
    // 【注解】@PutExchange("/profile")（来自 Spring Framework Web）：声明向下游发送 HTTP PUT /api/v1/resume/profile 幂等更新请求。
    @PutExchange("/profile")
    ApiResponse<ProfileDto> updateProfile(
            // 【注解】@RequestBody（来自 Spring Framework Web）：把不可变 Java 25 record 参数 payload 序列化为 JSON 请求体发送给下游简历服务。
            @RequestBody ProfileUpdatePayload payload);

    // =========================================================================
    // 【分区】二、精选作品集项目列表、新增与删除接口
    // =========================================================================

    /**
     * 【作用与原理】拉取下游简历服务中的全部作品集项目列表，供 {@code templates/projects/list.html} 渲染表格。
     */
    // 【注解】@GetExchange("/projects")（来自 Spring Framework Web）：声明向下游发送 HTTP GET /api/v1/resume/projects 请求。
    @GetExchange("/projects")
    ApiResponse<List<ProjectDto>> listProjects();

    /**
     * 【作用与原理】向下游简历服务提交新建作品集项目的数据，保存成功后返回带数据库主键的新项目对象。
     */
    // 【注解】@PostExchange("/projects")（来自 Spring Framework Web）：声明向下游发送 HTTP POST /api/v1/resume/projects 新增请求。
    @PostExchange("/projects")
    ApiResponse<ProjectDto> createProject(
            // 【注解】@RequestBody（来自 Spring Framework Web）：把新建项目的不可变 record 参数 payload 序列化为 JSON 请求体。
            @RequestBody ProjectCreatePayload payload);

    /**
     * 【作用与原理】按项目主键删除下游简历服务中的指定作品集记录。
     */
    // 【注解】@DeleteExchange("/projects/{id}")（来自 Spring Framework Web）：声明向下游发送 HTTP DELETE /api/v1/resume/projects/{id} 删除请求。
    @DeleteExchange("/projects/{id}")
    ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable("id")（来自 Spring Framework Web）：把方法参数 id 的值填入路径模板里的 {id} 占位符中。
            @PathVariable("id") Long id);
}
