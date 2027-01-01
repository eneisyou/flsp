// 声明本记录类所属包路径，位于纯 MyBatis 简历业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_resume_mybatis.dto;

// 引入 Jakarta Bean Validation 非空白字符串校验注解
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 正则表达式格式校验注解
import jakarta.validation.constraints.Pattern;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

// 引入 JDK List 接口，用于接收前端提交的技术栈标签字符串数组
import java.util.List;

/**
 * 【文件定位】新增或更新精选项目作品的 HTTP 请求入参对象（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; Web 请求模型（DTO）层。
 * - 【作用与原理】
 *   统一承载 {@code POST /api/v1/resume/projects}（新增）和 <code>PUT /api/v1/resume/projects/{id}</code>（更新）的请求体，
 *   在 Controller 入口即通过 Jakarta Bean Validation 完成必填项、{@code slug} 路由安全字符集和数据库列宽校验。
 * - 【数据流向】
 *   1. 外部 HTTP 请求：JSON 请求体 -&gt; Jackson 反序列化为本 {@code record} -&gt;
 *      {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/controller/ResumeController.java}（{@code createProject} / {@code updateProject}）
 *      上的 {@code @Valid} 校验 -&gt; 传入 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}；
 *   2. 同进程直调：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java}
 *      通过 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 传入 {@code CreateProjectCommand} -&gt;
 *      {@code ResumeMybatisService#createProject(CreateProjectCommand)} 转为本 {@code record} 复用同一套查重和入库流程；
 *   3. 持久化落地：{@code ResumeMybatisService#buildProjectEntity} 将本 {@code record} 转成 {@code ProjectEntity}（其中 {@code techStack} 列表会用逗号拼成 {@code techStackCsv}）
 *      -&gt; {@code ProjectMapper} 执行插入或带手写 CAS 乐观锁的更新，写入表 {@code resume.t_project}
 *      （表结构见 {@code spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 * - 【避坑提醒】
 *   即使 MyBatis 实体 {@code ProjectEntity} 是普通 Java 对象而非 JPA 受管实体，也不能把它直接用作 Controller 请求体参数；
 *   使用本 {@code record} 隔离后，外部客户端无法在 JSON 中塞入 {@code id}、{@code version}、{@code createdAt} 来篡改主键或绕过乐观锁版本号校验。
 * - 【对比学习】
 *   - 使用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}；
 *   - 与对照组 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java}
 *     的所有字段名、正则规则和校验错误提示完全一致。
 */
public record UpsertProjectRequest(
        // 【参数】项目的 URL 唯一路径标识（例如 `jaxp-monorepo`），用于前端拼接详情页路径 `/projects/:slug`，对应表列 `resume.t_project.slug`（VARCHAR(80) UNIQUE）
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：禁止 `slug` 为 null、空串或纯空格，校验失败时由 `spring/lib_config/.../GlobalExceptionHandler.java` 返回 HTTP 400。
        //   2. 等效替代：无更简洁的标准注解（`@NotEmpty` 允许纯空格，不能替代）。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：用正则表达式 `^[a-z0-9-]+$` 强制要求 `slug` 只能由小写英文字母、数字和短横线组成，
        //      防止空格、斜杠、中文或特殊符号破坏 URL 路由或引发路径穿越风险。
        //   2. 等效替代：在 Service 里手写 `Pattern.matches("^[a-z0-9-]+$", slug)` 并手动抛 `BusinessException`；声明式注解能在进入 Service 前统一拦截。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：
        //   1. 作用与效果：限制最大长度 80，严格对齐 `001-init-resume-schema.yml` 中 `t_project.slug VARCHAR(80)`。
        //   2. 等效替代：Hibernate 专有 `@Length(max = 80)`；标准 `@Size` 具备跨校验实现可移植性。
        @Size(max = 80)
        String slug,
        // 【参数】项目主标题；对应 JSON 字段 `title`，写入 `resume.t_project.title`（VARCHAR(120) NOT NULL）
        // 【注解】@NotBlank：保证项目卡片和详情页标题非空白。
        // 【注解】@Size(max = 120)：限制最多 120 字符，对齐 `t_project.title VARCHAR(120)`。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【参数】项目副标题，选填项；对应 JSON 字段 `subtitle`，写入 `resume.t_project.subtitle`（VARCHAR(180)）
        // 【注解】@Size(max = 180)：传入非 null 时校验不超过 180 字符，对齐 `t_project.subtitle VARCHAR(180)`。
        @Size(max = 180) String subtitle,
        // 【参数】项目技术分类标签（如 "全栈架构"、"AI 工程"）；对应 JSON 字段 `category`，写入 `resume.t_project.category`（VARCHAR(60) NOT NULL）
        // 【注解】@NotBlank：确保项目必须归属明确分类。
        // 【注解】@Size(max = 60)：限制最多 60 字符，对齐 `t_project.category VARCHAR(60)`。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【参数】项目列表卡片显示的简短摘要；对应 JSON 字段 `summary`，写入 `resume.t_project.summary`（VARCHAR(400) NOT NULL）
        // 【注解】@NotBlank：确保卡片摘要包含有效内容。
        // 【注解】@Size(max = 400)：限制最多 400 字符，对齐 `t_project.summary VARCHAR(400)`。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 【参数】项目详情页完整长文本说明，选填项；对应 JSON 字段 `content`，写入 `resume.t_project.content`（TEXT 列，无固定长度上限）
        String content,
        // 【参数】项目封面图片链接地址，选填项；对应 JSON 字段 `coverUrl`，写入 `resume.t_project.cover_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制封面链接最多 255 字符，对齐 `t_project.cover_url VARCHAR(255)`。
        @Size(max = 255) String coverUrl,
        // 【参数】技术栈标签字符串列表（例如 `["Java 25", "MyBatis 4.0.1"]`），选填项；
        // 写入数据库前由 `ResumeMybatisService#buildProjectEntity` 拼接为逗号分隔字符串存入 `resume.t_project.tech_stack_csv`（VARCHAR(400)）
        List<String> techStack,
        // 【参数】开源代码仓库链接，选填项；对应 JSON 字段 `repoUrl`，写入 `resume.t_project.repo_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制仓库链接最多 255 字符，对齐 `t_project.repo_url VARCHAR(255)`。
        @Size(max = 255) String repoUrl,
        // 【参数】在线演示站点链接，选填项；对应 JSON 字段 `demoUrl`，写入 `resume.t_project.demo_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制演示链接最多 255 字符，对齐 `t_project.demo_url VARCHAR(255)`。
        @Size(max = 255) String demoUrl,
        // 【参数】是否设为精选高亮项目；基本类型 `boolean` 未传时默认 `false`，写入 `resume.t_project.highlight`，并参与 `/api/v1/resume/analytics` 精选数统计
        boolean highlight,
        // 【参数】项目展示排序权重，数值越小越靠前；基本类型 `int` 未传时默认 `0`，写入 `resume.t_project.display_order`（建有索引 `idx_project_display_order`）
        int displayOrder
) {
    // Java record 自动提供全参规范构造器与各字段访问器，无需额外方法体
}
