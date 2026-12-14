// =============================================================================
// 【文件定位】共享界面组件库的统一对外导出入口（fl_pkg_widget/lib/fl_pkg_widget.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 对外公共入口文件（Barrel File）。
// - 【作用与原理】
//   本文件集中把 `fl_pkg_widget/lib/src/` 下各个子模块的公开类、函数与扩展方法统一重新导出，
//   让外部三套客户端应用只需写一行 `import 'package:fl_pkg_widget/fl_pkg_widget.dart';`
//   就能拿到全套主题、3D 舞台、布局组件、共享业务视图与测试锚点，同时把各文件里的私有辅助类（下划线开头）
//   严格隐藏在包内部。
// - 【调用链路】
//   * 上游依赖：纯 Dart 数据层兄弟包 `da_pkg_common/lib/da_pkg_common.dart` 与 `material_ui`；
//   * 下游消费：
//     - `fl_app_client_bloc/lib/main.dart`、`fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`、
//       `fl_app_client_bloc/test/widget_test.dart`、`fl_app_client_bloc/integration_test/app_e2e_test.dart`；
//     - `fl_app_client_cubit/lib/main.dart`、`fl_app_client_cubit/lib/pages/portfolio_shell_page.dart`、
//       `fl_app_client_cubit/test/widget_test.dart`、`fl_app_client_cubit/integration_test/app_e2e_test.dart`；
//     - `fl_app_client_riverpod/lib/main.dart`、`fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`、
//       `fl_app_client_riverpod/test/widget_test.dart`、`fl_app_client_riverpod/integration_test/app_e2e_test.dart`；
//     - 本包测试入口 `fl_pkg_widget/test/fl_pkg_widget_test.dart`。
// - 【对比学习】
//   在前端工程里，本包负责把通用的视觉样式、布局和展示组件抽离成独立包，定位对应后端的公共自动装配包 `sp_lib_config`。
// - 【规则级别】《工程规范》 业务应用与测试只能导入本入口文件，严禁直接导入 `package:fl_pkg_widget/src/...` 下的内部文件。
// ==============================================================================

// 声明当前文件是一个 Dart 3 无名库入口（允许在 `library;` 顶部附加库级文档注释，且无需冗余命名）。
library;

// 【分区】显式入场动画组件
// 导出 `FadeSlideEntrance`（封装 AnimationController + FadeTransition + SlideTransition 的交错入场组件），
// 被 `scoped_project_detail_view.dart`、`skills_section_view.dart` 与 `fl_pkg_widget_test.dart` 消费。
export 'src/animation/fade_slide_entrance.dart';

// 【分区】杂志画廊与表面展示组件
// 导出 `EditorialColumn`、`EditorialHairlineRow` 与 `FlspGlassSurface`（Stage 4 专栏壳、细分割线悬停行与轻量静态深青玻璃底板），
// 被 `projects_section_view.dart`、`skills_section_view.dart`、`visitor_section_view.dart`、`twin_chat_section_view.dart` 消费。
export 'src/components/editorial_column.dart';
// 导出 `GlassCard`（带桌面端悬停微缩放与暖橙光晕的磨砂玻璃交互卡片），
// 被 `scoped_project_detail_view.dart`、`skills_section_view.dart`、`visitor_section_view.dart` 与 `fl_pkg_widget_test.dart` 消费。
export 'src/components/glass_card.dart';
// 导出 `ResumeTimelineOverlay`（Stage 2 悬浮无卡片履历时间线叠层），被 `portfolio_shell_view.dart` 消费。
export 'src/components/resume_timeline_overlay.dart';

// 【分区】容器级响应式布局组件
// 导出 `ResponsiveContainer`（限宽居中阅读容器）与 `ResponsiveGrid`（基于真实父容器宽度的自适应多列栅格），
// 被 `scoped_project_detail_view.dart`、`skills_section_view.dart` 与 `fl_pkg_widget_test.dart` 消费。
export 'src/layout/responsive_container.dart';

// 【分区】全局常驻悬浮导航栏
// 导出 `FloatingCapsuleNavbar`（桌面完整胶囊 + 移动端折叠菜单顶栏），被 `portfolio_shell_view.dart` 与 `fl_pkg_widget_test.dart` 消费。
export 'src/navbar/floating_capsule_navbar.dart';

// 【分区】3D 叙事舞台核心组件
// 导出 `AvatarStageState`、`AvatarStageRenderer`、`ScrollytellingViewport`、`InteractiveStylizedAvatarStage`、
// `FrameSequenceAvatarStage` 与 `FrameSequencePainter`，被 `portfolio_shell_view.dart` 使用并预留给未来接入真 3D 渲染引擎。
export 'src/stage/avatar_stage.dart';
// 导出 `NarrativeStage`、`NarrativeChapter` 与 `NarrativeScrollController`，
// 驱动全视口四阶段 3D 滚轮正倒放、顶栏章节平滑飞行与内层列表滚动防冲突锁。
export 'src/stage/narrative_scroll_controller.dart';

// 【分区】跨端自动化测试定位锚点
// 导出 `FlspTestKeys`，集中提供全站所有交互控件的 `ValueKey<String>`，
// 供 `fl_pkg_widget/test/fl_pkg_widget_test.dart` 及三套客户端应用的 Widget 测试与 `integration_test/app_e2e_test.dart` 稳定查找控件。
export 'src/testing/flsp_test_keys.dart';

// 【分区】黑·青·橙电影配色主题
// 导出 `FlspThemeTokens`、`buildFlspTheme()` 与 `FlspThemeContextX`，
// 供三套客户端应用 `lib/main.dart` 挂载全局 `MaterialApp.theme`，以及全部组件通过 `context.flspTokens` 读取配色令牌。
export 'src/theme/flsp_theme.dart';

// 【分区】不依赖具体状态管理库的 6 个共享业务视图
// 导出 `PortfolioShellView`（全视口四阶段 3D 叙事总外壳），供三套前端应用的 `lib/pages/portfolio_shell_page.dart` 直接挂载。
export 'src/views/portfolio_shell_view.dart';
// 导出 `ProjectsSectionView`（Stage 4「01 精选项目」专栏视图）。
export 'src/views/projects_section_view.dart';
// 导出 `ScopedProjectDetailView`（右侧面板局域项目深度详情视图），供 `PortfolioShellView` 及三套应用的 `go_router` 子路由页挂载。
export 'src/views/scoped_project_detail_view.dart';
// 导出 `SkillsSectionView`（Stage 4「02 技术栈与架构」专栏视图）。
export 'src/views/skills_section_view.dart';
// 导出 `TwinChatSectionView`（Stage 4「04 AI 数字分身」实时对话专栏视图）。
export 'src/views/twin_chat_section_view.dart';
// 导出 `VisitorSectionView`（Stage 4「03 访客留言与邀约」表单与留言墙专栏视图）。
export 'src/views/visitor_section_view.dart';
