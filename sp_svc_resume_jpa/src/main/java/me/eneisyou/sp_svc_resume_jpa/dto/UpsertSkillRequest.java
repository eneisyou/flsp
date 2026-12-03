package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】新增或更新技能条目的请求入参契约（采用 Java 25 不可变 Record + Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台调用 {@code POST /api/v1/resume/skills} 或 {@code PUT /api/v1/resume/skills/{id}} 提交 JSON，
 *   经 Controller 的 {@code @Valid} 校验通过后交给 {@code ResumeJpaService}，再转换为 {@code SkillEntity} 交由 Spring Data JPA {@code SkillRepository} 保存。
 * - 控制变量对照：本模块与 {@code sp_svc_resume_mybatis} 使用完全一致的入参契约与校验规则，确保同一份 HTTP 请求打到任意一个服务时，
 *   正常响应和 400 参数拦截提示都 100% 一致。
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 如果团队使用没有 record 语法的旧版 Java，需要通过 Lombok @Value 生成不可变请求类：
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
 * // 在 Java 25 里，原生 record 直接取代了 Lombok @Value，代码更紧凑且零第三方编译插件依赖。
 * }</pre>
 */
public record UpsertSkillRequest(
        // 【注解】@NotBlank：确保技能分类名称必须填写有效文本（例如 "Java / Spring"），这是后续按分类 GROUP BY 汇总统计的核心分组维度。
        // 【注解】@Size：将技能分类名称长度限制在 60 个字符以内，与数据库表 t_skill.category VARCHAR(60) 的列宽保持一致。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保技能条目名称不能为空白，避免前端技能矩阵渲染出无标题的空白行。
        // 【注解】@Size：将技能名称长度限制在 80 个字符以内，提前拦截超过 t_skill.name VARCHAR(80) 限制的异常输入。
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【注解】@Min：限制技能熟练度数值不能低于 0，防止出现负数导致前端百分比进度条布局错乱或统计均值失真。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max：限制技能熟练度数值不能超过 100，与前端技能矩阵满格 100% 的视觉上限严格对齐。
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【注解】@Size：技能要点简介允许为空，填写时不能超过 255 个字符，与 t_skill.summary VARCHAR(255) 数据库列定义一致。
        @Size(max = 255) String summary,
        // 技能在列表中的排序权重，数值越小越靠前展示，方便在后台自由调整重点技能的曝光顺序
        int displayOrder
) {
}
