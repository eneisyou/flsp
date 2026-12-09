// =============================================================================
// 【文件定位】纯 Cubit 应用声明式路由装配（fl_app_client_cubit/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端路由层（router/），定义浏览器 URL 路径与页面组件之间的对应关系。
// - 【作用与原理】
//   配置 `/`（主 3D 滚轮展示页）和 `/projects/:slug`（右侧局域项目详情页）两条路径，
//   并把它们共同放在同一个 `ShellRoute` 下面：
//   当用户在作品列表和某个项目详情之间来回切换时，外层的 `PortfolioShellPage` 不会被销毁重建，
//   左侧 28% 的 3D 人物舞台与当前滚轮进度可以原封不动地保留下来，只有右侧面板平滑切换内容。
// - 【依赖来源】
//   * `createAppRouter(...)` 为纯工厂函数，不依赖 `get_it`，只接收可选的初始路径参数 `initialLocation`；
//   * 路由节点挂载的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 定义于 `lib/pages/portfolio_shell_page.dart`，
//     它们从父级 `MultiBlocProvider` 提供的 `BuildContext` 中读取三个 Cubit。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 中的 `_FlspAppState.initState()` 调用 `createAppRouter(...)` 并缓存实例；
//   * 路由触发方：`PortfolioShellPage` 调用 `context.go('/projects/${project.slug}')` 进入详情，
//     `ProjectDetailRouteOverlay` 调用 `context.go('/')` 返回主画布。
// - 【数据流向】
//   浏览器地址栏变化或调用 `context.go(...)` ──▶ `GoRouter` 解析路径参数 `slug`
//   ──▶ `ShellRoute.builder` 判断当前是否在 `/projects/:slug` 下
//   ──▶ 决定向 `PortfolioShellPage` 传入 `detailChild`（详情覆盖层）还是 `null`（恢复四专栏长卷）。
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

/// 创建纯 Cubit 应用唯一的 `GoRouter` 实例，允许测试传入任意 `initialLocation` 直达目标页面。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（go_router 常驻外框路由）：在 `/` 与 `/projects/:slug` 之间跳转时保持
      //   `PortfolioShellPage` 实例存活，避免左侧 3D 舞台重新初始化闪烁或丢失滚轮位置。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用 Cubit 页面组装组件）：处于详情路径时把子路由组件
          //   交给右侧面板覆盖展示，回到 `/` 时传 `null` 无缝恢复四专栏长卷。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（go_router 无默认转场动画页）：关闭整页默认推入动画，
            //   让切换动效全部交给 `PortfolioShellView` 内部的局部 `AnimatedSwitcher` 精细控制。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：首页不需要右侧详情覆盖层，零开销占位。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              // 路由模板声明了必填路径参数 `:slug`，匹配到本路由时 `pathParameters['slug']` 必然非空。
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（go_router 无默认转场动画页）：防止整页动画与右侧面板局部淡入叠加产生重影。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用项目详情组装组件）：按 `slug` 从 Cubit
                //   读取项目详情和点赞统计并交给共享的 `ScopedProjectDetailView` 渲染。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
