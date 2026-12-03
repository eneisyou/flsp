package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 【L1 文件定位】新增或更新精选项目作品的请求入参契约（采用 Java 25 不可变 Record + Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台通过 {@code POST /api/v1/resume/projects} 或 {@code PUT /api/v1/resume/projects/{id}} 传入 JSON，
 *   经 Controller 入口的 {@code @Valid} 校验无误后交给 {@code ResumeJpaService}，再转换为受管的 {@code ProjectEntity} 持久化到数据库。
 * - 为什么坚决不能直接把数据库实体 {@code ProjectEntity} 当作 Controller 的请求入参？
 *   因为直接接收实体类会导致严重的「批量赋值安全漏洞（Mass Assignment）」，恶意调用方可以在 JSON 里伪造 {@code id}、{@code version} 或 {@code createdAt}
 *   从而篡改别人的记录或绕过乐观锁校验；将外部入参 DTO 与内部持久化实体彻底分离，是企业后端最基础的安全防线。
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 在引入 Java record 之前，创建全字段 private final 的不可变请求类通常要写 Lombok @Value：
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
 * // 如今在 Java 25 中直接使用 record，既保留了不可变数据的全部安全优势，又省去了 Lombok 编译期插件介入。
 * }</pre>
 */
public record UpsertProjectRequest(
        // 【注解】@NotBlank：确保项目对外唯一标识 slug 必须填写非空白字符串，防止生成无法访问的空路由地址。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern：使用正则表达式强制 slug 只能由小写英文字母、数字和中划线组成，因为前端详情页地址 /projects/:slug 会直接拼接该值，限制字符集能避免 URL 乱码与路径穿越风险。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size：将项目 slug 长度限制在 80 个字符以内，与 Liquibase 001 脚本里 t_project.slug VARCHAR(80) 的列定义严格对齐。
        @Size(max = 80)
        String slug,
        // 【注解】@NotBlank：确保项目主标题不能为空白，卡片列表和详情页都需要展示该主标题。
        // 【注解】@Size：将项目主标题限制在 120 个字符以内，提前拦截超过 t_project.title VARCHAR(120) 容量的请求。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【注解】@Size：副标题允许留空，填写时长度不得超过 180 个字符，与 t_project.subtitle VARCHAR(180) 保持一致。
        @Size(max = 180) String subtitle,
        // 【注解】@NotBlank：确保每个项目都归属于明确的技术分类，便于前端展示分类徽章和筛选。
        // 【注解】@Size：将项目分类名称限制在 60 个字符以内，对齐数据库表 t_project.category VARCHAR(60)。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank：确保项目卡片摘要非空白，用于作品集列表页的一句话核心卖点展示。
        // 【注解】@Size：将项目摘要限制在 400 个字符以内，对齐数据库表 t_project.summary VARCHAR(400)。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 项目详情页的完整长文本说明，数据库使用无固定长度限制的 TEXT 列保存，允许在新建草稿时暂时为空
        String content,
        // 【注解】@Size：限制封面图片链接长度不超过 255 个字符，与数据库列 t_project.cover_url VARCHAR(255) 一致。
        @Size(max = 255) String coverUrl,
        // 前端以 JSON 字符串数组传入技术栈标签（例如 ["Java 25", "Flutter"]），Service 层在落库前会将其安全拼接成逗号分隔文本写入 tech_stack_csv 列
        List<String> techStack,
        // 【注解】@Size：限制开源代码仓库链接不超过 255 个字符，对齐数据库列 t_project.repo_url VARCHAR(255)。
        @Size(max = 255) String repoUrl,
        // 【注解】@Size：限制在线演示地址不超过 255 个字符，对齐数据库列 t_project.demo_url VARCHAR(255)。
        @Size(max = 255) String demoUrl,
        // 标记该项目是否为精选高亮作品，开启后会计入 /api/v1/resume/analytics 接口返回的精选项目总数统计
        boolean highlight,
        // 控制项目在作品集页面里的排列顺序，数值越小排在越靠前的位置
        int displayOrder
) {
}
