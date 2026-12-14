// =============================================================================
// 【文件定位】纯 Cubit 应用声明式路由装配（fl_app_client_cubit/lib/router/app_router.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端路由层（lib/router/），声明浏览器 URL 路径与页面组件之间的映射关系。
// - 【作用与原理】
//   通过 `go_router` 的 `ShellRoute` 持久化外壳路由同时托管 `/`（首页 3D 叙事四专栏）与
//   `/projects/:slug`（右侧局域项目详情覆盖层）两条子路由：
//   当用户在作品列表和任意项目详情之间跳转时，外层的 `PortfolioShellPage` 实例始终存活不被销毁，
//   从而保持左侧 28% 的 3D 人物舞台和当前滚轮进度原位不动，仅由右侧 72% 面板通过 `AnimatedSwitcher`
//   局部淡入淡出切换展示内容。
// - 【依赖来源】
//   * `createAppRouter(...)` 为纯工厂函数，不依赖 `get_it`，仅接收可选的初始路由路径 `initialLocation`；
//   * 子路由挂载的 `PortfolioShellPage` 与 `ProjectDetailRouteOverlay` 定义于
//     `fl_app_client_cubit/lib/pages/portfolio_shell_page.dart`，两者从根部 `MultiBlocProvider`
//     （定义于 `fl_app_client_cubit/lib/main.dart`）提供的 `BuildContext` 读取三个 Cubit。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/main.dart` 中 `_FlspAppState.initState()` 调用一次并缓存实例；
//   * 路由触发方：`PortfolioShellPage` 调用 `context.go('/projects/${project.slug}')` 进入项目详情，
//     `ProjectDetailRouteOverlay` 调用 `context.go('/')` 返回主长卷。
// - 【数据流向】
//   浏览器地址栏输入 / 历史记录前进后退 / 页面调用 `context.go(...)`
//   ──▶ `GoRouter` 匹配子路由并提取路径参数 `slug`
//   ──▶ `ShellRoute.builder` 判断当前路径是否位于 `/projects/:slug`
//   ──▶ 向 `PortfolioShellPage` 传入 `detailChild`（显示项目详情并锁定外层滚轮）或 `null`（恢复四专栏）。
// =============================================================================

// 引入 `go_router` 声明式路由包，提供 `GoRouter`、`RouteBase`、`ShellRoute`、`GoRoute`、`NoTransitionPage`。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，此处使用零尺寸占位组件 `SizedBox.shrink()`。
import 'package:material_ui/material_ui.dart';

// 引入本应用的常驻主外壳页面与右侧项目详情覆盖层组装组件（`fl_app_client_cubit/lib/pages/portfolio_shell_page.dart`）。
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

/// 创建纯 Cubit 应用唯一的 `GoRouter` 实例；支持测试通过 `initialLocation` 直接从指定深链启动。
GoRouter createAppRouter({
  // 应用首次渲染时的初始路由路径；来自 `fl_app_client_cubit/lib/main.dart` 的 `FlspApp.initialLocation`，默认 `'/'`。
  String initialLocation = '/',
}) {
  // 构造并返回包含单一持久化 `ShellRoute` 及两条子路由的声明式路由配置。
  return GoRouter(
    // 指定路由器启动后的首个目标路径（例如 `'/'` 或测试传入的 `'/projects/flsp-monorepo'`）。
    initialLocation: initialLocation,
    routes: <RouteBase>[
      // 【Widget】ShellRoute（来自 `package:go_router`）：
      //   常驻外壳路由；在 `/` 与 `/projects/:slug` 之间来回切换时保持 `PortfolioShellPage` 状态存活，
      //   避免左侧 3D 舞台重建闪烁或丢失 `NarrativeScrollController` 的当前章节滚动位置。
      ShellRoute(
        builder:
            (
              // `GoRouter` 为当前外壳路由分配的上下文对象，用于向下查找父级 `MultiBlocProvider`。
              context,
              // 当前命中的路由状态对象，携带完整解析后的 `uri` 与路径参数表 `pathParameters`。
              state,
              // 当前匹配子路由构建出的子组件（`/` 对应 `SizedBox.shrink`，`/projects/:slug` 对应 `ProjectDetailRouteOverlay`）。
              child,
            ) {
              // 尝试从路径参数表中读取项目唯一标识 `slug`（在首页 `/` 时为 `null`）。
              final slug = state.pathParameters['slug'];
              // 同时校验路径前缀与非空 `slug`，准确判断当前是否处于项目详情覆盖模式。
              final isDetail =
                  state.uri.path.startsWith('/projects/') && slug != null;
              // 【Widget】PortfolioShellPage（本应用 Cubit 页面状态组装组件）：
              //   处于项目详情路径时把 `child` 交给右侧面板覆盖展示，回到首页 `/` 时传 `null` 恢复四专栏长卷。
              return PortfolioShellPage(
                activeProjectSlug: isDetail ? slug : null,
                detailChild: isDetail ? child : null,
              );
            },
        routes: <RouteBase>[
          // 首页主路由 `/`：右侧无需详情覆盖层，仅返回无动画零尺寸占位页，由外壳展示 01~04 四专栏。
          GoRoute(
            path: '/',
            name: 'home',
            // 【Widget】NoTransitionPage（来自 `package:go_router`）：关闭整页默认推入转场动画，
            //   把所有视觉切换交给 `PortfolioShellView` 内部的局部 `AnimatedSwitcher` 精细控制。
            // 【Widget】SizedBox.shrink（来自 `package:material_ui`）：首页不显示右侧详情覆盖层时的零开销占位组件。
            pageBuilder: (
              // 当前子路由节点上下文；本首页占位无需读取上下文。
              context,
              // 当前首页路由状态快照；首页无路径参数需读取。
              state,
            ) => const NoTransitionPage<void>(child: SizedBox.shrink()),
          ),
          // 项目详情深链子路由 `/projects/:slug`：解析路径参数 `slug` 并挂载右侧局域详情覆盖层。
          GoRoute(
            path: '/projects/:slug',
            name: 'project-detail',
            pageBuilder:
                (
                  // 当前项目详情子路由上下文。
                  context,
                  // 当前详情路由状态快照，从中提取必填路径参数 `state.pathParameters['slug']`。
                  state,
                ) {
                  // 路由模板已声明必填路径参数 `:slug`，命中本路由时 `pathParameters['slug']` 必然非空。
                  final slug = state.pathParameters['slug']!;
                  // 【Widget】NoTransitionPage（来自 `package:go_router`）：避免整页推入动画与右侧局部淡入叠加产生重影。
                  return NoTransitionPage<void>(
                    // 【Widget】ProjectDetailRouteOverlay（本应用项目详情组装组件）：按 `slug` 从 `ResumeCubit`
                    //   和 `VisitorCubit` 读取资料与点赞状态，交给共享 `ScopedProjectDetailView` 渲染。
                    child: ProjectDetailRouteOverlay(slug: slug),
                  );
                },
          ),
        ],
      ),
    ],
  );
}
