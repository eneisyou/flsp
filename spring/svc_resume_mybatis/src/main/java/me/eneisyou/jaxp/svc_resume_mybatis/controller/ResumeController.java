// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的 Web 控制器（Controller）包下
package me.eneisyou.jaxp.svc_resume_mybatis.controller;

// 引入 OpenAPI 3 单接口文档描述注解，用于 Swagger UI 展示接口标题与说明
import io.swagger.v3.oas.annotations.Operation;
// 引入 OpenAPI 3 控制器分组标签注解，用于在 Swagger UI 中归类接口
import io.swagger.v3.oas.annotations.tags.Tag;
// 引入 Jakarta Bean Validation 级联校验触发注解，配合请求体 DTO 上的约束注解使用
import jakarta.validation.Valid;
// 引入 Lombok 必需参数构造器注解，自动为 private final 字段生成构造器供 Spring 依赖注入
import lombok.RequiredArgsConstructor;
// 引入公共不可变个人档案 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 引入公共不可变项目作品 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 引入公共不可变简历统计报表 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeAnalyticsDto;
// 引入公共不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入公共不可变技能条目 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.SkillDto;
// 引入全局统一 HTTP JSON 响应外层结构（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/model/ApiResponse.java）
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
// 引入个人档案更新请求入参 record（同模块 dto/UpsertProfileRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProfileRequest;
// 引入项目作品新增/更新请求入参 record（同模块 dto/UpsertProjectRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertProjectRequest;
// 引入技能条目新增/更新请求入参 record（同模块 dto/UpsertSkillRequest.java）
import me.eneisyou.jaxp.svc_resume_mybatis.dto.UpsertSkillRequest;
// 引入纯 MyBatis 简历核心业务服务类（同模块 service/ResumeMybatisService.java）
import me.eneisyou.jaxp.svc_resume_mybatis.service.ResumeMybatisService;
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
// 引入 Spring MVC URL 查询字符串参数绑定注解
import org.springframework.web.bind.annotation.RequestParam;
// 引入 Spring MVC REST 控制器组合注解
import org.springframework.web.bind.annotation.RestController;

// 引入 JDK List 集合，承载项目列表与技能列表返回值
import java.util.List;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版简历业务域 REST 控制器（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/controller/ResumeController.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Web 接口（Controller）层。
 * - 【作用与原理】
 *   暴露 {@code /api/v1/resume/**} 全部外部 REST 接口，专门负责：HTTP 路由分发、路径参数/查询参数/JSON 请求体解析、
 *   通过 {@code @Valid} 触发输入合法性校验、把业务处理委托给 {@link ResumeMybatisService}，最后使用 {@link ApiResponse#ok(Object)} 包装成统一外层 JSON。
 *   本类不编写 {@code try-catch} 处理异常，所有参数校验失败（400）、业务异常（400/404/409）与系统异常均由
 *   {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 统一拦截并转换为标准错误 JSON。
 * - 【依赖来源】
 *   通过 Lombok {@code @RequiredArgsConstructor} 生成单参构造器，由 Spring 自动注入 {@link ResumeMybatisService} 单例 Bean。
 * - 【调用链路】
 *   1. 外部客户端调用：React 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js} 经单体入口 {@code app_mybatis} 访问 {@code /api/v1/resume/**}
 *      -&gt; 本控制器 -&gt; {@link ResumeMybatisService} -&gt; {@code ResumeCacheManager} + 4 个 MyBatis {@code @Mapper} -&gt; PostgreSQL {@code resume} Schema -&gt; {@link ApiResponse} JSON；
 *   2. 同进程模块调用：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinKnowledgeService.java} 和
 *      {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java} 不经过本控制器，
 *      直接通过 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 进程内调用 {@link ResumeMybatisService}。
 * - 【对比学习】
 *   本控制器的全部路径、HTTP 方法、请求参数、校验规则和响应 JSON 字段，与对照组
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java} 100% 一致，
 *   确保 2 套 React 客户端对接 {@code app_mybatis}（GCP Cloud Run）或 {@code app_jpa}（阿里云 FC 3.0）时完全无感知。
 */
// 【注解】@RestController（来自 Spring WebMVC）：
//   1. 作用与效果：组合注解，把本类注册为 Spring MVC 控制器 Bean，并把每个映射方法的返回值直接经 Jackson 序列化为 JSON 写进 HTTP 响应体（不走视图模板解析）。
//   2. 等效替代：在类上同时贴 `@Controller` + `@ResponseBody`（两者在 Spring 源码中完全等价）；`@RestController` 是纯 JSON API 的标准简写。
@RestController
// 【注解】@RequestMapping("/api/v1/resume")（来自 Spring WebMVC）：
//   1. 作用与效果：为本类内所有接口方法统一加上版本化路径前缀 `/api/v1/resume`，避免在 13 个方法上重复拼接前缀。
//   2. 等效替代：省略类级别注解，在每个 `@GetMapping` / `@PostMapping` 等方法注解中完整写出 `/api/v1/resume/...`；类级别声明更集中且不易拼错。
@RequestMapping("/api/v1/resume")
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   1. 作用与效果：编译期自动为所有 `private final` 字段生成构造器 `public ResumeController(ResumeMybatisService resumeService)`；
//      Spring 检测到类只有一个构造器时会自动执行构造器注入（无需再写 `@Autowired`）。
//   2. 等效替代：手工编写该构造器，或在字段上贴 `@Autowired`（字段注入不利于不可变性与纯单元测试，Spring 官方推荐构造器注入）。
@RequiredArgsConstructor
// 【注解】@Tag（来自 Swagger / OpenAPI 3）：
//   1. 作用与效果：在 Swagger UI 在线文档中将本控制器的全部 13 个接口归为一个分组，并标明底层为纯 MyBatis 实现。
//   2. 等效替代：不写该注解时 Springdoc 默认以类名 `resume-controller` 自动分组；显式标注可提供清晰中文说明。
@Tag(name = "Resume API (Pure MyBatis)", description = "纯 MyBatis 4.0.1 版个人档案、履历时间线、技能栈与精选作品集接口")
public class ResumeController {

    // 简历业务域核心服务（定义于同模块 service/ResumeMybatisService.java），由 Lombok 生成的构造器经 Spring 自动注入
    private final ResumeMybatisService resumeService;

    // =========================================================================
    // 【分区】一、首屏聚合查询接口（经 ResumeCacheManager 声明式缓存加速）
    // =========================================================================

    // 【注解】@GetMapping("/bundle")（来自 Spring WebMVC）：
    //   1. 作用与效果：映射 `GET /api/v1/resume/bundle`，一次性返回个人档案、履历、技能和项目 4 份数据，减少前端首屏 HTTP 请求次数；
    //      由前端 `react/lib_common/src/data/client/jaxpApiClient.js` 的 `fetchResumeBundle()` 调用。
    //   2. 等效替代：`@RequestMapping(path = "/bundle", method = RequestMethod.GET)`；`@GetMapping` 是其更简洁的语义化元注解。
    @GetMapping("/bundle")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中声明当前接口的简短标题和详细描述；无框架运行期拦截作用。
    @Operation(summary = "获取完整简历聚合包（纯 MyBatis）", description = "经 ResumeCacheManager 缓存，一次性返回档案、履历、技能与项目")
    public ApiResponse<ResumeBundleDto> getBundle() {
        // 委托 Service（内部优先读取 ResumeCacheManager 缓存）组装四表聚合包，并用 ApiResponse.ok 包装成 code=200 响应
        return ApiResponse.ok(resumeService.getBundle());
    }

    // =========================================================================
    // 【分区】二、个人档案与精选项目作品接口（纯 MyBatis + 手写 CAS SQL 乐观锁）
    // =========================================================================

    // 【注解】@GetMapping("/profile")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/profile` 读取个人档案；等效于 `@RequestMapping(path = "/profile", method = RequestMethod.GET)`。
    @GetMapping("/profile")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "获取个人档案（MyBatis）")
    public ApiResponse<ProfileDto> getProfile() {
        // 调用 Service 读取第一条个人档案（不存在时由 Service 抛 404 BusinessException），正常返回统一成功信封
        return ApiResponse.ok(resumeService.getProfile());
    }

    // 【注解】@PutMapping("/profile")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/profile` 全量覆盖更新个人档案并清理缓存；
    //   等效于 `@RequestMapping(path = "/profile", method = RequestMethod.PUT)`。
    @PutMapping("/profile")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "更新个人档案（MyBatis）")
    public ApiResponse<ProfileDto> updateProfile(
            // 客户端提交的更新个人档案请求对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProfileRequest.java`
            // 【注解】@Valid（来自 Jakarta Bean Validation）：
            //   1. 作用与效果：在进入方法体之前自动触发 `UpsertProfileRequest` 上所有 `@NotBlank`/`@Size`/`@Email` 约束检查，失败时抛 `MethodArgumentNotValidException` 并由 GlobalExceptionHandler 转为 HTTP 400。
            //   2. 等效替代：Spring 专属 `@Validated`（除支持标准校验外还支持校验分组 `groups`）；无需分组时标准 `@Valid` 与之完全等效。
            // 【注解】@RequestBody（来自 Spring WebMVC）：
            //   1. 作用与效果：通过 `MappingJackson2HttpMessageConverter` 将 HTTP 请求体中的 JSON 反序列化为 Java 25 `record` 实例。
            //   2. 等效替代：接收 `HttpEntity<UpsertProfileRequest>` 再调用 `getBody()`；直接用 `@RequestBody` 更简洁。
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        // 委托 Service 更新数据库、清除简历整包缓存并发布进程内刷新事件，随后返回最新档案 DTO
        return ApiResponse.ok(resumeService.updateProfile(request));
    }

    // 【注解】@GetMapping("/projects")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/projects`，按 `display_order ASC, id ASC` 返回全部项目作品；
    //   等效于 `@RequestMapping(path = "/projects", method = RequestMethod.GET)`。
    @GetMapping("/projects")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "获取项目作品列表（MyBatis）")
    public ApiResponse<List<ProjectDto>> listProjects() {
        // 调用 Service 查询全量有序项目列表并包装为统一响应返回
        return ApiResponse.ok(resumeService.listProjects());
    }

    // 【注解】@PostMapping("/projects")（来自 Spring WebMVC）：映射 `POST /api/v1/resume/projects` 创建新项目作品；
    //   等效于 `@RequestMapping(path = "/projects", method = RequestMethod.POST)`。
    @PostMapping("/projects")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "新增项目作品（MyBatis + 主键回填）")
    public ApiResponse<ProjectDto> createProject(
            // 客户端提交的新增项目请求对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java`
            // 【注解】@Valid（来自 Jakarta Bean Validation）：校验 `slug` 正则、`title`/`category`/`summary` 非空及列宽限制；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody（来自 Spring WebMVC）：把 HTTP 请求正文 JSON 反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        // 委托 Service 执行 slug 查重、入库回填自增主键、清除缓存并发布刷新事件，返回新建的项目 DTO
        return ApiResponse.ok(resumeService.createProject(request));
    }

    // 【注解】@PutMapping("/projects/{id}")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/projects/{id}`，结合可选 `?expectedVersion=` 演示手写 CAS 乐观锁；
    //   等效于 `@RequestMapping(path = "/projects/{id}", method = RequestMethod.PUT)`。
    @PutMapping("/projects/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中说明 `expectedVersion` 可选参数与 409 冲突行为。
    @Operation(summary = "更新项目作品（MyBatis 手写 CAS 乐观锁）", description = "可选传入 expectedVersion 验证手写 CAS 乐观锁，冲突时返回 409")
    public ApiResponse<ProjectDto> updateProject(
            // 待修改项目的主键 ID（对应表列 `resume.t_project.id`，类型为 JDK Long，来自请求路径 `/projects/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：
            //   1. 作用与效果：从 URL 模板占位符 `{id}` 提取字符串并自动转换为 `Long`；格式非法（如传入非数字）时返回 HTTP 400。
            //   2. 等效替代：显式写成 `@PathVariable("id")`；因为 `put-tool` 已开启 `-parameters` 保留形参名，两者等价。
            @PathVariable Long id,
            // 客户端期望匹配的乐观锁版本号（对应表列 `resume.t_project.version`，类型为 JDK Long，可为 null，来自查询串 `?expectedVersion=0`）
            // 【注解】@RequestParam（来自 Spring WebMVC）：
            //   1. 作用与效果：提取 URL 查询参数 `expectedVersion`；`required = false` 表示调用方不传时自动赋 `null`（由 Service 默认取当前库中版本号）。
            //   2. 等效替代：参数类型写成 `Optional<Long>` 并省略 `required = false`，两者效果相同；直接使用可空 `Long` 传参更直观。
            @RequestParam(required = false) Long expectedVersion,
            // 客户端提交的项目更新请求对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java`
            // 【注解】@Valid：更新前执行完整字段合法性校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertProjectRequest`。
            @Valid @RequestBody UpsertProjectRequest request
    ) {
        // 委托 Service 执行手写 CAS SQL 乐观锁更新（冲突时抛 HTTP 409），成功后清缓存并返回最新项目 DTO
        return ApiResponse.ok(resumeService.updateProject(id, request, expectedVersion));
    }

    // 【注解】@GetMapping("/projects/{slug}")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/projects/{slug}` 按唯一标识读取项目详情；
    //   等效于 `@RequestMapping(path = "/projects/{slug}", method = RequestMethod.GET)`。
    @GetMapping("/projects/{slug}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "按 slug 查询项目详情（MyBatis）")
    public ApiResponse<ProjectDto> getProjectBySlug(
            // 项目 URL 唯一标识（对应表列 `resume.t_project.slug`，类型为 JDK String，来自前端详情页请求的 `/projects/{slug}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：将路径模板 `{slug}` 提取并绑定到形参 `slug`；等效于 `@PathVariable("slug")`。
            @PathVariable String slug
    ) {
        // 调用 Service 按 slug 查库（不存在时抛出 404 BusinessException），返回项目详情 DTO
        return ApiResponse.ok(resumeService.getProjectBySlug(slug));
    }

    // 【注解】@DeleteMapping("/projects/{id}")（来自 Spring WebMVC）：映射 `DELETE /api/v1/resume/projects/{id}` 按主键删除项目；
    //   等效于 `@RequestMapping(path = "/projects/{id}", method = RequestMethod.DELETE)`。
    @DeleteMapping("/projects/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "按 ID 删除项目作品（MyBatis）")
    public ApiResponse<Void> deleteProject(
            // 待删除项目的主键 ID（对应表列 `resume.t_project.id`，类型为 JDK Long，来自请求路径 `/projects/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取 URL 占位符 `{id}` 并转换为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 删除数据库记录、清理缓存并发布刷新事件（记录不存在时抛 404）
        resumeService.deleteProject(id);
        // 删除操作无业务载荷，返回 code=200 且 data=null 的统一成功信封
        return ApiResponse.ok(null);
    }

    // =========================================================================
    // 【分区】三、技能列表增删改查与原生 GROUP BY 聚合统计报表接口
    // =========================================================================

    // 【注解】@GetMapping("/skills")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/skills`，触发 MyBatis `<script><where><if>` 动态条件筛选；
    //   等效于 `@RequestMapping(path = "/skills", method = RequestMethod.GET)`。
    @GetMapping("/skills")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中说明支持组合筛选参数。
    @Operation(summary = "按条件动态查询技能列表（MyBatis）", description = "支持可选 category 与 minProficiency 动态 SQL 过滤")
    public ApiResponse<List<SkillDto>> listSkills(
            // 可选技能分类过滤条件（对应表列 `resume.t_skill.category`，类型为 JDK String，来自查询参数 `?category=...`）
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：未传时注入 `null`，由 `SkillMapper#searchByCondition` 动态跳过分类过滤；
            //   等效于使用 `Optional<String>` 参数。
            @RequestParam(required = false) String category,
            // 可选最低熟练度过滤下限（对应表列 `resume.t_skill.proficiency`，类型为 JDK Integer，来自查询参数 `?minProficiency=...`）
            // 【注解】@RequestParam(required = false)（来自 Spring WebMVC）：使用包装类型 `Integer` 接收可选整数，未传时注入 `null` 跳过下限过滤。
            @RequestParam(required = false) Integer minProficiency
    ) {
        // 委托 Service 规范化入参并执行动态 SQL 查询，包装为统一响应返回
        return ApiResponse.ok(resumeService.listSkills(category, minProficiency));
    }

    // 【注解】@GetMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/skills/{id}` 按主键查询单个技能条目；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.GET)`。
    @GetMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "按 ID 查询单个技能（MyBatis）")
    public ApiResponse<SkillDto> getSkillById(
            // 待查询技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，来自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：提取路径变量 `{id}` 并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 按主键读取技能（不存在时抛 404），包装为统一响应返回
        return ApiResponse.ok(resumeService.getSkillById(id));
    }

    // 【注解】@PostMapping("/skills")（来自 Spring WebMVC）：映射 `POST /api/v1/resume/skills` 新增技能条目；
    //   等效于 `@RequestMapping(path = "/skills", method = RequestMethod.POST)`。
    @PostMapping("/skills")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "新增技能条目（MyBatis + 主键回填）")
    public ApiResponse<SkillDto> createSkill(
            // 客户端提交的新增技能请求对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertSkillRequest.java`
            // 【注解】@Valid：触发分类/名称非空、列宽及熟练度 0~100 范围校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        // 委托 Service 插入技能并回填自增主键、清除缓存并发布刷新事件，返回新建的技能 DTO
        return ApiResponse.ok(resumeService.createSkill(request));
    }

    // 【注解】@PutMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `PUT /api/v1/resume/skills/{id}` 使用 MyBatis 动态 `<set>` 更新技能；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.PUT)`。
    @PutMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "动态更新技能条目（MyBatis <set> 动态 SQL）")
    public ApiResponse<SkillDto> updateSkill(
            // 待修改技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，来自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 占位符 `{id}` 提取主键并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id,
            // 客户端提交的技能更新请求对象，类定义见 `spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertSkillRequest.java`
            // 【注解】@Valid：触发字段非空、列宽及熟练度 0~100 校验；等效于不带分组的 `@Validated`。
            // 【注解】@RequestBody：将 HTTP 请求体 JSON 反序列化为 `UpsertSkillRequest`。
            @Valid @RequestBody UpsertSkillRequest request
    ) {
        // 委托 Service 执行动态 `<set>` 更新（受影响行数为 0 时抛 404）、清除缓存并返回更新后的技能 DTO
        return ApiResponse.ok(resumeService.updateSkill(id, request));
    }

    // 【注解】@DeleteMapping("/skills/{id}")（来自 Spring WebMVC）：映射 `DELETE /api/v1/resume/skills/{id}` 按主键删除技能条目；
    //   等效于 `@RequestMapping(path = "/skills/{id}", method = RequestMethod.DELETE)`。
    @DeleteMapping("/skills/{id}")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "按 ID 删除技能条目（MyBatis）")
    public ApiResponse<Void> deleteSkill(
            // 待删除技能的主键 ID（对应表列 `resume.t_skill.id`，类型为 JDK Long，来自请求路径 `/skills/{id}`）
            // 【注解】@PathVariable（来自 Spring WebMVC）：从 URL 占位符 `{id}` 提取主键并转为 `Long`；等效于 `@PathVariable("id")`。
            @PathVariable Long id
    ) {
        // 委托 Service 删除数据库记录、清理缓存并发布刷新事件（不存在时抛 404）
        resumeService.deleteSkill(id);
        // 返回无业务数据的 code=200 统一成功信封
        return ApiResponse.ok(null);
    }

    // 【注解】@GetMapping("/analytics")（来自 Spring WebMVC）：映射 `GET /api/v1/resume/analytics`，返回由原生 `GROUP BY` 统计的简历分析报表；
    //   等效于 `@RequestMapping(path = "/analytics", method = RequestMethod.GET)`。
    @GetMapping("/analytics")
    // 【注解】@Operation（来自 Swagger / OpenAPI 3）：在 Swagger UI 中标注接口摘要。
    @Operation(summary = "获取简历技能分类聚合与项目统计（纯 MyBatis GROUP BY）")
    public ApiResponse<ResumeAnalyticsDto> getAnalytics() {
        // 委托 Service 汇总技能总数、分类聚合统计、项目总数与精选项目数，包装为统一响应返回
        return ApiResponse.ok(resumeService.getAnalytics());
    }
}
