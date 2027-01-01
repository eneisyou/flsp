// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的 Web 控制器（Controller）包下
package me.eneisyou.jaxp.svc_resume_jpa.controller;

// 引入 OpenAPI 3 单接口文档描述注解，用于 Swagger UI 展示接口标题和说明
import io.swagger.v3.oas.annotations.Operation;
// 引入 OpenAPI 3 控制器分组标签注解，用于 Swagger UI 归类本组接口
import io.swagger.v3.oas.annotations.tags.Tag;
// 引入 Jakarta Bean Validation 级联校验触发注解，配合请求体 DTO 上的约束注解使用
import jakarta.validation.Valid;
// 引入 Lombok 必需参数构造器注解，自动为 private final 字段生成构造器供 Spring 依赖注入
import lombok.RequiredArgsConstructor;
// 引入公共不可变个人档案 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 引入公共不可变项目作品 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 引入公共不可变简历聚合统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入公共不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入公共不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入全局统一 HTTP JSON 响应外层结构（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 引入更新个人档案 HTTP 请求入参 record（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProfileRequest;
// 引入新增/更新项目作品 HTTP 请求入参 record（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertProjectRequest;
// 引入新增/更新技能条目 HTTP 请求入参 record（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_jpa.dto.UpsertSkillRequest;
// 引入纯 JPA 简历核心业务服务类（同模块 service/ResumeJpaService.java）
import me.eneisyou.jaxp.svc_resume_jpa.service.ResumeJpaService;
// 引入 Spring MVC HTTP DELETE 路由映射注解
import org.springframework.web.bind.annotation.DeleteMapping;
// 引入 Spring MVC HTTP GET 路由映射注解
import org.springframework.web.bind.annotation.GetMapping;
// 引入 Spring MVC URL 路径占位符参数绑定注解
import org.springframework.web.bind.annotation.PathVariable;
// 引入 Spring MVC HTTP POST 路由映射注解
import org.springframework.web.bind.annotation.PostMapping;
// 引入 Spring MVC HTTP PUT 路由映射注解
import org.springframework.web.bind.annotation.PutMapping;
// 引入 Spring MVC HTTP 请求体 JSON 反序列化注解
import org.springframework.web.bind.annotation.RequestBody;
// 引入 Spring MVC 控制器统一路由前缀注解
import org.springframework.web.bind.annotation.RequestMapping;
// 引入 Spring MVC URL 查询参数绑定注解
import org.springframework.web.bind.annotation.RequestParam;
// 引入 Spring MVC REST 控制器组合注解
import org.springframework.web.bind.annotation.RestController;

// 引入 JDK List 集合，承载项目列表与技能列表返回值
import java.util.List;

/**
 * 【文件定位】纯 Spring Data JPA 版简历业务域 REST 控制器（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Web 接口（Controller）层。
 * - 【作用与原理】
 *   严格遵循薄控制器（Thin Controller）分工，不直接操作数据库或编写业务校验逻辑，只负责：
 *   1. 绑定 URL 路径变量、查询参数和 JSON 请求体到 Java 方法参数；
 *   2. 借由 {@code @Valid} 在进入业务方法前触发参数约束检查；
 *   3. 委托 {@link ResumeJpaService} 执行业务，并用 {@link ApiResponse#ok(Object)} 统一包装成功 JSON。
 *   过程中抛出的任何业务异常（400/404/409）、参数校验异常（400）或 Hibernate 乐观锁冲突异常（409），
 *   均由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 统一捕获并转为标准错误 JSON。
 * - 【调用链路】
 *   1. 外部客户端调用：React 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js} 经单体入口 {@code app_jpa} 访问 {@code /api/v1/resume/**}
 *      -&gt; 本控制器 -&gt; {@link ResumeJpaService} -&gt; {@code ResumeCacheManager} + 4 个 JPA Repository -&gt; PostgreSQL {@code resume} Schema -&gt; {@link ApiResponse} JSON；
 *   2. 同进程模块调用：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinKnowledgeService.java} 和
 *      {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java} 不经过本控制器，
 *      直接通过 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 进程内直调 {@link ResumeJpaService}。
 * - 【对比学习】
 *   本控制器的全部路由、HTTP 动词、请求参数和响应字段，与对照组
 *   {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/controller/ResumeController.java} 100% 一致，
 *   双云部署 {@code jaxp-mybatis}（GCP Cloud Run）与 {@code jaxp-jpa}（阿里云 FC 3.0）时前端无需任何兼容判断。
 */
// 【注解】@RestController（来自 Spring WebMVC）：
//   1. 作用与效果：组合注解，等价于 `@Controller + @ResponseBody`；注册为控制器 Bean 并把所有方法返回值直接经 Jackson 3 序列化为 JSON 响应体。
//   2. 等效替代：同时标注 `@Controller` 与 `@ResponseBody`；纯 JSON 接口标准写法为 `@RestController`。
@RestController
// 【注解】@RequestMapping("/api/v1/resume")（来自 Spring WebMVC）：
//   1. 作用与效果：为本类全部 13 个端点统一附加版本化根路径 `/api/v1/resume`，后续不兼容升级可平滑扩展 `/api/v2/resume`。
//   2. 等效替代：在每个方法映射注解中完整写出 `/api/v1/resume/...`；类级别统一配置更清晰且防拼写失误。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   1. 作用与效果：编译期自动生成单参构造器 `public ResumeController(ResumeJpaService resumeService)`，Spring 检测到唯一构造器后自动执行构造器注入。
//   2. 等效替代：手工编写构造器或在字段上写 `@Autowired`（生产代码应优先使用 `final` + 构造器注入保证不可变性）。
@RequiredArgsConstructor
// 【注解】@Tag（来自 Swagger / OpenAPI 3）：在 Swagger UI 文档中将本组接口归类并标明底层实现为纯 JPA；不写则默认用类名分组。
@Tag(name = "Resume API (Pure JPA)", description = "纯 Spring Data JPA 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    // 简历业务域核心服务（定义于同模块 service/ResumeJpaService.java），
    // 在生产环境由 `spring/app_jpa/.../JaxpJpaApplication.java`（独立测试由 `ResumeJpaTestApplication.java`）扫描注册，
    // 被 Spring 套上 `@Transactional` 与 `AuditAspect` 代理后经上方构造器注入本字段
    private final ResumeJpaService resumeService;

    // =========================================================================
    // 【分区】一、首屏聚合查询接口（经 ResumeCacheManager 声明式缓存加速）
    // =========================================================================

    // 【注解】@GetMapping("/bundle")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/bundle` 返回首屏四表聚合数据；
    //   等效于 `@RequestMapping(path = "/bundle", method = RequestMethod.GET)`；前端调用方为 `react/lib_common/src/data/client/jaxpApiClient.js`。
    @GetMapping("/bundle")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中展示本接口摘要与缓存说明。
    @Operation(summary = "获取完整简历聚合包（纯 JPA）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        // 委托 Service（内部经 ResumeCacheManager 缓存加速）读取四表数据并包装为 code=200 统一响应
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【分区】二、个人档案与精选项目作品接口（全套 CRUD + JPA @Version 乐观锁）
    // =========================================================================

    // 【注解】@GetMapping("/profile")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/profile` 读取个人档案；等效于 `@RequestMapping(path = "/profile", method = RequestMethod.GET)`。
    @GetMapping("/profile")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "获取个人档案（JPA）")
    public ApiResponse<ProfileDto> getProfile() {
        // 调用 Service 读取第一条档案（未初始化时抛 404 BusinessException），包装为统一成功信封返回
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping("/profile")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/profile` 全量覆盖更新个人档案；
    //   等效于 `@RequestMapping(path = "/profile", method = RequestMethod.PUT)`。
    @PutMapping("/profile")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "更新个人档案（JPA）")
    public ApiResponse<ProfileDto> updateProfile(
            // 客户端提交的更新个人档案请求对象，类定义见 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java`
            // 【注解】@Valid（来自 Jakarta Bean Validation）：在进入方法体前触发请求对象上所有 `@NotBlank`/`@Size`/`@Email` 约束检查，失败时转 HTTP 400；
            //   等效替代为 Spring 专属 `@Validated`（无需分组时完全等价）。
            // 【注解】@RequestBody（来自 Spring WebMVC）：通过 Jackson 3 把 HTTP 请求正文 JSON 反序列化为 Java 25 `record` 实例；等效替代为 `HttpEntity<UpsertProfileRequest>`。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        // 委托 Service 落库、清缓存并广播进程内刷新事件，返回更新后的档案 DTO
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping("/projects")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/projects`，按 `displayOrder ASC, id ASC` 返回全部项目列表；
    //   等效于 `@RequestMapping(path = "/projects", method = RequestMethod.GET)`。
    @GetMapping("/projects")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "获取项目作品列表（JPA）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        // 调用 Service 返回有序项目列表并包装为统一响应
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping("/projects")（来自 Spring WebMVC）：映射 `POST /api/v1/resume/projects` 创建新项目作品；
    //   等效于 `@RequestMapping(path = "/projects", method = RequestMethod.POST)`。
    @PostMapping("/projects")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "新增项目作品（JPA）")
    public ApiResponse<ProjectDto> createProject(
            // 客户端提交的新增项目请求对象，类定义见 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java`
            // 【注解】@Valid：校验 `slug` 正则、`title`/`category`/`summary` 非空及列宽限制；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        // 委托 Service 执行 slug 查重、入库返回带自增 ID 的 DTO、清除缓存并发布本地刷新事件
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping("/projects/{id}")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/projects/{id}`，配合可选 `?expectedVersion=` 验证 JPA `@Version` 乐观锁；
    //   等效于 `@RequestMapping(path = "/projects/{id}", method = RequestMethod.PUT)`。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明 `expectedVersion` 可选参数及 409 乐观锁冲突行为。
    @Operation(summary = "更新项目作品（JPA @Version 乐观锁）", description = "可选传入 expectedVersion 校验并发版本，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 待修改项目的主键 ID（对应表列 `resume.t_project.id`，类型为 JDK Long，源自请求路径 `/projects/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取 URL 占位符 `{id}` 并转换为 `Long`；依赖 `put-tool` 的 `-parameters` 开关按形参名匹配，等效于 `@PathVariable("id")`。
            @PathVariable Long id,
            // 客户端期望匹配的乐观锁版本号（对应表列 `resume.t_project.version`，类型为可空 JDK Long，源自查询参数 `?expectedVersion=0`）
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：未传该查询参数时注入 `null`；等效替代为 `Optional<Long>` 参数类型。
            @RequestParam(required = false) Long expectedVersion,
            // 客户端提交的项目更新请求对象，类定义见 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java`
            // 【注解】@Valid：更新前执行完整字段合法性校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求正文 JSON 反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        // 委托 Service 校验版本并调用 saveAndFlush 触发 Hibernate @Version 更新，成功后清缓存并返回最新 DTO
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping("/projects/{slug}")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/projects/{slug}` 按唯一标识读取项目详情；
    //   等效于 `@RequestMapping(path = "/projects/{slug}", method = RequestMethod.GET)`。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "按 slug 查询项目详情（JPA）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 项目 URL 唯一标识（对应表列 `resume.t_project.slug`，类型为 JDK String，源自前端详情页请求路径 `/projects/{slug}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{slug}`；等效于 `@PathVariable("slug")`。
            @PathVariable String slug
    ) {
        // 调用 Service 按 slug 查库（不存在抛 404），包装为统一响应返回
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping("/projects/{id}")（来自 Spring WebMVC）：映射 `DELETE /api/v1/resume/projects/{id}` 按主键删除项目；
    //   等效于 `@RequestMapping(path = "/projects/{id}", method = RequestMethod.DELETE)`。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "按 ID 删除项目作品（JPA）")
    public ApiResponse<Void> deleteProject(
            // 待删除项目的主键 ID（对应表列 `resume.t_project.id`，类型为 JDK Long，源自请求路径 `/projects/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{id}` 并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 检查存在性后删除数据库记录、清除缓存并广播刷新事件
        resumeService.deleteProject(id);
        // 返回无载荷的 code=200 统一成功信封
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】三、技能列表增删改查与 JPQL GROUP BY 聚合统计报表接口
    // =========================================================================

    // 【注解】@GetMapping("/skills")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/skills`，执行 JPQL 可选多条件过滤；
    //   等效于 `@RequestMapping(path = "/skills", method = RequestMethod.GET)`。
    @GetMapping("/skills")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明支持可选分类与最低熟练度组合筛选。
    @Operation(summary = "按条件动态查询技能列表（JPA JPQL）", description = "支持可选 category 与 minProficiency 动态条件过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 可选技能分类筛选条件（对应表列 `resume.t_skill.category`，类型为可空 JDK String，源自查询参数 `?category=...`）
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：未传时注入 `null`，由 `SkillRepository#searchByCondition` 放行全部分类。
            @RequestParam(required = false) String category,
            // 可选最低熟练度下限（对应表列 `resume.t_skill.proficiency`，类型为可空 JDK Integer，源自查询参数 `?minProficiency=...`）
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：使用包装类 `Integer` 允许缺省传 `null` 跳过下限过滤。
            @RequestParam(required = false) Integer minProficiency
    ) {
        // 委托 Service 归一化参数并执行 JPQL 动态查询，包装为统一响应返回
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/skills/{id}` 按主键读取单条技能；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.GET)`。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "按 ID 查询单个技能（JPA）")
    public ApiResponse<SkillDto> getSkillById(
            // 待查询技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，源自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径占位符 `{id}` 并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 按主键读取技能（不存在抛 404），返回统一响应
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping("/skills")（来自 Spring WebMVC）：映射 `POST /api/v1/resume/skills` 新增技能条目；
    //   等效于 `@RequestMapping(path = "/skills", method = RequestMethod.POST)`。
    @PostMapping("/skills")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "新增技能条目（JPA）")
    public ApiResponse<SkillDto> createSkill(
            // 客户端提交的新增技能请求对象，类定义见 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java`
            // 【注解】@Valid：触发分类/名称非空、列宽与熟练度 0~100 校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        // 委托 Service 保存新技能、清除缓存并广播刷新事件，返回新建的技能 DTO
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/skills/{id}` 按主键更新技能条目；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.PUT)`。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "更新技能条目（JPA）")
    public ApiResponse<SkillDto> updateSkill(
            // 待更新技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，源自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径变量 `{id}` 并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id,
            // 客户端提交的技能更新请求对象，类定义见 `spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java`
            // 【注解】@Valid：触发完整字段校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        // 委托 Service 查出受管实体并更新保存、清除缓存并广播刷新事件，返回更新后的技能 DTO
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `DELETE /api/v1/resume/skills/{id}` 按主键删除技能条目；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.DELETE)`。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：标注 Swagger 文档摘要。
    @Operation(summary = "按 ID 删除技能条目（JPA）")
    public ApiResponse<Void> deleteSkill(
            // 待删除技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，源自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径变量 `{id}` 并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 校验存在性后删除记录、清除缓存并发布刷新事件
        resumeService.deleteSkill(id);
        // 返回无载荷的 code=200 统一成功信封
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping("/analytics")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/analytics` 返回 JPQL `GROUP BY` 统计报表；
    //   等效于 `@RequestMapping(path = "/analytics", method = RequestMethod.GET)`。
    @GetMapping("/analytics")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：说明通过 JPQL `GROUP BY` 与接口投影统计技能和项目指标。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 JPA JPQL GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        // 委托 Service 聚合技能总数、分类统计与项目计数，包装为统一响应返回
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
