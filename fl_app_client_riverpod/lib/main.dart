// =============================================================================
// 【文件定位】纯 Riverpod 对照应用启动入口（fl_app_client_riverpod/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用启动入口层（`lib/main.dart`）。
// - 【作用与原理】
//   本文件负责初始化 Flutter 引擎绑定、将浏览器 URL 切换为无 `#` 号的路径模式，并用 `ProviderScope`
//   包裹根组件 `FlspApp` 启动应用。在 `FlspApp` 首帧挂载完成后的 `addPostFrameCallback` 中触发访客模块
//   的初始数据拉取；简历模块不需要在此手工触发，因为 `ResumeSnapshotNotifier.build()` 会在页面首次执行
//   `ref.watch(resumeSnapshotProvider)` 时自动启动异步加载。
// - 【依赖来源与调用链路】
//   * 上游启动方：`fl_app_client_riverpod/web/index.html` 加载 `flutter_bootstrap.js` 后调用本文件 `main()`；
//     测试调用方：`fl_app_client_riverpod/test/widget_test.dart` 与 `fl_app_client_riverpod/integration_test/app_e2e_test.dart`
//     直接以 `ProviderScope(child: FlspApp(...))` 挂载本文件根组件；
//   * 下游装配方：
//     - `fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart`（`visitorProvider.notifier.loadInitial()`）；
//     - `fl_app_client_riverpod/lib/router/app_router.dart`（`createAppRouter`）；
//     - `fl_pkg_widget/lib/src/theme/flsp_theme.dart`（`buildFlspTheme()`）。
// - 【数据流向】
//   `main()` 挂载 `ProviderScope` ──▶ `FlspApp` 创建并缓存 `_router`
//   ──▶ 首帧回调调用 `ref.read(visitorProvider.notifier).loadInitial()` 拉取留言墙与点赞统计
//   ──▶ `GoRouter` 挂载 `PortfolioShellPage`，后者首次 `ref.watch(resumeSnapshotProvider)` 自动触发简历总览加载。
// - 【对比学习】
//   `fl_app_client_bloc/lib/main.dart` 与 `fl_app_client_cubit/lib/main.dart` 在 `main()` 中必须先调用
//   `configureDependencies()` 初始化 `get_it` 单例容器；本 Riverpod 版本无需全局初始化步骤，
//   全部依赖都由 `ProviderScope` 按依赖图按需创建，单元测试也只需通过 `ProviderScope(overrides: [...])` 替换仓储，
//   无需给 `FlspApp` 添加测试专用构造参数。
// =============================================================================

// 引入共享界面组件库入口，获取全局黑·青·橙 Material 3 主题工厂 `buildFlspTheme()`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Riverpod 3 核心库，提供根容器 `ProviderScope` 与具备 `WidgetRef ref` 访问能力的 `ConsumerStatefulWidget` / `ConsumerState`。
import 'package:flutter_riverpod/flutter_riverpod.dart';
// 引入 Flutter Web 路径策略库，调用 `usePathUrlStrategy()` 移除浏览器地址栏默认的 `/#/` 井号前缀。
import 'package:flutter_web_plugins/url_strategy.dart';
// 引入声明式路由库，用于声明根状态持有的 `GoRouter` 字段类型。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供 `WidgetsFlutterBinding`、`runApp`、`MaterialApp.router` 与 `WidgetsBinding`。
import 'package:material_ui/material_ui.dart';

// 引入访客状态 Provider，用于在首帧结束后触发公开留言墙与项目点赞统计的初始加载。
import 'features/visitor/provider/visitor_provider.dart';
// 引入本应用声明式路由表工厂函数 `createAppRouter(...)`。
import 'router/app_router.dart';

// 【分区】一、进程启动入口函数

/// 纯 Riverpod 对照应用的进程启动入口：初始化 Flutter 引擎绑定、启用无井号路径路由，并以 `ProviderScope` 启动根组件。
void main() {
  // 确保 Flutter 引擎底层消息通道与平台绑定在调用任何插件或启动界面前已完成初始化。
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 哈希前缀，使 `/` 与 `/projects/:slug` 以原生 URL 路径直接可访问和分享。
  usePathUrlStrategy();

  // 【Widget】ProviderScope（`flutter_riverpod` 根级依赖与状态容器）：存放全应用所有 `@Riverpod` / `@riverpod` 节点的运行期实例。
  runApp(const ProviderScope(child: FlspApp()));
}

// 【分区】二、根应用组件与生命周期管理

/// 应用根组件，负责持久化持有 `GoRouter` 实例并在首帧渲染完成后触发访客模块初始化加载。
class FlspApp extends ConsumerStatefulWidget {
  /// 创建根应用组件；可通过 `initialLocation` 指定启动路径，便于测试直接验证 `/projects/:slug` 深链落地。
  const FlspApp({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 应用启动时的初始路由路径（默认首页 `'/'`；`test/widget_test.dart` 传入 `'/projects/flsp-monorepo'` 验证深链）。
    this.initialLocation = '/',
  });

  /// 启动时打开的初始路由路径，默认为首页 `'/'`。
  final String initialLocation;

  // 【注解】@override（Dart 内置常量注解）：覆写 `ConsumerStatefulWidget.createState`，创建带有 `WidgetRef ref` 的私有状态对象；无等效替代注解。
  @override
  ConsumerState<FlspApp> createState() => _FlspAppState();
}

/// `FlspApp` 的私有状态类，持有长期存活的 `GoRouter` 实例并通过 `ref` 触发首屏访客数据加载。
class _FlspAppState extends ConsumerState<FlspApp> {
  // 将 `GoRouter` 实例缓存到状态字段中，避免热重载或父组件重建时重新生成路由器导致当前浏览路径丢失。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.initState`，构建路由器并预约首帧结束后拉取访客初始数据；无等效替代注解。
  @override
  void initState() {
    super.initState();
    // 调用 `fl_app_client_riverpod/lib/router/app_router.dart` 里的工厂函数创建路由实例。
    _router = createAppRouter(initialLocation: widget.initialLocation);
    // 【避坑提醒】不能在 `initState` 同步执行期间直接修改 Riverpod Provider 状态（会触发构建期间修改状态断言），
    // 必须放到 `addPostFrameCallback` 等首帧挂载完成后再调用 `visitorProvider.notifier.loadInitial()`。
    WidgetsBinding.instance.addPostFrameCallback((
      // 首帧渲染完成时间戳，由引擎传入（本处无需使用）。
      _,
    ) {
      // 防止测试或宿主在首帧回调执行前已卸载组件，确保仅在存活时操作 `ref`。
      if (!mounted) return;
      // 【依赖来源】通过 `ref.read(visitorProvider.notifier)` 读取 `visitor_provider.dart` 中的常驻 `VisitorNotifier` 并发起并发拉取。
      ref.read(visitorProvider.notifier).loadInitial();
    });
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，在应用卸载时释放 `_router` 监听器防止内存泄漏；无等效替代注解。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，挂载全站共享主题与声明式路由配置；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架自动传入。
    BuildContext context,
  ) {
    // 【Widget】MaterialApp.router（Flutter 官方 Material 3 路由根组件）：挂载 `buildFlspTheme()` 黑·青·橙主题并接入 `_router`。
    return MaterialApp.router(
      title: 'flsp · 3D Portfolio (Riverpod)',
      debugShowCheckedModeBanner: false,
      theme: buildFlspTheme(),
      routerConfig: _router,
    );
  }
}
