package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】更新个人档案的请求入参契约（采用 Java 25 不可变 Record + Jakarta Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台通过 {@code PUT /api/v1/resume/profile} 提交 JSON 请求体，Spring MVC 先利用 Jackson 3 把 JSON 反序列化为本 Record 实例，
 *   再由 {@code ResumeController#updateProfile} 上的 {@code @Valid} 触发参数校验；若校验不通过，会立刻抛出参数异常并由 {@code sp_lib_config} 的
 *   {@code GlobalExceptionHandler} 组装成统一的 400 中文错误响应返回给调用方。
 * - 为什么现代 Java 25 请求 DTO 首选 {@code record}，而不是旧版 Lombok 的 {@code @Value}？
 *   Java 原生 {@code record} 天生就是不可变数据载体，编译器会自动生成全参构造器、同名读取方法、{@code equals}、{@code hashCode} 和 {@code toString}，
 *   完全不需要依赖 Lombok 编译期字节码改写，可读性更高、对 GraalVM 原生镜像和 Jackson 3 更加友好。
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 如果项目还停留在没有 record 的旧版 Java，等价的不可变 DTO 需要借助 Lombok @Value：
 * @Value
 * public class UpsertProfileRequest {
 *     @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName;
 *     @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline;
 *     @NotBlank(message = "个人简介不能为空") String bio;
 *     @Size(max = 80) String location;
 *     @Email(message = "邮箱格式不正确") @Size(max = 120) String email;
 *     @Size(max = 255) String githubUrl;
 *     @Size(max = 255) String avatarModelUrl;
 *     boolean openToWork;
 * }
 * // 区别在于：Lombok @Value 会生成 getFullName() 风格的读取方法，而 Java 25 record 生成更简洁的 fullName()，并且属于语言原生语法。
 * }</pre>
 */
public record UpsertProfileRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 的非空白文本校验注解，会同时拒绝 null、空字符串和全空格输入，比只判空的 @NotNull 更适合挡住无意义的纯空格姓名。
        // 【注解】@Size：字符长度上限校验注解，将姓名最大长度严格限制在 64 个字符以内，与 Liquibase 001 脚本里 t_profile.full_name 的 VARCHAR(64) 数据库列宽保持完全一致，防止数据落库时才报错。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【注解】@NotBlank：确保个人职业定位标题必须填写有效文字，避免首页名片出现空白标题影响展示。
        // 【注解】@Size：将个人定位长度限制在 200 个字符以内，提前拦截超过 t_profile.headline VARCHAR(200) 长度限制的输入。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【注解】@NotBlank：确保个人简介正文必须包含实际内容，数据库底层对应不限长度的 TEXT 字段因此无需额外加 @Size 上限。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【注解】@Size：所在城市和办公方式为选填项，但一旦填写就不能超过 80 个字符，对齐 t_profile.location VARCHAR(80) 数据库列宽。
        @Size(max = 80) String location,
        // 【注解】@Email：邮箱格式校验注解，允许留空，但只要客户端传入了内容就必须符合标准电子邮箱格式，否则直接返回 400 中文提示。
        // 【注解】@Size：将公开联系邮箱的总长度限制在 120 个字符以内，对齐数据库列 t_profile.email VARCHAR(120)。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【注解】@Size：限制 GitHub 主页链接长度不超过 255 个字符，避免超长链接写库失败，对齐 t_profile.github_url VARCHAR(255)。
        @Size(max = 255) String githubUrl,
        // 【注解】@Size：限制 3D 形象模型地址长度不超过 255 个字符，供前端 3D 舞台组件加载对应的 .glb 资产文件，对齐 t_profile.avatar_model_url VARCHAR(255)。
        @Size(max = 255) String avatarModelUrl,
        // 是否开放求职机会的状态开关，使用基本类型 boolean 可以天然避免空值判断烦恼，未传时默认按 false 处理
        boolean openToWork
) {
}
