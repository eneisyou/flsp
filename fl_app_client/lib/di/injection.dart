// =============================================================================
// 【L1 文件定位】编译期依赖注入（DI）装配入口与网络模块定义（fl_app_client/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 职责：声明全局唯一 `GetIt` 服务定位器、`@InjectableInit` 扫描入口及 `NetworkModule`
//   第三方依赖工厂，按 `dev` / `prod` 环境隔离注入后端三个微服务的 Base URL 与单例 HTTP 客户端。
// - 上下游引用：
//   * 上游调用：由 `lib/main.dart` 的 `main()` 在启动期调用 `configureDependencies(env: ...)`；
//   * 下游装配：通过生成的 `injection.config.dart` 自动串联 `ResumeBloc`、`VisitorCubit`、`TwinChatBloc`；
//   * 对应后端服务：
//     - `resumeBaseUrl`  -> `sp_svc_resume`（本地 `8081`，简历档案/履历/技能/项目）；
//     - `visitorBaseUrl` -> `sp_svc_visitor`（本地 `8082`，访客留言/面试邀约/项目点赞）；
//     - `twinBaseUrl`    -> `sp_svc_twin`（本地 `8083`，Spring AI 2.0 数字分身对话）。
// - 【L4 代码生成产物边界说明】
//   * `injection.config.dart` 由 `injectable_generator` 在编译期扫描全包注解自动产出
//     `getIt.init(environment: env)` 扩展方法，零运行期反射，100% 兼容 Flutter Web Wasm 与 Tree-Shaking。
//   * 前后端注解横向对标总览：
//     - `get_it`          <=> Spring `ApplicationContext`（IoC 容器）
//     - `@InjectableInit` <=> `@SpringBootApplication`（组件扫描装配入口）
//     - `@module`         <=> `@Configuration`（第三方类工厂配置类）
//     - `@lazySingleton`  <=> `@Service` / `@Bean` + `@Lazy`（懒加载全局单例）
//     - `@injectable`     <=> `@Scope("prototype")`（每次获取新建实例，适合 Bloc/Cubit）
//     - `@dev` / `@prod`  <=> `@Profile("dev")` / `@Profile("prod")`（多环境隔离）
//     - `@Named('...')`   <=> `@Qualifier("...")`（同类型依赖按名称精确消歧）
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

/// 全局唯一服务定位器实例（零运行期反射，100% 兼容 Flutter Web Wasm / Tree-Shaking）。
final GetIt getIt = GetIt.instance;

/// 编译期 DI 初始化入口；执行 `dart run build_runner build` 后自动串联所有标注组件。
///
/// 【注解】`@InjectableInit`：标记 `injectable_generator` 代码生成入口（对标 Spring `@SpringBootApplication`
/// 组件扫描根）；`asExtension: true` 将生成的 `init` 挂成 `GetIt` 扩展方法，`preferRelativeImports: true`
/// 保持生成文件采用相对导入以提升 Monorepo 可移植性。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

/// 第三方/跨包组件注册模块。
///
/// 原因：`FlspApiClient` 定义在纯 Dart 契约包 `da_pkg_common` 内（保持零 Flutter/injectable 侵入），
/// 因此在主应用通过抽象模块类集中编写工厂方法并注册进 `get_it`。
///
/// 【注解】`@module`：声明第三方依赖注册工厂配置类（对标 Spring `@Configuration` + `@Bean`），
/// 生成器会继承此类并在 `injection.config.dart` 中将内部每个方法/getter 注册为容器 Bean。
@module
abstract class NetworkModule {
  /// 构造全局唯一的 `FlspApiClient` 实例，集中持有 Dio 连接池、超时与统一异常拦截配置。
  ///
  /// 【注解】`@lazySingleton`：声明懒加载全局单例（对标 Spring `@Service` / `@Bean` + `@Lazy`），
  /// 直到首次调用 `getIt<FlspApiClient>()` 才实例化，此后全应用复用同一客户端实例，避免冷启动耗时与重复建连。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】`@Named('resumeBaseUrl')`：同类型（`String`）依赖按名称精确消歧注入（对标 Spring `@Qualifier("resumeBaseUrl")`）
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】`@Named('visitorBaseUrl')`：按名称绑定 `sp_svc_visitor`（8082）服务地址，避免与另外两个 String URL 冲突
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】`@Named('twinBaseUrl')`：按名称绑定 `sp_svc_twin`（8083）服务地址，供数字分身接口调用
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  // --- dev 环境：直连本地 3 个 Spring Boot 4 微服务端口 ---

  /// 本地开发环境 `sp_svc_resume` 地址。
  ///
  /// 【注解】`@dev`：仅在 `Environment.dev` 激活时注册（对标 Spring `@Profile("dev")`），实现多环境零改动切换。
  /// 【注解】`@Named('resumeBaseUrl')`：为当前开发环境地址绑定简历服务名称限定符。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl => 'http://localhost:8081';

  // 【注解】`@dev`：仅开发环境生效，直连本地 `sp_svc_visitor`（8082）
  // 【注解】`@Named('visitorBaseUrl')`：绑定访客服务 URL 限定符
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl => 'http://localhost:8082';

  // 【注解】`@dev`：仅开发环境生效，直连本地 `sp_svc_twin`（8083）
  // 【注解】`@Named('twinBaseUrl')`：绑定数字分身服务 URL 限定符
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl => 'http://localhost:8083';

  // --- prod 环境：通过统一云端 API 网关域名访问（--dart-define=FLSP_ENV=prod 激活） ---

  /// 生产环境统一网关地址（简历服务路由前缀由网关转发至 `sp_svc_resume`）。
  ///
  /// 【注解】`@prod`：仅在 `Environment.prod` 激活时注册（对标 Spring `@Profile("prod")`），配合构建参数
  /// `--dart-define=FLSP_ENV=prod` 自动隔离生产域名，杜绝测试地址泄露上线。
  /// 【注解】`@Named('resumeBaseUrl')`：绑定生产环境简历服务 URL 限定符。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl => 'https://api.eneisyou.me';

  // 【注解】`@prod`：仅生产环境生效，经统一云端 API 网关访问 `sp_svc_visitor`
  // 【注解】`@Named('visitorBaseUrl')`：绑定生产环境访客服务 URL 限定符
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl => 'https://api.eneisyou.me';

  // 【注解】`@prod`：仅生产环境生效，经统一云端 API 网关访问 `sp_svc_twin`
  // 【注解】`@Named('twinBaseUrl')`：绑定生产环境数字分身服务 URL 限定符
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl => 'https://api.eneisyou.me';
}
