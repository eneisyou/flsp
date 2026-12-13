package me.eneisyou.sp_svc_resume_mybatis.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.SkillDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_mybatis.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_mybatis.service.ResumeMybatisService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/// 【文件定位】纯 MyBatis 4.0.1 版简历业务域 REST 控制器（sp_svc_resume_mybatis/.../controller/ResumeController.java）
///
/// - 所属层级：简历业务域模块（MyBatis 主线，静态装入 `sp_app_flsp_mybatis`） -> Web 接口（Controller）层。
/// - 【作用与原理】
///   接收外部 HTTP 请求，负责路由分发、参数解析与 `@Valid` 校验，将实际业务委托给 [ResumeMybatisService]，
///   最后用 [ApiResponse#ok(Object)] 包装成统一外层 JSON 返回。所有未捕获异常交由 `sp_lib_config` 的
///   `GlobalExceptionHandler` 自动转成标准错误 JSON。
/// - 【依赖来源】
///   通过 Lombok `@RequiredArgsConstructor` 构造器注入 [ResumeMybatisService] Bean。
/// - 【调用链路】
///   Flutter 客户端经单体 `sp_app_flsp_mybatis` 统一入口访问 `/api/v1/resume/**`
///   -> 本控制器 -> [ResumeMybatisService] -> `ResumeCacheManager` + 4 个 MyBatis `@Mapper` -> PostgreSQL `resume` Schema -> [ApiResponse] JSON；
///   同进程 `sp_svc_twin_*` 与 `sp_svc_admin_*` 则不经过本控制器，直接通过 `ResumeModuleApi` 接口调用 [ResumeMybatisService]。
/// - 【对比学习】
///   本控制器暴露的所有路由路径、请求参数、校验规则与响应 JSON 结构，与对照组 `sp_svc_resume_jpa` 中的
///   `ResumeController` 完全一致，双单体对接三套前端客户端完全无感知。
// 【注解】@RestController（Spring MVC 组合注解）：等价于 `@Controller + @ResponseBody`，所有方法返回值都直接经 Jackson 转为 JSON 写回响应体。
@RestController
// 【注解】@RequestMapping("/api/v1/resume")（Spring MVC 路由注解）：声明本控制器所有接口的版本化根路径，与 JPA 版完全一致。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor（Lombok 构造器注解）：为 `final` 字段生成构造器，由 Spring 自动注入 `ResumeMybatisService`。
@RequiredArgsConstructor
// 【注解】@Tag（Springdoc OpenAPI 3 注解）：在 Swagger UI 文档中把本组接口归类并标明为纯 MyBatis 实现版本。
@Tag(name = "Resume API (Pure MyBatis)", description = "纯 MyBatis 4.0.1 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    private final ResumeMybatisService resumeService;

    // =========================================================================
    // 【分区】一、首屏聚合查询接口（声明式缓存加速）
    // =========================================================================

    // 【注解】@GetMapping("/bundle")（Spring MVC 注解）：映射 `GET /api/v1/resume/bundle`，一次返回档案、履历、技能和项目完整数据。
    @GetMapping("/bundle")
    // 【注解】@Operation（Springdoc OpenAPI 3 注解）：在在线接口文档中展示接口标题和说明。
    @Operation(summary = "获取完整简历聚合包（纯 MyBatis）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【分区】二、个人档案与精选项目作品接口（纯 MyBatis + 手写 CAS 乐观锁）
    // =========================================================================

    // 【注解】@GetMapping("/profile")：映射 `GET /api/v1/resume/profile`，查询个人档案。
    @GetMapping("/profile")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "获取个人档案（MyBatis）")
    public ApiResponse<ProfileDto> getProfile() {
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping("/profile")：映射 `PUT /api/v1/resume/profile`，更新个人档案并清理旧缓存。
    @PutMapping("/profile")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "更新个人档案（MyBatis）")
    public ApiResponse<ProfileDto> updateProfile(
            // 【注解】@Valid（Jakarta Bean Validation）：进入方法体前触发 `UpsertProfileRequest` 的全部字段校验，不通过直接返回 400。
            // 【注解】@RequestBody（Spring MVC 注解）：将请求正文 JSON 反序列化为 `UpsertProfileRequest` 对象。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping("/projects")：映射 `GET /api/v1/resume/projects`，按排序权重返回全部项目列表。
    @GetMapping("/projects")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "获取项目作品列表（MyBatis）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping("/projects")：映射 `POST /api/v1/resume/projects`，新增项目并回填自增主键。
    @PostMapping("/projects")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "新增项目作品（MyBatis + 主键回填）")
    public ApiResponse<ProjectDto> createProject(
            // 【注解】@Valid：校验 `UpsertProjectRequest` 上的 `slug` 正则、非空和长度限制。
            // 【注解】@RequestBody：将客户端提交的 JSON 正文反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping("/projects/{id}")：映射 `PUT /api/v1/resume/projects/{id}`，执行手写 CAS SQL 乐观锁更新并在冲突时返回 409。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation：在 Swagger 文档中说明 `expectedVersion` 乐观锁参数的用法。
    @Operation(summary = "更新项目作品（MyBatis 手写 CAS 乐观锁）", description = "可选传入 expectedVersion 验证手写 CAS 乐观锁，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 【注解】@PathVariable（Spring MVC 注解）：从 URL 路径占位符 `{id}` 提取待修改项目的主键。
            @PathVariable Long id,
            // 【注解】@RequestParam（Spring MVC 注解）：读取可选查询参数 `?expectedVersion=0`，显式指定期望匹配的乐观锁版本号。
            @RequestParam(required = false) Long expectedVersion,
            // 【注解】@Valid：更新前校验项目字段合法性。
            // 【注解】@RequestBody：把请求正文 JSON 反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping("/projects/{slug}")：映射 `GET /api/v1/resume/projects/{slug}`，按唯一标识查询项目详情。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "按 slug 查询项目详情（MyBatis）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 【注解】@PathVariable：从路径占位符 `{slug}` 提取项目唯一标识。
            @PathVariable String slug
    ) {
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping("/projects/{id}")：映射 `DELETE /api/v1/resume/projects/{id}`，按主键删除项目并清理缓存。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "按 ID 删除项目作品（MyBatis）")
    public ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：从路径占位符 `{id}` 提取待删除项目的主键。
            @PathVariable Long id
    ) {
        resumeService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】三、技能列表增删改查与聚合统计报表接口（动态 SQL + GROUP BY）
    // =========================================================================

    // 【注解】@GetMapping("/skills")：映射 `GET /api/v1/resume/skills`，触发 MyBatis `<script><where><if>` 动态条件筛选。
    @GetMapping("/skills")
    // 【注解】@Operation：在 Swagger 文档中说明支持可选分类和最低熟练度组合筛选。
    @Operation(summary = "按条件动态查询技能列表（MyBatis）", description = "支持可选 category 与 minProficiency 动态 SQL 过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 【注解】@RequestParam：提取可选分类参数 `?category=...`，缺省时为 `null`，由动态 SQL 自动跳过分类过滤。
            @RequestParam(required = false) String category,
            // 【注解】@RequestParam：提取可选最低熟练度参数 `?minProficiency=...`，使用包装类型 `Integer` 以便缺省传 `null`。
            @RequestParam(required = false) Integer minProficiency
    ) {
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping("/skills/{id}")：映射 `GET /api/v1/resume/skills/{id}`，按主键查询单条技能记录。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "按 ID 查询单个技能（MyBatis）")
    public ApiResponse<SkillDto> getSkillById(
            // 【注解】@PathVariable：从 URL 路径提取待查询技能的主键。
            @PathVariable Long id
    ) {
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping("/skills")：映射 `POST /api/v1/resume/skills`，新增技能条目并回填自增主键。
    @PostMapping("/skills")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "新增技能条目（MyBatis + 主键回填）")
    public ApiResponse<SkillDto> createSkill(
            // 【注解】@Valid：触发分类、名称非空和熟练度 0 到 100 范围校验。
            // 【注解】@RequestBody：将技能 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping("/skills/{id}")：映射 `PUT /api/v1/resume/skills/{id}`，使用 MyBatis 动态 `<set>` 语句更新技能。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "动态更新技能条目（MyBatis <set> 动态 SQL）")
    public ApiResponse<SkillDto> updateSkill(
            // 【注解】@PathVariable：从路径占位符 `{id}` 提取待修改技能的主键。
            @PathVariable Long id,
            // 【注解】@Valid：校验技能更新参数。
            // 【注解】@RequestBody：把请求正文 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping("/skills/{id}")：映射 `DELETE /api/v1/resume/skills/{id}`，按主键删除技能并清理缓存。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "按 ID 删除技能条目（MyBatis）")
    public ApiResponse<Void> deleteSkill(
            // 【注解】@PathVariable：从路径占位符 `{id}` 提取待删除技能的主键。
            @PathVariable Long id
    ) {
        resumeService.deleteSkill(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping("/analytics")：映射 `GET /api/v1/resume/analytics`，返回由 MyBatis 原生 `GROUP BY` 汇总的统计报表。
    @GetMapping("/analytics")
    // 【注解】@Operation：声明 Swagger 文档接口摘要。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 MyBatis GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
