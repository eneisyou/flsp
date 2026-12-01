package me.eneisyou.sp_svc_resume;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【L1 文件定位】测试金字塔第二层 —— MockMvc Web 接口集成测试
 * <p>
 * - 职责：不启动真实 Tomcat 端口，通过 {@link MockMvc} 在内存中模拟完整 HTTP 请求进入 Spring MVC 调度链：
 *   校验路由匹配、JSON 蛇形序列化、{@code @Valid} 校验拦截、{@code GlobalExceptionHandler} 400/404 统一包装。
 * - Spring Boot 4 迁移要点：
 *   {@link AutoConfigureMockMvc} 包名已从旧 {@code org.springframework.boot.test.autoconfigure.web.servlet}
 *   迁至模块化的 {@code org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc}。
 */
// 【注解】@SpringBootTest：Spring Boot 完整应用上下文集成测试注解，加载全部 Controller / Service / Repository / Mapper 与自动配置。
// 【原理】默认 `webEnvironment = WebEnvironment.MOCK`，不占用真实 TCP 端口，配合 @AutoConfigureMockMvc 在内存中直通 DispatcherServlet。
// 【性质】[Spring Boot 测试规范]
@SpringBootTest
// 【注解】@AutoConfigureMockMvc：自动装配并注入 MockMvc Bean，用于构造模拟 HTTP 请求与断言响应状态/JSON 路径。
// 【原理/Spring Boot 4 迁移要点】包路径已迁至模块化 `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles：激活 `test` 环境配置（加载 `src/test/resources/application-test.yaml`），自动切换独立 H2 内存库并关闭 MQ。
@ActiveProfiles("test")
class ResumeControllerTest {

    // =========================================================================
    // 【L2 测试客户端注入区】
    // =========================================================================

    // 【注解】@Autowired：Spring 依赖注入注解，在测试类中按类型注入由 @AutoConfigureMockMvc 创建的 MockMvc 实例。
    // 【性质】[测试规范] 生产代码强制构造器注入，JUnit 5 测试类因无参实例化约定允许使用字段 @Autowired。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【L2 分区一：聚合查询与全局异常（404 / 400）契约验证】
    // =========================================================================

    // 【注解】@Test：JUnit 5 测试用例标记注解，由 JUnit Platform 独立调度执行。
    @Test
    // 【注解】@DisplayName：JUnit 5 中文测试报告名称，清晰表达预期契约语义。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        // 发起模拟 GET 请求并逐层断言 HTTP 200、信封状态码、蛇形字段名 full_name 与项目数组结构
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test：标记 404 业务异常全局包装验证用例
    @Test
    // 【注解】@DisplayName：描述查询不存在项目时的统一 404 响应预期
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        // 验证 ResumeService 抛出 BusinessException(NOT_FOUND) 后，由 GlobalExceptionHandler 映射为 HTTP 404 + code=404
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test：标记 @Valid 参数校验拦截与 400 包装验证用例
    @Test
    // 【注解】@DisplayName：描述非法 slug 与空标题触发 400 校验拦截的预期
    @DisplayName("POST /api/v1/resume/projects 校验非法参数应由 GlobalExceptionHandler 返回 400")
    void shouldRejectInvalidProjectPayload() throws Exception {
        // 刻意构造违反 @Pattern（大写/空格/叹号）与 @NotBlank（空标题）的非法请求体
        String invalidBody = """
                {
                  "slug": "INVALID SLUG!",
                  "title": "",
                  "category": "后端",
                  "summary": "摘要",
                  "highlight": false,
                  "displayOrder": 1
                }
                """;
        mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // =========================================================================
    // 【L2 分区二：JPA 与 MyBatis 两条 HTTP CRUD 链路端到端验证】
    // =========================================================================

    // 【注解】@Test：标记 JPA 项目接口创建与删除闭环用例
    @Test
    // 【注解】@DisplayName：说明本用例覆盖 JPA POST 与 DELETE 端点
    @DisplayName("JPA 接口闭环：POST 与 DELETE /api/v1/resume/projects")
    void shouldCreateAndDeleteProjectViaApi() throws Exception {
        String payload = """
                {
                  "slug": "mvc-demo-project",
                  "title": "MockMvc 验证项目",
                  "subtitle": "API 集成测试",
                  "category": "全栈架构",
                  "summary": "通过 MockMvc 验证创建与删除接口",
                  "content": "详细内容",
                  "techStack": ["Java 25", "Spring Boot 4"],
                  "highlight": false,
                  "displayOrder": 50
                }
                """;

        // 1) POST 新增项目，校验返回 200 及回传的 slug，并抓取原始响应体
        String responseBody = mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.slug").value("mvc-demo-project"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 2) 正则提取刚创建记录的自增 ID 并执行 DELETE 清理，防止污染后续用例
        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");
        mockMvc.perform(delete("/api/v1/resume/projects/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test：标记 MyBatis 技能增改查删与联合报表闭环用例
    @Test
    // 【注解】@DisplayName：说明本用例覆盖 MyBatis POST -> PUT -> GET /analytics -> DELETE 全流程
    @DisplayName("MyBatis 接口闭环：POST -> PUT -> GET /analytics -> DELETE /api/v1/resume/skills")
    void shouldManageSkillsAndAnalyticsViaMyBatisApi() throws Exception {
        // 1) POST 新增技能（验证 MyBatis @Insert + @Options 自增主键回填）
        String createPayload = """
                {
                  "category": "DevOps",
                  "name": "Docker & Colima",
                  "proficiency": 88,
                  "summary": "多阶段 Native 容器化与本地 Compose 编排",
                  "displayOrder": 20
                }
                """;
        String body = mockMvc.perform(post("/api/v1/resume/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Docker & Colima"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String idStr = body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2) PUT 动态选择性更新技能熟练度（验证 MyBatis <script><set>）
        String updatePayload = """
                {
                  "category": "DevOps",
                  "name": "Docker & Buildpacks",
                  "proficiency": 92,
                  "summary": "云原生镜像自动化交付",
                  "displayOrder": 20
                }
                """;
        mockMvc.perform(put("/api/v1/resume/skills/" + idStr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.proficiency").value(92));

        // 3) GET 联合分析报表（验证 MyBatis GROUP BY 蛇形 JSON 映射）
        mockMvc.perform(get("/api/v1/resume/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_skills").isNumber())
                .andExpect(jsonPath("$.data.category_stats").isArray());

        // 4) DELETE 清理测试记录，保持数据库初始状态干净
        mockMvc.perform(delete("/api/v1/resume/skills/" + idStr))
                .andExpect(status().isOk());
    }
}
