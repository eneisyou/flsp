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
 * 【L1 文件定位】简历服务管理端声明式 HTTP 客户端（覆盖 GET / PUT / POST / DELETE 四大 REST 动词）
 * <p>
 * - 职责：向 {@code sp_svc_resume}（默认端口 8081）发起强类型声明式 HTTP 调用，统一管理个人档案与精选项目。
 * - 上下游联动：
 *   * 代理装配：由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig#resumeAdminClient} 基于 RestClient 创建；
 *   * 韧性保护：只读查询由 {@link me.eneisyou.sp_svc_admin_vanilla.service.AdminGatewayService} 叠加 Spring 7 {@code @Retryable}。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端根路径注解，统一为本接口全部方法添加 "/api/v1/resume" 路由前缀。
@HttpExchange("/api/v1/resume")
public interface ResumeAdminClient {

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/bundle，拉取个人档案、履历、技能与项目聚合数据包。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/profile，单独查询个人名片档案信息。
    @GetExchange("/profile")
    ApiResponse<ProfileDto> getProfile();

    // 【注解】@PutExchange：声明发送 HTTP PUT /api/v1/resume/profile，全量更新个人档案并触发下游缓存刷新。
    @PutExchange("/profile")
    ApiResponse<ProfileDto> updateProfile(
            // 【注解】@RequestBody：将不可变 Java 25 Record 载荷序列化为 JSON 请求体发送给下游服务。
            @RequestBody ProfileUpdatePayload payload);

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/projects，读取全量作品集项目列表。
    @GetExchange("/projects")
    ApiResponse<List<ProjectDto>> listProjects();

    // 【注解】@PostExchange：声明发送 HTTP POST /api/v1/resume/projects，新增一条作品集项目记录。
    @PostExchange("/projects")
    ApiResponse<ProjectDto> createProject(
            // 【注解】@RequestBody：将新建项目的不可变 Record 载荷序列化为 JSON 请求体。
            @RequestBody ProjectCreatePayload payload);

    // 【注解】@DeleteExchange：声明发送 HTTP DELETE /api/v1/resume/projects/{id}，按主键删除指定作品项目。
    @DeleteExchange("/projects/{id}")
    ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：将 Java 方法参数 id 填充进路径模板中的 {id} 占位符。
            @PathVariable("id") Long id);
}
