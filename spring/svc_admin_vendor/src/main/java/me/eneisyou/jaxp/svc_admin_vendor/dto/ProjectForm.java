package me.eneisyou.jaxp.svc_admin_vendor.dto;

// 导入 Jakarta Bean Validation 非空白、正则格式与长度上限约束注解
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
// 导入 Lombok 编译期 getter / setter 生成注解
import lombok.Getter;
import lombok.Setter;
// 导入纯 Java 公共契约库中的同进程创建项目指令（定义于 lib_common/.../api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;

// 导入数组流工具与不可变列表工厂，用于把逗号分隔的技术栈字符串清洗拆分为 List<String>
import java.util.Arrays;
import java.util.List;

/**
 * 【文件定位】新建作品集项目表单数据模型（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/dto/ProjectForm.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 表单数据绑定层（{@code dto/}）。
 * - 【作用与原理】
 *   专门对应 {@code templates/projects/form.html} 的输入字段：
 *   1. 接收 {@code POST /admin/projects} 的表单参数并执行 Jakarta Bean Validation 字段校验；
 *   2. 校验失败时原样保存在 Spring MVC {@code Model} 中，配合 {@code th:field} 与 {@code th:errors} 实现原地保留输入并逐项红字报错；
 *   3. 校验通过后通过 [#toCommand()] 把逗号分隔的 {@code techStackText} 清洗拆分为 {@code List<String>}，
 *      封装为不可变 {@link CreateProjectCommand} 交由同进程 {@code ResumeModuleApi#createProject} 落库。
 * - 【多对多关联文件】
 *   * 表单准备与提交处理方：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java}（{@code newProjectForm()}、{@code createProject()}）
 *   * 绑定模板：{@code spring/svc_admin_vendor/src/main/resources/templates/projects/form.html}
 *   * 下游列宽对齐：{@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}（{@code resume.t_project}）
 */
// 【注解】@Getter（来自 Lombok）：编译期生成全部字段的 getter，供 Thymeleaf th:field="*{...}" 读取表单值与回显内容（相比 @Data 避免对可变表单类生成 equals/hashCode）。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期生成全部字段的 setter，供 Spring MVC @ModelAttribute 自动填充 POST 请求参数。
@Setter
public class ProjectForm {

    // =========================================================================
    // 【分区】一、页面表单字段与 Jakarta Bean Validation 约束
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验项目唯一短标识 slug 非空白，失败时由 templates/projects/form.html 通过 th:errors="*{slug}" 红字展示。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern（来自 Jakarta Bean Validation）：按正则表达式限定仅允许小写字母、数字和连字符，防止拼接 URL 或跨模块查询点赞统计时出现非法字符。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：限制最长 80 字符，与 resume.t_project.slug 与 visitor.t_project_stats.project_slug 列宽一致。
    @Size(max = 80)
    private String slug;

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验项目主标题必填且不可为纯空白。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制主标题最长 120 字符，对齐 resume.t_project.title 列宽。
    @Size(max = 120)
    private String title;

    // 【注解】@Size(max = 180)（来自 Jakarta Bean Validation）：限制可选副标题最长 180 字符（允许留空），对齐 resume.t_project.subtitle 列宽。
    @Size(max = 180)
    private String subtitle;

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验项目所属分类必填（例如“全栈架构”“云原生”）。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size(max = 60)（来自 Jakarta Bean Validation）：限制分类最长 60 字符，对齐 resume.t_project.category 列宽。
    @Size(max = 60)
    private String category;

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验用于项目列表与前台卡片展示的一句话简介必填。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size(max = 400)（来自 Jakarta Bean Validation）：限制简介最长 400 字符，对齐 resume.t_project.summary 列宽。
    @Size(max = 400)
    private String summary;

    // 作用：项目详情页长文本或 Markdown 正文（选填，对应数据库 TEXT 列，不限制短长度）
    private String content;

    // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制封面图片 URL 最长 255 字符（选填），对齐 resume.t_project.cover_url 列宽。
    @Size(max = 255)
    private String coverUrl;

    // 作用：接收页面单行文本输入框传入的英文逗号分隔技术栈字符串（如 "Java 25, Spring Boot 4, HTMX"），
    // 在下方 toCommand() 中按逗号拆分、去空白并过滤空项后转为不可变 List<String>；避免在轻量 SSR 表单里引入复杂动态标签脚本。
    private String techStackText;

    // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制代码仓库链接最长 255 字符（选填），对齐 resume.t_project.repo_url 列宽。
    @Size(max = 255)
    private String repoUrl;

    // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制在线演示链接最长 255 字符（选填），对齐 resume.t_project.demo_url 列宽。
    @Size(max = 255)
    private String demoUrl;

    // 作用：是否标记为首页精选高亮项目（默认 false），绑定表单复选框 th:field="*{highlight}"
    private boolean highlight = false;

    // 作用：项目展示排序权重（默认 10，数值越小在前台与后台列表排序越靠前），绑定表单数字输入框 th:field="*{displayOrder}"
    private int displayOrder = 10;

    // =========================================================================
    // 【分区】二、清洗表单字段并转换为跨模块不可变写指令
    // =========================================================================

    /**
     * 【作用与原理】将页面输入的逗号分隔字符串 {@code techStackText} 清洗拆分为去空白、无空项的不可变 {@code List<String>}，
     * 再按字段顺序封装为不可变 {@link CreateProjectCommand}，供 {@code ResumeAdminController#createProject} 提交给同进程 {@code ResumeModuleApi#createProject}。
     *
     * @return 包含完整项目字段的不可变 {@link CreateProjectCommand}（定义于 {@code lib_common/.../api/ResumeModuleApi.java}）
     */
    public CreateProjectCommand toCommand() {
        // 当 techStackText 为空或纯空白时返回空不可变列表；否则按英文逗号切分、去除每项首尾空白并剔除连续逗号导致的空字符串
        List<String> techStack = (techStackText == null || techStackText.isBlank())
                ? List.of()
                : Arrays.stream(techStackText.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        // 封装为跨模块不可变 CreateProjectCommand 返回
        return new CreateProjectCommand(
                slug, title, subtitle, category, summary, content,
                coverUrl, techStack, repoUrl, demoUrl, highlight, displayOrder
        );
    }
}
