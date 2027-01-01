package me.eneisyou.jaxp.lib_common.dto;

// 导入 Jackson 字段名映射注解：版本由根 pom.xml 继承的 spring-boot-starter-parent:4.2.0 统一托管（由 spring/lib_common/pom.xml 引入）
import com.fasterxml.jackson.annotation.JsonProperty;

// 导入 JDK 序列化标记接口：支撑 Spring Cache Redis 默认序列化器把 ResumeBundleDto 及其嵌套记录写入云托管 Redis
import java.io.Serializable;
// 导入 UTC 时间戳类型，用于表示留言创建时间
import java.time.Instant;
// 导入集合接口，用于表示履历亮点、技术栈、列表和工具名称集合
import java.util.List;

/**
 * 【文件定位】全后端跨业务模块与前后端共享的数据传输对象集合（spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
 *
 * - 所属层级：后端纯 Java 公共契约库 -&gt; 数据传输对象层（DTO）。
 * - 【作用与原理】
 *   使用 Java 25 的 {@code record} 集中定义整个系统跨模块直调和前后端 REST 通信共用的全部 10 种业务数据结构
 *   （个人名片、成长履历、单项技能、技能分类统计、简历全局报表、项目作品、首屏简历汇总包、访客留言、项目点赞统计、AI 数字分身回复）。
 *   全部沉淀在最底层纯 Java 库 {@code lib_common} 后，MyBatis/JPA 双路线后端与 React Web 前端的 JSON 字段名称与类型严格一致。
 * - 【多对多关联文件】
 *   - 后端数据生产方：
 *     - spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java
 *     - spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java
 *     - spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java
 *     - spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java
 *     - spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/service/TwinChatService.java
 *     - spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/service/TwinChatService.java
 *   - 后端跨模块消费方：
 *     - spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java 与 VisitorModuleApi.java
 *     - svc_admin_{vendor,vanilla}/.../service/AdminGatewayService.java
 *     - svc_twin_{vt,r4j}/.../service/TwinKnowledgeService.java 与 TwinResumeAiTools.java
 *   - 前端 1:1 映射模型：react/lib_common/src/data/model/resumeModels.js（JSDoc {@code @typedef} 契约与本文件 {@code @JsonProperty} 逐字段配对）
 * - 【语法与注解等效对比】
 *   1. <b>Java 25 `record` vs 旧版 Lombok `@Value`</b>：
 *      {@code record} 由 javac 原生生成 {@code private final} 字段、全参构造器、无 {@code get} 前缀读取方法与 {@code equals}/{@code hashCode}/{@code toString}，
 *      在不可变值对象语义上与普通类贴 Lombok {@code @Value} 等效，但无需注解处理器且原生兼容 Jackson 3 和 GraalVM AOT；
 *   2. <b>`@JsonProperty("snake_case")` vs 全局 `PropertyNamingStrategies.SNAKE_CASE`</b>：
 *      两者都能把驼峰 Java 字段输出为蛇形 JSON 键；显式逐字段贴 {@code @JsonProperty} 只作用于当前字段，不会意外修改 Actuator、
 *      Spring Session 或第三方库的全局序列化键名，因此本项目选择逐字段显式声明。
 * - 【规则级别】《架构取舍》 将 10 个轻量 {@code record} 收纳在同一不可实例化容器类中，前后端联调时查一个文件即可核对全站字段契约。
 */
public final class ResumeContracts {

    // 作用：私有化无参构造器，阻止外部代码通过 new ResumeContracts() 创建无意义的空容器实例。
    // 【规则级别】《工程规范》 纯静态命名空间容器类都应私有化构造器并加 final 禁止继承。
    private ResumeContracts() {
    }

    // =========================================================================
    // 【分区】一、个人名片与成长履历数据模型（对应数据库表 resume.t_profile 与 resume.t_experience）
    // =========================================================================

    /**
     * 【作用与原理】个人名片与 3D 形象模型地址模型（对应 {@code resume.t_profile} 及前端 {@code ProfileDto}）。
     * 【数据流向】数据库 {@code resume.t_profile} -&gt; {@code svc_resume_*} 转换并返回 JSON -&gt; 前端 {@code react/lib_common/src/data/client/jaxpApiClient.js}
     * 反序列化为 {@code ProfileDto} -&gt; 展示于首页首屏名片区。
     */
    public record ProfileDto(
            // 数据库自增主键 ID（与 JSON 键名 "id" 同名，无需额外 @JsonProperty）
            Long id,
            // 【注解】@JsonProperty("full_name")（Jackson 序列化/反序列化字段映射注解）：
            //   - 效果：转 JSON 时输出键名 "full_name"，读 JSON 时按 "full_name" 绑定到参数 fullName；
            //   - 等效写法：若配置全局 SNAKE_CASE 策略也可得到相同键名，但显式注解局部可控且与前端 @JsonKey(name: 'full_name') 逐一对应。
            @JsonProperty("full_name") String fullName,
            // 一句话职业定位标题（JSON 键名 "headline"）
            String headline,
            // 个人详细简介正文（JSON 键名 "bio"）
            String bio,
            // 所在城市或办公方式，如 "Tokyo / Remote"（JSON 键名 "location"）
            String location,
            // 公开联系邮箱（JSON 键名 "email"）
            String email,
            // 【注解】@JsonProperty("github_url")：把驼峰字段 githubUrl 映射为蛇形 JSON 键 "github_url"（对应前端 @JsonKey(name: 'github_url')）。
            @JsonProperty("github_url") String githubUrl,
            // 【注解】@JsonProperty("avatar_model_url")：把 3D 模型地址 avatarModelUrl 映射为 JSON 键 "avatar_model_url"。
            @JsonProperty("avatar_model_url") String avatarModelUrl,
            // 【注解】@JsonProperty("open_to_work")：把布尔标志 openToWork 映射为 JSON 键 "open_to_work"（控制前端求职状态徽章显示）。
            @JsonProperty("open_to_work") boolean openToWork
    ) implements Serializable {
        // 显式固定序列化版本号，兼容 Spring Cache Redis 写入与反序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】单条成长履历节点模型（对应 {@code resume.t_experience} 及前端 Stage 2 纵向时间线）。
     * 【数据流向】数据库中用竖线 {@code |} 拼接的亮点文本在后端 Service 层拆分为 {@code List<String> highlights}；
     * 前端滚动到某段经历时，读取 {@code camera_preset} 驱动 {@code react/lib_ui/src/stage/AvatarStage.jsx} 切换镜头预设。
     */
    public record ExperienceDto(
            // 数据库自增主键 ID
            Long id,
            // 经历时间区间文本（例如 "2024 - 至今"）
            String period,
            // 学校、公司或团队名称
            String organization,
            // 职位或专业方向名称
            String role,
            // 前端匹配图标所用的标识代号
            String icon,
            // 关键成果亮点列表（由 Service 层把数据库竖线分隔字符串拆分而成）
            List<String> highlights,
            // 【注解】@JsonProperty("camera_preset")：把 3D 镜头预设名 cameraPreset 映射为 JSON 键 "camera_preset"。
            @JsonProperty("camera_preset") String cameraPreset,
            // 【注解】@JsonProperty("display_order")：把展示顺序权重 displayOrder 映射为 JSON 键 "display_order"。
            @JsonProperty("display_order") int displayOrder
    ) implements Serializable {
        // 显式固定序列化版本号，兼容 Spring Cache Redis 写入与反序列化
        private static final long serialVersionUID = 1L;
    }

    // =========================================================================
    // 【分区】二、技能矩阵与分组聚合报表数据模型（对应数据库表 resume.t_skill）
    // =========================================================================

    /**
     * 【作用与原理】单项技术技能模型（对应 {@code resume.t_skill} 及前端 Stage 4「02 技术栈与架构」专栏）。
     * 【对比学习】{@code svc_resume_mybatis} 通过显式 SQL 读写、{@code svc_resume_jpa} 通过 JPA 读写，两者对外输出完全一致的本对象。
     */
    public record SkillDto(
            // 数据库自增主键 ID
            Long id,
            // 技能分组名称（例如 "Java / Spring"、"React / JavaScript"）
            String category,
            // 具体技能名称
            String name,
            // 熟练度百分比分值（范围 0 ~ 100）
            int proficiency,
            // 该技能的实战经验简述
            String summary,
            // 【注解】@JsonProperty("display_order")：把排序权重 displayOrder 映射为 JSON 键 "display_order"。
            @JsonProperty("display_order") int displayOrder
    ) implements Serializable {
        // 显式固定序列化版本号，兼容 Spring Cache Redis 写入与反序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】按技能分类分组汇总后的单条统计结果。
     * 【数据来源】{@code spring/svc_resume_mybatis/.../mapper/SkillMapper.java}（原生 SQL {@code GROUP BY}）或
     * {@code spring/svc_resume_jpa/.../repository/SkillRepository.java}（JPQL {@code GROUP BY}），随后装入 {@link ResumeAnalyticsDto}。
     */
    public record SkillCategoryStatDto(
            // 分组维度：技能分类名称
            String category,
            // 【注解】@JsonProperty("skill_count")：把该分类下的技能总数 skillCount 映射为 JSON 键 "skill_count"。
            @JsonProperty("skill_count") long skillCount,
            // 【注解】@JsonProperty("avg_proficiency")：把该分类的平均熟练度 avgProficiency 映射为 JSON 键 "avg_proficiency"。
            @JsonProperty("avg_proficiency") double avgProficiency,
            // 【注解】@JsonProperty("max_proficiency")：把该分类的最高熟练度 maxProficiency 映射为 JSON 键 "max_proficiency"。
            @JsonProperty("max_proficiency") int maxProficiency
    ) implements Serializable {
        // 显式固定序列化版本号，支持跨进程缓存序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】简历技能与作品集全局统计报表（对应接口 {@code GET /api/v1/resume/analytics}）。
     * 【消费方】前端 {@code react/lib_common/src/data/repository/resumeRepository.js} 与主简历包并发拉取，交给 {@code SkillsSectionView} 展示汇总看板。
     */
    public record ResumeAnalyticsDto(
            // 【注解】@JsonProperty("total_skills")：把全站技能总数 totalSkills 映射为 JSON 键 "total_skills"。
            @JsonProperty("total_skills") long totalSkills,
            // 【注解】@JsonProperty("total_projects")：把全站项目总数 totalProjects 映射为 JSON 键 "total_projects"。
            @JsonProperty("total_projects") long totalProjects,
            // 【注解】@JsonProperty("highlighted_projects")：把精选高亮项目数 highlightedProjects 映射为 JSON 键 "highlighted_projects"。
            @JsonProperty("highlighted_projects") long highlightedProjects,
            // 【注解】@JsonProperty("category_stats")：把各技能分类统计明细列表 categoryStats 映射为 JSON 键 "category_stats"。
            @JsonProperty("category_stats") List<SkillCategoryStatDto> categoryStats
    ) implements Serializable {
        // 显式固定序列化版本号，支持跨进程缓存序列化
        private static final long serialVersionUID = 1L;
    }

    // =========================================================================
    // 【分区】三、作品集项目与首屏全量汇总包数据模型（对应数据库表 resume.t_project）
    // =========================================================================

    /**
     * 【作用与原理】单个作品集项目详情模型（对应 {@code resume.t_project} 及前端项目卡片与 {@code /projects/:slug} 右侧详情视图）。
     */
    public record ProjectDto(
            // 数据库自增主键 ID
            Long id,
            // 全局唯一 URL 短标识（如 "jaxp-3d-resume"），用于前端路由 /projects/:slug 与访客点赞统计关联键
            String slug,
            // 项目主标题
            String title,
            // 项目副标题
            String subtitle,
            // 项目所属领域分类
            String category,
            // 项目列表卡片展示的简短摘要
            String summary,
            // 项目详情页展示的完整介绍正文
            String content,
            // 【注解】@JsonProperty("cover_url")：把封面图链接 coverUrl 映射为 JSON 键 "cover_url"。
            @JsonProperty("cover_url") String coverUrl,
            // 【注解】@JsonProperty("tech_stack")：把拆好的技术栈标签列表 techStack 映射为 JSON 键 "tech_stack"。
            @JsonProperty("tech_stack") List<String> techStack,
            // 【注解】@JsonProperty("repo_url")：把源码仓库链接 repoUrl 映射为 JSON 键 "repo_url"。
            @JsonProperty("repo_url") String repoUrl,
            // 【注解】@JsonProperty("demo_url")：把在线演示链接 demoUrl 映射为 JSON 键 "demo_url"。
            @JsonProperty("demo_url") String demoUrl,
            // 是否作为首页精选项目高亮展示
            boolean highlight,
            // 【注解】@JsonProperty("display_order")：把展示顺序权重 displayOrder 映射为 JSON 键 "display_order"。
            @JsonProperty("display_order") int displayOrder
    ) implements Serializable {
        // 显式固定序列化版本号，兼容 Spring Cache Redis 写入与反序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】首屏简历全量汇总包：一次性打包返回名片、履历、技能、项目 4 组数据，减少前端首屏多次串行请求。
     * 【缓存与消费链路】由 <code>svc_resume_{mybatis,jpa}/.../manager/ResumeCacheManager.java</code> 缓存到 Redis（{@code resumeBundle::default}），
     * 经 {@code GET /api/v1/resume/bundle} 返回给前端 {@code react/lib_common/src/data/repository/resumeRepository.js}，
     * 也经进程内 {@link me.eneisyou.jaxp.lib_common.api.ResumeModuleApi#getBundle()} 供给管理台与 AI 数字分身。
     */
    public record ResumeBundleDto(
            // 个人名片信息
            ProfileDto profile,
            // 按顺序排列的成长履历列表
            List<ExperienceDto> experiences,
            // 按顺序排列的技能列表
            List<SkillDto> skills,
            // 按顺序排列的作品集项目列表
            List<ProjectDto> projects
    ) implements Serializable {
        // 显式固定序列化版本号：本记录直接经 @Cacheable 写入 Redis（jaxp:cache:resumeBundle::default），必须实现 Serializable
        private static final long serialVersionUID = 1L;
    }

    // =========================================================================
    // 【分区】四、访客互动与 AI 数字分身跨模块数据模型
    // =========================================================================

    /**
     * 【作用与原理】访客公开留言或面试邀约模型（对应表 {@code visitor.t_visitor_message} 及前端 Stage 4「03 访客互动」专栏）。
     * 【多对多联动】由 <code>svc_visitor_{mybatis,jpa}/.../service/VisitorService.java</code> 读写，
     * 由 <code>svc_admin_{vendor,vanilla}</code> 通过 {@code VisitorModuleApi} 审核通过后公开展示。
     */
    public record VisitorMessageDto(
            // 数据库自增主键 ID
            Long id,
            // 【注解】@JsonProperty("visitor_name")：把访客称呼 visitorName 映射为 JSON 键 "visitor_name"。
            @JsonProperty("visitor_name") String visitorName,
            // 访客所属公司名称（可为空）
            String company,
            // 访客职位角色（可为空）
            String role,
            // 访客联系方式（仅内部/管理台可见，公开查询会脱敏或不返回明文）
            String contact,
            // 【注解】@JsonProperty("message_type")：把留言类型 messageType（GUESTBOOK / INTERVIEW_INVITE）映射为 JSON 键 "message_type"。
            @JsonProperty("message_type") String messageType,
            // 留言正文内容
            String content,
            // 审核通过标志：仅 approved == true 的留言出现在公开留言墙
            boolean approved,
            // 【注解】@JsonProperty("created_at")：把留言创建时间 createdAt 映射为 JSON 键 "created_at"。
            @JsonProperty("created_at") Instant createdAt
    ) implements Serializable {
        // 显式固定序列化版本号，支持跨进程缓存序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】单个项目的点赞数与浏览量统计模型（对应表 {@code visitor.t_project_stats}）。
     * 【消费链路】前端 {@code react/lib_common/src/domain/usecases/toggleProjectLike.js} 先做本地乐观 +1，再调后端同步真实值。
     */
    public record ProjectLikeStatsDto(
            // 【注解】@JsonProperty("project_slug")：把关联项目的唯一标识 projectSlug 映射为 JSON 键 "project_slug"。
            @JsonProperty("project_slug") String projectSlug,
            // 【注解】@JsonProperty("like_count")：把累计点赞总数 likeCount 映射为 JSON 键 "like_count"。
            @JsonProperty("like_count") long likeCount,
            // 【注解】@JsonProperty("view_count")：把累计浏览总数 viewCount 映射为 JSON 键 "view_count"。
            @JsonProperty("view_count") long viewCount
    ) implements Serializable {
        // 显式固定序列化版本号，支持跨进程缓存序列化
        private static final long serialVersionUID = 1L;
    }

    /**
     * 【作用与原理】AI 数字分身单轮问答回复模型（对应接口 {@code POST /api/v1/twin/chat} 与前端 Stage 4「04 AI 数字分身」专栏）。
     * 【生产方】{@code spring/svc_twin_vt/.../service/TwinChatService.java} 与 {@code spring/svc_twin_r4j/.../service/TwinChatService.java}。
     */
    public record TwinChatResponseDto(
            // AI 数字分身生成的回复正文
            String answer,
            // 【注解】@JsonProperty("tools_used")：把本次问答调用过的 Spring AI @Tool 工具名列表 toolsUsed 映射为 JSON 键 "tools_used"。
            @JsonProperty("tools_used") List<String> toolsUsed,
            // 【注解】@JsonProperty("degraded")：显式固定 JSON 键名 "degraded"，为 true 时表示本次回答由熔断降级兜底逻辑生成。
            @JsonProperty("degraded") boolean degraded
    ) implements Serializable {
        // 显式固定序列化版本号，支持跨进程缓存序列化
        private static final long serialVersionUID = 1L;
    }
}
