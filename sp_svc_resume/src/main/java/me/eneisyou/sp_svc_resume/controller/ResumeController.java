package me.eneisyou.sp_svc_resume.controller;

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
import me.eneisyou.sp_svc_resume.dto.UpsertProfileRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertProjectRequest;
import me.eneisyou.sp_svc_resume.dto.UpsertSkillRequest;
import me.eneisyou.sp_svc_resume.service.ResumeService;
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

/**
 * 【L1 文件定位】简历与作品集微服务 REST API 入口（Controller 层）
 * <p>
 * - 职责：纯粹负责 HTTP 协议映射（路径/查询参数/JSON 请求体反序列化）、触发 {@code @Valid} 校验并统一包装为 {@link ApiResponse}，
 *   严禁在 Controller 中编写数据库访问或业务事务逻辑（Thin Controller 原则）。
 * - 上下游引用：
 *   <ul>
 *     <li>调用方：前端 {@code da_pkg_common/.../FlspApiClient}、{@code sp_svc_twin/.../ResumeHttpClient}、{@code sp_svc_admin/.../ResumeAdminClient}；</li>
 *     <li>异常拦截：因类上标注 {@link RestController}，抛出的任何异常都会自动落入 {@code sp_lib_config/.../GlobalExceptionHandler}；</li>
 *     <li>在线文档：通过 Springdoc OpenAPI 注解自动生成 {@code /swagger-ui.html} 交互式调试页。</li>
 *   </ul>
 */
// 【注解】@RestController：Spring MVC 组合注解 = @Controller + @ResponseBody，指示所有处理器方法返回值直接经 Jackson 3 序列化为 JSON 响应体。
// 【原理】省去在每个方法上重复标注 @ResponseBody，并由 RequestMappingHandlerAdapter 走 MappingJackson2/JacksonJsonHttpMessageConverter 写出。
// 【性质】[REST 规范] 与 sp_lib_config/.../GlobalExceptionHandler 的 `annotations = RestController.class` 精确联动，确保异常统一包装为 ApiResponse JSON。
@RestController
// 【注解】@RequestMapping：类级基础路由映射注解，为本 Controller 内所有端点统一挂载版本号前缀 `/api/v1/resume`。
// 【性质】[RESTful API 版本治理规范] 通过 `/api/v1` 隔离契约版本，未来破坏性变更可平滑并行 `/api/v2`。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor：Lombok 编译期构造器注入注解，为全部 `private final` 字段自动生成全参构造器。
// 【原理】Spring 容器发现类仅有唯一构造器时自动完成依赖注入，无需字段级 @Autowired，保证依赖不可变且易于测试。
// 【性质】[Spring 官方最佳实践]
@RequiredArgsConstructor
// 【注解】@Tag：Springdoc OpenAPI 3 类级分组标签注解，用于在 `/swagger-ui.html` 文档页面按业务域折叠归类接口。
// 【性质】[API 文档规范] 提升前后端联调与接口自测体验。
@Tag(name = "Resume API", description = "个人档案、经历时间线、技能栈（MyBatis）与精选作品集（JPA）接口")
public class ResumeController {

    // 业务编排层依赖（构造器注入，严格遵循 Thin Controller 原则）
    private final ResumeService resumeService;

    // =========================================================================
    // 【L2 分区一：首屏聚合查询端点（声明式缓存加速）】
    // =========================================================================

    // 【注解】@GetMapping：Spring MVC GET 请求路由快捷注解（等价于 @RequestMapping(method = RequestMethod.GET)），映射到 `GET /api/v1/resume/bundle`。
    // 【性质】[RESTful 语义规范] 只读幂等查询一律使用 GET。
    @GetMapping("/bundle")
    // 【注解】@Operation：Springdoc OpenAPI 3 接口级元信息注解，生成 Swagger UI 上的摘要标题与详细说明。
    // 【性质】[API 文档规范]
    @Operation(summary = "获取完整简历聚合包", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【L2 分区二：个人档案与项目作品（Spring Data JPA 独立全套 CRUD 链路）】
    // =========================================================================

    // 【注解】@GetMapping：映射 `GET /api/v1/resume/profile` 获取个人名片档案
    @GetMapping("/profile")
    // 【注解】@Operation：声明 Swagger 文档摘要（JPA 档案查询接口）
    @Operation(summary = "获取个人档案（JPA）")
    public ApiResponse<ProfileDto> getProfile() {
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping：Spring MVC PUT 请求路由注解，映射幂等全量更新接口 `PUT /api/v1/resume/profile`。
    // 【性质】[RESTful 语义规范] 全量替换/幂等更新资源使用 PUT。
    @PutMapping("/profile")
    // 【注解】@Operation：声明 Swagger 文档摘要（JPA 档案更新接口）
    @Operation(summary = "更新个人档案（JPA）")
    // 【注解】@Valid：Jakarta Bean Validation 触发注解，在进入方法体前自动执行 UpsertProfileRequest 上的 @NotBlank/@Size/@Email 校验，失败抛出 MethodArgumentNotValidException 交由 GlobalExceptionHandler 转 400。
    // 【注解】@RequestBody：Spring MVC 请求体绑定注解，指示 Jackson 3 读取 HTTP Body JSON 并反序列化为不可变 Java Record 入参。
    // 【性质】[Spring MVC 规范] JSON 写接口必须同时搭配 @Valid 与 @RequestBody 防御非法输入。
    public ApiResponse<ProfileDto> updateProfile(@Valid @RequestBody UpsertProfileRequest request) {
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping：映射 `GET /api/v1/resume/projects` 查询全部精选项目列表
    @GetMapping("/projects")
    // 【注解】@Operation：声明 Swagger 文档摘要（JPA 项目列表查询）
    @Operation(summary = "获取项目作品列表（JPA）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping：Spring MVC POST 请求路由注解，映射创建新资源接口 `POST /api/v1/resume/projects`。
    // 【性质】[RESTful 语义规范] 创建新子资源使用 POST。
    @PostMapping("/projects")
    // 【注解】@Operation：声明 Swagger 文档摘要（JPA 新增项目）
    @Operation(summary = "新增项目作品（JPA）")
    // 【注解】@Valid：触发 UpsertProjectRequest 的 slug 正则与非空校验
    // 【注解】@RequestBody：将请求体 JSON 反序列化为 UpsertProjectRequest
    public ApiResponse<ProjectDto> createProject(@Valid @RequestBody UpsertProjectRequest request) {
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@GetMapping：映射带路径变量的详情查询 `GET /api/v1/resume/projects/{slug}`
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation：声明 Swagger 文档摘要（按 slug 查询项目详情）
    @Operation(summary = "按 slug 查询项目详情（JPA）")
    // 【注解】@PathVariable：Spring MVC URL 路径模板变量提取注解，将 `{slug}` 绑定到方法形参 `slug`。
    // 【原理/联动】根 build.gradle.kts 已开启 javac `-parameters` 编译参数保留字节码形参名，因此无需冗余写 `@PathVariable("slug")`。
    // 【性质】[Spring Framework 6.1+/7 强制要求] 缺省名称绑定严格依赖 `-parameters` 编译选项。
    public ApiResponse<ProjectDto> getProjectBySlug(@PathVariable String slug) {
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping：Spring MVC DELETE 请求路由注解，映射删除资源接口 `DELETE /api/v1/resume/projects/{id}`。
    // 【性质】[RESTful 语义规范] 删除指定主键资源使用 DELETE。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation：声明 Swagger 文档摘要（JPA 按主键删除项目）
    @Operation(summary = "按 ID 删除项目作品（JPA）")
    // 【注解】@PathVariable：从路径模板 `{id}` 提取待删除项目的 Long 主键
    public ApiResponse<Void> deleteProject(@PathVariable Long id) {
        resumeService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【L2 分区三：技能矩阵与聚合统计（MyBatis 4.0.1 独立全套 CRUD + GROUP BY 报表）】
    // =========================================================================

    // 【注解】@GetMapping：映射技能动态筛选查询 `GET /api/v1/resume/skills`
    @GetMapping("/skills")
    // 【注解】@Operation：声明 Swagger 文档摘要与可选动态查询参数说明
    @Operation(summary = "按条件动态查询技能列表（MyBatis）", description = "支持可选 category 与 minProficiency 动态 SQL 过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 【注解】@RequestParam：Spring MVC URL Query 参数绑定注解（提取 `?category=...`），`required = false` 表示参数可缺省（未传时为 null，配合 MyBatis `<if>` 动态裁剪条件）。
            // 【性质】[Spring MVC 规范] 默认 `required = true`，凡可选筛选条件必须显式设 `required = false`。
            @RequestParam(required = false) String category,
            // 【注解】@RequestParam：绑定可选最低熟练度 Query 参数 `?minProficiency=...`（使用包装类型 Integer 以允许 null）
            @RequestParam(required = false) Integer minProficiency
    ) {
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping：映射单条技能查询 `GET /api/v1/resume/skills/{id}`
    @GetMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档摘要（MyBatis 单条技能查询）
    @Operation(summary = "按 ID 查询单个技能（MyBatis）")
    // 【注解】@PathVariable：提取路径中的技能主键 ID
    public ApiResponse<SkillDto> getSkillById(@PathVariable Long id) {
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping：映射新增技能端点 `POST /api/v1/resume/skills`
    @PostMapping("/skills")
    // 【注解】@Operation：声明 Swagger 文档摘要（MyBatis 新增与自增主键回填）
    @Operation(summary = "新增技能条目（MyBatis + 主键回填）")
    // 【注解】@Valid：触发 UpsertSkillRequest 的分类/名称非空及熟练度 0~100 区间校验
    // 【注解】@RequestBody：反序列化 JSON 请求体为 UpsertSkillRequest
    public ApiResponse<SkillDto> createSkill(@Valid @RequestBody UpsertSkillRequest request) {
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping：映射更新技能端点 `PUT /api/v1/resume/skills/{id}`
    @PutMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档摘要（MyBatis 动态更新）
    @Operation(summary = "动态更新技能条目（MyBatis <set> 动态 SQL）")
    public ApiResponse<SkillDto> updateSkill(
            // 【注解】@PathVariable：提取路径中待更新技能的 Long 主键
            @PathVariable Long id,
            // 【注解】@Valid：执行更新入参的 Jakarta Bean Validation 约束检查
            // 【注解】@RequestBody：反序列化更新字段 JSON 为 UpsertSkillRequest
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping：映射删除技能端点 `DELETE /api/v1/resume/skills/{id}`
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation：声明 Swagger 文档摘要（MyBatis 按主键删除技能）
    @Operation(summary = "按 ID 删除技能条目（MyBatis）")
    // 【注解】@PathVariable：提取路径中待删除技能的主键 ID
    public ApiResponse<Void> deleteSkill(@PathVariable Long id) {
        resumeService.deleteSkill(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：映射聚合分析报表端点 `GET /api/v1/resume/analytics`
    @GetMapping("/analytics")
    // 【注解】@Operation：声明 Swagger 文档摘要（MyBatis GROUP BY 与 JPA 计数联合报表）
    @Operation(summary = "获取简历技能分类聚合与项目统计（MyBatis GROUP BY + JPA 联合报表）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
