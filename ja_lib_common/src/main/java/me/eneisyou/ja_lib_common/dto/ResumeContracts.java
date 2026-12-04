package me.eneisyou.ja_lib_common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * 【文件定位】全后端跨微服务共享的数据传输对象集合（ja_lib_common/.../dto/ResumeContracts.java）
 * <p>
 * - 所属层级：后端纯 Java 公共库 -> 数据传输对象层（DTO）。
 * - 【作用与原理】
 *   本文件用 Java 25 的 {@code record} 集中定义了整套系统里跨服务、跨前后端传输的全部 10 种业务数据结构
 *   （个人名片、成长履历、单项技能、技能分类统计、简历全局报表、项目作品、首屏简历汇总包、访客留言、项目点赞统计、AI 数字分身回复）。
 *   因为这些类型全部放在公共库里，无论后端服务之间通过 Spring 7 {@code @HttpExchange} 互相调用，
 *   还是 Flutter 前端通过 Dio 请求后端 REST 接口，大家使用的 JSON 字段名和数据类型都能始终保持完全一致。
 * - 【规则级别】[架构取舍] 把同属一套业务域的 10 个轻量 {@code record} 集中放在一个不可实例化的外层工具类中，
 *   可以避免项目里多出 10 个只有十几行的零碎小文件，前后端联调时打开这一个文件就能核对全部字段名。
 * - 【调用链路】
 *   <ul>
 *     <li>后端数据提供方：{@code sp_svc_resume_jpa}（8081）、{@code sp_svc_resume_mybatis}（8181）、
 *         {@code sp_svc_visitor_jpa}（8082）、{@code sp_svc_visitor_mybatis}（8182）、
 *         {@code sp_svc_twin_r4j}（8083）、{@code sp_svc_twin_vt}（8183）；</li>
 *     <li>后端数据消费方：{@code sp_svc_twin_r4j} / {@code sp_svc_twin_vt}（通过 {@code ResumeHttpClient} 拉取简历上下文）、
 *         {@code sp_svc_admin_vendor} / {@code sp_svc_admin_vanilla}（通过 {@code ResumeAdminClient} 与 {@code VisitorAdminClient} 管理数据）；</li>
 *     <li>前端对应模型：{@code da_pkg_common/lib/src/model/resume_models.dart} 中的 Freezed 3 数据类，JSON 字段结构与本文件一一对应。</li>
 *   </ul>
 * - 【对比学习】Java 25 原生语法已经直接替代了以下 3 个旧版 Lombok 常用注解（本文件全部采用 Java 25 写法）：
 *   <ul>
 *     <li><b>Java 25 {@code record} 替代旧版 Lombok {@code @Value}</b>：
 *         以前想写一个“创建后字段就不能修改”的纯数据对象，常要在普通类上贴 {@code @Value} 让 Lombok 在编译期生成
 *         {@code private final} 字段、全参构造器、getter 以及 {@code equals/hashCode/toString}；
 *         现在直接写 {@code public record ProfileDto(Long id, String fullName, ...)}，Java 编译器原生自带全部能力，
 *         不依赖第三方注解处理器，也不会再碰到 IDE 插件版本不兼容的问题。</li>
 *     <li><b>Java 原生 {@code final var} / {@code var} 替代旧版 Lombok {@code val}</b>：
 *         以前写 {@code val list = List.of("a", "b");} 是靠 Lombok 在编译期改写成 {@code final List<String>}；
 *         现在直接用 JDK 原生语法 {@code final var list = List.of("a", "b");}，无需引入额外注解。</li>
 *     <li><b>Java 原生 {@code try-with-resources} 替代旧版 Lombok {@code @Cleanup}</b>：
 *         以前写 {@code @Cleanup InputStream in = ...} 是为了省去手写 {@code finally { in.close(); }}；
 *         现在直接写 {@code try (var in = openStream()) { ... }}，离开代码块自动安全关闭资源且不会掩盖主异常。</li>
 *   </ul>
 */
public final class ResumeContracts {

    // 【作用与原理】将默认构造器设为私有，防止其他代码误写 `new ResumeContracts()` 创建无意义的空工具类实例。
    // 【规则级别】[工程规范] 只用来装静态方法或嵌套类型的工具容器类都应私有化构造器。
    private ResumeContracts() {
    }

    // =========================================================================
    // 【分区】一、个人名片与成长履历数据模型（对应表 t_profile 与 t_experience）
    // =========================================================================

    /**
     * 【作用与原理】个人名片与 3D 形象模型地址（对应表 {@code t_profile} 及前端 {@code ProfileDto}）。
     * 【数据流向】数据库 {@code t_profile} → {@code sp_svc_resume_*} 控制器返回 JSON → 前端 {@code FlspApiClient} 解析 →
     * 展示在首屏名片区，其中 {@code avatar_model_url} 预留给左侧 3D 舞台加载远程 {@code .glb} 模型。
     */
    public record ProfileDto(
            // 数据库自增主键编号
            Long id,
            // 【注解】@JsonProperty("full_name")（Jackson 序列化注解）：把 Java 驼峰字段 `fullName` 与对外 JSON 中的
            //   蛇形键名 `"full_name"` 明确对应起来。
            // 【作用与原理】Jackson 3 会读取 Java record 主构造器参数上的 `@JsonProperty`，序列化时输出 `"full_name"`，
            //   反序列化时也能准确识别 `"full_name"`，不需要依赖容易引发全局副作用的全局命名策略。
            // 【规则级别】[工程规范] 与前端 Dart `da_pkg_common/.../resume_models.dart` 里的 `@JsonKey(name: 'full_name')` 一一对应。
            @JsonProperty("full_name") String fullName,
            // 个人一句话职业定位标题
            String headline,
            // 个人详细简介文本
            String bio,
            // 所在城市或办公方式（例如 "Tokyo / Remote"）
            String location,
            // 公开联系邮箱
            String email,
            // 【注解】@JsonProperty("github_url")（Jackson 序列化注解）：把驼峰字段 `githubUrl` 对应为 JSON 键 `"github_url"`。
            @JsonProperty("github_url") String githubUrl,
            // 【注解】@JsonProperty("avatar_model_url")（Jackson 序列化注解）：把驼峰字段 `avatarModelUrl` 对应为 JSON 键 `"avatar_model_url"`。
            @JsonProperty("avatar_model_url") String avatarModelUrl,
            // 【注解】@JsonProperty("open_to_work")（Jackson 序列化注解）：把布尔字段 `openToWork` 对应为 JSON 键 `"open_to_work"`（控制求职开放徽章）。
            @JsonProperty("open_to_work") boolean openToWork
    ) {
    }

    /**
     * 【作用与原理】单条成长履历节点（对应表 {@code t_experience} 及前端 Stage 2 履历时间线）。
     * 【数据流向】数据库中用竖线 {@code |} 拼接的亮点文本会在后端 Service 层拆分为 {@code List<String> highlights}；
     * 前端渲染时间线时，每当滚动激活某段经历，就会把该条目的 {@code camera_preset} 交给左侧 3D 舞台切换镜头角度。
     */
    public record ExperienceDto(
            Long id,
            // 时间区间（例如 "2024 - 至今"）
            String period,
            // 院校、公司或团队名称
            String organization,
            // 担任角色或专业方向
            String role,
            // 前端界面用于匹配图标的名称代号
            String icon,
            // 核心亮点条目列表（由后端服务层从数据库 `|` 分隔字符串拆成集合）
            List<String> highlights,
            // 【注解】@JsonProperty("camera_preset")（Jackson 序列化注解）：把驼峰字段 `cameraPreset` 对应为 JSON 键 `"camera_preset"`。
            @JsonProperty("camera_preset") String cameraPreset,
            // 【注解】@JsonProperty("display_order")（Jackson 序列化注解）：把排序字段 `displayOrder` 对应为 JSON 键 `"display_order"`。
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    // =========================================================================
    // 【分区】二、技能矩阵与聚合统计报表数据模型（对应表 t_skill）
    // =========================================================================

    /**
     * 【作用与原理】单项技术技能模型（对应表 {@code t_skill} 及前端 Stage 4「02 技术栈与架构」专栏）。
     * 【对比学习】这组数据在 {@code sp_svc_resume_jpa}（8081）里由 Spring Data JPA 读写，
     * 在 {@code sp_svc_resume_mybatis}（8181）里由 MyBatis 4 手写 SQL 读写，两者对外返回的 {@code SkillDto} JSON 完全一致。
     */
    public record SkillDto(
            Long id,
            // 技能所属领域分组（例如 "Java / Spring"、"Flutter / Dart"）
            String category,
            // 技能具体名称
            String name,
            // 熟练度分数（0 到 100 之间）
            int proficiency,
            // 技能使用经验简述
            String summary,
            // 【注解】@JsonProperty("display_order")（Jackson 序列化注解）：把排序字段 `displayOrder` 对应为 JSON 键 `"display_order"`。
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    /**
     * 【作用与原理】按技能分类分组汇总后的单条统计数据。
     * 【调用链路】在 {@code sp_svc_resume_jpa} 里由 JPQL {@code GROUP BY} 查询产出，在 {@code sp_svc_resume_mybatis} 里
     * 由原生 SQL {@code GROUP BY} 产出，随后装进 {@link ResumeAnalyticsDto} 返回给前端与管理后台看板。
     */
    public record SkillCategoryStatDto(
            // 分组维度：技能分类名称
            String category,
            // 【注解】@JsonProperty("skill_count")（Jackson 序列化注解）：把分类下的技能条数 `skillCount` 对应为 JSON 键 `"skill_count"`。
            @JsonProperty("skill_count") long skillCount,
            // 【注解】@JsonProperty("avg_proficiency")（Jackson 序列化注解）：把平均熟练度 `avgProficiency` 对应为 JSON 键 `"avg_proficiency"`。
            @JsonProperty("avg_proficiency") double avgProficiency,
            // 【注解】@JsonProperty("max_proficiency")（Jackson 序列化注解）：把最高熟练度 `maxProficiency` 对应为 JSON 键 `"max_proficiency"`。
            @JsonProperty("max_proficiency") int maxProficiency
    ) {
    }

    /**
     * 【作用与原理】简历技能与项目全局统计报表（由 {@code GET /api/v1/resume/analytics} 接口返回）。
     * 【数据流向】后端简历服务聚合统计表数据 → 返回 JSON → 前端 {@code ResumeRepository} 与主简历包并发拉取后，
     * 交给前端 {@code SkillsSectionView} 展示顶部汇总指标卡片。
     */
    public record ResumeAnalyticsDto(
            // 【注解】@JsonProperty("total_skills")（Jackson 序列化注解）：把技能总数 `totalSkills` 对应为 JSON 键 `"total_skills"`。
            @JsonProperty("total_skills") long totalSkills,
            // 【注解】@JsonProperty("total_projects")（Jackson 序列化注解）：把项目总数 `totalProjects` 对应为 JSON 键 `"total_projects"`。
            @JsonProperty("total_projects") long totalProjects,
            // 【注解】@JsonProperty("highlighted_projects")（Jackson 序列化注解）：把精选置顶项目数 `highlightedProjects` 对应为 JSON 键 `"highlighted_projects"`。
            @JsonProperty("highlighted_projects") long highlightedProjects,
            // 【注解】@JsonProperty("category_stats")（Jackson 序列化注解）：把按分类汇总的统计列表 `categoryStats` 对应为 JSON 键 `"category_stats"`。
            @JsonProperty("category_stats") List<SkillCategoryStatDto> categoryStats
    ) {
    }

    // =========================================================================
    // 【分区】三、精选项目作品与首屏全量汇总包数据模型（对应表 t_project）
    // =========================================================================

    /**
     * 【作用与原理】单个精选项目作品模型（对应表 {@code t_project} 及前端项目卡片与详情页 {@code /projects/:slug}）。
     * 【数据流向】数据库中用逗号分隔的技术栈字符串在后端服务层拆分为 {@code List<String> techStack}，
     * 前端点击卡片后凭 {@code slug} 在右侧面板内打开对应项目详情，而不会重绘左侧 3D 舞台。
     */
    public record ProjectDto(
            Long id,
            // 用于浏览器网址路径的唯一英文短标识（如 "flsp-3d-resume"），对应前端路由 `/projects/:slug`
            String slug,
            // 项目主标题
            String title,
            // 项目副标题
            String subtitle,
            // 项目所属领域分类
            String category,
            // 卡片列表页展示的简短摘要
            String summary,
            // 项目详情页展示的完整长文本说明
            String content,
            // 【注解】@JsonProperty("cover_url")（Jackson 序列化注解）：把封面图网址 `coverUrl` 对应为 JSON 键 `"cover_url"`。
            @JsonProperty("cover_url") String coverUrl,
            // 【注解】@JsonProperty("tech_stack")（Jackson 序列化注解）：把技术栈标签列表 `techStack` 对应为 JSON 键 `"tech_stack"`。
            @JsonProperty("tech_stack") List<String> techStack,
            // 【注解】@JsonProperty("repo_url")（Jackson 序列化注解）：把源码仓库链接 `repoUrl` 对应为 JSON 键 `"repo_url"`。
            @JsonProperty("repo_url") String repoUrl,
            // 【注解】@JsonProperty("demo_url")（Jackson 序列化注解）：把在线演示链接 `demoUrl` 对应为 JSON 键 `"demo_url"`。
            @JsonProperty("demo_url") String demoUrl,
            // 是否作为精选项目高亮置顶展示
            boolean highlight,
            // 【注解】@JsonProperty("display_order")（Jackson 序列化注解）：把展示排序权重 `displayOrder` 对应为 JSON 键 `"display_order"`。
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    /**
     * 【作用与原理】首屏简历全量汇总包：把个人名片、成长履历、技能矩阵、项目作品一次性打包返回，
     * 避免前端打开首页时连续发起 4 次串行 HTTP 请求拖慢首屏加载。
     * 【调用链路】由 {@code sp_svc_resume_jpa} / {@code sp_svc_resume_mybatis} 的 {@code ResumeCacheManager}
     * 写入 Redis 缓存（键 {@code resumeBundle::default}），再经 {@code ResumeRepository} 与前端 UseCase 驱动整站展示。
     */
    public record ResumeBundleDto(
            ProfileDto profile,
            List<ExperienceDto> experiences,
            List<SkillDto> skills,
            List<ProjectDto> projects
    ) {
    }

    // =========================================================================
    // 【分区】四、访客互动与 AI 数字分身跨服务数据模型
    // =========================================================================

    /**
     * 【作用与原理】访客公开留言或面试邀约记录（对应表 {@code t_visitor_message} 及前端 Stage 4「03 访客互动」专栏）。
     * 【调用链路】由 {@code sp_svc_visitor_jpa}（8082）/ {@code sp_svc_visitor_mybatis}（8182）保存并对外提供查询，
     * 管理员可在 {@code sp_svc_admin_vendor}（8084）/ {@code sp_svc_admin_vanilla}（8184）中审核并切换 {@code approved} 状态。
     */
    public record VisitorMessageDto(
            Long id,
            // 【注解】@JsonProperty("visitor_name")（Jackson 序列化注解）：把访客称呼 `visitorName` 对应为 JSON 键 `"visitor_name"`。
            @JsonProperty("visitor_name") String visitorName,
            String company,
            String role,
            String contact,
            // 【注解】@JsonProperty("message_type")（Jackson 序列化注解）：把留言类型（如 `GUESTBOOK` 或 `INTERVIEW_INVITE`）对应为 JSON 键 `"message_type"`。
            @JsonProperty("message_type") String messageType,
            String content,
            // 审核通过标志：只有值为 true 的留言才会在公开留言墙上展示
            boolean approved,
            // 【注解】@JsonProperty("created_at")（Jackson 序列化注解）：把留言创建时间 `createdAt` 对应为 JSON 键 `"created_at"`。
            @JsonProperty("created_at") Instant createdAt
    ) {
    }

    /**
     * 【作用与原理】单个项目的点赞数与浏览量统计（对应表 {@code t_project_stats}）。
     * 【调用链路】由访客服务负责原子递增与查询，前端通过 {@code ToggleProjectLikeUseCase} 先在本地加 1 再调后端同步真实计数。
     */
    public record ProjectLikeStatsDto(
            // 【注解】@JsonProperty("project_slug")（Jackson 序列化注解）：把项目唯一短标识 `projectSlug` 对应为 JSON 键 `"project_slug"`。
            @JsonProperty("project_slug") String projectSlug,
            // 【注解】@JsonProperty("like_count")（Jackson 序列化注解）：把累计点赞数 `likeCount` 对应为 JSON 键 `"like_count"`。
            @JsonProperty("like_count") long likeCount,
            // 【注解】@JsonProperty("view_count")（Jackson 序列化注解）：把累计浏览量 `viewCount` 对应为 JSON 键 `"view_count"`。
            @JsonProperty("view_count") long viewCount
    ) {
    }

    /**
     * 【作用与原理】AI 数字分身单轮问答回复结果（对应接口 {@code POST /api/v1/twin/chat} 与前端 Stage 4「04 AI 数字分身」）。
     * 【数据流向】由 {@code sp_svc_twin_r4j}（8083）或 {@code sp_svc_twin_vt}（8183）生成返回：
     * {@code tools_used} 记录本次问答调用了哪些 Spring AI {@code @Tool} 工具函数；
     * {@code degraded} 为 {@code true} 时表示下游简历服务不可用，当前回答来自熔断降级兜底逻辑。
     */
    public record TwinChatResponseDto(
            // AI 数字分身生成的中文回复正文
            String answer,
            // 【注解】@JsonProperty("tools_used")（Jackson 序列化注解）：把本次用到的工具名称列表 `toolsUsed` 对应为 JSON 键 `"tools_used"`。
            @JsonProperty("tools_used") List<String> toolsUsed,
            // 【注解】@JsonProperty("degraded")（Jackson 序列化注解）：明确固定 JSON 键名为 `"degraded"`，标记本次回复是否触发了降级保护。
            @JsonProperty("degraded") boolean degraded
    ) {
    }
}
