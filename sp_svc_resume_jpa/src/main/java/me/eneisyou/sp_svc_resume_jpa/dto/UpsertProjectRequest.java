package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 【文件定位】新增或更新精选项目作品的 HTTP 请求参数对象（sp_svc_resume_jpa/.../dto/UpsertProjectRequest.java）
 * <p>
 * - 所属层级：接口入参模型层（DTO）。
 * - 【数据流向】
 *   前端或管理后台发送 {@code POST /api/v1/resume/projects} 或 {@code PUT /api/v1/resume/projects/{id}} JSON 请求体 ->
 *   Jackson 3 反序列化为本 {@code record} -> {@code ResumeController} 上的 {@code @Valid} 执行字段校验 ->
 *   {@code ResumeJpaService} 将合法字段复制到受管的 {@code ProjectEntity} 后由 JPA 写入 {@code t_project} 表。
 * - 【避坑提醒】
 *   绝对不能直接把数据库实体 {@code ProjectEntity} 当作 Controller 的请求入参！
 *   否则外部调用方可以在 JSON 中恶意传入 {@code id}、{@code version} 或 {@code createdAt}（批量赋值漏洞），
 *   轻则篡改主键或创建时间，重则绕过乐观锁版本号检查。把外部入参 DTO 与内部持久化实体彻底分开，是后端最基本的安全边界。
 * - 【对比学习】在没有 {@code record} 的旧版 Java 8/11 中，不可变入参类通常需要用 Lombok {@code @Value} 编写：
 * <pre>{@code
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
 * }</pre>
 *   Java 25 直接使用原生 {@code record}，既保留全部字段不可变的安全性，又无需 Lombok 介入。
 */
public record UpsertProjectRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求项目唯一路径标识 `slug` 不能为空白，防止生成无法访问的空路由。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern（来自 Jakarta Bean Validation）：用正则限定 `slug` 只能包含小写字母、数字和连字符，
        //   因为前端详情页路由 `/projects/:slug` 会直接拼接这个值，限制字符集能避免 URL 乱码和路径穿越隐患。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：限制 `slug` 最长 80 个字符，对齐 `t_project.slug VARCHAR(80)`。
        @Size(max = 80)
        String slug,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：项目主标题不能为空白，列表卡片与详情页都会展示它。
        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制标题最长 120 个字符，对齐 `t_project.title VARCHAR(120)`。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【注解】@Size(max = 180)（来自 Jakarta Bean Validation）：副标题选填，填写时最长 180 个字符，对齐 `t_project.subtitle VARCHAR(180)`。
        @Size(max = 180) String subtitle,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求项目必须归属明确的技术分类，供前端展示分类标签和筛选。
        // 【注解】@Size(max = 60)（来自 Jakarta Bean Validation）：限制分类名最长 60 个字符，对齐 `t_project.category VARCHAR(60)`。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求项目摘要不能为空白，用于列表卡片的一句话亮点介绍。
        // 【注解】@Size(max = 400)（来自 Jakarta Bean Validation）：限制摘要最长 400 个字符，对齐 `t_project.summary VARCHAR(400)`。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 【作用与原理】项目详情页完整正文，对应数据库 `TEXT` 列，新建草稿时允许为空。
        String content,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制封面图片链接不超过 255 个字符，对齐 `t_project.cover_url VARCHAR(255)`。
        @Size(max = 255) String coverUrl,
        // 【作用与原理】前端以 JSON 字符串数组传入技术栈标签（例如 `["Java 25", "Flutter"]`），
        //   `ResumeJpaService` 写入数据库前会把它按逗号拼成字符串存入 `tech_stack_csv` 列，读出时再拆回数组。
        List<String> techStack,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制源码仓库地址不超过 255 个字符，对齐 `t_project.repo_url VARCHAR(255)`。
        @Size(max = 255) String repoUrl,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制在线演示链接不超过 255 个字符，对齐 `t_project.demo_url VARCHAR(255)`。
        @Size(max = 255) String demoUrl,
        // 【作用与原理】标记该项目是否为精选高亮作品；设为 `true` 后会计入 `/api/v1/resume/analytics` 的精选项目总数。
        boolean highlight,
        // 【作用与原理】作品集列表的展示排序权重，数值越小排在越靠前的位置。
        int displayOrder
) {
}
