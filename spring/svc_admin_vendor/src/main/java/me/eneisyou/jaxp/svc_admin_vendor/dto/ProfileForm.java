package me.eneisyou.jaxp.svc_admin_vendor.dto;

// 导入 Jakarta Bean Validation 邮箱、非空白与长度上限约束注解
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
// 导入 Lombok 自动生成 getter / setter 的编译期注解
import lombok.Getter;
import lombok.Setter;
// 导入公共契约库中的同进程个人档案更新指令与只读个人档案 DTO（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi.UpdateProfileCommand;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【文件定位】个人档案编辑表单数据模型（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/dto/ProfileForm.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 表单数据绑定层（{@code dto/}）。
 * - 【作用与原理】
 *   专门对应 {@code templates/dashboard/profile-form.html} 的表单字段：
 *   1. 渲染总览页时，由 [#from(ProfileDto)] 把下游只读 {@link ProfileDto} 复制为可变表单对象供 <code>th:field="*{...}"</code> 回显初始值；
 *   2. 管理员提交 {@code POST /admin/profile} 时，Spring MVC 通过默认无参构造器与 setter 自动填充提交参数并执行 Jakarta 校验；
 *   3. 校验通过后，由 [#toCommand()] 转换为不可变 Java 25 {@code record}（{@link UpdateProfileCommand}）交由同进程 {@code ResumeModuleApi#updateProfile} 落库并刷缓存。
 * - 【对比学习】为什么表单类用可变普通类（{@code @Getter} + {@code @Setter}），而下游契约命令 {@code UpdateProfileCommand} 用不可变 {@code record}？
 *   Spring MVC 表单参数绑定（{@code @ModelAttribute}）与 Thymeleaf 双向回显（{@code th:field}）需要标准无参构造器和可变 setter 来处理部分字段为空或校验失败原样回显；
 *   进入跨模块业务边界后再转为不可变 {@code record}，可以明确隔离“界面表单模型”与“模块通信契约”。
 * - 【多对多关联文件】
 *   * 回显构造方：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/AdminDashboardController.java}
 *   * 提交校验与转换方：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java#updateProfile}
 *   * 绑定模板：{@code spring/svc_admin_vendor/src/main/resources/templates/dashboard/profile-form.html}
 *   * 下游列宽对齐：{@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}（{@code resume.t_profile}）
 */
// 【注解】@Getter（来自 Lombok）：
//   作用与效果：在编译期为本类所有实例字段自动生成 public getXxx() / isOpenToWork() 方法，供 Thymeleaf th:field="*{...}" 读取回显值。
//   等效说明：与手写 8 个 getter 方法完全等效；相比 @Data，此处仅使用 @Getter + @Setter 避免无意生成基于可变字段的 equals/hashCode。
@Getter
// 【注解】@Setter（来自 Lombok）：
//   作用与效果：在编译期为所有非 final 字段生成 public setXxx(...) 方法，供 Spring MVC WebDataBinder 将 POST 表单参数逐项写入本对象。
//   等效说明：与手写 8 个 setter 方法完全等效。
@Setter
public class ProfileForm {

    // =========================================================================
    // 【分区】一、页面表单字段与 Jakarta Bean Validation 约束
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验姓名不能为 null、空串或纯空格，校验失败时将 message 写入 BindingResult。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制姓名最长 64 字符，与 resume.t_profile.full_name 列宽一致。
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验职业定位标题必填且不能仅为空白字符。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size(max = 200)（来自 Jakarta Bean Validation）：限制职业定位最长 200 字符，对齐 resume.t_profile.headline 列宽。
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank（来自 Jakarta Bean Validation）：校验个人简介正文非空，避免前台个人名片简介区空白。
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：限制常驻城市最多 80 字符（允许为空），对齐 resume.t_profile.location 列宽。
    @Size(max = 80)
    private String location;

    // 【注解】@Email（来自 Jakarta Bean Validation）：校验非空输入必须符合标准电子邮箱格式，留空时不报错。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制联系邮箱最多 120 字符，对齐 resume.t_profile.email 列宽。
    @Size(max = 120)
    private String email;

    // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制 GitHub 主页链接最长 255 字符，对齐 resume.t_profile.github_url 列宽。
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制前台 3D 虚拟形象模型路径最长 255 字符，对齐 resume.t_profile.avatar_model_url 列宽。
    @Size(max = 255)
    private String avatarModelUrl;

    // 作用：对应表单复选框 th:field="*{openToWork}"，默认勾选（true 表示当前开放求职与面试沟通）；
    // Thymeleaf 渲染 checkbox 时会自动附带隐藏域 <input type="hidden" name="_openToWork" value="on"> 确保取消勾选也能正确绑定 false。
    private boolean openToWork = true;

    // =========================================================================
    // 【分区】二、与跨模块不可变 DTO / 命令对象的双向转换方法
    // =========================================================================

    /**
     * 【作用与原理】静态工厂方法：将同进程简历模块返回的不可变 {@link ProfileDto} 复制为可变表单对象 {@link ProfileForm}，
     * 供 {@code AdminDashboardController#dashboard} 写入 {@code Model} 后在 {@code dashboard/profile-form.html} 回显当前资料。
     *
     * @param dto 来自 {@code ResumeModuleApi#getBundle()} 的只读个人资料 DTO（定义于 {@code lib_common/.../dto/ResumeContracts.java#ProfileDto}，允许为 {@code null}）
     * @return 填充好初始值的可变 {@link ProfileForm} 实例；若 {@code dto} 为 {@code null} 则返回各字段为空的默认表单对象
     */
    public static ProfileForm from(
            // 参数含义：从简历模块读取的只读个人档案 DTO（由 controller/AdminDashboardController.java#dashboard 传入，可能为 null）
            ProfileDto dto
    ) {
        // 先创建空表单实例（保持 openToWork 默认 true）
        ProfileForm form = new ProfileForm();
        // 防御性判空：当简历库尚无初始化档案记录时直接返回空白表单，防止空指针导致整页 500
        if (dto == null) {
            return form;
        }
        // 逐项拷贝 8 个可编辑字段到表单对象
        form.setFullName(dto.fullName());
        form.setHeadline(dto.headline());
        form.setBio(dto.bio());
        form.setLocation(dto.location());
        form.setEmail(dto.email());
        form.setGithubUrl(dto.githubUrl());
        form.setAvatarModelUrl(dto.avatarModelUrl());
        form.setOpenToWork(dto.openToWork());
        return form;
    }

    /**
     * 【作用与原理】在表单 {@code @Valid} 校验通过后，将本可变表单对象转换为不可变 Java 25 {@link UpdateProfileCommand} 记录，
     * 交给 {@code ResumeAdminController#updateProfile} 调用同进程 {@code ResumeModuleApi#updateProfile}。
     *
     * @return 包含 8 个已校验字段的不可变 {@link UpdateProfileCommand}（定义于 {@code lib_common/.../api/ResumeModuleApi.java}）
     */
    public UpdateProfileCommand toCommand() {
        // 按 UpdateProfileCommand 规范构造器顺序封装不可变跨模块写指令
        return new UpdateProfileCommand(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
