// =============================================================================
// 【文件定位】纯 Bloc 应用编译期依赖注入配置（fl_app_client_bloc/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端基础设施层 -> 依赖注入装配（di/）。
// - 【作用与原理】
//   本文件声明全局唯一的 `GetIt` 对象容器、`@InjectableInit` 自动扫描入口以及 `DataDependencyModule`
//   外部依赖工厂模块，并按 `dev`（本地开发）和 `prod`（线上生产）两套环境切换后端服务地址。
//   为什么不在 `da_pkg_common` 里直接给仓储类贴 `@lazySingleton`？
//   因为 `da_pkg_common` 是纯 Dart 共享数据包，三套前端（Bloc、Cubit、Riverpod）都要共用它，
//   如果把 `injectable` 注解写进共享包，连使用 Riverpod 的应用也要被迫依赖 `injectable`。
//   因此在应用层用 `@module` 统一注册它们，既保持共享包干净独立，又能让本应用享受自动装配。
// - 【依赖来源】
//   * 完整四级装配链（由 `dart run build_runner build` 自动写入 `lib/di/injection.config.dart`）：
//     1. 环境地址字符串（`@dev` / `@prod` + `@Named(...)`）
//     2. 网络客户端 `FlspApiClient`（`@lazySingleton`）
//     3. 三大共享数据仓储 `ResumeRepository`、`VisitorRepository`、`TwinRepository`（`@lazySingleton`）
//     4. 五个领域业务用例 `LoadResumeOverviewUseCase`、`FilterSkillsByCategoryUseCase`、
//        `SubmitVisitorInquiryUseCase`、`ToggleProjectLikeUseCase`、`AskDigitalTwinUseCase`（`@injectable`）
//     5. 三个事件驱动状态机 `ResumeBloc`、`VisitorBloc`、`TwinChatBloc`（`@injectable`）。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 中的 `main()` 在 `runApp(...)` 之前调用 `configureDependencies(env: ...)`；
//   * 下游消费方：`lib/main.dart` 中的 `FlspApp` 通过 `getIt<ResumeBloc>()` 等取出装配好的状态机。
// - 【对比学习】
//   本文件与后端 Spring 的 `@Configuration` + `@Bean` + `@Profile("dev"/"prod")` 思路一致，
//   只是 `injectable` 在编译期通过代码生成完成全部依赖接线，运行期完全没有反射开销。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

// 【分区】一、编译期地址覆盖常量、全局服务定位器与容器初始化入口

/// 编译期显式覆盖简历微服务地址（`--dart-define=RESUME_API_BASE_URL=...`），未传时默认为空并回退到下方 `@dev` / `@prod` 地址。
/// 【避坑提醒】此前旧版本只读取了 `FLSP_ENV` 而忽略了三个 `*_API_BASE_URL` 覆盖参数，导致双云分别构建或连接 8181 对照栈时无法注入独立域名；
/// 现在无论处于 `dev` 还是 `prod` 环境，只要显式传入对应 `--dart-define` 就会优先生效。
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

/// 全局唯一的 `GetIt` 依赖容器实例，整个应用都通过它按类型取出已经装配好的客户端、仓储、用例和状态机。
final GetIt getIt = GetIt.instance;

/// 启动编译期依赖注入容器，按传入的环境名称注册对应的后端地址、数据仓储、业务用例和状态机。
///
/// 【规则级别】[框架强制] 每当新增或修改带有 `@injectable`、`@lazySingleton`、`@module` 的类及其构造参数后，
/// 都必须在本目录运行 `dart run build_runner build` 重新生成 `injection.config.dart`，切勿手工修改生成文件。
// 【注解】@InjectableInit（来自 `package:injectable`）：告诉代码生成器从这里开始扫描整个包内的
//   依赖注入注解并产出 `injection.config.dart`；`asExtension: true` 会把 `init(...)` 扩展挂到 `GetIt` 上，
//   `preferRelativeImports: true` 让生成代码使用简短的相对路径导入。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

// 【分区】二、外部数据包（da_pkg_common）工厂注册模块

/// 公共数据层与网络地址注册模块，负责把来自 `da_pkg_common` 的纯 Dart 类注册进 `get_it` 容器。
// 【注解】@module（来自 `package:injectable`）：声明这是一个专门提供第三方或共享包实例的工厂类，
//   代码生成器会自动生成一个子类来调用这里的工厂方法和属性，把返回值注册到 `get_it` 容器中。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的网络请求客户端，统一配置三个后端微服务的根地址、连接超时和响应解析。
  // 【注解】@lazySingleton（来自 `package:injectable`）：注册为懒加载全局单例，直到业务代码第一次
  //   真正取用它时才创建实例，之后整个应用运行期间始终共用同一个 HTTP 连接池。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：因为三个服务地址都是 `String` 类型，
    //   用名称标签明确指定此处取出简历服务的地址字符串，避免和另外两个地址搞混。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：按名称取出访客留言与点赞服务的地址字符串，
    //   用于连接本机 8082 端口或线上网关。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：按名称取出 AI 数字分身服务的地址字符串，
    //   用于连接本机 8083 端口或线上网关。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与统计报表数据仓储单例，供 `LoadResumeOverviewUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：仓储类自身不保存界面状态，做成懒加载单例
  //   可以在所有用例之间安全复用，避免重复创建对象。
  @lazySingleton
  ResumeRepository resumeRepository(FlspApiClient apiClient) =>
      ResumeRepository(apiClient);

  /// 注册访客留言墙与项目点赞统计仓储单例，供 `VisitorBloc`、`SubmitVisitorInquiryUseCase` 与
  /// `ToggleProjectLikeUseCase` 共享使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：自动接收上方注册好的 `FlspApiClient` 单例，
  //   并在整个应用生命周期内复用同一份仓储实例。
  @lazySingleton
  VisitorRepository visitorRepository(FlspApiClient apiClient) =>
      VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答仓储单例，供 `AskDigitalTwinUseCase` 注入使用。
  // 【注解】@lazySingleton（来自 `package:injectable`）：声明为懒加载全局单例，统一封装远程问答请求
  //   和断网时的本地简历关键词应答。
  @lazySingleton
  TwinRepository twinRepository(FlspApiClient apiClient) =>
      TwinRepository(apiClient);

  // 【分区】开发环境后端地址（本地联调时直连本机 8081 / 8082 / 8083 三个 Spring Boot 4 微服务）

  /// 提供本地开发环境下的简历微服务地址：优先取 `--dart-define=RESUME_API_BASE_URL`，未传时指向本机 8081 端口。
  // 【注解】@dev（来自 `package:injectable`）：只在传入 `Environment.dev` 初始化容器时生效。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：把本地址标记为简历服务根地址。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl => _resumeApiBaseUrlOverride.isNotEmpty
      ? _resumeApiBaseUrlOverride
      : 'http://localhost:8081';

  /// 提供本地开发环境下的访客互动微服务地址：优先取 `--dart-define=VISITOR_API_BASE_URL`，未传时指向本机 8082 端口。
  // 【注解】@dev（来自 `package:injectable`）：仅在本地开发模式下注册此地址。
  // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：把本地址标记为访客服务根地址。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl => _visitorApiBaseUrlOverride.isNotEmpty
      ? _visitorApiBaseUrlOverride
      : 'http://localhost:8082';

  /// 提供本地开发环境下的 AI 数字分身微服务地址：优先取 `--dart-define=TWIN_API_BASE_URL`，未传时指向本机 8083 端口。
  // 【注解】@dev（来自 `package:injectable`）：仅在本地开发模式下注册此地址。
  // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：把本地址标记为数字分身服务根地址。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl => _twinApiBaseUrlOverride.isNotEmpty
      ? _twinApiBaseUrlOverride
      : 'http://localhost:8083';

  // 【分区】生产环境后端地址（构建时传入 `--dart-define=FLSP_ENV=prod` 与云端域名参数）

  /// 提供线上生产环境的简历服务网关地址：优先取 `--dart-define=RESUME_API_BASE_URL`（方便双云分别指向各自网关），未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：只在传入 `Environment.prod` 初始化容器时生效，
  //   防止本地 `localhost` 地址被误打包到线上版本。
  // 【注解】@Named('resumeBaseUrl')（来自 `package:injectable`）：把生产网关域名标记为简历服务根地址。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl => _resumeApiBaseUrlOverride.isNotEmpty
      ? _resumeApiBaseUrlOverride
      : 'https://api.eneisyou.me';

  /// 提供线上生产环境的访客服务网关地址：优先取 `--dart-define=VISITOR_API_BASE_URL`，未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：仅在生产环境激活时注册此生产域名。
  // 【注解】@Named('visitorBaseUrl')（来自 `package:injectable`）：把生产网关域名标记为访客服务根地址。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl => _visitorApiBaseUrlOverride.isNotEmpty
      ? _visitorApiBaseUrlOverride
      : 'https://api.eneisyou.me';

  /// 提供线上生产环境的数字分身服务网关地址：优先取 `--dart-define=TWIN_API_BASE_URL`，未传时回退至默认域名。
  // 【注解】@prod（来自 `package:injectable`）：仅在生产环境激活时注册此生产域名。
  // 【注解】@Named('twinBaseUrl')（来自 `package:injectable`）：把生产网关域名标记为数字分身服务根地址。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl => _twinApiBaseUrlOverride.isNotEmpty
      ? _twinApiBaseUrlOverride
      : 'https://api.eneisyou.me';
}
