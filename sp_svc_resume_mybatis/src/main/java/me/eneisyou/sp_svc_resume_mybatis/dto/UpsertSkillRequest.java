package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】新增或更新技能条目的请求入参契约（采用 Java 25 不可变 Record + Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台调用 {@code POST /api/v1/resume/skills} 或 {@code PUT /api/v1/resume/skills/{id}} 提交 JSON，
 *   经 Controller 的 {@code @Valid} 校验通过后交给 {@code ResumeMybatisService}，映射成可变 POJO {@code SkillEntity} 后由
 *   {@code SkillMapper} 执行原生 SQL 插入或动态 {@code <set>} 更新。
 * - 控制变量保证：校验规则和错误提示文字与 {@code sp_svc_resume_jpa} 100% 一致，确保两套实现对外表现完全等价。
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 如果运行环境尚未升级到支持 record 的现代 Java，等价的不可变请求 DTO 写法如下：
 * @Value
 * public class UpsertSkillRequest {
 *     @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category;
 *     @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name;
 *     @Min(value = 0, message = "熟练度不能小于 0")
 *     @Max(value = 100, message = "熟练度不能大于 100")
 *     int proficiency;
 *     @Size(max = 255) String summary;
 *     int displayOrder;
 * }
 * // 使用 Java 25 原生 record 后，不可变契约的表达更加直观，也不必再依赖外部编译插件生成样板代码。
 * }</pre>
 */
public record UpsertSkillRequest(
        // 【注解】@NotBlank：确保技能分类名称不能为空白，该字段也是后续 MyBatis GROUP BY 分类统计报表的主分组列。
        // 【注解】@Size：将技能分类名称长度控制在 60 个字符以内，与数据库表 t_skill.category VARCHAR(60) 严格对齐。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保技能条目名称非空白，避免前端技能矩阵出现无标题空项。
        // 【注解】@Size：限制技能名称最多 80 个字符，与数据库表 t_skill.name VARCHAR(80) 列宽保持一致。
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【注解】@Min：限制熟练度数值不能低于 0，防止出现负值污染平均值统计或撑坏进度条。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max：限制熟练度数值不能超过 100，严格对齐前端技能矩阵 0% 到 100% 的视觉刻度范围。
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【注解】@Size：技能要点摘要选填，填写时最多 255 个字符，对齐数据库表 t_skill.summary VARCHAR(255)。
        @Size(max = 255) String summary,
        // 技能在列表中的排序权重，数值越小越靠前展示
        int displayOrder
) {
}
