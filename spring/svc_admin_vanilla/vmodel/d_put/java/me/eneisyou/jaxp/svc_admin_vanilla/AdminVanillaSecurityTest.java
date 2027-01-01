// 声明当前测试类所属的 Java 包路径，位于 svc_admin_vanilla 测试源码集根目录
package me.eneisyou.jaxp.svc_admin_vanilla;

// 导入简历模块同进程直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 导入访客模块同进程直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 导入个人档案 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 导入作品集项目 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 导入简历整包聚合 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入访客留言 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入本模块表单 DTO，用于在测试中预置 FlashAttribute 验证不重复覆盖已有表单数据的分支
import me.eneisyou.jaxp.svc_admin_vanilla.dto.ProfileForm;
import me.eneisyou.jaxp.svc_admin_vanilla.dto.ProjectForm;
// 导入 JUnit 5 @BeforeEach，在每条用例执行前重新构造挂载了 Spring Security 过滤链的 MockMvc
import org.junit.jupiter.api.BeforeEach;
// 导入 JUnit 5 @DisplayName，为测试报告指定可读的中文用例描述
import org.junit.jupiter.api.DisplayName;
// 导入 JUnit 5 @Test，标记独立可执行的单元测试用例
import org.junit.jupiter.api.Test;
// 导入 Spring @Autowired，将测试应用上下文 WebApplicationContext 注入字段
import org.springframework.beans.factory.annotation.Autowired;
// 导入 @SpringBootTest，引导 AdminVanillaTestApplication 拉起模块内完整测试上下文
import org.springframework.boot.test.context.SpringBootTest;
// 导入 @WithMockUser，在测试线程的 SecurityContext 中直接注入指定用户名与角色的已认证身份
import org.springframework.security.test.context.support.WithMockUser;
// 导入 Spring Framework 7 / Spring Boot 4 标准 @MockitoBean，用 Mockito 替身注册跨模块契约 Bean
import org.springframework.test.context.bean.override.mockito.MockitoBean;
// 导入 MockMvc，用于在不启动真实网络端口的情况下向 Spring MVC + Security 过滤器链派发模拟 HTTP 请求
import org.springframework.test.web.servlet.MockMvc;
// 导入 MockMvcBuilders，基于 WebApplicationContext 手动装配带 springSecurity() 过滤器的 MockMvc
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
// 导入 WebApplicationContext，表示当前运行的 Spring Web 测试上下文
import org.springframework.web.context.WebApplicationContext;

// 导入 Instant，用于构造测试留言的 UTC 创建时间
import java.time.Instant;
// 导入 List，用于构造测试返回的不可变集合
import java.util.List;

// 静态导入 Hamcrest 子串匹配器，用于断言渲染后的 HTML 包含关键文案、资源路径或 DOM 钩子
import static org.hamcrest.Matchers.containsString;
// 静态导入 Mockito 任意参数匹配器，用于桩化 createProject / updateProfile 入参
import static org.mockito.ArgumentMatchers.any;
// 静态导入 Mockito void 方法空执行、覆写返回值与抛出异常打桩工具，避免前文 thenThrow 后再次打桩触发异常
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
// 静态导入 Mockito 调用次数校验器，用于验证 @Retryable 确实触发了第 2 次重试
import static org.mockito.Mockito.times;
// 静态导入 Mockito 交互验证入口
import static org.mockito.Mockito.verify;
// 静态导入 Mockito 返回值与异常打桩入口
import static org.mockito.Mockito.when;
// 静态导入 csrf() 请求后置处理器，用于在 MockMvc POST 请求中附加合法 CSRF 令牌
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
// 静态导入 springSecurity() 配置器，把真实的 FilterChainProxy 安全过滤链挂接到 MockMvc 上
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
// 静态导入 MockMvc GET 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// 静态导入 MockMvc POST 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// 静态导入响应体文本断言工具
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
// 静态导入 JSONPath 断言工具，用于检验原生 fetch() 分支返回的 ApiResponse JSON 字段
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// 静态导入 HTTP 3xx 重定向目标 URL 断言工具
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
// 静态导入 HTTP 状态码断言工具
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】{@code svc_admin_vanilla} 全链路安全、静态资源可达性与 Spring 7 {@code @Retryable} 测试（{@code spring/svc_admin_vanilla/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaSecurityTest.java}）
 *
 * - 所属层级：后端 PUT 自动化测试层（运行于 {@code ./mvnw -pl svc_admin_vanilla test}，零外部 Docker 依赖）。
 * - 【作用与原理】
 *   通过 {@link AdminVanillaTestApplication} 拉起模块完整 Spring 上下文、真实的 {@code AdminSecurityConfig} 安全过滤链、
 *   {@code AdminResilienceConfig} 重试代理以及 Thymeleaf 模板引擎，再用 {@code @MockitoBean} 为跨模块契约接口
 *   {@link ResumeModuleApi} 与 {@link VisitorModuleApi} 注入可控替身，一次性验证 8 条核心能力：
 *   1. 未认证用户访问 {@code /admin} 被 302 重定向至 {@code /admin/login}；
 *   2. 登录页与全部 6 个纯原生静态资源（{@code base.css}/{@code layout.css}/{@code components.css}/{@code admin-csrf.js}/{@code confirm-dialog.js}/{@code visitor-actions.js}）
 *      处于匿名放行白名单并返回 {@code 200 OK}；
 *   3. 角色权限隔离（{@code USER} 返回 403，{@code ADMIN} 返回 200 并渲染母版、{@code jaxp-confirm-dialog} 弹窗与 {@code _csrf} 元数据）；
 *   4. CSRF 防护拦截（缺失令牌返回 403）与合法表单 PRG 302 重定向；
 *   5. 原生 {@code fetch()} 渐进增强审核分支（携带 {@code X-Requested-With: fetch} + CSRF 返回 200 JSON）；
 *   6. Spring Framework 7 原生 {@code @Retryable} 在首次调用抛出瞬时异常后自动重试并成功渲染项目列表；
 *   7. 访客列表页渲染、原生 {@code fetch()} 异步删除（200 JSON）以及无 JS 表单 PRG 回退；
 *   8. 新建项目表单页渲染、双路径项目删除与仪表盘个人档案 PRG 更新。
 * - 【依赖来源】
 *   - {@code context}：由 {@code @SpringBootTest} 引导 {@code AdminVanillaTestApplication} 并读取 {@code vmodel/d_put/resources/application.yml} 创建；
 *   - {@code resumeModuleApi} / {@code visitorModuleApi}：通过 {@code @MockitoBean} 替换生产中的 {@code svc_resume_jpa} / {@code svc_visitor_jpa} 实现；
 *   - {@code mockMvc}：在 [#setUp()] 中显式 {@code .apply(springSecurity())}，确保每条请求都真实穿过 {@code AdminSecurityConfig} 过滤链。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   - 实际效果：启动完整的模块测试上下文（默认 WebEnvironment.MOCK），真实装配全部控制器、安全过滤链、@Retryable 代理、
//     Thymeleaf 引擎和静态资源处理器，同时不占用真实 TCP 端口。
//   - 等效写法：若只测单个控制器可用 @WebMvcTest，但切片测试不会自动加载 AdminGatewayService 与 AdminResilienceConfig 的 @Retryable 代理。
//   - 选择原因：需要在一个测试类里同时端到端验证安全链、模板渲染、静态资源和 @Retryable 代理，@SpringBootTest 最完整可靠。
@SpringBootTest
class AdminVanillaSecurityTest {

    // =========================================================================
    // 【分区】一、测试上下文、MockMvc 与跨模块契约接口替身装配
    // =========================================================================

    // 【注解】@Autowired（来自 Spring Framework）：
    //   - 实际效果：从当前测试容器注入 WebApplicationContext，供下方 setUp() 构建挂载安全过滤链的 MockMvc。
    //   - 等效写法：在测试类上加 @AutoConfigureMockMvc 并直接注入 MockMvc 字段。
    //   - 选择原因：在 setUp() 中显式调用 .apply(springSecurity()) 可以清晰展示安全过滤链如何接入 MockMvc。
    @Autowired
    private WebApplicationContext context;

    // 每次用例前重新装配的 MockMvc 客户端，所有模拟 HTTP 请求均会真实穿过 Spring Security 7 过滤器链
    private MockMvc mockMvc;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：
    //   - 实际效果：在测试容器中为 ResumeModuleApi 注册 Mockito 替身 Bean，并自动在每条 @Test 结束后重置打桩与调用计数。
    //   - 等效写法：替代 Spring Boot 3.4 之前已废弃的 @MockBean。
    //   - 选择原因：遵循 Spring Boot 4 官方测试标准，把管理后台与持久层模块彻底解耦。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：
    //   - 实际效果：在测试容器中为 VisitorModuleApi 注册 Mockito 替身 Bean，并在每条用例间自动复位。
    //   - 等效写法：替代旧版 @MockBean。
    //   - 选择原因：隔离访客模块数据库依赖，使 PUT 测试 0 Docker 秒级完成。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 【注解】@BeforeEach（来自 JUnit 5）：
    //   - 实际效果：在每个 @Test 方法开始前执行一次，重新构造干净的 MockMvc 实例。
    //   - 等效写法：JUnit 4 的 @Before（本项目全面使用 JUnit 5）。
    //   - 选择原因：确保每个用例共享相同且未受污染的 MockMvc + Spring Security 过滤器链配置。
    @BeforeEach
    void setUp() {
        // 基于当前 WebApplicationContext 构建 MockMvc，并挂载真实 Spring Security 7 过滤链（含认证、RBAC、CSRF）
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // =========================================================================
    // 【分区】二、登录重定向、匿名静态资源白名单与 RBAC 角色隔离验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：声明本方法为独立测试用例，由 JUnit Jupiter 引擎发现并执行。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告与 IDE 测试树中展示易读的中文断言说明。
    @DisplayName("未认证访问 /admin 应被 Spring Security 7 重定向至 /admin/login")
    void shouldRedirectUnauthenticatedToLogin() throws Exception {
        // 匿名发起 GET /admin，验证被 AdminSecurityConfig 拦截并返回 302 跳转至 /admin/login
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证登录页模板及全部 6 个纯原生 CSS/JS 静态资源处于匿名白名单中。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例检查登录页和三层 CSS + 三个 JS 文件的匿名 200 可达性。
    @DisplayName("登录页与全部纯原生模块化 CSS / ES JS 静态资源应允许匿名访问并返回 200 OK")
    void shouldAllowAnonymousLoginPageAndVanillaStaticResources() throws Exception {
        // 验证匿名 GET /admin/login 返回 200，且渲染出的 HTML 正确引用了原生样式与 CSRF 脚本
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("后台管理登录")))
                .andExpect(content().string(containsString("/css/base.css")))
                .andExpect(content().string(containsString("/js/admin-csrf.js")));

        // 逐一验证 3 份纯原生样式表与 3 份纯原生交互脚本均允许匿名访问（放行规则配置在 AdminSecurityConfig）
        mockMvc.perform(get("/css/base.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/layout.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/components.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/admin-csrf.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/confirm-dialog.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/visitor-actions.js")).andExpect(status().isOk());
    }

    // 【注解】@Test（来自 JUnit 5）：验证管理员访问总览页可完整组装母版、弹窗与 CSRF 字段。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：
    //   - 实际效果：跳过表单登录流程，直接向当前测试线程的 SecurityContext 写入用户名 "admin" 与权限 ROLE_ADMIN。
    //   - 等效写法：可在 MockMvc 请求上追加 .with(user("admin").roles("ADMIN"))。
    //   - 选择原因：方法级注解声明直观，适用于整条用例均以管理员身份执行的场景。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 ADMIN 角色渲染仪表盘全部核心片段。
    @DisplayName("拥有 ADMIN 角色应可访问控制台并渲染纯原生业务域 Thymeleaf 模板组合")
    void shouldAllowAdminAccessToDashboard() throws Exception {
        // 准备桩数据：个人档案、空列表简历整包与空访客统计
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/jaxp", "assets/models/avatar.glb", true
        );
        when(resumeModuleApi.getBundle()).thenReturn(
                new ResumeBundleDto(profile, List.of(), List.of(), List.of())
        );
        when(visitorModuleApi.listAllMessages()).thenReturn(List.of());
        when(visitorModuleApi.listProjectStats()).thenReturn(List.of());

        // 访问 GET /admin，确认返回 200 且 HTML 同时包含总览标题、导航品牌、原生 <dialog> ID 与 CSRF 元数据/隐藏域
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("模块化单体控制台总览")))
                .andExpect(content().string(containsString("JAXP CONTROL PLANE")))
                .andExpect(content().string(containsString("jaxp-confirm-dialog")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    // 【注解】@Test（来自 JUnit 5）：验证普通 USER 角色访问管理端受 RBAC 拦截返回 403。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入仅持有 ROLE_USER 的非管理员身份测试越权拦截。
    @WithMockUser(username = "guest", roles = "USER")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例校验 hasRole("ADMIN") 权限隔离规则。
    @DisplayName("普通 USER 角色访问 /admin 应返回 403 Forbidden")
    void shouldForbidNonAdminUser() throws Exception {
        // 已认证但缺少 ROLE_ADMIN 权限，断言返回 HTTP 403 Forbidden（而非 302 跳转登录页）
        mockMvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    // =========================================================================
    // 【分区】三、CSRF 防护、PRG 表单提交、原生 fetch() 渐进增强与 Spring 7 @Retryable 验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证漏传 CSRF 令牌被拦截返回 403，补齐令牌提交合法表单后按 PRG 302 重定向。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份聚焦测试 CSRF 校验与创建项目流程。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：标明本用例同时验证 CSRF 防护与 PRG 重定向两条关键安全/交互特性。
    @DisplayName("缺失 CSRF 应拦截返回 403；携带 CSRF 提交合法项目表单应按 PRG 重定向至项目列表")
    void shouldEnforceCsrfAndCreateProjectWithPrgRedirect() throws Exception {
        // 1. 不带 csrf() 发起 POST /admin/projects，验证被 Spring Security 7 默认 CSRF 过滤器拦截返回 403
        mockMvc.perform(post("/admin/projects")
                        .param("slug", "no-csrf-vanilla")
                        .param("title", "无令牌测试"))
                .andExpect(status().isForbidden());

        // 桩化同进程 ResumeModuleApi#createProject 返回创建后的项目快照
        when(resumeModuleApi.createProject(any())).thenReturn(
                new ProjectDto(1L, "vanilla-test-proj", "纯原生后台测试项目", null, "全栈",
                        "摘要", null, null, List.of("Java 25", "Vanilla CSS"), null, null, false, 10)
        );

        // 2. 携带合法 csrf() 与必填字段提交 POST /admin/projects，验证命中 ResumeAdminController#createProject 并 302 跳回 /admin/projects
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

    // 【注解】@Test（来自 JUnit 5）：验证原生 fetch() 异步审核分支携带请求头与 CSRF 时返回 200 JSON。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份以访问访客审核写接口。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 VisitorAdminController#approveMessageFetch 的 JSON 响应契约。
    @DisplayName("原生 fetch() 审核留言（X-Requested-With: fetch + CSRF）应返回 200 JSON 并标记已审核")
    void shouldApproveVisitorViaNativeFetchWithCsrf() throws Exception {
        // 桩化审核通过后的访客留言返回对象
        VisitorMessageDto approved = new VisitorMessageDto(
                2L, "李工程师", "TechStudio", "Backend Lead", "lead@techstudio.dev",
                "GUESTBOOK", "纯原生渐进增强写得很清晰！", true, Instant.now()
        );
        when(visitorModuleApi.approveMessage(2L)).thenReturn(approved);

        // 模拟 static/js/visitor-actions.js 发出携带 CSRF 与 X-Requested-With: fetch 的异步 POST，验证返回标准 ApiResponse JSON
        mockMvc.perform(post("/admin/visitors/2/approve")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.approved").value(true));
    }

    // 【注解】@Test（来自 JUnit 5）：验证 AdminResilienceConfig + AdminGatewayService 上的 Spring 7 原生 @Retryable 真实生效。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份访问受保护的 /admin/projects 页面。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证同进程简历模块首次抛出瞬时异常后自动重试并成功渲染列表页。
    @DisplayName("Spring 7 原生 @Retryable：下游首次网络抖动后应自动重试并成功渲染项目列表")
    void shouldRetryTransientReadFailureViaSpring7Retryable() throws Exception {
        ProjectDto sample = new ProjectDto(
                1L, "retry-vanilla-demo", "Vanilla 重试恢复验证项目", null, "云原生",
                "验证 Spring 7 原生 @Retryable 自动重试", null, null, List.of("Spring 7", "Vanilla JS"), null, null, true, 1
        );
        // 设定 Mockito 连续响应：第 1 次调用抛出瞬时运行时异常，第 2 次重试调用返回正常项目列表
        when(resumeModuleApi.listProjects())
                .thenThrow(new RuntimeException("Transient read blip"))
                .thenReturn(List.of(sample));

        // 发起 GET /admin/projects，断言页面经自动重试后成功返回 200 并包含目标项目行 DOM
        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Vanilla 重试恢复验证项目")))
                .andExpect(content().string(containsString("id=\"project-row-1\"")));

        // 校验契约方法精确被调用了 2 次（1 次首次失败 + 1 次重试成功），证明 @EnableResilientMethods 代理确已生效
        verify(resumeModuleApi, times(2)).listProjects();
    }

    // =========================================================================
    // 【分区】四、访客审核/删除与项目管理表单/档案更新双路径补全验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证访客留言列表渲染、原生 fetch() 异步删除与无 JS 传统表单 PRG 回退。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份覆盖 VisitorAdminController 全部路由。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：标明本用例完整覆盖访客审核页的渲染与双通道写操作。
    @DisplayName("访客管理页应支持列表渲染、原生 fetch() 删除（200 JSON）以及无 JS 表单 PRG 回退")
    void shouldRenderVisitorsAndSupportFetchAndFormFallback() throws Exception {
        // 构造待审核留言并桩化读/审核/删除契约
        VisitorMessageDto pending = new VisitorMessageDto(
                5L, "佐藤架构师", "Tokyo Cloud", "Architect", "sato@example.jp",
                "INTERVIEW", "希望能沟通全栈架构设计。", false, Instant.now()
        );
        when(visitorModuleApi.listAllMessages()).thenReturn(List.of(pending));
        when(visitorModuleApi.approveMessage(5L)).thenReturn(pending);
        doNothing().when(visitorModuleApi).deleteMessage(5L);

        // 验证 GET /admin/visitors 正确渲染留言行及其 id 与 data-testid 定位钩子
        mockMvc.perform(get("/admin/visitors"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("佐藤架构师")))
                .andExpect(content().string(containsString("id=\"visitor-row-5\"")))
                .andExpect(content().string(containsString("data-testid=\"visitor-row\"")));

        // 1. 验证原生 fetch() 异步删除分支（携带 X-Requested-With: fetch + CSRF）返回 200 JSON
        mockMvc.perform(post("/admin/visitors/5/delete")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 2. 验证无 JS 传统表单审核与删除分支（仅携带 CSRF、无 fetch 头）均返回 302 跳转回 /admin/visitors
        mockMvc.perform(post("/admin/visitors/5/approve").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));

        mockMvc.perform(post("/admin/visitors/5/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证新建项目表单页、双路径项目删除及个人档案快捷更新的 PRG 跳转。
    @Test
    // 【注解】@WithMockUser（来自 Spring Security Test）：注入 ADMIN 身份覆盖 ResumeAdminController 其余路由。
    @WithMockUser(username = "admin", roles = "ADMIN")
    // 【注解】@DisplayName（来自 JUnit 5）：标明本用例验证新建表单页、fetch/传统表单双删除路径以及个人档案更新。
    @DisplayName("应支持新建项目表单页、原生 fetch()/表单双路径删除项目及个人档案 PRG 更新")
    void shouldRenderNewProjectFormAndDeleteAndUpdateProfile() throws Exception {
        // 桩化删除项目与更新个人档案的同进程契约调用
        doNothing().when(resumeModuleApi).deleteProject(1L);
        ProfileDto updatedProfile = new ProfileDto(
                1L, "Eneisyou", "Principal Architect", "Full-Stack Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/jaxp", "assets/models/avatar.glb", true
        );
        when(resumeModuleApi.updateProfile(any())).thenReturn(updatedProfile);

        // 1. 验证新建项目空白表单页返回 200 且包含 Playwright 定位属性 data-testid="project-form"
        mockMvc.perform(get("/admin/projects/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-testid=\"project-form\"")));

        // 2. 验证原生 fetch() 删除项目返回 200 JSON（ApiResponse code=200）
        mockMvc.perform(post("/admin/projects/1/delete")
                        .with(csrf())
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));

        // 3. 验证无 JS 普通表单删除项目返回 302 跳转回 /admin/projects
        mockMvc.perform(post("/admin/projects/1/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));

        // 4. 验证仪表盘个人档案快捷保存表单校验通过并按 PRG 302 跳转回 /admin
        mockMvc.perform(post("/admin/profile")
                        .with(csrf())
                        .param("fullName", "Eneisyou")
                        .param("headline", "Principal Architect")
                        .param("bio", "Java 25 + React Web")
                        .param("location", "Tokyo")
                        .param("email", "hello@eneisyou.me"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }

    // =========================================================================
    // 【分区】五、仪表盘降级分支、表单校验与 fetch() / 传统表单异常回退补全验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：补齐总览降级、项目管理异常/校验失败以及访客异步 502 错误响应分支。
    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    @DisplayName("纯原生管理后台应覆盖仪表盘降级、校验回显、fetch() 502 错误与传统表单异常分支")
    void shouldCoverVanillaDegradationAndErrorBranches() throws Exception {
        // 1. 仪表盘双下游同时异常，验证独立 try/catch 块各自优雅降级
        when(resumeModuleApi.getBundle()).thenThrow(new RuntimeException("resume down"));
        when(visitorModuleApi.listAllMessages()).thenThrow(new RuntimeException("visitor down"));
        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("模块化单体控制台总览")));

        // 1b. 仪表盘返回 null 字段与 null 集合、已含 FlashAttribute profileForm 以及非空已审核/待审核留言统计分支
        // 注意：前文已对 getBundle/listAllMessages 打桩 thenThrow，重新改桩需用 doReturn(...).when(...) 避免在打桩时立即抛错
        doReturn(null).when(resumeModuleApi).getBundle();
        doReturn(null).when(visitorModuleApi).listAllMessages();
        doReturn(null).when(visitorModuleApi).listProjectStats();
        mockMvc.perform(get("/admin").flashAttr("profileForm", new ProfileForm()))
                .andExpect(status().isOk());

        // 构造个人档案、空列表字段以及待审核/已公开两条留言，验证总览统计计数分支
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Architect", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/jaxp", "assets/models/avatar.glb", true
        );
        doReturn(new ResumeBundleDto(profile, null, null, null)).when(resumeModuleApi).getBundle();
        VisitorMessageDto pendingMsg = new VisitorMessageDto(
                10L, "待审访客", "Co", "HR", "a@co.dev", "GUESTBOOK", "待审核", false, Instant.now()
        );
        VisitorMessageDto approvedMsg = new VisitorMessageDto(
                11L, "公开访客", "Co", "HR", "b@co.dev", "GUESTBOOK", "已公开", true, Instant.now()
        );
        doReturn(List.of(pendingMsg, approvedMsg)).when(visitorModuleApi).listAllMessages();
        doReturn(List.of()).when(visitorModuleApi).listProjectStats();
        mockMvc.perform(get("/admin")).andExpect(status().isOk());

        // 1c. 列表接口返回 null 时的防御性判空兜底，以及新建表单页已预置 projectForm 属性分支
        doReturn(null).when(resumeModuleApi).listProjects();
        mockMvc.perform(get("/admin/projects")).andExpect(status().isOk());
        doReturn(null).when(visitorModuleApi).listAllMessages();
        mockMvc.perform(get("/admin/visitors")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/projects/new").flashAttr("projectForm", new ProjectForm()))
                .andExpect(status().isOk());

        // 2. 新建项目校验失败原地回显 & 创建异常展示错误横幅
        mockMvc.perform(post("/admin/projects").with(csrf()).param("slug", "").param("title", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-testid=\"project-form\"")));
        when(resumeModuleApi.createProject(any())).thenThrow(new RuntimeException("dup slug"));
        mockMvc.perform(post("/admin/projects").with(csrf())
                        .param("slug", "dup-vanilla")
                        .param("title", "重复项目")
                        .param("category", "后端")
                        .param("summary", "异常回显验证"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("创建项目失败")));

        // 3. 项目列表异常降级 & 项目 fetch()/表单删除失败分支
        when(resumeModuleApi.listProjects()).thenThrow(new RuntimeException("list down"));
        mockMvc.perform(get("/admin/projects"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("无法加载项目列表")));
        doThrow(new RuntimeException("del fail"))
                .when(resumeModuleApi).deleteProject(99L);
        mockMvc.perform(post("/admin/projects/99/delete").with(csrf()).header("X-Requested-With", "fetch"))
                .andExpect(status().isBadGateway());
        mockMvc.perform(post("/admin/projects/99/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/projects"));

        // 4. 个人档案校验失败与更新异常回退分支
        mockMvc.perform(post("/admin/profile").with(csrf()).param("email", "bad-email"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        when(resumeModuleApi.updateProfile(any())).thenThrow(new RuntimeException("profile fail"));
        mockMvc.perform(post("/admin/profile").with(csrf())
                        .param("fullName", "Eneisyou")
                        .param("headline", "Architect")
                        .param("bio", "Bio")
                        .param("location", "Tokyo")
                        .param("email", "hello@eneisyou.me"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));

        // 5. 访客列表异常降级、fetch() 审核/删除 502 以及传统表单审核/删除异常分支
        when(visitorModuleApi.listAllMessages()).thenThrow(new RuntimeException("visitor list down"));
        mockMvc.perform(get("/admin/visitors"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("无法加载访客留言")));
        when(visitorModuleApi.approveMessage(99L)).thenThrow(new RuntimeException("approve fail"));
        mockMvc.perform(post("/admin/visitors/99/approve").with(csrf()).header("X-Requested-With", "fetch"))
                .andExpect(status().isBadGateway());
        mockMvc.perform(post("/admin/visitors/99/approve").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));
        doThrow(new RuntimeException("del fail"))
                .when(visitorModuleApi).deleteMessage(99L);
        mockMvc.perform(post("/admin/visitors/99/delete").with(csrf()).header("X-Requested-With", "fetch"))
                .andExpect(status().isBadGateway());
        mockMvc.perform(post("/admin/visitors/99/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/visitors"));
    }
}
