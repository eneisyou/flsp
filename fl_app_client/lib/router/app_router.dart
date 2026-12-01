// =============================================================================
// 【L1 文件定位】声明式 Web 路由表与持久化 `ShellRoute` 装配（fl_app_client/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 职责：定义全站仅有的 2 条语义路由（`/` 主叙事画布与 `/projects/:slug` 局域项目详情），
//   并将它们共同包裹在同一 `ShellRoute` 外壳下，实现“左侧 28% 3D 舞台零重建 + 右侧 72%
//   面板原地切换详情 + 浏览器地址栏真实变化”的电影级 SPA 交互体验。
// - 上下游引用：
//   * 上游调用：由 `lib/main.dart` 中 `_FlspAppState.initState` 创建并缓存，传给 `MaterialApp.router`；
//   * 下游装配：持久化外壳 `PortfolioShellPage`（`lib/pages/portfolio_shell_page.dart`）与
//     子路由详情页 `ScopedProjectDetailView`（`lib/pages/widgets/scoped_project_detail_view.dart`）；
//   * 对应后端对照：`/projects/:slug` 路由参数 `slug` 直接对应 `sp_svc_resume` 数据库 `t_project.slug` 业务主键。
// - 架构取舍说明：
//   1) 为何选 `ShellRoute` 而非平级 `GoRoute`？
//      若 `/` 与 `/projects/:slug` 平级，跳转时会销毁重建整棵页面树，导致 3D `AvatarStage` 闪烁重载、
//      鼠标追踪与滚轮进度全丢；包裹于 `ShellRoute` 后外壳永不销毁，仅替换 `child` 并由 `AnimatedSwitcher` 丝滑过渡！
//   2) 为何手写 `GoRouter` 而未引入 `go_router_builder`（`@TypedGoRoute`）？
//      [取舍] 在 Dart 3.14 环境下，`go_router_builder ^2.9` 依赖旧版 `analyzer < 8`，与 SDK 自带 `flutter_test`
//      冲突；手写清晰路由表既零依赖冲突，也免除了额外 `.g.dart` 构建耗时。
// =============================================================================

import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../pages/portfolio_shell_page.dart';
import '../pages/widgets/scoped_project_detail_view.dart';

/// 构建全站唯一的声明式 `GoRouter` 实例。
///
/// 参数 `initialLocation` 默认为 `'/'`，允许测试或深链入口直接从 `'/projects/:slug'` 启动。
GoRouter createAppRouter({String initialLocation = '/'}) {
  return GoRouter(
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（go_router 持久化外壳路由）
      // - 原理：为下属子路由提供独立嵌套 `Navigator`，当路径在 `/` 与 `/projects/:slug` 之间切换时，
      //   `ShellRoute.builder` 返回的外壳组件保持同一 Element/State 实例不被卸载，仅变更传入的 `child`。
      // - 选型对比：[强制] 相比普通平级 `GoRoute`，唯有 `ShellRoute` 能保证左侧 28% 3D 舞台与滚轮状态常驻不闪烁。
      ShellRoute(
        // 【原理】`child` 为当前命中的子路由 Widget（`/` 时为空占位 `SizedBox.shrink`，`/projects/:slug` 时为详情页）
        builder: (context, state, child) {
          final slug = state.pathParameters['slug'];
          final isDetail =
              state.uri.path.startsWith('/projects/') && slug != null;
          // 【Widget】PortfolioShellPage（自定义全视口 3D 持久化外壳组件）
          // - 原理：常驻承载底层 3D 舞台、Stage 1/2 悬浮层、Stage 4 杂志滑动面板与顶部胶囊导航栏，
          //   通过 `detailChild` 是否非空决定右侧 72% 面板展示 4 专栏还是项目详情页。
          return PortfolioShellPage(
            activeProjectSlug: isDetail ? slug : null,
            detailChild: isDetail ? child : null,
          );
        },
        routes: <RouteBase>[
          // 主画布路由：展示四阶段 3D 叙事与 4 专栏杂志面板
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（go_router 无转场动画页）
            // - 原理：禁用路由层的默认整页淡入/滑动转场动画，将精细的局部淡入淡出完全交给右侧面板内的
            //   `AnimatedSwitcher` 接管，避免路由层与面板层出现双重叠影动画。[取舍]
            // 【Widget】child（`NoTransitionPage.child`）：`/` 路由下详情槽为空，交给下方 `SizedBox.shrink` 零开销占位。
            // 【Widget】SizedBox.shrink（官方零尺寸占位组件）
            // - 原理：生成 `0x0` 约束的轻量 RenderBox，是 Flutter 表示“空占位节点”的惯用写法，比 `Container()` 省去额外装饰开销。[规范]
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          // 局域项目详情深链路由：支持浏览器地址栏复制分享与原生后退键返回
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder: (context, state) {
              final slug = state.pathParameters['slug']!;
              // 【Widget】NoTransitionPage：关闭路由级整页转场，交由外壳右侧面板 `AnimatedSwitcher` 统一过渡
              return NoTransitionPage<void>(
                // 【Widget】child（`NoTransitionPage.child`）：作为 `ShellRoute` 的 `child` 参数注入 `PortfolioShellPage.detailChild`
                // 【Widget】ScopedProjectDetailView（自定义局域项目详情组件）
                // - 原理：根据路径参数 `slug` 从 `ResumeBloc` 与 `VisitorCubit` 取出对应项目架构详述与实时点赞数，
                //   严格渲染于右侧 72% 面板内部并触发外层滚轮锁。
                child: ScopedProjectDetailView(slug: slug),
              );
            },
          ),
        ],
      ),
    ],
  );
}
