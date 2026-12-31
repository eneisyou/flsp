// 声明集成测试类所属包路径，遵循 Maven 标准 *IT.java 命名约定，由根 pom.xml 的 maven-failsafe-plugin 执行
package me.eneisyou.sp_app_flsp_jpa;

// 导入 Servlet Filter 与 Cookie，用于在 MockMvc 中真实挂接 Spring Session Data Redis 过滤器并传递 SESSION Cookie
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
// 导入 AssertJ 断言工具，用于验证真实 Redis 中落盘的缓存键、AI 会话与 Spring Session 键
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
// 导入 @SpringBootTest，引导 FlspJpaApplication 启动全栈真实单体上下文（不激活 test Profile，直连真容器并开启 Hibernate validate）
import org.springframework.boot.test.context.SpringBootTest;
// 导入 Spring Boot Testcontainers @ServiceConnection，自动把 POSTGRES 容器 JDBC URL/账密注册到 Spring 数据源
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
// 导入 StringRedisTemplate，用于在断言阶段直接核对真实 Redis 容器中生成的键与快照内容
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
// 导入 DockerImageName，用于解析镜像名 redis:7-alpine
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
 * 【文件定位】JPA 路线模块化单体全栈真容器 ITb 测试（{@code sp_app_flsp_jpa/vmodel/e_sit/java/me/eneisyou/sp_app_flsp_jpa/JpaMonolithFullStackIT.java}）
 *
 * - 所属层级：SIT 阶段外部结合测试（ITb），由 {@code .github/workflows/sit.yml} 的并行任务 {@code backend-sit-jpa} 通过
 *   Maven Failsafe 执行（{@code ./mvnw -pl sp_app_flsp_jpa failsafe:integration-test failsafe:verify -Djacoco.skip=true}）。
 * - 【作用与原理】
 *   自动通过 Testcontainers 拉起真实 {@code postgres:17-alpine} 与 {@code redis:7-alpine} 临时容器，不激活 H2 测试 Profile，
 *   使用真实生产配置 {@code sp_app_flsp_jpa/src/main/resources/application.yml} 一次性端到端验收 JPA / Resilience4j / Vanilla 全栈：
 *   1. Liquibase 在真实 PostgreSQL 17 上建好 {@code twin}、{@code resume}、{@code visitor} 三个 Schema 并灌入种子，
 *      紧接着由 Hibernate 7 执行 {@code ddl-auto: validate} 强校验所有 {@code @Entity} 与真实表结构 100% 匹配；
 *   2. {@code GET /api/v1/resume/bundle} 经 Spring Data JPA 查库并触发 {@code @Cacheable} 写入真实 Redis 声明式缓存（{@code flsp:cache:*}）；
 *   3. {@code POST /api/v1/twin/chat} 由 {@code sp_svc_twin_r4j} 通过同进程 {@code ResumeModuleApi} 拉取简历并把会话快照写入真实 Redis（{@code twin:session:it-jpa-session}）；
 *   4. {@code POST /admin/login} 经 Vanilla 管理台表单认证与 Spring Session Data Redis 把登录态写入真实 Redis（{@code flsp:session:*}）；
 *   5. {@code POST /internal/events/visitor-invite} 验证 {@code sp_lib_config/.../messaging/EventPushGuard.java} 验签（无令牌 401、
 *      合法令牌 200）以及相同 CloudEvent ID 重复投递时的幂等去重（再次返回 200）。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   - 实际效果：使用主配置文件 application.yml 启动完整 JPA 单体上下文，Hibernate ddl-auto: validate、Redis 缓存与 Spring Session 全部真实生效。
//   - 等效写法：无替代切片注解，ITb 全栈测试必须启动完整单体应用上下文。
//   - 选择原因：真实模拟容器在阿里云 FC 3.0 直连 RDS PostgreSQL 17 + Tair Redis 的完整运行行为。
@SpringBootTest
// 【注解】@Testcontainers（来自 Testcontainers JUnit 5）：
//   - 实际效果：自动在 Spring 上下文初始化前拉起 PostgreSQL 17 与 Redis 7 容器，测试结束后自动销毁容器。
//   - 等效写法：手工 @BeforeAll/@AfterAll 启停容器或依赖外部 docker compose。
//   - 选择原因：容器生命周期全自动托管，本地与 CI Runner 均可零人工清理运行。
@Testcontainers
class JpaMonolithFullStackIT {

    // 【注解】@Container（来自 Testcontainers）：声明全类复用的静态 PostgreSQL 17 临时容器。
    // 【注解】@ServiceConnection（来自 Spring Boot Testcontainers）：
    //   - 实际效果：自动将 POSTGRES 容器的动态 JDBC URL/账号/密码注册为 Spring JdbcConnectionDetails Bean。
    //   - 等效写法：在下方 @DynamicPropertySource 中手工写三行 registry.add("spring.datasource.*", ...)。
    //   - 选择原因：Spring Boot 4 官方推荐的声明式测试容器绑定方式，更简洁不易拼错。
    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            // 与生产及 docker-compose.yml 保持一致的库名与账号
            .withDatabaseName("eneisyou_db")
            .withUsername("eneisyou")
            .withPassword("eneisyou_it_pass");

    // 【注解】@Container（来自 Testcontainers）：拉起真实 Redis 7 临时容器，验证缓存 + AI 会话 + Spring Session 三合一。
    // 【注解】@SuppressWarnings("resource")（来自 JDK）：抑制编译器对未写在 try-with-resources 中的静态容器字段的误报
    //   （容器由 @Testcontainers 扩展与 Ryuk 在测试结束时自动回收）。
    @Container
    @SuppressWarnings("resource")
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            // 暴露容器内 Redis 默认 6379 端口并映射到宿主机随机可用端口
            .withExposedPorts(6379);

    /**
     * 【作用与原理】在 {@code REDIS} 容器启动拿到随机宿主机映射端口后、Spring 上下文刷新前，
     * 动态注入真实 Redis 连接地址及本次 ITb 专用的消息回调验签令牌。
     *
     * @param registry 由 Spring Test 框架（{@code DynamicPropertyContextCustomizer}）自动传入的动态属性注册器
     *                 {@link DynamicPropertyRegistry}，用于延迟求值并覆写 {@code application.yml} 中的占位配置。
     */
    // 【注解】@DynamicPropertySource（来自 Spring Test）：
    //   - 实际效果：在 Testcontainers 容器启动就绪后回调本静态方法，动态覆盖 Redis 主机端口与测试参数。
    //   - 等效写法：引入专用 RedisContainer 子类并配 @ServiceConnection。
    //   - 选择原因：与 MybatisMonolithFullStackIT 保持完全对称，同时在一个入口集中设置 Redis 地址与 push-token。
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
        registry.add("me.eneisyou.sp-lib-config.messaging.push-token", () -> "it-jpa-push-token");
    }

    // 注入运行中的完整 JPA 单体 Web 上下文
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
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 Hibernate validate、Redis 三合一与 CloudEvent 验签幂等。
    @DisplayName("JPA 全栈真容器 ITb：Hibernate validate、Redis 三合一（缓存/AI 会话/Spring Session）与 CloudEvent 验签")
    void shouldRunJpaMonolithAgainstRealPostgresAndRedis() throws Exception {
        // 1. 验证 Spring Data JPA 从真实 PostgreSQL 17（resume Schema）查出简历包，并触发 @Cacheable 写入 Redis 键 flsp:cache:*
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.projects").isNotEmpty());

        Set<String> cacheKeys = redisTemplate.keys("flsp:cache:*");
        Assertions.assertThat(cacheKeys).as("Redis 应写入简历聚合缓存键").isNotEmpty();

        // 2. 验证 sp_svc_twin_r4j 通过同进程 ResumeModuleApi 回答提问，并在真实 Redis 持久化对话快照
        mockMvc.perform(post("/api/v1/twin/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "question": "介绍一下你的 Java 25 和 Flutter Web 经验",
                                  "contact": "it-jpa-session"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.tools_used", hasItem("resume_module_api.get_bundle")));

        Assertions.assertThat(redisTemplate.opsForValue().get("twin:session:it-jpa-session"))
                .as("Redis 应持久化 AI 数字分身会话快照")
                .isNotBlank();

        // 3. 验证 Vanilla 管理台真实表单登录链路：先 GET /admin/login 拿到 Redis 会话与 _csrf 令牌，再提交登录，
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
                  "id": "it-evt-jpa-invite-001",
                  "source": "/sp-app-flsp-jpa/visitor",
                  "type": "me.eneisyou.visitor.invite.created",
                  "time": "2026-12-13T12:00:00Z",
                  "datacontenttype": "application/json",
                  "data": {
                    "message_id": 202,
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
                        .param("token", "it-jpa-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isOk());

        // 4c. 携带相同 CloudEvent id 重复投递（模拟 EventBridge 至少一次重试）应触发幂等去重并安全返回 200
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .param("token", "it-jpa-push-token")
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
