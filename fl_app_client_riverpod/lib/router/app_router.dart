// =============================================================================
// 【文件定位】纯 Riverpod 应用声明式路由配置（fl_app_client_riverpod/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 路由装配（`router/`）。
// - 【作用与原理】
//   使用 `go_router` 配置首页 `/` 与项目详情 `/projects/:slug` 两条路径，并将它们收进同一个 `ShellRoute` 内：
//   当用户在首页与具体项目详情页之间来回切换时，外层 `PortfolioShellPage` 及其左侧 28% 的 3D 舞台与
//   `NarrativeScrollController` 滚轮进度都会完整保活不被销毁，仅右侧 72% 面板原地通过 `AnimatedSwitcher` 切换详情视图，
//   彻底消除 3D 舞台重建和画面闪烁。
// - 【依赖来源与调用链路】
//   * 上游调用方：`fl_app_client_riverpod/lib/main.dart` 的 `_FlspAppState.initState()` 调用 `createAppRouter(...)` 并长期持有返回值；
//   * 下游承载组件：`fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay`；
//   * 测试覆盖：`fl_app_client_riverpod/test/widget_test.dart` 通过 `FlspApp(initialLocation: '/projects/flsp-monorepo')` 验证详情深链与返回 `/` 路由。
// - 【数据流向】
//   浏览器地址栏变化（或页面调用 `context.go('/projects/...')` / `context.go('/')`）
//   ──▶ `GoRouter` 解析路径参数 `slug`
//   ──▶ `ShellRoute.builder` 将 `activeProjectSlug` 与详情子组件传给 `PortfolioShellPage` 刷新右侧面板。
// =============================================================================

// 引入声明式路由库，提供 `GoRouter`、`ShellRoute`、`GoRoute`、`NoTransitionPage` 与 `RouteBase`。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供首页占位零开销组件 `SizedBox.shrink`。
import 'package:material_ui/material_ui.dart';

// 引入本应用外壳页面 `PortfolioShellPage` 与右侧项目详情路由覆盖层 `ProjectDetailRouteOverlay`。
import '../pages/portfolio_shell_page.dart';

/*
【作用与原理】go_router ShellRoute 持久化外壳保活结构（切换项目详情不重绘左侧 3D 舞台）
@startuml
skinparam shadowing false
component "ShellRoute\nPortfolioShellPage（常驻不销毁）" as Shell {
  component "左侧 28% 3D 舞台\nNarrativeScrollController 进度保活" as Left3D
  component "右侧 72% 面板\nAnimatedSwitcher 局部淡入淡出" as RightPanel
}
component "GoRoute '/'\nNoTransitionPage(SizedBox.shrink)" as Home
component "GoRoute '/projects/:slug'\nProjectDetailRouteOverlay(slug)" as Detail
Home -up-> RightPanel : detailChild = null（显示 01~04 四专栏）
Detail -up-> RightPanel : detailChild = 详情视图（锁定外层滚轮）
@enduml
*/

// 【分区】声明式路由表工厂函数

/// 创建纯 Riverpod 应用的 `GoRouter` 路由表，支持在测试中传入 `initialLocation` 直接从项目详情路径启动。
GoRouter createAppRouter({
  // 路由器启动时的初始路径（默认 `'/'` 首页；由 `FlspApp.initialLocation` 透传而来）。
  String initialLocation = '/',
}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（`go_router` 常驻外壳路由）：在 `/` 与 `/projects/:slug` 之间跳转时
      // 保留外层 `PortfolioShellPage` 实例和左侧 3D 滚轮控制器，仅把子路由页面通过 `child` 参数交给右侧面板切换。
      ShellRoute(
        builder:
            (
              // 当前路由构建上下文，由 `ShellRoute` 传入。
              context,
              // 当前匹配到的路由状态快照，从中读取 `uri.path` 与路径参数 `pathParameters['slug']`。
              state,
              // 当前命中的子路由页面组件（`/` 时为 `SizedBox.shrink`，`/projects/:slug` 时为 `ProjectDetailRouteOverlay`）。
              child,
            ) {
              final slug = state.pathParameters['slug'];
              // 仅当路径匹配 `/projects/...` 且携带非空 `slug` 参数时，判定当前处于项目详情展开态。
              final isDetail =
                  state.uri.path.startsWith('/projects/') && slug != null;
              // 【Widget】PortfolioShellPage（本应用主外壳页面）：处于详情路径时把 `child` 传入右侧覆盖层，
              // 返回首页 `/` 时传 `null`，右侧面板恢复展示 01~04 四个主专栏。
              return PortfolioShellPage(
                activeProjectSlug: isDetail ? slug : null,
                detailChild: isDetail ? child : null,
              );
            },
        routes: <RouteBase>[
          // 首页路由 `/`：仅占位于 `ShellRoute` 下方，真正的四专栏内容由常驻外壳 `PortfolioShellPage` 内部绘制。
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（`go_router` 无整页转场动画页）：关闭默认整页转场动画，
            // 让右侧面板内部的 `AnimatedSwitcher` 独自负责 280ms 局部淡入淡出。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：首页无需独立详情子页面，用编译期零开销空盒占位。
            pageBuilder: (
              // 路由页面构建上下文，由 `GoRoute` 传入。
              context,
              // 当前首页路由状态快照，由 `GoRoute` 传入。
              state,
            ) => const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          // 局域项目详情路由 `/projects/:slug`：提取 URL 中的项目标识 `slug` 并挂载右侧详情视图。
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder:
                (
                  // 路由页面构建上下文，由 `GoRoute` 传入。
                  context,
                  // 当前详情路由状态快照，其 `pathParameters['slug']` 必然非空（由路径模板 `:slug` 保证）。
                  state,
                ) {
                  final slug = state.pathParameters['slug']!;
                  // 【Widget】NoTransitionPage（`go_router` 无整页转场动画页）：保持左侧 3D 舞台静止，仅由右侧详情区平滑淡入。
                  return NoTransitionPage<void>(
                    // 【Widget】ProjectDetailRouteOverlay（本应用右侧详情页面）：订阅 `projectBySlugProvider(slug)` 渲染项目深度详情。
                    child: ProjectDetailRouteOverlay(slug: slug),
                  );
                },
          ),
        ],
      ),
    ],
  );
}
