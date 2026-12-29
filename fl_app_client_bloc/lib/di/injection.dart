// =============================================================================
// 【文件定位】纯 Bloc 应用编译期依赖注入配置（fl_app_client_bloc/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端基础设施层 -> 依赖注入装配（`di/`）。
// - 【作用与原理】
//   本文件声明全局唯一的 `GetIt` 对象容器、`@InjectableInit` 代码生成扫描入口以及 `DataDependencyModule`
//   外部依赖工厂模块，并按 `dev`（本地开发）与 `prod`（线上生产）两套环境提供后端服务根地址。
//   为什么不在 `da_pkg_common` 里直接给仓储类贴 `@lazySingleton`？
//   因为 `da_pkg_common` 是纯 Dart 共享数据层，被 Bloc、Cubit、Riverpod 三套前端应用共用；
//   若把 `injectable` 注解写进共享包，使用 Riverpod 的应用就会被迫引入 `injectable` 依赖。
//   因此在应用层通过 `@module` 集中注册共享包类，既保持 `da_pkg_common` 零框架污染，又让本应用享受自动装配。
// - 【依赖来源与装配链】
//   运行 `dart run build_runner build` 后自动产出 `fl_app_client_bloc/lib/di/injection.config.dart`，形成完整五级依赖链：
//   1. 环境后端地址字符串（`@dev` / `@prod` + `@Named(...)`，优先读取 `--dart-define=API_BASE_URL` 及可选分域覆写）；
//   2. 全局 HTTP 客户端 `FlspApiClient`（`@lazySingleton`）；
//   3. 三大共享数据仓储 `ResumeRepository`、`VisitorRepository`、`TwinRepository`（`@lazySingleton`）；
//   4. 五个领域业务用例（`lib/domain/usecases/*.dart` 上的 `@injectable`）；
//   5. 三个事件驱动状态机 `ResumeBloc`、`VisitorBloc`、`TwinChatBloc`（`lib/features/*/bloc/*_bloc.dart` 上的 `@injectable`）。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_bloc/lib/main.dart`（应用启动）与 `fl_app_client_bloc/integration_test/app_e2e_test.dart`（E2E 启动）；
//   * 下游消费方：`fl_app_client_bloc/lib/main.dart` 的 `FlspApp` 通过 `getIt<ResumeBloc>()` 等取出完整装配好的状态机。
// - 【对比学习】
//   本文件等价于后端 Spring 的 `@Configuration` + `@Bean` + `@Profile("dev"/"prod")` + `@Qualifier(...)`，
//   区别在于 `injectable_generator` 在编译期生成纯 Dart 接线代码，运行期完全零反射开销。
// =============================================================================

// 引入纯 Dart 共享数据层，获取需要注册到 `get_it` 的 `FlspApiClient` 及三大仓储类。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入服务定位器容器 `GetIt`。
import 'package:get_it/get_it.dart';
// 引入编译期依赖注入注解库，获取 `@InjectableInit`、`@module`、`@lazySingleton`、`@Named`、`@dev`、`@prod` 与 `Environment`。
import 'package:injectable/injectable.dart';

// 引入由 `injectable_generator` 自动生成的容器注册扩展文件 `injection.config.dart`（提供 `getIt.init(...)`）。
import 'injection.config.dart';

// 【分区】一、编译期地址覆盖常量、全局服务定位器与容器初始化入口

/// 编译期模块化单体统一后端地址（`--dart-define=API_BASE_URL=...`）：
/// 本地默认 `http://localhost:8080`，线上默认 `https://api.eneisyou.me`，由 `.github/workflows/sit.yaml` 与 `uat.yaml` 按环境注入。
const String _apiBaseUrlOverride = String.fromEnvironment('API_BASE_URL');

/// 可选分域覆写简历接口地址（`--dart-define=RESUME_API_BASE_URL=...`）；未传时回退 `_apiBaseUrlOverride` 或环境默认地址。
const String _resumeApiBaseUrlOverride = String.fromEnvironment(
  'RESUME_API_BASE_URL',
);

/// 可选分域覆写访客接口地址（`--dart-define=VISITOR_API_BASE_URL=...`）；未传时回退 `_apiBaseUrlOverride` 或环境默认地址。
const String _visitorApiBaseUrlOverride = String.fromEnvironment(
  'VISITOR_API_BASE_URL',
);

/// 可选分域覆写 AI 数字分身接口地址（`--dart-define=TWIN_API_BASE_URL=...`）；未传时回退 `_apiBaseUrlOverride` 或环境默认地址。
const String _twinApiBaseUrlOverride = String.fromEnvironment(
  'TWIN_API_BASE_URL',
);

/// 按「独立分域覆写 > 全局 `API_BASE_URL` 覆写 > 环境默认地址」三级优先级解析最终接口根地址。
String _resolveEndpoint(
  // 某一业务域专属的编译期覆写环境变量值（如 `_resumeApiBaseUrlOverride`）。
  String specific,
  // 两个覆写均未传入时使用的环境保底默认地址（开发环境 `'http://localhost:8080'`，生产环境 `'https://api.eneisyou.me'`）。
  String fallback,
) {
  if (specific.isNotEmpty) {
    return specific;
  }
  if (_apiBaseUrlOverride.isNotEmpty) {
    return _apiBaseUrlOverride;
  }
  return fallback;
}

/// 全局唯一的 `GetIt` 服务定位器单例，应用各入口通过 `getIt<T>()` 按类型获取已完成依赖装配的实例。
final GetIt getIt = GetIt.instance;

/// 启动编译期依赖注入容器，按传入环境名称激活对应 `@dev` / `@prod` 地址并注册全部单例与工厂依赖。
///
/// 【规则级别】《框架强制》 凡新增或修改带有 `@injectable`、`@lazySingleton`、`@module` 的类及其构造参数后，
/// 都必须运行 `dart run build_runner build --delete-conflicting-outputs` 重新生成 `injection.config.dart`，切勿手工改生成文件。
// 【注解】@InjectableInit（来自 `package:injectable`）：
// - 实际效果：指示 `injectable_generator` 扫描本包内所有注入注解并生成 `injection.config.dart` 中的 `GetItInjectableX.init(...)` 扩展方法；
//   `initializerName: 'init'` 指定方法名，`preferRelativeImports: true` 让生成代码使用简短相对导入，`asExtension: true` 将方法挂成 `GetIt` 扩展；
// - 等效写法：不使用代码生成时，必须手工编写函数逐一调用 `getIt.registerLazySingleton(...)` 与 `getIt.registerFactory(...)` 并手动处理环境判断；
// - 选用理由：新增用例或修改构造参数后自动重新生成，彻底杜绝手工接线漏注册或循环依赖问题。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({
  // 当前激活的环境名称（默认 `Environment.dev` 即 `'dev'`；构建生产包时由 `main.dart` 传入 `'prod'`），
  // 决定下方 `@dev` 与 `@prod` 两组地址 getter 中哪一组被注册进 `getIt`。
  String env = Environment.dev,
}) => getIt.init(environment: env);

// 【分区】二、外部数据包（da_pkg_common）工厂注册模块

/// 公共数据层与网络地址注册模块，负责将来自 `da_pkg_common` 的纯 Dart 客户端与三大仓储注册进 `get_it` 容器。
// 【注解】@module（来自 `package:injectable`）：
// - 实际效果：告诉代码生成器本抽象类是第三方/跨包类型工厂，生成器会自动生成私有实现子类 `_$DataDependencyModule` 并依次注册其中每个方法/getter 的返回值；
// - 等效写法：与 `@Module()` 完全等效（`@module` 是 `const Module()` 的简写常量）；概念上对应后端 Spring 的 `@Configuration` 工厂类；
// - 选用理由：无需侵入修改共享包 `da_pkg_common`，即可把共享包中的纯 Dart 类无缝纳入本应用的 `get_it` 容器。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的网络请求客户端，默认指向模块化单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）统一根地址，并支持按业务域独立覆写。
  // 【注解】@lazySingleton（来自 `package:injectable`）：
  // - 实际效果：在 `injection.config.dart` 中生成 `gh.lazySingleton<FlspApiClient>(...)`，直到首次读取时才实例化并在整个应用生命周期内复用同一份 Dio 连接池；
  // - 等效写法：与 `@LazySingleton()` 完全等效；区别于 `@singleton`（在 `init()` 启动时立刻实例化）与 `@injectable`（每次取用新建实例）；
  // - 选用理由：既缩短首帧启动耗时，又保证全应用共享同一套 HTTP 客户端连接池。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：
    // - 实际效果：在存在多个 `String` 类型注册项时，按 `instanceName: 'resumeBaseUrl'` 精确取出简历接口根地址；
    // - 等效写法：近似于 `@named`（按参数名自动推导名称）或 Spring 的 `@Qualifier("resumeBaseUrl")`，显式写字符串字面量可避免参数重命名导致注入错位；
    // - 选用理由：三个后端地址同为 `String` 类型，必须靠名称限定符区分。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 按名称限定符 `'visitorBaseUrl'` 取出当前环境的访客接口根地址（默认复用 `API_BASE_URL`）。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 按名称限定符 `'twinBaseUrl'` 取出当前环境的 AI 数字分身接口根地址（默认复用 `API_BASE_URL`）。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与统计报表数据仓储单例，供 `LoadResumeOverviewUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态仓储按需懒加载并全局共享单例，等效于 `@LazySingleton()`。
  @lazySingleton
  ResumeRepository resumeRepository(
    // 由上方 `apiClient(...)` 注册进 `getIt` 并自动传入的全局共享 HTTP 客户端。
    FlspApiClient apiClient,
  ) => ResumeRepository(apiClient);

  /// 注册访客留言墙与项目点赞统计仓储单例，供 `VisitorBloc`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase` 共享。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态访客仓储按需懒加载并全局共享单例，等效于 `@LazySingleton()`。
  @lazySingleton
  VisitorRepository visitorRepository(
    // 由上方 `apiClient(...)` 注册进 `getIt` 并自动传入的全局共享 HTTP 客户端。
    FlspApiClient apiClient,
  ) => VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答仓储单例，供 `AskDigitalTwinUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态 AI 分身仓储按需懒加载并全局共享单例，等效于 `@LazySingleton()`。
  @lazySingleton
  TwinRepository twinRepository(
    // 由上方 `apiClient(...)` 注册进 `getIt` 并自动传入的全局共享 HTTP 客户端。
    FlspApiClient apiClient,
  ) => TwinRepository(apiClient);

  // 【分区】开发环境后端地址（本地联调时直连模块化单体默认端口 8080）

  /// 提供本地开发环境下的简历接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时指向本机 `8080` 端口。
  // 【注解】@dev（来自 `package:injectable`）：
  // - 实际效果：仅当 `configureDependencies(env: 'dev')` 时注册此绑定；
  // - 等效写法：完全等效于 `@Environment(Environment.dev)`（即 `@Environment('dev')`，源码中 `@dev` 就是它的常量简写），对应 Spring 的 `@Profile("dev")`；
  // - 选用理由：写法简短直观，配合下方 `@Named('resumeBaseUrl')` 在开发态绑定本地地址。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl =>
      _resolveEndpoint(_resumeApiBaseUrlOverride, 'http://localhost:8080');

  /// 提供本地开发环境下的访客互动接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时指向本机 `8080` 端口。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl =>
      _resolveEndpoint(_visitorApiBaseUrlOverride, 'http://localhost:8080');

  /// 提供本地开发环境下的 AI 数字分身接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时指向本机 `8080` 端口。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl =>
      _resolveEndpoint(_twinApiBaseUrlOverride, 'http://localhost:8080');

  // 【分区】生产环境后端地址（构建时传入 `--dart-define=FLSP_ENV=prod --dart-define=API_BASE_URL=...`）

  /// 提供线上生产环境的简历接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时回退至默认生产域名。
  // 【注解】@prod（来自 `package:injectable`）：仅当 `configureDependencies(env: 'prod')` 时注册此绑定，
  // 完全等效于 `@Environment(Environment.prod)`，对应后端 Spring 的 `@Profile("prod")`。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl =>
      _resolveEndpoint(_resumeApiBaseUrlOverride, 'https://api.eneisyou.me');

  /// 提供线上生产环境的访客接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时回退至默认生产域名。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl =>
      _resolveEndpoint(_visitorApiBaseUrlOverride, 'https://api.eneisyou.me');

  /// 提供线上生产环境的数字分身接口根地址：优先取独立覆写或 `API_BASE_URL`，未传时回退至默认生产域名。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl =>
      _resolveEndpoint(_twinApiBaseUrlOverride, 'https://api.eneisyou.me');
}
