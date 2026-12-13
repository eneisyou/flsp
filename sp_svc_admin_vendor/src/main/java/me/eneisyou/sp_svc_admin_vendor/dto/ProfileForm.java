package me.eneisyou.sp_svc_admin_vendor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.api.ResumeModuleApi.UpdateProfileCommand;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;

/// 【文件定位】个人档案编辑页面表单数据模型（sp_svc_admin_vendor/.../dto/ProfileForm.java）
///
/// - 所属层级：后端表单数据传输对象层（dto/）。
/// - 【作用与原理】
///   专门服务于 `templates/dashboard/profile-form.html` 页面，在服务端渲染时回显已有个人档案，
///   并在提交时接收表单字段、配合 Jakarta Bean Validation 完成逐项校验。
/// - 【数据流向】
///   下游只读 [ProfileDto] -> [#from(ProfileDto)] 复制为可变表单对象回显到页面 ->
///   管理员修改并 POST 到 `/admin/profile` -> 校验通过后通过 [#toCommand()] 转为不可变
///   [UpdateProfileCommand] 进程内交给 `ResumeModuleApi`。
/// - 【对比学习】
///   为什么页面表单对象使用 Lombok 可变普通类，而传给同进程 `ResumeModuleApi` 的命令对象使用 Java 25 `record`？
///   因为 Spring MVC 的 `@ModelAttribute` 参数填充机制与 Thymeleaf 的 `th:field="*{...}"`
///   需要无参构造器和可变 Setter 才能逐项赋值与回显；校验通过后再转成不可变 `record`（`UpdateProfileCommand`）交给简历模块，
///   能把「页面表单状态」和「跨模块契约命令」清晰分开。
// 【注解】@Getter（来自 Lombok）：编译期为所有字段生成 getter 方法，供 Thymeleaf 模板在渲染表单时读取初始值或回显值。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期为所有字段生成 setter 方法，供 Spring MVC 收到 POST 表单请求后逐项填入提交内容。
@Setter
public class ProfileForm {

    // =========================================================================
    // 【分区】一、页面表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求姓名去掉首尾空白后不能为空，不通过时把错误提示写入 BindingResult。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制姓名最长不超过 64 个字符，与下游简历数据库表列宽保持一致。
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求职业定位标题不能为空或纯空格，校验失败时把提示写入 BindingResult。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制职业定位标题最长 200 个字符，防止超长内容发往下游入库时触发列宽报错。
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求个人简介正文不能为空，避免前台个人名片卡片变成空白。
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size（来自 Jakarta Validation）：限制常驻城市最多 80 个字符（留空允许通过），与下游数据库字段长度对齐。
    @Size(max = 80)
    private String location;

    // 【注解】@Email（来自 Jakarta Validation）：按标准邮箱格式检查输入内容（留空不报错），防止管理员填错联系邮箱。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size（来自 Jakarta Validation）：限制联系邮箱最多 120 个字符，与下游数据库列宽保持一致。
    @Size(max = 120)
    private String email;

    // 【注解】@Size（来自 Jakarta Validation）：限制 GitHub 链接最长 255 个字符，与下游表 URL 列宽上限保持一致。
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size（来自 Jakarta Validation）：限制前台 3D 虚拟形象模型路径最长 255 个字符，防止误粘贴超长字符串触发数据库报错。
    @Size(max = 255)
    private String avatarModelUrl;

    // 配合 Thymeleaf 复选框 th:field="*{openToWork}" 使用，默认保持开放求职状态
    private boolean openToWork = true;

    // =========================================================================
    // 【分区】二、与下游不可变 DTO / 请求载荷的双向转换方法
    // =========================================================================

    /// 【作用与原理】把下游简历服务返回的只读 [ProfileDto] 复制为可变表单对象，供仪表盘个人档案卡片回显初始值。
    public static ProfileForm from(ProfileDto dto) {
        ProfileForm form = new ProfileForm();
        if (dto == null) {
            return form;
        }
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

    /// 【作用与原理】在表单校验通过后，把可变表单对象转为不可变 Java 25 [UpdateProfileCommand]，直接交由 `ResumeModuleApi` 进程内执行。
    public UpdateProfileCommand toCommand() {
        return new UpdateProfileCommand(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
