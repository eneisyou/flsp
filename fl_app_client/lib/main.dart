// =============================================================================
// 【L1 文件定位】Flutter 主应用唯一启动入口与根部容器装配（fl_app_client/lib/main.dart）
// -----------------------------------------------------------------------------
// - 职责：完成 Flutter 引擎绑定、Web Path URL 策略切换、`get_it/injectable` 编译期 DI 容器
//   初始化，并通过 `FlspApp` 根组件串联全局状态管理（`MultiBlocProvider`）、主题系统与
//   `go_router` 声明式路由。
// - 上下游引用：
//   * 上游触发：由 `web/index.html`（`flutter_bootstrap.js`）或移动端原生壳启动 `main()`，
//     亦被 `test/widget_test.dart` 直接实例化 `FlspApp(apiClient: mockClient)` 执行端到端冒烟测试；
//   * 下游装配：`di/injection.dart`（IoC 容器）、`router/app_router.dart`（持久化 `ShellRoute`）、
//     `ResumeBloc` / `VisitorCubit` / `TwinChatBloc`（三大业务状态机）及 `fl_pkg_widget` 主题；
//   * 对应后端对照：等价于 Spring Boot 各微服务的 `*Application.java` 主启动类，通过
//     `--dart-define=FLSP_ENV=prod` 对标 `--spring.profiles.active=prod` 切换微服务地址。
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
import 'features/visitor/cubit/visitor_cubit.dart';
import 'router/app_router.dart';

/// 应用进程唯一启动入口。
///
/// 启动初始化链路：
/// 1) `WidgetsFlutterBinding.ensureInitialized()`：确保平台消息通道与渲染引擎绑定就绪；
/// 2) `usePathUrlStrategy()`：启用浏览器 Path URL（去除 `/#/`，支持 `/projects/:slug` 直链）；
/// 3) `configureDependencies(env: ...)`：按编译期环境变量激活 `get_it/injectable` 依赖容器；
/// 4) `runApp(const FlspApp())`：将根 Widget 挂载到渲染树。
void main() {
  // 【强制】在调用任何插件或平台能力前确保 Flutter Widget 绑定初始化完毕
  WidgetsFlutterBinding.ensureInitialized();
  // 【Web 规范】移除默认 Hash URL（/#/projects/xxx -> /projects/xxx），配合 CDN/Nginx 回退 index.html 使用
  usePathUrlStrategy();

  // 【编译期环境切换】打包上线传 `flutter build web --dart-define=FLSP_ENV=prod` 自动切换生产网关域名
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  // 幂等保护：防止测试或热重启场景重复注册导致 get_it 抛出 AlreadyRegistered 异常
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

/// 根应用组件：串联依赖注入、全局状态树（`ResumeBloc` + `VisitorCubit` + `TwinChatBloc`）、
/// `go_router` 持久化 `ShellRoute` 以及黑·青·橙统一电影主题。
///
/// 【取舍】之所以设计为 `StatefulWidget` 而非 `StatelessWidget`，是因为必须将 `GoRouter`
/// 实例缓存在 `State.initState` 并在 `dispose` 释放，避免每次热重载或重建重置导航栈。
class FlspApp extends StatefulWidget {
  const FlspApp({super.key, this.apiClient, this.initialLocation = '/'});

  /// 【可测试性设计】允许在 Widget 测试中直接注入 Mock `FlspApiClient`，跳过真实网络与全局 `getIt` 状态污染。
  final FlspApiClient? apiClient;

  /// 初始路由路径，默认 `'/'`，测试时可直接切入 `'/projects/:slug'` 验证深链渲染。
  final String initialLocation;

  /// 【注解】`@override`：Dart 编译期校验注解（对标 Java `@Override`），确保方法签名严格覆写父类
  /// `StatefulWidget.createState`，防止拼写错误退化为普通私有方法；此处创建用于持久化缓存路由器的状态对象。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends State<FlspApp> {
  // 【强制】[go_router 避坑] GoRouter 实例必须缓存在 State.initState 中并在 dispose 释放，
  // 严禁在 build() 里直接调用 createAppRouter()，否则每次热重载或父组件 rebuild 都会重置路由栈！
  late final GoRouter _router;

  // 【注解】`@override`：覆写 `State.initState`，在组件首次挂载入树时一次性初始化 `GoRouter`
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】`@override`：覆写 `State.dispose`，释放 `GoRouter` 持有的路由监听与平台导航资源防泄漏
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】`@override`：覆写 `State.build`，声明根部状态提供层与路由应用壳的组合树
  @override
  Widget build(BuildContext context) {
    final overrideClient = widget.apiClient;

    // 【Widget】MultiBlocProvider（官方 flutter_bloc 组合容器）
    // - 原理：内部以 `nested` 机制把 `providers` 列表展平为顺序嵌套的 `InheritedProvider`，避免多层
    //   `BlocProvider(child: BlocProvider(...))` 形成“缩进金字塔”；卸载时自动调用每个 Bloc/Cubit 的 `close()`。
    // - 取舍与教学：[规范] 在根部挂载跨页面共享的 3 个状态机，同屏对照事件驱动 `Bloc`（Resume/TwinChat）
    //   与轻量方法驱动 `Cubit`（Visitor）；子页面通过 `context.read/watch` 或 `BlocBuilder/Selector` 消费。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeBloc>（官方状态注入组件）
        // - 原理：基于 `InheritedWidget` 向下级子树暴露 `ResumeBloc` 单一实例，默认 `lazy: true`，
        //   此处用级联 `..add(const ResumeEvent.started())` 在创建瞬间派发首屏拉取简历事件。
        // - 取舍：[规范] 支持测试注入 `overrideClient`，生产路径通过 `getIt<ResumeBloc>()` 获取原型实例。
        BlocProvider<ResumeBloc>(
          create: (_) =>
              (overrideClient != null
                    ? ResumeBloc(overrideClient)
                    : getIt<ResumeBloc>())
                ..add(const ResumeEvent.started()),
        ),
        // 【Widget】BlocProvider<VisitorCubit>：向子树注入方法驱动的访客互动 Cubit，并在创建时触发 `loadInitial()` 并发拉取留言与点赞统计
        BlocProvider<VisitorCubit>(
          create: (_) =>
              (overrideClient != null
                    ? VisitorCubit(overrideClient)
                    : getIt<VisitorCubit>())
                ..loadInitial(),
        ),
        // 【Widget】BlocProvider<TwinChatBloc>：向子树注入 AI 数字分身对话 Bloc，供 Stage 4 聊天列与左侧 3D 舞台跨区联动消费
        BlocProvider<TwinChatBloc>(
          create: (_) => overrideClient != null
              ? TwinChatBloc(overrideClient)
              : getIt<TwinChatBloc>(),
        ),
      ],
      // 【Widget】child（`MultiBlocProvider.child`）：作为所有全局 Bloc/Cubit 的公共子树根，
      // 确保由 `MaterialApp.router` 创建的任意路由页面与弹窗都能通过 `BuildContext` 访问三大状态机。
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 声明式路由根应用）
      // - 原理：使用 Router API（RouterDelegate + RouteInformationParser）将导航栈与浏览器 URL 同步权
      //   完整托管给 `go_router`（`_router`），支持地址栏直达 `/projects/:slug`、前进/后退与深链恢复。
      // - 选型对比：[规范] 相比传统 `MaterialApp(routes: ...)`，`.router` 才能无缝驱动 Web Path URL 与 `ShellRoute`。
      child: MaterialApp.router(
        title: 'Eneisyou · Full-Stack 3D Portfolio (flsp)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
