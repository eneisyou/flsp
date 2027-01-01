package me.eneisyou.jaxp.lib_common;

// 导入被测的 4 个纯 Java 公共类（全部位于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/）
import me.eneisyou.jaxp.lib_common.exception.BusinessException;
import me.eneisyou.jaxp.lib_common.exception.ErrorCode;
import me.eneisyou.jaxp.lib_common.model.ApiResponse;
import me.eneisyou.jaxp.lib_common.model.PageQuery;
// 导入 JUnit 5 Jupiter 核心测试注解（切勿误导入旧版 JUnit 4 的 org.junit.Test）
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// 静态导入 JUnit 5 断言方法，使测试体内可以直接写 assertEquals(...)、assertNotNull(...)、assertNull(...)
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 【文件定位】公共响应包装、业务异常与分页入参纯单元测试（spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ApiResponseTest.java）
 *
 * - 所属层级：后端测试金字塔最底层（纯 Java 单元测试，零 Spring 容器、零 Docker、毫秒级反馈）。
 * - 【作用与原理】
 *   验证 {@link ApiResponse}、{@link BusinessException}、{@link ErrorCode} 与 {@link PageQuery} 的核心行为，
 *   重点防止回归：例如确保 {@link PageQuery} 上的 {@code @Builder.Default} 注解没有被误删导致默认页码退化为 0。
 * - 【执行入口】
 *   - 本地运行：{@code ./mvnw -pl lib_common test}
 *   - CI 自动执行：.github/workflows/put.yml（零容器 PUT 门禁）
 */
// 语法说明：JUnit 5 允许测试类与测试方法使用包级默认可见性（省略 public），代码更精简。
class ApiResponseTest {

    // =========================================================================
    // 【分区】响应包装、业务异常与分页默认值单元测试
    // =========================================================================

    // 【注解】@Test（JUnit 5 org.junit.jupiter.api.Test）：
    //   - 效果：将下方方法注册为独立可执行的单元测试用例，由根 pom.xml 配置的 Maven Surefire 插件自动发现并运行；
    //   - 注意：不同于旧版 JUnit 4 的 org.junit.Test（已废弃），JUnit 5 版本不支持 expected/timeout 属性，异常验证统一改用 assertThrows(...)。
    @Test
    // 【注解】@DisplayName（JUnit 5 展示标题注解）：
    //   - 效果：在 IDE 测试树和 Surefire 测试报告中用中文替换枯燥的英文方法名，直接说明本条测试验证什么业务规则。
    @DisplayName("ApiResponse.ok 应返回 200 状态码、业务数据与时间戳")
    void shouldCreateSuccessResponse() {
        // 调用被测工厂方法 ApiResponse.ok(data, traceId) 构造带链路追踪编号的成功响应
        ApiResponse<String> response = ApiResponse.ok("hello-jaxp", "trace-001");

        // 断言状态码为 200（Java record 自动生成无 get 前缀的访问器 code()）
        assertEquals(200, response.code());
        // 断言成功默认文案固定为 "OK"
        assertEquals("OK", response.message());
        // 断言泛型业务载荷原样保留
        assertEquals("hello-jaxp", response.data());
        // 断言链路追踪编号原样保留
        assertEquals("trace-001", response.traceId());
        // 断言工厂方法自动填入了非空 UTC 时间戳
        assertNotNull(response.timestamp());
    }

    // 【注解】@Test（JUnit 5）：标记独立测试用例，验证 BusinessException 与 ApiResponse.error 的错误码传递一致性。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中说明本用例验收目标。
    @DisplayName("ApiResponse.error 与 BusinessException 应保持错误码一致")
    void shouldCreateErrorResponseFromBusinessException() {
        // 准备：用 ErrorCode.NOT_FOUND（404）配合自定义中文详情构造业务异常
        BusinessException ex = new BusinessException(ErrorCode.NOT_FOUND, "项目不存在");
        // 执行：模拟 spring/lib_config/.../web/GlobalExceptionHandler.java 提取异常字段组装统一错误响应
        ApiResponse<Void> response = ApiResponse.error(ex.getCode(), ex.getMessage(), "trace-404");

        // 断言错误码透传为 404
        assertEquals(404, response.code());
        // 断言自定义中文文案原样透传，未被默认文案覆盖
        assertEquals("项目不存在", response.message());
        // 断言错误响应的 data 必须为 null（序列化 JSON 时由 @JsonInclude(NON_NULL) 自动省略）
        assertNull(response.data());
    }

    // 【注解】@Test（JUnit 5）：标记独立回归测试用例，守卫 PageQuery 的 Lombok @Builder.Default 注解。
    @Test
    // 【注解】@DisplayName（JUnit 5）：说明本用例验证不传参构造 PageQuery 时的默认分页边界。
    @DisplayName("PageQuery 默认值应为第 1 页、每页 20 条（验证 @Builder.Default 生效）")
    void shouldProvideDefaultPageQueryValues() {
        // 执行：不设任何属性直接通过 Lombok Builder 构造实例；若漏写 @Builder.Default，此处 page/size 会变成 0
        PageQuery query = PageQuery.builder().build();

        // 断言默认页码为 1（满足 @Min(1) 校验规则）
        assertEquals(1, query.getPage());
        // 断言默认每页条数为 20（满足 @Min(1) 且 @Max(100) 校验规则）
        assertEquals(20, query.getSize());
    }
}
