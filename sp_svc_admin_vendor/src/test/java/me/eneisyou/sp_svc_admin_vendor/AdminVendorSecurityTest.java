package me.eneisyou.sp_svc_admin_vendor;

// 导入纯 Java 公共契约库中的跨模块接口与不可变 DTO（在独立测试中由 @MockitoBean 替身替代真实持久化模块）
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入 JUnit 5 生命周期与用例标注注解
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring Boot 容器测试、依赖注入、Spring Security 测试身份模拟与 Boot 4 官方 MockitoBean 注解
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
// 导入 MockMvc 进程内 Web 测试客户端及其构建器
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

// 导入时间与集合工具
import java.time.Instant;
import java.util.List;

// 静态导入 Hamcrest 字符串匹配器、Mockito 打桩/校验以及 Spring Security / MockMvc 测试 DSL
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/// 【文件定位】`sp_svc_admin_vendor` 安全防线、HTMX 碎片渲染与 Spring 7 `@Retryable` 容器测试（sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java）
///
/// - 所属层级：后端 PUT 阶段零 Docker、零浏览器容器级测试层（加载 `AdminVendorTestApplication` 完整测试上下文）。
/// - 【作用与原理】
///   通过 `@MockitoBean` 隔离跨模块契约 [ResumeModuleApi] 与 [VisitorModuleApi]，同时完整启动真实的 `AdminSecurityConfig` 过滤链、
///   Thymeleaf + Layout Dialect 模板引擎与 `AdminResilienceConfig` 重试代理，集中验证 7 个用例覆盖的 6 大边界：
///   1. 未认证访问 `/admin` 被 302 跳转至 `/admin/login`，且登录页与 5 个本地静态 CSS/JS 资产全部匿名放行返回 200；
///   2. 角色隔离：`ROLE_USER` 访问 `/admin` 返回 403，`ROLE_ADMIN` 能完整渲染母版、仪表盘并输出隐藏字段 `name="_csrf"`；
///   3. CSRF 防线与 PRG：POST `/admin/projects` 缺少 CSRF 返回 403，带 `.with(csrf())` 提交成功后 302 重定向至 `/admin/projects`；
///   4. HTMX 单行碎片替换：带 `HX-Request: true` 审核留言仅返回 `<tr id="visitor-row-1">`，不含 `<html` 或 `<!DOCTYPE`；
///   5. HTMX 空体删除：带 `HX-Request: true` 删除留言返回 `200 OK` 空响应体；
///   6. Spring Framework 7 原生 `@Retryable`：下游首次抛异常后自动重试 1 次并成功渲染项目列表页。
/// - 【多对多关联文件】
///   * 测试引导类与配置：`AdminVendorTestApplication.java`、`sp_svc_admin_vendor/src/test/resources/application.yaml`
///   * 被测核心类：`config/AdminSecurityConfig.java`、`config/AdminResilienceConfig.java`、`service/AdminGatewayService.java`、全部 4 个控制器与 Thymeleaf 模板
///   * 对照组同类测试：`sp_svc_admin_vanilla/src/test/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaSecurityTest.java`
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整测试容器（MOCK Web 环境，不占端口），
//   加载真实 Spring Security 7 过滤链、Thymeleaf 模板解析器与 Spring 7 @Retryable 动态代理。
@SpringBootTest
class AdminVendorSecurityTest {

    // =========================================================================
    // 【分区】一、Web 上下文、带安全链的 MockMvc 与跨模块契约替身装配
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：注入完整 WebApplicationContext，供下方构建挂载真实安全过滤链的 MockMvc。
    @Autowired
    private WebApplicationContext context;

    // 作用：保存挂载了 springSecurity() 过滤链的进程内 HTTP 模拟客户端
    private MockMvc mockMvc;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：向容器注册 ResumeModuleApi 替身 Bean（替代真实简历模块），每个用例后自动复位。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：向容器注册 VisitorModuleApi 替身 Bean（替代真实访客模块），用于打桩留言列表、审核与删除。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 【注解】@BeforeEach（来自 JUnit 5）：每个 @Test 执行前重建 MockMvc，并显式调用 .apply(springSecurity()) 将 AdminSecurityConfig 的过滤链挂载进 MockMvc。
    // 【避坑提醒】如果漏写 .apply(springSecurity())，MockMvc 会完全绕过 Spring Security 过滤器，导致未登录跳转与 CSRF 403 断言全部失效。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // =========================================================================
    // 【分区】二、登录重定向、匿名静态资源与角色权限边界验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证未登录请求受保护后台首页会被拦截并 302 重定向到自定义登录页。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中输出清晰的中文测试标题。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        // 不带登录态直接 GET /admin，断言 HTTP 3xx 且 Location 指向 /admin/login
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证登录页与 5 个本地静态资源文件均在 AdminSecurityConfig 匿名白名单内。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证登录页与本地 Tailwind / HTMX / Alpine 静态文件匿名可访问。
    @DisplayName("登录页面及本地 Vendor 静态资产（Tailwind/HTMX/Alpine）应允许匿名访问")
    void shouldAllowAnonymousLoginPageAndVendorAssets() throws Exception {
        // 匿名 GET 登录页返回 200，且渲染出中文标题与编译版 Tailwind 样式表引用
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")))
                .andExpect(content().string(containsString("/css/vendor/tailwind.css")));

        // 逐一验证全部本地静态 CSS / JS 均可匿名访问返回 200（确保未登录状态下的登录页不出现 302 死循环或样式丢失）
        mockMvc.perform(get("/css/vendor/tailwind.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/admin-custom.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/vendor/htmx.min.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/vendor/alpine.min.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/admin-htmx-csrf.js")).andExpect(status().isOk());
    }

    // 【注解】@Test（来自 JUnit 5）：验证持有 ADMIN 角色的管理员可访问总览页并正常渲染母版、仪表盘与隐藏 CSRF 令牌。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：
    //   作用与效果：在测试方法执行期间自动向 SecurityContext 填充已认证用户（username="admin"，权限 ROLE_ADMIN），免去每次模拟走登录表单。
    //   等效说明：等价于在 MockMvc 请求上附加 .with(user("admin").roles("ADMIN"))，声明在方法上更简洁。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 ADMIN 角色渲染完整母版与仪表盘碎片。
    @DisplayName("拥有 ADMIN 角色应可访问控制台并组合渲染 common 与 dashboard 业务域模板")
    void shouldAllowAdminAccessToDashboard() throws Exception {
        // 打桩简历与访客数据供 AdminDashboardController#dashboard 聚合
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/flsp", "assets/models/avatar.glb", true
        );
        when(resumeModuleApi.getBundle()).thenReturn(
                new ResumeBundleDto(profile, List.of(), List.of(), List.of())
        );
        when(visitorModuleApi.listAllMessages()).thenReturn(List.of());
        when(visitorModuleApi.listProjectStats()).thenReturn(List.of());

        // 断言 HTTP 200，且响应 HTML 同时包含母版导航标题、总览主标题、档案编辑表单以及 Thymeleaf th:action 自动生成的隐藏 _csrf 字段
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("模块化单体控制台总览")))
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")))
                .andExpect(content().string(containsString("个人档案快捷编辑")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    // 【注解】@Test（来自 JUnit 5）：验证已认证但缺少 ADMIN 角色的普通 USER 账号访问后台被拒绝返回 403。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟仅持有 ROLE_USER 权限的普通已登录账号，测试 hasRole("ADMIN") 角色隔离防线。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收普通角色越权拦截。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 【分区】三、CSRF 令牌防线与新建项目 PRG 重定向验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 POST 写接口漏传 CSRF 返回 403，带合法 CSRF 提交后保存并 302 跳转项目列表页。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：以 ADMIN 角色通过角色鉴权，精准聚焦测试 CSRF 与表单保存流程。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例同时覆盖 CSRF 拒绝与合法提交 PRG 重定向。
    @DisplayName("缺失 CSRF 应返回 403；携带合法 CSRF 提交项目表单应按 PRG 重定向至项目列表")
    void shouldEnforceCsrfAndCreateProjectWithPrgRedirect() throws Exception {
        // 第一步：故意不调用 .with(csrf()) 发送 POST /admin/projects，断言被 CsrfFilter 拦截返回 403 Forbidden
        mockMvc.perform(post("/admin/projects")
                        .param("slug", "no-csrf-proj")
                        .param("title", "无令牌测试"))
                .andExpect(status().isForbidden());

        // 第二步：打桩同进程简历契约返回创建成功后的项目 DTO
        when(resumeModuleApi.createProject(any())).thenReturn(
                new ProjectDto(1L, "vendor-test-proj", "现代后台测试项目", null, "全栈",
                        "摘要", null, null, List.of("Java 25", "HTMX"), null, null, false, 10)
        );

        // 第三步：通过 .with(csrf()) 携带合法令牌并提交完整合规字段，断言返回 302 重定向到 /admin/projects
        mockMvc.perform(post("/admin/projects")
                        .with(csrf())
                        .param("slug", "vendor-test-proj")
                        .param("title", "现代后台测试项目")
                        .param("category", "全栈")
                        .param("summary", "通过 Vendor SSR 后台创建")
                        .param("techStackText", "Java 25, HTMX"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));
    }

    // =========================================================================
    // 【分区】四、HTMX 局部单行碎片替换与空体删除响应验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证携带 HX-Request: true 审核留言时只返回单行 <tr> 碎片，不带整页 <html> 外壳。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 VisitorAdminController#approveMessageHtmx 单行碎片渲染契约。
    @DisplayName("HTMX 审核留言（HX-Request: true）应直接返回单行 visitor-row 碎片且不含 <html> 外壳")
    void shouldReturnSingleRowFragmentForHtmxApproveRequest() throws Exception {
        // 打桩审核后返回 approved = true 的最新留言快照
        VisitorMessageDto approved = new VisitorMessageDto(
                1L, "张架构", "CloudCorp", "Staff Engineer", "arch@cloudcorp.dev",
                "INTERVIEW_INVITE", "非常欣赏这套全栈架构，期待进一步沟通！", true, Instant.now()
        );
        when(visitorModuleApi.approveMessage(1L)).thenReturn(approved);

        // 模拟 HTMX 带 CSRF 令牌与 HX-Request: true 请求头提交，验证返回纯 <tr> 片段且无完整文档外壳
        mockMvc.perform(post("/admin/visitors/1/approve")
                        .with(csrf())
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"visitor-row-1\"")))
                .andExpect(content().string(containsString("张架构")))
                .andExpect(content().string(containsString("已公开")))
                .andExpect(content().string(not(containsString("<html"))))
                .andExpect(content().string(not(containsString("<!DOCTYPE"))));
    }

    // 【注解】@Test（来自 JUnit 5）：验证携带 HX-Request: true 删除留言返回 200 OK 空体，驱动前端 hx-swap="outerHTML" 移除行。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 HTMX 删除留言返回 200 空体并确实调用了访客契约。
    @DisplayName("HTMX 删除留言（HX-Request: true）应返回 200 OK 空响应体以便移除目标行")
    void shouldReturnEmptyOkForHtmxDeleteRequest() throws Exception {
        // 打桩删除方法正常完成不抛异常
        doNothing().when(visitorModuleApi).deleteMessage(1L);

        // 模拟 HTMX 提交删除并断言返回 200 OK 与完全空白响应体
        mockMvc.perform(post("/admin/visitors/1/delete")
                        .with(csrf())
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        // 核验底层访客契约的 deleteMessage(1L) 恰好执行了 1 次
        verify(visitorModuleApi, times(1)).deleteMessage(1L);
    }

    // =========================================================================
    // 【分区】五、Spring Framework 7 原生 @Retryable 自动重试恢复验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 AdminResilienceConfig 激活了 AdminGatewayService 上的 Spring 7 @Retryable。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份访问 /admin/projects。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收下游首次瞬断异常后自动重试并成功渲染列表页。
    @DisplayName("Spring 7 原生 @Retryable：下游首次抖动异常后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        // 准备重试成功后返回的测试项目 DTO
        ProjectDto sample = new ProjectDto(
                1L, "retry-vendor-demo", "Vendor 重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7", "Tailwind v4"), null, null, true, 1
        );
        // 连续两次调用打桩：第 1 次抛出瞬时故障，第 2 次（内层第 1 次重试）成功返回数据
        when(resumeModuleApi.listProjects())
                .thenThrow(new RuntimeException("Transient read blip"))
                .thenReturn(List.of(sample));

        // 断言 HTTP 200 且页面正确渲染出重试后拿到的项目行
        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vendor 重试恢复验证项目")))
                .andExpect(content().string(containsString("id=\"project-row-1\"")));

        // 断言底层契约 listProjects() 恰好被调用 2 次（首次失败 + 第 1 次重试成功）
        verify(resumeModuleApi, times(2)).listProjects();
    }
}
