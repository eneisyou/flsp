package me.eneisyou.sp_app_flsp_mybatis;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/// 【文件定位】MyBatis 路线模块化单体零容器总装与双安全链验证测试（sp_app_flsp_mybatis/src/test/.../MybatisMonolithWiringTest.java）
///
/// - 所属层级：PUT 阶段零 Docker 快速验证层（由 `put.yaml` 执行）。
/// - 【作用与原理】
///   验证 `sp_svc_resume_mybatis`、`sp_svc_visitor_mybatis`、`sp_svc_twin_vt` 与 `sp_svc_admin_vendor`
///   在单进程内无冲突总装，同时校验 `MonolithApiSecurityAutoConfiguration`（`@Order(1)`）与 `AdminSecurityConfig`（`@Order(2)`）
///   双安全过滤链、CORS 预检、Swagger OpenAPI 端点以及进程内跨模块直调契约。
@SpringBootTest
@ActiveProfiles("test")
class MybatisMonolithWiringTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("MyBatis 单体公开端点应匿名放行：健康探针、OpenAPI 文档、简历聚合包与 AI 进程内调用")
    void shouldServePublicApisAndInProcessTwinCalls() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // 验证 `me.eneisyou.sit-build` 统一注入的 Springdoc OpenAPI 文档正常扫描 6 个业务控制器注解
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/v1/resume/bundle")));

        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").isNotEmpty())
                .andExpect(jsonPath("$.data.projects").isArray());

        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        mockMvc.perform(post("/api/v1/twin/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "session_id": "mybatis-wiring-test",
                                  "question": "请介绍一下你的全栈技术栈与代表项目"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.tools_used", hasItem("resume_module_api.get_bundle")));
    }

    @Test
    @DisplayName("CORS 跨域预检（OPTIONS /api/v1/resume/bundle）应由共享安全链与 WebCommonAutoConfiguration 联动放行")
    void shouldAllowCorsPreflightForFlutterWebOrigins() throws Exception {
        mockMvc.perform(options("/api/v1/resume/bundle")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("GET")));
    }

    @Test
    @DisplayName("管理级 REST 接口应拒绝匿名访问（401），持 ADMIN Basic 凭证可访问")
    void shouldProtectAdminRestEndpointsWithRoleAdmin() throws Exception {
        mockMvc.perform(delete("/api/v1/resume/projects/999"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/visitor/messages/all"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/visitor/messages/all")
                        .with(httpBasic("admin", "admin2026")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    @DisplayName("Vendor 管理台安全链：未登录 302 跳转登录页，登录页正常渲染")
    void shouldEnforceAdminFormSecurity() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));

        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("已认证 ADMIN 访问 /admin 应通过进程内契约渲染 Vendor 后台并输出 CSRF 隐藏令牌")
    void shouldRenderVendorDashboardWithLiveModules() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }
}
