// 声明本测试类所属包，与测试引导类 ResumeMybatisTestApplication 位于同一根包下以便 @SpringBootTest 自动发现
package me.eneisyou.jaxp.svc_resume_mybatis;

// 引入 JUnit 5 中文可读用例名注解
import org.junit.jupiter.api.DisplayName;
// 引入 JUnit 5 测试方法标记注解
import org.junit.jupiter.api.Test;
// 引入 Spring 依赖注入注解，用于在测试类中注入由测试框架托管的 MockMvc Bean
import org.springframework.beans.factory.annotation.Autowired;
// 引入 Spring Boot 完整应用上下文测试启动注解
import org.springframework.boot.test.context.SpringBootTest;
// 引入 Spring Boot 4 WebMVC 测试自动配置注解（负责注册 MockMvc 客户端）
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
// 引入 HTTP 媒体类型常量类（用于声明请求体为 application/json）
import org.springframework.http.MediaType;
// 引入 Spring Test Profile 激活注解
import org.springframework.test.context.ActiveProfiles;
// 引入 Spring MVC 内存模拟 HTTP 客户端，无需绑定真实网络端口即可走完完整 Servlet/Controller 链路
import org.springframework.test.web.servlet.MockMvc;

// 静态引入 MockMvc 的 HTTP DELETE 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
// 静态引入 MockMvc 的 HTTP GET 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
// 静态引入 MockMvc 的 HTTP POST 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
// 静态引入 MockMvc 的 HTTP PUT 请求构造器
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
// 静态引入 JSONPath 响应体断言匹配器
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
// 静态引入 HTTP 状态码断言匹配器
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【文件定位】纯 MyBatis 4.0.1 版 MockMvc Web 接口自动化测试（{@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisControllerTest.java}）
 *
 * - 所属层级：后端简历业务域模块（MyBatis 线） -&gt; PUT 阶段离线 Web 接口集成测试（零 Docker 容器，连接随机 H2 内存库）。
 * - 【作用与原理】
 *   使用内存 {@code MockMvc} 端到端验证整条请求链路：
 *   HTTP 路由匹配 -&gt; Jackson JSON 反序列化 -&gt; {@code @Valid} 参数校验 -&gt;
 *   {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/controller/ResumeController.java} -&gt;
 *   {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} -&gt;
 *   4 个 MyBatis {@code @Mapper} + H2 内存库 -&gt; {@code spring/lib_config/.../web/GlobalExceptionHandler.java} 异常包装与 Jackson 蛇形 JSON 输出。
 * - 【对比学习】
 *   本测试使用与对照组 {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaControllerTest.java}
 *   完全一致的 URL、请求 JSON 和蛇形字段断言（如 {@code $.data.profile.full_name}、{@code $.data.total_skills}），
 *   证明两套持久层实现对外部客户端返回完全一致的 HTTP 契约。
 */
// 【注解】@SpringBootTest（来自 Spring Boot Test）：
//   1. 作用与效果：基于同包 `ResumeMybatisTestApplication.java` 启动完整纯 MyBatis Spring 应用上下文，默认使用 `MOCK` Web 环境不占用宿主机端口。
//   2. 等效替代：若只想隔离测试 Controller 可改用 `@WebMvcTest(ResumeController.class)` 并 `@MockitoBean` 模拟 Service；
//      本类意在零容器贯通验证 Controller + Service + Mapper + Liquibase + GlobalExceptionHandler 全链路，因此选用 `@SpringBootTest`。
@SpringBootTest
// 【注解】@AutoConfigureMockMvc（来自 Spring Boot 4 WebMVC Test）：
//   1. 作用与效果：在 `@SpringBootTest` 的 `MOCK` Web 环境中自动配置并向容器注册 `MockMvc` Bean。
//   2. 等效替代：手工注入 `WebApplicationContext` 后调用 `MockMvcBuilders.webAppContextSetup(wac).build()`；注解自动装配更简洁。
@AutoConfigureMockMvc
// 【注解】@ActiveProfiles("test")（来自 Spring Test）：
//   1. 作用与效果：激活 `spring/svc_resume_mybatis/vmodel/d_put/resources/application-test.yml`，将数据源切换为带 `${random.uuid}` 的独立 H2 内存库并执行 Liquibase 001/002/003。
//   2. 等效替代：在 `@SpringBootTest(properties = "spring.profiles.active=test")` 中传参；`@ActiveProfiles` 是 Spring Test 的标准声明写法。
@ActiveProfiles("test")
class ResumeMybatisControllerTest {

    // 【注解】@Autowired（来自 Spring Framework）：
    //   1. 作用与效果：将 `@AutoConfigureMockMvc` 注册进测试上下文的 `MockMvc` 实例注入本字段，供下方 5 个用例发起模拟 HTTP 请求。
    //   2. 等效替代：在 JUnit 5 测试类构造器参数上标注 `@Autowired`（测试类习惯使用字段注入，不影响生产代码规范）。
    @Autowired
    private MockMvc mockMvc;

    // =========================================================================
    // 【分区】一、首屏聚合查询与全局异常（404 / 400）格式验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：标记本方法为可由 JUnit 平台独立执行的测试用例。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：为测试报告提供清晰的中文描述，不改变测试逻辑。
    @DisplayName("GET /api/v1/resume/bundle 应返回蛇形 JSON 种子数据")
    void shouldReturnResumeBundle() throws Exception {
        // 发起 GET /api/v1/resume/bundle 模拟请求，触发 ResumeController#getBundle
        mockMvc.perform(get("/api/v1/resume/bundle"))
                // 断言 HTTP 状态码为 200 OK
                .andExpect(status().isOk())
                // 断言外层 ApiResponse.code 为 200
                .andExpect(jsonPath("$.code").value(200))
                // 断言 Jackson 全局蛇形命名策略生效（fullName -> full_name）且命中 002 种子数据 "Eneisyou"
                .andExpect(jsonPath("$.data.profile.full_name").value("Eneisyou"))
                // 断言技能集合已正确序列化为 JSON 数组
                .andExpect(jsonPath("$.data.skills").isArray())
                // 断言项目集合已正确序列化为 JSON 数组
                .andExpect(jsonPath("$.data.projects").isArray());
    }

    // 【注解】@Test（来自 JUnit 5）：验证查询不存在项目时由 `GlobalExceptionHandler` 返回标准 HTTP 404 错误响应。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证 404 统一错误信封格式。
    @DisplayName("GET /api/v1/resume/projects/{slug} 查询不存在项目应返回 404 统一错误信封")
    void shouldReturn404WhenProjectNotFound() throws Exception {
        // 请求一个不存在的 slug，触发 ResumeMybatisService#getProjectBySlug 抛出 404 BusinessException
        mockMvc.perform(get("/api/v1/resume/projects/not-exists-slug"))
                // 断言 GlobalExceptionHandler 将异常映射为 HTTP 404 Not Found
                .andExpect(status().isNotFound())
                // 断言统一响应信封中的业务状态码同样为 404
                .andExpect(jsonPath("$.code").value(404));
    }

    // 【注解】@Test（来自 JUnit 5）：验证非法项目请求体在进入 Service 前被 `@Valid` 拦截并返回 HTTP 400。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证参数校验失败时的 400 统一错误格式。
    @DisplayName("POST /api/v1/resume/projects 校验非法参数应由 GlobalExceptionHandler 返回 400")
    void shouldRejectInvalidProjectPayload() throws Exception {
        // 构造故意违反 `UpsertProjectRequest.java` 约束的请求体：slug 含大写/空格/感叹号、title 为空串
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
        // 提交 POST 请求，预期在 ResumeController#createProject 的 @Valid 处即被拦截
        mockMvc.perform(post("/api/v1/resume/projects")
                        // 指定请求体为 JSON 格式
                        .contentType(MediaType.APPLICATION_JSON)
                        // 填入非法请求正文
                        .content(invalidBody))
                // 断言 HTTP 状态码为 400 Bad Request
                .andExpect(status().isBadRequest())
                // 断言 ApiResponse.code 为 400
                .andExpect(jsonPath("$.code").value(400));
    }

    // =========================================================================
    // 【分区】二、项目（含手写 CAS 乐观锁更新）与技能两条 HTTP 增删改查闭环验证
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5）：验证项目接口从创建（回填自增 ID）、携带版本号执行手写 CAS 更新到删除的完整 HTTP 链路。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证项目 POST -> PUT（CAS） -> DELETE 闭环。
    @DisplayName("纯 MyBatis 项目接口闭环：POST -> PUT（手写 CAS） -> DELETE /api/v1/resume/projects")
    void shouldCreateUpdateAndDeleteProjectViaApi() throws Exception {
        // 1. 构造合法的新增项目 JSON 请求体（映射 UpsertProjectRequest.java）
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

        // 发起 POST 创建项目，断言 200 及返回 slug，并取出响应全文以解析数据库回填的自增主键
        String responseBody = mockMvc.perform(post("/api/v1/resume/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.slug").value("mvc-mybatis-project"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 从响应 JSON 中提取刚插入记录的自增主键 ID 字符串
        String idStr = responseBody.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. 构造项目更新请求体，验证携带正确初始版本号 expectedVersion=0 执行手写 CAS 更新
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
        // 发起 PUT 请求并传查询参数 expectedVersion=0，触发 ProjectMapper#updateWithOptimisticLock
        mockMvc.perform(put("/api/v1/resume/projects/" + idStr)
                        .param("expectedVersion", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("MockMvc MyBatis 验证项目（CAS 已更新）"));

        // 3. 发起 DELETE 删除刚才创建的测试项目，保持 H2 内存库整洁不污染同上下文其他测试
        mockMvc.perform(delete("/api/v1/resume/projects/" + idStr))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200));
    }

    // 【注解】@Test（来自 JUnit 5）：验证技能接口的创建、动态 SQL 条件筛选、动态 `<set>` 更新、`/analytics` 聚合报表与删除闭环。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：标注本用例验证技能 CRUD 与统计报表接口。
    @DisplayName("纯 MyBatis 技能接口闭环：POST -> GET 筛选 -> PUT -> GET /analytics -> DELETE")
    void shouldManageSkillsAndAnalyticsViaMyBatisApi() throws Exception {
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
        // 发起 POST 创建技能，断言返回名称并抓取响应正文用于提取自增 ID
        String body = mockMvc.perform(post("/api/v1/resume/skills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Docker & Colima"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // 提取刚创建的技能主键 ID
        String idStr = body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");

        // 2. 携带 category + minProficiency 发起 GET 动态筛选，验证 SkillMapper#searchByCondition 命中新技能
        mockMvc.perform(get("/api/v1/resume/skills")
                        .param("category", "DevOps")
                        .param("minProficiency", "80"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Docker & Colima"));

        // 3. 构造技能更新请求体，把熟练度从 88 更新为 92
        String updatePayload = """
                {
                  "category": "DevOps",
                  "name": "Docker & Buildpacks",
                  "proficiency": 92,
                  "summary": "云原生镜像自动化交付",
                  "displayOrder": 20
                }
                """;
        // 发起 PUT 更新，验证 SkillMapper#updateDynamic 正常落库并返回最新熟练度
        mockMvc.perform(put("/api/v1/resume/skills/" + idStr)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.proficiency").value(92));

        // 4. 调用 GET /api/v1/resume/analytics，验证原生 GROUP BY 统计报表与蛇形 JSON 字段（total_skills / category_stats）
        mockMvc.perform(get("/api/v1/resume/analytics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total_skills").isNumber())
                .andExpect(jsonPath("$.data.category_stats").isArray());

        // 5. 删除临时创建的测试技能，还原测试数据环境
        mockMvc.perform(delete("/api/v1/resume/skills/" + idStr))
                .andExpect(status().isOk());
    }
}
