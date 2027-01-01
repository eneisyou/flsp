// 声明本记录类所属包路径，位于纯 MyBatis 简历业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_resume_mybatis.dto;

// 引入 Jakarta Bean Validation 邮箱格式校验注解
import jakarta.validation.constraints.Email;
// 引入 Jakarta Bean Validation 非空白字符串校验注解（拒绝 null、空串及纯空白字符）
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

/**
 * 【文件定位】更新个人档案的 HTTP 请求入参对象（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProfileRequest.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Web 请求模型（DTO）层。
 * - 【作用与原理】
 *   定义 {@code PUT /api/v1/resume/profile} 接口允许客户端提交的全部可编辑档案字段，并通过 Jakarta Bean Validation 注解
 *   在进入业务层之前拦截非法长度或非法邮箱格式；同时把客户端输入与数据库主键 {@code id}、{@code updatedAt} 隔离，避免外部请求篡改服务端控制字段。
 * - 【数据流向】
 *   1. 外部 HTTP 请求：{@code PUT /api/v1/resume/profile} JSON 请求体 -&gt; Jackson 反序列化为本 {@code record} -&gt;
 *      {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/controller/ResumeController.java} 的 {@code updateProfile} 上 {@code @Valid} 校验 -&gt;
 *      传入 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 的 {@code updateProfile(UpsertProfileRequest)}；
 *   2. 同进程直调：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *      经 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 传入 {@code UpdateProfileCommand} -&gt;
 *      {@code ResumeMybatisService#updateProfile(UpdateProfileCommand)} 将其转换为本 {@code record} 后复用同一套入库逻辑；
 *   3. 持久化落地：{@code ResumeMybatisService} 把本 {@code record} 组装为 {@code ProfileEntity} -&gt; {@code ProfileMapper} 写入表 {@code resume.t_profile}
 *      （表结构定义见 {@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 * - 【对比学习】
 *   - 与 Java 8/11 对比：旧写法需要普通类 + Lombok {@code @Value}（或手写 {@code private final} 字段 + 构造器 + getter）；
 *     Java 25 原生 {@code record} 由编译器直接生成不可变字段、全参构造器、无 {@code get} 前缀访问器（如 {@code fullName()}）与 {@code equals/hashCode/toString}，
 *     零注解处理器依赖，天然适配 Jackson 3 和 GraalVM AOT。
 *   - 与 JPA 对照组对比：与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProfileRequest.java}
 *     的字段名、长度上限和校验提示语完全一致。
 * - 【规则级别】《工程规范》 所有 {@code @Size(max = ...)} 上限必须与 Liquibase 建表脚本 {@code 001-init-resume-schema.yml} 中的列宽严格对齐，
 *   确保超长文本在 Controller 入口返回清晰的 HTTP 400，而不是等到数据库层抛出 SQL 截断异常返回 500。
 */
public record UpsertProfileRequest(
        // 【参数】站主公开显示姓名；对应前端/管理台提交的 JSON 字段 `fullName`，最终写入 `resume.t_profile.full_name`（VARCHAR(64)）
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：要求字符串非 null 且去除首尾空白后长度大于 0，不满足时由 GlobalExceptionHandler（spring/lib_config/.../GlobalExceptionHandler.java）返回 HTTP 400 与指定提示语。
        //   2. 等效替代：`@NotEmpty` 允许纯空格字符串通过，不够严格；手工在 Service 里写 `if (s == null || s.isBlank())` 虽等效但会把参数校验逻辑散落到业务层。
        // 【注解】@Size(max = 64)（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：限制字符数不超过 64，与 `001-init-resume-schema.yml` 中 `t_profile.full_name VARCHAR(64)` 严格一致。
        //   2. 等效替代：Hibernate Validator 专有注解 `@Length(max = 64)`，但 `@Size` 属于标准 Jakarta 规范注解，不绑定特定校验实现。
        @NotBlank(message = "姓名不能为空") @Size(max = 64) String fullName,
        // 【参数】一句话个人职业定位标题；对应 JSON 字段 `headline`，写入 `resume.t_profile.headline`（VARCHAR(200)）
        // 【注解】@NotBlank：确保个人定位包含有效非空白文字，防止首页头部名片副标题为空白。
        // 【注解】@Size(max = 200)：限制最多 200 个字符，对齐 `t_profile.headline VARCHAR(200)`；等效于 Hibernate 专有 `@Length(max = 200)`。
        @NotBlank(message = "个人定位不能为空") @Size(max = 200) String headline,
        // 【参数】个人详细介绍正文；对应 JSON 字段 `bio`，写入 `resume.t_profile.bio`（TEXT，不限制固定列宽）
        // 【注解】@NotBlank：要求简介正文不能为空白；因数据库列为 `TEXT` 长文本，故不额外设置 `@Size` 上限。
        @NotBlank(message = "个人简介不能为空") String bio,
        // 【参数】所在城市及办公模式（如 "Tokyo / Remote"），选填项；对应 JSON 字段 `location`，写入 `resume.t_profile.location`（VARCHAR(80)）
        // 【注解】@Size(max = 80)：当客户端传入非 null 值时校验长度不超过 80，对齐 `t_profile.location VARCHAR(80)`；传 null 时本注解放行。
        @Size(max = 80) String location,
        // 【参数】公开联系电子邮箱，选填项；对应 JSON 字段 `email`，写入 `resume.t_profile.email`（VARCHAR(120)）
        // 【注解】@Email（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：当传入值非 null 且非空时校验是否符合邮箱格式，非法时返回 HTTP 400 及提示“邮箱格式不正确”。
        //   2. 等效替代：`@Pattern(regexp = "...")` 自定义邮箱正则；使用标准 `@Email` 语义清晰且避免手写正则出错。
        // 【注解】@Size(max = 120)：限制邮箱总长度不超过 120，对齐 `t_profile.email VARCHAR(120)`。
        @Email(message = "邮箱格式不正确") @Size(max = 120) String email,
        // 【参数】GitHub 主页地址，选填项；对应 JSON 字段 `githubUrl`，写入 `resume.t_profile.github_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制链接长度不超过 255，对齐 `t_profile.github_url VARCHAR(255)`。
        @Size(max = 255) String githubUrl,
        // 【参数】前端 3D 舞台加载的人物模型资源路径或地址，选填项；对应 JSON 字段 `avatarModelUrl`，写入 `resume.t_profile.avatar_model_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制模型地址长度不超过 255，对齐 `t_profile.avatar_model_url VARCHAR(255)`。
        @Size(max = 255) String avatarModelUrl,
        // 【参数】是否开放求职与面试沟通开关；基本类型 `boolean` 不可为 null，客户端未传该字段时 Jackson 默认按 `false` 反序列化，
        // 最终写入 `resume.t_profile.open_to_work`（BOOLEAN NOT NULL）
        boolean openToWork
) {
    // Java record 自动提供全参规范构造器与各字段访问器，无需手写额外方法体
}
