package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 【文件定位】新增或更新项目作品的请求入参对象（sp_svc_resume_mybatis/.../dto/UpsertProjectRequest.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 接口请求模型（DTO）层。
 * - 【数据流向】
 *   前端或管理后台向 {@code POST /api/v1/resume/projects} 或 {@code PUT /api/v1/resume/projects/{id}} 提交 JSON ->
 *   {@code ResumeController} 触发 {@code @Valid} 参数校验 -> {@code ResumeMybatisService} 把本对象转换成 {@code ProjectEntity} ->
 *   {@code ProjectMapper} 执行显式 SQL 插入或带乐观锁版本的更新。
 * - 【避坑提醒】
 *   即使 MyBatis 使用的是普通 Java 对象而不是 JPA 受管实体，也不能把 {@code ProjectEntity} 直接当作 Controller 入参；
 *   必须通过独立请求对象把客户端可修改的字段与服务端控制的 {@code id}、{@code version}、{@code createdAt} 隔离开，
 *   防止外部请求体伪造主键或版本号绕过乐观锁检查。
 * - 【对比学习】
 *   使用 Java 25 原生 {@code record} 直接替代旧版 Lombok {@code @Value}，并且所有字段校验规则和报错提示均与
 *   {@code sp_svc_resume_jpa} 保持完全一致。
 */
public record UpsertProjectRequest(
        // 【注解】@NotBlank（Jakarta Bean Validation）：确保项目唯一标识 `slug` 不能为空白，它用于拼接前端详情页路径 `/projects/:slug`。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern（Jakarta Bean Validation）：限制 `slug` 只能包含小写字母、数字和连字符，避免空格或特殊字符破坏路由或引入路径风险。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size(max = 80)（Jakarta Bean Validation）：限制 `slug` 最多 80 个字符，与 `t_project.slug VARCHAR(80)` 保持一致。
        @Size(max = 80)
        String slug,
        // 【注解】@NotBlank：确保项目主标题必须包含有效文字，避免列表页和详情页显示空标题。
        // 【注解】@Size(max = 120)：限制主标题最多 120 个字符，与 `t_project.title VARCHAR(120)` 一致。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【注解】@Size(max = 180)：副标题为选填项，填写时最多 180 个字符，与 `t_project.subtitle VARCHAR(180)` 一致。
        @Size(max = 180) String subtitle,
        // 【注解】@NotBlank：确保项目分类不为空白，避免前端卡片出现空白分类标签。
        // 【注解】@Size(max = 60)：限制分类最多 60 个字符，与 `t_project.category VARCHAR(60)` 一致。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保列表卡片摘要必须填写有效内容。
        // 【注解】@Size(max = 400)：限制摘要最多 400 个字符，与 `t_project.summary VARCHAR(400)` 一致。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 项目详情页的完整长文本正文，对应数据库的 `TEXT` 列，允许暂时为空
        String content,
        // 【注解】@Size(max = 255)：限制封面图链接最多 255 个字符，与 `t_project.cover_url VARCHAR(255)` 一致。
        @Size(max = 255) String coverUrl,
        // 前端提交的技术栈标签列表，写入数据库前会由 Service 用逗号拼成字符串存进 `tech_stack_csv` 列
        List<String> techStack,
        // 【注解】@Size(max = 255)：限制代码仓库地址最多 255 个字符，与 `t_project.repo_url VARCHAR(255)` 一致。
        @Size(max = 255) String repoUrl,
        // 【注解】@Size(max = 255)：限制在线演示链接最多 255 个字符，与 `t_project.demo_url VARCHAR(255)` 一致。
        @Size(max = 255) String demoUrl,
        // 是否标记为精选高亮项目，用于首页突出展示及 `/analytics` 接口统计精选数量
        boolean highlight,
        // 项目列表排序权重，数值越小排序越靠前
        int displayOrder
) {
}
