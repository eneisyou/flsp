package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】新增或更新技能条目的请求入参对象（sp_svc_resume_mybatis/.../dto/UpsertSkillRequest.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 接口请求模型（DTO）层。
 * - 【数据流向】
 *   前端或管理后台向 {@code POST /api/v1/resume/skills} 或 {@code PUT /api/v1/resume/skills/{id}} 提交 JSON ->
 *   {@code ResumeController} 通过 {@code @Valid} 自动校验 -> {@code ResumeMybatisService} 组装成 {@code SkillEntity} ->
 *   {@code SkillMapper} 执行显式 SQL 插入或动态 {@code <set>} 更新。
 * - 【对比学习】
 *   使用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}；各字段校验规则和中文提示与
 *   {@code sp_svc_resume_jpa} 完全一致，确保两套实现对外表现没有差异。
 */
public record UpsertSkillRequest(
        // 【注解】@NotBlank（Jakarta Bean Validation）：确保技能分类不能为空白，该字段同时用于 MyBatis `GROUP BY` 分类统计报表。
        // 【注解】@Size(max = 60)（Jakarta Bean Validation）：限制分类最多 60 个字符，与表 `t_skill.category VARCHAR(60)` 保持一致。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保技能名称包含有效文字，避免页面渲染出空名称的技能项。
        // 【注解】@Size(max = 80)：限制技能名称最多 80 个字符，与 `t_skill.name VARCHAR(80)` 保持一致。
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【注解】@Min(0)（Jakarta Bean Validation）：限制熟练度不能小于 0，防止负数拉低平均值统计或破坏进度条展示。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max(100)（Jakarta Bean Validation）：限制熟练度不能大于 100，与前端 0% 到 100% 的熟练度刻度保持一致。
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【注解】@Size(max = 255)：技能简介为选填项，填写时最多 255 个字符，与 `t_skill.summary VARCHAR(255)` 保持一致。
        @Size(max = 255) String summary,
        // 技能条目的展示排序权重，数值越小越靠前显示
        int displayOrder
) {
}
