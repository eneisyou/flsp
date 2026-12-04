// =============================================================================
// 【文件定位】纯 Riverpod 对照应用启动入口（fl_app_client_riverpod/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用启动入口层（lib/main.dart）。
// - 【作用与原理】
//   本文件负责初始化 Flutter 运行环境、把浏览器地址栏切到不带 `#` 号的路径模式，然后用 `ProviderScope`
//   包裹根组件 `FlspApp` 启动应用。在 `FlspApp` 挂载完成后的首帧回调里触发访客模块初始化加载；
//   简历模块则不需要在这里手工触发，因为 `ResumeSnapshotNotifier.build()` 会在页面首次订阅时自动拉取。
// - 【依赖来源】
//   * `ProviderScope`（来自 `package:flutter_riverpod`）：存放整个应用所有 `@Riverpod` 节点的运行期实例容器；
//   * `visitorProvider.notifier`：定义于 `lib/features/visitor/provider/visitor_provider.dart` 的 `VisitorNotifier`，
//     此处通过 `ref.read(visitorProvider.notifier).loadInitial()` 触发首屏并发加载访客留言和点赞统计；
//   * `createAppRouter(...)`：定义于 `lib/router/app_router.dart`，返回全应用共享的 `GoRouter` 实例。
// - 【调用链路】
//   * 上游启动方：`web/index.html` 加载 `flutter_bootstrap.js` 后执行本文件的 `main()`；
//   * 下游装配方：`router/app_router.dart`、`visitor_provider.dart` 与 `fl_pkg_widget` 的 `buildFlspTheme()`。
// - 【数据流向】
//   `main()` 创建 `ProviderScope` ──▶ 挂载 `FlspApp` 并缓存 `_router`
//   ──▶ 首帧回调调用 `visitorProvider.notifier.loadInitial()` 加载留言与点赞
//   ──▶ `GoRouter` 挂载 `PortfolioShellPage`，页面首次 `ref.watch(resumeSnapshotProvider)` 自动加载简历总览。
// - 【对比学习】
//   Bloc 与 Cubit 版本在 `main()` 里必须先调用 `configureDependencies()` 注册 `get_it` 单例；
//   Riverpod 版本不需要这一步，所有仓储和用例都由 `ProviderScope` 里的依赖图按需创建，
//   测试时也只需在 `ProviderScope(overrides: [...])` 里替换依赖，不需要往 `FlspApp` 构造函数加测试参数。
// =============================================================================

import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'features/visitor/provider/visitor_provider.dart';
import 'router/app_router.dart';

// 【分区】一、进程启动入口函数

/// 纯 Riverpod 对照应用的启动入口：配置网页路径路由策略后直接以 `ProviderScope` 启动根组件。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，让 `/projects/:slug` 可以像普通网页路径一样直接访问。
  usePathUrlStrategy();

  // 【Widget】ProviderScope（`flutter_riverpod` 根级状态容器）：保存应用中全部 Provider 的运行期状态与依赖实例。
  runApp(const ProviderScope(child: FlspApp()));
}

// 【分区】二、根应用组件与生命周期管理

/// 应用根组件，负责持久化保存 `GoRouter` 实例并在首帧渲染后触发访客模块初始化加载。
class FlspApp extends ConsumerStatefulWidget {
  /// 创建根应用组件；可通过 `initialLocation` 指定启动时的初始路径，方便路由直链测试。
  const FlspApp({super.key, this.initialLocation = '/'});

  /// 启动时打开的初始路由路径，默认为首页 `'/'`。
  final String initialLocation;

  // 【注解】@override（Dart 内置注解）：覆写 `ConsumerStatefulWidget.createState`，创建持有 `WidgetRef ref` 的状态对象。
  @override
  ConsumerState<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends ConsumerState<FlspApp> {
  // 把 `GoRouter` 缓存在状态对象里，避免热重载或上层重建时重新构造路由器导致当前路径丢失。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置注解）：覆写 `State.initState`，初始化路由器并安排首帧结束后拉取访客初始数据。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
    // 【避坑提醒】不能在 `initState` 同步执行期间直接修改 Riverpod 状态，放到 `addPostFrameCallback`
    // 等首帧挂载完成后再调用 `visitorProvider.notifier.loadInitial()`，可避免触发“构建期间改状态”报错。
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      // 【依赖来源】通过 `ref.read(visitorProvider.notifier)` 读取 `visitor_provider.dart` 中的常驻 `VisitorNotifier`。
      ref.read(visitorProvider.notifier).loadInitial();
    });
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，在应用卸载时释放路由器监听器防止内存泄漏。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，挂载共享视觉主题与声明式路由配置。
  @override
  Widget build(BuildContext context) {
    // 【Widget】MaterialApp.router（Flutter 官方 Material 3 路由根组件）：应用黑·青·橙共享主题并接入 `_router`。
    return MaterialApp.router(
      title: 'flsp · 3D Portfolio (Riverpod)',
      debugShowCheckedModeBanner: false,
      theme: buildFlspTheme(),
      routerConfig: _router,
    );
  }
}
