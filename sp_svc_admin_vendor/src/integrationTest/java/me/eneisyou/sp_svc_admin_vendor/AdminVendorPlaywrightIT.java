package me.eneisyou.sp_svc_admin_vendor;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/// 【文件定位】现代 SSR 管理后台 Playwright for Java 真实浏览器端到端集成测试（sp_svc_admin_vendor/src/integrationTest/java/.../AdminVendorPlaywrightIT.java）
///
/// - 所属层级：Gradle `jvm-test-suite` 独立集成测试套件（`src/integrationTest/java`），零 Node.js、纯 Java 25 + JUnit 5 驱动真实 Chromium。
/// - 【作用与原理】
///   本测试同时支持两种运行模式，一份代码复用在 SIT ITa 与 SIT E2E 两个阶段：
///   1. **独立集成模式（ITa，默认未设置 `APP_URL` 环境变量）**：
///      由 `@SpringBootTest(RANDOM_PORT)` 在随机端口拉起真实 Tomcat + Spring Security 7 + Thymeleaf +
///      Tailwind/HTMX/Alpine 静态资产，并用有状态内存列表支撑 `@MockitoBean` 契约接口替身，秒级验证整条浏览器交互；
///   2. **全栈容器联调模式（E2E，设置 `APP_URL=http://127.0.0.1:8080`）**：
///      直接访问 `sit.yaml` 中启动的真实 `sp-app-flsp-mybatis` 模块化单体 Docker 容器，通过 JDK [HttpClient] 向同一容器的
///      `/api/v1/visitor/messages` 提交留言并核验审核公开、删除落库以及端到端数据一致性。
/// - 【调用链路】
///   首次在干净机器上执行 `./gradlew installPlaywrightChromium` 下载 Chromium，
///   再执行 `./gradlew :sp_svc_admin_vendor:integrationTest --no-daemon` 即可运行。
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminVendorPlaywrightIT {

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int localPort;

    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 独立集成模式下使用的线程安全内存存储，确保新建、审核、删除在页面刷新后仍能看到状态变化
    private final CopyOnWriteArrayList<ProjectDto> stubProjects = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<VisitorMessageDto> stubMessages = new CopyOnWriteArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(100);

    @BeforeAll
    static void launchBrowser() {
        boolean headless = !"false".equalsIgnoreCase(System.getenv("PLAYWRIGHT_HEADLESS"));
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless));
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void initStubsForStandaloneMode() {
        if (isExternalStackMode()) {
            return;
        }
        stubProjects.clear();
        stubMessages.clear();

        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/flsp", "assets/models/avatar.glb", true
        );
        stubProjects.add(new ProjectDto(
                1L, "seed-vendor-proj", "基础展示项目", "副标题", "全栈架构",
                "用于验证列表渲染的基础项目", "详细说明", null, List.of("Java 25", "HTMX"),
                "https://github.com/eneisyou/flsp", "https://eneisyou.me", true, 1
        ));

        when(resumeModuleApi.getBundle()).thenAnswer(inv ->
                new ResumeBundleDto(profile, List.of(), List.of(), List.copyOf(stubProjects))
        );
        when(resumeModuleApi.listProjects()).thenAnswer(inv -> List.copyOf(stubProjects));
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
        doAnswer(inv -> {
            Long id = inv.getArgument(0);
            stubProjects.removeIf(p -> p.id().equals(id));
            return null;
        }).when(resumeModuleApi).deleteProject(anyLong());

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

    @Test
    @DisplayName("真实 Chromium 浏览器应跑通 Vendor SSR 登录鉴权、作品 CRUD、HTMX 无刷新审核、Alpine 二次确认删除与安全退出")
    void shouldCompleteVendorAdminBrowserJourney() throws Exception {
        String baseUrl = resolveAdminBaseUrl();
        String username = envOrDefault("ADMIN_USERNAME", "admin");
        String password = envOrDefault("ADMIN_PASSWORD", "admin2026");
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        try (BrowserContext context = browser.newContext(); Page page = context.newPage()) {
            // 1. 未登录访问 /admin 必须被 Spring Security 7 重定向到 /admin/login
            page.navigate(baseUrl + "/admin");
            PlaywrightAssertions.assertThat(page).hasURL(baseUrl + "/admin/login");
            PlaywrightAssertions.assertThat(page.getByTestId("login-form")).isVisible();

            // 2. 错误密码必须停留在登录页并展示红色错误提示横幅
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill("wrong-password-123");
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-error-banner")).isVisible();

            // 3. 正确账号密码登录后应进入控制台总览
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill(password);
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("nav-projects")).isVisible();

            // 4. 作品集管理：新建项目（PRG 重定向）-> Alpine 二次确认 + HTMX 无刷新删除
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

            Locator projectRow = page.locator("tr[data-project-slug='" + projectSlug + "']");
            PlaywrightAssertions.assertThat(projectRow).isVisible();
            PlaywrightAssertions.assertThat(projectRow).containsText(projectTitle);

            // 点击行内删除按钮，验证 Alpine.js 展开「确认删除」，再点击触发 HTMX 移除该行
            projectRow.getByTestId("project-delete-trigger").click();
            PlaywrightAssertions.assertThat(projectRow.getByTestId("project-delete-confirm")).isVisible();
            projectRow.getByTestId("project-delete-confirm").click();
            PlaywrightAssertions.assertThat(projectRow).hasCount(0);

            // 5. 访客留言审核：准备一条待审核留言 -> HTMX 无刷新单行审核通过 -> Alpine + HTMX 无刷新删除
            String visitorMarker = "PW-Vendor-Visitor-" + uniqueSuffix;
            seedPendingVisitorMessage(visitorMarker);

            page.getByTestId("nav-visitors").click();
            Locator visitorRow = page.getByTestId("visitor-row").filter(
                    new Locator.FilterOptions().setHasText(visitorMarker)
            );
            PlaywrightAssertions.assertThat(visitorRow).isVisible();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("待审核");

            visitorRow.getByTestId("visitor-approve-btn").click();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("已公开");
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-approve-btn")).hasCount(0);

            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, true);
            }

            visitorRow.getByTestId("visitor-delete-trigger").click();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-delete-confirm")).isVisible();
            visitorRow.getByTestId("visitor-delete-confirm").click();
            PlaywrightAssertions.assertThat(visitorRow).hasCount(0);

            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, false);
            }

            // 6. 点击 POST 退出登录按钮，确认安全跳回 /admin/login?logout 并展示退出提示
            page.getByTestId("nav-logout").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-logout-banner")).isVisible();
        }
    }

    private boolean isExternalStackMode() {
        String appUrl = System.getenv("APP_URL");
        return appUrl != null && !appUrl.isBlank();
    }

    private String resolveAdminBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:" + localPort;
    }

    private String resolveVisitorApiBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:8080";
    }

    private void seedPendingVisitorMessage(String visitorMarker) throws Exception {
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
                .as("向真实 sp_svc_visitor 提交待审核留言应返回 200/201，实际 body=%s", response.body())
                .isIn(200, 201);
    }

    private void assertPublicVisitorApiContains(String visitorMarker, boolean expectedPresent) throws Exception {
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

    private String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val;
    }
}
