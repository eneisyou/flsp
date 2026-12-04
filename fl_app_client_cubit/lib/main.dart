// =============================================================================
// 【文件定位】纯 Cubit 对照应用启动入口（fl_app_client_cubit/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用启动入口层（lib/main.dart），负责进程初始化、依赖容器装配与根部组件挂载。
// - 【作用与原理】
//   本文件依次完成四项启动准备：
//   1. 初始化 Flutter 运行时环境并开启浏览器 Path URL 策略，去掉地址栏默认的 `/#/` 前缀；
//   2. 读取编译期参数 `FLSP_ENV`（默认 `dev`），调用 `configureDependencies(...)` 完成 `get_it` 容器注册；
//   3. 在根组件 `_FlspAppState` 里持久化缓存唯一的 `GoRouter` 实例，防止界面重建或热重载时丢失路由状态；
//   4. 用 `MultiBlocProvider` 在根部提供三个方法驱动状态管理器（`ResumeCubit`、`VisitorCubit`、`TwinChatCubit`），
//      并在启动瞬间立即触发首屏简历和访客数据的并行加载。
// - 【依赖来源】
//   * 正常运行时：三个 Cubit 全部通过 `getIt<...>()` 从 `lib/di/injection.dart` 配置好的容器解析，
//     容器会自动把 5 个业务用例和 3 个数据仓储逐层注入进去；
//   * Widget 自动化测试时：可以通过 `FlspApp` 的可选构造参数传入模拟仓储（`resumeRepository`、
//     `visitorRepository`、`twinRepository`），此时本文件仍会用这 5 个真实业务用例包住模拟仓储来构造 Cubit，
//     既隔离真实网络请求，又完整验证真实领域用例逻辑。
// - 【调用链路】
//   * 上游引导方：`web/index.html` 加载 `flutter_bootstrap.js` 后启动本文件 `main()`；
//   * 下游装配方：`lib/di/injection.dart`、`lib/router/app_router.dart`、5 个领域用例、3 个 Cubit
//     以及 `fl_pkg_widget` 提供的 `buildFlspTheme()`。
// - 【数据流向】
//   `main()` ──▶ `configureDependencies()` 注册对象图 ──▶ `runApp(const FlspApp())`
//   ──▶ `MultiBlocProvider` 创建 3 个 Cubit 并调用 `ResumeCubit.load()` 与 `VisitorCubit.loadInitial()`
//   ──▶ `MaterialApp.router` 交由 `GoRouter` 挂载 `PortfolioShellPage` 渲染整站界面。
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
import 'features/resume/cubit/resume_cubit.dart';
import 'features/twin/cubit/twin_chat_cubit.dart';
import 'features/visitor/cubit/visitor_cubit.dart';
import 'router/app_router.dart';

// 【分区】进程启动入口函数

/// 纯 Cubit 对照应用的启动入口，依次初始化 Flutter 引擎、地址栏路径策略与依赖注入容器。
void main() {
  WidgetsFlutterBinding.ensureInitialized();
  // 开启 Path URL 策略，去掉浏览器地址栏默认的 `/#/` 井号前缀，让 `/projects/:slug` 保持标准网页路径。
  usePathUrlStrategy();

  // 通过编译期参数 `--dart-define=FLSP_ENV=prod` 切换开发环境（本地端口）或生产环境（云端统一网关）。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  // 防止热重启或测试重复调用时对同一个全局容器重复注册导致异常。
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

// 【分区】根部应用组件与路由生命周期管理

/// 纯 Cubit 对照应用的根组件，负责持有唯一 `GoRouter` 实例并向整棵组件树提供三个 Cubit。
class FlspApp extends StatefulWidget {
  /// 构造根组件；三个可选仓储参数仅用于测试时替换真实网络依赖，生产运行全部留空由 `getIt` 解析。
  const FlspApp({
    super.key,
    this.resumeRepository,
    this.visitorRepository,
    this.twinRepository,
    this.initialLocation = '/',
  });

  /// 可选的简历数据仓储替身；非空时优先用它装配 `LoadResumeOverviewUseCase` 与 `ResumeCubit`。
  final ResumeRepository? resumeRepository;

  /// 可选的访客数据仓储替身；非空时优先用它装配两个访客用例与 `VisitorCubit`。
  final VisitorRepository? visitorRepository;

  /// 可选的数字分身数据仓储替身；非空时优先用它装配 `AskDigitalTwinUseCase` 与 `TwinChatCubit`。
  final TwinRepository? twinRepository;

  /// 应用首次挂载时的初始路由地址，默认进入首页 `'/'`。
  final String initialLocation;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建持有路由器的状态对象。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

class _FlspAppState extends State<FlspApp> {
  // 在状态对象中缓存唯一的路由器实例，避免 `build()` 重复执行时重新创建路由器导致页面回到首页。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置注解）：覆写 `State.initState`，只在根组件首次挂上屏幕时创建一次路由器。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，在应用销毁时释放路由器占用的监听资源。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，挂载三个跨页共享的 Cubit 与声明式路由根应用。
  @override
  Widget build(BuildContext context) {
    final overrideResumeRepo = widget.resumeRepository;
    final overrideVisitorRepo = widget.visitorRepository;
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（flutter_bloc 组合提供者组件）：把三个独立业务域的 Cubit 放在路由根部之上，
    //   确保首页和项目详情页共享同一份状态，并在组件卸载时自动调用各自的 `close()` 方法清理状态流。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeCubit>（flutter_bloc 状态提供组件）：创建简历 Cubit 并立刻调用
        //   `load()` 触发首屏简历和技能统计加载。
        BlocProvider<ResumeCubit>(
          create: (_) =>
              (overrideResumeRepo != null
                    ? ResumeCubit(
                        LoadResumeOverviewUseCase(overrideResumeRepo),
                        const FilterSkillsByCategoryUseCase(),
                      )
                    : getIt<ResumeCubit>())
                ..load(),
        ),
        // 【Widget】BlocProvider<VisitorCubit>（flutter_bloc 状态提供组件）：创建访客 Cubit 并立刻调用
        //   `loadInitial()` 并发拉取公开留言墙与项目点赞统计表。
        BlocProvider<VisitorCubit>(
          create: (_) =>
              (overrideVisitorRepo != null
                    ? VisitorCubit(
                        overrideVisitorRepo,
                        SubmitVisitorInquiryUseCase(overrideVisitorRepo),
                        ToggleProjectLikeUseCase(overrideVisitorRepo),
                      )
                    : getIt<VisitorCubit>())
                ..loadInitial(),
        ),
        // 【Widget】BlocProvider<TwinChatCubit>（flutter_bloc 状态提供组件）：创建 AI 数字分身对话 Cubit，
        //   供右侧聊天专栏与左侧 3D 舞台思考光环共同订阅。
        BlocProvider<TwinChatCubit>(
          create: (_) => overrideTwinRepo != null
              ? TwinChatCubit(AskDigitalTwinUseCase(overrideTwinRepo))
              : getIt<TwinChatCubit>(),
        ),
      ],
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 声明式路由根组件）：
      //   挂载统一的黑·青·橙视觉主题，并把浏览器地址栏和前进后退控制权交给 `_router`。
      child: MaterialApp.router(
        title: 'flsp · 3D Portfolio (Cubit)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
