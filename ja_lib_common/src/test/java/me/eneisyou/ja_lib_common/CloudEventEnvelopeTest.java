package me.eneisyou.ja_lib_common;

import me.eneisyou.ja_lib_common.event.CloudEventEnvelope;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 【文件定位】CloudEvents 1.0 事件信封纯 Java 单元测试（ja_lib_common/.../CloudEventEnvelopeTest.java）
 * <p>
 * - 所属层级：测试金字塔最底层（纯 Java 单元测试，零 Spring 容器、零网络，毫秒级执行）。
 * - 【作用与原理】
 *   验证 {@link CloudEventEnvelope} 静态工厂自动补齐规范版本号、UUID 与时间戳，
 *   验证对 {@code data} 映射的防御性只读拷贝生效（防止外部修改污染已构造事件），
 *   并验证缺失必填字段 {@code source}/{@code type} 时立即快速失败。
 */
class CloudEventEnvelopeTest {

    // 【注解】@Test（来自 JUnit 5）：标记独立单元测试方法，验证静态工厂自动补全标准 CloudEvents 1.0 必填字段。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：在测试报告中展示通俗中文验收目标。
    @DisplayName("CloudEventEnvelope.of 应自动补齐 1.0 版本号、UUID、时间，并保护 data 不可变")
    void shouldCreateImmutableStandardCloudEvent() {
        Map<String, Object> rawData = new HashMap<>();
        rawData.put("reason", "update_project");
        rawData.put("optionalNote", null);

        CloudEventEnvelope event = CloudEventEnvelope.of(
                "/sp-svc-resume-jpa",
                CloudEventEnvelope.TYPE_RESUME_UPDATED,
                "project:flsp-monorepo",
                "trace-ce-001",
                rawData
        );

        // 改动原始传入的 Map，验证事件内部保存的 data 已经做过防御性拷贝不受影响
        rawData.put("reason", "mutated");

        assertEquals(CloudEventEnvelope.SPEC_VERSION, event.specversion());
        assertEquals(CloudEventEnvelope.JSON_CONTENT_TYPE, event.datacontenttype());
        assertNotNull(event.id());
        assertNotNull(event.time());
        assertEquals("/sp-svc-resume-jpa", event.source());
        assertEquals(CloudEventEnvelope.TYPE_RESUME_UPDATED, event.type());
        assertEquals("trace-ce-001", event.traceId());
        assertEquals("update_project", event.data().get("reason"));
        assertThrows(UnsupportedOperationException.class, () -> event.data().put("hack", "denied"));
    }

    // 【注解】@Test（来自 JUnit 5）：验证缺少必填路由字段时构造器立即抛出空指针异常，避免发出残缺事件。
    @Test
    // 【注解】@DisplayName（来自 JUnit 5）：说明本用例检查 source 与 type 必填防呆校验。
    @DisplayName("CloudEventEnvelope 缺少 source 或 type 时应立即抛出 NullPointerException")
    void shouldRejectMissingSourceOrType() {
        assertThrows(NullPointerException.class, () ->
                CloudEventEnvelope.of(null, CloudEventEnvelope.TYPE_RESUME_UPDATED, null, null, Map.of()));
        assertThrows(NullPointerException.class, () ->
                CloudEventEnvelope.of("/sp-svc-resume-jpa", null, null, null, Map.of()));
    }
}
