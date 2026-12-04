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
 * 【文件定位】纯 MyBatis 4.0.1 版 MockMvc Web 接口集成测试（sp_svc_resume_mybatis/.../ResumeMybatisControllerTest.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> Web 接口自动化测试层。
 * - 【作用与原理】
 *   在内存中模拟真实 HTTP 请求，贯通验证路由分发、{@code @Valid} 参数校验、{@code ResumeController}、
 *   {@code ResumeMybatisService}、4 个 MyBatis {@code @Mapper}、H2 内存库以及 {@code GlobalExceptionHandler} 统一错误包装。
 * - 【对比学习】
 *   本测试使用与 {@code sp_svc_resume_jpa} 中 {@code ResumeJpaControllerTest} 完全一致的路径、请求体和蛇形 JSON 断言，
 *   以此证明纯 MyBatis 版对外接口格式与纯 JPA 版保持一致。
 */
// 【注解】@SpringBootTest（Spring Boot 测试注解）：启动完整的纯 MyBatis 版 Spring 应用上下文，默认使用模拟 Web 环境不占用实际端口。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（Spring Boot 4 测试注解）：自动创建并配置 `MockMvc`，用于在内存中发起模拟 HTTP 请求并断言 JSON 响应。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（Spring Test 注解）：启用 `application-test.yaml`，切换为独立随机 H2 内存库并导入 `dev` 示例数据。
@ActiveProfiles("test")
class ResumeMybatisControllerTest {

    // 【注解】@Autowired（Spring 依赖注入注解）：注入由 `@AutoConfigureMockMvc` 注册的 `MockMvc` 客户端。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、首屏聚合查询与全局异常（404 / 400）格式验证
    // =========================================================================

    // 【注解】@Test（JUnit 5 注解）：标记本方法为自动化测试用例。
    @Test
    // 【注解】@DisplayName（JUnit 5 注解）：在测试报告中展示易读的中文测试名称。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                .andExpect(jsonPath("$.data.skills").isArray())
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test：验证查询不存在项目时由全局异常处理器返回 404 统一错误 JSON。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证 404 错误响应格式。
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test：验证非法项目请求体被 `@Valid` 拦截并由全局异常处理器返回 400。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证参数校验失败时的 400 响应。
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
    // 【分区】二、项目（含手写 CAS 更新）与技能两条 HTTP 增删改查完整流程验证
    // =========================================================================

    // 【注解】@Test：验证项目接口从创建、携带版本号执行 CAS 更新到删除的完整请求链路。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证项目 POST、PUT（CAS）与 DELETE 全流程。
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

    // 【注解】@Test：验证技能接口的创建、动态条件筛选、动态更新、`/analytics` 聚合统计与删除完整流程。
    @Test
    // 【注解】@DisplayName：在测试报告中说明本用例验证技能接口与统计报表接口。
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
