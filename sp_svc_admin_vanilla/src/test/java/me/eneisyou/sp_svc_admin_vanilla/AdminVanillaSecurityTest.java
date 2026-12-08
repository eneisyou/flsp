package me.eneisyou.sp_svc_admin_vanilla;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.client.VisitorAdminClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】{@code sp_svc_admin_vanilla} 全链路安全、静态资源可达性与 Spring 7 {@code @Retryable} 集成测试（sp_svc_admin_vanilla/src/test/.../AdminVanillaSecurityTest.java）
 * <p>
 * - 所属层级：后端自动化集成测试层。
 * - 【作用与原理】
 *   在不启动外部 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）的前提下，
 *   拉起完整的 Spring Boot 应用上下文、真实的 Spring Security 7 过滤链以及 Thymeleaf 模板引擎，
 *   用 {@code @MockitoBean} 替换两个下游声明式 HTTP 客户端，一次性验证 6 条核心能力：
 *   1. 未认证用户访问 {@code /admin} 被 302 重定向到 {@code /admin/login}；
 *   2. 登录页以及全部 6 个纯原生 CSS/JS 静态资源允许匿名访问并返回 {@code 200 OK}；
 *   3. 角色权限隔离（{@code USER} 返回 403，{@code ADMIN} 返回 200 并正确渲染母版、指标卡片、确认弹窗与 CSRF 元数据）；
 *   4. CSRF 防护生效（漏传令牌被拦返回 403；带上令牌提交合法表单走 PRG 302 跳转）；
 *   5. 原生 {@code fetch()} 渐进增强审核分支（携带 {@code X-Requested-With: fetch} + CSRF 返回 200 JSON）；
 *   6. Spring Framework 7 原生 {@code @Retryable} 在下游首调瞬时异常后自动重试并成功渲染列表页。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code context}：由 {@code @SpringBootTest} 启动的完整 {@link WebApplicationContext} 自动注入；</li>
 *     <li>{@code resumeAdminClient} 与 {@code visitorAdminClient}：通过 {@code @MockitoBean} 覆盖 {@code AdminHttpClientConfig} 注册的真实动态代理 Bean，使测试完全隔离外部网络；</li>
 *     <li>{@code mockMvc}：在 {@link #setUp()} 中通过 {@code MockMvcBuilders.webAppContextSetup(context).apply(springSecurity())} 挂载真实安全过滤器链。</li>
 *   </ul>
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整的 Spring Boot 4 应用上下文，真实加载 AdminSecurityConfig、AdminResilienceConfig、Thymeleaf 模板和静态资源映射。
@SpringBootTest
class AdminVanillaSecurityTest {

    // =========================================================================
    // 【分区】一、测试上下文、MockMvc 与下游声明式客户端替身装配
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：从测试应用上下文注入 WebApplicationContext，供下方装配挂载了安全链的 MockMvc。
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：用可控 Mockito 替身替换容器中由 AdminHttpClientConfig 注册的 ResumeAdminClient 代理 Bean。
    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：用可控 Mockito 替身替换容器中由 AdminHttpClientConfig 注册的 VisitorAdminClient 代理 Bean。
    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    // 【注解】@BeforeEach（来自 JUnit 5）：在每条测试方法执行前重建 MockMvc，并显式通过 .apply(springSecurity()) 挂上真实的 Spring Security 7 过滤器链。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // =========================================================================
    // 【分区】二、登录重定向、匿名静态资源白名单与 RBAC 角色隔离验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为一条可执行测试用例，验证未登录访问受保护管理首页时会被 302 重定向到自定义登录页。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：为测试报告与 IDE 测试树指定易读的中文用例标题。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，验证登录页及全部 6 个纯原生 CSS/JS 静态资源都在匿名放行白名单中。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中标明本用例检查登录页和全部纯原生静态资源的匿名 200 可达性。
    @DisplayName("登录页与全部纯原生模块化 CSS / ES JS 静态资源应允许匿名访问并返回 200 OK")
    void shouldAllowAnonymousLoginPageAndVanillaStaticResources() throws Exception {
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")))
                .andExpect(content().string(containsString("/css/base.css")))
                .andExpect(content().string(containsString("/js/admin-csrf.js")));

        mockMvc.perform(get("/css/base.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/layout.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/components.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/admin-csrf.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/confirm-dialog.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/visitor-actions.js")).andExpect(status().isOk());
    }

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，验证持有 ADMIN 角色时可以访问总览页并渲染母版、指标卡、确认弹窗与 CSRF 隐藏域。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：在本次测试的安全上下文中注入已认证的 ROLE_ADMIN 管理员身份，无需先模拟 POST 登录流程。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证 ADMIN 角色可正常渲染仪表盘模板组合。
    @DisplayName("拥有 ADMIN 角色应可访问控制台并渲染纯原生业务域 Thymeleaf 模板组合")
    void shouldAllowAdminAccessToDashboard() throws Exception {
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/flsp", "assets/models/avatar.glb", true
        );
        when(resumeAdminClient.getBundle()).thenReturn(ApiResponse.ok(
                new ResumeBundleDto(profile, List.of(), List.of(), List.of())
        ));
        when(visitorAdminClient.listAllMessages()).thenReturn(ApiResponse.ok(List.of()));
        when(visitorAdminClient.listStats()).thenReturn(ApiResponse.ok(List.of()));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("微服务控制台总览")))
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")))
                .andExpect(content().string(containsString("flsp-confirm-dialog")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，验证普通 USER 角色越权访问后台首页会被 Spring Security 拒绝并返回 403。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟仅持有 ROLE_USER 的已登录普通用户，验证基于角色的访问控制（RBAC）。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证普通 USER 角色访问 /admin 返回 403 Forbidden。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 【分区】三、CSRF 防护、PRG 表单提交、原生 fetch() 渐进增强与 Spring 7 @Retryable 验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，同时验证漏传 CSRF 返回 403 以及携带合法 CSRF 提交表单后走 PRG 302 跳转。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 管理员身份，使请求通过角色校验后聚焦测试 CSRF 防线与表单创建流程。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中清晰说明本用例覆盖 CSRF 拦截与合法表单 PRG 重定向两条断言。
    @DisplayName("缺失 CSRF 应拦截返回 403；携带 CSRF 提交合法项目表单应按 PRG 重定向至项目列表")
    void shouldEnforceCsrfAndCreateProjectWithPrgRedirect() throws Exception {
        mockMvc.perform(post("/admin/projects")
                        .param("slug", "no-csrf-vanilla")
                        .param("title", "无令牌测试"))
                .andExpect(status().isForbidden());

        when(resumeAdminClient.createProject(any())).thenReturn(ApiResponse.ok(
                new ProjectDto(1L, "vanilla-test-proj", "纯原生后台测试项目", null, "全栈",
                        "摘要", null, null, List.of("Java 25", "Vanilla CSS"), null, null, false, 10)
        ));

        mockMvc.perform(post("/admin/projects")
                        .with(csrf())
                        .param("slug", "vanilla-test-proj")
                        .param("title", "纯原生后台测试项目")
                        .param("category", "全栈")
                        .param("summary", "通过 Vanilla SSR 后台创建")
                        .param("techStackText", "Java 25, Vanilla CSS"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));
    }

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，验证原生 fetch() 携带 X-Requested-With: fetch 与 CSRF 令牌审核留言返回 200 JSON。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 管理员身份以访问受保护的访客审核接口。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中标明本用例验证原生 fetch() 异步审核分支返回 200 JSON 并标记已公开。
    @DisplayName("原生 fetch() 审核留言（X-Requested-With: fetch + CSRF）应返回 200 JSON 并标记已审核")
    void shouldApproveVisitorViaNativeFetchWithCsrf() throws Exception {
        VisitorMessageDto approved = new VisitorMessageDto(
                2L, "李工程师", "TechStudio", "Backend Lead", "lead@techstudio.dev",
                "GUESTBOOK", "纯原生渐进增强写得很清晰！", true, Instant.now()
        );
        when(visitorAdminClient.approveMessage(2L)).thenReturn(ApiResponse.ok(approved));

        mockMvc.perform(post("/admin/visitors/2/approve")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.approved").value(true));
    }

    // 【注解】@Test（来自 JUnit 5）：标记本方法为测试用例，验证 AdminResilienceConfig + AdminGatewayService 上的 Spring 7 原生 @Retryable 生效。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 管理员身份以访问受保护的 /admin/projects 页面。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证下游首次异常后自动重试并成功渲染项目列表。
    @DisplayName("Spring 7 原生 @Retryable：下游首次网络抖动后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        ProjectDto sample = new ProjectDto(
                1L, "retry-vanilla-demo", "Vanilla 重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7", "Vanilla JS"), null, null, true, 1
        );
        // 设定替身行为：第 1 次调用抛出瞬时运行时异常，第 2 次重试调用返回正常数据
        when(resumeAdminClient.listProjects())
                .thenThrow(new RuntimeException("Transient network blip"))
                .thenReturn(ApiResponse.ok(List.of(sample)));

        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vanilla 重试恢复验证项目")))
                .andExpect(content().string(containsString("id=\"project-row-1\"")));

        // 断言下游客户端确实被连续调用了 2 次（1 次首次失败 + 1 次重试成功），证明 @Retryable 代理已真实生效
        verify(resumeAdminClient, times(2)).listProjects();
    }

    // =========================================================================
    // 【分区】四、访客审核/删除与项目管理表单/档案更新双路径补全验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证访客留言列表页正常渲染、fetch 删除返回 200 JSON 以及无 JS 表单 PRG 回退路径。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份验证后台访客管理全部路径。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖访客列表页渲染、原生 fetch() 删除与传统表单 PRG 回退。
    @DisplayName("访客管理页应支持列表渲染、原生 fetch() 删除（200 JSON）以及无 JS 表单 PRG 回退")
    void shouldRenderVisitorsAndSupportFetchAndFormFallback() throws Exception {
        VisitorMessageDto pending = new VisitorMessageDto(
                5L, "佐藤架构师", "Tokyo Cloud", "Architect", "sato@example.jp",
                "INTERVIEW", "希望能沟通全栈架构设计。", false, Instant.now()
        );
        when(visitorAdminClient.listAllMessages()).thenReturn(ApiResponse.ok(List.of(pending)));
        when(visitorAdminClient.approveMessage(5L)).thenReturn(ApiResponse.ok(pending));
        when(visitorAdminClient.deleteMessage(5L)).thenReturn(ApiResponse.ok(null));

        mockMvc.perform(get("/admin/visitors"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("佐藤架构师")))
                .andExpect(content().string(containsString("id=\"visitor-row-5\"")))
                .andExpect(content().string(containsString("data-testid=\"visitor-row\"")));

        // 1. 原生 fetch() 异步删除分支（携带 X-Requested-With: fetch + CSRF）
        mockMvc.perform(post("/admin/visitors/5/delete")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 2. 无 JS 传统表单审核与删除 PRG 回退分支
        mockMvc.perform(post("/admin/visitors/5/approve").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));

        mockMvc.perform(post("/admin/visitors/5/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证新建项目表单页、fetch/表单双路径删除项目以及个人档案更新 PRG 跳转。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份验证项目管理与个人档案表单链路。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖新建项目表单页、双路径项目删除与个人档案更新。
    @DisplayName("应支持新建项目表单页、原生 fetch()/表单双路径删除项目及个人档案 PRG 更新")
    void shouldRenderNewProjectFormAndDeleteAndUpdateProfile() throws Exception {
        when(resumeAdminClient.deleteProject(1L)).thenReturn(ApiResponse.ok(null));
        ProfileDto updatedProfile = new ProfileDto(
                1L, "Eneisyou", "Principal Architect", "Full-Stack Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/flsp", "assets/models/avatar.glb", true
        );
        when(resumeAdminClient.updateProfile(any())).thenReturn(ApiResponse.ok(updatedProfile));

        mockMvc.perform(get("/admin/projects/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-testid=\"project-form\"")));

        mockMvc.perform(post("/admin/projects/1/delete")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(post("/admin/projects/1/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));

        mockMvc.perform(post("/admin/profile")
                        .with(csrf())
                        .param("fullName", "Eneisyou")
                        .param("headline", "Principal Architect")
                        .param("bio", "Java 25 + Flutter Web")
                        .param("location", "Tokyo")
                        .param("email", "hello@eneisyou.me"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }
}
