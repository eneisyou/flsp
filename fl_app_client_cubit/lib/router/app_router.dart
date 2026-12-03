// =============================================================================
// 【L1 文件定位】纯 Cubit 应用声明式路由装配（fl_app_client_cubit/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 职责：配置 `/` 主 3D 叙事画布与 `/projects/:slug` 局域项目详情两条语义路由，并共同包裹在
//   `ShellRoute` 持久化外壳下，确保列表与详情切换期间左侧 28% 3D 舞台永不重建。
// - 上下游联动：
//   * 上游调用方：`lib/main.dart` 中的 `_FlspAppState.initState` 初始化并缓存本路由器；
//   * 下游承载组件：`PortfolioShellPage` 持久化外壳与 `ProjectDetailRouteOverlay` 局域详情覆盖层。
// =============================================================================

import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../pages/portfolio_shell_page.dart';

/// 创建纯 Cubit 应用唯一的声明式 `GoRouter` 路由表，支持在测试中指定任意初始路径。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（go_router 持久化外壳路由）：在 `/` 与 `/projects/:slug` 切换时保持
      // `PortfolioShellPage` 存活，避免左侧 3D 舞台重载闪烁或丢失当前滚轮进度。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用极薄 Cubit 胶水外壳组件）：在项目详情路径下把子路由
          // 传入右侧面板覆盖层，退回 `/` 时无缝切回四专栏长卷。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（go_router 无转场动画页）：关闭整页默认路由转场，把过渡动效
            // 统一交由 `PortfolioShellView` 内部的 `AnimatedSwitcher` 精细控制。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：主路径无需详情覆盖层，零开销占位。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（go_router 无转场动画页）：避免与右侧面板局部淡入动画叠加重影。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用局域详情胶水组件）：按 `slug` 从 Cubit 读取
                // 项目资料和点赞统计并渲染共享的 `ScopedProjectDetailView`。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
