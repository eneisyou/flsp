/// 【L1 文件定位】`fl_pkg_widget` 对外公共桶文件（Barrel File）
///
/// - 职责：作为前端 UI 设计系统、3D 叙事引擎与零状态管理依赖共享业务视图包的唯一对外导出入口，
///   集中暴露黑·青·橙视觉 Token、响应式布局容器、显式/隐式双范式动效组件、悬浮胶囊顶栏、
///   四阶段滚轮状态机、双引擎解耦 `AvatarStage` 以及全部 6 个共享展示业务视图，彻底屏蔽
///   `lib/src/` 内部实现细节与私有辅助组件。
/// - 上下游联动：
///   * 上游依赖：`da_pkg_common`（消费全量不可变 DTO、`DemoResumeData` 与 `TwinChatEntry`）与 `material_ui`；
///   * 下游消费方：Bloc、Cubit、Riverpod 三套前端应用统一通过 `import 'package:fl_pkg_widget/fl_pkg_widget.dart';`
///     复用同一套 3D 叙事界面与四专栏视图，实现零界面重复；
///   * 后端对称：本包在前端生态中的角色对称于后端的 `sp_lib_config`（框架增强基座）。
/// - 架构规范：[Dart/Flutter 包封装规范] 严禁业务应用直接 import `lib/src/` 内部文件。
library;

// 【导出分组 1 · 显式动画标杆】AnimationController + FadeTransition/SlideTransition 交错浮现入场
export 'src/animation/fade_slide_entrance.dart';

// 【导出分组 2 · 杂志画廊与磨砂表面】Stage 4 专栏骨架、悬停分割线列表行、磨砂玻璃卡片、Stage 2 无卡片时间线
export 'src/components/editorial_column.dart';
export 'src/components/glass_card.dart';
export 'src/components/resume_timeline_overlay.dart';

// 【导出分组 3 · 容器级响应式布局】基于 LayoutBuilder 的最大阅读宽度容器与防溢出自适应 Wrap 栅格
export 'src/layout/responsive_container.dart';

// 【导出分组 4 · 全局常驻悬浮顶栏】青->橙流光描边 + BackdropFilter 毛玻璃胶囊导航栏
export 'src/navbar/floating_capsule_navbar.dart';

// 【导出分组 5 · 3D 叙事核心引擎】双引擎解耦 AvatarStage 舞台 + 单轴阻尼与 Animated Scrub Jump 滚轮状态机
export 'src/stage/avatar_stage.dart';
export 'src/stage/narrative_scroll_controller.dart';

// 【导出分组 6 · 黑青橙电影视觉基座】Material 3 ThemeExtension Design Tokens 与 BuildContext 扩展语法糖
export 'src/theme/flsp_theme.dart';

// 【导出分组 7 · 零状态管理依赖共享业务视图】供 Bloc / Cubit / Riverpod 三端 100% 复用的完整展示界面
export 'src/views/portfolio_shell_view.dart';
export 'src/views/projects_section_view.dart';
export 'src/views/scoped_project_detail_view.dart';
export 'src/views/skills_section_view.dart';
export 'src/views/twin_chat_section_view.dart';
export 'src/views/visitor_section_view.dart';
