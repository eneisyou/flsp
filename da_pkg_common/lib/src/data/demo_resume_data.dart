// =============================================================================
// 【L1 文件定位】前端离线演示兜底数据集（1:1 镜像后端 Liquibase dev 种子数据）
// -----------------------------------------------------------------------------
// - 职责：实现「纯静态前端部署也能 100% 完整体验」的高可用降级基座。
//   当访客直接访问 GitHub Pages / Cloudflare Pages 托管的 Flutter Web 展示站，或本地仅启动前端、
//   未启动后端微服务与 PostgreSQL 时，各 Bloc / Cubit 捕获 `ApiException` 后自动切入本数据集，
//   确保 4 阶段 3D 滚轮叙事、履历时间线、技能聚合图表、作品集详情、访客墙与点赞统计全部可用！
// - 上下游联动：
//   * 后端数据源对齐：`sp_svc_resume/.../002-seed-dev-resume-data.yaml` 与
//     `sp_svc_visitor/.../002-seed-dev-visitor-data.yaml`；
//   * 前端消费方：`fl_app_client` 中的 `ResumeBloc`、`VisitorCubit` 与 `da_pkg_common_test.dart`。
// =============================================================================

import '../model/resume_models.dart';

/// 前端离线演示兜底常量命名空间。
///
/// - Dart 3 语法教学：`abstract final class` 组合修饰符：
///   * `abstract` 禁止外部 `DemoResumeData()` 实例化；
///   * `final` 禁止外部 `extends` / `implements` 继承；
///   * 等价于 Java 经典的 `public final class Xxx { private Xxx() {} }` 纯静态工具/常量容器，
///     且无需手写无意义的私有构造器！
abstract final class DemoResumeData {
  /// 个人名片离线常量（依托 Freezed `const factory` 实现编译期常量化，零运行时堆分配）。
  static const ProfileDto profile = ProfileDto(
    id: 1,
    fullName: 'Eneisyou',
    headline: 'Full-Stack Engineer · Java 25 / Spring Boot 4 / Flutter',
    bio: '专注云原生微服务架构、跨端 Flutter 3D 交互体验与 Spring AI 工程落地的全栈开发者。',
    location: 'Tokyo / Remote',
    email: 'hello@eneisyou.me',
    githubUrl: 'https://github.com/eneisyou/flsp',
    avatarModelUrl: 'assets/models/avatar.glb',
    openToWork: true,
  );

  /// Stage 2 履历时间线节点（3 条核心成长轨迹，`cameraPreset` 与 3D 舞台特写环绕机位联动）。
  static const List<ExperienceDto> experiences = <ExperienceDto>[
    ExperienceDto(
      id: 1,
      period: '2018 - 2022',
      organization: '计算机科学与技术 · 本科',
      role: '软件工程与分布式系统方向',
      icon: 'school',
      highlights: <String>[
        '系统学习数据结构、操作系统与计算机网络',
        '主导校园开源社区与跨端工具开发',
      ],
      cameraPreset: 'closeup_left',
      displayOrder: 1,
    ),
    ExperienceDto(
      id: 2,
      period: '2022 - 2024',
      organization: '云原生后端研发团队',
      role: 'Java 微服务工程师',
      icon: 'cloud',
      highlights: <String>[
        '负责高并发订单与内容中台演进，引入 Redis 多级缓存与 RabbitMQ 异步解耦',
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
        '构建 flsp 平铺式双栈 Monorepo，打通 GraalVM Native Serverless 与 Flutter Web 3D 叙事交互',
        '探索 Spring AI 2.0 Tool Calling 与个人数字分身工程实践',
      ],
      cameraPreset: 'closeup_upward',
      displayOrder: 3,
    ),
  ];

  /// `02` 技能矩阵离线数据（对应后端 MyBatis `t_skill` 表，涵盖后端、数据层、Flutter 与云原生 AI 四大维度）。
  static const List<SkillDto> skills = <SkillDto>[
    SkillDto(
      id: 1,
      category: 'Java / Spring',
      name: 'Java 25 & Spring Boot 4',
      proficiency: 92,
      summary: '虚拟线程、ScopedValue、自定义 @AutoConfiguration Starter、Spring Security 7、@HttpExchange',
      displayOrder: 1,
    ),
    SkillDto(
      id: 2,
      category: 'Java / Spring',
      name: 'JPA & MyBatis / Liquibase / Redis / RabbitMQ',
      proficiency: 88,
      summary: '双持久层分工、版本化数据库迁移与回滚、缓存失效治理、死信队列异步解耦',
      displayOrder: 2,
    ),
    SkillDto(
      id: 3,
      category: 'Flutter / Dart',
      name: 'Flutter Web & 3D 交互动效',
      proficiency: 90,
      summary: 'Pub Workspaces、Bloc & Cubit、Freezed、go_router 局域路由、flutter_scene & 序列帧舞台',
      displayOrder: 3,
    ),
    SkillDto(
      id: 4,
      category: 'Cloud & AI',
      name: 'GraalVM Native & Serverless / Spring AI',
      proficiency: 85,
      summary: 'Buildpacks 原生镜像、GitHub Actions CI/CD、Cloud Run/FC 无状态架构与 Tool Calling',
      displayOrder: 4,
    ),
  ];

  /// `01` 精选项目作品集离线数据（对应后端 JPA `t_project` 表，每个 `slug` 支持局域路由 `/projects/:slug` 深链打开）。
  static const List<ProjectDto> projects = <ProjectDto>[
    ProjectDto(
      id: 1,
      slug: 'flsp-monorepo',
      title: 'flsp 全栈 3D 叙事作品集平台',
      subtitle: 'Java 25 微服务 + Flutter Web 3D 滚轮交互',
      category: '全栈架构',
      summary: '平铺式双栈 Monorepo，集成 4 个 Spring Boot 4 微服务、Thymeleaf SSR 后台、AI 数字分身与电影感 3D 滚轮叙事前端。',
      content:
          '本项目采用完全对称的公共基座（ja_lib_common / sp_lib_config ↔ da_pkg_common / fl_pkg_widget），'
          '后端涵盖 JPA 与 MyBatis 双持久层对照、Liquibase YAML、Redis、RabbitMQ、Spring Security 7 与 GraalVM Native；'
          '前端基于 Bloc + Cubit + Freezed + go_router 实现四阶段 3D 滚轮正倒放、Animated Scrub Jump 顶栏导航与右侧面板内局域路由。',
      techStack: <String>[
        'Java 25',
        'Spring Boot 4',
        'Flutter Web',
        'Bloc & Cubit',
        'JPA & MyBatis',
        'Liquibase',
        'RabbitMQ',
        'GraalVM Native',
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
      subtitle: 'Spring AI 2.0 Tool Calling + Resilience4j 断路器',
      category: 'AI 工程',
      summary: '面向面试官的智能数字分身，支持实时查询数据库最新简历、技术对比分析以及一键代发面试邀约。',
      content:
          '通过 Spring 7 声明式 HTTP 客户端跨服务聚合 sp_svc_resume 与 sp_svc_visitor 数据，'
          '配备 Resilience4j 2.4.0 @CircuitBreaker 熔断降级与 @RedisHash 短期会话存储，确保外部大模型或下游服务不可用时仍能优雅响应。',
      techStack: <String>[
        'Spring AI 2.0',
        '@HttpExchange',
        'Resilience4j',
        '@RedisHash',
        'Virtual Threads',
      ],
      repoUrl: 'https://github.com/eneisyou/flsp',
      highlight: true,
      displayOrder: 2,
    ),
    ProjectDto(
      id: 3,
      slug: 'serverless-native-pipeline',
      title: 'GraalVM Native Serverless 交付流水线',
      subtitle: '毫秒冷启动容器镜像 + 跨架构 CI/CD',
      category: '云原生',
      summary: '基于 Gradle bootBuildImage 与 GitHub Actions 自动构建 linux/amd64 原生镜像并推送至 ghcr.io，适配 GCP Cloud Run 与阿里云 FC。',
      content:
          '针对 Serverless 缩容至 0 特性设计了动态 PORT 监听、无状态 Session 托管以及通过 @ConditionalOnProperty 一键降级常驻 MQ 消费者的工程规范，'
          '同时提供自定义多阶段 native.Dockerfile 对照，实现 60ms 级冷启动与极低内存占用。',
      techStack: <String>[
        'GraalVM Native',
        'Gradle 9',
        'GitHub Actions',
        'Colima',
        'PostgreSQL',
      ],
      repoUrl: 'https://github.com/eneisyou/flsp',
      highlight: false,
      displayOrder: 3,
    ),
  ];

  /// 首屏聚合包常量：直接复用上方四个 `static const` 字段，确保编译期单份内存共享。
  static const ResumeBundleDto bundle = ResumeBundleDto(
    profile: profile,
    experiences: experiences,
    skills: skills,
    projects: projects,
  );

  /// 镜像后端 MyBatis `GET /api/v1/resume/analytics` 的离线聚合统计兜底数据（数值与上方 `skills`/`projects` 精确一致）。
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

  /// 离线项目点赞与浏览统计映射表（以 `slug` 为键支持 O(1) 查询）。
  /// 【语言细节】此处使用 `static final`（而非 `const`），便于 `VisitorCubit` 离线点赞时按需拷贝增量更新。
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

  /// 离线访客留言墙初始数据。
  /// 【语言细节】因 `DateTime.utc(...)` 不是 Dart 编译期常量构造器，故列表外层声明为 `static final`。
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
      content: '双栈对称 Monorepo 和 Spring AI 数字分身的工程化完成度很高，项目详情页的局域路由丝滑不闪屏。',
      approved: true,
      createdAt: DateTime.utc(2026, 3, 4, 14, 15),
    ),
  ];
}
