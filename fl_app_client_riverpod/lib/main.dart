// =============================================================================
// 【L1 文件定位】纯 Riverpod 对照应用启动入口（fl_app_client_riverpod/lib/main.dart）
// -----------------------------------------------------------------------------
// - 职责：完成 Flutter 引擎初始化与浏览器 Path URL 路由策略切换后，无需像 Bloc/Cubit 版本那样
//   调用 `configureDependencies()` 初始化 `get_it`，只需在应用最外层包裹一个 `ProviderScope`，
//   即可自动激活全部由 `@Riverpod` 生成的依赖注入与状态管理节点。
// - 架构对比亮点：
//   1) `main()` 里零服务定位器初始化代码：依赖图由 Riverpod 按需懒加载并自动追踪销毁；
//   2) 测试覆写极度优雅：`test/widget_test.dart` 只需在 `ProviderScope(overrides: [...])`
//      中局部替换三个仓储 Provider，完全不需要在 `FlspApp` 构造函数上额外开测试后门参数！
// - 上下游联动：
//   * 上游引导：`web/index.html` 加载 `flutter_bootstrap.js` 后调用本文件 `main()`；
//   * 下游装配：`router/app_router.dart`、`visitor_provider.dart` 以及 `fl_pkg_widget` 共享主题。
// =============================================================================

import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import 'features/visitor/provider/visitor_provider.dart';
import 'router/app_router.dart';

/// 纯 Riverpod 对照应用的进程启动入口：免 `get_it` 初始化，直接以 `ProviderScope` 包裹根组件启动。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，使 `/projects/:slug` 深链地址与原生网页一致。
  usePathUrlStrategy();

  // 【Widget】ProviderScope（flutter_riverpod 根级状态与依赖作用域容器）：
  // 负责存放整个应用中所有 Provider 的运行期状态实例，测试时可通过其 `overrides` 参数无缝替换任意依赖。
  runApp(const ProviderScope(child: FlspApp()));
}

/// 纯 Riverpod 对照应用的根部组件，缓存唯一 `GoRouter` 实例并在首帧挂载后触发访客数据初始化。
class FlspApp extends ConsumerStatefulWidget {
  /// 构造根部应用组件，支持按需指定起始路由路径以方便深链自动化测试。
  const FlspApp({super.key, this.initialLocation = '/'});

  /// 应用启动时的初始路由路径，默认为 `'/'`。
  final String initialLocation;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `ConsumerStatefulWidget.createState`，
  // 创建既能缓存 `GoRouter` 又持有 `WidgetRef ref` 的 `_FlspAppState`。
  @override
  ConsumerState<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends ConsumerState<FlspApp> {
  // 将 `GoRouter` 实例缓存在状态对象里，避免热重载或重建导致路由栈重置。
  late final GoRouter _router;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.initState`，初始化路由器并在首帧回调后
  // 触发访客留言墙与点赞统计的首屏并发加载（简历快照由 `ResumeSnapshotNotifier.build` 自动拉取）。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted) return;
      ref.read(visitorProvider.notifier).loadInitial();
    });
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.dispose`，释放路由器监听资源。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.build`，返回挂载共享电影主题与路由表的根应用。
  @override
  Widget build(BuildContext context) {
    // 【Widget】MaterialApp.router（Flutter 官方 Material 3 声明式路由根应用组件）：
    // 将视觉主题配置为共享的黑·青·橙方案，并把页面路由与地址栏同步权交给 `_router`。
    return MaterialApp.router(
      title: 'flsp · 3D Portfolio (Riverpod)',
      debugShowCheckedModeBanner: false,
      theme: buildFlspTheme(),
      routerConfig: _router,
    );
  }
}
