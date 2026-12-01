package me.eneisyou.sp_svc_admin.client;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.dto.ProfileUpdatePayload;
import me.eneisyou.sp_svc_admin.dto.ProjectCreatePayload;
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
 * - 上下游联动：
 *   * 代理装配：{@link me.eneisyou.sp_svc_admin.config.AdminHttpClientConfig#resumeAdminClient}；
 *   * 韧性包装：只读方法经 {@code AdminGatewayService} 叠加 Spring 7 原生 {@code @Retryable}；
 *   * 远端目标：{@code sp_svc_resume/.../ResumeController}。
 */
// 【注解】@HttpExchange：Spring 6/7 原生声明式 HTTP 客户端前缀注解，统一指向 sp_svc_resume 的 "/api/v1/resume" 路由根
//   - 底层机制：由 AdminHttpClientConfig 通过 RestClient + JdkClientHttpRequestFactory 生成代理 Bean；
//   - [取舍] 零第三方 OpenFeign 依赖，完整覆盖 GET/PUT/POST/DELETE 四大 REST 动词。
@HttpExchange("/api/v1/resume")
public interface ResumeAdminClient {

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/bundle 拉取完整简历聚合包（只读幂等，由 AdminGatewayService 包装 @Retryable）
    @GetExchange("/bundle")
    ApiResponse<ResumeBundleDto> getBundle();

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/profile 单独读取个人档案
    @GetExchange("/profile")
    ApiResponse<ProfileDto> getProfile();

    // 【注解】@PutExchange：声明发送 HTTP PUT /api/v1/resume/profile 全量更新个人档案并触发 sp_svc_resume 刷新缓存
    @PutExchange("/profile")
    ApiResponse<ProfileDto> updateProfile(
            // 【注解】@RequestBody：将不可变 Record 载荷序列化为 JSON 请求体发送给下游简历服务
            @RequestBody ProfileUpdatePayload payload);

    // 【注解】@GetExchange：声明发送 HTTP GET /api/v1/resume/projects 获取全部作品集项目列表
    @GetExchange("/projects")
    ApiResponse<List<ProjectDto>> listProjects();

    // 【注解】@PostExchange：声明发送 HTTP POST /api/v1/resume/projects 创建新作品项目（非幂等写操作，不套自动重试）
    @PostExchange("/projects")
    ApiResponse<ProjectDto> createProject(
            // 【注解】@RequestBody：将新建项目 Record 载荷序列化为 JSON 请求体
            @RequestBody ProjectCreatePayload payload);

    // 【注解】@DeleteExchange：声明发送 HTTP DELETE /api/v1/resume/projects/{id} 按主键删除指定项目
    @DeleteExchange("/projects/{id}")
    ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：将方法参数 id 替换填充到 URI 模板占位符 {id} 中
            @PathVariable("id") Long id);
}
