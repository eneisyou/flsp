package me.eneisyou.sp_svc_admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.Arrays;
import java.util.List;

/**
 * 【L1 文件定位】Thymeleaf 新建作品表单绑定模型（对应 {@code templates/projects/form.html}）
 * <p>
 * - 视图适配技巧：HTML 输入框更适合让管理员输入逗号分隔的文本 {@code techStackText}（如 {@code "Java 25, Flutter"}），
 *   提交时再由 {@link #toPayload()} 清洗切分为标准的 {@code List<String>} 发送给后端 API。
 */
// 【注解】@Getter：Lombok 编译期生成 getter，供 Thymeleaf th:field="*{...}" 读取表单回显值
@Getter
// 【注解】@Setter：Lombok 编译期生成 setter，供 Spring MVC @ModelAttribute 绑定 HTML POST 表单字段
@Setter
public class ProjectForm {

    // 【注解】@NotBlank：Jakarta Bean Validation 必填校验，确保项目唯一标识 slug 非空白（失败时回显在 form.html 的 th:errors="*{slug}"）
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern：正则表达式约束校验，强制 slug 仅含 URL 友好的小写字母、数字与连字符（防路径注入与大小写不一致）
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size：限制 slug 最长 80 字符（与下游数据库列及 sp_svc_visitor.t_project_stats.project_slug 长度对齐）
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank：强制要求项目标题非空白
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size：限制项目标题最长 120 字符
    @Size(max = 120)
    private String title;

    // 【注解】@Size：限制副标题最长 180 字符（选填）
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank：强制要求填写项目分类（如“全栈架构 / AI 工程”）
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size：限制项目分类最长 60 字符
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank：强制要求填写一句话项目简介
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size：限制项目简介最长 400 字符
    @Size(max = 400)
    private String summary;

    private String content;

    // 【注解】@Size：限制封面图链接最长 255 字符
    @Size(max = 255)
    private String coverUrl;

    /** 【作用】面向表单文本框的逗号分隔技术栈输入（在 toPayload 中转为 List<String>） */
    private String techStackText;

    // 【注解】@Size：限制代码仓库链接最长 255 字符
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size：限制在线演示链接最长 255 字符
    @Size(max = 255)
    private String demoUrl;

    private boolean highlight = false;

    private int displayOrder = 10;

    public ProjectCreatePayload toPayload() {
        List<String> techStack = (techStackText == null || techStackText.isBlank())
                ? List.of()
                : Arrays.stream(techStackText.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return new ProjectCreatePayload(
                slug, title, subtitle, category, summary, content,
                coverUrl, techStack, repoUrl, demoUrl, highlight, displayOrder
        );
    }
}
