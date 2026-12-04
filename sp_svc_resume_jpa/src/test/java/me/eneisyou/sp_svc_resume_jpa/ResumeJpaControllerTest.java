package me.eneisyou.sp_svc_resume_jpa;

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
 * 【文件定位】纯 JPA 版 MockMvc Web 接口全链路集成测试（sp_svc_resume_jpa/.../ResumeJpaControllerTest.java）
 * <p>
 * - 所属层级：测试金字塔第二层 —— HTTP 接口集成测试（进程内模拟 Servlet，不占用真实网络端口）。
 * - 【作用与原理】
 *   使用 {@link MockMvc} 在内存中走完完整请求链路：Spring MVC 路由分发 -> Jackson 3 JSON 反序列化 ->
 *   {@code @Valid} 入参校验 -> {@code ResumeController} -> {@code ResumeJpaService} -> JPA Repository ->
 *   H2 内存库 -> {@code ApiResponse} JSON 序列化（异常场景则经过 {@code sp_lib_config} 的 {@code GlobalExceptionHandler}）。
 * - 【对比学习】
 *   本类发出的每一个请求路径、JSON 请求体和断言字段路径都与 {@code sp_svc_resume_mybatis} 的
 *   {@code ResumeMybatisControllerTest} 保持完全一致，证明两套服务的 HTTP 接口格式与错误响应完全相同。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：启动完整 Spring Web 与 JPA 应用上下文，默认采用模拟 Servlet 环境避免端口冲突。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：自动配置并向容器注册 `MockMvc` Bean，用于发送模拟 HTTP 请求并断言状态码和 JSON 字段。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：激活 `application-test.yaml`，使用带随机 UUID 的独立 H2 内存库并导入 `dev` 种子数据。
@ActiveProfiles("test")
class ResumeJpaControllerTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入测试容器里的 `MockMvc` 实例。
    // 【依赖来源】`MockMvc` 定义在 `spring-test` 模块，由类顶部 `@AutoConfigureMockMvc` 触发 Spring Boot 自动配置并注册为测试容器 Bean。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、首屏聚合查询与全局异常（404 / 400）格式测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证首屏聚合接口返回蛇形 JSON 与种子数据的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证 `GET /api/v1/resume/bundle` 的返回结构。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        mockMvc.perform(get("/api/v1/resume/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                .andExpect(jsonPath("$.data.skills").isArray())
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test（来自 JUnit 5）：标记验证查询不存在的项目时由全局异常处理器返回 HTTP 404 的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证 `BusinessException(NOT_FOUND)` 映射为 404 响应。
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test（来自 JUnit 5）：标记验证非法项目入参被 `@Valid` 拦截并返回 HTTP 400 的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证非法 `slug` 与空标题触发 HTTP 400 参数校验响应。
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
    // 【分区】二、项目与技能两条 REST CRUD 接口完整流程测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记验证项目作品创建、携带版本号更新和删除完整 HTTP 流程的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例通过 `MockMvc` 验证项目的 POST、PUT 和 DELETE 接口。
    @DisplayName("纯 JPA 项目接口闭环：POST -> PUT -> DELETE /api/v1/resume/projects")
    void shouldCreateUpdateAndDeleteProjectViaApi() throws Exception {
        String createPayload = """
                {
                  "slug": "mvc-jpa-project",
                  "title": "MockMvc JPA 验证项目",
                  "subtitle": "API 集成测试",
                  "category": "全栈架构",
                  "summary": "通过 MockMvc 验证纯 JPA 创建、更新与删除接口",
                  "content": "详细内容",
                  "techStack": ["Java 25", "Spring Data JPA"],
                  "highlight": false,
                  "displayOrder": 50
                }
                """;

        String responseBody = mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.slug").value("mvc-jpa-project"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        String updatePayload = """
                {
                  "slug": "mvc-jpa-project",
                  "title": "MockMvc JPA 验证项目（已修改）",
                  "subtitle": "携带版本号 0 正常更新",
                  "category": "全栈架构",
                  "summary": "验证 PUT 接口与乐观锁版本更新",
                  "content": "更新后内容",
                  "techStack": ["Java 25", "Hibernate"],
                  "highlight": true,
                  "displayOrder": 50
                }
                """;
        mockMvc.perform(put("/api/v1/resume/projects/" + idStr)
                        .param("expectedVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("MockMvc JPA 验证项目（已修改）"));

        mockMvc.perform(delete("/api/v1/resume/projects/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：标记验证技能新增、动态筛选、更新、聚合报表查询和删除完整 HTTP 流程的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例验证纯 JPA 技能 CRUD 与 `/analytics` 统计接口。
    @DisplayName("纯 JPA 技能接口闭环：POST -> GET 筛选 -> PUT -> GET /analytics -> DELETE")
    void shouldManageSkillsAndAnalyticsViaJpaApi() throws Exception {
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
