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

/**
 * 【L1 文件定位】纯 Spring Data JPA 版简历微服务 REST 接口入口（Controller 层）
 * <p>
 * - 核心职责：本类严格遵守「薄控制器（Thin Controller）」原则，只负责把 HTTP 路径、查询参数和 JSON 请求体转换成 Java 方法参数，
 *   触发 {@code @Valid} 入参校验，然后把业务处理全部委托给 {@link ResumeJpaService}，最后把返回值统一包进 {@link ApiResponse} 返回 JSON。
 * - 控制变量契约保证：本 Controller 暴露的所有接口路径（{@code /api/v1/resume/bundle}、{@code profile}、{@code projects}、{@code skills}、
 *   {@code analytics}）、请求体格式和返回 JSON 结构与 {@code sp_svc_resume_mybatis} 保持 100% 完全一致，下游前端或微服务无需修改一行代码即可在两者间任意切换。
 * - 上下游引用：由前端 {@code fl_app_client}、AI 数字分身 {@code sp_svc_twin} 和管理后台 {@code sp_svc_admin} 调用；
 *   抛出的所有异常都会被 {@code sp_lib_config} 的 {@code GlobalExceptionHandler} 自动拦截并转成统一的错误信封。
 */
// 【注解】@RestController：Spring MVC 的 REST 接口组合注解（等同于 @Controller 加 @ResponseBody），表示本类所有方法返回值都会直接经 Jackson 3 序列化为 JSON，同时也会精准匹配 sp_lib_config 的全局异常拦截器。
@RestController
// 【注解】@RequestMapping：为本控制器下所有接口统一加上版本化路径前缀 /api/v1/resume，将来如果接口契约发生不兼容升级可以平滑新增 /api/v2 而不影响旧客户端。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor：Lombok 编译期自动生成包含全部 private final 依赖的构造器，供 Spring 自动注入 ResumeJpaService 而无需手写 @Autowired。
@RequiredArgsConstructor
// 【注解】@Tag：Springdoc OpenAPI 3 文档分组标签注解，用于在 Swagger UI 页面把所有简历与作品集接口归类折叠在同一个清晰分组下。
@Tag(name = "Resume API (Pure JPA)", description = "纯 Spring Data JPA 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    private final ResumeJpaService resumeService;

    // =========================================================================
    // 【L2 分区一：首屏聚合查询端点（经由独立 ResumeCacheManager 缓存加速）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/bundle，用于只读且幂等的首屏全量简历数据包查询。
    @GetMapping("/bundle")
    // 【注解】@Operation：为 Swagger UI 生成接口摘要与说明文字，帮助前后端联调时快速理解该接口的缓存行为和返回内容。
    @Operation(summary = "获取完整简历聚合包（纯 JPA）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【L2 分区二：个人档案与精选项目作品端点（全套 CRUD + @Version 乐观锁）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/profile，查询当前站主的个人名片档案信息。
    @GetMapping("/profile")
    // 【注解】@Operation：在 Swagger 文档中标注本接口的中文用途为“获取个人档案（JPA）”。
    @Operation(summary = "获取个人档案（JPA）")
    public ApiResponse<ProfileDto> getProfile() {
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/profile，符合 REST 规范中全量覆盖更新资源的语义。
    @PutMapping("/profile")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于全量更新个人名片档案并自动清除旧缓存。
    @Operation(summary = "更新个人档案（JPA）")
    public ApiResponse<ProfileDto> updateProfile(
            // 【注解】@Valid：通知 Spring MVC 在进入方法体之前先运行 UpsertProfileRequest 上声明的所有非空、长度与邮箱校验规则，不通过直接返回 400。
            // 【注解】@RequestBody：指示 Spring MVC 从 HTTP 请求正文中读取 JSON 文本并通过 Jackson 3 反序列化成不可变 Java Record 入参对象。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/projects，按排序权重返回全部精选项目作品列表。
    @GetMapping("/projects")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于获取全部精选项目作品列表。
    @Operation(summary = "获取项目作品列表（JPA）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping：将 HTTP POST 请求映射到 /api/v1/resume/projects，符合 REST 规范中新建子资源的语义。
    @PostMapping("/projects")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于新增项目作品并自动校验 slug 唯一性。
    @Operation(summary = "新增项目作品（JPA）")
    public ApiResponse<ProjectDto> createProject(
            // 【注解】@Valid：触发 UpsertProjectRequest 上的 slug 正则格式、非空与字符长度校验，拦截非法数据进入业务层。
            // 【注解】@RequestBody：将客户端发来的 JSON 请求体反序列化为 UpsertProjectRequest 不可变对象。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/projects/{id}，支持按主键更新项目并可选携带 expectedVersion 验证 JPA 乐观锁。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation：在 Swagger 文档中说明本接口演示 JPA @Version 乐观锁防并发覆盖机制。
    @Operation(summary = "更新项目作品（JPA @Version 乐观锁）", description = "可选传入 expectedVersion 校验并发版本，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 【注解】@PathVariable：从 URL 路径模板 {id} 中提取待更新项目的主键数值（依赖根脚本开启的 -parameters 编译选项自动匹配参数名）。
            @PathVariable Long id,
            // 【注解】@RequestParam：从 URL 查询字符串提取可选参数 ?expectedVersion=0，未传时为 null，传入时会严格核对数据库乐观锁版本号。
            @RequestParam(required = false) Long expectedVersion,
            // 【注解】@Valid：在进入业务更新逻辑前自动执行 UpsertProjectRequest 上全部字段校验规则，任何不合法输入都会直接返回 HTTP 400 提示。
            // 【注解】@RequestBody：从 HTTP 请求体解析更新后的项目信息 JSON。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/projects/{slug}，支撑前端作品集详情页按语义化路径读取单个项目。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按 slug 唯一标识读取单条项目详情。
    @Operation(summary = "按 slug 查询项目详情（JPA）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 【注解】@PathVariable：从 URL 路径占位符 {slug} 中自动提取项目唯一标识字符串并传入业务方法。
            @PathVariable String slug
    ) {
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping：将 HTTP DELETE 请求映射到 /api/v1/resume/projects/{id}，按主键删除目标项目并刷新简历聚合缓存。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按主键 ID 删除项目作品。
    @Operation(summary = "按 ID 删除项目作品（JPA）")
    public ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：从 URL 路径模板 {id} 提取待删除项目的主键数值。
            @PathVariable Long id
    ) {
        resumeService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【L2 分区三：技能矩阵与聚合统计报表端点（纯 JPA + JPQL 动态查询与 GROUP BY）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/skills，支持按分类和最低熟练度动态组合过滤技能列表。
    @GetMapping("/skills")
    // 【注解】@Operation：在 Swagger 文档中说明本接口由纯 JPA JPQL 实现可选条件筛选，行为与 MyBatis 版本完全一致。
    @Operation(summary = "按条件动态查询技能列表（JPA JPQL）", description = "支持可选 category 与 minProficiency 动态条件过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 【注解】@RequestParam：提取 URL 查询参数 ?category=...，显式设置 required = false 允许前端省略该筛选条件（省略时传 null）。
            @RequestParam(required = false) String category,
            // 【注解】@RequestParam：提取 URL 查询参数 ?minProficiency=...，使用包装类型 Integer 以便未传该参数时安全接收 null。
            @RequestParam(required = false) Integer minProficiency
    ) {
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/skills/{id}，查询单条技能条目详情。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按主键查询单个技能条目。
    @Operation(summary = "按 ID 查询单个技能（JPA）")
    public ApiResponse<SkillDto> getSkillById(
            // 【注解】@PathVariable：从路径占位符 {id} 中提取待查询技能的主键数值。
            @PathVariable Long id
    ) {
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping：将 HTTP POST 请求映射到 /api/v1/resume/skills，新增一条技能记录并返回带自增主键的完整对象。
    @PostMapping("/skills")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于通过 JPA 新增技能条目。
    @Operation(summary = "新增技能条目（JPA）")
    public ApiResponse<SkillDto> createSkill(
            // 【注解】@Valid：触发 UpsertSkillRequest 的分类、名称非空及熟练度 0 到 100 范围检查。
            // 【注解】@RequestBody：将客户端发来的技能 JSON 数据反序列化为 UpsertSkillRequest 对象。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/skills/{id}，通过 JPA 脏检查更新目标技能条目。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按主键更新技能条目信息。
    @Operation(summary = "更新技能条目（JPA）")
    public ApiResponse<SkillDto> updateSkill(
            // 【注解】@PathVariable：从路径模板 {id} 中提取要修改的技能主键数值。
            @PathVariable Long id,
            // 【注解】@Valid：在调用 Service 更新技能之前先执行 UpsertSkillRequest 上的全部参数合法性检查，拦截越界熟练度或空白名称。
            // 【注解】@RequestBody：把 HTTP 请求正文里的 JSON 反序列化为 UpsertSkillRequest 对象。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping：将 HTTP DELETE 请求映射到 /api/v1/resume/skills/{id}，删除指定技能并同步清除缓存。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按主键删除技能条目。
    @Operation(summary = "按 ID 删除技能条目（JPA）")
    public ApiResponse<Void> deleteSkill(
            // 【注解】@PathVariable：从 URL 路径中提取待删除技能的主键数值。
            @PathVariable Long id
    ) {
        resumeService.deleteSkill(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/analytics，返回由 JPQL GROUP BY 汇总出的技能分类统计与项目计数看板。
    @GetMapping("/analytics")
    // 【注解】@Operation：在 Swagger 文档中说明本接口通过纯 JPA JPQL 分组聚合产出技能统计与项目总数报表。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 JPA JPQL GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
