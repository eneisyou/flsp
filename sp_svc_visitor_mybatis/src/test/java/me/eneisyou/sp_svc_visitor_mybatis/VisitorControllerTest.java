package me.eneisyou.sp_svc_visitor_mybatis;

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
 * 【文件定位】访客互动微服务 Web 接口层 MockMvc 集成测试（sp_svc_visitor_mybatis/.../VisitorControllerTest.java）
 * <p>
 * - 所属层级：访客互动微服务（纯 MyBatis 版）-> Web 接口自动化测试层。
 * - 【作用与原理】
 *   在不监听真实网络端口的前提下，通过 {@link MockMvc} 将模拟 HTTP 请求送入完整的 Spring MVC + MyBatis 执行链，
 *   验证全部核心 REST 接口的 URL 路由、蛇形 JSON 字段编解码、{@code X-Trace-Id} 原样返回、400 参数校验拦截与 404 异常统一包装。
 * - 【依赖来源】
 *   1. {@code @SpringBootTest} 启动完整测试容器，自动装配 {@code VisitorController}、{@code VisitorService}、三个 {@code @Mapper} 代理 Bean
 *      以及公共库 {@code sp_lib_config} 的 {@code GlobalExceptionHandler}；
 *   2. {@code @AutoConfigureMockMvc}（Spring Boot 4 模块化包 {@code org.springframework.boot.webmvc.test.autoconfigure}）自动注册 {@link MockMvc} Bean；
 *   3. {@code @ActiveProfiles("test")} 加载 {@code src/test/resources/application-test.yaml}，切换到独立随机 H2 内存库并保持 {@code MESSAGING_PROVIDER=local} 本地事件模式。
 * - 【对比学习】
 *   本测试类的所有请求路径与 JSON 断言和 {@code sp_svc_visitor_jpa} 中的控制器测试完全一致，
 *   从自动化测试层面确保 8182（MyBatis）与 8082（JPA）对外表现完全等价、可直接互换。
 */
// 【注解】@SpringBootTest（Spring Boot Test）：启动完整的纯 MyBatis 应用上下文，串联控制器、业务服务、MyBatis 映射器与全局异常处理器。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（Spring Boot 4 Web MVC Test）：自动创建并注册 MockMvc Bean，支持在内存中直接测试 DispatcherServlet 链路。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（Spring Test）：激活 test 配置档，加载 application-test.yaml 中的随机 H2 内存库与测试限流阈值。
@ActiveProfiles("test")
class VisitorControllerTest {

    // 【注解】@Autowired（Spring Framework）：从测试容器注入自动配置好的 MockMvc 客户端，供下方 5 个接口测试用例模拟 HTTP 请求。
    // 【依赖来源】由类顶部 @AutoConfigureMockMvc 触发 Spring Boot 自动配置注册。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、访客留言查询、提交、审核、删除及异常拦截测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：标记本方法为自动化测试用例，验证公开留言列表接口返回 HTTP 200 与蛇形 JSON 字段。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中显示清晰的中文测试标题。
    @DisplayName("GET /api/v1/visitor/messages 应返回已审核公开留言的蛇形 JSON 列表")
    void shouldReturnApprovedMessages() throws Exception {
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].visitor_name").value("Alex Chen"))
                .andExpect(jsonPath("$.data[0].approved").value(true));
    }

    // 【注解】@Test（JUnit 5）：验证 POST 提交留言（带 X-Trace-Id）、PATCH 审核通过与 DELETE 删除完整 HTTP 流程。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例覆盖创建、审核与删除三个写接口及追踪编号返回。
    @DisplayName("完整流程：POST 提交（携带 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言")
    void shouldSubmitApproveAndDeleteViaHttpApi() throws Exception {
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

        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        mockMvc.perform(patch("/api/v1/visitor/messages/" + idStr + "/approve"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.approved").value(true));

        mockMvc.perform(delete("/api/v1/visitor/messages/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（JUnit 5）：验证空白必填字段触发 @Valid 参数校验，并由 GlobalExceptionHandler 统一返回 HTTP 400。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明非法空白请求体应收到标准 400 错误响应。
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

    // 【注解】@Test（JUnit 5）：验证审核不存在的留言编号时，MyBatis approveById 返回 0 行并转为 HTTP 404 统一错误响应。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明审核不存在的主键应返回标准 404 错误响应。
    @DisplayName("PATCH /api/v1/visitor/messages/{id}/approve 对不存在留言应返回 404 统一错误响应")
    void shouldReturn404WhenApprovingUnknownMessage() throws Exception {
        mockMvc.perform(patch("/api/v1/visitor/messages/999999/approve"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // =========================================================================
    // 【分区】二、项目作品原子点赞、浏览与统计榜单接口测试
    // =========================================================================

    // 【注解】@Test（JUnit 5）：端到端检验项目原子点赞、原子浏览递增和统计榜单查询接口及蛇形 JSON 字段格式。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例验证纯 MyBatis 版的点赞、浏览递增和榜单查询接口。
    @DisplayName("项目互动统计接口：POST 点赞与浏览递增 + GET 查询统计榜单")
    void shouldLikeViewAndListStatsViaHttpApi() throws Exception {
        mockMvc.perform(post("/api/v1/visitor/stats/mvc-mybatis-project/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.project_slug").value("mvc-mybatis-project"))
                .andExpect(jsonPath("$.data.like_count").value(1))
                .andExpect(jsonPath("$.data.view_count").value(0));

        mockMvc.perform(post("/api/v1/visitor/stats/mvc-mybatis-project/view"))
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
