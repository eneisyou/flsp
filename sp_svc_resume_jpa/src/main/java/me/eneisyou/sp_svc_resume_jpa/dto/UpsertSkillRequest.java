package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】新增或更新技能条目的 HTTP 请求参数对象（sp_svc_resume_jpa/.../dto/UpsertSkillRequest.java）
 * <p>
 * - 所属层级：接口入参模型层（DTO）。
 * - 【数据流向】
 *   前端或管理后台发送 {@code POST /api/v1/resume/skills} 或 {@code PUT /api/v1/resume/skills/{id}} JSON 请求体 ->
 *   Jackson 3 反序列化为本 {@code record} -> {@code ResumeController} 上的 {@code @Valid} 执行参数校验 ->
 *   {@code ResumeJpaService} 将合法字段写入 {@code SkillEntity} 并交由 {@code SkillRepository} 保存到 {@code t_skill} 表。
 * - 【对比学习】
 *   1. 与 {@code sp_svc_resume_mybatis} 中的同名入参类保持完全一致的字段名与校验规则，保证同一请求发到两个服务时，
 *      成功响应与 400 错误提示完全相同；
 *   2. 在没有 {@code record} 的旧版 Java 8/11 中，等价的不可变请求对象需要借助 Lombok {@code @Value}：
 * <pre>{@code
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
 * }</pre>
 *   Java 25 使用原生 {@code record} 即可取代 Lombok {@code @Value}，减少编译期插件介入。
 */
public record UpsertSkillRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求技能分类不能为空白（如 `"Java / Spring"`），它是后续 `GROUP BY` 分类统计的分组维度。
        // 【注解】@Size(max = 60)（来自 Jakarta Bean Validation）：限制分类名最长 60 个字符，对齐 `t_skill.category VARCHAR(60)`。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求技能名称不能为空白，避免前端技能列表渲染出空白项。
        // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：限制技能名最长 80 个字符，对齐 `t_skill.name VARCHAR(80)`。
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【注解】@Min(0)（来自 Jakarta Bean Validation）：限制熟练度不小于 0，防止负数破坏前端百分比进度条或拉低统计均值。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max(100)（来自 Jakarta Bean Validation）：限制熟练度不超过 100，与前端 100% 满格进度条上限一致。
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：技能摘要选填，填写时最长 255 个字符，对齐 `t_skill.summary VARCHAR(255)`。
        @Size(max = 255) String summary,
        // 【作用与原理】技能在列表中的排序权重，数值越小越靠前展示。
        int displayOrder
) {
}
