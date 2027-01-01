// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的 Web 视图表单对象层
package me.eneisyou.jaxp.svc_admin_vanilla.dto;

// 导入 @Email 校验注解，用于在提交前检查联系邮箱是否符合标准电子邮箱格式
import jakarta.validation.constraints.Email;
// 导入 @NotBlank 校验注解，用于要求必填文本字段在去除首尾空白后不能为空
import jakarta.validation.constraints.NotBlank;
// 导入 @Size 校验注解，用于限制各字符串字段长度，与数据库表列宽保持对齐
import jakarta.validation.constraints.Size;
// 导入 Lombok @Getter 注解，在编译期为所有字段生成标准 getter 方法供 Thymeleaf 回显读取
import lombok.Getter;
// 导入 Lombok @Setter 注解，在编译期为所有字段生成标准 setter 方法供 Spring MVC 表单绑定写入
import lombok.Setter;
// 导入公共契约库中的不可变个人档案更新指令（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.UpdateProfileCommand;
// 导入公共契约库中的不可变个人档案只读 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【文件定位】仪表盘个人档案快捷编辑表单模型（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/dto/ProfileForm.java}）
 *
 * - 所属层级：后端 Web 视图表单对象层（{@code dto/}）。
 * - 【作用与原理】
 *   专门服务于 {@code spring/svc_admin_vanilla/src/main/resources/templates/dashboard/profile-form.html} 的数据回显与表单提交接收：
 *   打开控制台总览页时，{@code AdminDashboardController#dashboard} 把同进程简历模块返回的只读 {@link ProfileDto} 通过 [#from(ProfileDto)]
 *   复制到可变表单对象中并放进 {@code Model}；管理员修改并提交后，Spring MVC 自动把表单字段绑定到本对象，
 *   触发 Jakarta Bean Validation 校验，通过后再由 [#toCommand()] 转为不可变 {@link UpdateProfileCommand} 传给
 *   {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java}（JPA 单体下由
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 执行入库与缓存刷新）。
 * - 【数据流向】
 *   {@code svc_resume_jpa}（{@code resume.t_profile} 表）→ {@link ProfileDto} → [#from(ProfileDto)] → {@code templates/dashboard/profile-form.html} 渲染输入框 →
 *   浏览器 {@code POST /admin/profile} → {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/ResumeAdminController.java}
 *   （{@code updateProfile}）绑定并校验本对象 → [#toCommand()] 生成 {@link UpdateProfileCommand} → {@code ResumeModuleApi#updateProfile}。
 * - 【对比学习】
 *   为什么本类用普通可变类加 Lombok {@code @Getter}/{@code @Setter}，而跨模块指令 {@link UpdateProfileCommand} 用 Java 25 {@code record}？
 *   因为 Spring MVC {@code @ModelAttribute} 配合 Thymeleaf <code>th:field="*{...}"</code> 需要无参构造器与 setter 来逐个回填表单值并在校验失败时回显；
 *   而模块间调用传递的指令对象只需要不可变快照，用 {@code record} 更简洁且线程安全。
 */
// 【注解】@Getter（来自 Lombok）：
//   - 实际效果：编译期自动为本类全部 8 个实例字段生成 public getter（如 getFullName()、isOpenToWork()），
//     供 Thymeleaf th:field="*{...}" 读取初始值，以及 toCommand() 打包指令。
//   - 等效写法：手写全部 8 个 getter 方法，或使用 @Data（但 @Data 还会生成 equals/hashCode/toString，Web 表单对象无需这些）。
//   - 选择原因：只按需生成 getter，代码精简且不引入多余的 equals/hashCode 语义。
@Getter
// 【注解】@Setter（来自 Lombok）：
//   - 实际效果：编译期自动为本类全部 8 个实例字段生成 public setter，供 Spring MVC WebDataBinder 在表单提交时逐项注入参数值。
//   - 等效写法：手写全部 8 个 setter 方法。
//   - 选择原因：配合 @Getter 为 Spring MVC 表单绑定提供标准 JavaBean 读写口，减少样板代码。
@Setter
public class ProfileForm {

    // =========================================================================
    // 【分区】一、表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：校验 fullName 不为 null 且调用 trim() 后长度大于 0，不通过时把中文错误文案写入 BindingResult。
    //   - 等效写法：可在控制器里手动写 if (form.getFullName() == null || form.getFullName().isBlank())。
    //   - 选择原因：声明式校验集中贴在字段上，配合 @Valid 自动拦截且规则一目了然。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制姓名字符串最大长度为 64 个字符，与 svc_resume_jpa 数据库表 resume.t_profile.full_name 列宽一致。
    //   - 等效写法：Hibernate Validator 专有注解 @Length(max = 64) 效果相同，但绑定特定实现。
    //   - 选择原因：优先使用 Jakarta 标准注解 @Size，保持与校验实现无关的可移植性。
    @Size(max = 64)
    // 候选人显示姓名，对应 profile-form.html 中 th:field="*{fullName}"
    private String fullName;

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求职业定位标题去掉首尾空白后不能为空，防止简历首屏主标题被清空。
    //   - 等效写法：手工判空并往 BindingResult 追加字段错误。
    //   - 选择原因：声明式约束与字段定义紧贴，便于核对前后端校验一致性。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制职业定位最长 200 个字符，对齐 resume.t_profile.headline 数据库列宽。
    //   - 等效写法：@Length(max = 200)。
    //   - 选择原因：沿用 Jakarta Validation 标准注解，避免超长文本写入 JPA 实体时触发数据库截断异常。
    @Size(max = 200)
    // 一句话职业定位标语，对应 profile-form.html 中 th:field="*{headline}"
    private String headline;

    // 【注解】@NotBlank（来自 Jakarta Validation）：
    //   - 实际效果：要求个人简介正文不能为空白，确保前台个人介绍区域展示有效内容。
    //   - 等效写法：控制器层手工判空。
    //   - 选择原因：由 @Valid 统一在进入业务层前拦截无效提交。
    @NotBlank(message = "个人简介不能为空")
    // 个人详细简介文本，对应 profile-form.html 中 <textarea th:field="*{bio}">
    private String bio;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制常驻城市最长 80 个字符（不加 @NotBlank 表示允许留空），对齐 resume.t_profile.location 列宽。
    //   - 等效写法：@Length(max = 80)。
    //   - 选择原因：Jakarta 标准长度约束，保护数据库字段不溢出。
    @Size(max = 80)
    // 常驻城市名称（选填），对应 profile-form.html 中 th:field="*{location}"
    private String location;

    // 【注解】@Email（来自 Jakarta Validation）：
    //   - 实际效果：当字段非空时检查是否符合电子邮箱格式（为 null 或空串时默认放行），防止站主误填非法邮箱。
    //   - 等效写法：使用 @Pattern 编写邮箱正则表达式。
    //   - 选择原因：@Email 语义直观且由标准校验器维护，避免手写脆弱的邮箱正则。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制联系邮箱最长 120 个字符，对齐 resume.t_profile.email 数据库列宽。
    //   - 等效写法：@Length(max = 120)。
    //   - 选择原因：统一使用 Jakarta 标准注解约束列宽。
    @Size(max = 120)
    // 对外展示的联系邮箱（选填），对应 profile-form.html 中 th:field="*{email}"
    private String email;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制 GitHub 主页链接最长 255 个字符，对齐 resume.t_profile.github_url 列宽。
    //   - 等效写法：@Length(max = 255)。
    //   - 选择原因：提前在 Web 层拦截超长 URL，避免落库报错。
    @Size(max = 255)
    // GitHub 主页地址（选填），对应 profile-form.html 中 th:field="*{githubUrl}"
    private String githubUrl;

    // 【注解】@Size（来自 Jakarta Validation）：
    //   - 实际效果：限制 3D 虚拟形象模型资源路径最长 255 个字符，对齐 resume.t_profile.avatar_model_url 列宽。
    //   - 等效写法：@Length(max = 255)。
    //   - 选择原因：与数据库表结构上限对齐，防止误贴超长内容。
    @Size(max = 255)
    // 3D 肖像模型或序列帧资源路径（选填），对应 profile-form.html 中 th:field="*{avatarModelUrl}"
    private String avatarModelUrl;

    // 是否处于开放求职与面试邀约状态，对应 profile-form.html 中复选框 th:field="*{openToWork}"，新建空白表单时默认勾选
    private boolean openToWork = true;

    // =========================================================================
    // 【分区】二、视图表单对象与同进程简历契约 DTO / 写指令的相互转换
    // =========================================================================

    /**
     * 【作用与原理】把同进程简历模块（{@code svc_resume_jpa}）返回的只读 {@link ProfileDto} 复制为可编辑的表单对象，
     * 供 {@code AdminDashboardController#dashboard} 放入 {@code Model} 后在 {@code templates/dashboard/profile-form.html} 回显初始值；
     * 当简历模块降级导致传入 {@code null} 时返回默认空白表单，避免页面渲染空指针异常。
     *
     * @param dto 来自同进程 {@code ResumeModuleApi#getBundle()}（{@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java}）
     *            中的个人档案快照 {@link ProfileDto}，降级场景下可为 {@code null}。
     * @return 已填充当前档案字段值的可变 {@link ProfileForm} 实例（{@code dto} 为 {@code null} 时为带默认值的空表单）。
     */
    public static ProfileForm from(
            // 形参 dto：来自 ResumeContracts.ProfileDto（lib_common）的个人档案只读快照，允许为 null（简历模块降级时）
            ProfileDto dto) {
        // 先创建空表单实例（默认 openToWork = true）
        ProfileForm form = new ProfileForm();
        // 简历模块降级或尚未初始化档案数据时直接返回空白表单，保证总览页可正常打开
        if (dto == null) {
            return form;
        }
        // 逐字段把只读 record 快照复制到可变表单属性中供 Thymeleaf 回显
        form.setFullName(dto.fullName());
        form.setHeadline(dto.headline());
        form.setBio(dto.bio());
        form.setLocation(dto.location());
        form.setEmail(dto.email());
        form.setGithubUrl(dto.githubUrl());
        form.setAvatarModelUrl(dto.avatarModelUrl());
        form.setOpenToWork(dto.openToWork());
        // 返回填充完毕的表单模型
        return form;
    }

    /**
     * 【作用与原理】在控制器完成 {@code @Valid} 参数校验后，把本可变表单对象打包成不可变的 {@link UpdateProfileCommand}，
     * 供 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/ResumeAdminController.java}
     * （{@code updateProfile}）通过同进程 {@code ResumeModuleApi#updateProfile} 提交给 {@code svc_resume_jpa} 落库。
     *
     * @return 包含当前表单全部 8 个字段值的不可变 {@link UpdateProfileCommand} 记录实例。
     */
    public UpdateProfileCommand toCommand() {
        // 按 ResumeModuleApi.UpdateProfileCommand 的规范构造参数顺序打包不可变更新指令
        return new UpdateProfileCommand(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
