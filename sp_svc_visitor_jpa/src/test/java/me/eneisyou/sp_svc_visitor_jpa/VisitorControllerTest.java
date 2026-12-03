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
 * 【L1 文件定位】{@code sp_svc_visitor_jpa} Web 接口层 MockMvc 集成测试
 * <p>
 * - 职责：在不占用真实网络端口的前提下，把模拟 HTTP 请求直接送进 Spring MVC 完整调度链，端到端校验：
 *   URL 路由匹配、蛇形 JSON 字段反序列化与响应输出、{@code X-Trace-Id} 透传、{@code @Valid} 参数校验拦截（400）、
 *   {@code GlobalExceptionHandler} 不存在资源报错包装（404），以及点赞浏览接口的完整返回契约。
 * - 对照意义：本测试类里的全部断言路径和 JSON 结构与 {@code sp_svc_visitor_mybatis} 的控制器测试 100% 镜像一致，
 *   用自动化手段锁死「纯 JPA 与纯 MyBatis 两套服务对外 REST 契约零差异」。
 */
// 【注解】@SpringBootTest：加载完整的 Spring Boot 测试上下文，串联控制器、业务层、JPA 仓储、全局异常处理器和 H2 测试库。
//   默认采用内存模拟 Web 环境，无需真实占用 8082 端口即可完整走通 HTTP 请求解析与 JSON 响应拼装。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc：自动装配并向测试上下文注入 MockMvc 客户端（注意 Spring Boot 4 已将其迁到 webmvc 模块包下）。
//   借助它可以精准模拟 GET、POST、PATCH、DELETE 请求头与请求体，并对返回的 HTTP 状态码和 JSON 字段逐一断言。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles：激活 test 测试配置档，把数据库切换为随机独立 H2 内存库并关闭外部 RabbitMQ 依赖。
//   确保测试类在任意本地机器或持续集成流水线里都能零配置直接通过。
@ActiveProfiles("test")
class VisitorControllerTest {

    // 【注解】@Autowired：由测试框架注入自动装配好的 MockMvc 实例，供下方各个接口契约测试方法发起模拟 HTTP 调用。
    //   每次 perform 都会完整经过字符编码、参数校验、控制器逻辑和统一响应信封包装。
    @Autowired
    private MockMvc mockMvc;

    // 【注解】@Test：标记本用例验证公开留言列表端点是否按预期返回 HTTP 200、统一成功状态码和蛇形字段名的种子数据。
    //   同时核对返回结构为 JSON 数组，确保前端 Flutter 页面可以直接反序列化渲染。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证公开留言查询接口的蛇形 JSON 响应契约。
    //   只有已审核通过的种子留言 Alex Chen 会出现在公开列表里。
    @DisplayName("GET /api/v1/visitor/messages 应返回已审核公开留言的蛇形 JSON 列表")
    void shouldReturnApprovedMessages() throws Exception {
        mockMvc.perform(get("/api/v1/visitor/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data[0].visitor_name").value("Alex Chen"))
                .andExpect(jsonPath("$.data[0].approved").value(true));
    }

    // 【注解】@Test：标记本用例走通完整的 HTTP 留言创建、审核通过和删除三步闭环，并验证前端蛇形字段与 X-Trace-Id 透传。
    //   测试结束后立即通过 DELETE 清理刚建的测试数据，确保不会污染同测试类其他用例。
    @Test
    // 【注解】@DisplayName：描述本用例端到端验证 POST 创建（带 X-Trace-Id）-> PATCH 审核 -> DELETE 删除的完整接口闭环。
    //   响应中回传的 trace_id 与请求头一致，证明 Java 25 ScopedValue 链路贯穿了整个请求处理。
    @DisplayName("接口闭环：POST 提交（透传 X-Trace-Id）-> PATCH 审核通过 -> DELETE 删除留言")
    void shouldSubmitApproveAndDeleteViaHttpApi() throws Exception {
        String payload = """
                {
                  "visitor_name": "Haruto Sato",
                  "company": "Sakura Cloud",
                  "role": "Hiring Manager",
                  "contact": "haruto@sakuracloud.jp",
                  "message_type": "INTERVIEW_INVITE",
                  "content": "通过 MockMvc 验证 JPA 版访客留言完整 HTTP 接口闭环"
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

    // 【注解】@Test：标记本用例检验 @Valid 参数校验拦截与 GlobalExceptionHandler 统一 400 错误信封包装是否生效。
    //   特意提交空姓名和空正文，确认异常被控制层直接挡回而不会流入数据库层。
    @Test
    // 【注解】@DisplayName：清晰说明当留言请求体缺少必填字段时，接口应返回标准 HTTP 400 和 code=400 错误信封。
    //   这一行为由公共配置库 sp_lib_config 统一提供，确保全仓微服务错误格式一致。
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

    // 【注解】@Test：标记本用例检验审核不存在的留言编号时，是否按约定返回标准 HTTP 404 和 code=404 错误响应。
    //   用于验证业务层抛出 BusinessException(ErrorCode.NOT_FOUND) 与全局异常处理器的联动。
    @Test
    // 【注解】@DisplayName：在测试报告里说明审核不存在的留言 ID 时应收到 404 统一错误信封。
    //   使用极大的虚构编号 999999 确保在测试库中绝对不会命中真实记录。
    @DisplayName("PATCH /api/v1/visitor/messages/{id}/approve 对不存在留言应返回 404 统一错误信封")
    void shouldReturn404WhenApprovingUnknownMessage() throws Exception {
        mockMvc.perform(patch("/api/v1/visitor/messages/999999/approve"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test：标记本用例检验项目点赞、浏览和统计榜单三个 HTTP 端点的连贯交互与蛇形 JSON 输出格式。
    //   使用专属测试 slug 避免与种子数据互相影响，断言点赞和浏览计数都按顺序准确累加。
    @Test
    // 【注解】@DisplayName：说明本用例端到端验证项目点赞、浏览累加与统计榜单查询接口。
    //   校验响应中的 project_slug、like_count 与 view_count 严格遵守跨端蛇形命名协议。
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
