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

/**
 * 【L1 文件定位】纯 MyBatis 4.0.1 版简历微服务 REST 接口入口（Controller 层）
 * <p>
 * - 控制变量 100% 对等契约：
 *   本控制器对外提供的全部路由路径（{@code /api/v1/resume/bundle}、{@code profile}、{@code projects}、{@code skills}、{@code analytics}）、
 *   入参校验规则、请求体格式与响应 JSON 结构，与 {@code sp_svc_resume_jpa} 里的 {@code ResumeController} 完全一模一样，
 *   唯一区别只是把请求委托给了底层采用纯 MyBatis 4.0.1 的 {@link ResumeMybatisService}！
 * - 上下游引用：由前端 {@code fl_app_client}、AI 数字分身 {@code sp_svc_twin} 或管理后台 {@code sp_svc_admin} 调用；
 *   所有异常由 {@code sp_lib_config} 的 {@code GlobalExceptionHandler} 自动转成标准 JSON 错误信封。
 */
// 【注解】@RestController：Spring MVC REST 控制器组合注解，表明本类所有方法返回值都会直接经 Jackson 3 转为 JSON 写回客户端，同时自动受到 sp_lib_config 全局异常拦截器保护。
@RestController
// 【注解】@RequestMapping：统一声明本控制器下所有接口的版本化根路径 /api/v1/resume，与纯 JPA 版本保持 100% 路由一致。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor：Lombok 编译期自动生成全参构造器，供 Spring 完成对 ResumeMybatisService 的不可变构造器注入。
@RequiredArgsConstructor
// 【注解】@Tag：Springdoc OpenAPI 3 文档分组标签，在 Swagger UI 页面清晰标注本服务为纯 MyBatis 4.0.1 对照实现版本。
@Tag(name = "Resume API (Pure MyBatis)", description = "纯 MyBatis 4.0.1 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    private final ResumeMybatisService resumeService;

    // =========================================================================
    // 【L2 分区一：首屏聚合查询端点（声明式缓存加速）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/bundle，一次性返回档案、履历、技能与项目全量数据包。
    @GetMapping("/bundle")
    // 【注解】@Operation：为 Swagger 文档说明本接口经 ResumeCacheManager 缓存并由纯 MyBatis 查库聚合。
    @Operation(summary = "获取完整简历聚合包（纯 MyBatis）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【L2 分区二：个人档案与精选项目作品端点（纯 MyBatis + 手写 CAS 乐观锁）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/profile，查询当前个人名片档案信息。
    @GetMapping("/profile")
    // 【注解】@Operation：在 Swagger 文档中标注本接口通过 MyBatis 查询个人档案。
    @Operation(summary = "获取个人档案（MyBatis）")
    public ApiResponse<ProfileDto> getProfile() {
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/profile，幂等更新个人名片并清除旧缓存。
    @PutMapping("/profile")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于全量更新个人档案。
    @Operation(summary = "更新个人档案（MyBatis）")
    public ApiResponse<ProfileDto> updateProfile(
            // 【注解】@Valid：在进入方法体前触发 UpsertProfileRequest 上全部非空、长度与邮箱校验规则，失败直接返回 400。
            // 【注解】@RequestBody：将 HTTP 请求体里的 JSON 文本经 Jackson 3 反序列化为不可变 Java Record 入参。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/projects，按排序权重返回全部精选项目列表。
    @GetMapping("/projects")
    // 【注解】@Operation：在 Swagger 文档中标注本接口通过 MyBatis 查询项目作品列表。
    @Operation(summary = "获取项目作品列表（MyBatis）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping：将 HTTP POST 请求映射到 /api/v1/resume/projects，新增项目并通过 MyBatis 自动回填自增主键。
    @PostMapping("/projects")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于新增项目作品并自动校验 slug 唯一性。
    @Operation(summary = "新增项目作品（MyBatis + 主键回填）")
    public ApiResponse<ProjectDto> createProject(
            // 【注解】@Valid：触发 UpsertProjectRequest 的 slug 正则、非空与长度校验，提前拦截非法输入。
            // 【注解】@RequestBody：将客户端提交的 JSON 请求正文反序列化为 UpsertProjectRequest 对象。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/projects/{id}，执行手写 CAS SQL 乐观锁更新并在版本冲突时返回 409。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation：在 Swagger 文档中说明本接口通过手写 CAS SQL 校验版本号，与 JPA 版本形成一对一对照。
    @Operation(summary = "更新项目作品（MyBatis 手写 CAS 乐观锁）", description = "可选传入 expectedVersion 验证手写 CAS 乐观锁，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 【注解】@PathVariable：从 URL 路径占位符 {id} 提取待更新项目的主键数值。
            @PathVariable Long id,
            // 【注解】@RequestParam：提取可选查询参数 ?expectedVersion=0，用于显式传入期望比对的乐观锁版本号。
            @RequestParam(required = false) Long expectedVersion,
            // 【注解】@Valid：在执行数据库更新前自动校验新的项目字段是否全部合法，避免非法数据进入 MyBatis 更新流程。
            // 【注解】@RequestBody：反序列化 HTTP 正文 JSON 为 UpsertProjectRequest 对象。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/projects/{slug}，按唯一标识查询单条项目详情。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于按 slug 查询项目详情。
    @Operation(summary = "按 slug 查询项目详情（MyBatis）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 【注解】@PathVariable：从 URL 路径模板 {slug} 提取项目唯一标识字符串。
            @PathVariable String slug
    ) {
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping：将 HTTP DELETE 请求映射到 /api/v1/resume/projects/{id}，按主键删除目标项目并刷新缓存。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口通过 MyBatis 直接执行 DELETE 并检查影响行数。
    @Operation(summary = "按 ID 删除项目作品（MyBatis）")
    public ApiResponse<Void> deleteProject(
            // 【注解】@PathVariable：从路径占位符 {id} 提取待删除项目的主键数值。
            @PathVariable Long id
    ) {
        resumeService.deleteProject(id);
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【L2 分区三：技能矩阵与聚合统计报表端点（MyBatis 动态 SQL + GROUP BY）】
    // =========================================================================

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/skills，由 MyBatis <script><where><if> 动态条件筛选技能列表。
    @GetMapping("/skills")
    // 【注解】@Operation：在 Swagger 文档中说明本接口支持可选分类和最低熟练度动态 SQL 筛选。
    @Operation(summary = "按条件动态查询技能列表（MyBatis）", description = "支持可选 category 与 minProficiency 动态 SQL 过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 【注解】@RequestParam：提取可选 URL 查询参数 ?category=...，未传时为 null，配合 MyBatis 动态标签跳过分类过滤。
            @RequestParam(required = false) String category,
            // 【注解】@RequestParam：提取可选 URL 查询参数 ?minProficiency=...，使用包装类型 Integer 允许缺省传 null。
            @RequestParam(required = false) Integer minProficiency
    ) {
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/skills/{id}，按主键查询单个技能条目。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口通过 MyBatis 按主键查询单个技能条目。
    @Operation(summary = "按 ID 查询单个技能（MyBatis）")
    public ApiResponse<SkillDto> getSkillById(
            // 【注解】@PathVariable：从 URL 路径中提取待查询技能的主键数值。
            @PathVariable Long id
    ) {
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping：将 HTTP POST 请求映射到 /api/v1/resume/skills，新增技能并回填数据库自增主键。
    @PostMapping("/skills")
    // 【注解】@Operation：在 Swagger 文档中标注本接口用于通过 MyBatis 新增技能条目。
    @Operation(summary = "新增技能条目（MyBatis + 主键回填）")
    public ApiResponse<SkillDto> createSkill(
            // 【注解】@Valid：触发 UpsertSkillRequest 上的分类、名称非空和熟练度 0 到 100 范围检查。
            // 【注解】@RequestBody：将客户端发来的技能 JSON 反序列化为 UpsertSkillRequest 对象。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping：将 HTTP PUT 请求映射到 /api/v1/resume/skills/{id}，通过 MyBatis <set> 动态 SQL 更新技能。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口使用 MyBatis 动态 <set> 语句定向更新技能条目。
    @Operation(summary = "动态更新技能条目（MyBatis <set> 动态 SQL）")
    public ApiResponse<SkillDto> updateSkill(
            // 【注解】@PathVariable：从路径占位符 {id} 中提取待修改技能的主键数值。
            @PathVariable Long id,
            // 【注解】@Valid：对更新入参执行 Jakarta Bean Validation 合法性检查。
            // 【注解】@RequestBody：把请求正文 JSON 反序列化为 UpsertSkillRequest 对象。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping：将 HTTP DELETE 请求映射到 /api/v1/resume/skills/{id}，按主键删除技能并清除缓存。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation：在 Swagger 文档中标注本接口通过 MyBatis 按主键删除技能条目。
    @Operation(summary = "按 ID 删除技能条目（MyBatis）")
    public ApiResponse<Void> deleteSkill(
            // 【注解】@PathVariable：从 URL 路径中提取待删除技能的主键数值。
            @PathVariable Long id
    ) {
        resumeService.deleteSkill(id);
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping：将 HTTP GET 请求映射到 /api/v1/resume/analytics，返回由原生 SQL GROUP BY 汇总的技能分类统计与项目计数看板。
    @GetMapping("/analytics")
    // 【注解】@Operation：在 Swagger 文档中说明本接口完全通过 MyBatis 原生 SQL 产出技能分类统计与项目计数报表。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 MyBatis GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
