package me.eneisyou.sp_svc_admin_vanilla.dto;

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
 * - 职责：接收新建项目页面的表单提交数据、执行 Jakarta Bean Validation 约束校验并在失败时原地回显。
 * - 视图与契约解耦技巧：管理员在单行文本框中输入英文逗号分隔的技术栈 {@code techStackText}，
 *   表单提交校验通过后由 {@link #toPayload()} 清洗拆分为标准 {@code List<String>} 装入不可变 Record 发往下游简历服务。
 */
// 【注解】@Getter：Lombok 编译期自动生成所有字段的 getter 方法，供 Thymeleaf 模板在渲染表单或回显错误时读取用户输入的值。
@Getter
// 【注解】@Setter：Lombok 编译期自动生成所有字段的 setter 方法，让 Spring MVC 收到表单 POST 请求时能把各项输入值逐个写进本对象。
@Setter
public class ProjectForm {

    // 【注解】@NotBlank：确保项目唯一标识 slug 不能为空白，失败时由 form.html 原地红字回显。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern：强制 slug 仅含小写字母、数字与连字符，保障前台 URL 安全规范。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size：限制项目路由唯一标识 slug 最长不超过 80 个字符，确保和下游简历表以及访客点赞表的字段宽度保持一致。
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank：告诉校验框架在提交新建项目表单时必须检查项目主标题，去掉首尾空格后不能为空，不通过就退回表单标红提示。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size：限制项目主标题长度最多不超过 120 个字符，防止超长标题发往下游简历服务入库时超出数据库列宽限制。
    @Size(max = 120)
    private String title;

    // 【注解】@Size：限制可选填写的项目副标题最长不超过 180 个字符（留空允许通过），避免过长文字破坏前端卡片排版或超出列宽。
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank：告诉校验框架项目所属分类为必填项，管理员必须填写如“全栈架构”等分类名，留空时将拦截提交并提示修改。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size：限制项目所属分类名称最长不超过 60 个字符，避免表单里误输入整段说明文本导致下游简历服务保存失败。
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank：告诉校验框架必须填写用于作品集卡片展示的一句话核心简介，去掉首尾空白后不能为空，否则退回页面修改。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size：限制一句话核心简介长度最长不超过 400 个字符，既保证列表卡片展示精炼又和下游数据库表的字段宽度保持对齐。
    @Size(max = 400)
    private String summary;

    // 项目详情页长文本正文（选填）
    private String content;

    // 【注解】@Size：限制管理员填写的项目封面图链接最长不超过 255 个字符，防止超长地址传给下游简历微服务入库时触发列宽报错。
    @Size(max = 255)
    private String coverUrl;

    // 面向后台文本输入框的逗号分隔技术栈文本
    private String techStackText;

    // 【注解】@Size：限制项目源码仓库链接地址最长不超过 255 个字符，确保数据在提交到下游简历服务保存时符合数据库表约束。
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size：限制项目在线演示链接地址最长不超过 255 个字符，防止误粘贴过长字符串导致下游简历服务入库失败。
    @Size(max = 255)
    private String demoUrl;

    // 是否置顶标记为首页精选项目
    private boolean highlight = false;

    // 排序权重，数值越小越靠前
    private int displayOrder = 10;

    /**
     * 【作用】将逗号分隔技术栈清洗为 {@code List<String>}，并转为发往 {@code sp_svc_resume} 的不可变 Record 载荷。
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
