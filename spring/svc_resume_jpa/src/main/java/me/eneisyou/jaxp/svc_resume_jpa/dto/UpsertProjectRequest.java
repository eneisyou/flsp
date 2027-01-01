// 声明本记录类所属包路径，位于纯 Spring Data JPA 简历业务模块的请求传输对象（DTO）包下
package me.eneisyou.jaxp.svc_resume_jpa.dto;

// 引入 Jakarta Bean Validation 非空白字符串校验注解
import jakarta.validation.constraints.NotBlank;
// 引入 Jakarta Bean Validation 正则表达式格式校验注解
import jakarta.validation.constraints.Pattern;
// 引入 Jakarta Bean Validation 字符串长度限制注解
import jakarta.validation.constraints.Size;

// 引入 JDK List 集合接口，用于接收前端提交的技术栈标签数组
import java.util.List;

/**
 * 【文件定位】新增或更新精选项目作品的 HTTP 请求入参对象（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/dto/UpsertProjectRequest.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; Web 请求模型（DTO）层。
 * - 【作用与原理】
 *   统一承载 {@code POST /api/v1/resume/projects}（新增）和 <code>PUT /api/v1/resume/projects/{id}</code>（更新）的 JSON 请求体，
 *   在 Controller 入口即通过 Jakarta Bean Validation 完成非空、{@code slug} 路由安全字符集和数据库列宽校验。
 * - 【数据流向】
 *   1. 外部 HTTP 请求：JSON 请求体 -&gt; Jackson 3 反序列化为本 {@code record} -&gt;
 *      {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/controller/ResumeController.java} 上的 {@code @Valid} 校验 -&gt;
 *      传入 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}；
 *   2. 同进程直调：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}
 *      经 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java} 传入 {@code CreateProjectCommand} -&gt;
 *      {@code ResumeJpaService#createProject(CreateProjectCommand)} 转为本 {@code record} 复用同一套查重和入库流程；
 *   3. 持久化落地：{@code ResumeJpaService#applyProjectFields} 将本 {@code record} 写入受管 {@code ProjectEntity}（{@code techStack} 列表拼成逗号分隔的 {@code techStackCsv}）
 *      -&gt; {@code ProjectRepository} 保存到表 {@code resume.t_project}（表结构见 {@code spring/svc_resume_jpa/src/main/resources/db/changelog/resume/001-init-resume-schema.yml}）。
 * - 【避坑提醒】
 *   严禁把 JPA 受管实体 {@code ProjectEntity} 直接用作 Controller 入参！否则外部请求体可以恶意注入 {@code id}、{@code version} 或 {@code createdAt}
 *   （批量赋值漏洞），篡改主键或绕过 Hibernate {@code @Version} 乐观锁保护。使用独立 {@code record} 是不可逾越的安全隔离边界。
 * - 【对比学习】
 *   - 使用 Java 25 原生 {@code record} 替代旧版 Lombok {@code @Value}；
 *   - 与对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/dto/UpsertProjectRequest.java}
 *     的所有校验规则与中文报错信息 100% 一致。
 */
public record UpsertProjectRequest(
        // 【参数】项目的 URL 唯一路径标识（例如 `jaxp-monorepo`），供前端拼接详情页路径 `/projects/:slug`，对应列 `resume.t_project.slug`（VARCHAR(80) UNIQUE）
        // 【注解】@NotBlank（来自 Jakarta Bean Validation）：禁止 null、空串或纯空格，校验失败由 `GlobalExceptionHandler` 返回 HTTP 400。
        @NotBlank(message = "项目标识 slug 不能为空")
        // 【注解】@Pattern（来自 Jakarta Bean Validation）：用正则 `^[a-z0-9-]+$` 限制只允许小写英文字母、数字和连字符，
        //   防止空格、斜杠或特殊字符破坏 URL 路由或引发路径穿越；等效于在 Service 中手工调用 `Pattern.matches`，注解可在进入业务层前统一拦截。
        @Pattern(regexp = "^[a-z0-9-]+$", message = "slug 仅支持小写字母、数字与连字符")
        // 【注解】@Size(max = 80)（来自 Jakarta Bean Validation）：限制最多 80 字符，对齐 `t_project.slug VARCHAR(80)`；等效于 Hibernate 专有 `@Length(max = 80)`。
        @Size(max = 80)
        String slug,
        // 【参数】项目主标题；对应 JSON 字段 `title`，写入表列 `resume.t_project.title`（VARCHAR(120) NOT NULL）
        // 【注解】@NotBlank：确保项目主标题非空白。
        // 【注解】@Size(max = 120)：限制最多 120 字符，对齐 `t_project.title VARCHAR(120)`。
        @NotBlank(message = "项目标题不能为空") @Size(max = 120) String title,
        // 【参数】项目副标题，选填项；对应 JSON 字段 `subtitle`，写入表列 `resume.t_project.subtitle`（VARCHAR(180)）
        // 【注解】@Size(max = 180)：非 null 时限制最多 180 字符，对齐 `t_project.subtitle VARCHAR(180)`。
        @Size(max = 180) String subtitle,
        // 【参数】项目技术分类标签（如 "全栈架构"、"AI 工程"）；对应 JSON 字段 `category`，写入表列 `resume.t_project.category`（VARCHAR(60) NOT NULL）
        // 【注解】@NotBlank：确保项目归属明确分类。
        // 【注解】@Size(max = 60)：限制最多 60 字符，对齐 `t_project.category VARCHAR(60)`。
        @NotBlank(message = "分类不能为空") @Size(max = 60) String category,
        // 【参数】项目列表卡片摘要；对应 JSON 字段 `summary`，写入表列 `resume.t_project.summary`（VARCHAR(400) NOT NULL）
        // 【注解】@NotBlank：确保卡片摘要包含有效内容。
        // 【注解】@Size(max = 400)：限制最多 400 字符，对齐 `t_project.summary VARCHAR(400)`。
        @NotBlank(message = "简介不能为空") @Size(max = 400) String summary,
        // 【参数】项目详情页完整正文，选填项；对应 JSON 字段 `content`，写入表列 `resume.t_project.content`（TEXT 列，无固定长度上限）
        String content,
        // 【参数】项目封面图片链接地址，选填项；对应 JSON 字段 `coverUrl`，写入表列 `resume.t_project.cover_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制最多 255 字符，对齐 `t_project.cover_url VARCHAR(255)`。
        @Size(max = 255) String coverUrl,
        // 【参数】技术栈标签字符串数组（例如 `["Java 25", "Spring Data JPA"]`），选填项；
        // 由 `ResumeJpaService#applyProjectFields` 按英文逗号拼接存入 `resume.t_project.tech_stack_csv`（VARCHAR(400)），读取时再拆回列表
        List<String> techStack,
        // 【参数】开源代码仓库地址，选填项；对应 JSON 字段 `repoUrl`，写入表列 `resume.t_project.repo_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制最多 255 字符，对齐 `t_project.repo_url VARCHAR(255)`。
        @Size(max = 255) String repoUrl,
        // 【参数】在线演示站点链接，选填项；对应 JSON 字段 `demoUrl`，写入表列 `resume.t_project.demo_url`（VARCHAR(255)）
        // 【注解】@Size(max = 255)：限制最多 255 字符，对齐 `t_project.demo_url VARCHAR(255)`。
        @Size(max = 255) String demoUrl,
        // 【参数】是否设为精选高亮项目；基本类型 `boolean` 缺省按 `false` 处理，写入 `resume.t_project.highlight` 并参与 `/analytics` 精选数统计
        boolean highlight,
        // 【参数】项目列表展示排序权重（数值越小越靠前）；基本类型 `int` 缺省按 `0` 处理，写入 `resume.t_project.display_order`
        int displayOrder
) {
    // Java record 自动生成全参规范构造器与字段访问器，无需额外方法体
}
