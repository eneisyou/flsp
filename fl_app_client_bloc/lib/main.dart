// =============================================================================
// 【文件定位】纯 Bloc 对照应用启动入口（fl_app_client_bloc/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用入口层（`lib/main.dart`）。
// - 【作用与原理】
//   负责完成 Flutter 引擎绑定初始化、启用无 `#` 号浏览器路径路由、按 `--dart-define=FLSP_ENV` 启动
//   `get_it` / `injectable` 编译期依赖容器，并在根组件 `FlspApp` 中通过 `MultiBlocProvider` 挂载三个纯事件驱动
//   状态机（`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`）与声明式路由 `MaterialApp.router`。
//   为方便无头 Widget 测试（`test/widget_test.dart`），`FlspApp` 暴露三个可选仓储覆写构造参数：传入后直接用测试替身
//   组装 5 个领域用例与 3 个 Bloc，彻底绕开全局 `getIt` 单例与真实网络。
// - 【依赖来源与调用链路】
//   * 上游引导：`fl_app_client_bloc/web/index.html` 加载 `flutter_bootstrap.js` 后执行本文件 `main()`；
//     测试调用：`fl_app_client_bloc/test/widget_test.dart` 与 `fl_app_client_bloc/integration_test/app_e2e_test.dart` 直接挂载 `FlspApp`；
//   * 下游装配：
//     - `fl_app_client_bloc/lib/di/injection.dart`（`getIt`、`configureDependencies`）；
//     - `fl_app_client_bloc/lib/domain/usecases/*.dart`（测试覆写仓储时即时装配的 5 个用例）；
//     - `fl_app_client_bloc/lib/features/{resume,visitor,twin}/bloc/*_bloc.dart`（三大 Bloc）；
//     - `fl_app_client_bloc/lib/router/app_router.dart`（`createAppRouter`）与 `fl_pkg_widget/lib/src/theme/flsp_theme.dart`（`buildFlspTheme()`）。
// - 【数据流向】
//   `main()` 初始化 `getIt` 容器 ──▶ 挂载 `FlspApp` ──▶ `MultiBlocProvider` 实例化三大 Bloc 并立刻派发
//   `ResumeEvent.started()` 与 `VisitorEvent.started()` ──▶ `MaterialApp.router` 渲染 `GoRouter` 匹配的页面。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `FlspApiClient` 及三个仓储接口类型供注册检查与测试覆写参数使用。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入共享 UI 组件库，获取黑·青·橙主题工厂 `buildFlspTheme()`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Bloc 9 Flutter 绑定库，获取 `MultiBlocProvider` 与 `BlocProvider`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 Flutter Web 路径策略库，调用 `usePathUrlStrategy()` 移除浏览器地址栏默认 `/#/` 井号前缀。
import 'package:flutter_web_plugins/url_strategy.dart';
// 引入声明式路由库，用于声明根状态持有的 `GoRouter` 字段类型。
import 'package:go_router/go_router.dart';
// 引入依赖注入注解库，使用标准环境名常量 `Environment.dev`（`'dev'`）。
import 'package:injectable/injectable.dart';
// 引入 Material 3 组件库，提供 `WidgetsFlutterBinding`、`runApp` 与 `MaterialApp.router`。
import 'package:material_ui/material_ui.dart';

// 引入本应用 `get_it` 容器与初始化入口 `configureDependencies`。
import 'di/injection.dart';
// 引入 5 个领域用例，供测试传入模拟仓储时在 `FlspApp.build` 中手动装配 Bloc。
import 'domain/usecases/ask_digital_twin_use_case.dart';
import 'domain/usecases/filter_skills_by_category_use_case.dart';
import 'domain/usecases/load_resume_overview_use_case.dart';
import 'domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'domain/usecases/toggle_project_like_use_case.dart';
// 引入简历、AI 分身与访客三大事件驱动 Bloc。
import 'features/resume/bloc/resume_bloc.dart';
import 'features/twin/bloc/twin_chat_bloc.dart';
import 'features/visitor/bloc/visitor_bloc.dart';
// 引入声明式路由表工厂函数 `createAppRouter`。
import 'router/app_router.dart';

// 【分区】一、应用进程入口函数

/// 纯 Bloc 对照应用的进程启动入口：依次初始化 Flutter 引擎绑定、无井号路径路由策略与编译期 `get_it` 依赖容器。
void main() {
  // 确保 Flutter 引擎底层消息绑定在调用插件和启动界面之前完成初始化。
  WidgetsFlutterBinding.ensureInitialized();
  // 去掉浏览器地址栏默认的 `/#/` 井号前缀，使 `/` 与 `/projects/:slug` 以原生 URL 路径直接可访问。
  usePathUrlStrategy();

  // 通过编译参数 `--dart-define=FLSP_ENV=prod` 在本地开发环境与线上生产环境间切换默认地址，默认 `'dev'`。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  // 判重后再初始化容器，防止热重启或集成测试重复调用 `configureDependencies` 抛出重复注册异常。
  if (!getIt.isRegistered<FlspApiClient>()) {
    configureDependencies(env: envName);
  }

  runApp(const FlspApp());
}

// 【分区】二、根组件与多 Bloc 装配

/// 纯 Bloc 对照应用的根组件，负责长期持有唯一的 `GoRouter` 实例并向整棵组件树提供三个业务 Bloc。
class FlspApp extends StatefulWidget {
  /// 创建根部应用组件；在自动化测试中可传入模拟仓储和指定起始路由路径。
  const FlspApp({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 可选的简历仓储替身（默认 `null` 表示从 `getIt` 取生产实例；`test/widget_test.dart` 传入 Mock 隔离网络）。
    this.resumeRepository,
    // 可选的访客仓储替身（默认 `null` 表示从 `getIt` 取生产实例；测试传入 Mock 隔离网络）。
    this.visitorRepository,
    // 可选的 AI 数字分身仓储替身（默认 `null` 表示从 `getIt` 取生产实例；测试传入 Mock 隔离网络）。
    this.twinRepository,
    // 应用启动时的初始路由路径（默认首页 `'/'`；深链测试可传 `'/projects/flsp-monorepo'`）。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建保存 `GoRouter` 的状态对象；无等效替代注解。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

/// `FlspApp` 的私有状态类，持有长期存活的 `GoRouter` 实例并装配根级 `MultiBlocProvider`。
class _FlspAppState extends State<FlspApp> {
  // 将 `GoRouter` 缓存在状态对象中，防止外层重绘或热重载时重新创建路由器导致当前路径丢失。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.initState`，仅在首次挂载时创建一次路由器；无等效替代注解。
  @override
  void initState() {
    super.initState();
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，应用销毁时释放路由器监听器资源；无等效替代注解。
  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，用 `MultiBlocProvider` 挂载三大 Bloc 并接入路由；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架自动传入。
    BuildContext context,
  ) {
    final overrideResumeRepo = widget.resumeRepository;
    final overrideVisitorRepo = widget.visitorRepository;
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（`flutter_bloc` 多状态机容器）：将三个跨页面共享的 Bloc 扁平挂载到根子树，
    // 避免嵌套三层 `BlocProvider`，并在应用卸载时自动调用每个 Bloc 的 `close()` 释放底层 `StreamController`。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeBloc>（`flutter_bloc` 状态提供组件）：创建简历状态机并在构造瞬间
        // 通过级联 `..add(const ResumeEvent.started())` 触发首屏简历总览加载。
        BlocProvider<ResumeBloc>(
          create:
              (
                // 创建阶段构建上下文（本处无需消费）。
                _,
              ) =>
                  (overrideResumeRepo != null
                        ? ResumeBloc(
                            LoadResumeOverviewUseCase(overrideResumeRepo),
                            const FilterSkillsByCategoryUseCase(),
                          )
                        : getIt<ResumeBloc>())
                    ..add(const ResumeEvent.started()),
        ),
        // 【Widget】BlocProvider<VisitorBloc>（`flutter_bloc` 状态提供组件）：创建访客互动状态机并在构造瞬间
        // 派发 `VisitorEvent.started()` 并发拉取公开留言墙与全部项目点赞统计。
        BlocProvider<VisitorBloc>(
          create:
              (
                // 创建阶段构建上下文（本处无需消费）。
                _,
              ) =>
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
        // 供右侧聊天栏与左侧 3D 人物说话光环跨区域共同订阅。
        BlocProvider<TwinChatBloc>(
          create:
              (
                // 创建阶段构建上下文（本处无需消费）。
                _,
              ) => overrideTwinRepo != null
              ? TwinChatBloc(AskDigitalTwinUseCase(overrideTwinRepo))
              : getIt<TwinChatBloc>(),
        ),
      ],
      // 【Widget】MaterialApp.router（Flutter 官方 Material 3 路由根组件）：挂载黑·青·橙电影主题并把导航控制权交给 `_router`。
      child: MaterialApp.router(
        title: 'flsp · 3D Portfolio (Bloc)',
        debugShowCheckedModeBanner: false,
        theme: buildFlspTheme(),
        routerConfig: _router,
      ),
    );
  }
}
