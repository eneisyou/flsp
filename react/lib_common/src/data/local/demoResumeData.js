/**
 * 【文件定位】前端本地离线演示数据源（react/lib_common/src/data/local/demoResumeData.js）
 *
 * - 所属层级：前端第 1 层 Data -> 本地数据源（`data/local/`），与远程请求 `data/client/` 对照。
 * - 【作用与原理】
 *   当静态打包后的 React Web 页面在本地或 CDN 打开，而后端模块化单体尚未启动或网络断开时，
 *   由本文件提供一套结构完整、与后端 Liquibase 初始种子脚本对齐的冻结离线演示常量，
 *   保证四阶段 3D 滚轮叙事、履历时间线、技能矩阵、项目详情、访客留言墙与点赞统计均可流畅浏览体验。
 * - 【多对多关联文件】
 *   * 后端种子对齐：`spring/svc_resume_{mybatis,jpa}/src/main/resources/db/changelog/resume/002-seed-dev-resume-data.yml`
 *     与 `spring/svc_visitor_{mybatis,jpa}/src/main/resources/db/changelog/visitor/002-seed-dev-visitor-data.yml`。
 *   * 前端消费方（均经由仓储层读取，页面禁止绕过仓储直接读取）：
 *     `resumeRepository.js`、`visitorRepository.js`、`twinRepository.js`。
 */

/** @import { ExperienceDto, ProfileDto, ProjectDto, ProjectLikeStatsDto, ResumeAnalyticsDto, ResumeBundleDto, SkillDto, VisitorMessageDto } from '../model/resumeModels.js' */

/**
 * 本地离线演示个人名片常量（对齐后端 `resume.t_profile`）。
 *
 * @type {ProfileDto}
 */
export const DEMO_PROFILE = Object.freeze({
  id: 1,
  fullName: 'Eneisyou',
  headline: 'Full-Stack Engineer · Java 25 / Spring Boot 4 / React 19',
  bio: '专注日本 SIer 模块化单体与云原生架构、现代 React 19 3D 交互体验与 Spring AI 工程落地的全栈开发者。',
  location: 'Tokyo / Remote',
  email: 'hello@eneisyou.me',
  githubUrl: 'https://github.com/eneisyou/jaxp',
  avatarModelUrl: 'assets/models/avatar.glb',
  openToWork: true,
});

/**
 * 本地离线成长履历节点数组（供 Stage 2 时间线与 3D 舞台特写机位联动）。
 *
 * @type {readonly ExperienceDto[]}
 */
export const DEMO_EXPERIENCES = Object.freeze([
  Object.freeze({
    id: 1,
    period: '2018 - 2022',
    organization: '计算机科学与技术 · 本科',
    role: '软件工程与分布式系统方向',
    icon: 'school',
    highlights: Object.freeze([
      '系统学习数据结构、操作系统与计算机网络',
      '主导校园开源社区与全栈工具开发',
    ]),
    cameraPreset: 'closeup_left',
    displayOrder: 1,
  }),
  Object.freeze({
    id: 2,
    period: '2022 - 2024',
    organization: '云原生后端研发团队',
    role: 'Java 后端与架构工程师',
    icon: 'cloud',
    highlights: Object.freeze([
      '负责高并发订单与内容平台演进，引入 Redis 缓存与 Serverless 异步事件解耦',
      '推动 Liquibase 版本化迁移与 Testcontainers 自动化集成测试落地',
    ]),
    cameraPreset: 'closeup_right',
    displayOrder: 2,
  }),
  Object.freeze({
    id: 3,
    period: '2024 - 至今',
    organization: '全栈与 AI 工程实践',
    role: 'Java 25 + React 19 架构与产品研发',
    icon: 'auto_awesome',
    highlights: Object.freeze([
      '构建 jaxp 四项目 Monorepo（spring/react/blend/robot）模块化单体与单容器 Serverless 交付流水线',
      '探索 Spring AI 2.0 Tool Calling 与个人数字分身工程实践',
    ]),
    cameraPreset: 'closeup_upward',
    displayOrder: 3,
  }),
]);

/**
 * 本地离线核心技能矩阵数组（按 `displayOrder` 升序排列）。
 *
 * @type {readonly SkillDto[]}
 */
export const DEMO_SKILLS = Object.freeze([
  Object.freeze({
    id: 1,
    category: 'Java / Spring',
    name: 'Java 25 & Spring Boot 4',
    proficiency: 92,
    summary: '模块化单体、虚拟线程、自定义 @AutoConfiguration Starter、Spring Security 7',
    displayOrder: 1,
  }),
  Object.freeze({
    id: 2,
    category: 'Java / Spring',
    name: 'MyBatis & JPA / Liquibase / Redis',
    proficiency: 88,
    summary: '双持久层选型、多 Schema 版本化迁移、Redis 缓存与分布式 Session 托管',
    displayOrder: 2,
  }),
  Object.freeze({
    id: 3,
    category: 'React / Vite+',
    name: 'React 19 & JSDoc / 3D 交互动效',
    proficiency: 90,
    summary: 'npm Workspaces、Vite+、TanStack Query + Zustand、Redux Toolkit、React Router v8',
    displayOrder: 3,
  }),
  Object.freeze({
    id: 4,
    category: 'Cloud & AI',
    name: 'Serverless 单容器交付 & Spring AI',
    proficiency: 85,
    summary: 'Cloud Run / FC 3.0、托管 PostgreSQL / Redis、Pub/Sub & EventBridge、Tool Calling',
    displayOrder: 4,
  }),
]);

/**
 * 本地离线精选作品集项目数组（每个 `slug` 对应右侧局域路由 `/projects/:slug`）。
 *
 * @type {readonly ProjectDto[]}
 */
export const DEMO_PROJECTS = Object.freeze([
  Object.freeze({
    id: 1,
    slug: 'jaxp-monorepo',
    title: 'jaxp 全栈 3D 叙事作品集平台',
    subtitle: 'Java 25 模块化单体 + React 19 3D 滚轮交互',
    category: '全栈架构',
    summary:
      '四项目分层 Monorepo（spring/react/blend/robot），集成双静态 Spring Boot 4 模块化单体、Thymeleaf SSR 后台、AI 数字分身与 3D 叙事前端。',
    content:
      '本项目采用高度对称的公共基座（spring/lib_common / spring/lib_config ↔ lib_common / lib_ui），' +
      '后端通过双静态入口 spring/app_mybatis（MyBatis+VT+Vendor）与 spring/app_jpa（JPA+R4J+Vanilla）产出无状态容器镜像；' +
      '前端基于 Vite+ 与 npm Workspaces 共享 3D 滚轮舞台，并分别用 TanStack Query + Zustand 与 Redux Toolkit 实现双路线对照。',
    coverUrl: null,
    techStack: Object.freeze([
      'Java 25',
      'Spring Boot 4',
      'Modular Monolith',
      'React 19',
      'Vite+',
      'Liquibase',
      'Redis',
      'Cloud Run',
    ]),
    repoUrl: 'https://github.com/eneisyou/jaxp',
    demoUrl: 'https://eneisyou.me',
    highlight: true,
    displayOrder: 1,
  }),
  Object.freeze({
    id: 2,
    slug: 'digital-twin-engine',
    title: 'AI 面试数字分身引擎',
    subtitle: 'Spring AI Tool Calling + 模块契约直调编排',
    category: 'AI 工程',
    summary:
      '面向面试官的智能数字分身，支持进程内直调实时简历与访客契约、技术对比分析以及一键代发面试邀约。',
    content:
      '通过 spring/lib_common 公开模块契约接口在同进程内聚合简历与访客能力，拆分为 spring/svc_twin_vt（Java 25 虚拟线程 + ScopedValue + Spring 7 原生韧性）' +
      '与 spring/svc_twin_r4j（Resilience4j 容错四件套）两套对照实现，统一经托管 Redis 持久化多轮会话。',
    coverUrl: null,
    techStack: Object.freeze([
      'Spring AI 2.0',
      'ResumeModuleApi',
      'Resilience4j',
      'Virtual Threads',
    ]),
    repoUrl: 'https://github.com/eneisyou/jaxp',
    demoUrl: null,
    highlight: true,
    displayOrder: 2,
  }),
  Object.freeze({
    id: 3,
    slug: 'serverless-native-pipeline',
    title: 'Serverless 单容器双云交付流水线',
    subtitle: 'jaxp-mybatis (Cloud Run) & jaxp-jpa (FC 3.0)',
    category: '云原生',
    summary:
      '基于 Maven spring-boot:build-image 与 GitHub Actions 自动构建唯一 linux/amd64 容器镜像并同步部署至双云 Serverless 与托管数据底座。',
    content:
      '针对 Serverless 无状态与缩容至 0 特性设计了单连接池多 Schema 托管数据库、Redis Session 外置托管以及通过双云事件总线完成访客邀约可靠异步回调的完整工程方案，' +
      '同时提供 docker/Dockerfile.jvm 与 docker/Dockerfile.native 对照脚本。',
    coverUrl: null,
    techStack: Object.freeze([
      'Buildpacks',
      'Maven 3.10',
      'GitHub Actions',
      'Cloud Run',
      'FC 3.0',
      'PostgreSQL',
    ]),
    repoUrl: 'https://github.com/eneisyou/jaxp',
    demoUrl: null,
    highlight: false,
    displayOrder: 3,
  }),
]);

/**
 * 首屏简历聚合包本地离线常量，供 `ResumeRepository.loadResumeSnapshot` 断网兜底直接返回。
 *
 * @type {ResumeBundleDto}
 */
export const DEMO_BUNDLE = Object.freeze({
  profile: DEMO_PROFILE,
  experiences: DEMO_EXPERIENCES,
  skills: DEMO_SKILLS,
  projects: DEMO_PROJECTS,
});

/**
 * 本地离线统计报表常量，数值与上方 `DEMO_SKILLS` / `DEMO_PROJECTS` 严格保持一致。
 *
 * @type {ResumeAnalyticsDto}
 */
export const DEMO_ANALYTICS = Object.freeze({
  totalSkills: 4,
  totalProjects: 3,
  highlightedProjects: 2,
  categoryStats: Object.freeze([
    Object.freeze({
      category: 'Java / Spring',
      skillCount: 2,
      avgProficiency: 90.0,
      maxProficiency: 92,
    }),
    Object.freeze({
      category: 'React / Vite+',
      skillCount: 1,
      avgProficiency: 90.0,
      maxProficiency: 90,
    }),
    Object.freeze({
      category: 'Cloud & AI',
      skillCount: 1,
      avgProficiency: 85.0,
      maxProficiency: 85,
    }),
  ]),
});

/**
 * 本地初始项目点赞与浏览统计映射表（键为项目 `slug`）；仓储读取时会浅拷贝后再合并远端数据，避免污染静态基线。
 *
 * @type {Readonly<Record<string, ProjectLikeStatsDto>>}
 */
export const DEMO_INITIAL_PROJECT_STATS = Object.freeze({
  'jaxp-monorepo': Object.freeze({
    projectSlug: 'jaxp-monorepo',
    likeCount: 128,
    viewCount: 940,
  }),
  'digital-twin-engine': Object.freeze({
    projectSlug: 'digital-twin-engine',
    likeCount: 96,
    viewCount: 712,
  }),
  'serverless-native-pipeline': Object.freeze({
    projectSlug: 'serverless-native-pipeline',
    likeCount: 74,
    viewCount: 530,
  }),
});

/**
 * 本地初始公开访客留言墙数据（对齐后端 `002-seed-dev-visitor-data.yml`）。
 *
 * @type {readonly VisitorMessageDto[]}
 */
export const DEMO_VISITOR_MESSAGES = Object.freeze([
  Object.freeze({
    id: 1,
    visitorName: 'Kenji Sato',
    company: 'CloudScale Tech',
    role: 'Staff Backend Engineer',
    contact: null,
    messageType: 'INTERVIEW_INVITE',
    content:
      '黑青橙电影调色与 3D 滚轮叙事非常惊艳！我们正在招聘 Java 25 + React 19 全栈架构师，期待约个技术聊聊。',
    approved: true,
    createdAt: '2026-02-18T09:30:00Z',
  }),
  Object.freeze({
    id: 2,
    visitorName: '林致远',
    company: 'Nebula AI Lab',
    role: 'Engineering Manager',
    contact: null,
    messageType: 'GUESTBOOK',
    content:
      '四项目 Monorepo 模块化单体架构和 Spring AI 数字分身的工程化完成度很高，项目详情页的嵌套保活路由丝滑不闪屏。',
    approved: true,
    createdAt: '2026-03-04T14:15:00Z',
  }),
]);
