// 声明当前集成测试类所属的 Java 包路径，遵循 Maven 标准 *IT.java 命名约定，由根 pom.xml 的 maven-failsafe-plugin 执行
package me.eneisyou.jaxp.svc_admin_vanilla;

// 导入 Playwright Browser 接口，代表本测试类共享启动的一个 Chromium 浏览器进程
import com.microsoft.playwright.Browser;
// 导入 Playwright BrowserContext 接口，为每条用例创建独立 Cookie/Session 沙箱（类似隐身窗口）
import com.microsoft.playwright.BrowserContext;
// 导入 Playwright BrowserType，用于配置无头/有头浏览器启动参数
import com.microsoft.playwright.BrowserType;
// 导入 Playwright Locator，支持自动等待可见与重试的稳定 DOM 元素定位器
import com.microsoft.playwright.Locator;
// 导入 Playwright Page，代表浏览器中的一个标签页，承载页面导航、输入、点击与断言
import com.microsoft.playwright.Page;
// 导入 Playwright 顶层入口，负责拉起和释放浏览器驱动进程
import com.microsoft.playwright.Playwright;
// 导入 PlaywrightAssertions，提供带自动轮询重试的页面 URL、元素可见性、文本与数量断言
import com.microsoft.playwright.assertions.PlaywrightAssertions;
// 导入简历模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 导入新建项目指令记录（定义在 ResumeModuleApi.java），供独立模式 Mockito 内存桩接收前端表单提交数据
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;
// 导入访客模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 导入个人档案 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;
// 导入作品集项目 DTO（定义在 ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 导入简历聚合数据包 DTO（定义在 ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入访客留言 DTO（定义在 ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入 AssertJ 断言入口，用于校验外部真实容器 REST API 返回的状态码与响应正文
import org.assertj.core.api.Assertions;
// 导入 JUnit 5 @AfterAll，在全类测试结束后关闭浏览器与 Playwright 进程避免句柄泄漏
import org.junit.jupiter.api.AfterAll;
// 导入 JUnit 5 @BeforeAll，在全类测试开始前只启动一次 Chromium 实例以提升执行速度
import org.junit.jupiter.api.BeforeAll;
// 导入 JUnit 5 @BeforeEach，在独立模式下每次用例前重置内存 Mockito 业务桩
import org.junit.jupiter.api.BeforeEach;
// 导入 JUnit 5 @DisplayName，指定可读的中文集成测试标题
import org.junit.jupiter.api.DisplayName;
// 导入 JUnit 5 @Test，标记真实浏览器端到端验收测试用例
import org.junit.jupiter.api.Test;
// 导入 @SpringBootTest，在独立模式下拉起真实随机端口内嵌 Servlet 容器供真实 Chromium 访问
import org.springframework.boot.test.context.SpringBootTest;
// 导入 @LocalServerPort，注入随机分配的本地 HTTP 监听端口号
import org.springframework.boot.test.web.server.LocalServerPort;
// 导入 Spring Boot 4 标准 @MockitoBean，在独立模式下为两个同进程契约接口提供内存状态机替身
import org.springframework.test.context.bean.override.mockito.MockitoBean;

// 导入 Java 25 标准库 URI，用于拼接真实单体访客公开 API 地址
import java.net.URI;
// 导入 Java 25 标准库 HttpClient，在外部真实容器模式下向 /api/v1/visitor/messages 发造数与公开回查请求
import java.net.http.HttpClient;
// 导入 HttpRequest 构建器
import java.net.http.HttpRequest;
// 导入 HttpResponse 响应载体
import java.net.http.HttpResponse;
// 导入 Duration，用于设置 HTTP 客户端连接超时时间
import java.time.Duration;
// 导入 Instant，用于生成测试留言时间戳
import java.time.Instant;
// 导入 List，用于返回不可变测试快照列表
import java.util.List;
// 导入 UUID，生成每次运行唯一的后缀避免多次验收之间项目 slug 与访客名冲突
import java.util.UUID;
// 导入 CopyOnWriteArrayList，保证浏览器并发请求与测试线程读写内存桩数据时线程安全
import java.util.concurrent.CopyOnWriteArrayList;
// 导入 AtomicLong，线程安全递增分配独立模式下的模拟主键 ID
import java.util.concurrent.atomic.AtomicLong;

// 静态导入 Mockito 类型匹配器
import static org.mockito.ArgumentMatchers.any;
// 静态导入 Mockito Long 参数匹配器
import static org.mockito.ArgumentMatchers.anyLong;
// 静态导入 Mockito 动态回调打桩工具（用于模拟 deleteProject / deleteMessage 从内存列表移除元素）
import static org.mockito.Mockito.doAnswer;
// 静态导入 Mockito 返回值与回调打桩入口
import static org.mockito.Mockito.when;

/**
 * 【文件定位】纯原生 SSR 管理后台 Playwright for Java 真实浏览器端到端集成测试（{@code spring/svc_admin_vanilla/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaPlaywrightIT.java}）
 *
 * - 所属层级：Maven Failsafe 集成测试套件（{@code *IT.java}，由根 {@code pom.xml} 配置的 {@code maven-failsafe-plugin} 在 {@code verify} 阶段执行），
 *   使用纯 Java 25 + JUnit 5（零 Node.js）直接驱动真实 Chromium 浏览器执行 SIT 端到端验收。
 * - 【作用与原理】
 *   同一份测试代码支持两种运行模式（通过环境变量 {@code APP_URL} 自动切换）：
 *   1. <b>独立模块模式（未设置 `APP_URL`）</b>：由 {@code @SpringBootTest(RANDOM_PORT)} 启动本模块真实 Tomcat 端口，
 *      使用 {@code stubProjects} / {@code stubMessages} 内存列表配合 {@code @MockitoBean} 模拟 {@code ResumeModuleApi} 与 {@code VisitorModuleApi}，
 *      无须外部 PostgreSQL/Redis 即可独立验证整套纯原生 CSS/JS + Thymeleaf + Spring Security 7 浏览器交互；
 *   2. <b>真实容器全栈 SIT 模式（设置 `APP_URL`，如 `.github/workflows/sit.yml` 中的 `http://localhost:8080`）</b>：
 *      浏览器直接指向运行中的真实 {@code jaxp-jpa} Docker 容器（内含 {@code svc_resume_jpa} + {@code svc_visitor_jpa} +
 *      {@code svc_twin_r4j} + {@code svc_admin_vanilla}，直连临时 PostgreSQL 17 + Redis 7），并通过 {@code HttpClient} 调真实公开接口
 *      {@code POST/GET /api/v1/visitor/messages} 验证“访客提交待审核 → 后台原生 {@code fetch()} 审核通过 → 公开接口可见 →
 *      原生 {@code <dialog>} 确认删除 → 公开接口消失”的全栈闭环。
 * - 【对比学习】
 *   与兄弟模块 {@code spring/svc_admin_vendor/vmodel/e_sit/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorPlaywrightIT.java}
 *   覆盖完全一致的 6 步业务验收路径；差异在于 Vendor 路线测试 HTMX + Alpine 行内确认，本类测试浏览器原生
 *   {@code fetch()}（{@code static/js/visitor-actions.js}）+ HTML5 {@code <dialog id="jaxp-confirm-dialog">}（{@code static/js/confirm-dialog.js}），
 *   用自动化真实浏览器断言证明两套管理台架构业务语义完全等价。
 */
// 【注解】@SpringBootTest(webEnvironment = RANDOM_PORT)（来自 Spring Boot Test）：
//   - 实际效果：启动真实内嵌 Tomcat 并监听随机空闲端口，让真实 Chromium 进程通过 localhost:{localPort} 访问完整页面与静态资源。
//   - 等效写法：默认 WebEnvironment.MOCK 不会开放真实 TCP 端口，Playwright 真实浏览器无法连接，因此必须显式声明 RANDOM_PORT。
//   - 选择原因：保证本地单模块运行 failsafe:integration-test 时零端口冲突且行为与真实 HTTP 服务器一致。
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminVanillaPlaywrightIT {

    // 全测试类复用的 Playwright 引擎实例（由 @BeforeAll 创建、@AfterAll 销毁）
    private static Playwright playwright;
    // 全测试类复用的 Chromium 浏览器实例（单条用例通过 newContext() 隔离 Cookie 与 Session）
    private static Browser browser;

    // 【注解】@LocalServerPort（来自 Spring Boot Test）：
    //   - 实际效果：把 @SpringBootTest(RANDOM_PORT) 实际绑定的本地随机监听端口号注入到本字段。
    //   - 等效写法：@Value("${local.server.port}")。
    //   - 选择原因：@LocalServerPort 是 Spring Boot Test 语义更明确的专用组合注解。
    @LocalServerPort
    private int localPort;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：
    //   - 实际效果：独立模式下为 ResumeModuleApi 提供可读写内存桩（外部容器模式下流量直接发往 APP_URL，不经过本地替身）。
    //   - 等效写法：替代旧版 @MockBean。
    //   - 选择原因：保证本模块在不拉起数据库的情况下也能跑通完整 Playwright 端到端链路。
    @MockitoBean
    private ResumeModuleApi resumeModuleApi;

    // 【注解】@MockitoBean（来自 Spring Framework 7 / Spring Boot 4 Test）：
    //   - 实际效果：独立模式下为 VisitorModuleApi 提供可读写内存桩。
    //   - 等效写法：替代旧版 @MockBean。
    //   - 选择原因：与 resumeModuleApi 配套支撑独立模式全流程验收。
    @MockitoBean
    private VisitorModuleApi visitorModuleApi;

    // 独立模式下存放模拟作品集记录的线程安全内存表
    private final CopyOnWriteArrayList<ProjectDto> stubProjects = new CopyOnWriteArrayList<>();
    // 独立模式下存放模拟访客留言记录的线程安全内存表
    private final CopyOnWriteArrayList<VisitorMessageDto> stubMessages = new CopyOnWriteArrayList<>();
    // 独立模式下模拟数据库自增主键的原子计数器（起始值 200，避免与初始种子 ID 1 碰撞）
    private final AtomicLong idGenerator = new AtomicLong(200);

    // 【注解】@BeforeAll（来自 JUnit 5）：
    //   - 实际效果：在测试类所有用例启动前仅执行一次，拉起 Playwright 与 Chromium，避免每条用例重复冷启动浏览器。
    //   - 等效写法：JUnit 4 的 @BeforeClass。
    //   - 选择原因：JUnit 5 标准生命周期回调。
    @BeforeAll
    static void launchBrowser() {
        // 默认开启无头模式以适配无图形界面的 CI Runner；本地调试可设环境变量 PLAYWRIGHT_HEADLESS=false 观看真实操作画面
        boolean headless = !"false".equalsIgnoreCase(System.getenv("PLAYWRIGHT_HEADLESS"));
        // 创建 Playwright 驱动实例
        playwright = Playwright.create();
        // 启动 Chromium 浏览器进程（二进制由根目录 ./mvnw -N exec:java 提前安装）
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless));
    }

    // 【注解】@AfterAll（来自 JUnit 5）：
    //   - 实际效果：在全部用例结束后可靠回收浏览器与 Playwright 驱动子进程，防止 CI 构建挂起。
    //   - 等效写法：JUnit 4 的 @AfterClass。
    //   - 选择原因：与 @BeforeAll 成对管理重资源生命周期。
    @AfterAll
    static void closeBrowser() {
        // 先安全关闭 Chromium 浏览器实例
        if (browser != null) {
            browser.close();
        }
        // 再释放底层 Playwright Node 通信驱动
        if (playwright != null) {
            playwright.close();
        }
    }

    // 【注解】@BeforeEach（来自 JUnit 5）：在每条用例前初始化独立模式的内存业务桩（外部真实容器模式直接跳过）。
    @BeforeEach
    void initStubsForStandaloneMode() {
        // 检测到外部容器地址 APP_URL 时直接退出，所有请求将打向真实 jaxp-jpa 容器
        if (isExternalStackMode()) {
            return;
        }
        // 清空上一条用例遗留的内存数据，保证用例间完全隔离
        stubProjects.clear();
        stubMessages.clear();

        // 预置 1 条个人档案与 1 条基础种子项目，使总览页与项目列表页首屏有真实数据可渲染
        ProfileDto profile = new ProfileDto(
                1L, "Eneisyou", "Full-Stack Engineer", "Bio", "Tokyo",
                "hello@eneisyou.me", "https://github.com/eneisyou/jaxp", "assets/models/avatar.glb", true
        );
        stubProjects.add(new ProjectDto(
                1L, "seed-vanilla-proj", "基础展示项目", "副标题", "全栈架构",
                "用于验证原生列表渲染的基础项目", "详细说明", null, List.of("Java 25", "Vanilla ES JS"),
                "https://github.com/eneisyou/jaxp", "https://eneisyou.me", true, 1
        ));

        // 绑定简历模块读/增/删的内存状态机行为，使浏览器页面刷新后能立刻看到刚才提交或删除的结果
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

        // 绑定访客模块查/审核/删除的内存状态机行为，使原生 fetch() 审核与删除操作产生持久状态变更
        when(visitorModuleApi.listAllMessages()).thenAnswer(inv -> List.copyOf(stubMessages));
        when(visitorModuleApi.listProjectStats()).thenReturn(List.of());
        when(visitorModuleApi.approveMessage(anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            for (int i = 0; i < stubMessages.size(); i++) {
                VisitorMessageDto existing = stubMessages.get(i);
                if (existing.id().equals(id)) {
                    // 构造 approved = true 的新不可变记录替换内存表中的旧记录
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

    // 【注解】@Test（来自 JUnit 5）：真实 Chromium 全流程端到端验收主用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：描述本次真实浏览器验收覆盖的全部 6 个核心管理台环节。
    @DisplayName("真实 Chromium 浏览器应跑通 Vanilla SSR 登录鉴权、作品 CRUD、原生 fetch() 审核、原生 <dialog> 删除确认与退出")
    void shouldCompleteVanillaAdminBrowserJourney() throws Exception {
        // 解析被测管理台基址（有 APP_URL 则指向真实容器，否则指向本地随机端口）
        String baseUrl = resolveAdminBaseUrl();
        // 读取管理员凭据（与 AdminSecurityConfig 及 vmodel/d_put/resources/application.yml 默认值一致）
        String username = envOrDefault("ADMIN_USERNAME", "admin");
        String password = envOrDefault("ADMIN_PASSWORD", "admin2026");
        // 为本次测试生成 8 位随机后缀，防止复用真实容器数据库时 slug 或留言名重复
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);

        // try-with-resources 确保用例结束后自动销毁独立浏览器上下文（清空 Cookie/Session）与标签页
        try (BrowserContext context = browser.newContext(); Page page = context.newPage()) {
            // 1. 未登录访问 /admin 应自动被 Spring Security 7 302 跳转至 /admin/login 并展示登录表单
            page.navigate(baseUrl + "/admin");
            PlaywrightAssertions.assertThat(page).hasURL(baseUrl + "/admin/login");
            PlaywrightAssertions.assertThat(page.getByTestId("login-form")).isVisible();

            // 2. 输入错误口令提交表单，断言跳转回 /admin/login?error 并展示红色错误横幅（login-error-banner）
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill("wrong-password-456");
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-error-banner")).isVisible();

            // 3. 输入正确凭据登录，断言进入控制台总览页并出现顶部导航菜单（nav-projects）
            page.getByTestId("login-username").fill(username);
            page.getByTestId("login-password").fill(password);
            page.getByTestId("login-submit").click();
            PlaywrightAssertions.assertThat(page.getByTestId("nav-projects")).isVisible();

            // 4. 作品集管理全链路：新建项目 -> 断言项目行出现在列表 -> 点击删除唤起原生 <dialog> -> 点击确认触发原生 fetch() 移除 DOM 行
            String projectSlug = "pw-vanilla-" + uniqueSuffix;
            String projectTitle = "Playwright Vanilla 验收项目 " + uniqueSuffix;
            page.getByTestId("nav-projects").click();
            page.getByTestId("projects-new-link").click();

            // 逐项填写 templates/projects/form.html 表单并提交（携带 Thymeleaf 自动注入的隐藏 _csrf 字段）
            page.getByTestId("project-field-slug").fill(projectSlug);
            page.getByTestId("project-field-title").fill(projectTitle);
            page.getByTestId("project-field-category").fill("云原生");
            page.getByTestId("project-field-techstack").fill("Java 25, Playwright, Vanilla JS");
            page.getByTestId("project-field-summary").fill("由 Playwright for Java 自动创建的原生后台验收作品");
            page.getByTestId("project-field-content").fill("用于端到端验证 Vanilla 表单提交、CSRF 与原生弹窗删除流程。");
            page.getByTestId("project-submit").click();

            // 定位新建出的表格行（templates/projects/project-row.html 绑定了 data-project-slug 属性）
            Locator projectRow = page.locator("tr[data-project-slug='" + projectSlug + "']");
            PlaywrightAssertions.assertThat(projectRow).isVisible();
            PlaywrightAssertions.assertThat(projectRow).containsText(projectTitle);

            // 点击删除触发 static/js/visitor-actions.js 拦截并调用 static/js/confirm-dialog.js 打开原生 <dialog>
            projectRow.getByTestId("project-delete-trigger").click();
            PlaywrightAssertions.assertThat(page.getByTestId("confirm-dialog")).isVisible();
            // 点击原生弹窗中的「确认删除」，触发 fetch() 命中 ResumeAdminController#deleteProjectFetch 并从 DOM 移除本行
            page.getByTestId("confirm-dialog-submit").click();
            PlaywrightAssertions.assertThat(projectRow).hasCount(0);

            // 5. 访客留言审核全链路：造 1 条待审核留言 -> 原生 fetch() 审核变为「已公开」 -> 原生 <dialog> 确认删除
            String visitorMarker = "PW-Vanilla-Visitor-" + uniqueSuffix;
            seedPendingVisitorMessage(visitorMarker);

            page.getByTestId("nav-visitors").click();
            Locator visitorRow = page.getByTestId("visitor-row").filter(
                    new Locator.FilterOptions().setHasText(visitorMarker)
            );
            PlaywrightAssertions.assertThat(visitorRow).isVisible();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("待审核");

            // 点击「审核通过」触发 visitor-actions.js 原生 fetch()，原地更新徽章文本为「已公开」并移除审核按钮
            visitorRow.getByTestId("visitor-approve-btn").click();
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-status")).containsText("已公开");
            PlaywrightAssertions.assertThat(visitorRow.getByTestId("visitor-approve-btn")).hasCount(0);

            // 在外部真实容器模式下，进一步调用公开 REST 接口 GET /api/v1/visitor/messages 验证审核结果已实时对外可见
            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, true);
            }

            // 点击删除按钮 -> 确认原生 <dialog> -> 断言整行留言从页面 DOM 移除
            visitorRow.getByTestId("visitor-delete-trigger").click();
            PlaywrightAssertions.assertThat(page.getByTestId("confirm-dialog")).isVisible();
            page.getByTestId("confirm-dialog-submit").click();
            PlaywrightAssertions.assertThat(visitorRow).hasCount(0);

            // 在外部真实容器模式下，二次回查公开接口确认被删除留言不再暴露给前台访客
            if (isExternalStackMode()) {
                assertPublicVisitorApiContains(visitorMarker, false);
            }

            // 6. 点击顶部导航栏「退出登录」（POST /admin/logout + 隐藏 _csrf），验证安全跳回登录页并显示绿色退出横幅
            page.getByTestId("nav-logout").click();
            PlaywrightAssertions.assertThat(page.getByTestId("login-logout-banner")).isVisible();
        }
    }

    /**
     * 【作用与原理】判断当前是否处于外部真实容器 SIT 模式（直接读取宿主环境变量 {@code APP_URL}）。
     *
     * @return 若环境变量 {@code APP_URL} 非空返回 {@code true}（指向外部真实容器），否则返回 {@code false}（独立内嵌端口 + Mockito 桩模式）。
     */
    private boolean isExternalStackMode() {
        // 读取宿主环境或 maven-failsafe-plugin 透传进测试 JVM 的 APP_URL
        String appUrl = System.getenv("APP_URL");
        return appUrl != null && !appUrl.isBlank();
    }

    /**
     * 【作用与原理】解析管理台访问基址：优先使用去掉末尾斜杠的 {@code APP_URL}，未配置时回退到 {@code @LocalServerPort} 随机端口地址。
     *
     * @return 不带末尾 {@code /} 的管理台基础 URL（例如 {@code http://localhost:8080} 或 {@code http://localhost:54321}）。
     */
    private String resolveAdminBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            // 去除可能误带的末尾斜杠，避免后续拼接 "/admin" 时产生双斜杠
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:" + localPort;
    }

    /**
     * 【作用与原理】解析同单体公开访客 REST API 的基址（模块化单体中管理台与 {@code /api/v1/visitor/**} 同源同端口）。
     *
     * @return 不带末尾 {@code /} 的公开访客 API 基址。
     */
    private String resolveVisitorApiBaseUrl() {
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && !appUrl.isBlank()) {
            return appUrl.replaceAll("/+$", "");
        }
        return "http://localhost:8080";
    }

    /**
     * 【作用与原理】准备 1 条处于“待审核（{@code approved = false}）”状态的访客留言用于验收：
     * 独立模式直接写入 {@code stubMessages} 内存表；外部真实容器模式则通过标准 {@code HttpClient} 向 {@code jaxp-jpa}
     * 暴露的公开接口 {@code POST /api/v1/visitor/messages}（由 {@code spring/svc_visitor_jpa/.../VisitorController.java} 处理）造数入库。
     *
     * @param visitorMarker 本次用例生成的唯一访客标识字符串（形如 {@code "PW-Vanilla-Visitor-<8位UUID>"}），用于列表精准定位与公开接口断言。
     * @throws Exception 当外部 HTTP 请求发送失败或线程被中断时抛出。
     */
    private void seedPendingVisitorMessage(
            // 形参 visitorMarker：由上层 shouldCompleteVanillaAdminBrowserJourney() 生成的唯一测试访客标识
            String visitorMarker) throws Exception {
        // 独立模式：直接往内存桩塞入一条待审核面试邀约记录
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

        // 外部真实容器模式：调用真实 jaxp-jpa 单体内的公开访客接口（svc_visitor_jpa）提交一条待审核留言
        String visitorApiUrl = resolveVisitorApiBaseUrl();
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

        // 使用 Java 25 内置 HttpClient 发送匿名 JSON POST 请求
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(visitorApiUrl + "/api/v1/visitor/messages"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        // 校验运行中的 jaxp-jpa（内含 svc_visitor_jpa）成功落库并返回 200 或 201
        Assertions.assertThat(response.statusCode())
                .as("向真实 svc_visitor 提交待审核留言应返回 200/201，实际 body=%s", response.body())
                .isIn(200, 201);
    }

    /**
     * 【作用与原理】在外部真实容器模式下回查公开访客接口 {@code GET /api/v1/visitor/messages}
     * （仅返回已审核公开记录），验证后台审核通过后前台立即可见、后台删除后前台立即消失。
     *
     * @param visitorMarker   要检查的唯一访客标识字符串（来自 {@code shouldCompleteVanillaAdminBrowserJourney}）。
     * @param expectedPresent 期望是否出现在公开响应体中：{@code true} 表示审核后必须包含，{@code false} 表示删除后必须不再包含。
     * @throws Exception 当外部 HTTP 查询失败或线程被中断时抛出。
     */
    private void assertPublicVisitorApiContains(
            // 形参 visitorMarker：本次测试造出的访客唯一名称标记
            String visitorMarker,
            // 形参 expectedPresent：true 断言公开 API 已包含该留言（审核生效），false 断言已不包含（删除生效）
            boolean expectedPresent) throws Exception {
        String visitorApiUrl = resolveVisitorApiBaseUrl();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(visitorApiUrl + "/api/v1/visitor/messages"))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        // 先确保公开留言列表接口正常返回 HTTP 200
        Assertions.assertThat(response.statusCode()).isEqualTo(200);
        // 根据调用时机分别断言目标访客标记存在或已被移除
        if (expectedPresent) {
            Assertions.assertThat(response.body()).contains(visitorMarker);
        } else {
            Assertions.assertThat(response.body()).doesNotContain(visitorMarker);
        }
    }

    /**
     * 【作用与原理】安全读取指定环境变量，若未设置或仅含空白字符则返回指定的本地兜底默认值。
     *
     * @param key      要读取的操作系统环境变量名称（例如 {@code "ADMIN_USERNAME"} 或 {@code "ADMIN_PASSWORD"}）。
     * @param fallback 当环境变量未设置或为空白时使用的兜底字符串值。
     * @return 非空的环境变量值或 {@code fallback}。
     */
    private String envOrDefault(
            // 形参 key：待读取的环境变量键名
            String key,
            // 形参 fallback：环境变量缺失或为空白时的默认兜底值
            String fallback) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val;
    }
}
