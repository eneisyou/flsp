// =============================================================================
// 【文件定位】纯 Cubit 应用编译期依赖注入配置（fl_app_client_cubit/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端装配层（lib/di/），声明全局唯一的 `GetIt` 对象容器，并通过 `injectable`
//   注解把外部纯 Dart 共享包 `da_pkg_common` 的网络客户端、数据仓储与多环境接口地址注册进容器。
// - 【作用与原理】
//   本文件通过 `injectable` 编译期代码生成机制（零运行期反射，完全兼容 Flutter Web 与树摇优化）
//   完成两项装配工作：
//   1. 解析编译期 `--dart-define` 地址覆盖参数（按「单域独立覆写 -> 统一 `API_BASE_URL` ->
//      环境默认值」三级优先级决策），分别给 `@dev`（本地单体 `http://localhost:8080`）与
//      `@prod`（线上默认域名 `https://api.eneisyou.me`）注册三个命名根地址；
//   2. 通过 `@module` 抽象类 `DataDependencyModule` 把外部包 `da_pkg_common` 中的 `FlspApiClient`
//      与三个数据仓储注册为 `@lazySingleton`（按需首次访问时创建并全局复用）。
//   应用内部标有 `@injectable` 的 5 个领域用例与 3 个 Cubit 则会被 `injectable_generator`
//   自动扫描并生成到同目录的 `fl_app_client_cubit/lib/di/injection.config.dart` 中。
// - 【依赖来源】
//   * 编译期环境变量：`--dart-define=FLSP_ENV=...`、`--dart-define=API_BASE_URL=...`（由
//     `.github/workflows/sit.yaml` 指向 `sp-app-flsp-jpa` 容器，由 `.github/workflows/uat.yaml`
//     指向线上 Cloud Run / FC 3.0 入口）及可选的 3 个单域覆写参数；
//   * 外部类定义：`FlspApiClient`（`da_pkg_common/lib/src/client/flsp_api_client.dart`）与
//     `ResumeRepository` / `VisitorRepository` / `TwinRepository`（`da_pkg_common/lib/src/repository/`）；
//   * 内部自动扫描类：5 个用例（`fl_app_client_cubit/lib/domain/usecases/`）与 3 个 Cubit
//     （`fl_app_client_cubit/lib/features/*/cubit/`）。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/main.dart` 的 `main()` 与
//     `fl_app_client_cubit/integration_test/app_e2e_test.dart` 在启动前调用 `configureDependencies(env: envName)`；
//   * 生成产物：`fl_app_client_cubit/lib/di/injection.config.dart`（由 `dart run build_runner build` 生成，严禁手改）；
//   * 下游消费方：`fl_app_client_cubit/lib/main.dart` 中的 `FlspApp` 调用 `getIt<ResumeCubit>()`、
//     `getIt<VisitorCubit>()` 与 `getIt<TwinChatCubit>()` 一次性解析整条依赖树。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/di/injection.dart` 采用完全一致的 `get_it` + `injectable`
//   容器配置，方便与 Bloc 版并排对比状态层本身，并与 `fl_app_client_riverpod/lib/providers/data_providers.dart`
//   基于 Riverpod `ProviderScope` 的声明式依赖注入做横向比较。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `FlspApiClient` 及三个仓储类。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入服务定位器容器库，提供全局单例容器 `GetIt` 与 `GetIt.instance`。
import 'package:get_it/get_it.dart';
// 引入编译期依赖注入注解库，提供 `@InjectableInit`、`@module`、`@lazySingleton`、`@Named`、`@dev`、`@prod`、`Environment`。
import 'package:injectable/injectable.dart';

// 引入由 `injectable_generator` 生成的扩展方法文件（`fl_app_client_cubit/lib/di/injection.config.dart`），
// 提供下方调用的 `getIt.init(environment: env)` 扩展函数。
import 'injection.config.dart';

// 【分区】编译期后端地址覆写常量、三级地址解析函数与全局容器入口

/// 编译期注入的模块化单体统一后端地址（通过 `--dart-define=API_BASE_URL=...` 传入）；
/// 未传入时为空字符串，由下方 `_resolveEndpoint` 自动回退到对应环境的默认地址。
const String _apiBaseUrlOverride = String.fromEnvironment('API_BASE_URL');

/// 可选的简历域独立接口覆写地址（`--dart-define=RESUME_API_BASE_URL=...`），仅在分域独立调试时使用。
const String _resumeApiBaseUrlOverride = String.fromEnvironment(
  'RESUME_API_BASE_URL',
);

/// 可选的访客域独立接口覆写地址（`--dart-define=VISITOR_API_BASE_URL=...`），仅在分域独立调试时使用。
const String _visitorApiBaseUrlOverride = String.fromEnvironment(
  'VISITOR_API_BASE_URL',
);

/// 可选的 AI 数字分身域独立接口覆写地址（`--dart-define=TWIN_API_BASE_URL=...`），仅在分域独立调试时使用。
const String _twinApiBaseUrlOverride = String.fromEnvironment(
  'TWIN_API_BASE_URL',
);

/// 按「单域独立覆写 -> 统一 `API_BASE_URL` -> 环境默认地址」三级优先级计算最终生效的接口根地址。
String _resolveEndpoint(
  // 来自当前域专属 `--dart-define` 常量（如 `_resumeApiBaseUrlOverride`）的独立覆写地址。
  String specific,
  // 来自下方 `@dev` 或 `@prod` getter 传入的环境兜底默认地址（`http://localhost:8080` 或 `https://api.eneisyou.me`）。
  String fallback,
) {
  // 最高优先级：如果显式指定了某个业务域的独立调试地址，直接使用该地址。
  if (specific.isNotEmpty) {
    return specific;
  }
  // 第二优先级：如果构建时注入了统一的模块化单体入口 `API_BASE_URL`，三个业务域共用该统一地址。
  if (_apiBaseUrlOverride.isNotEmpty) {
    return _apiBaseUrlOverride;
  }
  // 最低优先级：以上两个编译期变量均未传入时，回退到当前环境写定的默认后端地址。
  return fallback;
}

/// 全局唯一的 `GetIt` 依赖容器实例；`fl_app_client_cubit/lib/main.dart` 与
/// `fl_app_client_cubit/integration_test/app_e2e_test.dart` 均通过它查询和解析已注册对象。
final GetIt getIt = GetIt.instance;

/// 初始化由 `injectable_generator` 生成的依赖注册表，根据 `env` 决定启用 `@dev` 还是 `@prod` 的后端地址配置。
///
/// 【规则级别】《框架强制》每当增删 `@injectable` 类或调整构造器参数列表时，
/// 都必须在 `fl_app_client_cubit/` 目录执行 `dart run build_runner build` 重新生成 `injection.config.dart`。
// 【注解】@InjectableInit（来自 `package:injectable`）：
//   1. 实际效果：告诉 `injectable_generator` 在同目录生成 `injection.config.dart`，为 `GetIt` 添加名为 `init`
//      的扩展方法（`asExtension: true`），并在生成文件中使用相对路径导入（`preferRelativeImports: true`）；
//   2. 等效写法：可手写一段逐行调用 `getIt.registerLazySingleton(...)` 与 `getIt.registerFactory(...)` 的初始化函数；
//   3. 选择原因：依赖图随业务增长后手写注册表容易遗漏参数或写错依赖顺序，编译期生成可自动校验完整对象图。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({
  // 目标运行环境名称；来自 `lib/main.dart` 或 `integration_test/app_e2e_test.dart` 读取的 `FLSP_ENV`，默认 `'dev'`。
  String env = Environment.dev,
}) => getIt.init(environment: env);

// 【分区】外部数据包 `da_pkg_common` 与多环境地址注册模块

/// 负责把外部共享包 `da_pkg_common` 中的网络客户端、三个数据仓储以及分环境后端地址注册进 `get_it`。
///
/// 【作用与原理】`da_pkg_common` 刻意保持纯 Dart 零注入框架依赖（以便同时服务 Riverpod、Bloc 与 Cubit 三套前端），
/// 因此无法直接在其源码上标注 `@injectable`，必须由应用层在此处通过 `@module` 抽象类集中声明装配规则。
// 【注解】@module（来自 `package:injectable`）：
//   1. 实际效果：指令 `injectable_generator` 自动生成该抽象类的具体子类，把内部每个方法和 getter
//      转译成对应的 `getIt` 注册语句写入 `injection.config.dart`；
//   2. 等效写法：不使用 `@module`，而在启动函数里手动调用 `getIt.registerLazySingleton<FlspApiClient>(...)` 等注册 API；
//   3. 选择原因：让外部第三方/共享包对象与本应用内部的 `@injectable` 类共用同一张编译期依赖图，由生成器自动解决入参匹配。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的统一 REST 网络客户端，统一维护连接超时、统一响应拆包及三大业务域接口根地址。
  // 【注解】@lazySingleton（来自 `package:injectable`）：
  //   1. 实际效果：将该工厂方法的返回值以懒加载单例方式注册到 `getIt`（首次解析时创建一次，后续复用同一实例）；
  //   2. 等效写法：等效于 `@LazySingleton()` 构造注解，或手写 `getIt.registerLazySingleton<FlspApiClient>(() => ...)`；
  //      区别于 `@singleton`（容器初始化瞬间立即创建），`@lazySingleton` 延迟到真正需要时才创建；
  //   3. 选择原因：`FlspApiClient` 内部持有 HTTP 客户端实例，全局复用可节省连接资源，懒加载可加快首帧启动。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：
    //   1. 实际效果：按名称 `'resumeBaseUrl'` 从容器中精确取出对应 `String` 实例，避免三个 `String` 参数互相冲突；
    //   2. 等效写法：手写 `getIt<String>(instanceName: 'resumeBaseUrl')`；
    //   3. 选择原因：`get_it` 默认按 Dart 类型查找，同为 `String` 的三个地址必须用名称区分；
    // 参数含义与来源：简历域接口根地址，来自下方带 `@Named('resumeBaseUrl')` 的 `@dev` 或 `@prod` getter。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：
    //   1. 实际效果：按名称 `'visitorBaseUrl'` 注入访客域接口根地址；
    //   2. 等效写法：手写 `getIt<String>(instanceName: 'visitorBaseUrl')`；
    //   3. 选择原因：区分三个同类型 `String` 地址依赖；
    // 参数含义与来源：访客域接口根地址，来自下方带 `@Named('visitorBaseUrl')` 的 `@dev` 或 `@prod` getter。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：
    //   1. 实际效果：按名称 `'twinBaseUrl'` 注入 AI 数字分身域接口根地址；
    //   2. 等效写法：手写 `getIt<String>(instanceName: 'twinBaseUrl')`；
    //   3. 选择原因：区分三个同类型 `String` 地址依赖；
    // 参数含义与来源：AI 数字分身域接口根地址，来自下方带 `@Named('twinBaseUrl')` 的 `@dev` 或 `@prod` getter。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与技能统计数据仓储单例，供 `LoadResumeOverviewUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：
  //   1. 实际效果：以懒加载单例注册 `ResumeRepository`，全应用共享同一实例；
  //   2. 等效写法：`@LazySingleton()` 或手写 `getIt.registerLazySingleton<ResumeRepository>(...)`；
  //   3. 选择原因：`ResumeRepository` 本身无可变界面状态，仅封装网络与离线兜底逻辑，全局复用一份即可。
  @lazySingleton
  ResumeRepository resumeRepository(
    // 参数含义与来源：统一 REST 客户端单例，由 `get_it` 自动从上方 `apiClient(...)` 懒加载并注入。
    FlspApiClient apiClient,
  ) => ResumeRepository(apiClient);

  /// 注册访客留言与项目点赞数据仓储单例，供 `VisitorCubit`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase` 共用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：
  //   1. 实际效果：以懒加载单例注册 `VisitorRepository`；
  //   2. 等效写法：`@LazySingleton()` 或手写 `getIt.registerLazySingleton<VisitorRepository>(...)`；
  //   3. 选择原因：访客仓储无页面级局部状态，由两个用例和 `VisitorCubit` 共享同一实例最简洁高效。
  @lazySingleton
  VisitorRepository visitorRepository(
    // 参数含义与来源：统一 REST 客户端单例，由 `get_it` 自动注入。
    FlspApiClient apiClient,
  ) => VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答数据仓储单例，供 `AskDigitalTwinUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：
  //   1. 实际效果：以懒加载单例注册 `TwinRepository`；
  //   2. 等效写法：`@LazySingleton()` 或手写 `getIt.registerLazySingleton<TwinRepository>(...)`；
  //   3. 选择原因：数字分身仓储仅封装 `/api/v1/twin/chat` 请求与离线关键词匹配，无须重复实例化。
  @lazySingleton
  TwinRepository twinRepository(
    // 参数含义与来源：统一 REST 客户端单例，由 `get_it` 自动注入。
    FlspApiClient apiClient,
  ) => TwinRepository(apiClient);

  // 【分区】开发环境后端地址（本地联调时默认直连模块化单体端口 8080）

  /// 本地开发环境的简历域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时默认 `http://localhost:8080`。
  // 【注解】@dev（来自 `package:injectable`）：
  //   1. 实际效果：限定当前依赖项仅在 `configureDependencies(env: 'dev')` 时才注册进容器；
  //   2. 等效写法：`@Environment(Environment.dev)` 或 `@Environment('dev')`；
  //   3. 选择原因：与 `@prod` 互斥隔离开发与线上地址配置，且 `@dev` 书写更简短直观。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：将该 `String` 注册为名称 `'resumeBaseUrl'`，与上方 `apiClient` 首参精准匹配；
  //   2. 等效写法：手写 `getIt.registerFactory<String>(..., instanceName: 'resumeBaseUrl')`；
  //   3. 选择原因：避免多个 `String` 地址在容器里按类型注册时互相覆盖。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl =>
      _resolveEndpoint(_resumeApiBaseUrlOverride, 'http://localhost:8080');

  /// 本地开发环境的访客域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时默认 `http://localhost:8080`。
  // 【注解】@dev + @Named('visitorBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：仅在 `'dev'` 环境下以名称 `'visitorBaseUrl'` 注册访客域接口地址；
  //   2. 等效写法：`@Environment(Environment.dev)` 搭配容器 `instanceName: 'visitorBaseUrl'`；
  //   3. 选择原因：按环境与业务域名称双重定位，支持统一单体端口与独立调试地址切换。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl =>
      _resolveEndpoint(_visitorApiBaseUrlOverride, 'http://localhost:8080');

  /// 本地开发环境的 AI 数字分身域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时默认 `http://localhost:8080`。
  // 【注解】@dev + @Named('twinBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：仅在 `'dev'` 环境下以名称 `'twinBaseUrl'` 注册数字分身域接口地址；
  //   2. 等效写法：`@Environment(Environment.dev)` 搭配容器 `instanceName: 'twinBaseUrl'`；
  //   3. 选择原因：与 `apiClient` 第三个参数 `@Named('twinBaseUrl')` 精确配对。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl =>
      _resolveEndpoint(_twinApiBaseUrlOverride, 'http://localhost:8080');

  // 【分区】生产环境后端地址（构建时传入 `--dart-define=FLSP_ENV=prod --dart-define=API_BASE_URL=...`）

  /// 线上生产环境的简历域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时回退至默认域名 `https://api.eneisyou.me`。
  // 【注解】@prod（来自 `package:injectable`）：
  //   1. 实际效果：限定当前依赖项仅在 `configureDependencies(env: 'prod')` 时才注册进容器；
  //   2. 等效写法：`@Environment(Environment.prod)` 或 `@Environment('prod')`；
  //   3. 选择原因：确保生产构建默认走 HTTPS 云端域名，绝不会意外连到 `localhost`。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：在 `'prod'` 环境下以名称 `'resumeBaseUrl'` 注册简历域地址，与 `apiClient` 参数对齐；
  //   2. 等效写法：手写 `instanceName: 'resumeBaseUrl'`；
  //   3. 选择原因：区分三个同为 `String` 类型的后端根地址。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl =>
      _resolveEndpoint(_resumeApiBaseUrlOverride, 'https://api.eneisyou.me');

  /// 线上生产环境的访客域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时回退至默认域名 `https://api.eneisyou.me`。
  // 【注解】@prod + @Named('visitorBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：仅在 `'prod'` 环境下以名称 `'visitorBaseUrl'` 注册访客域生产根地址；
  //   2. 等效写法：`@Environment(Environment.prod)` 搭配 `instanceName: 'visitorBaseUrl'`；
  //   3. 选择原因：支持 `.github/workflows/uat.yaml` 通过 `API_BASE_URL` 统一指向云端部署地址。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl =>
      _resolveEndpoint(_visitorApiBaseUrlOverride, 'https://api.eneisyou.me');

  /// 线上生产环境的 AI 数字分身域接口根地址：优先采用单域覆写或 `API_BASE_URL`，未传时回退至默认域名 `https://api.eneisyou.me`。
  // 【注解】@prod + @Named('twinBaseUrl')（来自 `package:injectable`）：
  //   1. 实际效果：仅在 `'prod'` 环境下以名称 `'twinBaseUrl'` 注册数字分身域生产根地址；
  //   2. 等效写法：`@Environment(Environment.prod)` 搭配 `instanceName: 'twinBaseUrl'`；
  //   3. 选择原因：与开发配置对称，统一由 `_resolveEndpoint` 决定最终线上入口。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl =>
      _resolveEndpoint(_twinApiBaseUrlOverride, 'https://api.eneisyou.me');
}
