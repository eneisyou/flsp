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
 * 【文件定位】纯 Java 公共库单元测试（ja_lib_common/.../ApiResponseTest.java）
 * <p>
 * - 所属层级：测试金字塔最底层 —— 不启动 Spring 容器、不连数据库和网络的纯单元测试。
 * - 【作用与原理】
 *   在几十毫秒内验证 {@link ApiResponse}、{@link BusinessException}、{@link ErrorCode} 和 {@link PageQuery}
 *   的核心行为是否正确，尤其是防回归验证 Lombok 的 {@code @Builder.Default} 没有因为误删注解而退化成 0。
 * - 【对比学习】本仓库完整演示了测试金字塔的 4 个层次：
 *   1. 纯单元测试（本类以及微服务里的 Service 单元测试）—— 毫秒级执行，零框架启动；
 *   2. 自动配置测试（{@code sp_lib_config/.../AutoConfigurationTest}）—— 用轻量的 {@code ApplicationContextRunner} 测自动装配；
 *   3. 分层切片测试（如 {@code @WebMvcTest}、{@code @DataJpaTest}）—— 只加载 Web 层或数据库层；
 *   4. 全链路集成测试（{@code @SpringBootTest} + Testcontainers 真实 PostgreSQL）—— 验证完整系统行为。
 */
// 【规则级别】[工程规范] JUnit 5 不要求测试类和测试方法写成 `public`，使用默认包级可见即可，代码更简洁。
class ApiResponseTest {

    // =========================================================================
    // 【分区】响应包装、业务异常与分页默认值单元测试
    // =========================================================================

    // 【注解】@Test（来自 JUnit 5 `org.junit.jupiter.api.Test`）：告诉测试引擎把下面这个方法当成一个独立测试用例来运行。
    // 【规则级别】[框架强制] 必须导入 JUnit 5 的 `org.junit.jupiter.api.Test`，不要误导入旧版 JUnit 4 的 `org.junit.Test`。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：为当前测试用例提供通俗的中文名称，方便在 IDE 测试树和 Gradle 测试报告中阅读。
    // 【规则级别】[工程规范] 本项目所有后端测试用例都统一使用中文 `@DisplayName` 说明验收目标。
    @DisplayName("ApiResponse.ok 应返回 200 状态码、业务数据与时间戳")
    void shouldCreateSuccessResponse() {
        // 准备并执行：调用静态工厂构造带链路追踪编号的成功返回对象
        ApiResponse<String> response = ApiResponse.ok("hello-flsp", "trace-001");

        // 断言验证：Java 25 record 自动生成的读取方法不带 `get` 前缀（直接叫 code()、message()、data() 等）
        assertEquals(200, response.code());
        assertEquals("OK", response.message());
        assertEquals("hello-flsp", response.data());
        assertEquals("trace-001", response.traceId());
        assertNotNull(response.timestamp());
    }

    // 【注解】@Test（来自 JUnit 5）：标记这是一个独立测试用例，验证业务异常与统一错误返回的状态码和文案保持一致。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中用中文标明本用例检查 `BusinessException` 转 `ApiResponse.error` 的一致性。
    @DisplayName("ApiResponse.error 与 BusinessException 应保持错误码一致")
    void shouldCreateErrorResponseFromBusinessException() {
        // 准备：构造一个 404 资源不存在的业务异常
        BusinessException ex = new BusinessException(ErrorCode.NOT_FOUND, "项目不存在");
        // 执行：模拟 GlobalExceptionHandler 捕获异常后组装统一 JSON 错误返回
        ApiResponse<Void> response = ApiResponse.error(ex.getCode(), ex.getMessage(), "trace-404");

        // 断言：确认错误码和提示语准确无误，且错误返回里的 data 必须为 null（序列化时会被 @JsonInclude(NON_NULL) 自动省略）
        assertEquals(404, response.code());
        assertEquals("项目不存在", response.message());
        assertNull(response.data());
    }

    // 【注解】@Test（来自 JUnit 5）：标记这是一个独立回归测试用例，防止未来误删 `PageQuery` 上的 `@Builder.Default`。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中说明本用例验证 `PageQuery.builder().build()` 的默认分页值。
    @DisplayName("PageQuery 默认值应为第 1 页、每页 20 条（验证 @Builder.Default 生效）")
    void shouldProvideDefaultPageQueryValues() {
        // 准备并执行：不传任何参数直接用 Builder 构建分页对象；若漏写 @Builder.Default，这里会拿到 0 而不是 1 和 20
        PageQuery query = PageQuery.builder().build();

        // 断言：确认默认从第 1 页开始，每页默认查询 20 条
        assertEquals(1, query.getPage());
        assertEquals(20, query.getSize());
    }
}
