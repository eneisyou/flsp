// 声明本记录类所属包路径，位于纯 Spring Data JPA 简历业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_resume_jpa.dto;

// 引入 Jakarta Bean Validation 数值上限校验注解
import jakarta.validation.constraints.Max;
// 引入 Jakarta Bean Validation 数值下限校验注解
import jakarta.validation.constraints.Min;
// 引入 Jakarta Bean Validation 非空白字符串校验注解
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】新增或更新技能条目的 HTTP 请求入参对象（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertSkillRequest.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Web 请求模型（DTO）层。
 * - 【作用与原理】
 *   统一承载 {@code POST /api/v1/resume/skills}（新增）和 <code>PUT /api/v1/resume/skills/{id}</code>（更新）的 JSON 请求体，
 *   在进入业务层前即完成分类、名称、简介长度以及熟练度 0~100 合法区间的校验。
 * - 【数据流向】
 *   客户端提交 JSON -&gt; Jackson 3 反序列化为本 {@code record} -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java} 上的 {@code @Valid} 校验 -&gt;
 *   传入 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} -&gt;
 *   复制到 {@code SkillEntity} -&gt; {@code SkillRepository#save} 写入表 {@code resume.t_skill}
 *   （表结构见 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 * - 【对比学习】
 *   - 使用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}；
 *   - 与对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertSkillRequest.java}
 *     的所有校验规则与中文报错信息 100% 一致，确保两套服务对外行为完全相同。
 */
public record UpsertSkillRequest(
        // 【参数】技能所属分类名称（如 `"Java / Spring"`），同时作为 `SkillRepository#aggregateByCategory` 的 JPQL `GROUP BY` 分组维度；
        // 写入表列 `resume.t_skill.category`（VARCHAR(60) NOT NULL）
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：禁止分类为空或纯空格，失败由 `GlobalExceptionHandler` 返回 HTTP 400。
        // 【注解】@Size(max = 60)（来自 Jakarta Bean Validation）：限制最大 60 字符，对齐 `t_skill.category VARCHAR(60)`；等效于 Hibernate 专有 `@Length(max = 60)`。
        @NotBlank(message = "技能分类不能为空") @Size(max = 60) String category,
        // 【参数】具体技能名称；写入表列 `resume.t_skill.name`（VARCHAR(80) NOT NULL）
        // 【注解】@NotBlank：确保技能名称非空白。
        // 【注解】@Size(max = 80)：限制最大 80 字符，对齐 `t_skill.name VARCHAR(80)`。
        @NotBlank(message = "技能名称不能为空") @Size(max = 80) String name,
        // 【参数】技能熟练度百分比整数（合法区间 0~100）；写入表列 `resume.t_skill.proficiency`（INT NOT NULL）并参与均值/最大值统计
        // 【注解】@Min(0)（来自 Jakarta Bean Validation）：限制不小于 0，防止负数拉低均值或破坏进度条；与下方 `@Max(100)` 组合等效于 Hibernate 专有 `@Range(min = 0, max = 100)`，
        //   拆分为两个标准注解既不绑定特定校验实现，又能分别给出上下越界的精准中文提示。
        @Min(value = 0, message = "熟练度不能小于 0")
        // 【注解】@Max(100)（来自 Jakarta Bean Validation）：限制不大于 100，对齐前端 100% 满格刻度。
        @Max(value = 100, message = "熟练度不能大于 100")
        int proficiency,
        // 【参数】技能要点简介，选填项；写入表列 `resume.t_skill.summary`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：非 null 时限制最大 255 字符，对齐 `t_skill.summary VARCHAR(255)`。
        @Size(max = 255) String summary,
        // 【参数】技能列表排序权重（数值越小越靠前）；基本类型 `int` 缺省按 `0` 处理，写入 `resume.t_skill.display_order`（INT NOT NULL）
        int displayOrder
) {
    // Java record 自动生成全参规范构造器与字段访问器，无需额外方法体
}
