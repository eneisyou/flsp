// =============================================================================
// 【L1 文件定位】纯 Bloc 应用声明式路由装配（fl_app_client_bloc/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 职责：配置全站两条核心语义路径（`/` 主 3D 叙事画布与 `/projects/:slug` 局域项目详情），
//   并把它们共同包裹在同一 `ShellRoute` 外壳内部，保证在列表与详情之间来回切换时左侧 28%
//   3D 舞台与滚轮阻尼控制器永不销毁重建。
// - 上下游联动：
//   * 上游调用方：`lib/main.dart` 中的 `_FlspAppState.initState` 一次性创建并缓存本路由实例；
//   * 下游承载组件：`PortfolioShellPage` 持久化外壳与 `ProjectDetailRouteOverlay` 局域详情覆盖层。
// =============================================================================

import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../pages/portfolio_shell_page.dart';

/// 创建纯 Bloc 应用唯一的声明式 `GoRouter` 路由表，支持在测试中指定任意深链起始地址。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（go_router 持久化外壳路由）：在 `/` 与 `/projects/:slug` 切换期间
      // 始终保持 `PortfolioShellPage` 存活，避免左侧 3D 舞台卸载闪烁或丢失叙事进度。
      ShellRoute(
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（本应用极薄 Bloc 胶水外壳组件）：当命中项目详情路由时把
          // 子路由注入右侧杂志面板，回到 `/` 时恢复展示四专栏长卷。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（go_router 无转场动画页）：关闭整页默认路由转场，把精致的
            // 局域淡入淡出过渡完全交由 `PortfolioShellView` 内部的 `AnimatedSwitcher` 统一控制。
            // 【Widget】SizedBox.shrink（Flutter 官方零尺寸占位组件）：主画布路由不需要额外详情覆盖层，
            // 使用零宽高占位节点满足子路由返回值契约且零绘制开销。
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage（go_router 无转场动画页）：禁用整页切换动画，让详情页只在右侧面板淡入。
              return NoTransitionPage<void>(
                // 【Widget】ProjectDetailRouteOverlay（本应用局域详情胶水组件）：按 `slug` 从 Bloc 中取出
                // 项目资料和实时点赞数并渲染共享的 `ScopedProjectDetailView`。
                child: ProjectDetailRouteOverlay(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
