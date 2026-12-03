// =============================================================================
// 【L1 文件定位】纯 Cubit 对照应用启动入口（fl_app_client_cubit/lib/main.dart）
// -----------------------------------------------------------------------------
// - 职责：完成 Flutter 引擎初始化、启用浏览器 Path URL 路径模式、装配 `get_it/injectable`
//   编译期依赖容器，并通过根组件 `FlspApp` 中的 `MultiBlocProvider` 挂载三个方法驱动 Cubit
//   （`ResumeCubit`、`VisitorCubit`、`TwinChatCubit`）与 `MaterialApp.router`。
// - 上下游联动：
//   * 上游引导：`web/index.html` 加载 `flutter_bootstrap.js` 后调用本文件 `main()`；
//   * 下游装配：`di/injection.dart`、`router/app_router.dart`、三大 Cubit 以及 `fl_pkg_widget` 主题。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:injectable/injectable.dart';
import 'package:material_ui/material_ui.dart';

import 'di/injection.dart';
import 'features/resume/cubit/resume_cubit.dart';
import 'features/twin/cubit/twin_chat_cubit.dart';
import 'features/visitor/cubit/visitor_cubit.dart';
import 'router/app_router.dart';

/// 纯 Cubit 对照应用的进程启动入口，负责初始化 Flutter 引擎、路径路由策略和依赖容器。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，使 `/projects/:slug` 路径与常规 Web 站点一致。
  usePathUrlStrategy();

  // 支持通过 `--dart-define=FLSP_ENV=prod` 在本地微服务端口和线上云端网关之间切换。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

/// 纯 Cubit 对照应用的根部组件，缓存唯一 `GoRouter` 实例并向全树注入三大方法驱动 Cubit。
class FlspApp extends StatefulWidget {
  /// 构造根部应用组件，支持按需传入替身仓储与初始路由地址以方便自动化测试。
  const FlspApp({
    super.key,
    this.resumeRepository,
    this.visitorRepository,
    this.twinRepository,
    this.initialLocation = '/',
  });

  /// 可选的简历数据仓储替身；测试传入时优先使用，否则由 `getIt` 容器解析真实实例。
  final ResumeRepository? resumeRepository;

  /// 可选的访客数据仓储替身；测试传入时直接注入 `VisitorCubit`。
  final VisitorRepository? visitorRepository;

  /// 可选的 AI 数字分身仓储替身；测试传入时直接注入 `TwinChatCubit`。
  final TwinRepository? twinRepository;

  /// 应用启动时的初始路由路径，默认 `'/'`。
  final String initialLocation;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `StatefulWidget.createState`，
  // 创建负责维护 `GoRouter` 生命周期的 `_FlspAppState`。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends State<FlspApp> {
  // 在状态对象内持久化缓存路由器实例，防止父组件重建或热重载时意外清空导航记录。
  late final GoRouter _router;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.initState`，首次挂载时创建路由器。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.dispose`，销毁应用时释放路由器资源。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.build`，用 `MultiBlocProvider` 提供
  // 三个方法驱动 Cubit 并交给 `MaterialApp.router` 渲染声明式路由页面。
  @override
  Widget build(BuildContext context) {
    final overrideResumeRepo = widget.resumeRepository;
    final overrideVisitorRepo = widget.visitorRepository;
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（flutter_bloc 多状态管理器组合容器）：集中挂载三个跨页面共享的 Cubit，
    // 在应用卸载时自动调用各自的 `close()` 方法清理内部状态流。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeCubit>（flutter_bloc 状态提供组件）：创建简历 Cubit 并立刻调用
        // `load()` 方法拉取首屏简历聚合包与技能统计报表。
        BlocProvider<ResumeCubit>(
          create: (_) =>
              (overrideResumeRepo != null
                    ? ResumeCubit(overrideResumeRepo)
                    : getIt<ResumeCubit>())
                ..load(),
        ),
        // 【Widget】BlocProvider<VisitorCubit>（flutter_bloc 状态提供组件）：创建访客 Cubit 并立刻调用
        // `loadInitial()` 并发加载公开留言墙与项目点赞统计表。
        BlocProvider<VisitorCubit>(
          create: (_) =>
              (overrideVisitorRepo != null
                    ? VisitorCubit(overrideVisitorRepo)
                    : getIt<VisitorCubit>())
                ..loadInitial(),
        ),
        // 【Widget】BlocProvider<TwinChatCubit>（flutter_bloc 状态提供组件）：创建 AI 数字分身对话 Cubit，
        // 供右侧聊天专栏和左侧 3D 人物光环跨区域共享状态。
        BlocProvider<TwinChatCubit>(
          create: (_) => overrideTwinRepo != null
              ? TwinChatCubit(overrideTwinRepo)
              : getIt<TwinChatCubit>(),
        ),
      ],
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 声明式路由根应用组件）：
      // 应用统一的黑·青·橙电影主题并将地址栏导航权完整委托给 `_router`。
      child: MaterialApp.router(
        title: 'flsp · 3D Portfolio (Cubit)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
