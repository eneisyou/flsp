// 声明本记录类所属包路径，位于纯 Spring Data JPA 简历业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_resume_jpa.dto;

// 引入 Jakarta Bean Validation 邮箱格式校验注解
import jakarta.validation.constraints.Email;
// 引入 Jakarta Bean Validation 非空白字符串校验注解（拒绝 null、空串和纯空格）
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 字符串长度上限校验注解
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】更新个人档案的 HTTP 请求入参对象（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Web 请求模型（DTO）层。
 * - 【作用与原理】
 *   定义 {@code PUT /api/v1/resume/profile} 允许外部修改的全部个人档案字段，并通过 Jakarta Bean Validation 注解
 *   在进入 Service 前拦截非法长度或非法邮箱格式，同时隔离客户端输入与数据库主键 {@code id}、{@code updatedAt}。
 * - 【数据流向】
 *   1. 外部 HTTP 请求：{@code PUT /api/v1/resume/profile} JSON 请求体 -&gt; Jackson 3 反序列化为本 {@code record} -&gt;
 *      {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java} 的 {@code updateProfile} 上 {@code @Valid} 校验
 *      （校验失败由 {@code spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/web/GlobalExceptionHandler.java} 返回 HTTP 400） -&gt;
 *      传入 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}；
 *   2. 同进程直调：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}
 *      经 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 传入 {@code UpdateProfileCommand} -&gt;
 *      {@code ResumeJpaService#updateProfile(UpdateProfileCommand)} 转为本 {@code record} 后复用同一套写入流程；
 *   3. 持久化落地：{@code ResumeJpaService} 将字段复制到受管 {@code ProfileEntity} -&gt; {@code ProfileRepository#save} 写入表 {@code resume.t_profile}
 *      （表结构见 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 * - 【对比学习】
 *   - 与 Java 8/11 对比：旧版需要普通类 + Lombok {@code @Value}（生成 {@code getFullName()} 风格访问器）；Java 25 原生 {@code record}
 *     直接由编译器生成 {@code private final} 字段、全参构造器与同名访问器（如 {@code fullName()}），无需 Lombok 介入且天然契合 Jackson 3 与 GraalVM AOT。
 *   - 与 MyBatis 对照组对比：与 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProfileRequest.java}
 *     字段名、长度上限与校验错误提示 100% 一致。
 * - 【规则级别】《工程规范》 所有 {@code @Size(max = ...)} 上限与 {@code 001-init-resume-schema.yml} 列宽严格对齐，尽早在接口层返回 400。
 */
public record UpsertProfileRequest(
        // 【参数】站主公开显示姓名；对应 JSON 字段 `fullName`，写入表列 `resume.t_profile.full_name`（VARCHAR(64) NOT NULL）
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：拒绝 null、空串与纯空白，失败由 `GlobalExceptionHandler` 返回 HTTP 400；比仅判空的 `@NotNull` 更严格。
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：限制最大 64 字符，对齐 `t_profile.full_name VARCHAR(64)`；等效于 Hibernate 专有 `@Length(max = 64)`。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【参数】一句话个人职业定位标题；对应 JSON 字段 `headline`，写入表列 `resume.t_profile.headline`（VARCHAR(200) NOT NULL）
        // 【注解】@NotBlank：确保个人定位包含有效文字，避免首页名片副标题为空。
        // 【注解】@Size(max = 200)：限制最大 200 字符，对齐 `t_profile.headline VARCHAR(200)`。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【参数】个人详细介绍长文本正文；对应 JSON 字段 `bio`，写入表列 `resume.t_profile.bio`（TEXT NOT NULL，无固定长度上限）
        // 【注解】@NotBlank：确保个人简介正文不能为空白。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【参数】所在城市及办公模式（如 "Tokyo / Remote"），选填项；对应 JSON 字段 `location`，写入表列 `resume.t_profile.location`（VARCHAR(80)）
        // 【注解】@Size(max = 80)：传入非 null 时校验不超过 80 字符，对齐 `t_profile.location VARCHAR(80)`。
        @Size(max = 80) String location,
        // 【参数】公开联系电子邮箱，选填项；对应 JSON 字段 `email`，写入表列 `resume.t_profile.email`（VARCHAR(120)）
        // 【注解】@Email（来自 Jakarta Bean Validation）：传入非 null 非空时校验邮箱格式，非法时返回 HTTP 400；等效于自定义 `@Pattern` 邮箱正则，标准注解更安全。
        // 【注解】@Size(max = 120)：限制最大 120 字符，对齐 `t_profile.email VARCHAR(120)`。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【参数】GitHub 开源主页地址，选填项；对应 JSON 字段 `githubUrl`，写入表列 `resume.t_profile.github_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制最大 255 字符，对齐 `t_profile.github_url VARCHAR(255)`。
        @Size(max = 255) String githubUrl,
        // 【参数】前端 3D 舞台加载的人物形象模型路径，选填项；对应 JSON 字段 `avatarModelUrl`，写入表列 `resume.t_profile.avatar_model_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制最大 255 字符，对齐 `t_profile.avatar_model_url VARCHAR(255)`。
        @Size(max = 255) String avatarModelUrl,
        // 【参数】是否开放求职与面试沟通开关；基本类型 `boolean` 不会为 null，客户端缺省未传时按 `false` 反序列化，写入 `resume.t_profile.open_to_work`
        boolean openToWork
) {
    // Java record 自动生成全参规范构造器与字段访问器，无需额外方法体
}
