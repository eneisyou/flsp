package me.eneisyou.sp_svc_admin_vanilla;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.client.VisitorAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.dto.ProjectCreatePayload;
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
import static org.mockito.Mockito.when;

/**
 * 【文件定位】纯原生 SSR 管理后台 Playwright for Java 真实浏览器端到端集成测试（sp_svc_admin_vanilla/src/integrationTest/java/.../AdminVanillaPlaywrightIT.java）
 * <p>
 * - 所属层级：Gradle {@code jvm-test-suite} 独立集成测试套件（{@code src/integrationTest/java}），纯 Java 25 + JUnit 5 零 Node.js 驱动真实 Chromium。
 * - 【对比学习】
 *   与兄弟模块 {@code sp_svc_admin_vendor} 中的 {@code AdminVendorPlaywrightIT} 覆盖完全相同的业务验收路径，
 *   但底层交互由浏览器原生 ES JS {@code fetch()} + HTML5 原生 {@code <dialog id="flsp-confirm-dialog">} 弹窗完成，
 *   用自动化真实浏览器测试证明两套 SSR 路线业务行为 100% 等价。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminVanillaPlaywrightIT {

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int localPort;

    @MockitoBean
    private ResumeAdminClient resumeAdminClient;

    @MockitoBean
    private VisitorAdminClient visitorAdminClient;

    private final CopyOnWriteArrayList<ProjectDto> stubProjects = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<VisitorMessageDto> stubMessages = new CopyOnWriteArrayList<>();
    private final AtomicLong idGenerator = new AtomicLong(200);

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
                1L, "seed-vanilla-proj", "基础展示项目", "副标题", "全栈架构",
                "用于验证原生列表渲染的基础项目", "详细说明", null, List.of("Java 25", "Vanilla ES JS"),
                "https://github.com/eneisyou/flsp", "https://eneisyou.me", true, 1
        ));

        when(resumeAdminClient.getBundle()).thenAnswer(inv -> ApiResponse.ok(
                new ResumeBundleDto(profile, List.of(), List.of(), List.copyOf(stubProjects))
        ));
        when(resumeAdminClient.listProjects()).thenAnswer(inv -> ApiResponse.ok(List.copyOf(stubProjects)));
        when(resumeAdminClient.createProject(any(ProjectCreatePayload.class))).thenAnswer(inv -> {
            ProjectCreatePayload payload = inv.getArgument(0);
            ProjectDto created = new ProjectDto(
                    idGenerator.incrementAndGet(),
                    payload.slug(),
                    payload.title(),
                    payload.subtitle(),
                    payload.category(),
                    payload.summary(),
                    payload.content(),
                    null,
                    payload.techStack() == null ? List.of() : payload.techStack(),
                    payload.repoUrl(),
                    payload.demoUrl(),
                    payload.highlight(),
                    payload.displayOrder()
            );
            stubProjects.add(created);
            return ApiResponse.ok(created);
        });
        when(resumeAdminClient.deleteProject(anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            stubProjects.removeIf(p -> p.id().equals(id));
            return ApiResponse.ok(null);
        });

        when(visitorAdminClient.listAllMessages()).thenAnswer(inv -> ApiResponse.ok(List.copyOf(stubMessages)));
        when(visitorAdminClient.listStats()).thenReturn(ApiResponse.ok(List.of()));
        when(visitorAdminClient.approveMessage(anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            for (int i = 0; i < stubMessages.size(); i++) {
                VisitorMessageDto existing = stubMessages.get(i);
                if (existing.id().equals(id)) {
                    VisitorMessageDto approved = new VisitorMessageDto(
                            existing.id(), existing.visitorName(), existing.company(), existing.role(),
                            existing.contact(), existing.messageType(), existing.content(), true, existing.createdAt()
                    );
                    stubMessages.set(i, approved);
                    return ApiResponse.ok(approved);
                }
            }
            return ApiResponse.ok(null);
        });
        when(visitorAdminClient.deleteMessage(anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            stubMessages.removeIf(m -> m.id().equals(id));
            return ApiResponse.ok(null);
        });
    }

    @Test
    @DisplayName("真实 Chromium 浏览器应跑通 Vanilla SSR 登录鉴权、作品 CRUD、原生 fetch() 审核、原生 <dialog> 删除确认与退出")
    void shouldCompleteVanillaAdminBrowserJourney() throws Exception {
        String baseUrl = resolveAdminBaseUrl();
        String username = envOrDefault("ADMIN_USERNAME", "admin");
        String password = envOrDefault("ADMIN_PASSWORD", "admin2026");
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        try (BrowserContext context = browser.newContext(); Page page = context.newPage()) {
            // 1. 未登录跳转登录页
            page.navigate(baseUrl + "/admin");
            PlaywrightAssertions.assertThat(page).hasURL(baseUrl + "/admin/login");
            PlaywrightAssertions.assertThat(page.getByTestId("login-form")).isVisible();

            // 2. 错误口令展示错误提示条
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill("wrong-password-456");
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-error-banner")).isVisible();

            // 3. 正确口令进入管理控制台
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill(password);
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("nav-projects")).isVisible();

            // 4. 作品集管理：新建项目 -> 点击删除唤起原生 <dialog> -> 点击确认触发 fetch() 移除该行
            String projectSlug = "pw-vanilla-" + uniqueSuffix;
            String projectTitle = "Playwright Vanilla 验收项目 " + uniqueSuffix;
            page.getByTestId("nav-projects").click();
            page.getByTestId("projects-new-link").click();

            page.getByTestId("project-field-slug").fill(projectSlug);
            page.getByTestId("project-field-title").fill(projectTitle);
            page.getByTestId("project-field-category").fill("云原生");
            page.getByTestId("project-field-techstack").fill("Java 25, Playwright, Vanilla JS");
            page.getByTestId("project-field-summary").fill("由 Playwright for Java 自动创建的原生后台验收作品");
            page.getByTestId("project-field-content").fill("用于端到端验证 Vanilla 表单提交、CSRF 与原生弹窗删除流程。");
            page.getByTestId("project-submit").click();

            Locator projectRow = page.locator("tr[data-project-slug='" + projectSlug + "']");
            PlaywrightAssertions.assertThat(projectRow).isVisible();
            PlaywrightAssertions.assertThat(projectRow).containsText(projectTitle);

            projectRow.getByTestId("project-delete-trigger").click();
            PlaywrightAssertions.assertThat(page.getByTestId("confirm-dialog")).isVisible();
            page.getByTestId("confirm-dialog-submit").click();
            PlaywrightAssertions.assertThat(projectRow).hasCount(0);

            // 5. 访客留言审核：准备待审核留言 -> 原生 fetch() 异步审核 -> 原生 <dialog> 确认删除
            String visitorMarker = "PW-Vanilla-Visitor-" + uniqueSuffix;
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
            PlaywrightAssertions.assertThat(page.getByTestId("confirm-dialog")).isVisible();
            page.getByTestId("confirm-dialog-submit").click();
            PlaywrightAssertions.assertThat(visitorRow).hasCount(0);

            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, false);
            }

            // 6. 退出登录
            page.getByTestId("nav-logout").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-logout-banner")).isVisible();
        }
    }

    private boolean isExternalStackMode() {
        String adminUrl = System.getenv("ADMIN_URL");
        return adminUrl != null && !adminUrl.isBlank();
    }

    private String resolveAdminBaseUrl() {
        if (isExternalStackMode()) {
            return System.getenv("ADMIN_URL").replaceAll("/+$", "");
        }
        return "http://localhost:" + localPort;
    }

    private void seedPendingVisitorMessage(String visitorMarker) throws Exception {
        if (!isExternalStackMode()) {
            stubMessages.add(new VisitorMessageDto(
                    idGenerator.incrementAndGet(),
                    visitorMarker,
                    "Playwright Vanilla Labs",
                    "QA Architect",
                    "vanilla-qa@example.com",
                    "INTERVIEW_INVITE",
                    "原生后台自动化验收留言：" + visitorMarker,
                    false,
                    Instant.now()
            ));
            return;
        }

        String visitorApiUrl = envOrDefault("VISITOR_API_URL", "http://localhost:8182").replaceAll("/+$", "");
        String body = """
                {
                  "visitor_name": "%s",
                  "company": "Playwright Vanilla Labs",
                  "role": "QA Architect",
                  "contact": "vanilla-qa@example.com",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "全栈容器 Vanilla 验收留言：%s"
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
        String visitorApiUrl = envOrDefault("VISITOR_API_URL", "http://localhost:8182").replaceAll("/+$", "");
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
