// =============================================================================
// 【文件定位】共享界面组件库的统一对外导出入口（fl_pkg_widget/lib/fl_pkg_widget.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 对外公共入口文件（Barrel File）。
// - 【作用与原理】
//   本文件集中导出黑·青·橙配色主题、响应式容器、显式与隐式动画组件、悬浮胶囊导航栏、
//   四阶段滚动控制器、双引擎 3D 人物舞台以及全部 6 个共享业务展示视图，让外部应用只需写一条
//   `import 'package:fl_pkg_widget/fl_pkg_widget.dart';` 就能拿到全部公开界面组件，同时把
//   `lib/src/` 下的内部细节和私有辅助类隔离在包内。
// - 【调用链路】
//   * 上游依赖：`da_pkg_common`（提供只读业务数据模型、`DemoResumeData` 和 `TwinChatEntry`）与 `material_ui`；
//   * 下游消费方：`fl_app_client_bloc`、`fl_app_client_cubit`、`fl_app_client_riverpod` 三套前端应用
//     共用本入口导出的所有界面组件，保证视觉和交互完全一致且无需复制页面代码。
// - 【对比学习】
//   在前端工程里，本包负责把通用的视觉样式、布局和展示组件抽离成独立包，定位类似于后端的公共配置包 `sp_lib_config`。
// - 【规则级别】[工程规范] 业务应用只能引入本入口文件，严禁直接引用 `lib/src/` 目录下的内部源码文件。
// =============================================================================
library;

// 【分区】显式入场动画组件：使用 AnimationController 驱动透明度与位移交错浮现
export 'src/animation/fade_slide_entrance.dart';

// 【分区】杂志画廊与表面展示组件：Stage 4 专栏布局、悬停列表行、磨砂玻璃卡片与 Stage 2 无卡片时间线
export 'src/components/editorial_column.dart';
export 'src/components/glass_card.dart';
export 'src/components/resume_timeline_overlay.dart';

// 【分区】容器级响应式布局组件：基于父容器真实宽度的最大阅读宽度容器与防溢出多列流式栅格
export 'src/layout/responsive_container.dart';

// 【分区】全局常驻悬浮导航栏：青色到橙色渐变的毛玻璃胶囊顶栏
export 'src/navbar/floating_capsule_navbar.dart';

// 【分区】3D 叙事舞台核心组件：支持外部引擎接入的 AvatarStage 舞台与四阶段阻尼滚动控制器
export 'src/stage/avatar_stage.dart';
export 'src/stage/narrative_scroll_controller.dart';

// 【分区】跨端自动化测试定位锚点：集中声明所有交互控件的 ValueKey，避免测试依赖易变中文文案
export 'src/testing/flsp_test_keys.dart';

// 【分区】黑·青·橙电影配色主题：Material 3 主题扩展令牌与 BuildContext 便捷扩展方法
export 'src/theme/flsp_theme.dart';

// 【分区】不依赖具体状态管理库的共享业务视图：供 Bloc、Cubit、Riverpod 三套前端应用直接复用的展示页面
export 'src/views/portfolio_shell_view.dart';
export 'src/views/projects_section_view.dart';
export 'src/views/scoped_project_detail_view.dart';
export 'src/views/skills_section_view.dart';
export 'src/views/twin_chat_section_view.dart';
export 'src/views/visitor_section_view.dart';
