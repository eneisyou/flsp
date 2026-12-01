package me.eneisyou.sp_svc_resume.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】新增/更新技能条目入参契约（MyBatis 独立全套 CRUD 链路入口 DTO）
 * <p>
 * - 上下游引用：
 *   * 入口：{@code ResumeController#createSkill}（POST）与 {@code #updateSkill}（PUT）；
 *   * 落库：经 {@code ResumeService} 映射为 {@code SkillRecord} 后交由 **MyBatis {@code SkillMapper}** 独立执行 SQL 写入。
 * - 教学对照：对比 {@link UpsertProjectRequest}（JPA 持久化链路），两者的 Web 入参校验层完全一致，
 *   差异集中在 Service 下方的持久层（ORM 实体管理 vs SQL 显式映射）。
 */
public record UpsertSkillRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 非空白约束，确保技能领域分类必填（由 Controller 的 @Valid 触发校验）。
        // 【注解】@Size：字符长度边界约束，`max = 60` 严格对齐 Liquibase 001 `t_skill.category VARCHAR(60)`。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保技能名称非空白
        // 【注解】@Size：限制技能名称长度 <= 80（对齐 t_skill.name VARCHAR(80)）
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【注解】@Min：Jakarta Bean Validation 数值下限约束，限制熟练度百分比 >= 0，避免前端进度条出现负值渲染异常。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max：Jakarta Bean Validation 数值上限约束，限制熟练度百分比 <= 100，与前端 SkillsColumnView 进度条满值严格对齐。
        // 【性质】[跨端数据一致性校验规范]
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【注解】@Size：限制技能亮点摘要 <= 255（对齐 t_skill.summary VARCHAR(255)，允许为 null）
        @Size(max = 255) String summary,
        // 技能展示排序权重（值越小排序越靠前）
        int displayOrder
) {
}
