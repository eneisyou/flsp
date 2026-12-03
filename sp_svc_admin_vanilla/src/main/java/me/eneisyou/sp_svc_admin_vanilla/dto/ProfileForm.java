package me.eneisyou.sp_svc_admin_vanilla.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【L1 文件定位】Thymeleaf 个人档案编辑表单数据模型（可变 JavaBean + Lombok {@code @Getter/@Setter}）
 * <p>
 * - 职责：专门接收 {@code templates/dashboard/profile-form.html} 页面提交过来的个人档案表单内容，并配合 Jakarta Bean Validation 完成字段校验与回显。
 * - 设计对照：因为 Spring MVC {@code @ModelAttribute} 与 Thymeleaf {@code th:field} 在渲染回显与逐项赋值时需要可变对象，
 *   所以视图层表单保留 Lombok 可变 class；校验通过后再经 {@link #toPayload()} 转为不可变 Java 25 Record {@link ProfileUpdatePayload}
 *   发往下游微服务，做到视图态与 RPC 协议态清晰隔离。
 */
// 【注解】@Getter：Lombok 编译期自动生成 getter 方法，供 Thymeleaf 表单表达式读取并回显字段当前值。
@Getter
// 【注解】@Setter：Lombok 编译期自动生成 setter 方法，这样 Spring MVC 收到表单 POST 请求时，就能把页面传来的各项参数逐个填进这个对象的对应字段里。
@Setter
public class ProfileForm {

    // 【注解】@NotBlank：确保候选人姓名去除首尾空白后不为空，校验失败时将错误提示写入 BindingResult。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size：限制姓名最长 64 字符，与 sp_svc_resume 表结构一致。
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank：告诉校验框架在保存个人档案前先检查这一项，职业定位标题既不能留空也不能只填空格，不通过时把错误提示放进 BindingResult。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size：限制管理员填写的个人定位标题最多不超过 200 个字符，防止超长内容在传给下游简历服务入库时触发数据库列宽错误。
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank：告诉校验框架在提交表单时强制检查个人简介正文，确保去掉首尾空白后仍有实际内容，避免前台名片区域变成空白。
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size：检查管理员填写的常驻城市文字长度不能超过 80 个字符（此项允许留空），保证字段长度和下游简历数据库表列宽一致。
    @Size(max = 80)
    private String location;

    // 【注解】@Email：让校验框架按标准电子邮箱格式核对联系邮箱（留空时放行不报错），一旦管理员手误填错邮箱格式就立刻拦下并提示修正。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size：限制联系邮箱字符串最长不超过 120 个字符，防止异常超长文本发往下游简历服务保存时违反数据库字段长度限制。
    @Size(max = 120)
    private String email;

    // 【注解】@Size：限制管理员填写的 GitHub 主页链接最长不超过 255 个字符，与下游简历表的 URL 字段宽度定义保持一致。
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size：限制 3D 虚拟形象模型文件路径最长不超过 255 个字符，避免粘错超长路径导致后端保存档案时出现入库报错。
    @Size(max = 255)
    private String avatarModelUrl;

    // 配合 Thymeleaf 复选框 th:field="*{openToWork}" 使用，默认开放求职状态
    private boolean openToWork = true;

    /**
     * 【作用】把下游简历服务返回的只读 {@link ProfileDto} 复制成一份可修改的表单对象，供仪表盘快捷编辑卡片回显初始值并接收修改。
     */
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

    /**
     * 【作用】在校验通过后，把可变表单模型转换为发往 {@code sp_svc_resume} 的不可变 Java 25 Record 载荷。
     */
    public ProfileUpdatePayload toPayload() {
        return new ProfileUpdatePayload(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
