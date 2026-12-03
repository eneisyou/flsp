// =============================================================================
// 【L1 文件定位】纯 Bloc 对照应用启动入口（fl_app_client_bloc/lib/main.dart）
// -----------------------------------------------------------------------------
// - 职责：完成 Flutter 引擎初始化、切换浏览器 Path URL 路由风格、启动 `get_it/injectable`
//   编译期依赖注入容器，并在根组件 `FlspApp` 中通过 `MultiBlocProvider` 统一挂载三个纯事件驱动
//   状态机（`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`）与 `MaterialApp.router`。
// - 可测试性设计：
//   `FlspApp` 允许在自动化测试中直接传入替身仓储对象（`resumeRepository`、`visitorRepository`、
//   `twinRepository`），从而跳过全局单例容器与真实网络请求，实现毫秒级端到端冒烟验证。
// - 上下游联动：
//   * 上游引导：`web/index.html` 加载 `flutter_bootstrap.js` 后调用本文件 `main()`；
//   * 下游装配：`di/injection.dart`、`router/app_router.dart`、三大 Bloc 以及 `fl_pkg_widget` 主题。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:injectable/injectable.dart';
import 'package:material_ui/material_ui.dart';

import 'di/injection.dart';
import 'features/resume/bloc/resume_bloc.dart';
import 'features/twin/bloc/twin_chat_bloc.dart';
import 'features/visitor/bloc/visitor_bloc.dart';
import 'router/app_router.dart';

/// 纯 Bloc 对照应用的进程启动入口，依次初始化 Flutter 引擎、浏览器路径路由和编译期依赖容器。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，使 `/projects/:slug` 深链地址更清晰自然。
  usePathUrlStrategy();

  // 通过构建参数 `--dart-define=FLSP_ENV=prod` 在开发环境与线上生产网关之间零代码切换。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

/// 纯 Bloc 对照应用的根部组件，负责持久化缓存 `GoRouter` 实例并向整棵子树提供三大事件驱动 Bloc。
class FlspApp extends StatefulWidget {
  /// 构造根部应用组件，支持按需覆盖三大业务仓储与起始路由路径以方便自动化测试。
  const FlspApp({
    super.key,
    this.resumeRepository,
    this.visitorRepository,
    this.twinRepository,
    this.initialLocation = '/',
  });

  /// 可选的简历数据仓储替身；测试传入时优先使用该实例，否则从 `getIt` 容器解析真实依赖。
  final ResumeRepository? resumeRepository;

  /// 可选的访客数据仓储替身；测试传入时直接注入 `VisitorBloc`，隔离外部网络。
  final VisitorRepository? visitorRepository;

  /// 可选的 AI 数字分身仓储替身；测试传入时直接注入 `TwinChatBloc`。
  final TwinRepository? twinRepository;

  /// 应用启动时的默认路由地址，默认为 `'/'`，测试深链时可直接传入 `'/projects/flsp-monorepo'`。
  final String initialLocation;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `StatefulWidget.createState`，
  // 创建用于缓存 `GoRouter` 生命周期的 `_FlspAppState`。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends State<FlspApp> {
  // 将 `GoRouter` 缓存在状态对象内，避免组件重建或热重载时意外重置浏览器导航栈。
  late final GoRouter _router;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.initState`，首次挂载时初始化路由器。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.dispose`，应用销毁时释放路由监听器。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `State.build`，用 `MultiBlocProvider` 挂载三大
  // 事件驱动 Bloc 并把声明式路由配置交给 `MaterialApp.router`。
  @override
  Widget build(BuildContext context) {
    final overrideResumeRepo = widget.resumeRepository;
    final overrideVisitorRepo = widget.visitorRepository;
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（flutter_bloc 多状态机组合容器）：把三个跨页面共享的 Bloc 扁平地
    // 注入到根部子树中，避免层层嵌套，并在应用卸载时自动调用每个 Bloc 的 `close()` 释放流资源。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeBloc>（flutter_bloc 状态提供组件）：创建简历状态机并在挂载瞬间
        // 派发 `ResumeEvent.started()` 并发拉取首屏简历聚合包与技能统计报表。
        BlocProvider<ResumeBloc>(
          create: (_) =>
              (overrideResumeRepo != null
                    ? ResumeBloc(overrideResumeRepo)
                    : getIt<ResumeBloc>())
                ..add(const ResumeEvent.started()),
        ),
        // 【Widget】BlocProvider<VisitorBloc>（flutter_bloc 状态提供组件）：创建访客互动纯 Bloc 状态机，
        // 挂载瞬间派发 `VisitorEvent.started()` 拉取公开留言墙与全部项目点赞统计。
        BlocProvider<VisitorBloc>(
          create: (_) =>
              (overrideVisitorRepo != null
                    ? VisitorBloc(overrideVisitorRepo)
                    : getIt<VisitorBloc>())
                ..add(const VisitorEvent.started()),
        ),
        // 【Widget】BlocProvider<TwinChatBloc>（flutter_bloc 状态提供组件）：创建 AI 数字分身对话状态机，
        // 供右侧聊天专栏与左侧 3D 人物光环跨区域联动消费。
        BlocProvider<TwinChatBloc>(
          create: (_) => overrideTwinRepo != null
              ? TwinChatBloc(overrideTwinRepo)
              : getIt<TwinChatBloc>(),
        ),
      ],
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 声明式路由根应用组件）：
      // 将全局主题设为共享的黑·青·橙电影配色，并把导航控制权完整交由 `_router` 托管。
      child: MaterialApp.router(
        title: 'flsp · 3D Portfolio (Bloc)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
