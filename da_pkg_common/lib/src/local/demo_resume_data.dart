// =============================================================================
// 【文件定位】前端本地离线演示数据源（da_pkg_common/lib/src/local/demo_resume_data.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 本地数据源（local/），与远程 HTTP 客户端目录 `client/` 形成对照。
// - 【作用与原理】
//   当静态编译后的 Flutter Web 托管在 CDN 或本地预览，而后端模块化单体尚未启动或网络断开时，
//   由本文件提供一套结构完整、与后端开发环境初始化脚本完全对齐的只读离线演示常量，
//   保证 4 阶段 3D 滚轮叙事、履历时间线、技能矩阵、项目详情、访客留言墙和点赞统计全部可正常浏览交互。
// - 【对比学习】
//   商业客户端的 `local/` 通常封装本地 SQLite / SharedPreferences / Hive 持久化读写；
//   本展示站将其作为只读离线演示兜底源，使纯静态前端具备零白屏展示能力。
// - 【多对多关联文件】
//   * 数据内容对齐的后端种子脚本：
//     - sp_svc_resume_mybatis/src/main/resources/db/changelog/resume/002-seed-dev-resume-data.yaml
//     - sp_svc_resume_jpa/src/main/resources/db/changelog/resume/002-seed-dev-resume-data.yaml
//     - sp_svc_visitor_mybatis/src/main/resources/db/changelog/visitor/002-seed-dev-visitor-data.yaml
//     - sp_svc_visitor_jpa/src/main/resources/db/changelog/visitor/002-seed-dev-visitor-data.yaml
//   * 前端消费方（均经由仓储层按需读取，不建议页面绕过仓储直连）：
//     - da_pkg_common/lib/src/repository/resume_repository.dart（读取 bundle 与 analytics）
//     - da_pkg_common/lib/src/repository/visitor_repository.dart（读取 initialProjectStats 与 visitorMessages）
//     - da_pkg_common/lib/src/repository/twin_repository.dart（读取 profile 生成离线关键词回复）
//     - da_pkg_common/test/da_pkg_common_test.dart 与 3 套客户端单测（验证离线回退与基线完整性）。
// =============================================================================

// 导入同包不可变业务 DTO 模型（ProfileDto、ExperienceDto、SkillDto、ProjectDto、VisitorMessageDto 等）
import '../model/resume_models.dart';

/// 本地离线演示数据常量容器。
///
/// 【作用与原理】为什么写成 `abstract final class` 而不是普通 `class`？
/// 这是 Dart 3 标准的纯静态常量命名空间声明：`abstract` 阻止外部调用 `DemoResumeData()` 实例化空对象，
/// `final` 阻止外部类继承（extends）或实现（implements）它。
/// 【对比学习】等效于 Java 的 `public final class DemoResumeData { private DemoResumeData() {} }`，
/// 但 Dart 无需额外编写私有空构造方法。
/// 【规则级别】《工程规范》
abstract final class DemoResumeData {
  // 【分区】一、个人名片本地常量（对齐后端 resume.t_profile 初始种子）
  /// 个人基本资料编译期常量；依托 [ProfileDto] 的 `const factory`，运行期不产生额外堆对象分配。
  static const ProfileDto profile = ProfileDto(
    id: 1,
    fullName: 'Eneisyou',
    headline: 'Full-Stack Engineer · Java 25 / Spring Boot 4 / Flutter',
    bio: '专注日本 SIer 模块化单体与云原生架构、跨端 Flutter 3D 交互体验与 Spring AI 工程落地的全栈开发者。',
    location: 'Tokyo / Remote',
    email: 'hello@eneisyou.me',
    githubUrl: 'https://github.com/eneisyou/flsp',
    avatarModelUrl: 'assets/models/avatar.glb',
    openToWork: true,
  );

  // 【分区】二、成长履历时间线本地常量（供 Stage 2 履历时间线与 3D 舞台特写机位切换）
  /// 三段代表性成长经历；每条记录的 `cameraPreset` 用于通知 `AvatarStage` 切换对应特写视角。
  static const List<ExperienceDto> experiences = <ExperienceDto>[
    ExperienceDto(
      id: 1,
      period: '2018 - 2022',
      organization: '计算机科学与技术 · 本科',
      role: '软件工程与分布式系统方向',
      icon: 'school',
      highlights: <String>['系统学习数据结构、操作系统与计算机网络', '主导校园开源社区与跨端工具开发'],
      cameraPreset: 'closeup_left',
      displayOrder: 1,
    ),
    ExperienceDto(
      id: 2,
      period: '2022 - 2024',
      organization: '云原生后端研发团队',
      role: 'Java 后端与架构工程师',
      icon: 'cloud',
      highlights: <String>[
        '负责高并发订单与内容平台演进，引入 Redis 缓存与 Serverless 异步事件解耦',
        '推动 Liquibase 版本化迁移与 Testcontainers 自动化集成测试落地',
      ],
      cameraPreset: 'closeup_right',
      displayOrder: 2,
    ),
    ExperienceDto(
      id: 3,
      period: '2024 - 至今',
      organization: '全栈与 AI 工程实践',
      role: 'Java 25 + Flutter 架构与产品研发',
      icon: 'auto_awesome',
      highlights: <String>[
        '构建 flsp 双栈 Monorepo 模块化单体与单容器 Serverless 交付流水线',
        '探索 Spring AI 2.0 Tool Calling 与个人数字分身工程实践',
      ],
      cameraPreset: 'closeup_upward',
      displayOrder: 3,
    ),
  ];

  // 【分区】三、技能矩阵本地常量（对齐后端 resume.t_skill 初始种子）
  /// 展示在「02 技能矩阵」专栏的 4 条核心技能，按 `displayOrder` 从小到大排序。
  static const List<SkillDto> skills = <SkillDto>[
    SkillDto(
      id: 1,
      category: 'Java / Spring',
      name: 'Java 25 & Spring Boot 4',
      proficiency: 92,
      summary: '模块化单体、虚拟线程、自定义 @AutoConfiguration Starter、Spring Security 7',
      displayOrder: 1,
    ),
    SkillDto(
      id: 2,
      category: 'Java / Spring',
      name: 'MyBatis & JPA / Liquibase / Redis',
      proficiency: 88,
      summary: '双持久层选型、多 Schema 版本化迁移、Redis 缓存与分布式 Session 托管',
      displayOrder: 2,
    ),
    SkillDto(
      id: 3,
      category: 'Flutter / Dart',
      name: 'Flutter Web & 3D 交互动效',
      proficiency: 90,
      summary: 'Pub Workspaces、Riverpod / Bloc / Cubit、Freezed、go_router 局域路由',
      displayOrder: 3,
    ),
    SkillDto(
      id: 4,
      category: 'Cloud & AI',
      name: 'Serverless 单容器交付 & Spring AI',
      proficiency: 85,
      summary: 'Cloud Run / FC 3.0、托管 PostgreSQL / Redis、Pub/Sub & EventBridge、Tool Calling',
      displayOrder: 4,
    ),
  ];

  // 【分区】四、精选项目作品集本地常量（每个 slug 对应右侧局域路由 `/projects/:slug`）
  /// 展示在「01 精选项目」专栏的 3 个核心项目，点击后在右侧专栏内打开详情且不重建左侧 3D 舞台。
  static const List<ProjectDto> projects = <ProjectDto>[
    ProjectDto(
      id: 1,
      slug: 'flsp-monorepo',
      title: 'flsp 全栈 3D 叙事作品集平台',
      subtitle: 'Java 25 模块化单体 + Flutter Web 3D 滚轮交互',
      category: '全栈架构',
      summary: '平铺式双栈 Monorepo，集成可切换装配的 Spring Boot 4 模块化单体、Thymeleaf SSR 后台、AI 数字分身与 3D 叙事前端。',
      content:
          '本项目采用完全对称的公共基座（ja_lib_common / sp_lib_config ↔ da_pkg_common / fl_pkg_widget），'
          '后端通过双静态入口 sp_app_flsp_mybatis（MyBatis+VT+Vendor）与 sp_app_flsp_jpa（JPA+R4J+Vanilla）产出无状态容器镜像；'
          '前端基于 Riverpod / Bloc / Cubit 实现四阶段 3D 滚轮正倒放与局域路由。',
      techStack: <String>[
        'Java 25',
        'Spring Boot 4',
        'Modular Monolith',
        'Flutter Web',
        'Liquibase',
        'Redis',
        'Cloud Run',
      ],
      repoUrl: 'https://github.com/eneisyou/flsp',
      demoUrl: 'https://eneisyou.me',
      highlight: true,
      displayOrder: 1,
    ),
    ProjectDto(
      id: 2,
      slug: 'digital-twin-engine',
      title: 'AI 面试数字分身引擎',
      subtitle: 'Spring AI Tool Calling + 模块契约直调编排',
      category: 'AI 工程',
      summary: '面向面试官的智能数字分身，支持进程内直调实时简历与访客契约、技术对比分析以及一键代发面试邀约。',
      content:
          '通过 ja_lib_common 公开模块契约接口在同进程内聚合简历与访客能力，拆分为 sp_svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生韧性）'
          '与 sp_svc_twin_r4j（Resilience4j 容错四件套）两套对照实现，统一经托管 Redis 持久化多轮会话。',
      techStack: <String>[
        'Spring AI 2.0',
        'ResumeModuleApi',
        'Resilience4j',
        'Virtual Threads',
      ],
      repoUrl: 'https://github.com/eneisyou/flsp',
      highlight: true,
      displayOrder: 2,
    ),
    ProjectDto(
      id: 3,
      slug: 'serverless-native-pipeline',
      title: 'Serverless 单容器双云交付流水线',
      subtitle: 'sp-app-flsp-mybatis (Cloud Run) & sp-app-flsp-jpa (FC 3.0)',
      category: '云原生',
      summary: '基于 Gradle bootBuildImage 与 GitHub Actions 自动构建唯一 linux/amd64 容器镜像并同步部署至双云 Serverless 与托管数据底座。',
      content:
          '针对 Serverless 无状态与缩容至 0 特性设计了单连接池多 Schema 托管数据库、Redis Session 外置托管以及通过双云事件总线完成访客邀约可靠异步回调的完整工程方案，'
          '同时提供 docker/Dockerfile.jvm 与 docker/Dockerfile.native 对照脚本。',
      techStack: <String>[
        'Buildpacks',
        'Gradle 9',
        'GitHub Actions',
        'Cloud Run',
        'FC 3.0',
        'PostgreSQL',
      ],
      repoUrl: 'https://github.com/eneisyou/flsp',
      highlight: false,
      displayOrder: 3,
    ),
  ];

  // 【分区】五、首屏聚合包与统计报表本地常量
  /// 将上方 4 个编译期常量拼成首屏聚合快照，供 `ResumeRepository.loadResumeSnapshot` 离线兜底零拷贝返回。
  static const ResumeBundleDto bundle = ResumeBundleDto(
    profile: profile,
    experiences: experiences,
    skills: skills,
    projects: projects,
  );

  /// 本地统计报表常量，字段与后端 `GET /api/v1/resume/analytics` 返回的分组统计 JSON 对齐，数值与上方 [skills]/[projects] 严格一致。
  static const ResumeAnalyticsDto analytics = ResumeAnalyticsDto(
    totalSkills: 4,
    totalProjects: 3,
    highlightedProjects: 2,
    categoryStats: <SkillCategoryStatDto>[
      SkillCategoryStatDto(
        category: 'Java / Spring',
        skillCount: 2,
        avgProficiency: 90.0,
        maxProficiency: 92,
      ),
      SkillCategoryStatDto(
        category: 'Flutter / Dart',
        skillCount: 1,
        avgProficiency: 90.0,
        maxProficiency: 90,
      ),
      SkillCategoryStatDto(
        category: 'Cloud & AI',
        skillCount: 1,
        avgProficiency: 85.0,
        maxProficiency: 85,
      ),
    ],
  );

  // 【分区】六、访客互动本地常量（项目点赞基数与初始留言墙）
  /// 本地初始项目点赞与浏览统计映射表（键为项目 `slug`）。
  /// 【作用与原理】使用 `static final` 并在 `VisitorRepository.loadInitialData` 中展开拷贝为新 Map，
  /// 确保远端合并真实统计时不修改本静态基线，避免测试或多次刷新间状态串扰。
  static final Map<String, ProjectLikeStatsDto> initialProjectStats =
      <String, ProjectLikeStatsDto>{
        'flsp-monorepo': const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 128,
          viewCount: 940,
        ),
        'digital-twin-engine': const ProjectLikeStatsDto(
          projectSlug: 'digital-twin-engine',
          likeCount: 96,
          viewCount: 712,
        ),
        'serverless-native-pipeline': const ProjectLikeStatsDto(
          projectSlug: 'serverless-native-pipeline',
          likeCount: 74,
          viewCount: 530,
        ),
      };

  /// 本地初始公开访客留言墙数据（对齐后端 `002-seed-dev-visitor-data.yaml`）。
  /// 【作用与原理】`DateTime.utc(...)` 不是 Dart `const` 构造器，因此列表外层使用 `static final`。
  static final List<VisitorMessageDto> visitorMessages = <VisitorMessageDto>[
    VisitorMessageDto(
      id: 1,
      visitorName: 'Kenji Sato',
      company: 'CloudScale Tech',
      role: 'Staff Backend Engineer',
      messageType: 'INTERVIEW_INVITE',
      content: '黑青橙电影调色与 3D 滚轮叙事非常惊艳！我们正在招聘 Java 25 + Flutter 全栈架构师，期待约个技术聊聊。',
      approved: true,
      createdAt: DateTime.utc(2026, 2, 18, 9, 30),
    ),
    VisitorMessageDto(
      id: 2,
      visitorName: '林致远',
      company: 'Nebula AI Lab',
      role: 'Engineering Manager',
      messageType: 'GUESTBOOK',
      content: '双栈 Monorepo 模块化单体架构和 Spring AI 数字分身的工程化完成度很高，项目详情页的局域路由丝滑不闪屏。',
      approved: true,
      createdAt: DateTime.utc(2026, 3, 4, 14, 15),
    ),
  ];
}
