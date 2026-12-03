package me.eneisyou.sp_svc_admin_vendor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProfileDto;

/**
 * 【L1 文件定位】Thymeleaf 个人档案编辑表单数据模型（可变 JavaBean + Lombok {@code @Getter/@Setter}）
 * <p>
 * - 职责：专门接收 {@code templates/dashboard/profile-form.html} 页面提交过来的个人档案表单内容，同时配合 Jakarta Bean Validation 完成逐字段校验与错误回显。
 * - 设计对照（为什么表单对象保留 Lombok 可变 class，而 RPC 载荷改用 Java 25 {@code record}？）：
 *   Spring MVC 的 {@code @ModelAttribute} 参数填值器与 Thymeleaf 的 {@code th:field="*{...}"} 在表单回显和逐字段赋值时
 *   依赖无参构造器与可变 Setter；当表单校验通过后，再通过 {@link #toPayload()} 转换为不可变 Record {@link ProfileUpdatePayload}
 *   发往下游微服务，从而把「视图表单态」与「跨服务 RPC 不可变契约」彻底分层解耦。
 */
// 【注解】@Getter：Lombok 编译期自动生成所有成员变量的 getter 方法，供 Thymeleaf 模板在渲染表单时读取初始值或回显值。
@Getter
// 【注解】@Setter：Lombok 编译期自动生成所有成员变量的 setter 方法，这样 Spring MVC 收到 HTTP POST 表单请求后，就能按字段名把浏览器发来的每一项内容逐个填进这个对象里。
@Setter
public class ProfileForm {

    // 【注解】@NotBlank：Jakarta Bean Validation 必填约束，确保去掉首尾空格后姓名仍然非空，失败时错误信息进入 BindingResult。
    @NotBlank(message = "姓名不能为空")
    // 【注解】@Size：限制姓名最大长度为 64 个字符，与 sp_svc_resume 数据库表列宽定义保持一致。
    @Size(max = 64)
    private String fullName;

    // 【注解】@NotBlank：告诉校验框架在管理员提交个人档案表单前先检查这一项，候选人的一句话职业定位既不能留空也不能只填空格，不通过时把错误提示放进 BindingResult。
    @NotBlank(message = "个人定位不能为空")
    // 【注解】@Size：限制管理员填写的职业定位标题最多不超过 200 个字符，防止超长文案在发往下游简历服务写入数据库时触发字段截断报错。
    @Size(max = 200)
    private String headline;

    // 【注解】@NotBlank：告诉校验框架在提交表单时强制检查个人简介正文，确保去掉首尾空白后仍有实际内容，避免前端名片卡片变成空白。
    @NotBlank(message = "个人简介不能为空")
    private String bio;

    // 【注解】@Size：检查管理员填写的常驻城市文字长度不能超过 80 个字符（留空时允许通过），保证数据长度和下游简历数据库列宽保持一致。
    @Size(max = 80)
    private String location;

    // 【注解】@Email：让校验框架按标准电子邮箱格式检查输入内容（留空不报错），一旦管理员手误填错邮箱格式就立刻拦下并原样提示修改。
    @Email(message = "邮箱格式不正确")
    // 【注解】@Size：把联系邮箱字符串的最大长度限制在 120 个字符以内，避免超长邮箱地址在传给下游简历微服务入库时失败。
    @Size(max = 120)
    private String email;

    // 【注解】@Size：把管理员填写的 GitHub 主页链接限制在 255 个字符以内，与下游简历表的 URL 字段上限保持一致，防止超长链接入库报错。
    @Size(max = 255)
    private String githubUrl;

    // 【注解】@Size：限制前端 3D 虚拟形象模型资源路径最长不超过 255 个字符，避免填错或粘入过长地址导致后端保存档案时触发数据库约束异常。
    @Size(max = 255)
    private String avatarModelUrl;

    // 配合 Thymeleaf 复选框 th:field="*{openToWork}" 使用，默认保持开放求职状态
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
     * 【作用】在表单校验通过后，把可变表单模型冻结转换为不可变的 Java 25 Record 载荷发往下游简历服务。
     */
    public ProfileUpdatePayload toPayload() {
        return new ProfileUpdatePayload(
                fullName, headline, bio, location, email, githubUrl, avatarModelUrl, openToWork
        );
    }
}
