// =============================================================================
// 【文件定位】纯 Cubit 对照应用启动入口（fl_app_client_cubit/lib/main.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端应用启动入口层（lib/main.dart），负责初始化 Flutter 运行时、配置浏览器
//   URL 路径策略、启动 `get_it` 依赖注入容器、缓存唯一路由实例并挂载三个根级 Cubit。
// - 【作用与原理】
//   本文件按严格顺序完成四件事：
//   1. 在 `main()` 中调用 `WidgetsFlutterBinding.ensureInitialized()` 与 `usePathUrlStrategy()`，
//      去掉浏览器地址栏默认的 `/#/` 井号前缀，使 `/projects/:slug` 保持标准路径形态；
//   2. 读取编译期参数 `FLSP_ENV`（默认 `Environment.dev`），仅当 `getIt` 尚未注册 `FlspApiClient`
//      时调用 `configureDependencies(env: envName)` 完成整条对象图的注册，避免热重启或测试重复注册；
//   3. 在 `_FlspAppState` 中持久化缓存唯一的 `GoRouter` 实例，防止组件树重建时重新创建路由器
//      而把用户强制重置回首页 `'/'`；
//   4. 使用 `MultiBlocProvider` 在路由根部之上提供 `ResumeCubit`、`VisitorCubit` 与 `TwinChatCubit`，
//      并在创建瞬间调用 `..load()` 与 `..loadInitial()` 并行拉取首屏简历数据与访客数据。
// - 【依赖来源】
//   * 正常浏览器运行时：三个 Cubit 均从 `fl_app_client_cubit/lib/di/injection.dart` 配置的全局
//     `getIt` 容器解析，容器按 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注入 5 个
//     领域用例与 3 个数据仓储；
//   * Widget 自动化测试时（`fl_app_client_cubit/test/widget_test.dart`）：可通过 `FlspApp` 的三个
//     可选仓储构造参数传入 `mocktail` 模拟仓储；此时本文件仍会用 5 个真实领域用例包住模拟仓储来
//     手动构造三个 Cubit，既隔离真实 HTTP 请求，又完整验证真实的用例与 Cubit 协作链路。
// - 【调用链路】
//   * 上游引导方：`fl_app_client_cubit/web/index.html` 加载 `flutter_bootstrap.js` 后调用本文件 `main()`；
//     端到端测试 `fl_app_client_cubit/integration_test/app_e2e_test.dart` 与组件测试
//     `fl_app_client_cubit/test/widget_test.dart` 也直接挂载本文件导出的 `FlspApp`；
//   * 下游装配方：`fl_app_client_cubit/lib/di/injection.dart`（`getIt` / `configureDependencies`）、
//     `fl_app_client_cubit/lib/router/app_router.dart`（`createAppRouter`）、5 个领域用例、
//     3 个 Cubit 以及 `fl_pkg_widget/lib/src/theme/flsp_theme.dart`（`buildFlspTheme`）。
// - 【数据流向】
//   `main()` ──▶ `configureDependencies(env: envName)` 注册 `get_it` 对象图
//   ──▶ `runApp(const FlspApp())` ──▶ `MultiBlocProvider` 创建三大 Cubit 并立刻触发 `load()` 与 `loadInitial()`
//   ──▶ `MaterialApp.router` 将地址栏交给 `_router` ──▶ 挂载 `PortfolioShellPage` 渲染整站界面。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），用于引用 `FlspApiClient`
// 及 `ResumeRepository`、`VisitorRepository`、`TwinRepository` 类型。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入共享展示组件包（`fl_pkg_widget/lib/fl_pkg_widget.dart`），提供 `buildFlspTheme()` 主题工厂。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 `flutter_bloc` 状态管理包，提供 `MultiBlocProvider` 与 `BlocProvider` 向子树提供 Cubit 实例。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 Flutter Web 路径策略工具，提供 `usePathUrlStrategy()` 移除浏览器地址栏 `#` 哈希前缀。
import 'package:flutter_web_plugins/url_strategy.dart';
// 引入 `go_router` 声明式路由包，提供 `GoRouter` 类型用于持有全局路由器引用。
import 'package:go_router/go_router.dart';
// 引入 `injectable` 包，仅使用其内置环境名常量 `Environment.dev`（值为 `'dev'`）。
import 'package:injectable/injectable.dart';
// 引入 Material 3 组件库，提供 `WidgetsFlutterBinding`、`StatefulWidget`、`MaterialApp.router` 等基础类。
import 'package:material_ui/material_ui.dart';

// 引入本应用的 `get_it` 容器声明与初始化函数 `configureDependencies`（`fl_app_client_cubit/lib/di/injection.dart`）。
import 'di/injection.dart';
// 引入 AI 数字分身问答用例（`fl_app_client_cubit/lib/domain/usecases/ask_digital_twin_use_case.dart`），
// 供测试模式注入模拟 `TwinRepository` 时手动组装 `TwinChatCubit`。
import 'domain/usecases/ask_digital_twin_use_case.dart';
// 引入按分类筛选技能用例（`fl_app_client_cubit/lib/domain/usecases/filter_skills_by_category_use_case.dart`），
// 供测试模式手动组装 `ResumeCubit`。
import 'domain/usecases/filter_skills_by_category_use_case.dart';
// 引入首屏简历总览加载用例（`fl_app_client_cubit/lib/domain/usecases/load_resume_overview_use_case.dart`），
// 供测试模式注入模拟 `ResumeRepository` 时手动组装 `ResumeCubit`。
import 'domain/usecases/load_resume_overview_use_case.dart';
// 引入访客留言提交用例（`fl_app_client_cubit/lib/domain/usecases/submit_visitor_inquiry_use_case.dart`），
// 供测试模式注入模拟 `VisitorRepository` 时手动组装 `VisitorCubit`。
import 'domain/usecases/submit_visitor_inquiry_use_case.dart';
// 引入项目乐观点赞用例（`fl_app_client_cubit/lib/domain/usecases/toggle_project_like_use_case.dart`），
// 供测试模式注入模拟 `VisitorRepository` 时手动组装 `VisitorCubit`。
import 'domain/usecases/toggle_project_like_use_case.dart';
// 引入简历模块方法驱动状态管理器（`fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart`）。
import 'features/resume/cubit/resume_cubit.dart';
// 引入 AI 数字分身对话方法驱动状态管理器（`fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart`）。
import 'features/twin/cubit/twin_chat_cubit.dart';
// 引入访客留言与点赞方法驱动状态管理器（`fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart`）。
import 'features/visitor/cubit/visitor_cubit.dart';
// 引入本应用声明式路由工厂 `createAppRouter`（`fl_app_client_cubit/lib/router/app_router.dart`）。
import 'router/app_router.dart';

// 【分区】进程启动入口函数

/// 纯 Cubit 对照应用的启动入口，依次初始化 Flutter 引擎绑定、浏览器路径策略与 `get_it` 依赖容器。
void main() {
  // 确保 Flutter 框架与底层渲染引擎、平台通道的绑定已完成，之后才能安全调用 Web URL 策略等接口。
  WidgetsFlutterBinding.ensureInitialized();
  // 开启浏览器 History API 的 Path URL 策略，去掉地址栏默认的 `/#/` 前缀，使 `/projects/:slug` 路径干净。
  usePathUrlStrategy();

  // 从编译期 `--dart-define=FLSP_ENV=...` 读取运行环境标识；未显式传入时默认使用开发环境 `'dev'`。
  // 在 `.github/workflows/uat.yaml` 构建线上包时会传入 `prod`。
  const envName = String.fromEnvironment(
    'FLSP_ENV',
    defaultValue: Environment.dev,
  );
  // 守卫判断：检查全局 `getIt` 容器里是否已注册过 `FlspApiClient`，防止热重启或重复入口调用触发重复注册异常。
  if (!getIt.isRegistered<FlspApiClient>()) {
    // 执行由 `injectable_generator` 生成的注册表，按 `envName` 装载后端地址、客户端、仓储、用例与 Cubit。
    configureDependencies(env: envName);
  }

  // 启动 Flutter 渲染循环，将不可变的根组件 `FlspApp` 挂载到浏览器画布上。
  runApp(const FlspApp());
}

// 【分区】根部应用组件与路由生命周期管理

/// 纯 Cubit 对照应用的根组件，负责持有唯一 `GoRouter` 实例并向整棵组件树提供三个根级 Cubit。
class FlspApp extends StatefulWidget {
  /// 构造纯 Cubit 应用根组件；三个可选仓储参数仅用于 Widget 测试替换真实网络依赖，生产运行均留空由 `getIt` 解析。
  const FlspApp({
    // 透传给 `StatefulWidget` 基类的组件标识键，由 Flutter 框架在重建比对时使用。
    super.key,
    // 可选的简历数据仓储替身；由 `fl_app_client_cubit/test/widget_test.dart` 传入以隔离网络，正常运行时为 `null`。
    this.resumeRepository,
    // 可选的访客数据仓储替身；由 `fl_app_client_cubit/test/widget_test.dart` 传入，正常运行时为 `null`。
    this.visitorRepository,
    // 可选的 AI 数字分身仓储替身；由 `fl_app_client_cubit/test/widget_test.dart` 传入，正常运行时为 `null`。
    this.twinRepository,
    // 应用首次挂载时的初始路由地址，默认 `'/'` 进入首页，测试中可传入 `'/projects/flsp-monorepo'` 验证直达深链。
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

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：向编译器声明本方法意在覆写父类 `StatefulWidget.createState`，若签名不匹配则在分析期报错；
  //   2. 等效写法：不写注解也能通过编译（Dart 仅凭同名签名即构成覆写），但会触发 `annotate_overrides` 规范告警；
  //   3. 选择原因：显式标注覆写意图，防止父类接口变动时悄然退化成普通自定义方法。
  @override
  State<FlspApp> createState() => _FlspAppState();
}

/// `FlspApp` 的内部状态类，专门用于持久化保存唯一的 `GoRouter` 实例并在卸载时释放它。
class _FlspAppState extends State<FlspApp> {
  // 在状态对象生命周期内只初始化一次的全局路由器实例，防止 `build()` 重复执行时重建路由器导致当前路由丢失。
  late final GoRouter _router;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `State.initState` 生命周期钩子，确保路由器只在根组件首次挂上组件树时创建一次；
  //   2. 等效写法：省略注解语法上仍会覆写，但违背 `flutter_lints` 的 `annotate_overrides` 规则；
  //   3. 选择原因：明确标记 Flutter 状态初始化入口，保证 `_router` 在首次 `build()` 前就绪。
  @override
  void initState() {
    // 按 Flutter 生命周期约定先执行父类 `State.initState()` 初始化逻辑。
    super.initState();
    // 调用 `fl_app_client_cubit/lib/router/app_router.dart` 中的 `createAppRouter`，传入初始路径创建路由表。
    _router = createAppRouter(initialLocation: widget.initialLocation);
  }

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `State.dispose` 生命周期钩子，在根组件永久销毁时回收 `_router` 持有的监听器；
  //   2. 等效写法：省略注解语法等效但会触发静态分析告警；
  //   3. 选择原因：防止在多次运行 `testWidgets` 时残留旧路由器监听导致内存泄漏。
  @override
  void dispose() {
    // 主动释放 `GoRouter` 内部的路由信息解析器与通知监听器。
    _router.dispose();
    // 按 Flutter 约定在清理自有资源后再调用父类 `State.dispose()`。
    super.dispose();
  }

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `State.build`，构建根级 `MultiBlocProvider` 与 `MaterialApp.router` 组件树；
  //   2. 等效写法：省略注解语法等效，但 `flutter_lints` 会要求补全；
  //   3. 选择原因：清晰标识 Flutter 界面树装配入口。
  @override
  Widget build(
    // Flutter 框架传入的当前组件树上下文对象，供框架追踪元素树位置。
    BuildContext context,
  ) {
    // 将可空成员变量提取为局部只读变量，便于 Dart 空安全类型提升在下方三元表达式中直接使用非空类型。
    final overrideResumeRepo = widget.resumeRepository;
    // 提取可选的访客仓储替身引用（来自 `FlspApp.visitorRepository`）。
    final overrideVisitorRepo = widget.visitorRepository;
    // 提取可选的数字分身仓储替身引用（来自 `FlspApp.twinRepository`）。
    final overrideTwinRepo = widget.twinRepository;

    // 【Widget】MultiBlocProvider（来自 `package:flutter_bloc`）：
    //   将多个同级 `BlocProvider` 展平为一个列表挂载在 `MaterialApp.router` 之上，
    //   确保首页 `/` 与项目详情 `/projects/:slug` 共用同一批 Cubit 实例，并在卸载时自动调用各自的 `close()`。
    return MultiBlocProvider(
      providers: [
        // 【Widget】BlocProvider<ResumeCubit>（来自 `package:flutter_bloc`）：
        //   懒创建并在挂载后提供简历域状态管理器，立即级联调用 `..load()` 触发首屏简历与统计加载。
        BlocProvider<ResumeCubit>(
          create:
              (
                // `BlocProvider` 传入的创建上下文；本工厂无需从上下文查依赖，故使用下划线忽略。
                _,
              ) =>
                  // 若测试传入了模拟简历仓储，则用它和两个真实用例手动构造 `ResumeCubit`；否则由 `getIt` 解析。
                  (overrideResumeRepo != null
                        ? ResumeCubit(
                            LoadResumeOverviewUseCase(overrideResumeRepo),
                            const FilterSkillsByCategoryUseCase(),
                          )
                        : getIt<ResumeCubit>())
                    // 级联触发首屏异步加载方法，使打开网页后立刻发出请求拉取个人资料、技能、履历与作品集。
                    ..load(),
        ),
        // 【Widget】BlocProvider<VisitorCubit>（来自 `package:flutter_bloc`）：
        //   提供访客留言与点赞状态管理器，并在创建瞬间级联调用 `..loadInitial()` 并行拉取留言墙和点赞统计。
        BlocProvider<VisitorCubit>(
          create:
              (
                // `BlocProvider` 传入的创建上下文；此处无需使用故忽略。
                _,
              ) =>
                  // 若测试传入了模拟访客仓储，则将其同时注入 `VisitorCubit` 与两个访客用例；否则由 `getIt` 解析。
                  (overrideVisitorRepo != null
                        ? VisitorCubit(
                            overrideVisitorRepo,
                            SubmitVisitorInquiryUseCase(overrideVisitorRepo),
                            ToggleProjectLikeUseCase(overrideVisitorRepo),
                          )
                        : getIt<VisitorCubit>())
                    // 级联触发首屏访客数据初始化，并发拉取公开留言墙与项目点赞统计表。
                    ..loadInitial(),
        ),
        // 【Widget】BlocProvider<TwinChatCubit>（来自 `package:flutter_bloc`）：
        //   提供 AI 数字分身多轮对话状态管理器；初始状态已自带欢迎气泡与默认推荐问题，无需额外发起首屏请求。
        BlocProvider<TwinChatCubit>(
          create:
              (
                // `BlocProvider` 传入的创建上下文；此处无需使用故忽略。
                _,
              ) =>
                  // 若测试传入了模拟分身仓储，则用它包装真实 `AskDigitalTwinUseCase` 构造 Cubit；否则由 `getIt` 解析。
                  overrideTwinRepo != null
                  ? TwinChatCubit(AskDigitalTwinUseCase(overrideTwinRepo))
                  : getIt<TwinChatCubit>(),
        ),
      ],
      // 【Widget】MaterialApp.router（来自 `package:material_ui`）：
      //   Flutter 声明式路由根应用组件，挂载全站共享视觉主题并将页面栈控制权完整交给 `_router`。
      child: MaterialApp.router(
        // 浏览器标签页与任务切换器显示的应用标题，标明当前为 Cubit 对照版本。
        title: 'flsp · 3D Portfolio (Cubit)',
        // 关闭右上角红色 `DEBUG` 斜角标带，避免遮挡顶部悬浮导航栏按钮。
        debugShowCheckedModeBanner: false,
        // 应用 `fl_pkg_widget/lib/src/theme/flsp_theme.dart` 中 `buildFlspTheme()` 定义的黑·青·橙 Material 3 主题。
        theme: buildFlspTheme(),
        // 绑定在 `initState()` 中创建的唯一 `GoRouter` 实例，接管 `/` 与 `/projects/:slug` 路径解析。
        routerConfig: _router,
      ),
    );
  }
}
