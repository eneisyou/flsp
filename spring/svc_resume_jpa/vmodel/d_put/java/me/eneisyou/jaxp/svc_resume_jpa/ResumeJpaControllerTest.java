// 声明本测试类所属包，与测试引导类 ResumeJpaTestApplication 处于同一根包以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_resume_jpa;

// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解，用于注入测试容器托管的 MockMvc Bean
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

// 静态引入 MockMvc 的 HTTP DELETE / GET / POST / PUT 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// 静态引入 JSONPath 响应体断言匹配器与 HTTP 状态码匹配器
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 JPA 版 MockMvc Web 接口全链路自动化测试（{@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaControllerTest.java}）
 *
 * - 所属层级：后端简历业务域模块（JPA 线） -&gt; PUT 阶段离线 Web 接口集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   使用内存 {@link MockMvc} 走完完整 HTTP 请求链路：Spring MVC 路由匹配 -&gt; Jackson 3 JSON 反序列化 -&gt; {@code @Valid} 参数校验 -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java} -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} -&gt;
 *   4 个 JPA Repository + H2 内存库 -&gt; {@code spring/lib_config/.../web/GlobalExceptionHandler.java} 统一错误包装与蛇形 JSON 响应。
 * - 【对比学习】
 *   本测试类发出的每一个 URL、请求体 JSON 和响应字段断言，都与对照组
 *   {@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisControllerTest.java} 完全一致，
 *   以此证明双持久层服务对外提供 100% 等价的 HTTP 契约。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   1. 作用与效果：基于同包 `ResumeJpaTestApplication.java` 启动完整纯 JPA 应用上下文，默认使用 `MOCK` Web 环境不占用真实端口。
//   2. 等效替代：若只需隔离测 Controller 可改用 `@WebMvcTest(ResumeController.class)` + `@MockitoBean`；本类意在贯通验证全栈链路。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：自动配置并注册 `MockMvc` Bean；
//   等效替代为手工注入 `WebApplicationContext` 后通过 `MockMvcBuilders.webAppContextSetup(wac).build()` 构造。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：启用 `spring/svc_resume_jpa/vmodel/d_put/resources/application-test.yml`，
//   切换为带 `${random.uuid}` 的独立 H2 内存库并灌入 002 种子数据；等效替代为 `@SpringBootTest(properties = "spring.profiles.active=test")`。
@ActiveProfiles("test")
class ResumeJpaControllerTest {

    // 【注解】@Autowired（来自 Spring Framework）：注入由 `@AutoConfigureMockMvc` 注册到测试上下文的 `MockMvc` 客户端。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、首屏聚合查询与全局异常（404 / 400）格式验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为可独立运行的自动化测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中展示清晰中文标题。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        // 发起 GET /api/v1/resume/bundle，触发 ResumeController#getBundle
        mockMvc.perform(get("/api/v1/resume/bundle"))
                // 断言 HTTP 200 OK
                .andExpect(status().isOk())
                // 断言 ApiResponse.code 为 200
                .andExpect(jsonPath("$.code").value(200))
                // 断言全局蛇形序列化生效（fullName -> full_name）且返回 002 种子数据 "Eneisyou"
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                // 断言技能数组和项目数组存在
                .andExpect(jsonPath("$.data.skills").isArray())
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test（来自 JUnit 5）：验证查询不存在项目时由 `GlobalExceptionHandler` 返回 HTTP 404 统一错误信封。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证 404 响应格式。
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        // 查询不存在的 slug，触发 ResumeJpaService#getProjectBySlug 抛 404 BusinessException
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                // 断言 HTTP 状态码为 404 Not Found 且业务 code 为 404
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test（来自 JUnit 5）：验证非法项目请求体在进入 Service 前被 `@Valid` 拦截并返回 HTTP 400。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证参数校验失败的 400 响应格式。
    @DisplayName("POST /api/v1/resume/projects 校验非法参数应由 GlobalExceptionHandler 返回 400")
    void shouldRejectInvalidProjectPayload() throws Exception {
        // 构造故意违反 `UpsertProjectRequest.java` 校验约束的 JSON（slug 含大写/空格/感叹号，title 为空）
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
        // 提交 POST 请求，验证被 @Valid 拦截后由 GlobalExceptionHandler 返回 HTTP 400
        mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    // =========================================================================
    // 【分区】二、项目（含 @Version 乐观锁）与技能两条 REST CRUD 完整闭环验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证项目创建、携带版本号更新与删除完整 HTTP 流程。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证项目 POST -> PUT -> DELETE 闭环。
    @DisplayName("纯 JPA 项目接口闭环：POST -> PUT -> DELETE /api/v1/resume/projects")
    void shouldCreateUpdateAndDeleteProjectViaApi() throws Exception {
        // 1. 构造新增项目合法 JSON 请求体（映射 UpsertProjectRequest.java）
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

        // 发起 POST 新增项目，校验返回 slug 并提取响应体以解析数据库回填的自增主键 ID
        String responseBody = mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.slug").value("mvc-jpa-project"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 从响应 JSON 提取自增主键 ID 字符串
        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. 构造项目更新请求体，携带初始版本号 expectedVersion=0 发起 PUT 更新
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
        // 调用 PUT /api/v1/resume/projects/{id}?expectedVersion=0，验证 JPA @Version 乐观锁更新成功
        mockMvc.perform(put("/api/v1/resume/projects/" + idStr)
                        .param("expectedVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("MockMvc JPA 验证项目（已修改）"));

        // 3. 发起 DELETE 删除刚才创建的临时项目，保持 H2 测试库干净
        mockMvc.perform(delete("/api/v1/resume/projects/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：验证技能新增、JPQL 动态条件筛选、更新、`/analytics` 聚合报表与删除完整 HTTP 闭环。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证纯 JPA 技能 CRUD 与 `/analytics` 统计接口。
    @DisplayName("纯 JPA 技能接口闭环：POST -> GET 筛选 -> PUT -> GET /analytics -> DELETE")
    void shouldManageSkillsAndAnalyticsViaJpaApi() throws Exception {
        // 1. 构造新增技能 JSON 请求体（映射 UpsertSkillRequest.java）
        String createPayload = """
                {
                  "category": "DevOps",
                  "name": "Docker & Colima",
                  "proficiency": 88,
                  "summary": "多阶段 Native 容器化与本地 Compose 编排",
                  "displayOrder": 20
                }
                """;
        // 发起 POST 新增技能并获取响应全文提取自增主键 ID
        String body = mockMvc.perform(post("/api/v1/resume/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Docker & Colima"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 提取刚插入的技能主键 ID
        String idStr = body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. 携带 category + minProficiency 调用 GET 筛选，验证 SkillRepository#searchByCondition 命中新记录
        mockMvc.perform(get("/api/v1/resume/skills")
                        .param("category", "DevOps")
                        .param("minProficiency", "80"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Docker & Colima"));

        // 3. 构造技能更新请求体并将熟练度更新为 92
        String updatePayload = """
                {
                  "category": "DevOps",
                  "name": "Docker & Buildpacks",
                  "proficiency": 92,
                  "summary": "云原生镜像自动化交付",
                  "displayOrder": 20
                }
                """;
        // 调用 PUT 更新技能并校验返回的最新熟练度
        mockMvc.perform(put("/api/v1/resume/skills/" + idStr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.proficiency").value(92));

        // 4. 调用 GET /api/v1/resume/analytics 验证 JPQL GROUP BY 统计报表与蛇形 JSON 输出
        mockMvc.perform(get("/api/v1/resume/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_skills").isNumber())
                .andExpect(jsonPath("$.data.category_stats").isArray());

        // 5. 删除临时技能记录还原环境
        mockMvc.perform(delete("/api/v1/resume/skills/" + idStr))
                .andExpect(status().isOk());
    }
}
