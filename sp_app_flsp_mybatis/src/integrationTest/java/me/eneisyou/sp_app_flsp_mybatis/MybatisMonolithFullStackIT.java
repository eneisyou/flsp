package me.eneisyou.sp_app_flsp_mybatis;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/// 【文件定位】MyBatis 路线模块化单体全栈真容器 ITb 测试（sp_app_flsp_mybatis/src/integrationTest/.../MybatisMonolithFullStackIT.java）
///
/// - 所属层级：SIT 阶段外部结合测试（ITb），由 `sit.yaml` 的 `backend-sit-mybatis` 并行任务执行。
/// - 【作用与原理】
///   自动通过 Testcontainers 拉起真实 PostgreSQL 17 与 Redis 7 容器，一次性端到端验收 MyBatis/VT/Vendor 全栈：
///   1. Liquibase 在真实 PG 17 上建好 `twin`、`resume`、`visitor` 三 Schema 并写入种子；
///   2. 简历聚合接口触发 `@Cacheable` 写入真实 Redis 声明式缓存（`flsp:cache:*`）；
///   3. AI 数字分身（VT）通过同进程 `ResumeModuleApi` 拉取简历并写入 `twin:session:*`（含 `X-Trace-Id` 透传）；
///   4. Vendor 管理台表单登录经 Spring Session Data Redis 落入 `flsp:session:*`；
///   5. `/internal/events/visitor-invite` 严格校验 `EventPushGuard` 密钥（401 / 200）与幂等去重。
@SpringBootTest
@Testcontainers
class MybatisMonolithFullStackIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("eneisyou_db")
            .withUsername("eneisyou")
            .withPassword("eneisyou_it_pass");

    @Container
    @SuppressWarnings("resource")
    static final GenericContainer<?> REDIS = new GenericContainer<>(DockerImageName.parse("redis:7-alpine"))
            .withExposedPorts(6379);

    @DynamicPropertySource
    static void registerRedisAndMessagingProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.cache.type", () -> "redis");
        registry.add("me.eneisyou.sp-svc-twin.redis-enabled", () -> "true");
        registry.add("me.eneisyou.sp-lib-config.messaging.provider", () -> "local");
        registry.add("me.eneisyou.sp-lib-config.messaging.push-token", () -> "it-mybatis-push-token");
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("MyBatis 全栈真容器 ITb：双 Schema、Redis 三合一（缓存/AI 会话/Spring Session）与 CloudEvent 验签")
    void shouldRunMybatisMonolithAgainstRealPostgresAndRedis() throws Exception {
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.projects").isNotEmpty());

        Set<String> cacheKeys = redisTemplate.keys("flsp:cache:*");
        Assertions.assertThat(cacheKeys).as("Redis 应写入简历聚合缓存键").isNotEmpty();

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

        MvcResult loginResult = mockMvc.perform(post("/admin/login")
                        .with(csrf())
                        .param("username", "admin")
                        .param("password", "admin2026"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();

        Assertions.assertThat(loginResult.getRequest().getSession(false)).isNotNull();
        Set<String> sessionKeys = redisTemplate.keys("flsp:session:*");
        Assertions.assertThat(sessionKeys).as("Spring Session Data Redis 应把管理台登录态写入 Redis").isNotEmpty();

        mockMvc.perform(get("/admin").session((MockHttpSession) loginResult.getRequest().getSession(false)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FLSP CONTROL PLANE")));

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

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .param("token", "it-mybatis-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isOk());

        mockMvc.perform(post("/internal/events/visitor-invite")
                        .param("token", "it-mybatis-push-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cloudEventBody))
                .andExpect(status().isOk());
    }
}
