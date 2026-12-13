package me.eneisyou.sp_svc_resume_jpa.controller;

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
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume_jpa.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume_jpa.service.ResumeJpaService;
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

/// 【文件定位】纯 Spring Data JPA 版简历业务域 REST 接口控制器（sp_svc_resume_jpa/.../controller/ResumeController.java）
///
/// - 所属层级：简历业务域模块（JPA 对照路线，静态装入 `sp_app_flsp_jpa`） -> Web 接口层（Controller）。
/// - 【作用与原理】
///   遵循「薄控制器（Thin Controller）」原则：本类不写任何数据库读写或业务规则，只做三件事：
///   1. 将 HTTP 路径参数、查询参数与 JSON 请求体映射成 Java 方法参数；
///   2. 通过 `@Valid` 触发入参校验；
///   3. 调用 [ResumeJpaService] 执行业务逻辑，并把结果统一装进 [ApiResponse] 返回 JSON。
/// - 【调用链路】
///   Flutter 客户端经单体 `sp_app_flsp_jpa`（`/api/v1/resume/**`）-> 本 `ResumeController`
///   -> [ResumeJpaService]（开启事务、读写托管 Redis 缓存、发布进程内 `ResumeUpdatedLocalEvent`）
///   -> Spring Data JPA Repository（访问 PostgreSQL `resume` Schema / H2）；
///   同进程 `sp_svc_twin_*` 与 `sp_svc_admin_*` 则不经过本控制器，而是直接调用 `ResumeJpaService` 实现的 `ResumeModuleApi` 接口；
///   过程中抛出的任何业务异常或校验异常，都会被 `sp_lib_config` 的 `GlobalExceptionHandler` 自动拦截并转成统一错误 JSON。
/// - 【对比学习】
///   本类暴露的全部接口路径（`/api/v1/resume/bundle`、`profile`、`projects`、`skills`、`analytics`）、
///   入参格式和返回 JSON 结构与 `sp_svc_resume_mybatis` 的 `ResumeController` 完全一致，
///   双云分别部署 `sp-app-flsp-mybatis` 与 `sp-app-flsp-jpa` 时前端完全无感知。
// 【注解】@RestController（来自 Spring WebMVC）：等价于 `@Controller` + `@ResponseBody`，
//   表示本类由 Spring 容器托管且所有方法的返回值都会经 Jackson 3 直接序列化为 JSON 响应体，
//   同时也会被 `sp_lib_config` 中的 `GlobalExceptionHandler` 统一接管异常处理。
@RestController
// 【注解】@RequestMapping("/api/v1/resume")（来自 Spring WebMVC）：为本类下全部接口统一加上版本化路径前缀；
//   未来若需要做不兼容升级，可以平滑新增 `/api/v2/resume` 而不破坏现有客户端。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：在编译期自动为所有 `private final` 字段生成全参构造器；
//   Spring 发现本类只有这一个构造器时，会自动把容器里的 `ResumeJpaService` 代理 Bean 注入进来，无需再写 `@Autowired`。
@RequiredArgsConstructor
// 【注解】@Tag（来自 Springdoc OpenAPI 3）：在 Swagger UI 页面中将本控制器下的全部接口归类到同一个文档分组下。
@Tag(name = "Resume API (Pure JPA)", description = "纯 Spring Data JPA 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    // 【依赖来源】`ResumeJpaService` 定义在 `sp_svc_resume_jpa/.../service/ResumeJpaService.java`，
    //   类上标注了 `@Service`，由 `ResumeJpaApplication` 的组件扫描注册为单例 Bean，
    //   并被 Spring 自动套上 `@Transactional` 与 `@AuditLog` 代理后，经上方 `@RequiredArgsConstructor` 生成的构造器注入本字段。
    private final ResumeJpaService resumeService;

    // =========================================================================
    // 【分区】一、首屏聚合查询接口（经由独立 ResumeCacheManager 缓存加速）
    // =========================================================================

    // 【注解】@GetMapping("/bundle")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/bundle`，用于只读查询首屏完整简历包。
    @GetMapping("/bundle")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger UI 中展示本接口的摘要和缓存说明，方便前后端联调。
    @Operation(summary = "获取完整简历聚合包（纯 JPA）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【分区】二、个人档案与精选项目作品接口（全套 CRUD + @Version 乐观锁）
    // =========================================================================

    // 【注解】@GetMapping("/profile")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/profile`，读取站主个人档案。
    @GetMapping("/profile")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口的用途。
    @Operation(summary = "获取个人档案（JPA）")
    public ApiResponse<ProfileDto> getProfile() {
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping("/profile")（来自 Spring WebMVC）：将 HTTP PUT 请求映射到 `/api/v1/resume/profile`，符合 REST 全量更新资源的语义。
    @PutMapping("/profile")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于更新个人档案。
    @Operation(summary = "更新个人档案（JPA）")
    public ApiResponse<ProfileDto> updateProfile(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：让 Spring MVC 在进入方法前先校验 `UpsertProfileRequest` 上的全部约束注解，不通过则直接返回 HTTP 400。
            // 【注解】@RequestBody（来自 Spring WebMVC）：指示 Spring MVC 读取 HTTP 请求体 JSON，并用 Jackson 3 反序列化为 `UpsertProfileRequest` 不可变对象。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping("/projects")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/projects`，按排序权重返回全部项目列表。
    @GetMapping("/projects")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于查询项目作品列表。
    @Operation(summary = "获取项目作品列表（JPA）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping("/projects")（来自 Spring WebMVC）：将 HTTP POST 请求映射到 `/api/v1/resume/projects`，符合 REST 新建资源的语义。
    @PostMapping("/projects")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于新增项目作品。
    @Operation(summary = "新增项目作品（JPA）")
    public ApiResponse<ProjectDto> createProject(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：触发 `UpsertProjectRequest` 上的 slug 正则、非空和长度校验。
            // 【注解】@RequestBody（来自 Spring WebMVC）：把 HTTP JSON 请求体反序列化为 `UpsertProjectRequest` 对象。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping("/projects/{id}")（来自 Spring WebMVC）：将 HTTP PUT 请求映射到 `/api/v1/resume/projects/{id}`，支持按主键更新并可选校验乐观锁版本号。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中说明本接口配合 JPA `@Version` 防并发覆盖，冲突时返回 409。
    @Operation(summary = "更新项目作品（JPA @Version 乐观锁）", description = "可选传入 expectedVersion 校验并发版本，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 路径占位符 `{id}` 提取目标项目主键（依赖根脚本开启的 `-parameters` 编译参数按形参名匹配）。
            @PathVariable Long id,
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：从查询参数 `?expectedVersion=0` 提取期望版本号；允许省略，省略时为 `null`。
            @RequestParam(required = false) Long expectedVersion,
            // 【注解】@Valid（来自 Jakarta Bean Validation）：进入业务层前校验请求体中的项目字段是否合法。
            // 【注解】@RequestBody（来自 Spring WebMVC）：把 HTTP JSON 请求体反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping("/projects/{slug}")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/projects/{slug}`，供详情页按唯一标识读取单个项目。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于按 `slug` 查询项目详情。
    @Operation(summary = "按 slug 查询项目详情（JPA）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 路径占位符 `{slug}` 提取项目唯一标识字符串。
            @PathVariable String slug
    ) {
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping("/projects/{id}")（来自 Spring WebMVC）：将 HTTP DELETE 请求映射到 `/api/v1/resume/projects/{id}`，按主键删除项目。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于按主键删除项目作品。
    @Operation(summary = "按 ID 删除项目作品（JPA）")
    public ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 路径占位符 `{id}` 提取待删除项目的主键。
            @PathVariable Long id
    ) {
        resumeService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】三、技能矩阵与聚合统计报表接口（纯 JPA + JPQL 动态查询与 GROUP BY）
    // =========================================================================

    // 【注解】@GetMapping("/skills")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/skills`，支持按分类和最低熟练度组合筛选。
    @GetMapping("/skills")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中说明本接口由 JPQL 实现可选多条件过滤。
    @Operation(summary = "按条件动态查询技能列表（JPA JPQL）", description = "支持可选 category 与 minProficiency 动态条件过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：提取可选查询参数 `?category=...`，前端不传时为 `null`。
            @RequestParam(required = false) String category,
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：提取可选查询参数 `?minProficiency=...`，使用包装类 `Integer` 以便未传时接收 `null`。
            @RequestParam(required = false) Integer minProficiency
    ) {
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping("/skills/{id}")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/skills/{id}`，按主键查询单个技能。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于按主键查询单个技能条目。
    @Operation(summary = "按 ID 查询单个技能（JPA）")
    public ApiResponse<SkillDto> getSkillById(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从路径占位符 `{id}` 提取技能主键。
            @PathVariable Long id
    ) {
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping("/skills")（来自 Spring WebMVC）：将 HTTP POST 请求映射到 `/api/v1/resume/skills`，新增一条技能记录。
    @PostMapping("/skills")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于新增技能条目。
    @Operation(summary = "新增技能条目（JPA）")
    public ApiResponse<SkillDto> createSkill(
            // 【注解】@Valid（来自 Jakarta Bean Validation）：触发 `UpsertSkillRequest` 的分类、名称非空和熟练度 0~100 校验。
            // 【注解】@RequestBody（来自 Spring WebMVC）：把 HTTP JSON 请求体反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping("/skills/{id}")（来自 Spring WebMVC）：将 HTTP PUT 请求映射到 `/api/v1/resume/skills/{id}`，按主键更新技能条目。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于更新技能条目。
    @Operation(summary = "更新技能条目（JPA）")
    public ApiResponse<SkillDto> updateSkill(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从路径占位符 `{id}` 提取待更新技能的主键。
            @PathVariable Long id,
            // 【注解】@Valid（来自 Jakarta Bean Validation）：调用 Service 前校验熟练度范围、非空文本和字段长度。
            // 【注解】@RequestBody（来自 Spring WebMVC）：把 HTTP JSON 请求体反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping("/skills/{id}")（来自 Spring WebMVC）：将 HTTP DELETE 请求映射到 `/api/v1/resume/skills/{id}`，按主键删除技能条目。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中标注本接口用于删除技能条目。
    @Operation(summary = "按 ID 删除技能条目（JPA）")
    public ApiResponse<Void> deleteSkill(
            // 【注解】@PathVariable（来自 Spring WebMVC）：从路径占位符 `{id}` 提取待删除技能的主键。
            @PathVariable Long id
    ) {
        resumeService.deleteSkill(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping("/analytics")（来自 Spring WebMVC）：将 HTTP GET 请求映射到 `/api/v1/resume/analytics`，返回技能分类聚合与项目计数报表。
    @GetMapping("/analytics")
    // 【注解】@Operation（来自 Springdoc OpenAPI 3）：在 Swagger 文档中说明本接口通过 JPQL `GROUP BY` 统计技能分类指标与项目数量。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 JPA JPQL GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
