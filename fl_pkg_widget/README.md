# fl_pkg_widget

`fl_pkg_widget` 是 `flsp`（个人动态 3D 简历网站）的前端共享 UI 设计系统与纯展示组件包，隶属于根目录 `pubspec.yaml` 管理的 5 包 Dart Pub Workspace。

## 包定位与边界规范

- **只做纯 UI 展示，严禁引入状态管理、路由与网络库**：本包仅依赖 `flutter`、`material_ui` 与纯 Dart 兄弟包 `da_pkg_common`，不依赖 Bloc、Cubit、Riverpod、`go_router`、`get_it` 或 `dio`。
- **单向数据流**：所有业务数据（`ResumeBundleDto`、`ResumeAnalyticsDto`、`VisitorMessageDto`、`ProjectLikeStatsDto`、`TwinChatEntry`）由上层应用以只读参数传入；所有用户交互（点击点赞、切换技能分类、提交访客留言、向 AI 分身提问、打开/关闭项目详情）均通过回调函数上报给外层应用处理。
- **三套前端应用 100% 共享界面**：`fl_app_client_bloc`、`fl_app_client_cubit` 与 `fl_app_client_riverpod` 三套控制变量应用全部直接渲染本包导出的同一套视图与 3D 舞台，保证视觉效果和交互行为完全一致，从而把对比焦点集中在状态管理架构本身。

## 对外导出模块一览

统一入口为 [`lib/fl_pkg_widget.dart`](./lib/fl_pkg_widget.dart)（外部应用严禁直接导入 `lib/src/` 下的内部源码）：

- **电影三色主题系统**（`lib/src/theme/flsp_theme.dart`）：`FlspThemeTokens`、`buildFlspTheme()`、`FlspThemeContextX`（`context.flspTokens`、`context.isMobileViewport`、`context.isTabletViewport`）。
- **四阶段 3D 叙事舞台与滚轮引擎**：
  - `lib/src/stage/narrative_scroll_controller.dart`：`NarrativeStage`、`NarrativeChapter`、`NarrativeScrollController`（支持桌面滚轮正倒放、顶栏快进跳转与内层列表滚动防冲突锁）。
  - `lib/src/stage/avatar_stage.dart`：`AvatarStageState`、`AvatarStageRenderer`、`ScrollytellingViewport`、`InteractiveStylizedAvatarStage`（7 层 Canvas 2.5D 实时引擎）与 `FrameSequenceAvatarStage`（预加载 `.webp` 序列帧引擎）。
- **基础设计系统组件**：
  - `lib/src/layout/responsive_container.dart`：`ResponsiveContainer`、`ResponsiveGrid`。
  - `lib/src/animation/fade_slide_entrance.dart`：`FadeSlideEntrance`。
  - `lib/src/components/glass_card.dart`：`GlassCard`。
  - `lib/src/components/editorial_column.dart`：`EditorialColumn`、`EditorialHairlineRow`、`FlspGlassSurface`。
  - `lib/src/components/resume_timeline_overlay.dart`：`ResumeTimelineOverlay`。
  - `lib/src/navbar/floating_capsule_navbar.dart`：`FloatingCapsuleNavbar`。
- **6 个共享业务视图**（`lib/src/views/`）：`PortfolioShellView`、`ProjectsSectionView`、`ScopedProjectDetailView`、`SkillsSectionView`、`VisitorSectionView`、`TwinChatSectionView`。
- **跨端自动化测试锚点**（`lib/src/testing/flsp_test_keys.dart`）：`FlspTestKeys`（统一提供 `ValueKey<String>`，供各包 Widget 测试与 `integration_test` 稳定定位控件）。

## 本地离线验证命令

在仓库根目录或本包目录执行以下命令（均与 `.github/workflows/put.yaml` 门禁一致）：

```bash
# 1. 代码格式检查（仓库根目录执行）
dart format --output=none --set-exit-if-changed fl_pkg_widget

# 2. 静态代码分析（仓库根目录执行）
dart analyze fl_pkg_widget

# 3. 组件与物理阻尼控制器单元测试（在 fl_pkg_widget/ 目录执行）
flutter test
```
