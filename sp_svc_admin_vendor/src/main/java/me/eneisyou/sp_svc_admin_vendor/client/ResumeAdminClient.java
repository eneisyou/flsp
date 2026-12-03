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
 * 【L1 文件定位】简历服务管理端声明式 HTTP 客户端（覆盖 GET / PUT / POST / DELETE 四大 REST 动词）
 * <p>
 * - 职责：把后台针对个人档案与作品集项目的跨服务调用收拢为强类型 Java 接口，避免在业务层手写零散 URL 拼接与 JSON 解析。
 * - 上下游联动：
 *   * 代理装配：由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig#resumeAdminClient} 基于 RestClient 生成动态代理；
 *   * 韧性包装：只读查询方法由 {@link me.eneisyou.sp_svc_admin_vendor.service.AdminGatewayService} 叠加 Spring 7 原生 {@code @Retryable}；
 *   * 远端目标：指向 {@code sp_svc_resume} 的 {@code /api/v1/resume} 接口族（默认端口 8081）。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端根路径注解，统一为本接口下所有方法加上 "/api/v1/resume" 路径前缀；
// 相比引入外部 OpenFeign，原生 @HttpExchange 零第三方依赖且完美兼容 Spring Boot 4 AOT 与 GraalVM Native Image。
@HttpExchange("/api/v1/resume")
public interface ResumeAdminClient {

    // 【注解】@GetExchange：声明向远端简历服务发送 HTTP GET /api/v1/resume/bundle，用于一次性拉取个人档案、履历、技能与项目聚合包。
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();

    // 【注解】@GetExchange：声明向远端简历服务发送 HTTP GET /api/v1/resume/profile，单独查询个人名片档案信息。
    @GetExchange("/profile")
    ApiResponse<ProfileDto> getProfile();

    // 【注解】@PutExchange：声明向远端简历服务发送 HTTP PUT /api/v1/resume/profile，全量覆盖更新个人档案并触发下游缓存刷新。
    @PutExchange("/profile")
    ApiResponse<ProfileDto> updateProfile(
            // 【注解】@RequestBody：指示 RestClient 将不可变 Java 25 Record 载荷序列化为 JSON 请求体发送给下游简历服务。
            @RequestBody ProfileUpdatePayload payload);

    // 【注解】@GetExchange：声明向远端简历服务发送 HTTP GET /api/v1/resume/projects，拉取全量作品集项目列表。
    @GetExchange("/projects")
    ApiResponse<List<ProjectDto>> listProjects();

    // 【注解】@PostExchange：声明向远端简历服务发送 HTTP POST /api/v1/resume/projects，新增一条作品集项目记录（非幂等写操作不套自动重试）。
    @PostExchange("/projects")
    ApiResponse<ProjectDto> createProject(
            // 【注解】@RequestBody：将表单转换后的不可变新建项目载荷序列化为 JSON 请求体发送给下游服务。
            @RequestBody ProjectCreatePayload payload);

    // 【注解】@DeleteExchange：声明向远端简历服务发送 HTTP DELETE /api/v1/resume/projects/{id}，按主键删除指定作品集项目。
    @DeleteExchange("/projects/{id}")
    ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：告诉 Spring 声明式 HTTP 客户端把下面传入的 Java 参数 id 填进请求地址模板里的 {id} 占位符，拼出完整的删除 URL。
            @PathVariable("id") Long id);
}
