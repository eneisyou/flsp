package me.eneisyou.jaxp.lib_common;

// 导入被测的跨模块不可变指令 Record（分别定义于 ResumeModuleApi.java 与 VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.UpdateProfileCommand;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
// 导入被测的进程内轻量事件 Record（定义于 ResumeUpdatedLocalEvent.java）
import me.eneisyou.jaxp.lib_common.event.ResumeUpdatedLocalEvent;
// 导入 JUnit 5 测试与展示标题注解
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// 导入不可变列表工具
import java.util.List;

// 静态导入 JUnit 5 断言方法
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 【文件定位】模块化单体跨模块契约指令与进程内事件单元测试（spring/lib_common/vmodel/d_put/java/me/eneisyou/jaxp/lib_common/ModuleContractsTest.java）
 *
 * - 所属层级：后端测试金字塔最底层（纯 Java 单元测试，零 Spring 容器，毫秒级执行）。
 * - 【作用与原理】
 *   验证 {@link ResumeUpdatedLocalEvent} 紧凑构造器的默认值补齐与空值拦截逻辑，
 *   以及 {@link UpdateProfileCommand}、{@link CreateProjectCommand}、{@link SubmitVisitorMessageCommand}
 *   三类跨模块同步调用指令 Record 的字段存取正确性。
 * - 【关联被测文件】
 *   - spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/event/ResumeUpdatedLocalEvent.java
 *   - spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java
 *   - spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java
 */
class ModuleContractsTest {

    // 【注解】@Test（JUnit 5）：标记独立单元测试，验证进程内事件工厂方法与紧凑构造器规整逻辑。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中以中文标明验证点。
    @DisplayName("ResumeUpdatedLocalEvent 工厂与紧凑构造器应补齐默认时间戳与原因")
    void shouldNormalizeResumeUpdatedLocalEvent() {
        // 正常路径：通过静态工厂创建事件，应保留来源模块、原因并自动填入当前 UTC 时间
        ResumeUpdatedLocalEvent event = ResumeUpdatedLocalEvent.of("svc_resume_mybatis", "profile_updated");
        assertEquals("svc_resume_mybatis", event.sourceModule());
        assertEquals("profile_updated", event.reason());
        assertNotNull(event.occurredAt());

        // 边界路径：传入纯空白 reason 与 null 时间戳，紧凑构造器应将其规整为 "unknown" 和非空时间
        ResumeUpdatedLocalEvent blankReason = new ResumeUpdatedLocalEvent("svc_resume_jpa", "  ", null);
        assertEquals("unknown", blankReason.reason());
        assertNotNull(blankReason.occurredAt());

        // 异常路径：来源模块 sourceModule 为 null 时应立即抛出 NullPointerException
        assertThrows(NullPointerException.class, () -> ResumeUpdatedLocalEvent.of(null, "test"));
    }

    // 【注解】@Test（JUnit 5）：标记独立单元测试，验证 3 个跨模块同步调用 Command Record 字段保留正确。
    @Test
    // 【注解】@DisplayName（JUnit 5）：在测试报告中说明测试 3 类跨模块指令对象。
    @DisplayName("跨模块 Command Record 应完整保留字段值")
    void shouldPreserveCrossModuleCommandFields() {
        // 构造个人档案更新指令，验证布尔值与字符串字段访问器返回值
        UpdateProfileCommand profileCmd = new UpdateProfileCommand(
                "Eneisyou", "Engineer", "Bio", "Tokyo", "a@b.com", "https://github.com/eneisyou", "avatar.glb", true
        );
        assertTrue(profileCmd.openToWork());
        assertEquals("Eneisyou", profileCmd.fullName());

        // 构造新增作品项目指令，验证 slug 与技术栈列表原样保存
        CreateProjectCommand projectCmd = new CreateProjectCommand(
                "demo", "Demo", "Sub", "Cat", "Sum", "Body", null, List.of("Java 25"), null, null, true, 1
        );
        assertEquals("demo", projectCmd.slug());
        assertEquals(List.of("Java 25"), projectCmd.techStack());

        // 构造提交访客留言/邀约指令，验证留言类型与访客信息完整保留
        SubmitVisitorMessageCommand msgCmd = new SubmitVisitorMessageCommand(
                "Mina", "Tokyo FinTech", "Recruiter", "mina@example.jp", "INTERVIEW_INVITE", "Hello"
        );
        assertEquals("INTERVIEW_INVITE", msgCmd.messageType());
    }
}
