// =============================================================================
// 【文件定位】纯 Bloc 对照应用启动入口（fl_app_client_bloc/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用入口层（lib/main.dart）。
// - 【作用与原理】
//   负责完成 Flutter 引擎初始化、把浏览器地址栏切换为无 `#` 号的干净路径模式、初始化 `get_it`
//   编译期依赖容器，并在根组件 `FlspApp` 中用 `MultiBlocProvider` 挂载三个纯事件驱动状态机
//   （`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`）以及声明式路由 `MaterialApp.router`。
//   为了方便离线组件测试，`FlspApp` 还支持直接通过构造参数传入模拟仓储；传入后会自动用这些模拟仓储
//   拼装对应的领域用例和状态机，跳过全局单例容器与真实网络请求。
// - 【依赖来源】
//   * 正式运行时：`main()` 调用 `lib/di/injection.dart` 的 `configureDependencies(env: envName)`，
//     `FlspApp` 再通过 `getIt<ResumeBloc>()`、`getIt<VisitorBloc>()`、`getIt<TwinChatBloc>()` 取出完整装配链；
//   * 自动化测试时：测试代码直接给 `FlspApp` 传入 `resumeRepository` / `visitorRepository` / `twinRepository`，
//     本文件用它们即时组装 5 个领域用例再交给对应的 Bloc。
// - 【调用链路】
//   * 上游引导：`web/index.html` 加载 `flutter_bootstrap.js` 后自动执行本文件 `main()`；
//   * 下游装配：`lib/di/injection.dart`、`lib/router/app_router.dart`、五个领域用例、三个 Bloc
//     以及 `fl_pkg_widget` 里的 `buildFlspTheme()`。
// - 【数据流向】
//   `main()` 初始化容器 ──▶ 挂载 `FlspApp` ──▶ `MultiBlocProvider` 创建三大 Bloc 并立刻派发
//   `ResumeEvent.started()` 与 `VisitorEvent.started()` ──▶ `MaterialApp.router` 渲染 `GoRouter` 对应页面。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:injectable/injectable.dart';
import 'package:material_ui/material_ui.dart';

import 'di/injection.dart';
import 'domain/usecases/ask_digital_twin_use_case.dart';
import 'domain/usecases/filter_skills_by_category_use_case.dart';
import 'domain/usecases/load_resume_overview_use_case.dart';
import 'domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'domain/usecases/toggle_project_like_use_case.dart';
import 'features/resume/bloc/resume_bloc.dart';
import 'features/twin/bloc/twin_chat_bloc.dart';
import 'features/visitor/bloc/visitor_bloc.dart';
import 'router/app_router.dart';

// 【分区】一、应用进程入口函数

/// 纯 Bloc 对照应用的启动入口，依次初始化 Flutter 引擎、浏览器路径路由模式和编译期依赖容器。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，让 `/projects/:slug` 这类直链地址更简洁自然。
  usePathUrlStrategy();

  // 通过编译参数 `--dart-define=FLSP_ENV=prod` 在本地开发环境与线上生产网关之间切换，无需修改代码。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  // 防止热重启或测试重复调用时把已经注册过的依赖再次注册报错。
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

// 【分区】二、根组件与多 Bloc 装配

/// 纯 Bloc 对照应用的根组件，负责持有唯一的 `GoRouter` 实例并向整棵组件树提供三个业务 Bloc。
class FlspApp extends StatefulWidget {
  /// 创建根部应用组件；在自动化测试中可传入模拟仓储和指定起始路由路径。
  const FlspApp({
    super.key,
    this.resumeRepository,
    this.visitorRepository,
    this.twinRepository,
    this.initialLocation = '/',
  });

  /// 可选的简历数据仓储替身；测试传入时用来拼装 `LoadResumeOverviewUseCase` 与 `ResumeBloc`，否则从 `getIt` 获取。
  final ResumeRepository? resumeRepository;

  /// 可选的访客数据仓储替身；测试传入时用来拼装提交/点赞用例与 `VisitorBloc`，否则从 `getIt` 获取。
  final VisitorRepository? visitorRepository;

  /// 可选的 AI 数字分身仓储替身；测试传入时用来拼装 `AskDigitalTwinUseCase` 与 `TwinChatBloc`，否则从 `getIt` 获取。
  final TwinRepository? twinRepository;

  /// 应用启动时的初始路由地址，默认为 `'/'`；测试项目详情深链时可直接传入 `'/projects/flsp-monorepo'`。
  final String initialLocation;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建保存 `GoRouter` 的状态对象。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends State<FlspApp> {
  // 把 `GoRouter` 缓存在状态对象里，防止外层重绘或热重载时意外重置浏览器当前的导航栈。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置注解）：覆写 `State.initState`，只在首次挂载时创建一次路由器。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，应用销毁时释放路由器持有的监听资源。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，用 `MultiBlocProvider` 挂载三大 Bloc 并接入路由。
  @override
  Widget build(BuildContext context) {
    final overrideResumeRepo = widget.resumeRepository;
    final overrideVisitorRepo = widget.visitorRepository;
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（`flutter_bloc` 多状态机容器）：把三个跨页面共享的 Bloc 扁平地
    // 挂在根部子树上，避免多层嵌套，并在应用卸载时自动调用每个 Bloc 的 `close()` 释放流资源。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeBloc>（`flutter_bloc` 状态提供组件）：创建简历状态机并在挂载瞬间
        // 派发 `ResumeEvent.started()`，驱动 `LoadResumeOverviewUseCase` 加载首屏数据。
        BlocProvider<ResumeBloc>(
          create: (_) =>
              (overrideResumeRepo != null
                    ? ResumeBloc(
                        LoadResumeOverviewUseCase(overrideResumeRepo),
                        const FilterSkillsByCategoryUseCase(),
                      )
                    : getIt<ResumeBloc>())
                ..add(const ResumeEvent.started()),
        ),
        // 【Widget】BlocProvider<VisitorBloc>（`flutter_bloc` 状态提供组件）：创建访客互动状态机并在挂载瞬间
        // 派发 `VisitorEvent.started()`，拉取公开留言墙与全部项目点赞统计。
        BlocProvider<VisitorBloc>(
          create: (_) =>
              (overrideVisitorRepo != null
                    ? VisitorBloc(
                        overrideVisitorRepo,
                        SubmitVisitorInquiryUseCase(overrideVisitorRepo),
                        ToggleProjectLikeUseCase(overrideVisitorRepo),
                      )
                    : getIt<VisitorBloc>())
                ..add(const VisitorEvent.started()),
        ),
        // 【Widget】BlocProvider<TwinChatBloc>（`flutter_bloc` 状态提供组件）：创建 AI 数字分身对话状态机，
        // 供右侧聊天栏与左侧 3D 人物思考光环跨区域共同订阅。
        BlocProvider<TwinChatBloc>(
          create: (_) => overrideTwinRepo != null
              ? TwinChatBloc(AskDigitalTwinUseCase(overrideTwinRepo))
              : getIt<TwinChatBloc>(),
        ),
      ],
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 路由根组件）：应用共享的黑·青·橙电影配色主题，
      // 并把浏览器地址栏和页面跳转控制权完整交给 `_router`。
      child: MaterialApp.router(
        title: 'flsp · 3D Portfolio (Bloc)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
