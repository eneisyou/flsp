package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 【L1 文件定位】新增或更新精选项目作品的请求入参契约（采用 Java 25 不可变 Record + Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台调用 {@code POST /api/v1/resume/projects} 或 {@code PUT /api/v1/resume/projects/{id}} 传入 JSON，
 *   校验通过后交给 {@code ResumeMybatisService}，由其构造纯 POJO {@code ProjectEntity} 并调用 {@code ProjectMapper} 执行显式 SQL 写入。
 * - 安全边界说明：即使 MyBatis 使用的是纯 POJO 实体而不是 JPA 受管实体，依然严禁直接把 {@code ProjectEntity} 当作 Controller 入参，
 *   防止外部调用方在请求体里伪造 {@code id}、{@code version} 或 {@code createdAt} 绕过服务端的并发版本控制！
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 在 Java 引入 record 之前，实现不可变请求对象通常需要在类上标注 Lombok @Value：
 * @Value
 * public class UpsertProjectRequest {
 *     @NotBlank(message = "项目标识 slug 不能为空")
 *     @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
 *     @Size(max = 80)
 *     String slug;
 *     @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title;
 *     @Size(max = 180) String subtitle;
 *     @NotBlank(message = "分类不能为空") @Size(max = 60) String category;
 *     @NotBlank(message = "简介不能为空") @Size(max = 400) String summary;
 *     String content;
 *     @Size(max = 255) String coverUrl;
 *     List<String> techStack;
 *     @Size(max = 255) String repoUrl;
 *     @Size(max = 255) String demoUrl;
 *     boolean highlight;
 *     int displayOrder;
 * }
 * // 在 Java 25 中直接使用 record 可以原生表达只读契约，不再需要 Lombok 参与请求 DTO 的字节码生成。
 * }</pre>
 */
public record UpsertProjectRequest(
        // 【注解】@NotBlank：确保项目唯一标识 slug 不能为空白，它是前端作品详情页地址 /projects/:slug 的核心组成部分。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern：使用正则表达式限制 slug 只允许小写字母、数字和连字符，防止空格或特殊符号破坏前端路由或引发路径穿越安全隐患。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size：将 slug 最大长度限制在 80 个字符以内，与 Liquibase 001 脚本里的 t_project.slug VARCHAR(80) 严格保持一致。
        @Size(max = 80)
        String slug,
        // 【注解】@NotBlank：确保项目主标题填写有效文字，避免列表和详情页展示空标题。
        // 【注解】@Size：限制项目主标题最多 120 个字符，对齐数据库列 t_project.title VARCHAR(120)。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【注解】@Size：项目副标题为选填字段，填写时最多 180 个字符，对齐数据库列 t_project.subtitle VARCHAR(180)。
        @Size(max = 180) String subtitle,
        // 【注解】@NotBlank：确保每个项目作品都归属于明确的技术分类标签，防止前端列表渲染出空白分组徽章。
        // 【注解】@Size：限制项目分类长度不超过 60 个字符，对齐数据库列 t_project.category VARCHAR(60)。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保作品集列表卡片的简介摘要必须包含有效文本，避免前端作品卡片出现大片空白。
        // 【注解】@Size：限制卡片摘要长度不超过 400 个字符，对齐数据库列 t_project.summary VARCHAR(400)。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 项目详情页完整长文本正文，对应数据库 TEXT 类型列，允许暂时为空
        String content,
        // 【注解】@Size：限制封面图片链接长度不超过 255 个字符，对齐数据库列 t_project.cover_url VARCHAR(255)。
        @Size(max = 255) String coverUrl,
        // 前端传入的技术栈标签列表，Service 写入数据库前会将其按逗号拼接成字符串存入 tech_stack_csv 列
        List<String> techStack,
        // 【注解】@Size：限制代码仓库地址长度不超过 255 个字符，对齐数据库列 t_project.repo_url VARCHAR(255)。
        @Size(max = 255) String repoUrl,
        // 【注解】@Size：限制在线演示链接长度不超过 255 个字符，对齐数据库列 t_project.demo_url VARCHAR(255)。
        @Size(max = 255) String demoUrl,
        // 是否标记为精选高亮项目，用于首页置顶突出展示及 /analytics 接口统计精选项目数量
        boolean highlight,
        // 项目在作品列表中的展示排序权重，数值越小排列位置越靠前
        int displayOrder
) {
}
