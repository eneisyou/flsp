package me.eneisyou.sp_svc_admin_vendor;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vendor.client.VisitorAdminClient;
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
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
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

/**
 * 【文件定位】{@code sp_svc_admin_vendor} 安全防线、HTMX 局部碎片与 Spring 7 {@code @Retryable} 端到端集成测试
 * <p>
 * - 所属层级：自动化集成测试层（src/test/java）。
 * - 【作用与原理】
 *   在不启动外部下游微服务的隔离测试环境中，组合使用 {@link MockMvc}、真实 {@code AdminSecurityConfig} 过滤链、
 *   真实 Thymeleaf 模板引擎和真实 {@code AdminResilienceConfig} 重试代理，覆盖验证六项关键能力：
 *   1. 未登录请求被 302 跳转至 {@code /admin/login}，且登录页和本地静态文件匿名可访问；
 *   2. 角色权限边界：{@code USER} 角色访问管理页返回 403，{@code ADMIN} 角色能完整渲染公共母版与仪表盘模板；
 *   3. CSRF 防护：漏传 CSRF 令牌返回 403，通过 {@code .with(csrf())} 携带合法令牌后正常提交并走 PRG 重定向；
 *   4. HTMX 单行局部替换：携带 {@code HX-Request: true} 审核留言时只返回单个 {@code <tr>} 碎片，不包含 {@code <html>} 或 {@code <!DOCTYPE}；
 *   5. HTMX 局部删除：携带 {@code HX-Request: true} 删除留言返回 {@code 200 OK} 空响应体；
 *   6. Spring Framework 7 原生 {@code @Retryable}：下游首次抛异常后自动重试并成功渲染页面。
 * - 【依赖来源】
 *   本类通过 {@code @MockitoBean} 把 {@code AdminHttpClientConfig} 创建的真实 {@link ResumeAdminClient} 与
 *   {@link VisitorAdminClient} 代理替换为可控 Mockito 替身，使所有断言可以离线稳定运行。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整应用上下文，加载真实安全过滤链、Thymeleaf 模板引擎和 @Retryable 代理。
@SpringBootTest
class AdminVendorSecurityTest {

    // =========================================================================
    // 【分区】一、测试上下文、MockMvc 与下游 HTTP 客户端替身装配
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：注入完整的 WebApplicationContext，供 MockMvcBuilders 装配真实的 Servlet 与安全过滤链。
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // 【注解】@MockitoBean（来自 Spring Framework Test）：在测试容器中用 Mockito 替身替换真实的 ResumeAdminClient 动态代理 Bean。
    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    // 【注解】@MockitoBean（来自 Spring Framework Test）：用 Mockito 替身替换真实的 VisitorAdminClient 动态代理 Bean，便于模拟审核与删除结果。
    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    // 【注解】@BeforeEach（来自 JUnit 5）：在每个测试方法运行前重新构建挂载了 springSecurity() 过滤链的 MockMvc 实例。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // =========================================================================
    // 【分区】二、登录重定向、匿名静态资源与角色权限边界验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：声明单元测试方法，验证未登录访问控制台首页时会被拦下并跳转到登录页。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：为测试报告提供清晰的中文用例说明。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证登录页与所有本地静态 CSS/JS 文件都在匿名白名单中，未登录状态下也能正常返回 200。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证登录页面和本地静态资源文件允许匿名访问。
    @DisplayName("登录页面及本地 Vendor 静态资产（Tailwind/HTMX/Alpine）应允许匿名访问")
    void shouldAllowAnonymousLoginPageAndVendorAssets() throws Exception {
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")))
                .andExpect(content().string(containsString("/css/vendor/tailwind.css")));

        mockMvc.perform(get("/css/vendor/tailwind.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/admin-custom.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/vendor/htmx.min.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/vendor/alpine.min.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/admin-htmx-csrf.js")).andExpect(status().isOk());
    }

    // 【注解】@Test（来自 JUnit 5）：验证持有 ADMIN 角色的管理员能打开控制台首页，并正常组合渲染公共母版与仪表盘模板碎片。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：在测试安全上下文中模拟已登录的 ADMIN 管理员身份，免去手工走登录表单流程。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 ADMIN 角色可正常访问并渲染仪表盘页面。
    @DisplayName("拥有 ADMIN 角色应可访问控制台并组合渲染 common 与 dashboard 业务域模板")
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
                .andExpect(content().string(containsString("个人档案快捷编辑")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    // 【注解】@Test（来自 JUnit 5）：验证已登录但只有普通 USER 角色的用户访问管理页会被拒绝并返回 403 Forbidden。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟已登录但仅持有普通 USER 角色的访客身份，验证角色权限隔离。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证普通 USER 角色越权访问后台时返回 403。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 【分区】三、CSRF 令牌防线与新建项目 PRG 重定向验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 POST 写接口在漏传 CSRF 令牌时返回 403，携带合法令牌提交后返回 302 重定向到项目列表页。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份，使请求通过角色校验进而精准测试 CSRF 校验与业务保存。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例同时验证 CSRF 拦截和合法提交后的 PRG 重定向。
    @DisplayName("缺失 CSRF 应返回 403；携带合法 CSRF 提交项目表单应按 PRG 重定向至项目列表")
    void shouldEnforceCsrfAndCreateProjectWithPrgRedirect() throws Exception {
        mockMvc.perform(post("/admin/projects")
                        .param("slug", "no-csrf-proj")
                        .param("title", "无令牌测试"))
                .andExpect(status().isForbidden());

        when(resumeAdminClient.createProject(any())).thenReturn(ApiResponse.ok(
                new ProjectDto(1L, "vendor-test-proj", "现代后台测试项目", null, "全栈",
                        "摘要", null, null, List.of("Java 25", "HTMX"), null, null, false, 10)
        ));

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
    // 【分区】四、HTMX 局部碎片替换与局部删除响应验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证携带 HX-Request: true 审核留言时，后端仅渲染单行 visitor-row 碎片且不包含完整 HTML 文档结构。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟已登录的 ADMIN 管理员身份以调用受保护的审核接口。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 HTMX 审核留言只返回单行表格碎片。
    @DisplayName("HTMX 审核留言（HX-Request: true）应直接返回单行 visitor-row 碎片且不含 <html> 外壳")
    void shouldReturnSingleRowFragmentForHtmxApproveRequest() throws Exception {
        VisitorMessageDto approved = new VisitorMessageDto(
                1L, "张架构", "CloudCorp", "Staff Engineer", "arch@cloudcorp.dev",
                "INTERVIEW_INVITE", "非常欣赏这套全栈架构，期待进一步沟通！", true, Instant.now()
        );
        when(visitorAdminClient.approveMessage(1L)).thenReturn(ApiResponse.ok(approved));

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

    // 【注解】@Test（来自 JUnit 5）：验证携带 HX-Request: true 删除留言时返回 200 OK 空响应体，方便前端 hx-swap="outerHTML" 直接移除表格行。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份以调用受保护的留言删除接口。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 HTMX 删除留言返回 200 空响应体。
    @DisplayName("HTMX 删除留言（HX-Request: true）应返回 200 OK 空响应体以便移除目标行")
    void shouldReturnEmptyOkForHtmxDeleteRequest() throws Exception {
        when(visitorAdminClient.deleteMessage(1L)).thenReturn(ApiResponse.ok(null));

        mockMvc.perform(post("/admin/visitors/1/delete")
                        .with(csrf())
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(visitorAdminClient, times(1)).deleteMessage(1L);
    }

    // =========================================================================
    // 【分区】五、Spring Framework 7 原生 @Retryable 自动重试恢复验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：模拟下游首次查询抛出瞬时异常、第二次返回正常数据，验证 AdminGatewayService 的 @Retryable 自动重试并渲染成功。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：模拟 ADMIN 管理员身份，使 MockMvc 能正常请求受保护的 /admin/projects 页面。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 Spring 7 原生 @Retryable 遇瞬时异常后的自动重试恢复能力。
    @DisplayName("Spring 7 原生 @Retryable：下游首次抖动异常后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        ProjectDto sample = new ProjectDto(
                1L, "retry-vendor-demo", "Vendor 重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7", "Tailwind v4"), null, null, true, 1
        );
        when(resumeAdminClient.listProjects())
                .thenThrow(new RuntimeException("Transient network blip"))
                .thenReturn(ApiResponse.ok(List.of(sample)));

        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vendor 重试恢复验证项目")))
                .andExpect(content().string(containsString("id=\"project-row-1\"")));

        verify(resumeAdminClient, times(2)).listProjects();
    }
}
