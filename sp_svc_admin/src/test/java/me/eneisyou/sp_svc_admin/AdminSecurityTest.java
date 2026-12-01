package me.eneisyou.sp_svc_admin;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin.client.VisitorAdminClient;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【L1 文件定位】Spring Security 7 鉴权 + Thymeleaf SSR + Spring 7 原生 {@code @Retryable} 全链路测试
 * <p>
 * - 验证要点：
 *   1) 未登录 302 跳登录页、匿名访问登录页 200；
 *   2) {@code @WithMockUser} 验证 RBAC 角色隔离（USER -> 403，ADMIN -> 200 渲染完整 HTML）；
 *   3) {@code .with(csrf())} 验证 CSRF 令牌校验与 PRG 302 重定向；
 *   4) 验证 {@code AdminGatewayService} 上的 Spring 7 原生 {@code @Retryable} 在首次瞬时异常后自动重试成功！
 */
// 【注解】@SpringBootTest：加载完整 Spring Boot 应用上下文（含真实 Spring Security 7 过滤链、Thymeleaf 模板引擎与 Spring 7 @Retryable 代理）
@SpringBootTest
class AdminSecurityTest {

    // 【注解】@Autowired：注入完整的 WebApplicationContext，供下方 MockMvcBuilders 装配真实 Servlet + Security 过滤器链
    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    // 【注解】@MockitoBean：Spring Framework 6.2+ / Boot 4 现代测试替身注解（取代已移除的 @MockBean），替换简历服务 @HttpExchange 客户端为可控 Mock
    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    // 【注解】@MockitoBean：替换访客服务 @HttpExchange 客户端为可控 Mock，实现零外部微服务端到端 SSR 与安全断言
    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    // 【注解】@BeforeEach：在每个测试方法前重建挂载了 springSecurity() 过滤链的 MockMvc 实例
    @BeforeEach
    void setUp() {
        // 【原理】使用 apply(springSecurity()) 将真实 Spring Security 7 过滤链挂载到 MockMvc 中
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // 【注解】@Test：JUnit 5 测试方法，验证匿名请求受保护路径 /admin 会被 Security 链 302 重定向到登录页
    @Test
    // 【注解】@DisplayName：标注未认证重定向验收测试名称
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test：验证白名单 /admin/login 允许匿名访问并正确经 Thymeleaf 渲染 login.html
    @Test
    // 【注解】@DisplayName：标注匿名访问登录页测试名称
    @DisplayName("登录页面应允许匿名访问并渲染自定义 Thymeleaf 视图")
    void shouldAllowAnonymousLoginPage() throws Exception {
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")));
    }

    // 【注解】@Test：验证拥有 ADMIN 角色时完整渲染母版继承的控制台总览 HTML
    @Test
    // 【注解】@WithMockUser：Spring Security Test 注解，在测试线程 SecurityContextHolder 中直接注入已认证模拟用户（roles="ADMIN" 自动补前缀 ROLE_ADMIN）
    //   - [便利] 省去每次测试先发登录表单拿 Session Cookie 的样板代码，精准隔离 RBAC 鉴权验证。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：标注 ADMIN 角色渲染控制台测试名称
    @DisplayName("拥有 ADMIN 角色应可访问控制台并渲染 layout 继承的 Thymeleaf 模板")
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
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")));
    }

    // 【注解】@Test：验证 RBAC 鉴权边界（已登录但仅为 USER 角色应返回 403 Forbidden 而非 302 登录跳转）
    @Test
    // 【注解】@WithMockUser：注入普通 USER 角色身份用于负向越权拦截断言
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName：标注非 ADMIN 角色 403 拦截测试名称
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden（已认证但权限不足）")
    void shouldForbidNonAdminUser() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // 【注解】@Test：验证带合法 CSRF 令牌提交项目表单后走 PRG 302 重定向到项目列表
    @Test
    // 【注解】@WithMockUser：注入 ADMIN 角色以通过 /admin/projects POST 鉴权
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：标注 CSRF 校验与 PRG 重定向测试名称
    @DisplayName("携带 CSRF 提交合法项目表单应按 PRG 模式重定向至项目列表")
    void shouldCreateProjectWithCsrfAndRedirect() throws Exception {
        when(resumeAdminClient.createProject(any())).thenReturn(ApiResponse.ok(
                new ProjectDto(1L, "admin-test-proj", "管理端测试项目", null, "全栈",
                        "摘要", null, null, List.of("Java 25"), null, null, false, 10)
        ));

        mockMvc.perform(post("/admin/projects")
                        // 【关键】Spring Security 7 开启 CSRF 后，任何 POST 请求若漏传 csrf() 都会被拦回 403
                        .with(csrf())
                        .param("slug", "admin-test-proj")
                        .param("title", "管理端测试项目")
                        .param("category", "全栈")
                        .param("summary", "通过 SSR 后台创建")
                        .param("techStackText", "Java 25, Spring Boot 4"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));
    }

    // 【注解】@Test：端到端实证 Spring Framework 7 原生 @Retryable 代理在下游首调瞬断后自动重试并成功渲染页面
    @Test
    // 【注解】@WithMockUser：注入 ADMIN 角色以访问 /admin/projects
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName：标注 Spring 7 原生 @Retryable 恢复测试名称
    @DisplayName("Spring 7 原生 @Retryable：下游首次网络抖动后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        ProjectDto sample = new ProjectDto(
                1L, "retry-demo", "重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7"), null, null, true, 1
        );
        // 模拟第 1 次调用瞬断抛异常、第 2 次重试立即成功
        when(resumeAdminClient.listProjects())
                .thenThrow(new RuntimeException("Transient network blip"))
                .thenReturn(ApiResponse.ok(List.of(sample)));

        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("重试恢复验证项目")));

        // 断言底层客户端确实被调用了 2 次（1 次首次 + 1 次重试）
        verify(resumeAdminClient, times(2)).listProjects();
    }
}
