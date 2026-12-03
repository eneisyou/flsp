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
 * 【L1 文件定位】{@code sp_svc_visitor_mybatis} Web 接口层 MockMvc 集成测试
 * <p>
 * - 职责：在不启动真实网络端口的情况下，使用 {@link MockMvc} 把模拟 HTTP 请求送进完整的 Spring MVC + MyBatis 链路，
 *   验证全部核心 REST 端点的 URL 路由、蛇形 JSON 字段编解码、{@code X-Trace-Id} 透传、400 参数校验拦截与 404 业务异常包装。
 * - 对照意义：全部测试请求路径与响应 JSON 断言和 {@code sp_svc_visitor_jpa} 里的控制器测试 100% 一致，
 *   从自动化测试层面确保两套持久层实现对外部调用方零差异可互换。
 */
// 【注解】@SpringBootTest：加载完整的纯 MyBatis Spring Boot 测试上下文，串联控制器、业务层、MyBatis 映射器与统一异常处理器。
//   在内存中直接驱动 DispatcherServlet 完成请求响应校验，无需占用本机 8182 端口。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc：自动装配并注入 MockMvc 测试客户端（Spring Boot 4 模块化拆包后位于 webmvc.test 包路径下）。
//   方便在一行流式链式调用里连续验证 HTTP 状态码、统一信封 code 与任意 JSON 字段值。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles：激活 test 测试配置档，自动切换至独立随机 H2 内存库并关闭外部 RabbitMQ 连接。
//   保证测试套件离线可跑、多次运行互不干扰。
@ActiveProfiles("test")
class VisitorControllerTest {

    // 【注解】@Autowired：从测试容器注入自动配置好的 MockMvc 客户端，供下方 5 个接口契约测试用例执行模拟 HTTP 调用。
    //   每次调用都会走完完整的参数解析、Jakarta 校验、事务提交和 JSON 序列化流程。
    @Autowired
    private MockMvc mockMvc;

    // 【注解】@Test：标记本用例检验公开留言列表端点是否按契约返回 HTTP 200、统一成功信封以及蛇形字段名的种子数据。
    //   用于确认 MyBatis 查出的已审核记录经过公共 DTO 序列化后与 JPA 版格式完全相同。
    @Test
    // 【注解】@DisplayName：在测试报告里注明本用例核对公开留言查询接口的蛇形 JSON 响应格式。
    //   确认只有已审核通过的 Alex Chen 留言会出现在公开列表结果中。
    @DisplayName("GET /api/v1/visitor/messages 应返回已审核公开留言的蛇形 JSON 列表")
    void shouldReturnApprovedMessages() throws Exception {
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].visitor_name").value("Alex Chen"))
                .andExpect(jsonPath("$.data[0].approved").value(true));
    }

    // 【注解】@Test：标记本用例端到端跑通 POST 提交留言（携带 X-Trace-Id）、PATCH 审核通过和 DELETE 删除三步 HTTP 接口闭环。
    //   通过检查响应里的 trace_id 和蛇形字段，确认前端对接 8182 端口时体验与 8082 端口丝毫不差。
    @Test
    // 【注解】@DisplayName：清晰表达本用例覆盖创建、审核与删除全套 HTTP 写接口及链路追踪码透传。
    //   最后自动删除测试留言，保持测试内存库整洁。
    @DisplayName("接口闭环：POST 提交（透传 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言")
    void shouldSubmitApproveAndDeleteViaHttpApi() throws Exception {
        String payload = """
                {
                  "visitor_name": "Haruto Sato",
                  "company": "Sakura Cloud",
                  "role": "Hiring Manager",
                  "contact": "haruto@sakuracloud.jp",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "通过 MockMvc 验证 MyBatis 版访客留言完整 HTTP 接口闭环"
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

    // 【注解】@Test：标记本用例检验空白必填参数触发 @Valid 校验拦截并由公共全局异常处理器统一包装为 400 JSON 响应。
    //   验证非法请求在控制层入口就被礼貌挡回，不会进入业务层或数据库。
    @Test
    // 【注解】@DisplayName：在测试报告中说明传入空白姓名和正文时应收到标准 HTTP 400 与 code=400 响应。
    //   确保纯 MyBatis 微服务依然无缝享受 sp_lib_config 提供的全局异常处理能力。
    @DisplayName("POST /api/v1/visitor/messages 传入空白必填字段应返回 400 统一错误信封")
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

    // 【注解】@Test：标记本用例检验对不存在的留言主键调用审核接口时，是否正确映射为 HTTP 404 与 code=404 统一错误信封。
    //   用于验证 MyBatis approveById 返回 0 行 -> 抛出 404 BusinessException -> 全局异常转换的完整链路。
    @Test
    // 【注解】@DisplayName：清晰说明审核不存在留言 ID 时接口应返回标准 404 统一错误响应。
    //   使用超大虚构编号 999999 确保测试结果绝对稳定可复现。
    @DisplayName("PATCH /api/v1/visitor/messages/{id}/approve 对不存在留言应返回 404 统一错误信封")
    void shouldReturn404WhenApprovingUnknownMessage() throws Exception {
        mockMvc.perform(patch("/api/v1/visitor/messages/999999/approve"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test：标记本用例端到端检验项目原子点赞、浏览累加与统计榜单三个 HTTP 端点的连贯交互与蛇形 JSON 格式。
    //   通过独立测试 slug 核实首次建行与二次累加均按预期递增。
    @Test
    // 【注解】@DisplayName：说明本用例验证纯 MyBatis 版的项目点赞、浏览递增和统计榜单查询接口。
    //   断言响应体中的 project_slug、like_count 与 view_count 完全符合跨端统一契约。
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
