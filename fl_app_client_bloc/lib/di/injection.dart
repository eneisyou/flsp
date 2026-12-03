// =============================================================================
// 【L1 文件定位】纯 Bloc 应用编译期依赖注入配置（fl_app_client_bloc/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 职责：集中声明全局唯一的 `GetIt` 对象容器、`@InjectableInit` 自动装配入口以及负责
//   创建网络客户端和三大业务数据仓储的工厂模块，按照 `dev` 和 `prod` 两套运行环境自动切换
//   后端微服务接口地址。
// - 为什么把三个 Repository 也统一放进本模块注册？
//   因为 `FlspApiClient`、`ResumeRepository`、`VisitorRepository` 和 `TwinRepository` 都沉淀在
//   纯 Dart 公共包 `da_pkg_common` 里，公共包本身不引入 `injectable` 注解以保持零框架侵入；
//   因此我们在应用层用抽象模块类把它们统一包装成懒加载单例，再注入给三个需要独立生命周期的 Bloc。
// - 上下游联动：
//   * 上游调用方：`lib/main.dart` 中的 `main()` 在应用启动前执行 `configureDependencies(env: ...)`；
//   * 自动生成文件：执行 `dart run build_runner build` 后会产出 `injection.config.dart`，
//     零反射地串联 `FlspApiClient` -> 三大 `Repository` -> 三大 `Bloc`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

/// 全局唯一的依赖容器实例，整个应用都通过它按类型取出已经装配好的网络客户端、仓储与状态机。
final GetIt getIt = GetIt.instance;

/// 启动编译期依赖注入容器，按传入的环境名称注册对应的后端地址、数据仓储和全部业务 Bloc。
///
/// 【注解】`@InjectableInit`（来自 `package:injectable`）：告诉代码生成器从这里开始扫描整个包内的
/// 依赖注解并生成 `injection.config.dart`；设置 `asExtension: true` 可以把初始化方法直接挂到 `getIt`
/// 对象上，设置 `preferRelativeImports: true` 则让生成代码使用简洁的相对路径导入。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

/// 公共数据层与网络配置注册模块，负责把来自 `da_pkg_common` 的纯 Dart 类统一纳入依赖容器管理。
///
/// 【注解】`@module`（来自 `package:injectable`）：标记这是一个第三方或外部包的工厂配置类，代码生成器
/// 会自动创建一个子类来调用这里的每一个工厂方法和属性，把返回值注册进 `get_it` 容器，等价于后端
/// Spring 中的 `@Configuration` 配置类。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的网络请求客户端，统一封装连接超时、响应解包和三个后端微服务的接口地址。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：声明为懒加载全局单例，只有当业务代码
  /// 第一次真正需要请求接口时才创建客户端实例，之后整个应用生命周期内都复用同一个连接池。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：因为三个后端地址都是 `String` 类型，
    // 这里通过明确的名字告诉容器要取出简历服务的地址字符串，防止与另外两个地址混淆。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：按名称取出访客留言与点赞服务的地址字符串，
    // 专门用来配置 `FlspApiClient` 访问后端 8082 端口或生产网关。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：按名称取出 AI 数字分身服务的地址字符串，
    // 专门用来配置 `FlspApiClient` 访问后端 8083 端口或生产网关。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与技能统计报表仓储单例，专门负责并发拉取首屏数据以及后端断网时的本地演示降级。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：仓储本身不保存可变界面状态，注册为懒加载
  /// 单例可以在整个应用里安全复用，避免重复创建无状态包装对象。
  @lazySingleton
  ResumeRepository resumeRepository(FlspApiClient apiClient) =>
      ResumeRepository(apiClient);

  /// 注册访客留言墙与项目点赞统计仓储单例，负责把后端读写与离线演示收录规则统一收口在数据层。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：声明为懒加载全局单例，自动接收上方已经注册好的
  /// `FlspApiClient` 并供给 `VisitorBloc` 使用。
  @lazySingleton
  VisitorRepository visitorRepository(FlspApiClient apiClient) =>
      VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答仓储单例，封装远程大模型推理请求以及离线时的本地简历关键词应答逻辑。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：声明为懒加载全局单例，按需装配后注入给
  /// `TwinChatBloc` 执行多轮问答。
  @lazySingleton
  TwinRepository twinRepository(FlspApiClient apiClient) =>
      TwinRepository(apiClient);

  // --- 开发环境地址配置：本地联调时直接连接本机运行的三个 Spring Boot 4 微服务端口 ---

  /// 提供本地开发环境下的简历微服务地址，指向本机 8081 端口。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：只在当前运行环境为开发环境时生效，让本地联调与线上
  /// 生产配置完全隔离而无需改动业务代码。
  /// 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：为这个开发环境地址字符串打上简历服务
  /// 的专属名称标签，供上方 `apiClient` 工厂方法准确取用。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl => 'http://localhost:8081';

  /// 提供本地开发环境下的访客互动微服务地址，指向本机 8082 端口。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：仅在本地开发模式初始化容器时注册此地址。
  /// 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：将本机 8082 端口标记为访客服务地址。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl => 'http://localhost:8082';

  /// 提供本地开发环境下的 AI 数字分身微服务地址，指向本机 8083 端口。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：仅在本地开发模式初始化容器时注册此地址。
  /// 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：将本机 8083 端口标记为数字分身服务地址。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl => 'http://localhost:8083';

  // --- 生产环境地址配置：通过打包参数 `--dart-define=FLSP_ENV=prod` 切换至统一云端域名 ---

  /// 提供线上生产环境的简历服务网关地址，由云端反向代理按路径前缀转发到后端集群。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：仅在打包或运行参数指定生产环境时生效，防止开发环境
  /// 的本地 localhost 地址被误带到线上站点。
  /// 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：将生产网关域名标记为简历服务地址。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl => 'https://api.eneisyou.me';

  /// 提供线上生产环境的访客服务网关地址，统一经由 HTTPS 网关访问后端留言与点赞接口。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：仅在生产环境激活时注册此生产域名。
  /// 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：将生产网关域名标记为访客服务地址。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl => 'https://api.eneisyou.me';

  /// 提供线上生产环境的数字分身服务网关地址，统一经由 HTTPS 网关转发 AI 问答请求。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：仅在生产环境激活时注册此生产域名。
  /// 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：将生产网关域名标记为数字分身服务地址。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl => 'https://api.eneisyou.me';
}
