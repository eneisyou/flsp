// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 视图表单对象层
package me.eneisyou.jaxp.svc_admin_vanilla.dto;

// 导入 @NotBlank 校验注解，用于要求必填文本字段去首尾空白后不能为空
import jakarta.validation.constraints.NotBlank;
// 导入 @Pattern 校验注解，用于按正则表达式约束项目 slug 的合法字符集
import jakarta.validation.constraints.Pattern;
// 导入 @Size 校验注解，用于限制各文本字段长度，与数据库表 resume.t_project 列宽保持对齐
import jakarta.validation.constraints.Size;
// 导入 Lombok @Getter 注解，编译期生成 getter 供 Thymeleaf 回显表单和组装命令使用
import lombok.Getter;
// 导入 Lombok @Setter 注解，编译期生成 setter 供 Spring MVC 自动绑定 POST 表单参数
import lombok.Setter;
// 导入公共契约库中的不可变新建项目指令（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.CreateProjectCommand;

// 导入 Arrays 工具类，用于把逗号切分后的技术栈数组转为 Stream 做清洗
import java.util.Arrays;
// 导入 List 接口，存放清洗后的结构化技术栈标签集合
import java.util.List;

/**
 * 【文件定位】新建作品集项目表单数据模型（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/dto/ProjectForm.java}）
 *
 * - 所属层级：后端 Web 视图表单对象层（{@code dto/}）。
 * - 【作用与原理】
 *   专门用于接收 {@code spring/svc_admin_vanilla/src/main/resources/templates/projects/form.html} 提交的新建项目表单数据、
 *   触发 Jakarta Bean Validation 字段级校验，并在校验失败时原样回显用户输入与错误提示文案。
 *   同时承担“表单输入形态 → 模块契约形态”的转换：管理员只需在单个文本框输入英文逗号分隔的技术栈字符串
 *   （{@code techStackText}），校验通过后由 [#toCommand()] 拆分成去空白、去空串的不可变 {@code List<String>} 并装入 {@link CreateProjectCommand}。
 * - 【数据流向】
 *   浏览器填写 {@code templates/projects/form.html} 并提交 {@code POST /admin/projects} →
 *   {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/ResumeAdminController.java}
 *   （{@code createProject}）绑定并校验 {@code ProjectForm} → 失败则返回 {@code "projects/form"} 原地标红；
 *   成功则经 [#toCommand()] 构造 {@link CreateProjectCommand} 并同进程直调 {@code ResumeModuleApi#createProject}
 *   （JPA 单体下由 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 写入 {@code resume.t_project} 表）。
 */
// 【注解】@Getter（来自 Lombok）：
//   - 实际效果：编译期自动为本类全部 12 个实例字段生成 public getter，供 Thymeleaf th:field="*{...}" 渲染空白框及失败回显。
//   - 等效写法：手工编写 12 个 getter 方法，或使用 @Data（会附带生成表单对象用不到的 equals/hashCode）。
//   - 选择原因：按需生成可读属性，保持表单类简洁。
@Getter
// 【注解】@Setter（来自 Lombok）：
//   - 实际效果：编译期自动为本类全部 12 个实例字段生成 public setter，供 Spring MVC 表单参数绑定器逐项写入。
//   - 等效写法：手工编写 12 个 setter 方法。
//   - 选择原因：与 @Getter 配合满足 Spring MVC @ModelAttribute 可变表单模型约定。
@Setter
public class ProjectForm {

    // =========================================================================
    // 【分区】一、表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求项目唯一标识 slug 去首尾空格后不能为空，校验失败时将提示写入 BindingResult 并在 form.html 标红。
    //   - 等效写法：控制器层手工判空。
    //   - 选择原因：声明式校验集中且能与 Thymeleaf #fields.hasErrors('slug') 自动对接。
    @NotBlank(message = "项目标识 slug 不能为空")
    // 【注解】@Pattern（来自 Jakarta Validation）：
    //   - 实际效果：用正则限制 slug 仅允许小写英文字母、数字与连字符，防止包含中文或斜杠破坏前台 URL 路径和点赞统计键。
    //   - 等效写法：在业务代码里手工执行 slug.matches("^[a-z0-9-]+$")。
    //   - 选择原因：在 Web 绑定阶段即可返回明确的字段级错误提示，无需穿透到持久层。
    @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制 slug 最长 80 个字符，对齐 resume.t_project.slug 与 visitor.t_project_like.project_slug 列宽。
    //   - 等效写法：Hibernate Validator 专有注解 @Length(max = 80)。
    //   - 选择原因：统一采用 Jakarta Validation 标准注解。
    @Size(max = 80)
    // 项目 URL 唯一标识，对应 form.html 中 th:field="*{slug}"
    private String slug;

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求项目主标题不能为空白，阻止无标题项目入库。
    //   - 等效写法：手工判空并追加 FieldError。
    //   - 选择原因：与表单模板 th:errors="*{title}" 无缝衔接。
    @NotBlank(message = "项目标题不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制项目主标题最长 120 个字符，对齐 svc_resume_jpa 中 resume.t_project.title 列宽。
    //   - 等效写法：@Length(max = 120)。
    //   - 选择原因：使用标准注解防止写入数据库时发生列宽超限异常。
    @Size(max = 120)
    // 项目主标题，对应 form.html 中 th:field="*{title}"
    private String title;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制可选副标题最长 180 个字符（允许留空），对齐 resume.t_project.subtitle 列宽。
    //   - 等效写法：@Length(max = 180)。
    //   - 选择原因：使用标准长度约束保护卡片排版与数据库字段上限。
    @Size(max = 180)
    // 项目副标题（选填），对应 form.html 中 th:field="*{subtitle}"
    private String subtitle;

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求项目分类必填（例如“全栈架构”、“AI 工程”），留空时回显错误提示。
    //   - 等效写法：控制器层手工判空。
    //   - 选择原因：直接绑定到 form.html 的 th:errors="*{category}" 展示。
    @NotBlank(message = "分类不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制项目分类最长 60 个字符，对齐 resume.t_project.category 列宽。
    //   - 等效写法：@Length(max = 60)。
    //   - 选择原因：避免误贴长文本导致 JPA 保存报错。
    @Size(max = 60)
    // 项目所属业务分类，对应 form.html 中 th:field="*{category}"
    private String category;

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求一句话简介不能为空白，确保前台作品卡片有摘要展示。
    //   - 等效写法：控制器层手工判空。
    //   - 选择原因：与 form.html 中 th:errors="*{summary}" 自动联动。
    @NotBlank(message = "项目简介不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制一句话简介最长 400 个字符，对齐 resume.t_project.summary 列宽。
    //   - 等效写法：@Length(max = 400)。
    //   - 选择原因：保持卡片摘要精炼并防止超长字符串触碰数据库约束。
    @Size(max = 400)
    // 项目列表卡片用的一句话核心简介，对应 form.html 中 th:field="*{summary}"
    private String summary;

    // 项目详情页长文本正文或 Markdown 说明（选填，对应数据库 TEXT 类型不设短列宽限制）
    private String content;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制封面图链接最长 255 个字符，对齐 resume.t_project.cover_url 列宽。
    //   - 等效写法：@Length(max = 255)。
    //   - 选择原因：统一在表单绑定阶段拦截超长 URL。
    @Size(max = 255)
    // 项目封面图片 URL（选填，本表单当前预留字段）
    private String coverUrl;

    // 面向后台单行输入框的英文逗号分隔技术栈文本（如 "Java 25, Spring Boot 4, React Web"），
    // 提交后会在 toCommand() 中按逗号拆分为 List<String>
    private String techStackText;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制代码仓库链接最长 255 个字符，对齐 resume.t_project.repo_url 列宽。
    //   - 等效写法：@Length(max = 255)。
    //   - 选择原因：沿用标准长度校验规则。
    @Size(max = 255)
    // 代码仓库链接地址（选填），对应 form.html 中 th:field="*{repoUrl}"
    private String repoUrl;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制在线演示地址最长 255 个字符，对齐 resume.t_project.demo_url 列宽。
    //   - 等效写法：@Length(max = 255)。
    //   - 选择原因：沿用标准长度校验规则。
    @Size(max = 255)
    // 在线演示页面 URL（选填），对应 form.html 中 th:field="*{demoUrl}"
    private String demoUrl;

    // 是否标记为首页精选项目，对应 form.html 中复选框 th:field="*{highlight}"，新建默认不勾选
    private boolean highlight = false;

    // 前台展示排序权重，数值越小排在越前面，对应 form.html 中 th:field="*{displayOrder}"，默认值为 10
    private int displayOrder = 10;

    // =========================================================================
    // 【分区】二、转换为传给同进程简历模块契约接口的不可变创建指令
    // =========================================================================

    /**
     * 【作用与原理】把单行英文逗号分隔的技术栈文本 {@code techStackText} 切分、去首尾空白并过滤空项后转为不可变 {@code List<String>}，
     * 再将全部 12 个字段打包为 {@link CreateProjectCommand}，供 {@code ResumeAdminController#createProject} 直调同进程简历模块。
     *
     * @return 不可变的 {@link CreateProjectCommand} 记录实例（技术栈留空时其 {@code techStack} 为空列表 {@code List.of()}）。
     */
    public CreateProjectCommand toCommand() {
        // 技术栈输入为空或纯空白时直接给不可变空列表；否则按英文逗号切分、逐项去空白并剔除多余逗号产生的空串
        List<String> techStack = (techStackText == null || techStackText.isBlank())
                ? List.of()
                : Arrays.stream(techStackText.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        // 按 ResumeModuleApi.CreateProjectCommand 规范构造参数顺序打包不可变新建指令
        return new CreateProjectCommand(
                slug, title, subtitle, category, summary, content,
                coverUrl, techStack, repoUrl, demoUrl, highlight, displayOrder
        );
    }
}
