// 声明本测试类所属包，与测试引导类 VisitorMybatisTestApplication 处于同一根包下以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_visitor_mybatis;

// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 完整应用上下文测试启动注解
import org.springframework.boot.test.context.SpringBootTest;
// 引入 Spring Boot 4 WebMVC 测试自动配置注解（负责注册 MockMvc）
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
// 引入 HTTP 媒体类型常量类
import org.springframework.http.MediaType;
// 引入 Spring Test Profile 激活注解
import org.springframework.test.context.ActiveProfiles;
// 引入 Spring MVC 进程内模拟 HTTP 客户端
import org.springframework.test.web.servlet.MockMvc;

// 静态引入 MockMvc HTTP DELETE / GET / PATCH / POST 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// 静态引入 JSONPath 响应体断言匹配器与 HTTP 状态码断言匹配器
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 MyBatis 访客模块 Web 接口层 MockMvc 自动化测试（{@code spring/svc_visitor_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_mybatis/VisitorControllerTest.java}）
 *
 * - 所属层级：后端访客互动域模块（MyBatis 线） -&gt; PUT 阶段离线 Web 接口集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   使用内存 {@link MockMvc} 走完完整 HTTP 请求链路：Spring MVC 路由分发 -&gt; Jackson 3 蛇形/驼峰反序列化 -&gt; {@code @Valid} 参数校验 -&gt;
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/controller/VisitorController.java}（含 {@code ScopedValue} 作用域） -&gt;
 *   {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java} -&gt;
 *   3 个 MyBatis {@code @Mapper} + H2 内存库 -&gt; {@code spring/lib_config/.../web/GlobalExceptionHandler.java} 统一错误包装与蛇形 JSON 响应。
 * - 【对比学习】
 *   全部请求路径与断言与对照组 {@code spring/svc_visitor_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_visitor_jpa/VisitorControllerTest.java} 100% 一致。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整纯 MyBatis 测试上下文，串联 Controller、Service、Mapper、Liquibase 与 GlobalExceptionHandler。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：自动配置并注册 `MockMvc` 客户端，在内存中直接模拟 HTTP 请求；
//   等效替代为手工注入 `WebApplicationContext` 后通过 `MockMvcBuilders` 创建。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `spring/svc_visitor_mybatis/vmodel/d_put/resources/application-test.yml`，
//   切换为随机隔离 H2 内存库并将每分钟限流压低为 3 次；等效替代为 `@SpringBootTest(properties = "spring.profiles.active=test")`。
@ActiveProfiles("test")
class VisitorControllerTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入由 `@AutoConfigureMockMvc` 自动注册的 `MockMvc` Bean。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、访客留言查询、提交（含 X-Trace-Id）、审核、删除与异常拦截验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为自动化测试用例，验证公开已审核留言接口返回蛇形 JSON 与种子数据。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证 `GET /api/v1/visitor/messages`。
    @DisplayName("GET /api/v1/visitor/messages 应返回已审核公开留言的蛇形 JSON 列表")
    void shouldReturnApprovedMessages() throws Exception {
        // 发起 GET 公开留言列表请求，预期仅返回 `approved=true` 的种子记录（Alex Chen）
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].visitor_name").value("Alex Chen"))
                .andExpect(jsonPath("$.data[0].approved").value(true));
    }

    // 【注解】@Test（来自 JUnit 5）：验证 POST 提交留言（携带 `X-Trace-Id` 与 `X-Forwarded-For`）、PATCH 审核通过与 DELETE 删除闭环。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证访客留言三大写接口及 `trace_id` 原样透传。
    @DisplayName("完整流程：POST 提交（携带 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言")
    void shouldSubmitApproveAndDeleteViaHttpApi() throws Exception {
        // 1. 构造蛇形字段 JSON 请求体，同时验证 `CreateVisitorMessageRequest` 上的 `@JsonAlias` 兼容蛇形键名
        String payload = """
                {
                  "visitor_name": "Haruto Sato",
                  "company": "Sakura Cloud",
                  "role": "Hiring Manager",
                  "contact": "haruto@sakuracloud.jp",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "通过 MockMvc 验证 MyBatis 版访客留言完整 HTTP 接口流程"
                }
                """;

        // 发起 POST 提交并断言 `trace_id` 与请求头一致、初始状态为 `approved=false`（先审后展示）
        String responseBody = mockMvc.perform(post("/api/v1/visitor/messages")
                        .header("X-Trace-Id", "mvc-mybatis-trace-001")
                        .header("X-Forwarded-For", "198.51.100.20")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.trace_id").value("mvc-mybatis-trace-001"))
                .andExpect(jsonPath("$.data.visitor_name").value("Haruto Sato"))
                .andExpect(jsonPath("$.data.message_type").value("INTERVIEW_INVITE"))
                .andExpect(jsonPath("$.data.approved").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 从响应 JSON 提取 MyBatis 回填的自增主键 ID
        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. 发起 PATCH 审核通过，断言返回对象中 `approved` 变为 `true`
        mockMvc.perform(patch("/api/v1/visitor/messages/" + idStr + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.approved").value(true));

        // 3. 发起 DELETE 删除刚才创建的测试留言，保持测试库整洁
        mockMvc.perform(delete("/api/v1/visitor/messages/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：验证纯空白必填字段触发 `@Valid` 参数校验并由 `GlobalExceptionHandler` 返回 HTTP 400。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证非法空白留言请求体返回 400。
    @DisplayName("POST /api/v1/visitor/messages 传入空白必填字段应返回 400 统一错误响应")
    void shouldRejectInvalidMessagePayload() throws Exception {
        // 构造姓名纯空格、正文为空串的非法 JSON
        String invalidBody = """
                {
                  "visitor_name": "   ",
                  "content": ""
                }
                """;

        // 发起 POST 并断言被入口 `@Valid` 拦截返回 HTTP 400
        mockMvc.perform(post("/api/v1/visitor/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // 【注解】@Test（来自 JUnit 5）：验证审核不存在的留言 ID 时 `approveById` 返回 0 行并由全局异常处理器转为 HTTP 404。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证不存在主键返回 404 统一错误响应。
    @DisplayName("PATCH /api/v1/visitor/messages/{id}/approve 对不存在留言应返回 404 统一错误响应")
    void shouldReturn404WhenApprovingUnknownMessage() throws Exception {
        // 使用不存在的主键 999999 发起审核请求，断言返回 HTTP 404 与业务码 404
        mockMvc.perform(patch("/api/v1/visitor/messages/999999/approve"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // =========================================================================
    // 【分区】二、项目作品原子点赞、原子浏览与统计榜单接口验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证新作品首次点赞建行、再次浏览原子加一以及统计榜单接口的蛇形 JSON 输出。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证作品统计全部 3 个接口。
    @DisplayName("项目互动统计接口：POST 点赞与浏览递增 + GET 查询统计榜单")
    void shouldLikeViewAndListStatsViaHttpApi() throws Exception {
        // 1. 对全新作品 slug 执行首次点赞，断言自动建行并返回 like_count=1, view_count=0
        mockMvc.perform(post("/api/v1/visitor/stats/mvc-mybatis-project/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.project_slug").value("mvc-mybatis-project"))
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(0));

        // 2. 对同一作品执行浏览递增，断言已有行原子更新为 like_count=1, view_count=1
        mockMvc.perform(post("/api/v1/visitor/stats/mvc-mybatis-project/view"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(1));

        // 3. 查询全量作品统计榜单，断言返回数组结构
        mockMvc.perform(get("/api/v1/visitor/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }

    // =========================================================================
    // 【分区】三、入站 CloudEvent 推送控制器（首次消费 + 幂等重复跳过）与边界分支验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证 VisitorEventPushController 首次消费返回 PROCESSED，重复 event.id 返回 DUPLICATE_IGNORED。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例覆盖多云 HTTP Push 回调与幂等去重逻辑。
    @DisplayName("POST /internal/events/visitor-invite 应完成首次消费并对重复 eventId 幂等跳过")
    void shouldProcessAndDeduplicateVisitorInvitePush() throws Exception {
        // 构造一条标准 CloudEvents 1.0 JSON 报文模拟本地直推或云端回调
        String eventJson = """
                {
                  "specversion": "1.0",
                  "id": "evt-visitor-mybatis-dup-001",
                  "source": "/svc-visitor-mybatis",
                  "type": "me.eneisyou.visitor.invite.created",
                  "traceid": "trace-push-mybatis-01",
                  "data": {"messageId": 1}
                }
                """;

        // 1. 首次投递：应返回 status=PROCESSED 且原样回传 trace_id
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.trace_id").value("trace-push-mybatis-01"))
                .andExpect(jsonPath("$.data.status").value("PROCESSED"));

        // 2. 使用完全相同的 event.id 二次投递：应命中幂等守卫返回 status=DUPLICATE_IGNORED
        mockMvc.perform(post("/internal/events/visitor-invite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(eventJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.status").value("DUPLICATE_IGNORED"));
    }

    // 【注解】@Test（来自 JUnit 5）：覆盖删除 404、已存在行点赞递增、新作品首次浏览建行、空白消息类型与空白来源标识分支。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例补齐访客服务与控制器剩余异常和默认值分支。
    @DisplayName("访客接口应覆盖删除 404、缺省 message_type、首次浏览建行与已有作品点赞递增分支")
    void shouldCoverVisitorMybatisEdgeBranches() throws Exception {
        // 1. 删除不存在的留言 ID 应返回 404
        mockMvc.perform(delete("/api/v1/visitor/messages/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));

        // 2. 提交仅含必填字段的留言（message_type / company / role / contact 缺失且无 X-Trace-Id 与 X-Forwarded-For）
        String minimalBody = """
                {
                  "visitor_name": "Kenji Tanaka",
                  "company": "   ",
                  "message_type": "   ",
                  "content": "验证空白可选字段与缺省 GUESTBOOK 类型归一化逻辑"
                }
                """;
        String resp = mockMvc.perform(post("/api/v1/visitor/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(minimalBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.message_type").value("GUESTBOOK"))
                .andReturn().getResponse().getContentAsString();
        String idStr = resp.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");
        // 删除临时留言避免污染种子数据
        mockMvc.perform(delete("/api/v1/visitor/messages/" + idStr))
                .andExpect(status().isOk());

        // 3. 新作品先浏览（触发首次建行 like_count=0, view_count=1），再点赞（触发已有行原子加 1）
        mockMvc.perform(post("/api/v1/visitor/stats/view-first-mybatis/view"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.like_count").value(0))
                .andExpect(jsonPath("$.data.view_count").value(1));
        mockMvc.perform(post("/api/v1/visitor/stats/view-first-mybatis/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(1));

        // 4. 传入纯空白 slug 触发 normalizeSlug 校验并返回 400
        mockMvc.perform(post("/api/v1/visitor/stats/   /like"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }
}
