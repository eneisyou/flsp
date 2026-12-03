package me.eneisyou.sp_svc_resume_mybatis;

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
 * 【L1 文件定位】纯 MyBatis 4.0.1 版 MockMvc Web 接口全链路集成测试
 * <p>
 * - 控制变量 100% 验证：本测试使用与 {@code sp_svc_resume_jpa} 的 {@code ResumeJpaControllerTest} 完全一致的路由、
 *   请求体和蛇形 JSON 断言，确保纯 MyBatis 4.0.1 微服务对外提供的 REST 契约与纯 JPA 微服务毫无差别！
 */
// 【注解】@SpringBootTest：加载完整的纯 MyBatis Web 应用上下文，使用内存模拟 Web 环境避免占用实际网络端口。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc：自动装配 MockMvc 虚拟 HTTP 客户端，用于在内存中完整测试路由、校验、序列化和异常处理。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles：激活 test 配置文件连接独立随机 H2 内存数据库并导入 dev 种子数据。
@ActiveProfiles("test")
class ResumeMybatisControllerTest {

    // 【注解】@Autowired：注入由 @AutoConfigureMockMvc 准备好的 MockMvc 测试客户端。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【L2 分区一：聚合查询与全局异常（404 / 400）契约验证】
    // =========================================================================

    // 【注解】@Test：标记验证 GET /api/v1/resume/bundle 返回蛇形 JSON 种子数据的测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例验证首屏聚合包接口的完整蛇形 JSON 结构。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                .andExpect(jsonPath("$.data.skills").isArray())
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test：标记验证查询不存在项目时返回标准 404 错误信封的测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例验证全局异常处理将资源不存在转为 HTTP 404 统一信封。
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test：标记验证非法项目入参被 @Valid 拦截并返回 400 校验提示的测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例验证非法 slug 和空标题触发 HTTP 400 参数校验拦截。
    @DisplayName("POST /api/v1/resume/projects 校验非法参数应由 GlobalExceptionHandler 返回 400")
    void shouldRejectInvalidProjectPayload() throws Exception {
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
    // 【L2 分区二：项目（含手写 CAS 更新）与技能两条 HTTP CRUD 闭环验证】
    // =========================================================================

    // 【注解】@Test：标记验证项目创建、携带版本号执行手写 CAS 更新以及删除完整闭环的测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例验证纯 MyBatis 项目 POST、PUT（CAS）与 DELETE 接口闭环。
    @DisplayName("纯 MyBatis 项目接口闭环：POST -> PUT（手写 CAS） -> DELETE /api/v1/resume/projects")
    void shouldCreateUpdateAndDeleteProjectViaApi() throws Exception {
        String createPayload = """
                {
                  "slug": "mvc-mybatis-project",
                  "title": "MockMvc MyBatis 验证项目",
                  "subtitle": "API 集成测试",
                  "category": "全栈架构",
                  "summary": "通过 MockMvc 验证纯 MyBatis 创建、手写 CAS 更新与删除接口",
                  "content": "详细内容",
                  "techStack": ["Java 25", "MyBatis 4.0.1"],
                  "highlight": false,
                  "displayOrder": 50
                }
                """;

        String responseBody = mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.slug").value("mvc-mybatis-project"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        String updatePayload = """
                {
                  "slug": "mvc-mybatis-project",
                  "title": "MockMvc MyBatis 验证项目（CAS 已更新）",
                  "subtitle": "携带版本号 0 正常推进到 1",
                  "category": "全栈架构",
                  "summary": "验证 PUT 接口与手写 CAS 乐观锁更新",
                  "content": "更新后内容",
                  "techStack": ["Java 25", "MyBatis CAS"],
                  "highlight": true,
                  "displayOrder": 50
                }
                """;
        mockMvc.perform(put("/api/v1/resume/projects/" + idStr)
                        .param("expectedVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("MockMvc MyBatis 验证项目（CAS 已更新）"));

        mockMvc.perform(delete("/api/v1/resume/projects/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test：标记验证 MyBatis 技能增删改查、动态筛选与聚合报表完整闭环的测试用例。
    @Test
    // 【注解】@DisplayName：说明本用例验证纯 MyBatis 技能接口与 /analytics 分类统计接口。
    @DisplayName("纯 MyBatis 技能接口闭环：POST -> GET 筛选 -> PUT -> GET /analytics -> DELETE")
    void shouldManageSkillsAndAnalyticsViaMyBatisApi() throws Exception {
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

        mockMvc.perform(get("/api/v1/resume/skills")
                        .param("category", "DevOps")
                        .param("minProficiency", "80"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Docker & Colima"));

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

        mockMvc.perform(get("/api/v1/resume/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_skills").isNumber())
                .andExpect(jsonPath("$.data.category_stats").isArray());

        mockMvc.perform(delete("/api/v1/resume/skills/" + idStr))
                .andExpect(status().isOk());
    }
}
