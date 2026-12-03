// =============================================================================
// 【L1 文件定位】纯 Riverpod 应用声明式路由装配（fl_app_client_riverpod/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 职责：配置 `/` 主 3D 叙事画布与 `/projects/:slug` 局域项目详情两条语义路由，并通过
//   `ShellRoute` 持久化外壳保证页面在列表与详情间切换时左侧 28% 3D 舞台永不卸载重建。
// - 上下游联动：
//   * 上游调用方：`lib/main.dart` 中的 `_FlspAppState.initState` 创建并持久化缓存本路由器；
//   * 下游承载组件：`PortfolioShellPage` 与基于 `projectBySlugProvider(slug)` 的 `ProjectDetailRouteOverlay`。
// =============================================================================

import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../pages/portfolio_shell_page.dart';

/// 创建纯 Riverpod 应用唯一的声明式 `GoRouter` 路由表，支持在测试中从任意深链路径启动。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（go_router 持久化外壳路由）：在 `/` 与 `/projects/:slug` 之间跳转时
      // 保持 `PortfolioShellPage` 及其内部 3D 滚轮控制器全程存活，避免舞台闪烁重载。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用极薄 Riverpod 胶水外壳组件）：当路径命中项目详情时把
          // 子路由传入右侧面板覆盖层，退回 `/` 时恢复显示四专栏杂志画廊。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（go_router 无转场动画页）：禁用整页默认路由转场，把精致的
            // 局域交叉淡变过渡交给 `PortfolioShellView` 内部的 `AnimatedSwitcher` 统一完成。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：主路径无需详情覆盖层，零绘制开销占位。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（go_router 无转场动画页）：只由右侧杂志面板呈现局部淡入动效。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用局域详情胶水组件）：直接消费 Family Provider
                // `projectBySlugProvider(slug)` 渲染共享 `ScopedProjectDetailView`。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
