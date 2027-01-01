package me.eneisyou.jaxp.svc_admin_vendor;

// 导入微软官方 Playwright for Java 浏览器自动化核心类型（纯 Java 驱动无头 Chromium，零 Node.js 依赖）
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
// 导入纯 Java 公共契约库中的跨模块接口、命令与不可变 DTO（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入 AssertJ 断言库与 JUnit 5 生命周期/测试注解
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
// 导入 Spring Boot 真实端口容器测试注解与 Boot 4 官方 MockitoBean 注解
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// 导入 JDK 11+ 标准 HttpClient 与并发容器工具（用于在全栈容器 E2E 模式下向真实单体接口投递和校验公开留言）
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

// 静态导入 Mockito 参数匹配器与动态回调打桩工具
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/**
 * 【文件定位】Vendor 路线管理后台 Playwright for Java 真实浏览器端到端验收测试（spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java）
 *
 * - 所属层级：后端 SIT 阶段集成测试套件（遵循 Maven 标准 {@code *IT.java} 命名约定，由根 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 执行）。
 * - 【作用与原理】
 *   同一份真实 Chromium 浏览器测试代码同时兼容两种执行模式，分别服务于 SIT 的 ITa 与 E2E 两个子阶段：
 *   1. <b>独立集成模式（ITa，未设置 `APP_URL` 环境变量）</b>：
 *      通过 {@code @SpringBootTest(webEnvironment = RANDOM_PORT)} 在随机端口拉起真实内嵌 Tomcat + Spring Security 7 + Thymeleaf +
 *      Tailwind/HTMX/Alpine 本地静态资产，并用线程安全内存列表支撑 {@code @MockitoBean} 契约接口替身，脱离数据库验证整条浏览器交互；
 *   2. <b>全栈真容器联调模式（E2E，由 `.github/workflows/sit.yml` 传入 `APP_URL=http://127.0.0.1:8080`）</b>：
 *      浏览器直接访问已启动的 {@code jaxp-mybatis} 单体 Docker 容器，并通过 JDK {@link HttpClient} 向该容器的
 *      {@code POST /api/v1/visitor/messages}（底层由 {@code svc_visitor_mybatis} 写入真实 PostgreSQL 17）投递待审核留言，
 *      再于后台完成 HTMX 审核后核验公开接口 {@code GET /api/v1/visitor/messages} 确实可见，删除后核验确实消失。
 * - 【多对多关联文件】
 *   * 浏览器内核安装命令：根目录 {@code ./mvnw -N exec:java}（Linux CI 用 {@code -Pplaywright-with-deps}，配置见根 {@code pom.xml}）
 *   * 运行环境变量：直接读取宿主 {@code APP_URL}、{@code ADMIN_USERNAME}、{@code ADMIN_PASSWORD} 与 {@code PLAYWRIGHT_*}
 *   * 页面 {@code data-testid} 定位锚点：{@code templates/auth/login.html}、{@code common/navbar.html}、<code>projects/{list,form,project-row}.html</code>、{@code visitors/visitor-row.html}
 *   * 流水线调用方：{@code .github/workflows/sit.yml}
 *   * 对照组镜像测试：{@code spring/svc_admin_vanilla/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaPlaywrightIT.java}
 */
// 【注解】@SpringBootTest(webEnvironment = RANDOM_PORT)（来自 Spring Boot Test）：
//   作用与效果：在随机空闲 TCP 端口上启动真实内嵌 Tomcat 服务器，供真实 Chromium 浏览器通过 HTTP 访问本模块的 HTML、CSS、JS 与表单接口。
//   等效说明：区别于默认的 MOCK 环境（MockMvc 仅进程内模拟，无法驱动真实浏览器执行 Alpine.js / HTMX 脚本与 Cookie 跳转）。
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminVendorPlaywrightIT {

    // =========================================================================
    // 【分区】一、Chromium 浏览器类级复用句柄、随机端口与独立模式有状态内存替身
    // =========================================================================

    // 作用：类级共享 Playwright 引擎与 Chromium 浏览器进程（每条用例独立创建隔离的 BrowserContext，避免重复启动浏览器的开销）
    private static Playwright playwright;
    private static Browser browser;

    // 【注解】@LocalServerPort（来自 Spring Boot Test）：
    //   作用与效果：将 RANDOM_PORT 模式下内嵌 Tomcat 实际绑定的随机端口号自动注入本字段（等效于 @Value("${local.server.port}")）。
    @LocalServerPort
    private int localPort;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：独立模式下模拟同进程简历模块契约（E2E 外部容器模式下浏览器访问 APP_URL，不走本地 Tomcat）。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 6.2+ / Boot 4）：独立模式下模拟同进程访客模块契约。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 作用：独立模式下的线程安全内存列表，让浏览器执行新建、审核、删除并在页面跳转/刷新后真实观察到状态持久化变化
    private final CopyOnWriteArrayList<ProjectDto> stubProjects = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<VisitorMessageDto> stubMessages = new CopyOnWriteArrayList<>();
    // 作用：为内存替身生成单调递增的模拟数据库主键（从 101 起步，避免与种子 ID 1 冲突）
    private final AtomicLong idGenerator = new AtomicLong(100);

    // 【注解】@BeforeAll（来自 JUnit 5）：整类测试执行前仅启动一次 Chromium 进程；默认无头模式，本地调试可设 PLAYWRIGHT_HEADLESS=false 观察浏览器窗口。
    @BeforeAll
    static void launchBrowser() {
        boolean headless = !"false".equalsIgnoreCase(System.getenv("PLAYWRIGHT_HEADLESS"));
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless));
    }

    // 【注解】@AfterAll（来自 JUnit 5）：整类测试结束后安全关闭浏览器与 Playwright 进程，防止残留僵尸 Chromium 进程。
    @AfterAll
    static void closeBrowser() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    // 【注解】@BeforeEach（来自 JUnit 5）：在独立 ITa 模式下重置内存列表并挂载有状态 Mockito 回调，模拟完整增删改查行为。
    @BeforeEach
    void initStubsForStandaloneMode() {
        // 当存在 APP_URL 时属于外部真容器 E2E 模式，不需要本地内存打桩
        if (isExternalStackMode()) {
            return;
        }
        stubProjects.clear();
        stubMessages.clear();

        // 准备默认个人资料与 1 条初始种子项目
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/jaxp", "assets/models/avatar.glb", true
        );
        stubProjects.add(new ProjectDto(
                1L, "seed-vendor-proj", "基础展示项目", "副标题", "全栈架构",
                "用于验证列表渲染的基础项目", "详细说明", null, List.of("Java 25", "HTMX"),
                "https://github.com/eneisyou/jaxp", "https://eneisyou.me", true, 1
        ));

        // 动态返回当前最新内存项目列表，使新建/删除后的列表刷新立即生效
        when(resumeModuleApi.getBundle()).thenAnswer(inv ->
                new ResumeBundleDto(profile, List.of(), List.of(), List.copyOf(stubProjects))
        );
        when(resumeModuleApi.listProjects()).thenAnswer(inv -> List.copyOf(stubProjects));
        // 模拟新建项目入库：生成新主键、追加进 stubProjects 并返回完整 ProjectDto
        when(resumeModuleApi.createProject(any(CreateProjectCommand.class))).thenAnswer(inv -> {
            CreateProjectCommand command = inv.getArgument(0);
            ProjectDto created = new ProjectDto(
                    idGenerator.incrementAndGet(),
                    command.slug(),
                    command.title(),
                    command.subtitle(),
                    command.category(),
                    command.summary(),
                    command.content(),
                    null,
                    command.techStack() == null ? List.of() : command.techStack(),
                    command.repoUrl(),
                    command.demoUrl(),
                    command.highlight(),
                    command.displayOrder()
            );
            stubProjects.add(created);
            return created;
        });
        // 模拟按主键删除项目：从 stubProjects 移除对应条目
        doAnswer(inv -> {
            Long id = inv.getArgument(0);
            stubProjects.removeIf(p -> p.id().equals(id));
            return null;
        }).when(resumeModuleApi).deleteProject(anyLong());

        // 模拟访客留言列表查询、统计查询、审核置 approved=true 与按主键删除
        when(visitorModuleApi.listAllMessages()).thenAnswer(inv -> List.copyOf(stubMessages));
        when(visitorModuleApi.listProjectStats()).thenReturn(List.of());
        when(visitorModuleApi.approveMessage(anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            for (int i = 0; i < stubMessages.size(); i++) {
                VisitorMessageDto existing = stubMessages.get(i);
                if (existing.id().equals(id)) {
                    VisitorMessageDto approved = new VisitorMessageDto(
                            existing.id(), existing.visitorName(), existing.company(), existing.role(),
                            existing.contact(), existing.messageType(), existing.content(), true, existing.createdAt()
                    );
                    stubMessages.set(i, approved);
                    return approved;
                }
            }
            return null;
        });
        doAnswer(inv -> {
            Long id = inv.getArgument(0);
            stubMessages.removeIf(m -> m.id().equals(id));
            return null;
        }).when(visitorModuleApi).deleteMessage(anyLong());
    }

    // =========================================================================
    // 【分区】二、真实 Chromium 全流程端到端浏览器验收用例
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：驱动真实 Chromium 跑通登录鉴权、作品 CRUD、HTMX 无刷新审核、Alpine 二次确认删除与安全退出全流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖的全部前端交互与安全边界。
    @DisplayName("真实 Chromium 浏览器应跑通 Vendor SSR 登录鉴权、作品 CRUD、HTMX 无刷新审核、Alpine 二次确认删除与安全退出")
    void shouldCompleteVendorAdminBrowserJourney() throws Exception {
        // 确定本次目标地址与管理员登录凭据，并生成随机后缀防止并发或重复运行数据冲突
        String baseUrl = resolveAdminBaseUrl();
        String username = envOrDefault("ADMIN_USERNAME", "admin");
        String password = envOrDefault("ADMIN_PASSWORD", "admin2026");
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        // 为本次测试创建独立无痕 BrowserContext（独立 Cookie / Session），try-with-resources 结束自动回收
        try (BrowserContext context = browser.newContext(); Page page = context.newPage()) {
            // 1. 未登录访问 /admin 必须被 Spring Security 7 重定向到 /admin/login 并展示登录表单
            page.navigate(baseUrl + "/admin");
            PlaywrightAssertions.assertThat(page).hasURL(baseUrl + "/admin/login");
            PlaywrightAssertions.assertThat(page.getByTestId("login-form")).isVisible();

            // 2. 提交错误密码必须停留在登录页并展示红色错误提示横幅（data-testid="login-error-banner"）
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill("wrong-password-123");
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-error-banner")).isVisible();

            // 3. 输入正确凭据登录，自动提交隐藏 _csrf 令牌并进入控制台总览页
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill(password);
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("nav-projects")).isVisible();

            // 4. 作品集管理：新建项目（PRG 重定向）-> Alpine 行内二次确认 + HTMX 带 CSRF 请求头无刷新删除
            String projectSlug = "pw-vendor-" + uniqueSuffix;
            String projectTitle = "Playwright Vendor 验收项目 " + uniqueSuffix;
            page.getByTestId("nav-projects").click();
            page.getByTestId("projects-new-link").click();

            page.getByTestId("project-field-slug").fill(projectSlug);
            page.getByTestId("project-field-title").fill(projectTitle);
            page.getByTestId("project-field-category").fill("云原生");
            page.getByTestId("project-field-techstack").fill("Java 25, Playwright, HTMX");
            page.getByTestId("project-field-summary").fill("由 Playwright for Java 自动创建的验收作品");
            page.getByTestId("project-field-content").fill("用于端到端验证表单提交、CSRF 与无刷新删除流程。");
            page.getByTestId("project-submit").click();

            // 通过自定义属性 data-project-slug 精准定位刚新建的项目行并验证标题渲染正确
            Locator projectRow = page.locator("tr[data-project-slug='" + projectSlug + "']");
            PlaywrightAssertions.assertThat(projectRow).isVisible();
            PlaywrightAssertions.assertThat(projectRow).containsText(projectTitle);

            // 点击「删除」验证 Alpine.js 展开「确认删除」，再点击触发 HTMX 移除整行（hasCount(0)）
            projectRow.getByTestId("project-delete-trigger").click();
            PlaywrightAssertions.assertThat(projectRow.getByTestId("project-delete-confirm")).isVisible();
            projectRow.getByTestId("project-delete-confirm").click();
            PlaywrightAssertions.assertThat(projectRow).hasCount(0);

            // 5. 访客留言审核：注入一条待审核留言 -> HTMX 无刷新单行替换审核通过 -> Alpine + HTMX 无刷新删除
            String visitorMarker = "PW-Vendor-Visitor-" + uniqueSuffix;
            seedPendingVisitorMessage(visitorMarker);

            page.getByTestId("nav-visitors").click();
            Locator visitorRow = page.getByTestId("visitor-row").filter(
                    new Locator.FilterOptions().setHasText(visitorMarker)
            );
            PlaywrightAssertions.assertThat(visitorRow).isVisible();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("待审核");

            // 点击「审核通过」，验证 HTMX 用返回的单个 <tr> 碎片原地替换并更新状态徽章为“已公开”、隐藏审核按钮
            visitorRow.getByTestId("visitor-approve-btn").click();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("已公开");
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-approve-btn")).hasCount(0);

            // 在外部真容器 E2E 模式下，进一步调用公开 GET /api/v1/visitor/messages 确认审核结果已真实落库可见
            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, true);
            }

            // 展开 Alpine 二次确认并触发 HTMX 无刷新删除该访客留言行
            visitorRow.getByTestId("visitor-delete-trigger").click();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-delete-confirm")).isVisible();
            visitorRow.getByTestId("visitor-delete-confirm").click();
            PlaywrightAssertions.assertThat(visitorRow).hasCount(0);

            // 在外部真容器 E2E 模式下，验证删除后公开接口中不再包含该条留言
            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, false);
            }

            // 6. 点击导航栏带 CSRF 的 POST 退出登录按钮，确认安全跳回 /admin/login?logout 并显示绿色退出横幅
            page.getByTestId("nav-logout").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-logout-banner")).isVisible();
        }
    }

    // =========================================================================
    // 【分区】三、运行模式判定与外部容器 HTTP 联调辅助方法
    // =========================================================================

    // 作用：判断是否由外部流水线（如 sit.yml）传入了 APP_URL，用以区分全栈真容器 E2E 模式与独立随机端口 ITa 模式。
    private boolean isExternalStackMode() {
        String appUrl = System.getenv("APP_URL");
        return appUrl != null && !appUrl.isBlank();
    }

    // 作用：解析管理后台基础访问地址（外部模式去掉末尾斜杠后使用 APP_URL，独立模式指向本地随机端口 Tomcat）。
    private String resolveAdminBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:" + localPort;
    }

    // 作用：解析同一模块化单体的公开访客 API 地址（在外部模式下与管理台同源共用 APP_URL，对应 jaxp-mybatis）。
    private String resolveVisitorApiBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:8080";
    }

    // 作用：构造一条带唯一标记的待审核访客面试邀约——独立模式直接写入内存替身列表，外部 E2E 模式向真实容器 POST /api/v1/visitor/messages 落库。
    private void seedPendingVisitorMessage(
            // 参数含义：带有本次用例随机后缀的唯一访客姓名标记，便于后续在表格和公开接口响应中精准检索
            String visitorMarker
    ) throws Exception {
        // 独立模式：直接往内存替身列表追加一条 approved = false 的留言
        if (!isExternalStackMode()) {
            stubMessages.add(new VisitorMessageDto(
                    idGenerator.incrementAndGet(),
                    visitorMarker,
                    "Playwright Labs",
                    "QA Architect",
                    "qa@example.com",
                    "INTERVIEW_INVITE",
                    "自动化验收留言正文：" + visitorMarker,
                    false,
                    Instant.now()
            ));
            return;
        }

        // 全栈 E2E 模式：用标准 JDK HttpClient 向真实 jaxp-mybatis 容器公开接口 POST 留言（由 svc_visitor_mybatis 写入 PostgreSQL）
        String visitorApiUrl = resolveVisitorApiBaseUrl();
        String body = """
                {
                  "visitor_name": "%s",
                  "company": "Playwright Labs",
                  "role": "QA Architect",
                  "contact": "qa@example.com",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "全栈容器验收留言：%s"
                }
                """.formatted(visitorMarker, visitorMarker);

        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(visitorApiUrl + "/api/v1/visitor/messages"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        Assertions.assertThat(response.statusCode())
                .as("向真实 svc_visitor 提交待审核留言应返回 200/201，实际 body=%s", response.body())
                .isIn(200, 201);
    }

    // 作用：在外部真容器 E2E 模式下查询公开 GET /api/v1/visitor/messages，断言后台审核通过/删除操作已真实反映到公开前台数据。
    private void assertPublicVisitorApiContains(
            // 参数含义：待检索的唯一访客姓名标记（与 seedPendingVisitorMessage 写入的值一致）
            String visitorMarker,
            // 参数含义：期望结果标志——true 表示审核后必须出现在公开列表中，false 表示删除后必须从公开列表中消失
            boolean expectedPresent
    ) throws Exception {
        String visitorApiUrl = resolveVisitorApiBaseUrl();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(visitorApiUrl + "/api/v1/visitor/messages"))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        Assertions.assertThat(response.statusCode()).isEqualTo(200);
        if (expectedPresent) {
            Assertions.assertThat(response.body()).contains(visitorMarker);
        } else {
            Assertions.assertThat(response.body()).doesNotContain(visitorMarker);
        }
    }

    // 作用：读取由宿主环境或 maven-failsafe-plugin 透传进来的环境变量，未配置或空白时返回指定默认值。
    private String envOrDefault(
            // 参数含义：目标环境变量名（如 "ADMIN_USERNAME"、"ADMIN_PASSWORD"）
            String key,
            // 参数含义：环境变量缺失或为空白时的回退默认值
            String fallback
    ) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val;
    }
}
