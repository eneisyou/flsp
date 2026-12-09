// =============================================================================
// 【文件定位】纯 Bloc 应用声明式路由表（fl_app_client_bloc/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端路由导航层（router/）。
// - 【作用与原理】
//   定义全站两条核心地址：`/`（主 3D 滚轮叙事页面）和 `/projects/:slug`（右侧局域项目详情页面）。
//   两条子路由都放在同一个 `ShellRoute` 内部，这样在作品列表与项目详情之间来回切换时，
//   外层的 `PortfolioShellPage` 不会被销毁重建，左侧 28% 区域的 3D 人物舞台和滚轮进度得以完整保留。
// - 【依赖来源】
//   * 依赖 `package:go_router` 提供的 `GoRouter`、`ShellRoute`、`GoRoute`、`NoTransitionPage`；
//   * 依赖本应用 `lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay`。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 中的 `_FlspAppState.initState` 一次性调用 `createAppRouter(...)` 并缓存结果；
//   * 下游承载组件：`PortfolioShellPage`（常驻主框架）与 `ProjectDetailRouteOverlay`（项目详情子页面）。
// - 【数据流向】
//   浏览器地址栏变化（或页面调用 `context.go('/projects/:slug')`）
//   ──▶ `GoRouter` 解析路径参数 `slug`
//   ──▶ `ShellRoute` 保持 `PortfolioShellPage` 存活，并把 `ProjectDetailRouteOverlay(slug: slug)`
//       作为 `detailChild` 传给右侧面板原地淡入展示。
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

/// 创建纯 Bloc 应用唯一的声明式 `GoRouter` 路由表，支持在测试中传入任意初始直链地址。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（`go_router` 常驻外框路由）：在 `/` 与 `/projects/:slug` 切换期间
      // 始终保留 `PortfolioShellPage` 实例不销毁，防止左侧 3D 舞台闪烁或丢失当前滚轮位置。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用页面连接组件）：命中项目详情路径时把子路由页面
          // 塞进右侧杂志面板；回到 `/` 时传入 `null`，恢复显示四栏长卷内容。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（`go_router` 无默认转场页面）：关闭整页默认切换动画，
            // 让右侧面板内部的 `AnimatedSwitcher` 负责局部柔和淡入淡出。
            // 【Widget】SizedBox.shrink（Flutter 官方零宽高占位组件）：首页不需要右侧详情覆盖层，
            // 用零尺寸占位满足子路由返回值要求且几乎没有绘制成本。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（`go_router` 无默认转场页面）：禁掉整页切换动效，让详情只在右侧淡入。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用项目详情连接组件）：按 `slug` 从 Bloc 读取
                // 对应项目的资料和实时点赞数，交给共享组件 `ScopedProjectDetailView` 渲染。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
