package me.eneisyou.sp_svc_visitor_jpa;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】{@code sp_svc_visitor_jpa} Web 接口层 MockMvc 集成测试（sp_svc_visitor_jpa/.../VisitorControllerTest.java）
 * <p>
 * - 所属层级：微服务 Web 接入层自动化集成测试。
 * - 【作用与原理】
 *   在不占用真实 8082 网络端口的情况下，通过 {@link MockMvc} 将模拟 HTTP 请求送入完整的 Spring MVC 处理链，
 *   端到端验证 URL 路由、蛇形 JSON 字段反序列化与输出、{@code X-Trace-Id} 原样传递、{@code @Valid} 参数校验拦截（400）、
 *   {@code GlobalExceptionHandler} 不存在资源错误包装（404），以及点赞浏览接口的完整返回格式。
 * - 【依赖来源】
 *   {@link MockMvc} 由类顶部的 {@code @AutoConfigureMockMvc}（Spring Boot 4 位于 {@code org.springframework.boot.webmvc.test.autoconfigure} 包下）
 *   自动装配进测试 Spring 容器，再由 {@code @Autowired} 注入本测试类。
 * - 【对比学习】
 *   本测试类中的全部请求路径、状态码和 JSON 字段断言与 {@code sp_svc_visitor_mybatis} 的控制器测试保持完全一致，
 *   用自动化测试保证纯 JPA 版与纯 MyBatis 版对外 HTTP 接口行为零差异。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整的 `sp_svc_visitor_jpa` 应用上下文，串联控制器、业务层、
//   JPA 仓储、公共库 `GlobalExceptionHandler` 以及 H2 内存测试库。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMvc Test）：向测试容器自动注册 `MockMvc` Bean，
//   支持模拟 GET/POST/PATCH/DELETE 请求并逐项断言 HTTP 状态码与 JSONPath 字段。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `src/test/resources/application-test.yaml`，
//   将数据源切换为随机隔离的 H2 内存库并保持 MESSAGING_PROVIDER=local 本地事件模式。
@ActiveProfiles("test")
class VisitorControllerTest {

    // 【注解】@Autowired（来自 Spring Framework）：从测试容器按类型注入由 `@AutoConfigureMockMvc` 自动创建的 `MockMvc` 实例。
    // 【规则级别】[工程规范] 生产代码坚持构造器注入，而 JUnit 5 测试类允许使用字段注入以简化测试代码结构。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、留言墙与管理后台审核接口测试（公开列表、创建审核删除全流程、400 与 404 校验）
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为独立自动化测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中显示清晰的中文测试场景说明。
    @DisplayName("GET /api/v1/visitor/messages 应返回已审核公开留言的蛇形 JSON 列表")
    void shouldReturnApprovedMessages() throws Exception {
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].visitor_name").value("Alex Chen"))
                .andExpect(jsonPath("$.data[0].approved").value(true));
    }

    // 【注解】@Test（来自 JUnit 5）：端到端验证 POST 创建留言（携带 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言的完整流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例检验留言创建、审核与删除全流程及追踪编号回传。
    @DisplayName("接口全流程：POST 提交（传递 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言")
    void shouldSubmitApproveAndDeleteViaHttpApi() throws Exception {
        String payload = """
                {
                  "visitor_name": "Haruto Sato",
                  "company": "Sakura Cloud",
                  "role": "Hiring Manager",
                  "contact": "haruto@sakuracloud.jp",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "通过 MockMvc 验证 JPA 版访客留言完整 HTTP 接口流程"
                }
                """;

        String responseBody = mockMvc.perform(post("/api/v1/visitor/messages")
                        .header("X-Trace-Id", "mvc-jpa-trace-001")
                        .header("X-Forwarded-For", "198.51.100.10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.trace_id").value("mvc-jpa-trace-001"))
                .andExpect(jsonPath("$.data.visitor_name").value("Haruto Sato"))
                .andExpect(jsonPath("$.data.message_type").value("INTERVIEW_INVITE"))
                .andExpect(jsonPath("$.data.approved").value(false))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        mockMvc.perform(patch("/api/v1/visitor/messages/" + idStr + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.approved").value(true));

        mockMvc.perform(delete("/api/v1/visitor/messages/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：验证提交空白姓名和空白正文时，`@Valid` 与 `GlobalExceptionHandler` 是否返回标准 400 错误响应。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证必填参数校验失败时的 400 统一错误返回格式。
    @DisplayName("POST /api/v1/visitor/messages 传入空白必填字段应返回 400 统一错误响应")
    void shouldRejectInvalidMessagePayload() throws Exception {
        String invalidBody = """
                {
                  "visitor_name": "   ",
                  "content": ""
                }
                """;

        mockMvc.perform(post("/api/v1/visitor/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // 【注解】@Test（来自 JUnit 5）：验证审核不存在的留言主键时，业务层 404 异常是否被全局异常处理器包装成标准 404 JSON。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例检验审核未知主键返回 404 统一错误响应的行为。
    @DisplayName("PATCH /api/v1/visitor/messages/{id}/approve 对不存在留言应返回 404 统一错误响应")
    void shouldReturn404WhenApprovingUnknownMessage() throws Exception {
        mockMvc.perform(patch("/api/v1/visitor/messages/999999/approve"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // =========================================================================
    // 【分区】二、作品点赞、浏览递增与统计榜单接口测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：端到端验证项目点赞、浏览递增与榜单查询三个接口的返回值与蛇形 JSON 字段名。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例校验作品点赞、浏览累加与统计榜单接口的返回结构。
    @DisplayName("项目互动统计接口：POST 点赞与浏览递增 + GET 查询统计榜单")
    void shouldLikeViewAndListStatsViaHttpApi() throws Exception {
        mockMvc.perform(post("/api/v1/visitor/stats/mvc-jpa-project/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.project_slug").value("mvc-jpa-project"))
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(0));

        mockMvc.perform(post("/api/v1/visitor/stats/mvc-jpa-project/view"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(1));

        mockMvc.perform(get("/api/v1/visitor/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray());
    }
}
