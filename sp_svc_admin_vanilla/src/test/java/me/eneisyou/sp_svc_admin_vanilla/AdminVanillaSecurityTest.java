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
 * 【L1 文件定位】{@code sp_svc_admin_vanilla} 全链路安全、静态资源可达性与 Spring 7 {@code @Retryable} 集成测试
 * <p>
 * - 职责：在零外部下游微服务的隔离环境下，通过真实 Spring Security 7 过滤链与 Thymeleaf 业务域模板引擎验证：
 *   1) 未认证 302 重定向与登录页匿名渲染；
 *   2) 纯原生模块化 CSS（{@code base.css / layout.css / components.css}）与原生 ES JS
 *      （{@code admin-csrf.js / confirm-dialog.js / visitor-actions.js}）全部匿名返回 {@code 200 OK}；
 *   3) RBAC 角色隔离（{@code USER -> 403}，{@code ADMIN -> 200} 完整渲染业务域模板组合）；
 *   4) CSRF 防线（漏传令牌 403、合法令牌提交走 PRG 302）；
 *   5) 原生 {@code fetch()} 渐进增强审核分支（携带 {@code X-Requested-With: fetch} + CSRF 返回 200 JSON）；
 *   6) Spring Framework 7 原生 {@code @Retryable} 在下游首次瞬时故障后自动重试恢复。
 */
// 【注解】@SpringBootTest：加载完整 Spring Boot 4.2 应用上下文，覆盖安全过滤链、Thymeleaf 模板渲染、静态资源映射与 @Retryable 代理。
@SpringBootTest
class AdminVanillaSecurityTest {

    // 【注解】@Autowired：注入 WebApplicationContext，供下方 MockMvcBuilders 装配真实的 Servlet 与安全过滤链。
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // 【注解】@MockitoBean：Spring Boot 4 测试替身注解，将下游简历服务 @HttpExchange 客户端替换为可控 Mock。
    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    // 【注解】@MockitoBean：将下游访客服务 @HttpExchange 客户端替换为可控 Mock。
    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    // 【注解】@BeforeEach：每个测试方法前构建挂载了真实 springSecurity() 过滤链的 MockMvc。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // 【注解】@Test：告诉 JUnit 5 测试引擎运行这条安全校验用例，用来验证未登录用户访问受保护的管理首页时会被拦截并 302 重定向到自定义登录页。
    @Test
    // 【注解】@DisplayName：在测试报告和 IDE 测试树中显示通俗中文标题，说明本用例验证未登录访问 /admin 会被安全过滤链自动跳去登录页。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test：验证自定义登录页及全部纯原生 CSS/JS 静态资源均在安全白名单中匿名返回 200 OK。
    @Test
    // 【注解】@DisplayName：为测试报告提供清晰的中文说明，表明本用例专门核对登录页以及 6 个纯原生静态 CSS/JS 文件都允许未登录访问。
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

    // 【注解】@Test：验证 ADMIN 角色可正常访问控制台总览，并渲染 common/layout、dashboard/stat-card 与 dashboard/profile-form。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中模拟已登录的 ROLE_ADMIN 管理员身份，省去先发一遍表单登录请求的测试样板代码。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告中清楚说明本用例验证管理员角色可以正常访问控制台并渲染纯原生业务域 Thymeleaf 模板组合。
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

    // 【注解】@Test：验证仅持有普通 USER 角色时访问管理页面被拒绝并返回 403 Forbidden。
    @Test
    // 【注解】@WithMockUser：向本次测试请求的安全上下文中模拟塞入普通 USER 角色身份，用来验证已登录但权限不够时的越权拦截。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName：在测试树里显示清楚的中文说明，表明这条用例是在验证普通 USER 角色越权访问后台首页会被返回 403 拒绝。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // 【注解】@Test：验证 CSRF 保护生效（漏传 403）且合法 CSRF 表单提交按 PRG 重定向至项目列表。
    @Test
    // 【注解】@WithMockUser：向本次测试的安全上下文中模拟塞入 ADMIN 管理员身份，让 POST /admin/projects 通过角色权限检查以便专心验证 CSRF。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告里直观说明本用例同时验证漏传 CSRF 令牌被拒绝，以及带上合法令牌提交表单后按 PRG 模式重定向回列表页。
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

    // 【注解】@Test：验证原生 ES JS 携带 X-Requested-With: fetch 与 CSRF 令牌审核留言时返回 200 JSON 响应。
    @Test
    // 【注解】@WithMockUser：向本次测试的安全上下文中模拟塞入 ADMIN 管理员身份，以便正常调用受权限保护的访客留言审核端点。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告中说明本用例验证浏览器原生 fetch() 带上 CSRF 令牌和特征头发起审核后，后端返回 200 JSON 并标记已通过。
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

    // 【注解】@Test：验证 Spring Framework 7 原生 @Retryable 在下游首调瞬断后自动重试并成功渲染项目列表页。
    @Test
    // 【注解】@WithMockUser：向本次测试的安全上下文中模拟塞入 ADMIN 管理员身份，使 MockMvc 能够合法请求受保护的 /admin/projects 列表页。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试树里用通俗中文标明本用例专门验证 Spring 7 原生 @Retryable 遇到下游首次网络抖动后会自动重试并恢复渲染。
    @DisplayName("Spring 7 原生 @Retryable：下游首次网络抖动后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        ProjectDto sample = new ProjectDto(
                1L, "retry-vanilla-demo", "Vanilla 重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7", "Vanilla JS"), null, null, true, 1
        );
        when(resumeAdminClient.listProjects())
                .thenThrow(new RuntimeException("Transient network blip"))
                .thenReturn(ApiResponse.ok(List.of(sample)));

        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vanilla 重试恢复验证项目")))
                .andExpect(content().string(containsString("id=\"project-row-1\"")));

        verify(resumeAdminClient, times(2)).listProjects();
    }
}
