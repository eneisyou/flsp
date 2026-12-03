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
 * 【L1 文件定位】{@code sp_svc_admin_vendor} 全链路安全、HTMX 局部碎片与 Spring 7 {@code @Retryable} 集成测试
 * <p>
 * - 职责：在零外部下游微服务的隔离环境下，通过 {@link MockMvc} + 真实 Spring Security 7 过滤链 + 真实 Thymeleaf 引擎，
 *   端到端验证以下六大核心能力：
 *   1) 未认证请求 302 跳转至 {@code /admin/login}，且登录页与本地 Vendor 静态资产匿名可访问；
 *   2) RBAC 角色权限边界（{@code USER} 返回 403，{@code ADMIN} 正常渲染按业务域拆分的仪表盘模板）；
 *   3) Cookie/Session CSRF 防线（缺失令牌返回 403，携带 {@code .with(csrf())} 正常提交并走 PRG 重定向）；
 *   4) HTMX 超媒体局部替换（携带 {@code HX-Request: true} 审核留言时仅返回单行 {@code <tr>} 碎片而不含 {@code <html>} 外壳）；
 *   5) HTMX 无刷新删除（携带 {@code HX-Request: true} 删除留言返回 {@code 200 OK} 空响应体）；
 *   6) Spring Framework 7 原生 {@code @Retryable} 在下游首次瞬时故障后自动重试恢复。
 */
// 【注解】@SpringBootTest：启动完整 Spring Boot 4.2 应用上下文，加载真实安全过滤链、Thymeleaf 业务域模板引擎与 @Retryable 代理。
@SpringBootTest
class AdminVendorSecurityTest {

    // 【注解】@Autowired：注入完整的 WebApplicationContext，供 MockMvcBuilders 装配真实的 Servlet 与 Spring Security 过滤器链。
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // 【注解】@MockitoBean：Spring Boot 4 现代测试替身注解，将下游简历服务声明式客户端替换为可控 Mock Bean。
    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    // 【注解】@MockitoBean：将下游访客服务声明式客户端替换为可控 Mock Bean，支持离线断言审核与删除逻辑。
    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    // 【注解】@BeforeEach：在每个测试用例执行前构建已挂载 springSecurity() 过滤链的 MockMvc 实例。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // 【注解】@Test：标记 JUnit 5 测试方法，验证未登录访问控制台主页时被安全链重定向到登录页。
    @Test
    // 【注解】@DisplayName：在测试报告和 IDE 测试树里显示清晰的中文用例名称，说明这条测试专门检查未登录访问管理页会被拦下并跳去登录页。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test：验证登录页匿名可达并正确引用本地编译后的 Tailwind v4 静态样式表。
    @Test
    // 【注解】@DisplayName：给 JUnit 测试报告展示易懂的中文标题，说明本用例验证登录页以及本地 Tailwind/HTMX/Alpine 静态文件都放行给未登录用户。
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

    // 【注解】@Test：验证拥有 ADMIN 角色时可以访问总览页并组合渲染 common/layout + dashboard 各业务域碎片。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中注入 ROLE_ADMIN 模拟管理员身份，省去手工模拟登录表单的样板步骤。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告中说明本用例验证管理员登录后可以打开控制台首页，并正常拼装渲染公共母版与仪表盘业务域模板碎片。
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

    // 【注解】@Test：验证已认证但角色为 USER 的越权请求会被拦截返回 403 Forbidden。
    @Test
    // 【注解】@WithMockUser：向本次测试请求的安全上下文中模拟塞入普通 USER 角色身份，用来做“已登录但权限不足”的越权反向测试。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName：在测试报告中标明本用例专门验证普通 USER 角色尝试越权打开管理员首页时会被安全规则拦截并返回 403。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // 【注解】@Test：同时验证 CSRF 令牌防线（漏传 403）与合法 CSRF 提交后的 PRG 重定向（302）。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中模拟管理员 ADMIN 身份，让本次 POST /admin/projects 请求通过角色检查进而测试 CSRF 校验。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告里直观说明本用例同时验证漏传 CSRF 令牌被拒绝，以及带上合法令牌提交表单后按 PRG 模式重定向回列表页。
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

    // 【注解】@Test：核心验证 HTMX 请求头 HX-Request: true 命中局部碎片路由，仅返回单行 <tr> 而不含整页 <html> 外壳。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中模拟已登录的 ADMIN 管理员角色，这样 MockMvc 才能合法调用受保护的访客留言审核接口。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：给测试树提供清晰中文描述，表明本用例专门验证 HTMX 审核留言后后端只返回单行 HTML 碎片而不带整页外壳。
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

    // 【注解】@Test：验证 HTMX 局部删除留言返回 200 OK 空响应体，以便前端 hx-swap="outerHTML" 直接移除表格行。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中模拟已登录的 ADMIN 管理员身份，使本次请求能通过权限拦截执行访客留言删除测试。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：在测试报告中说明本用例验证 HTMX 发出删除留言请求后，后端返回 200 状态码和空响应体以便前端原地删掉对应表格行。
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

    // 【注解】@Test：端到端验证 Spring Framework 7 原生 @Retryable 在下游首调瞬断后自动重试并成功渲染项目行碎片。
    @Test
    // 【注解】@WithMockUser：在测试安全上下文中模拟已登录的 ADMIN 管理员身份，让 MockMvc 能够合法请求受保护的 /admin/projects 列表页面。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：给测试报告提供易读中文说明，明确指出本用例在验证 Spring 7 原生 @Retryable 遇到下游首次异常后会自动重试并恢复页面渲染。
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
