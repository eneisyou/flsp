package me.eneisyou.sp_svc_admin_vendor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.Arrays;
import java.util.List;

/**
 * 【L1 文件定位】Thymeleaf 新建作品集项目表单数据模型（对应 {@code templates/projects/form.html}）
 * <p>
 * - 职责：专门接收新建项目页面提交过来的用户输入、配合 Jakarta Bean Validation 执行字段校验，并在校验不通过时原样回显用户输入内容。
 * - 视图与契约解耦技巧：在网页输入框中让管理员直接输入逗号分隔的文本 {@code techStackText}（例如 {@code "Java 25, Spring Boot 4, HTMX"}）
 *   远比动态增删多组输入框更轻量；提交校验通过后，由 {@link #toPayload()} 统一清洗拆分为规范的 {@code List<String>} 放入不可变 Record 发往下游 API。
 */
// 【注解】@Getter：Lombok 编译期生成 getter 方法，供 Thymeleaf 表达式 th:field="*{...}" 读取并回显字段值。
@Getter
// 【注解】@Setter：Lombok 编译期生成 setter 方法，供 Spring MVC @ModelAttribute 将表单 POST 参数逐项注入到本对象。
@Setter
public class ProjectForm {

    // 【注解】@NotBlank：确保项目唯一路由标识 slug 不能为空白，校验失败信息会由 templates/projects/form.html 原地红字展示。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern：使用正则表达式限制 slug 只能包含小写字母、数字和连字符，避免生成非法 URL 或路径穿透字符。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size：限制 slug 最大长度为 80 个字符，与下游数据库列和访客点赞统计表的 project_slug 保持一致。
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank：告诉校验框架在提交新建项目表单时必须检查项目主标题，去掉首尾空格后不能为空，否则退回表单并在字段旁标红提示。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size：限制项目主标题的长度不能超过 120 个字符，避免过长标题传给下游简历服务入库时超出数据库列宽限制。
    @Size(max = 120)
    private String title;

    // 【注解】@Size：限制可选填写的项目副标题最长不超过 180 个字符（留空允许通过），既防止前端卡片排版撑破也与下游表列宽对齐。
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank：告诉校验框架提交新建项目表单时必须填写项目所属分类（例如“全栈架构”或“AI 工程”），留空或纯空格都会拦下并标红提示。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size：限制项目所属分类名称最多不超过 60 个字符，防止表单里误输入整段说明文字导致下游数据库写入报错。
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank：要求管理员必须填写用于作品集列表页卡片展示的一句话核心简介，不能留空或只输入空白字符，否则表单校验不放行。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size：限制列表卡片展示的一句话简介最长不超过 400 个字符，既保持列表排版整洁又和下游简历表的字段长度要求一致。
    @Size(max = 400)
    private String summary;

    // 项目详情页完整长文本或 Markdown 正文（选填）
    private String content;

    // 【注解】@Size：限制管理员填写的封面图链接地址最长不超过 255 个字符，防止超长图片地址发往下游简历服务入库时触发列宽异常。
    @Size(max = 255)
    private String coverUrl;

    // 面向后台文本输入框的逗号分隔技术栈字符串，在 toPayload() 中清洗拆分为 List<String>
    private String techStackText;

    // 【注解】@Size：限制项目源码仓库链接地址最长不超过 255 个字符，确保数据在传递给下游简历服务保存时符合数据库列宽约束。
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size：限制项目在线演示链接地址最长不超过 255 个字符，避免误粘贴超长字符串导致后端保存项目记录失败。
    @Size(max = 255)
    private String demoUrl;

    // 是否置顶标记为首页精选高亮项目
    private boolean highlight = false;

    // 列表展示排序权重，数值越小排序越靠前
    private int displayOrder = 10;

    /**
     * 【作用】清洗逗号分隔的技术栈文本，并将可变表单模型转换为发往 {@code sp_svc_resume} 的不可变 Java 25 Record 载荷。
     */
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
