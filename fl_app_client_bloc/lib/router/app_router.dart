// =============================================================================
// 【文件定位】纯 Bloc 应用声明式路由表（fl_app_client_bloc/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 路由导航层（`router/`）。
// - 【作用与原理】
//   定义全站两条核心地址：`/`（主 3D 滚轮叙事页面）和 `/projects/:slug`（右侧局域项目详情页面）。
//   两条子路由收进同一个 `ShellRoute` 内部：在作品列表与项目详情间来回切换时，
//   外层 `PortfolioShellPage` 及其左侧 28% 的 3D 人物舞台和滚轮进度得以完整保活，仅右侧 72% 面板原地淡入淡出切换。
// - 【依赖来源与调用链路】
//   * 上游调用方：`fl_app_client_bloc/lib/main.dart` 中的 `_FlspAppState.initState` 一次性调用 `createAppRouter(...)` 并缓存；
//   * 下游承载组件：`fl_app_client_bloc/lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay`；
//   * 测试覆盖：`fl_app_client_bloc/test/widget_test.dart` 通过 `FlspApp(initialLocation: '/projects/flsp-monorepo')` 验证深链与返回 `/` 路由。
// - 【数据流向】
//   浏览器地址栏变化（或页面调用 `context.go('/projects/:slug')` / `context.go('/')`）
//   ──▶ `GoRouter` 解析路径参数 `slug`
//   ──▶ `ShellRoute` 保持 `PortfolioShellPage` 存活，并将 `ProjectDetailRouteOverlay(slug: slug)` 传入右侧面板原地展示。
// =============================================================================

// 引入声明式路由库，提供 `GoRouter`、`ShellRoute`、`GoRoute`、`NoTransitionPage` 与 `RouteBase`。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供首页空占位组件 `SizedBox.shrink`。
import 'package:material_ui/material_ui.dart';

// 引入本应用常驻外壳页面 `PortfolioShellPage` 与右侧项目详情连接页面 `ProjectDetailRouteOverlay`。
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

/// 创建纯 Bloc 应用唯一的声明式 `GoRouter` 路由表，支持在测试中传入任意初始直链地址。
GoRouter createAppRouter({
  // 路由器启动时的初始路径（默认 `'/'` 首页；由 `FlspApp.initialLocation` 透传而来）。
  String initialLocation = '/',
}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（`go_router` 常驻外框路由）：在 `/` 与 `/projects/:slug` 切换期间
      // 始终保留 `PortfolioShellPage` 实例不销毁，避免左侧 3D 舞台重建闪烁或丢失当前滚轮位置。
      ShellRoute(
        builder:
            (
              // 当前路由构建上下文，由 `ShellRoute` 传入。
              context,
              // 当前命中的路由状态快照，用于读取 `uri.path` 和路径参数 `pathParameters['slug']`。
              state,
              // 当前命中的子路由页面组件（`/` 时为 `SizedBox.shrink`，`/projects/:slug` 时为 `ProjectDetailRouteOverlay`）。
              child,
            ) {
              final slug = state.pathParameters['slug'];
              final isDetail =
                  state.uri.path.startsWith('/projects/') && slug != null;
              // 【Widget】PortfolioShellPage（本应用页面连接组件）：命中项目详情路径时将 `child` 传入右侧面板；
              // 回到 `/` 时传入 `null`，恢复展示 01~04 四栏长卷内容。
              return PortfolioShellPage(
                activeProjectSlug: isDetail ? slug : null,
                detailChild: isDetail ? child : null,
              );
            },
        routes: <RouteBase>[
          // 首页路由 `/`：真正的四栏画廊由外层 `PortfolioShellPage` 渲染，子路由仅以零开销占位满足 `ShellRoute` 结构要求。
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（`go_router` 无默认转场页面）：关闭整页默认切换动画，让右侧 `AnimatedSwitcher` 负责局部淡入淡出。
            // 【Widget】SizedBox.shrink（Flutter 官方零宽高占位组件）：首页无需右侧详情覆盖层，用零尺寸组件占位。
            pageBuilder: (
              // 路由页面构建上下文，由 `GoRoute` 传入。
              context,
              // 当前首页路由状态快照，由 `GoRoute` 传入。
              state,
            ) => const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          // 局域项目详情路由 `/projects/:slug`：提取 URL 路径参数 `slug` 并挂载右侧详情连接页。
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder:
                (
                  // 路由页面构建上下文，由 `GoRoute` 传入。
                  context,
                  // 当前详情路由状态快照，其 `pathParameters['slug']` 必然非空。
                  state,
                ) {
                  final slug = state.pathParameters['slug']!;
                  // 【Widget】NoTransitionPage（`go_router` 无默认转场页面）：禁用整页转场，让详情仅在右侧面板局部淡入。
                  return NoTransitionPage<void>(
                    // 【Widget】ProjectDetailRouteOverlay（本应用项目详情连接组件）：按 `slug` 从 Bloc 读取项目资料和实时点赞数。
                    child: ProjectDetailRouteOverlay(slug: slug),
                  );
                },
          ),
        ],
      ),
    ],
  );
}
