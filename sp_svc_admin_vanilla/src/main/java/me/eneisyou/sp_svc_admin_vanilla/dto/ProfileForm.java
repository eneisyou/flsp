package me.eneisyou.sp_svc_admin_vanilla.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【文件定位】仪表盘个人档案快捷编辑表单模型（sp_svc_admin_vanilla/.../dto/ProfileForm.java）
 * <p>
 * - 所属层级：后端 Web 视图表单对象层（dto/）。
 * - 【作用与原理】
 *   专门服务于 {@code templates/dashboard/profile-form.html} 的双向数据回显与表单提交接收：
 *   打开总览页时，控制器把下游返回的只读 {@link ProfileDto} 通过 {@link #from(ProfileDto)} 复制成可变表单对象放入 {@code Model}；
 *   管理员点击保存后，Spring MVC 把请求参数逐项写入本对象，再触发 Jakarta Bean Validation 字段校验，校验通过后通过 {@link #toPayload()} 转为不可变 {@link ProfileUpdatePayload} 发往下游。
 * - 【数据流向】
 *   下游 {@code ProfileDto} → {@link #from(ProfileDto)} → {@code dashboard/profile-form.html} 渲染输入值 →
 *   浏览器 {@code POST /admin/profile} → {@code ResumeAdminController#updateProfile} 接收并校验 {@code ProfileForm} →
 *   {@link #toPayload()} 生成 {@link ProfileUpdatePayload} → {@code ResumeAdminClient#updateProfile}。
 * - 【对比学习】
 *   为什么这里用普通类加 Lombok {@code @Getter/@Setter}，而下游请求载荷 {@link ProfileUpdatePayload} 用 Java 25 {@code record}？
 *   因为 Spring MVC 的 {@code @ModelAttribute} 配合 Thymeleaf {@code th:field="*{...}"} 在渲染空白表单和失败回显时需要可变对象与无参构造器；
 *   而跨服务发送 JSON 请求体只需要只读快照，用 {@code record} 更简洁安全。
 */
// 【注解】@Getter（来自 Lombok）：编译期为所有字段生成标准 getter 方法，供 Thymeleaf 的 th:field="*{...}" 表达式读取并回显表单当前值。
@Getter
// 【注解】@Setter（来自 Lombok）：编译期为所有字段生成标准 setter 方法，供 Spring MVC 在收到 POST /admin/profile 表单请求时把每个输入框的值填入对应属性。
@Setter
public class ProfileForm {

    // =========================================================================
    // 【分区】一、表单字段与 Jakarta Bean Validation 校验规则
    // =========================================================================

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求候选人姓名去掉首尾空白后不能为空，校验失败时把提示语写入 BindingResult。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制姓名最长不超过 64 个字符，与下游 sp_svc_resume 数据库表列宽保持一致。
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求职业定位标题去掉首尾空白后不能为空，避免前台名片主标题留空。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size（来自 Jakarta Validation）：限制职业定位标题最长不超过 200 个字符，防止超长内容传给下游保存时触发数据库长度超限错误。
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank（来自 Jakarta Validation）：要求个人简介正文不能为空白，保证前台个人介绍区域有实际展示内容。
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size（来自 Jakarta Validation）：限制常驻城市最长不超过 80 个字符（此项允许留空），与下游数据库表字段宽度对齐。
    @Size(max = 80)
    private String location;

    // 【注解】@Email（来自 Jakarta Validation）：按标准电子邮箱格式检查联系邮箱（留空时放行，不为空时必须符合邮箱格式），防止填错联系方式。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size（来自 Jakarta Validation）：限制联系邮箱最长不超过 120 个字符，与下游数据库字段长度限制一致。
    @Size(max = 120)
    private String email;

    // 【注解】@Size（来自 Jakarta Validation）：限制 GitHub 主页链接最长不超过 255 个字符，与下游简历表的 URL 字段宽度一致。
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size（来自 Jakarta Validation）：限制 3D 虚拟形象模型资源路径最长不超过 255 个字符，避免误粘贴超长路径引发下游保存失败。
    @Size(max = 255)
    private String avatarModelUrl;

    // 对应页面上的开放求职复选框 th:field="*{openToWork}"，新建空白表单时默认勾选开放求职状态
    private boolean openToWork = true;

    // =========================================================================
    // 【分区】二、视图表单对象与下游只读 DTO / 请求载荷的相互转换
    // =========================================================================

    /**
     * 【作用与原理】把下游简历服务返回的只读 {@link ProfileDto} 复制为可编辑的表单对象，供仪表盘个人档案卡片填充初始展示值。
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
     * 【作用与原理】在后端参数校验通过后，把可变表单对象转换为不可变的 {@link ProfileUpdatePayload}，准备序列化为 JSON 发往 {@code sp_svc_resume}。
     */
    public ProfileUpdatePayload toPayload() {
        return new ProfileUpdatePayload(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
