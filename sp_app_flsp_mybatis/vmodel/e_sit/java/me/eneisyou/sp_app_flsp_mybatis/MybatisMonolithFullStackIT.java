// 声明集成测试类所属包路径，遵循 Maven 标准 *IT.java 命名约定，由根 pom.xml 的 maven-failsafe-plugin 执行
package me.eneisyou.sp_app_flsp_mybatis;

// 导入 Servlet Filter 与 Cookie，用于在 MockMvc 中真实挂接 Spring Session Data Redis 过滤器并传递 SESSION Cookie
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
// 导入 AssertJ 断言工具，用于验证真实 Redis 中落盘的缓存键、会话键与快照内容
import org.assertj.core.api.Assertions;
// 导入 JUnit 5 @BeforeEach，在用例执行前装配挂载真实 Spring Session + 双安全链的 MockMvc
import org.junit.jupiter.api.BeforeEach;
// 导入 JUnit 5 @DisplayName，指定易读的中文集成测试说明
import org.junit.jupiter.api.DisplayName;
// 导入 JUnit 5 @Test，标记真容器全栈 ITb 验收用例
import org.junit.jupiter.api.Test;
// 导入 Spring @Autowired 与 @Qualifier，注入单体测试上下文、真实 Redis 操作模板与 Spring Session 过滤器
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
// 导入 @SpringBootTest，引导 FlspMybatisApplication 启动全栈真实单体上下文（不激活 test Profile，直连真容器）
import org.springframework.boot.test.context.SpringBootTest;
// 导入 Spring Boot Testcontainers @ServiceConnection，自动把 POSTGRES 容器 JDBC URL/账密注册到 Spring 数据源
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
// 导入 StringRedisTemplate，用于在断言阶段直接检查真实 Redis 容器中生成的键与快照字符串
import org.springframework.data.redis.core.StringRedisTemplate;
// 导入 MediaType 常量，指定 JSON 请求正文类型
import org.springframework.http.MediaType;
// 导入 DynamicPropertyRegistry，用于在容器启动后动态注册随机映射端口对应的 Spring 配置属性
import org.springframework.test.context.DynamicPropertyRegistry;
// 导入 @DynamicPropertySource，声明静态属性注册回调方法
import org.springframework.test.context.DynamicPropertySource;
// 导入 MockMvc 及结果/构建器类
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
// 导入 WebApplicationContext，表示当前运行的单体 Spring Web 容器
import org.springframework.web.context.WebApplicationContext;
// 导入 Testcontainers 通用容器类（用于拉起官方 redis:7-alpine）
import org.testcontainers.containers.GenericContainer;
// 导入 Testcontainers PostgreSQL 专用容器类（用于拉起官方 postgres:17-alpine）
import org.testcontainers.containers.PostgreSQLContainer;
// 导入 @Container，把静态容器生命周期绑定到 JUnit 5 测试类起止
import org.testcontainers.junit.jupiter.Container;
// 导入 @Testcontainers，激活 Testcontainers JUnit 5 自动启停扩展
import org.testcontainers.junit.jupiter.Testcontainers;
// 导入 DockerImageName，用于以类型安全方式解析镜像名 redis:7-alpine
import org.testcontainers.utility.DockerImageName;

// 导入 List、Set 及正则工具，用于从 Set-Cookie 头与登录 HTML 中提取真实 SESSION Cookie 和 _csrf 令牌
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 静态导入 Hamcrest 匹配器
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
// 静态导入 Spring Security MockMvc 配置工具
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
// 静态导入 MockMvc 请求构造器与断言器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】MyBatis 路线模块化单体全栈真容器 ITb 测试（{@code sp_app_flsp_mybatis/vmodel/e_sit/java/me/eneisyou/sp_app_flsp_mybatis/MybatisMonolithFullStackIT.java}）
 *
 * - 所属层级：SIT 阶段外部结合测试（ITb），由 {@code .github/workflows/sit.yml} 的并行任务 {@code backend-sit-mybatis} 通过
 *   Maven Failsafe 执行（{@code ./mvnw -pl sp_app_flsp_mybatis failsafe:integration-test failsafe:verify -Djacoco.skip=true}）。
 * - 【作用与原理】
 *   自动通过 Testcontainers 拉起真实 {@code postgres:17-alpine} 与 {@code redis:7-alpine} 临时容器，不激活 H2 测试 Profile，
 *   使用真实生产配置 {@code sp_app_flsp_mybatis/src/main/resources/application.yml} 一次性端到端验收 MyBatis / VT / Vendor 全栈：
 *   1. Liquibase 在真实 PostgreSQL 17 上建好 {@code twin}、{@code resume}、{@code visitor} 三个 Schema 并灌入种子数据；
 *   2. {@code GET /api/v1/resume/bundle} 经 MyBatis 4.0.1 查库并触发 {@code @Cacheable} 写入真实 Redis 声明式缓存（{@code flsp:cache:*}）；
 *   3. {@code POST /api/v1/twin/chat} 由 {@code sp_svc_twin_vt} 通过同进程 {@code ResumeModuleApi} 拉取简历，把对话快照写入真实 Redis
 *      （{@code twin:session:it-mybatis-session}）并校验 Java 25 {@code ScopedValue} 透传的 {@code X-Trace-Id}；
 *   4. {@code POST /admin/login} 经 Vendor 管理台表单认证与 Spring Session Data Redis 把登录态写入真实 Redis（{@code flsp:session:*}）；
 *   5. {@code POST /internal/events/visitor-invite} 验证 {@code sp_lib_config/.../messaging/EventPushGuard.java} 验签（无令牌 401、
 *      合法令牌 200）以及相同 CloudEvent ID 重复投递时的幂等去重（再次返回 200）。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   - 实际效果：使用主配置文件 application.yml 启动完整 MyBatis 单体上下文，所有缓存、Session、Liquibase 与 MyBatis Mapper 全部真实运行。
//   - 等效写法：无替代切片注解，ITb 全栈测试必须启动完整单体应用上下文。
//   - 选择原因：真实模拟容器在 Cloud Run 连 Cloud SQL + Memorystore Redis 的完整运行行为。
@SpringBootTest
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：
//   - 实际效果：扫描本类中所有标注 @Container 的字段，在 Spring 上下文初始化前先拉起 PostgreSQL 17 与 Redis 7 容器，测试结束后自动清理容器。
//   - 等效写法：可手动在 @BeforeAll/@AfterAll 调用 container.start()/stop()，或依赖外部 docker compose。
//   - 选择原因：声明式托管容器生命周期，零人工清理负担，本地与 CI Runner 均可开箱即跑。
@Testcontainers
class MybatisMonolithFullStackIT {

    // 【注解】@Container（来自 Testcontainers）：声明由 JUnit 5 扩展托管生命周期的静态容器（全测试类复用 1 个实例）。
    // 【注解】@ServiceConnection（来自 Spring Boot Testcontainers）：
    //   - 实际效果：自动识别 PostgreSQLContainer 并构造 JdbcConnectionDetails Bean，免去在 @DynamicPropertySource 手写 datasource url/username/password。
    //   - 等效写法：在下方 @DynamicPropertySource 中手动调用 registry.add("spring.datasource.url", POSTGRES::getJdbcUrl) 等三项。
    //   - 选择原因：Spring Boot 3.1+/4 官方推荐的声明式测试容器连接绑定方式。
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            // 与生产及 docker-compose.yml 保持一致的库名与账号
            .withDatabaseName("eneisyou_db")
            .withUsername("eneisyou")
            .withPassword("eneisyou_it_pass");

    // 【注解】@Container（来自 Testcontainers）：拉起真实 Redis 7 临时容器，验证缓存 + AI 会话 + Spring Session 三合一落盘。
    // 【注解】@SuppressWarnings("resource")（来自 JDK）：抑制编译器对未放入 try-with-resources 的静态容器字段发出资源泄漏误报
    //   （容器实际由 @Testcontainers 扩展在测试结束时自动关闭并经 Ryuk 回收）。
    @Container
    @SuppressWarnings("resource")
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            // 暴露容器内默认 Redis 6379 端口，Testcontainers 会将其映射到宿主机随机可用端口防冲突
            .withExposedPorts(6379);

    /**
     * 【作用与原理】在 {@code REDIS} 容器启动并拿到随机宿主机映射端口后、Spring 上下文刷新前，
     * 把真实 Redis 地址与本次 ITb 专用的消息回调令牌动态注入 Spring Environment。
     *
     * @param registry 由 Spring Test 框架（{@code DynamicPropertyContextCustomizer}）自动传入的动态属性注册器
     *                 {@link DynamicPropertyRegistry}，用于延迟求值并覆写 {@code application.yml} 中的占位配置。
     */
    // 【注解】@DynamicPropertySource（来自 Spring Test）：
    //   - 实际效果：在 Testcontainers 容器启动完成后、Spring 容器创建 Bean 之前回调本静态方法，动态覆盖 Redis 主机端口与测试参数。
    //   - 等效写法：若引入了支持 Redis 的专门容器子类也可使用 @ServiceConnection(name = "redis")，但 GenericContainer 更通用且便于一并覆写业务开关。
    //   - 选择原因：把 Redis 映射地址与本次 ITb 专用的 push-token 集中在一个入口配置，清晰明了。
    @DynamicPropertySource
    static void registerRedisAndMessagingProperties(
            // 形参 registry：Spring Test 框架传入的动态属性注册表，用于覆写测试容器运行期地址与开关
            DynamicPropertyRegistry registry) {
        // 注入 Testcontainers 随机映射后的 Redis 宿主机地址与端口
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        // 显式锁定使用真实 Redis 缓存与 AI Redis 会话存储
        registry.add("spring.cache.type", () -> "redis");
        registry.add("me.eneisyou.sp-svc-twin.redis-enabled", () -> "true");
        // 使用本地消息模式并设定本次 ITb 专用验签密钥，供下方测试 EventPushGuard 401/200 拦截
        registry.add("me.eneisyou.sp-lib-config.messaging.provider", () -> "local");
        registry.add("me.eneisyou.sp-lib-config.messaging.push-token", () -> "it-mybatis-push-token");
    }

    // 注入运行中的完整 MyBatis 单体 Web 上下文
    @Autowired
    private WebApplicationContext context;

    // 注入连接至真实 Testcontainers Redis 7 容器的 StringRedisTemplate，用于直接核对写入的键与值
    @Autowired
    private StringRedisTemplate redisTemplate;

    // 注入 Spring Session Data Redis 核心过滤器，确保 MockMvc 请求像真实 Tomcat 一样把 HTTP Session 读写到 Redis
    @Autowired
    @Qualifier("springSessionRepositoryFilter")
    private Filter springSessionRepositoryFilter;

    // 挂载了 Spring Session + 双安全过滤链的 MockMvc 客户端
    private MockMvc mockMvc;

    // 提取 Thymeleaf 登录表单隐藏域 _csrf 令牌值的正则
    private static final Pattern CSRF_INPUT_PATTERN = Pattern.compile("name=\"_csrf\"[^>]*?value=\"([^\"]+)\"");
    // 提取 Spring Session 下发 Set-Cookie 中 SESSION Cookie 值的正则
    private static final Pattern SESSION_COOKIE_PATTERN = Pattern.compile("SESSION=([^;]+)");

    // 【注解】@BeforeEach（来自 JUnit 5）：用例执行前构建先过 Spring Session 再过安全过滤链的 MockMvc。
    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSessionRepositoryFilter)
                .apply(springSecurity())
                .build();
    }

    // 【注解】@Test（来自 JUnit 5）：在真实 PostgreSQL 17 + Redis 7 容器上跑通全部 5 项全栈结合验收断言。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 MyBatis 双 Schema、Redis 三合一与 CloudEvent 验签幂等。
    @DisplayName("MyBatis 全栈真容器 ITb：双 Schema、Redis 三合一（缓存/AI 会话/Spring Session）与 CloudEvent 验签")
    void shouldRunMybatisMonolithAgainstRealPostgresAndRedis() throws Exception {
        // 1. 验证 MyBatis 从真实 PostgreSQL 17（resume Schema）查出简历包，并触发 @Cacheable 写入 Redis 键 flsp:cache:*
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.projects").isNotEmpty());

        Set<String> cacheKeys = redisTemplate.keys("flsp:cache:*");
        Assertions.assertThat(cacheKeys).as("Redis 应写入简历聚合缓存键").isNotEmpty();

        // 2. 验证 sp_svc_twin_vt 通过同进程 ResumeModuleApi 回答提问，并在真实 Redis 落盘包含 X-Trace-Id 的会话快照
        mockMvc.perform(post("/api/v1/twin/chat")
                        .header("X-Trace-Id", "it-vt-trace-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "介绍一下你的 Java 25 和 Flutter Web 经验",
                                  "contact": "it-mybatis-session"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tools_used", hasItem("resume_module_api.get_bundle")));

        String twinSnapshot = redisTemplate.opsForValue().get("twin:session:it-mybatis-session");
        Assertions.assertThat(twinSnapshot)
                .as("Redis 应持久化 AI 数字分身会话快照并保留 ScopedValue 链路号")
                .isNotBlank()
                .contains("it-vt-trace-001");

        // 3. 验证 Vendor 管理台真实表单登录链路：先 GET /admin/login 拿到 Redis 会话与 _csrf 令牌，再提交登录，
        //    确认 Spring Session Data Redis 把认证后的登录态写入 flsp:session:*，且凭 SESSION Cookie 可访问 /admin
        MvcResult loginPageResult = mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andReturn();
        String csrfToken = extractCsrfToken(loginPageResult.getResponse().getContentAsString());
        Cookie preLoginSessionCookie = extractSessionCookie(loginPageResult.getResponse().getHeaders("Set-Cookie"));

        MvcResult loginResult = mockMvc.perform(post("/admin/login")
                        .cookie(preLoginSessionCookie)
                        .param("_csrf", csrfToken)
                        .param("username", "admin")
                        .param("password", "admin2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();

        Cookie authSessionCookie = extractSessionCookie(loginResult.getResponse().getHeaders("Set-Cookie"));
        Set<String> sessionKeys = redisTemplate.keys("flsp:session:*");
        Assertions.assertThat(sessionKeys).as("Spring Session Data Redis 应把管理台登录态写入 Redis").isNotEmpty();

        mockMvc.perform(get("/admin").cookie(authSessionCookie))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")));

        // 4. 构造标准 CloudEvents 1.0 访客面试邀约回调报文，测试 EventPushGuard 验签与消费端幂等去重
        String cloudEventBody = """
                {
                  "specversion": "1.0",
                  "id": "it-evt-mybatis-invite-001",
                  "source": "/sp-app-flsp-mybatis/visitor",
                  "type": "me.eneisyou.visitor.invite.created",
                  "time": "2026-12-13T12:00:00Z",
                  "datacontenttype": "application/json",
                  "data": {
                    "message_id": 101,
                    "visitor_name": "HR 面试官",
                    "company": "Tokyo Tech",
                    "message_type": "INTERVIEW_INVITE"
                  }
                }
                """;

        // 4a. 缺失 token 时必须被 EventPushGuard 拦截返回 401 Unauthorized
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isUnauthorized());

        // 4b. 携带匹配上方 @DynamicPropertySource 配置的合法 token 首次投递应成功处理并返回 200
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .param("token", "it-mybatis-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isOk());

        // 4c. 携带相同 CloudEvent id 重复投递（模拟 Pub/Sub 至少一次重试）应触发幂等去重并安全返回 200
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .param("token", "it-mybatis-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isOk());
    }

    private static String extractCsrfToken(String html) {
        Matcher matcher = CSRF_INPUT_PATTERN.matcher(html);
        Assertions.assertThat(matcher.find()).as("登录页 HTML 应包含 Thymeleaf 自动生成的 _csrf 隐藏域").isTrue();
        return matcher.group(1);
    }

    private static Cookie extractSessionCookie(List<String> setCookieHeaders) {
        for (String header : setCookieHeaders) {
            Matcher matcher = SESSION_COOKIE_PATTERN.matcher(header);
            if (matcher.find()) {
                return new Cookie("SESSION", matcher.group(1));
            }
        }
        throw new AssertionError("响应 Set-Cookie 头中未找到 Spring Session 的 SESSION Cookie: " + setCookieHeaders);
    }
}
