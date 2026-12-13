package me.eneisyou.ja_lib_common;

import me.eneisyou.ja_lib_common.api.ResumeModuleApi.CreateProjectCommand;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi.UpdateProfileCommand;
import me.eneisyou.ja_lib_common.api.VisitorModuleApi.SubmitVisitorMessageCommand;
import me.eneisyou.ja_lib_common.event.ResumeUpdatedLocalEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// 【文件定位】模块化单体跨模块契约与进程内事件单元测试（ja_lib_common/.../ModuleContractsTest.java）
class ModuleContractsTest {

    @Test
    @DisplayName("ResumeUpdatedLocalEvent 工厂与紧凑构造器应补齐默认时间戳与原因")
    void shouldNormalizeResumeUpdatedLocalEvent() {
        ResumeUpdatedLocalEvent event = ResumeUpdatedLocalEvent.of("sp_svc_resume_mybatis", "profile_updated");
        assertEquals("sp_svc_resume_mybatis", event.sourceModule());
        assertEquals("profile_updated", event.reason());
        assertNotNull(event.occurredAt());

        ResumeUpdatedLocalEvent blankReason = new ResumeUpdatedLocalEvent("sp_svc_resume_jpa", "  ", null);
        assertEquals("unknown", blankReason.reason());
        assertNotNull(blankReason.occurredAt());

        assertThrows(NullPointerException.class, () -> ResumeUpdatedLocalEvent.of(null, "test"));
    }

    @Test
    @DisplayName("跨模块 Command Record 应完整保留字段值")
    void shouldPreserveCrossModuleCommandFields() {
        UpdateProfileCommand profileCmd = new UpdateProfileCommand(
                "Eneisyou", "Engineer", "Bio", "Tokyo", "a@b.com", "https://github.com/eneisyou", "avatar.glb", true
        );
        assertTrue(profileCmd.openToWork());
        assertEquals("Eneisyou", profileCmd.fullName());

        CreateProjectCommand projectCmd = new CreateProjectCommand(
                "demo", "Demo", "Sub", "Cat", "Sum", "Body", null, List.of("Java 25"), null, null, true, 1
        );
        assertEquals("demo", projectCmd.slug());
        assertEquals(List.of("Java 25"), projectCmd.techStack());

        SubmitVisitorMessageCommand msgCmd = new SubmitVisitorMessageCommand(
                "Mina", "Tokyo FinTech", "Recruiter", "mina@example.jp", "INTERVIEW_INVITE", "Hello"
        );
        assertEquals("INTERVIEW_INVITE", msgCmd.messageType());
    }
}
