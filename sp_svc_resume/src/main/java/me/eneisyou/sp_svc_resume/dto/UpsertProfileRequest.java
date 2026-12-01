package me.eneisyou.sp_svc_resume.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 【L1 文件定位】更新个人档案的入参契约（Java 25 Record + Jakarta Bean Validation）
 * <p>
 * - 上下游引用：
 *   * 由 {@code ResumeController#updateProfile} 接收（配合 {@code @Valid @RequestBody} 自动触发校验）；
 *   * 亦由 {@code sp_svc_admin} 后台通过 {@code ResumeAdminClient} 发送 JSON 写入。
 * - 校验失败联动：若违反任意注解约束，Spring MVC 抛出 {@code MethodArgumentNotValidException}，
 *   由 {@code sp_lib_config/.../GlobalExceptionHandler} 统一拼装中文提示并返回 HTTP 400。
 */
public record UpsertProfileRequest(
        // 【注解】@NotBlank：Jakarta Bean Validation 非空白校验注解，拒绝 null、空串 "" 与纯空格 "   "（比 @NotNull/@NotEmpty 更适合文本字段）。
        // 【原理】由 Controller 入口的 @Valid 触发 Hibernate Validator 检查，不通过时汇总 message 抛 MethodArgumentNotValidException -> HTTP 400。
        // 【注解】@Size：Jakarta Bean Validation 字符长度边界约束注解，此处 `max = 64` 严格对齐 Liquibase 001 `t_profile.full_name VARCHAR(64)` 防止落库截断或抛 DB 异常。
        // 【性质】[入参防线与表结构对齐规范]
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【注解】@NotBlank：确保个人职业定位非空白
        // 【注解】@Size：限制个人定位长度 <= 200（对齐 t_profile.headline VARCHAR(200)）
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【注解】@NotBlank：确保个人简介正文非空白（对应 TEXT 列无定长限制）
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【注解】@Size：限制所在城市/办公方式 <= 80（对齐 t_profile.location VARCHAR(80)）
        @Size(max = 80) String location,
        // 【注解】@Email：Jakarta Bean Validation 邮箱格式校验注解，按标准规则验证邮箱合法性（允许 null/空串，非空时必须合规）。
        // 【注解】@Size：限制邮箱总长度 <= 120（对齐 t_profile.email VARCHAR(120)）
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【注解】@Size：限制 GitHub 主页链接 <= 255（对齐 t_profile.github_url VARCHAR(255)）
        @Size(max = 255) String githubUrl,
        // 【注解】@Size：限制 3D 形象模型地址 <= 255（对齐 t_profile.avatar_model_url VARCHAR(255)）
        @Size(max = 255) String avatarModelUrl,
        // 求职开放状态开关（boolean 基本类型默认 false，无空值风险）
        boolean openToWork
) {
}
