package me.eneisyou.sp_svc_admin_vendor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi.CreateProjectCommand;

import java.util.Arrays;
import java.util.List;

/// 【文件定位】新建作品集项目页面表单数据模型（sp_svc_admin_vendor/.../dto/ProjectForm.java）
///
/// - 所属层级：后端表单数据传输对象层（dto/）。
/// - 【作用与原理】
///   对应 `templates/projects/form.html` 表单页面，负责接收管理员提交的新建项目输入、执行 Jakarta Bean Validation 字段校验，
///   并在校验不通过时原样保留已填内容便于页面原地回显红字提示。
/// - 【数据流向】
///   页面输入框接收逗号分隔的 `techStackText`（例如 `"Java 25, Spring Boot 4, HTMX"`）->
///   校验通过后由 [#toCommand()] 去空格过滤空项并拆分为 `List<String>` ->
///   封装成不可变 [CreateProjectCommand] 进程内交给 `ResumeModuleApi`。
/// - 【对比学习】
///   表单对象故意让管理员直接填写一行逗号分隔文本，而不是在前端编写复杂的多标签动态增删控件，
///   既保持纯服务端表单轻量化，又在转换到下游对象时保证接口数据格式规范统一。
// 【注解】@Getter（来自 Lombok）：编译期生成所有字段的 getter 方法，供 Thymeleaf 表达式 th:field="*{...}" 读取并回显内容。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期生成所有字段的 setter 方法，供 Spring MVC @ModelAttribute 把 POST 表单参数逐项填入对象。
@Setter
public class ProjectForm {

    // =========================================================================
    // 【分区】一、页面表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求项目唯一标识 slug 不能为空白，失败时由 templates/projects/form.html 原地红字提示。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern（来自 Jakarta Validation）：通过正则限制 slug 仅包含小写字母、数字和连字符，防止生成非法 URL 或路径穿越字符。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size（来自 Jakarta Validation）：限制 slug 最多 80 个字符，与下游简历库及访客点赞统计表的 project_slug 列宽一致。
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求项目主标题不能为空或纯空格，校验不通过时退回表单页标红提示。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制项目主标题最长 120 个字符，与下游简历数据库表列宽保持一致。
    @Size(max = 120)
    private String title;

    // 【注解】@Size（来自 Jakarta Validation）：限制可选副标题最长 180 个字符（留空允许通过），既防止卡片排版溢出也对齐下游列宽。
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求必须填写项目所属分类（例如“全栈架构”或“AI 工程”），留空时原地提示错误。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制项目分类名称最多 60 个字符，防止误填入整段说明导致下游保存失败。
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求必须填写用于列表卡片展示的一句话核心简介，留空时拦截并标红提示。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制一句话简介最长 400 个字符，与下游简历表字段上限一致。
    @Size(max = 400)
    private String summary;

    // 项目详情页完整长文本或 Markdown 正文（选填）
    private String content;

    // 【注解】@Size（来自 Jakarta Validation）：限制封面图片地址最长 255 个字符，避免超长链接发往下游入库时触发列宽异常。
    @Size(max = 255)
    private String coverUrl;

    // 面向后台文本输入框的逗号分隔技术栈字符串，提交后在 toPayload() 中清洗拆分为 List<String>
    private String techStackText;

    // 【注解】@Size（来自 Jakarta Validation）：限制代码仓库链接最长 255 个字符，符合下游数据库字段长度限制。
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size（来自 Jakarta Validation）：限制在线演示链接最长 255 个字符，防止误粘超长内容导致保存失败。
    @Size(max = 255)
    private String demoUrl;

    // 是否置顶标记为首页精选高亮项目
    private boolean highlight = false;

    // 列表展示排序权重，数值越小排序越靠前
    private int displayOrder = 10;

    // =========================================================================
    // 【分区】二、表单清洗并转换为下游不可变请求对象
    // =========================================================================

    /// 【作用与原理】把逗号分隔的 `techStackText` 去空格并过滤空字符串后拆成 `List<String>`，
    /// 再组装为不可变 [CreateProjectCommand] 交由 `ResumeModuleApi` 进程内执行。
    public CreateProjectCommand toCommand() {
        List<String> techStack = (techStackText == null || techStackText.isBlank())
                ? List.of()
                : Arrays.stream(techStackText.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return new CreateProjectCommand(
                slug, title, subtitle, category, summary, content,
                coverUrl, techStack, repoUrl, demoUrl, highlight, displayOrder
        );
    }
}
