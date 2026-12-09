// =============================================================================
// 【文件定位】纯 Riverpod 应用声明式路由配置（fl_app_client_riverpod/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 路由装配（router/）。
// - 【作用与原理】
//   使用 `go_router` 配置首页 `/` 与项目详情 `/projects/:slug` 两条路径，并把它们放进同一个 `ShellRoute` 内。
//   这样用户在首页和某个项目详情之间来回切换时，外层的 `PortfolioShellPage` 及其左侧 28% 的 3D 舞台组件不会被销毁，
//   只有右侧内容面板平滑切换为项目详情视图，避免 3D 舞台重新加载和画面闪烁。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 的 `_FlspAppState.initState()` 调用 `createAppRouter(...)` 并长期持有返回值；
//   * 下游承载组件：`lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay`。
// - 【数据流向】
//   浏览器地址栏变化（或页面点击调用 `context.go('/projects/...')`）
//   ──▶ `GoRouter` 解析路径参数 `slug`
//   ──▶ `ShellRoute.builder` 把 `activeProjectSlug` 与详情子组件传给 `PortfolioShellPage` 刷新右侧面板。
// =============================================================================

import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../pages/portfolio_shell_page.dart';

// =============================================================================
// 【作用与原理】go_router ShellRoute 持久化外壳保活结构（切换项目详情不重绘左侧 3D 舞台）
// @startuml
// skinparam shadowing false
// component "ShellRoute\nPortfolioShellPage（常驻不销毁）" as Shell {
//   component "左侧 28% 3D 舞台\nNarrativeScrollController 进度保活" as Left3D
//   component "右侧 72% 面板\nAnimatedSwitcher 局部淡入淡出" as RightPanel
// }
// component "GoRoute '/'\nNoTransitionPage(SizedBox.shrink)" as Home
// component "GoRoute '/projects/:slug'\nProjectDetailRouteOverlay(slug)" as Detail
// Home -up-> RightPanel : detailChild = null（显示 01~04 四专栏）
// Detail -up-> RightPanel : detailChild = 详情视图（锁定外层滚轮）
// @enduml
// =============================================================================

// 【分区】声明式路由表工厂函数

/// 创建纯 Riverpod 应用的 `GoRouter` 路由表，支持在测试中传入 `initialLocation` 直接从项目详情页启动。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（`go_router` 常驻外壳路由）：在 `/` 与 `/projects/:slug` 之间跳转时
      // 保留外层 `PortfolioShellPage` 和左侧 3D 滚轮控制器，不让 3D 舞台重建闪烁。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用主外壳页面）：处于详情路径时把子组件传给右侧覆盖层，
          // 返回首页 `/` 时传 `null`，右侧面板恢复展示四个主专栏。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（`go_router` 无整页转场动画页）：关闭默认的整页切换动画，
            // 让右侧面板内部的 `AnimatedSwitcher` 独自负责柔和的局部淡入淡出。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：首页不需要详情子页面，用零开销组件占位。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（`go_router` 无整页转场动画页）：保持左侧 3D 舞台静止，仅由右侧详情区平滑显现。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用右侧详情页面）：直接订阅 `projectBySlugProvider(slug)` 渲染详情。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
