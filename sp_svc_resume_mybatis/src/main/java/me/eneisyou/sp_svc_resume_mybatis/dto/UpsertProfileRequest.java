package me.eneisyou.sp_svc_resume_mybatis.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】更新个人档案的请求入参契约（采用 Java 25 不可变 Record + Jakarta Bean Validation 校验）
 * <p>
 * - 数据流向：前端或管理后台向 {@code PUT /api/v1/resume/profile} 提交 JSON 后，由 {@code ResumeController#updateProfile}
 *   触发 {@code @Valid} 自动校验，通过后再由 {@code ResumeMybatisService} 构造纯 POJO {@code ProfileEntity} 交由 MyBatis 落库。
 * - 为什么现代 Java 25 请求 DTO 首选 {@code record}，而不再需要旧版 Lombok 的 {@code @Value}？
 *   Java 原生 {@code record} 天然不可变、自带全参构造器和相等性实现，零注解处理器依赖，并且能够与 Jackson 3 和 GraalVM 原生编译无缝协作。
 * <p>
 * 【教学对照：旧版 Java 8/11 时代使用 Lombok {@code @Value} 的等同写法】
 * <pre>{@code
 * // 在 Java 还没有 record 语法的年代，写出等价的不可变入参 DTO 需要借助 Lombok @Value：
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
 * // Java 25 record 用更少的语法噪声达到了完全相同的不可变语义，同时把读取方法精简为 fullName() 风格。
 * }</pre>
 */
public record UpsertProfileRequest(
        // 【注解】@NotBlank：确保姓名不能为 null、空字符串或纯空格，在进入业务方法前由 Hibernate Validator 拦截非法请求。
        // 【注解】@Size：将姓名最大字符数限制在 64 以内，严格对齐 Liquibase 001 脚本里 t_profile.full_name VARCHAR(64) 列宽。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【注解】@NotBlank：确保个人职业定位标题必须填写有效文字内容，避免前端首屏名片出现空白主标语。
        // 【注解】@Size：将职业定位长度上限设为 200 个字符，对齐数据库列 t_profile.headline VARCHAR(200)。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【注解】@NotBlank：确保个人简介正文包含有效文本内容，底层数据库采用不限长度的 TEXT 字段存储。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【注解】@Size：所在城市和办公方式选填，填写时不得超过 80 个字符，对齐 t_profile.location VARCHAR(80)。
        @Size(max = 80) String location,
        // 【注解】@Email：当客户端填写了联系邮箱时校验其符合标准电子邮箱格式，格式不对立刻返回 400 中文错误提示。
        // 【注解】@Size：将邮箱总长度限制在 120 个字符以内，对齐数据库列 t_profile.email VARCHAR(120)。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【注解】@Size：限制 GitHub 主页链接长度不超过 255 个字符，对齐数据库列 t_profile.github_url VARCHAR(255)。
        @Size(max = 255) String githubUrl,
        // 【注解】@Size：限制 3D 形象模型地址长度不超过 255 个字符，对齐数据库列 t_profile.avatar_model_url VARCHAR(255)。
        @Size(max = 255) String avatarModelUrl,
        // 是否开放求职沟通的状态开关，基本类型 boolean 不会出现空指针问题，缺省时默认为 false
        boolean openToWork
) {
}
