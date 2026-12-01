package me.eneisyou.sp_svc_admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【L1 文件定位】Thymeleaf 个人档案编辑表单绑定对象（可变 JavaBean）
 * <p>
 * - 为什么 SSR 表单对象用可变 class + {@code @Getter/@Setter}，而下游发 JSON 载荷用不可变 Record（{@link ProfileUpdatePayload}）？
 *   【原理】Thymeleaf {@code th:object} + Spring {@code @ModelAttribute} 在校验失败回显页面与增量绑定字段时需要无参构造器与 Setter；
 *   校验通过后调用 {@link #toPayload()} 转为不可变 Record 再通过 {@code @HttpExchange} 发出，做到「视图表单模型与 RPC 契约解耦」。
 */
// 【注解】@Getter：Lombok 编译期生成 getter，供 Thymeleaf 表达式 th:field="*{...}" 读取表单回显值
@Getter
// 【注解】@Setter：Lombok 编译期生成 setter，供 Spring MVC @ModelAttribute 数据绑定器将 POST 表单字段注入本对象
@Setter
public class ProfileForm {

    // 【注解】@NotBlank：Jakarta Bean Validation 必填校验（非 null 且去空白后非空），校验结果汇入 Controller 的 BindingResult
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size：限制姓名最长 64 字符，与 sp_svc_resume 数据库列长度一致
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank：要求职业定位非空白
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size：限制个人定位最长 200 字符
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank：要求个人简介正文非空白
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size：限制常驻城市最长 80 字符（选填）
    @Size(max = 80)
    private String location;

    // 【注解】@Email：Jakarta Bean Validation 邮箱格式校验（允许为 null/空字符串，填写时必须符合标准邮箱语法）
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size：限制联系邮箱最长 120 字符
    @Size(max = 120)
    private String email;

    // 【注解】@Size：限制 GitHub 链接最长 255 字符
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size：限制 3D 虚拟形象模型资源路径最长 255 字符
    @Size(max = 255)
    private String avatarModelUrl;

    // 【绑定说明】布尔字段配合 Thymeleaf th:field="*{openToWork}" 渲染复选框，默认开启求职状态
    private boolean openToWork = true;

    /** 【作用】将下游微服务返回的只读 ProfileDto 转为可供 dashboard.html 表单回显的可变表单模型 */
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

    public ProfileUpdatePayload toPayload() {
        return new ProfileUpdatePayload(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
