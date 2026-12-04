package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】更新个人档案的请求入参对象（sp_svc_resume_mybatis/.../dto/UpsertProfileRequest.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 接口请求模型（DTO）层。
 * - 【数据流向】
 *   前端或管理后台向 {@code PUT /api/v1/resume/profile} 提交 JSON 请求体 -> Jackson 反序列化为本 {@code record} ->
 *   {@code ResumeController#updateProfile} 上的 {@code @Valid} 触发 Bean Validation 校验 -> 校验通过后由
 *   {@code ResumeMybatisService#upsertProfile} 转成可变对象 {@code ProfileEntity} 交给 {@code ProfileMapper} 写入数据库。
 * - 【对比学习】
 *   在 Java 8/11 时代，要写出同样的不可变请求对象通常需要给普通类贴上 Lombok {@code @Value}；
 *   在 Java 25 中直接使用原生 {@code record}，编译器会自动生成不可变字段、全参构造器、无 {@code get} 前缀的读取方法（如 {@code fullName()}）
 *   以及 {@code equals/hashCode/toString}，无需额外编译插件，也更契合 Jackson 3 与 GraalVM 原生构建。
 * - 【规则级别】[工程规范] 请求入参长度限制应与 Liquibase 表结构列宽保持一致，尽早在控制器入口拦截超长输入。
 */
public record UpsertProfileRequest(
        // 【注解】@NotBlank（Jakarta Bean Validation）：确保姓名不能为 null、空字符串或纯空格，非法输入会在进入业务方法前被拦截并返回 400。
        // 【注解】@Size(max = 64)（Jakarta Bean Validation）：限制姓名最多 64 个字符，与表 `t_profile.full_name VARCHAR(64)` 保持一致。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【注解】@NotBlank：确保个人职业定位必须包含有效文字，避免前端名片标题为空。
        // 【注解】@Size(max = 200)：限制职业定位最多 200 个字符，与表 `t_profile.headline VARCHAR(200)` 保持一致。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【注解】@NotBlank：确保个人简介正文不为空白，底层数据库使用不限长度的 `TEXT` 列保存。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【注解】@Size(max = 80)：所在城市和办公方式允许不填，填写时最多 80 个字符，与 `t_profile.location VARCHAR(80)` 一致。
        @Size(max = 80) String location,
        // 【注解】@Email（Jakarta Bean Validation）：当客户端传入邮箱时校验其格式是否合法，不合法则立即返回 400 及中文提示。
        // 【注解】@Size(max = 120)：限制邮箱最多 120 个字符，与 `t_profile.email VARCHAR(120)` 一致。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【注解】@Size(max = 255)：限制 GitHub 主页链接最多 255 个字符，与 `t_profile.github_url VARCHAR(255)` 一致。
        @Size(max = 255) String githubUrl,
        // 【注解】@Size(max = 255)：限制 3D 形象模型地址最多 255 个字符，与 `t_profile.avatar_model_url VARCHAR(255)` 一致。
        @Size(max = 255) String avatarModelUrl,
        // 是否开放求职沟通的状态开关，基本类型 `boolean` 不会为 null，未传时默认按 `false` 处理
        boolean openToWork
) {
}
