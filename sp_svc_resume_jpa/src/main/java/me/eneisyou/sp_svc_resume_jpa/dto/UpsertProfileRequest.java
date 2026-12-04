package me.eneisyou.sp_svc_resume_jpa.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】更新个人档案的 HTTP 请求参数对象（sp_svc_resume_jpa/.../dto/UpsertProfileRequest.java）
 * <p>
 * - 所属层级：接口入参模型层（DTO）。
 * - 【数据流向】
 *   前端或管理后台发送 {@code PUT /api/v1/resume/profile} JSON 请求体 ->
 *   Spring MVC 通过 Jackson 3 反序列化为本 {@code record} 实例 ->
 *   {@code ResumeController#updateProfile} 上的 {@code @Valid} 触发 Jakarta Bean Validation 逐字段校验 ->
 *   若任一字段不合法，立刻抛出参数校验异常并由 {@code sp_lib_config} 的 {@code GlobalExceptionHandler} 转为 HTTP 400 统一 JSON 返回；
 *   校验通过后交给 {@code ResumeJpaService#updateProfile} 写入 {@code ProfileEntity}。
 * - 【对比学习】为什么在 Java 25 中优先用 {@code record} 定义请求 DTO，而不是旧版 Lombok {@code @Value}？
 *   Java 25 原生 {@code record} 自动生成 {@code private final} 字段、全参构造器、同名读取方法（如 {@code fullName()}）、
 *   {@code equals}/{@code hashCode}/{@code toString}，不依赖 Lombok 编译期字节码改写，且对 Jackson 3 和 GraalVM 原生构建支持更直接。
 * <pre>{@code
 * // 旧版 Java 8/11 时代使用 Lombok @Value 的等价写法：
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
 * // 区别在于 Lombok @Value 生成 getFullName() 风格的 getter，而 Java record 生成更简洁的 fullName()。
 * }</pre>
 */
public record UpsertProfileRequest(
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：拒绝 null、空字符串和纯空格文本，比只判空的 `@NotNull` 更严格。
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制姓名不超过 64 个字符，与 Liquibase 001 脚本中 `t_profile.full_name VARCHAR(64)` 长度一致，避免写数据库时才报超长错误。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求个人职业定位必须包含有效文字，避免首页名片标题为空白。
        // 【注解】@Size(max = 200)（来自 Jakarta Bean Validation）：限制长度不超过 200 个字符，与 `t_profile.headline VARCHAR(200)` 保持一致。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：要求个人简介正文不能为空白；数据库对应无固定上限的 `TEXT` 列，因此无需加 `@Size`。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：所在城市或办公方式允许留空，但填写时不能超过 80 个字符，对齐 `t_profile.location VARCHAR(80)`。
        @Size(max = 80) String location,
        // 【注解】@Email（来自 Jakarta Bean Validation）：允许留空，一旦填写就必须符合标准电子邮箱格式，否则返回 HTTP 400 中文错误提示。
        // 【注解】@Size(max = 120)（来自 Jakarta Bean Validation）：限制邮箱长度不超过 120 个字符，对齐 `t_profile.email VARCHAR(120)`。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制 GitHub 主页地址不超过 255 个字符，对齐 `t_profile.github_url VARCHAR(255)`。
        @Size(max = 255) String githubUrl,
        // 【注解】@Size(max = 255)（来自 Jakarta Bean Validation）：限制前端 3D 舞台加载的 `.glb` 模型路径长度不超过 255 个字符，对齐 `t_profile.avatar_model_url VARCHAR(255)`。
        @Size(max = 255) String avatarModelUrl,
        // 【作用与原理】是否开放求职交流的状态开关；使用基本类型 `boolean` 可避免空值判断，调用方未传该字段时默认解析为 `false`。
        boolean openToWork
) {
}
