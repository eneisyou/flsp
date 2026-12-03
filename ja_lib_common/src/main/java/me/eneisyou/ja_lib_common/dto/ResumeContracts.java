package me.eneisyou.ja_lib_common.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;

/**
 * 【L1 文件定位】全栈跨服务共享的不可变 DTO 契约中心（Java 25 Record 命名空间）
 * <p>
 * - 职责：集中定义简历、经历、技能、作品、统计、访客留言、点赞计数及 AI 数字分身回复的标准化 JSON 契约。
 *   任何微服务间通过 Spring 7 {@code @HttpExchange} 通信、以及 Flutter Web 通过 Dio 调后端接口，都严格遵守此契约。
 * - 上下游引用：
 *   <ul>
 *     <li>后端生产方：{@code sp_svc_resume}、{@code sp_svc_visitor}、{@code sp_svc_twin}；</li>
 *     <li>后端消费方：{@code sp_svc_twin}（{@code ResumeHttpClient}）、{@code sp_svc_admin}（{@code ResumeAdminClient} / {@code VisitorAdminClient}）；</li>
 *     <li>前端 1:1 镜像：{@code da_pkg_common/lib/src/model/resume_models.dart}（Freezed 3 不可变数据类）。</li>
 *   </ul>
 * - 为什么使用「顶层 final 工具类 + 嵌套 public record」？
 *   【原理】把同属简历展示域的 10 个紧凑 Record 收拢在一个契约命名空间下，既避免 10 个几行小文件爆炸，
 *   又方便前后端联调时在一个文件里核对所有 JSON 字段名（蛇形 {@code snake_case}）。
 *   【性质】[本项目架构取舍]
 * - 【Java 25 替代旧版 Lombok 注解对照（大白话速查）】
 *   <ul>
 *     <li><b>Java 25 {@code record} 替代旧版 Lombok {@code @Value}</b>：
 *         以前想写一个“创建后字段就不能再改”的数据对象，常要在普通类上贴 {@code @Value} 让 Lombok 在编译时帮忙生成
 *         {@code private final} 字段、全参构造器、读取方法以及 {@code equals/hashCode/toString}；
 *         现在直接写 {@code public record ProfileDto(Long id, String fullName, ...)}，Java 编译器原生就全部自带，
 *         不依赖任何第三方注解处理器，也不再出现 IDE 插件版本不兼容的问题。</li>
 *     <li><b>Java 原生 {@code var} / {@code final var} 替代旧版 Lombok {@code val}</b>：
 *         以前写 {@code val list = List.of("a", "b");} 是靠 Lombok 把 {@code val} 偷偷改写成 {@code final List<String>}；
 *         现在直接用 JDK 原生语法 {@code final var list = List.of("a", "b");}（或可变局部变量 {@code var}），
 *         效果完全等价且不需要引入额外的 Lombok 导入语句。</li>
 *     <li><b>Java 原生 {@code try-with-resources} 替代旧版 Lombok {@code @Cleanup}</b>：
 *         以前在流或数据库连接前写 {@code @Cleanup InputStream in = ...} 是为了省去手写 {@code finally { in.close(); }}；
 *         现在直接写 {@code try (var in = openStream()) { ... }}，只要离开大括号，JVM 就会自动把资源安全关掉，
 *         遇到异常也不会吞掉主异常，比 {@code @Cleanup} 更直观、更标准。</li>
 *   </ul>
 */
public final class ResumeContracts {

    // 【作用】私有化构造器，禁止外部实例化纯命名空间容器类。
    // 【性质】[Java 规范]
    private ResumeContracts() {
    }

    // =========================================================================
    // 【L2 分区一：个人名片与履历时间线契约（JPA 读/写链路对外投影）】
    // =========================================================================

    /**
     * 【作用】个人名片与 3D 形象资产地址（对应表 {@code resume.profile} 与前端 {@code ProfileDto}）。
     * 【联动】{@code avatar_model_url} 告知前端 {@code AvatarStage} 加载哪个 3D `.glb` 模型。
     */
    public record ProfileDto(
            // 数据库自增主键
            Long id,
            // 【注解】@JsonProperty：这是 Jackson 提供的 JSON 字段改名注解，用来告诉序列化引擎把 Java 里驼峰命名的 `fullName` 字段和对外传输 JSON 里的蛇形键名 `"full_name"` 一一对应起来。
            // 【原理】Jackson 3 读取 Record 规范构造器参数上的 @JsonProperty 元数据，在编解码 JSON 时绕开字段名差异，无需额外配置全局 NamingStrategy。
            // 【性质】[跨端契约规范] 与前端 Dart Freezed `@JsonKey(name: 'full_name')` 严格 1:1 对齐，保证多语言传输协议统一蛇形风格。
            @JsonProperty("full_name") String fullName,
            // 个人一句话职业定位标题
            String headline,
            // 个人详细简介文本
            String bio,
            // 所在城市/办公方式（如 "Tokyo / Remote"）
            String location,
            // 公开联系邮箱
            String email,
            // 【注解】@JsonProperty：将驼峰字段 githubUrl 映射为跨端统一的蛇形 JSON 键 github_url
            @JsonProperty("github_url") String githubUrl,
            // 【注解】@JsonProperty：将驼峰字段 avatarModelUrl 映射为蛇形 JSON 键 avatar_model_url，供前端 3D 舞台加载 .glb 模型
            @JsonProperty("avatar_model_url") String avatarModelUrl,
            // 【注解】@JsonProperty：将布尔字段 openToWork 映射为蛇形 JSON 键 open_to_work（求职开放状态徽章）
            @JsonProperty("open_to_work") boolean openToWork
    ) {
    }

    /**
     * 【作用】履历时间线节点（对应表 {@code resume.experience} 与前端 Stage 2 {@code ResumeTimelineOverlay}）。
     * 【联动】{@code camera_preset}（如 {@code closeup_left} / {@code closeup_right}）驱动 Stage 2 滚动时 3D 镜头自动切换机位。
     */
    public record ExperienceDto(
            Long id,
            // 时间区间（如 "2024 - 至今"）
            String period,
            // 院校或公司/团队名称
            String organization,
            // 担任角色或专业方向
            String role,
            // 前端 Material 图标名称标识
            String icon,
            // 核心亮点条目列表（由后端 Service 从数据库 `|` 分隔文本拆分还原）
            List<String> highlights,
            // 【注解】@JsonProperty：将驼峰字段 cameraPreset 映射为蛇形 JSON 键 camera_preset，联动前端 3D 镜头预设机位
            @JsonProperty("camera_preset") String cameraPreset,
            // 【注解】@JsonProperty：将排序字段 displayOrder 映射为蛇形 JSON 键 display_order
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    // =========================================================================
    // 【L2 分区二：技能矩阵与聚合分析契约（MyBatis 4.0.1 独立 CRUD + 报表投影）】
    // =========================================================================

    /**
     * 【作用】技能矩阵条目（对应表 {@code resume.skill} 与前端 Stage 4「02 技能矩阵」专栏）。
     * 【教学对照】在 {@code sp_svc_resume} 中，本实体对应的整条 CRUD 链路完全由 **MyBatis 4** 独立实现，
     * 与 {@link ProjectDto} 的 **Spring Data JPA** 全套 CRUD 形成直接对照！
     */
    public record SkillDto(
            Long id,
            // 技能领域分组（如 "Java / Spring"）
            String category,
            // 技能名称
            String name,
            // 熟练度百分比（0~100）
            int proficiency,
            // 技能要点简介
            String summary,
            // 【注解】@JsonProperty：将排序字段 displayOrder 映射为蛇形 JSON 键 display_order
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    /**
     * 【作用】按技能分类聚合的统计项（由 {@code sp_svc_resume} 中 MyBatis {@code SkillMapper} 的 GROUP BY 聚合 SQL 直接映射产出）。
     * 【联动】嵌套在 {@link ResumeAnalyticsDto} 中返回给前端与管理后台看板。
     */
    public record SkillCategoryStatDto(
            // 分组维度：技能分类名
            String category,
            // 【注解】@JsonProperty：将分组计数 skillCount 映射为蛇形 JSON 键 skill_count
            @JsonProperty("skill_count") long skillCount,
            // 【注解】@JsonProperty：将平均熟练度 avgProficiency 映射为蛇形 JSON 键 avg_proficiency
            @JsonProperty("avg_proficiency") double avgProficiency,
            // 【注解】@JsonProperty：将最高熟练度 maxProficiency 映射为蛇形 JSON 键 max_proficiency
            @JsonProperty("max_proficiency") int maxProficiency
    ) {
    }

    /**
     * 【作用】简历技能与项目全局分析聚合 DTO（由 {@code GET /api/v1/resume/analytics} 返回）。
     * 【联动】对应前端 {@code da_pkg_common} 中的 {@code ResumeAnalyticsDto}，展示 MyBatis 聚合统计与 JPA 计数的协同成果。
     */
    public record ResumeAnalyticsDto(
            // 【注解】@JsonProperty：将技能总数 totalSkills 映射为蛇形 JSON 键 total_skills
            @JsonProperty("total_skills") long totalSkills,
            // 【注解】@JsonProperty：将项目总数 totalProjects 映射为蛇形 JSON 键 total_projects
            @JsonProperty("total_projects") long totalProjects,
            // 【注解】@JsonProperty：将精选置顶项目数 highlightedProjects 映射为蛇形 JSON 键 highlighted_projects
            @JsonProperty("highlighted_projects") long highlightedProjects,
            // 【注解】@JsonProperty：将分类统计明细列表 categoryStats 映射为蛇形 JSON 键 category_stats
            @JsonProperty("category_stats") List<SkillCategoryStatDto> categoryStats
    ) {
    }

    // =========================================================================
    // 【L2 分区三：精选项目作品与首屏全量聚合包契约】
    // =========================================================================

    /**
     * 【作用】精选项目作品（对应表 {@code resume.project} 与前端 Stage 4「01 项目作品集」+ 局域路由 {@code /projects/:slug}）。
     * 【教学对照】在 {@code sp_svc_resume} 中，本实体对应的完整 CRUD 链路由 **Spring Data JPA** 独立实现。
     */
    public record ProjectDto(
            Long id,
            // URL 友好唯一标识（kebab-case），供前端局域路由 /projects/:slug 定位详情
            String slug,
            // 项目主标题
            String title,
            // 项目副标题
            String subtitle,
            // 项目所属分类
            String category,
            // 卡片列表页展示的精简摘要
            String summary,
            // 项目详情页完整长文本正文
            String content,
            // 【注解】@JsonProperty：将封面图地址 coverUrl 映射为蛇形 JSON 键 cover_url
            @JsonProperty("cover_url") String coverUrl,
            // 【注解】@JsonProperty：将技术栈标签列表 techStack 映射为蛇形 JSON 键 tech_stack
            @JsonProperty("tech_stack") List<String> techStack,
            // 【注解】@JsonProperty：将源码仓库链接 repoUrl 映射为蛇形 JSON 键 repo_url
            @JsonProperty("repo_url") String repoUrl,
            // 【注解】@JsonProperty：将在线演示地址 demoUrl 映射为蛇形 JSON 键 demo_url
            @JsonProperty("demo_url") String demoUrl,
            // 是否为精选高亮展示项目
            boolean highlight,
            // 【注解】@JsonProperty：将展示排序权重 displayOrder 映射为蛇形 JSON 键 display_order
            @JsonProperty("display_order") int displayOrder
    ) {
    }

    /**
     * 【作用】首屏简历全量聚合包（一次 HTTP 请求打包个人档案 + 履历 + 技能 + 项目，彻底消除前端瀑布流多次请求）。
     * 【联动】由 {@code sp_svc_resume/.../ResumeCacheManager} 声明式缓存到 Redis（键 {@code resumeBundle::default}），
     * 并由前端 {@code ResumeBloc} 一次性加载驱动整站 4 个叙事阶段。
     */
    public record ResumeBundleDto(
            ProfileDto profile,
            List<ExperienceDto> experiences,
            List<SkillDto> skills,
            List<ProjectDto> projects
    ) {
    }

    // =========================================================================
    // 【L2 分区四：访客互动与 AI 数字分身跨服务契约】
    // =========================================================================

    /**
     * 【作用】访客留言 / 面试邀约记录（对应表 {@code visitor.visitor_message} 与前端 Stage 4「03 访客互动」专栏）。
     * 【联动】由 {@code sp_svc_visitor} 写入，同时可被 {@code sp_svc_admin} 后台审核切换 {@code approved} 状态。
     */
    public record VisitorMessageDto(
            Long id,
            // 【注解】@JsonProperty：将访客称呼 visitorName 映射为蛇形 JSON 键 visitor_name
            @JsonProperty("visitor_name") String visitorName,
            String company,
            String role,
            String contact,
            // 【注解】@JsonProperty：将留言类型（如 MESSAGE / INTERVIEW）messageType 映射为蛇形 JSON 键 message_type
            @JsonProperty("message_type") String messageType,
            String content,
            // 审核通过状态（仅 true 的留言对外公开展示）
            boolean approved,
            // 【注解】@JsonProperty：将创建时间戳 createdAt 映射为蛇形 JSON 键 created_at
            @JsonProperty("created_at") Instant createdAt
    ) {
    }

    /**
     * 【作用】项目点赞与浏览实时统计（对应表 {@code visitor.project_stats}）。
     */
    public record ProjectLikeStatsDto(
            // 【注解】@JsonProperty：将项目标识 projectSlug 映射为蛇形 JSON 键 project_slug
            @JsonProperty("project_slug") String projectSlug,
            // 【注解】@JsonProperty：将累计点赞数 likeCount 映射为蛇形 JSON 键 like_count
            @JsonProperty("like_count") long likeCount,
            // 【注解】@JsonProperty：将累计浏览量 viewCount 映射为蛇形 JSON 键 view_count
            @JsonProperty("view_count") long viewCount
    ) {
    }

    /**
     * 【作用】AI 数字分身回复契约（对应 {@code POST /api/v1/twin/chat} 与前端 Stage 4「04 AI 数字分身」）。
     * 【联动】
     * - {@code tools_used} 记录本次问答触发了哪些工具（如 Spring AI 2.0 {@code @Tool} 或内置知识检索）；
     * - {@code degraded} 标识是否因下游宕机触发了 Resilience4j 断路器降级。
     */
    public record TwinChatResponseDto(
            // AI 数字分身生成的回复正文
            String answer,
            // 【注解】@JsonProperty：将本次调用的工具名列表 toolsUsed 映射为蛇形 JSON 键 tools_used
            @JsonProperty("tools_used") List<String> toolsUsed,
            // 【注解】@JsonProperty：显式固定 JSON 键名为 degraded，标记是否处于断路器熔断降级回复状态
            @JsonProperty("degraded") boolean degraded
    ) {
    }
}
