package me.eneisyou.ja_lib_common;

import me.eneisyou.ja_lib_common.exception.BusinessException;
import me.eneisyou.ja_lib_common.exception.ErrorCode;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.ja_lib_common.model.PageQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 【L1 文件定位】测试金字塔最底层 —— 纯 Java 单元测试（Unit Test）
 * <p>
 * - 职责：不启动 Spring 容器、不依赖数据库/网络，毫秒级验证 {@code ja_lib_common} 契约模型的不变性、错误码与默认值。
 * - 测试金字塔对照：
 *   1. 纯单元测试（本类 & {@code ResumeServiceTest}）—— 毫秒级、零容器；
 *   2. 自动配置测试（{@code AutoConfigurationTest}）—— 轻量 {@code ApplicationContextRunner}；
 *   3. Web / JPA 切片测试（{@code ResumeControllerTest} & {@code ResumeRepositorySliceTest}）—— 只加载单层切片；
 *   4. 系统端到端集成测试（{@code ResumeSystemIntegrationTest}）—— {@code @SpringBootTest} + Testcontainers 真实 PostgreSQL。
 */
// 【性质】[JUnit 5 规范] JUnit 5 测试类与测试方法无需声明 public（包级可见即可，代码更简洁）。
class ApiResponseTest {

    // =========================================================================
    // 【L2 契约模型单元测试用例（零 Spring 容器，毫秒级验证）】
    // =========================================================================

    // 【注解】@Test：JUnit 5 Jupiter 核心注解，声明该方法为独立可执行测试用例。
    // 【原理】JUnit Platform 引擎在扫描测试类时反射识别带有 @Test 的方法，并为每个用例创建独立类实例保证状态隔离。
    // 【性质】[JUnit 5 强制] 必须导入 `org.junit.jupiter.api.Test`（严禁误导入旧版 JUnit 4 的 `org.junit.Test`）。
    @Test
    // 【注解】@DisplayName：JUnit 5 可读测试名称注解，在 IDE 测试树与 Gradle HTML 测试报告中展示中文业务语义。
    // 【原理】替代冗长难读的驼峰方法名，使测试套件本身成为可执行的「活需求文档」。
    // 【性质】[测试规范] 本仓库所有测试方法统一配备中文 @DisplayName。
    @DisplayName("ApiResponse.ok 应返回 200 状态码、业务数据与时间戳")
    void shouldCreateSuccessResponse() {
        // Arrange & Act：通过静态工厂创建携带 traceId 的成功响应信封
        ApiResponse<String> response = ApiResponse.ok("hello-flsp", "trace-001");

        // Assert：验证 Java Record 自动生成的无 `get` 前缀访问器（code() / message() / data() / traceId() / timestamp()）
        assertEquals(200, response.code());
        assertEquals("OK", response.message());
        assertEquals("hello-flsp", response.data());
        assertEquals("trace-001", response.traceId());
        assertNotNull(response.timestamp());
    }

    // 【注解】@Test：标记业务异常转统一错误信封测试用例
    @Test
    // 【注解】@DisplayName：描述 BusinessException 与 ApiResponse.error 的错误码对齐预期
    @DisplayName("ApiResponse.error 与 BusinessException 应保持错误码一致")
    void shouldCreateErrorResponseFromBusinessException() {
        // Arrange：构造 404 资源不存在业务异常
        BusinessException ex = new BusinessException(ErrorCode.NOT_FOUND, "项目不存在");
        // Act：模拟 GlobalExceptionHandler 将异常字段装入统一错误响应信封
        ApiResponse<Void> response = ApiResponse.error(ex.getCode(), ex.getMessage(), "trace-404");

        // Assert：核对错误码、提示文案及空载荷
        assertEquals(404, response.code());
        assertEquals("项目不存在", response.message());
        // 【验证】错误响应 data 必须为 null，确保序列化后被 @JsonInclude(NON_NULL) 剔除
        assertNull(response.data());
    }

    // 【注解】@Test：标记 PageQuery Builder 默认值回归测试用例
    @Test
    // 【注解】@DisplayName：说明本用例用于守卫 Lombok @Builder.Default 生效
    @DisplayName("PageQuery 默认值应为第 1 页、每页 20 条（验证 @Builder.Default 生效）")
    void shouldProvideDefaultPageQueryValues() {
        // Arrange & Act：【验证】若 PageQuery 字段漏写 @Builder.Default，此处会得到 0 而非 1 / 20
        PageQuery query = PageQuery.builder().build();
        // Assert：验证默认分页起点与每页条数
        assertEquals(1, query.getPage());
        assertEquals(20, query.getSize());
    }
}
