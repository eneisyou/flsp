// =============================================================================
// 【文件定位】纯 Cubit 应用编译期依赖注入配置（fl_app_client_cubit/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端装配层（di/），负责声明全局唯一的 `GetIt` 对象容器并注册外部数据包 `da_pkg_common` 中的类。
// - 【作用与原理】
//   本文件通过 `injectable` 注解告诉代码生成器两件事：
//   1. 按 `dev`（本地联调 8081/8082/8083）和 `prod`（线上统一域名）两套环境分别提供后端微服务地址；
//   2. 将外部包 `da_pkg_common` 中无法直接加 `@injectable` 注解的 `FlspApiClient` 与三个数据仓储注册为全局懒加载单例。
//   与此同时，本应用内部标有 `@injectable` 的 5 个领域用例和 3 个 Cubit 会被代码生成器自动扫描并写入
//   `lib/di/injection.config.dart`，运行期间无需反射就能完成整条依赖链的组装。
// - 【依赖来源】
//   * 服务地址字符串：来自下方 `DataDependencyModule` 的 `@dev` / `@prod` 只读属性，通过 `@Named(...)` 区分三个不同服务；
//   * `FlspApiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）：由 `DataDependencyModule.apiClient(...)` 创建为 `@lazySingleton`；
//   * `ResumeRepository` / `VisitorRepository` / `TwinRepository`（定义于 `da_pkg_common/lib/src/repository/`）：
//     均由 `DataDependencyModule` 接收上面的 `FlspApiClient` 单例创建为 `@lazySingleton`；
//   * 5 个业务用例（位于 `lib/domain/usecases/`）与 3 个 Cubit（位于 `lib/features/*/cubit/`）：
//     均通过各自类上的 `@injectable` 注解自动注册进 `get_it`，无需在本文件手动逐个填写。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 中的 `main()` 在启动首帧前执行 `configureDependencies(env: envName)`；
//   * 编译期生成文件：`lib/di/injection.config.dart`（由 `dart run build_runner build` 生成，严禁手改）；
//   * 下游消费方：`lib/main.dart` 中的 `FlspApp` 通过 `getIt<ResumeCubit>()`、`getIt<VisitorCubit>()`、
//     `getIt<TwinChatCubit>()` 一次性拉起整条“Cubit -> 用例 -> 仓储 -> 网络客户端”对象树。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/di/injection.dart` 采用完全一致的 `get_it` + `injectable` 注册策略，
//   方便把 Bloc 与 Cubit 两套应用并排对照时聚焦于状态管理本身，也方便再与 `fl_app_client_riverpod`
//   基于 `ProviderScope` 的依赖注入方式做横向比较。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

// 【分区】编译期地址覆盖常量、全局依赖容器与初始化入口

/// 编译期显式覆盖简历微服务地址（`--dart-define=RESUME_API_BASE_URL=...`），未传时默认为空并回退到下方 `@dev` / `@prod` 地址。
const String _resumeApiBaseUrlOverride = String.fromEnvironment(
  'RESUME_API_BASE_URL',
);

/// 编译期显式覆盖访客互动微服务地址（`--dart-define=VISITOR_API_BASE_URL=...`）。
const String _visitorApiBaseUrlOverride = String.fromEnvironment(
  'VISITOR_API_BASE_URL',
);

/// 编译期显式覆盖 AI 数字分身微服务地址（`--dart-define=TWIN_API_BASE_URL=...`）。
const String _twinApiBaseUrlOverride = String.fromEnvironment(
  'TWIN_API_BASE_URL',
);

/// 全局唯一的 `GetIt` 依赖容器实例，用来按类型取出已注册的网络客户端、数据仓储、业务用例和 Cubit。
final GetIt getIt = GetIt.instance;

/// 初始化编译期生成的依赖注册表，根据传入的环境名称选择注册开发地址或线上地址。
///
/// 【规则级别】[框架强制] 每当新增、删除 `@injectable` 类或修改构造器参数后，
/// 都必须在 `fl_app_client_cubit/` 目录重新运行 `dart run build_runner build` 更新 `injection.config.dart`。
// 【注解】@InjectableInit（来自 `package:injectable`）：声明代码生成器的初始化入口；
//   `asExtension: true` 会为 `GetIt` 生成 `getIt.init(...)` 扩展方法，`preferRelativeImports: true` 让生成代码使用相对导入。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

// 【分区】外部数据包 `da_pkg_common` 依赖注册模块

/// 负责把外部共享包 `da_pkg_common` 里的网络客户端、三个数据仓储以及分环境服务地址注册进 `get_it`。
///
/// 【作用与原理】`FlspApiClient` 和三个 `Repository` 定义在纯 Dart 共享包 `da_pkg_common` 中，
/// 该包刻意不依赖 `injectable`，因此需要在应用层通过 `@module` 抽象类集中向容器声明它们的创建方式。
// 【注解】@module（来自 `package:injectable`）：告诉代码生成器自动实现当前抽象类，并将其中所有方法和属性注册为依赖提供者。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的统一 REST 客户端，负责管理连接超时、统一响应解析以及三个后端微服务的根地址。
  // 【注解】@lazySingleton（来自 `package:injectable`）：懒加载单例——首次真正发起请求时才创建实例，
  //   之后全应用三个数据仓储始终共用同一个客户端和连接池。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：按名称取出代表简历微服务地址的字符串，
    //   避免三个同样是 `String` 类型的服务地址在容器里互相冲突。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：按名称取出访客留言与点赞微服务的根地址。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：按名称取出 AI 数字分身微服务的根地址。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与技能统计报表数据仓储单例，供 `LoadResumeOverviewUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态仓储全应用只需一份实例，按需懒加载创建。
  @lazySingleton
  ResumeRepository resumeRepository(FlspApiClient apiClient) =>
      ResumeRepository(apiClient);

  /// 注册访客留言与项目点赞统计数据仓储单例，供 `VisitorCubit`、`SubmitVisitorInquiryUseCase` 与 `ToggleProjectLikeUseCase` 共用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态仓储注册为全局懒加载单例。
  @lazySingleton
  VisitorRepository visitorRepository(FlspApiClient apiClient) =>
      VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答数据仓储单例，供 `AskDigitalTwinUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：无状态仓储注册为全局懒加载单例。
  @lazySingleton
  TwinRepository twinRepository(FlspApiClient apiClient) =>
      TwinRepository(apiClient);

  // 【分区】开发环境后端地址（本地联调时直连 8081、8082、8083 三个微服务端口）

  /// 本地开发环境的简历微服务根地址：优先取 `--dart-define=RESUME_API_BASE_URL`，未传时指向本机 8081 端口。
  // 【注解】@dev（来自 `package:injectable`）：只在传入 `Environment.dev` 时注册本地址。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：将该地址标记为简历服务入口。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl => _resumeApiBaseUrlOverride.isNotEmpty
      ? _resumeApiBaseUrlOverride
      : 'http://localhost:8081';

  /// 本地开发环境的访客互动微服务根地址：优先取 `--dart-define=VISITOR_API_BASE_URL`，未传时指向本机 8082 端口。
  // 【注解】@dev（来自 `package:injectable`）：只在开发环境生效。
  // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：将该地址标记为访客服务入口。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl => _visitorApiBaseUrlOverride.isNotEmpty
      ? _visitorApiBaseUrlOverride
      : 'http://localhost:8082';

  /// 本地开发环境的 AI 数字分身微服务根地址：优先取 `--dart-define=TWIN_API_BASE_URL`，未传时指向本机 8083 端口。
  // 【注解】@dev（来自 `package:injectable`）：只在开发环境生效。
  // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：将该地址标记为数字分身服务入口。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl => _twinApiBaseUrlOverride.isNotEmpty
      ? _twinApiBaseUrlOverride
      : 'http://localhost:8083';

  // 【分区】生产环境后端地址（构建时传入 `--dart-define=FLSP_ENV=prod` 与云端网关地址）

  /// 线上生产环境的简历服务统一网关地址：优先取 `--dart-define=RESUME_API_BASE_URL`，未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：只在传入 `Environment.prod` 时注册，避免把本地地址带到线上。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：将该地址标记为简历服务入口。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl => _resumeApiBaseUrlOverride.isNotEmpty
      ? _resumeApiBaseUrlOverride
      : 'https://api.eneisyou.me';

  /// 线上生产环境的访客服务统一网关地址：优先取 `--dart-define=VISITOR_API_BASE_URL`，未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：只在生产环境生效。
  // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：将该地址标记为访客服务入口。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl => _visitorApiBaseUrlOverride.isNotEmpty
      ? _visitorApiBaseUrlOverride
      : 'https://api.eneisyou.me';

  /// 线上生产环境的 AI 数字分身服务统一网关地址：优先取 `--dart-define=TWIN_API_BASE_URL`，未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：只在生产环境生效。
  // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：将该地址标记为数字分身服务入口。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl => _twinApiBaseUrlOverride.isNotEmpty
      ? _twinApiBaseUrlOverride
      : 'https://api.eneisyou.me';
}
