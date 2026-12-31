// 声明测试类所属包路径，与 FlspMybatisApplication 同包以便 @SpringBootTest 自动发现主启动类
package me.eneisyou.sp_app_flsp_mybatis;

// 导入 JUnit 5 @BeforeEach，在每条测试用例前重建挂载了真实 Spring Security 双过滤链的 MockMvc
import org.junit.jupiter.api.BeforeEach;
// 导入 JUnit 5 @DisplayName，为测试报告指定清晰的中文用例标题
import org.junit.jupiter.api.DisplayName;
// 导入 JUnit 5 @Test，标记可独立执行的 PUT 总装验收用例
import org.junit.jupiter.api.Test;
// 导入 Spring @Autowired，注入完整 WebApplicationContext 测试上下文
import org.springframework.beans.factory.annotation.Autowired;
// 导入 @SpringBootTest，引导 FlspMybatisApplication 拉起全部 4 个业务域 + 2 个公共底座库
import org.springframework.boot.test.context.SpringBootTest;
// 导入 HttpHeaders 常量，用于构造标准 CORS 预检请求头与校验响应头
import org.springframework.http.HttpHeaders;
// 导入 MediaType 常量，指定 JSON 请求正文类型
import org.springframework.http.MediaType;
// 导入 @WithMockUser，用于在后台 SSR 渲染测试中直接注入已认证的 ROLE_ADMIN 身份
import org.springframework.security.test.context.support.WithMockUser;
// 导入 @ActiveProfiles，激活 vmodel/d_put/resources/application-test.yml 切回 H2 内存库并关闭外部 Redis
import org.springframework.test.context.ActiveProfiles;
// 导入 MockMvc，用于在不绑定真实端口的前提下发起全过滤链模拟 HTTP 请求
import org.springframework.test.web.servlet.MockMvc;
// 导入 MockMvcBuilders，基于 WebApplicationContext 挂载 springSecurity() 过滤器链
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
// 导入 WebApplicationContext，表示当前运行的单体 Spring Web 容器
import org.springframework.web.context.WebApplicationContext;

// 静态导入 Hamcrest 子串与集合包含匹配器
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
// 静态导入 Basic Auth 请求处理器，测试 REST 管理写接口携带合法 ADMIN 凭据放行
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
// 静态导入 springSecurity() 配置器，把 @Order(1) 与 @Order(2) 两条真实安全过滤链全部接入 MockMvc
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
// 静态导入 MockMvc HTTP 请求方法构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// 静态导入 MockMvc 响应内容、响应头、JSONPath、重定向与状态码断言器
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】MyBatis 路线模块化单体零容器总装与双安全链验证测试（{@code sp_app_flsp_mybatis/vmodel/d_put/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithWiringTest.java}）
 *
 * - 所属层级：PUT 阶段 0 Docker 快速验证层（由 {@code .github/workflows/put.yml} 执行 {@code ./mvnw -pl sp_app_flsp_mybatis test}）。
 * - 【作用与原理】
 *   在不启动 PostgreSQL / Redis 容器的前提下（借助 {@code vmodel/d_put/resources/application-test.yml} 的 H2 PostgreSQL
 *   兼容内存库与本地简单缓存），完整拉起 {@link FlspMybatisApplication}，端到端验证 5 大总装契约：
 *   1. 4 个业务域库（{@code sp_svc_resume_mybatis}、{@code sp_svc_visitor_mybatis}、{@code sp_svc_twin_vt}、{@code sp_svc_admin_vendor}）
 *      在单进程内无 Bean 名称冲突、无路由冲突，且 {@code TwinChatService} 能同进程直调 {@code ResumeModuleApi}；
 *   2. {@code me.eneisyou.sit-build} 注入的 Actuator {@code /actuator/health} 与 Springdoc OpenAPI {@code /v3/api-docs} 匿名放行；
 *   3. {@code sp_lib_config/.../autoconfigure/MonolithApiSecurityAutoConfiguration.java}（{@code @Order(1)}）与
 *      {@code sp_lib_config/.../autoconfigure/WebCommonAutoConfiguration.java} 联动放行 Flutter Web 的 CORS {@code OPTIONS} 预检；
 *   4. 管理级 REST 写接口拒绝匿名访问（HTTP 401），携带管理员 Basic Auth 凭证（{@code admin} / {@code admin2026}）后放行；
 *   5. {@code sp_svc_admin_vendor/.../config/AdminSecurityConfig.java}（{@code @Order(2)}）拦截未登录 {@code /admin} 跳转 {@code /admin/login}，
 *      已认证 {@code ADMIN} 访问 {@code /admin} 时通过同进程契约完整渲染 Vendor 控制台并生成 {@code _csrf} 隐藏域。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   - 实际效果：启动完整的 FlspMybatisApplication 单体上下文，执行 Liquibase H2 建表并注册全部真实 Bean（不使用 Mockito 替身）。
//   - 等效写法：无法用 @WebMvcTest 切片替代，因为本测试的核心目标正是验证全部 4 个业务模块与 2 条安全链的真实总装无冲突。
//   - 选择原因：在 PUT 阶段以毫秒级离线速度拦截模块装配冲突、MyBatis Mapper 漏扫或安全链顺序错误。
@SpringBootTest
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：
//   - 实际效果：激活 test Profile，让 Spring Boot 在主 application.yml 之上叠加加载 vmodel/d_put/resources/application-test.yml，
//     把数据源切换为 H2 内存库并排除 Redis Spring Session 自动配置。
//   - 等效写法：在 @SpringBootTest(properties = {...}) 中逐条内联写死配置项，或通过命令行传 -Dspring.profiles.active=test。
//   - 选择原因：独立 YAML 文件结构清晰且便于与 application.yml 对照阅读。
@ActiveProfiles("test")
class MybatisMonolithWiringTest {

    // 【注解】@Autowired（来自 Spring Framework）：
    //   - 实际效果：注入启动完成的完整单体 WebApplicationContext，供下方装配挂接双安全链的 MockMvc。
    //   - 等效写法：使用 @AutoConfigureMockMvc 直接注入 MockMvc。
    //   - 选择原因：显式 .apply(springSecurity()) 能明确展示安全过滤器链参与每条断言。
    @Autowired
    private WebApplicationContext context;

    // 挂载了 @Order(1) API 链与 @Order(2) 管理台链的 MockMvc 客户端
    private MockMvc mockMvc;

    // 【注解】@BeforeEach（来自 JUnit 5）：每条用例前重建干净的 MockMvc，确保各用例请求状态互不串扰。
    @BeforeEach
    void setUp() {
        // 装配带真实 Spring Security 7 FilterChainProxy 的 MockMvc
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // 【注解】@Test（来自 JUnit 5）：验证所有公开端点匿名可达且 AI 分身能通过进程内契约调用简历模块。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：描述本用例验收的公开 API、探活、OpenAPI 与进程内跨模块调用。
    @DisplayName("MyBatis 单体公开端点应匿名放行：健康探针、OpenAPI 文档、简历聚合包与 AI 进程内调用")
    void shouldServePublicApisAndInProcessTwinCalls() throws Exception {
        // 1. 验证 Actuator 存活探针返回 200 且 status=UP（由 @Order(1) 安全链放行）
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // 2. 验证 me.eneisyou.sit-build 注入的 Springdoc OpenAPI 能正常扫描出单体全部公开 REST 接口定义
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/v1/resume/bundle")));

        // 3. 验证 sp_svc_resume_mybatis 通过 MyBatis 4.0.1 从 H2（Liquibase 种子数据）正常查出完整简历包
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").isNotEmpty())
                .andExpect(jsonPath("$.data.projects").isArray());

        // 4. 验证 sp_svc_visitor_mybatis 公开已审核留言接口匿名返回 200
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 5. 验证 sp_svc_twin_vt 收到提问后在同进程内直调 ResumeModuleApi#getBundle()，并在 tools_used 中记录该工具名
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

    // 【注解】@Test（来自 JUnit 5）：验证浏览器跨域预检请求由安全链与全局 CORS 策略协同放行。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标明本用例验收 Flutter Web 本地开发域名的 CORS 预检握手。
    @DisplayName("CORS 跨域预检（OPTIONS /api/v1/resume/bundle）应由共享安全链与 WebCommonAutoConfiguration 联动放行")
    void shouldAllowCorsPreflightForFlutterWebOrigins() throws Exception {
        // 模拟 Flutter Web 浏览器从 http://localhost:5173 发起 OPTIONS 预检，断言返回允许来源、凭证与方法头
        mockMvc.perform(options("/api/v1/resume/bundle")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("GET")));
    }

    // 【注解】@Test（来自 JUnit 5）：验证 @Order(1) 安全链对管理级 REST 接口执行未认证拒绝对（401）和 Basic Auth 放行。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例校验管理级 REST 端点的认证防线。
    @DisplayName("管理级 REST 接口应拒绝匿名访问（401），持 ADMIN Basic 凭证可访问")
    void shouldProtectAdminRestEndpointsWithRoleAdmin() throws Exception {
        // 1. 匿名删除作品集项目必须被拦截并返回 401 Unauthorized
        mockMvc.perform(delete("/api/v1/resume/projects/999"))
                .andExpect(status().isUnauthorized());

        // 2. 匿名拉取含未审核记录的全量留言接口必须被拦截并返回 401 Unauthorized
        mockMvc.perform(get("/api/v1/visitor/messages/all"))
                .andExpect(status().isUnauthorized());

        // 3. 携带 AdminSecurityConfig 中注册的 ADMIN Basic Auth 凭证后允许访问并返回 200
        mockMvc.perform(get("/api/v1/visitor/messages/all")
                        .with(httpBasic("admin", "admin2026")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：验证 @Order(2) Vendor 管理台安全链的未认证重定向与登录页放行。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标明本用例验证管理台表单登录安全入口。
    @DisplayName("Vendor 管理台安全链：未登录 302 跳转登录页，登录页正常渲染")
    void shouldEnforceAdminFormSecurity() throws Exception {
        // 1. 未登录访问 /admin 被 @Order(2) 安全链 302 重定向到 /admin/login
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));

        // 2. 登录页处于白名单中，匿名 GET 返回 200 并渲染出 Vendor 登录卡片
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")));
    }

    // 【注解】@Test（来自 JUnit 5）：验证已认证 ADMIN 访问总览页时能串联真实 MyBatis 业务模块并输出 CSRF 字段。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ROLE_ADMIN 管理员上下文测试完整首页渲染。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验收 Vendor 管理台直调真实 MyBatis 模块并渲染 CSRF 令牌。
    @DisplayName("已认证 ADMIN 访问 /admin 应通过进程内契约渲染 Vendor 后台并输出 CSRF 隐藏令牌")
    void shouldRenderVendorDashboardWithLiveModules() throws Exception {
        // 访问 /admin，触发 AdminDashboardController 真实查询 H2 中的 MyBatis 简历与访客表并渲染 Thymeleaf 视图
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }
}
