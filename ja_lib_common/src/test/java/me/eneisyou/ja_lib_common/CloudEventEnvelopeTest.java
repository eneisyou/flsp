package me.eneisyou.ja_lib_common;

// 导入被测事件信封类：ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/event/CloudEventEnvelope.java
import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
// 导入 JUnit 5 测试与展示标题注解
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// 导入可变哈希表用于构造带 null 值的测试输入，验证防御性不可变拷贝是否隔离外部修改
import java.util.HashMap;
import java.util.Map;

// 静态导入 JUnit 5 断言方法
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/// 【文件定位】CloudEvents 1.0 事件信封纯 Java 单元测试（ja_lib_common/src/test/java/me/eneisyou/ja_lib_common/CloudEventEnvelopeTest.java）
///
/// - 所属层级：后端测试金字塔最底层（纯 Java 单元测试，零 Spring、零网络，毫秒级执行）。
/// - 【作用与原理】
///   验证 [CloudEventEnvelope] 的三项核心契约：
///   1. 静态工厂 [#of] 自动补齐规范版本 `"1.0"`、媒体类型 `"application/json"`、随机 UUID 与当前 UTC 时间戳；
///   2. 紧凑构造器对 `data` 做防御性不可变拷贝（且兼容 `null` value），外部再修改原 Map 或尝试修改 `event.data()` 均不会污染事件；
///   3. 缺失必填路由字段 `source` 或 `type` 时立即抛出 `NullPointerException`，防止发出无法路由的残缺云事件。
/// - 【执行入口】`./gradlew :ja_lib_common:test --no-daemon` 与 `.github/workflows/put.yaml`。
class CloudEventEnvelopeTest {

    // 【注解】@Test（JUnit 5）：标记独立单元测试方法，验证标准字段自动补全与 data 防御性不可变拷贝。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中展示中文验证目标。
    @DisplayName("CloudEventEnvelope.of 应自动补齐 1.0 版本号、UUID、时间，并保护 data 不可变")
    void shouldCreateImmutableStandardCloudEvent() {
        // 准备一个外部可变 HashMap，并刻意放入一个 null 值，用来验证紧凑构造器用 LinkedHashMap 拷贝而不会像 Map.copyOf 那样遇到 null 崩溃
        Map<String, Object> rawData = new HashMap<>();
        rawData.put("reason", "update_project");
        rawData.put("optionalNote", null);

        // 执行：通过静态工厂创建标准 CloudEvents 1.0 信封
        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-resume-jpa",
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                "project:flsp-monorepo",
                "trace-ce-001",
                rawData
        );

        // 刻意篡改原始传入的 rawData，用于下方断言事件内部的 data 已断开外部引用
        rawData.put("reason", "mutated");

        // 断言规范版本号自动补齐为 "1.0"
        assertEquals(CloudEventEnvelope.SPEC_VERSION, event.specversion());
        // 断言负载类型自动补齐为 "application/json"
        assertEquals(CloudEventEnvelope.JSON_CONTENT_TYPE, event.datacontenttype());
        // 断言全局唯一事件 ID（UUID）已自动生成
        assertNotNull(event.id());
        // 断言事件发生时间已自动填充
        assertNotNull(event.time());
        // 断言路由来源、事件类型与链路追踪编号原样保存
        assertEquals("/sp-svc-resume-jpa", event.source());
        assertEquals(CloudEventEnvelope.TYPE_RESUME_UPDATED, event.type());
        assertEquals("trace-ce-001", event.traceId());
        // 断言事件内部 data 仍保持创建时的 "update_project"，未受外部篡改影响
        assertEquals("update_project", event.data().get("reason"));
        // 断言直接调用 event.data().put(...) 修改只读视图时会抛出 UnsupportedOperationException
        assertThrows(UnsupportedOperationException.class, () -> event.data().put("hack", "denied"));
    }

    // 【注解】@Test（JUnit 5）：标记异常分支单元测试，验证缺少必填路由字段时快速失败。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中说明检查 source 与 type 非空校验。
    @DisplayName("CloudEventEnvelope 缺少 source 或 type 时应立即抛出 NullPointerException")
    void shouldRejectMissingSourceOrType() {
        // 断言 source 为 null 时紧凑构造器中的 Objects.requireNonNull 立刻抛出 NullPointerException
        assertThrows(NullPointerException.class, () ->
                CloudEventEnvelope.of(null, CloudEventEnvelope.TYPE_RESUME_UPDATED, null, null, Map.of()));
        // 断言 type 为 null 时同样立刻抛出 NullPointerException
        assertThrows(NullPointerException.class, () ->
                CloudEventEnvelope.of("/sp-svc-resume-jpa", null, null, null, Map.of()));
    }
}
