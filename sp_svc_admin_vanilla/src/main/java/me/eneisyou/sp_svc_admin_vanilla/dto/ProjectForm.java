package me.eneisyou.sp_svc_admin_vanilla.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.Arrays;
import java.util.List;

/**
 * 【文件定位】新建作品集项目表单数据模型（sp_svc_admin_vanilla/.../dto/ProjectForm.java）
 * <p>
 * - 所属层级：后端 Web 视图表单对象层（dto/）。
 * - 【作用与原理】
 *   专门用于接收 {@code templates/projects/form.html} 页面提交的新建项目表单数据、执行 Jakarta Bean Validation 字段校验，
 *   并在校验不通过时原样回显用户输入和字段级红字错误。
 *   同时负责把页面友好的输入形式转换成下游接口需要的结构化格式：管理员只需在单个文本框里输入英文逗号分隔的技术栈字符串
 *   （{@code techStackText}），校验通过后由 {@link #toPayload()} 拆分成去空白后的 {@code List<String>} 装入 {@link ProjectCreatePayload}。
 * - 【数据流向】
 *   浏览器填写 {@code projects/form.html} 并提交 {@code POST /admin/projects} → Spring MVC 填充 {@code ProjectForm} 并执行 {@code @Valid} 校验 →
 *   若有错则退回表单页原地标红；若无错则经 {@link #toPayload()} 构造 {@link ProjectCreatePayload} 发往 {@code ResumeAdminClient#createProject}。
 */
// 【注解】@Getter（来自 Lombok）：编译期自动生成全部字段的 getter 方法，供 Thymeleaf 模板渲染空白输入框以及校验失败时回显已填内容。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期自动生成全部字段的 setter 方法，供 Spring MVC 把浏览器提交的表单参数逐项写入对应属性。
@Setter
public class ProjectForm {

    // =========================================================================
    // 【分区】一、表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：确保项目唯一标识 slug 去掉首尾空白后不为空，失败时在 form.html 原地标红提示。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern（来自 Jakarta Validation）：限制 slug 只能包含小写字母、数字和连字符，确保拼接到前台路由 URL 时安全规范。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size（来自 Jakarta Validation）：限制 slug 最长不超过 80 个字符，与下游简历表和访客点赞表的字段宽度保持一致。
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求项目主标题不能为空白，校验失败时阻止提交并退回表单页提示。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制项目主标题最长不超过 120 个字符，避免传给下游简历服务保存时超出数据库列宽。
    @Size(max = 120)
    private String title;

    // 【注解】@Size（来自 Jakarta Validation）：限制可选副标题最长不超过 180 个字符（允许留空），防止文字过长破坏卡片排版或超出列宽。
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求项目所属分类为必填项（如“全栈架构”或“云原生”），留空时拦截并提示修改。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制项目分类名称最长不超过 60 个字符，防止误填入长段文字导致下游保存报错。
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求必须填写用于列表卡片展示的一句话核心简介，去掉首尾空格后不能为空。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制一句话简介最长不超过 400 个字符，既保证卡片展示简洁，也与下游表结构长度对齐。
    @Size(max = 400)
    private String summary;

    // 项目详情页长文本正文或 Markdown 说明（选填）
    private String content;

    // 【注解】@Size（来自 Jakarta Validation）：限制封面图链接最长不超过 255 个字符，避免超长地址发往下游简历服务保存时报错。
    @Size(max = 255)
    private String coverUrl;

    // 面向后台单行输入框的英文逗号分隔技术栈文本（例如 "Java 25, Spring Boot 4, Vanilla CSS"）
    private String techStackText;

    // 【注解】@Size（来自 Jakarta Validation）：限制源码仓库地址最长不超过 255 个字符，与下游数据库表字段宽度约束一致。
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size（来自 Jakarta Validation）：限制在线演示链接地址最长不超过 255 个字符，防止误粘贴超长字符串引发下游保存失败。
    @Size(max = 255)
    private String demoUrl;

    // 是否置顶标记为首页精选项目，默认不勾选
    private boolean highlight = false;

    // 展示排序权重，数值越小显示越靠前，新建时默认设为 10
    private int displayOrder = 10;

    // =========================================================================
    // 【分区】二、转换为发往下游简历服务的不可变请求载荷
    // =========================================================================

    /**
     * 【作用与原理】把单行逗号分隔的技术栈文本清洗、去空白、过滤空串后转为 {@code List<String>}，再打包成不可变的 {@link ProjectCreatePayload}。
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
