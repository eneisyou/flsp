// =============================================================================
// 【L1 文件定位】纯 Cubit 应用编译期依赖注入配置（fl_app_client_cubit/lib/di/injection.dart）
// -----------------------------------------------------------------------------
// - 职责：声明全局唯一的 `GetIt` 对象容器、`@InjectableInit` 编译期装配入口以及注册
//   网络客户端和三大业务仓储的工厂模块，按照 `dev` 和 `prod` 环境自动隔离微服务地址。
// - 控制变量价值：
//   本文件与 `fl_app_client_bloc/lib/di/injection.dart` 采用完全一致的依赖容器注册策略，
//   使得对比 Bloc 与 Cubit 时不会掺杂额外的依赖注入差异，也方便再与 `fl_app_client_riverpod`
//   的免 `get_it` 原生依赖注入做横向参照。
// - 上下游联动：
//   * 上游调用方：`lib/main.dart` 中的 `main()` 在启动阶段执行 `configureDependencies(env: ...)`；
//   * 自动生成文件：执行 `dart run build_runner build` 后自动产出 `injection.config.dart`，
//     零反射地把 `FlspApiClient`、三大 `Repository` 和三大 `Cubit` 全部组装完毕。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:get_it/get_it.dart';
import 'package:injectable/injectable.dart';

import 'injection.config.dart';

/// 全局唯一的依赖容器实例，用来按类型解析本应用中注册的网络客户端、数据仓储和全部 Cubit。
final GetIt getIt = GetIt.instance;

/// 启动编译期依赖注入容器，依据传入的环境名称注册对应环境的接口地址、数据仓储与业务 Cubit。
///
/// 【注解】`@InjectableInit`（来自 `package:injectable`）：标记代码生成器的入口方法，运行构建后会生成
/// `injection.config.dart`；启用 `asExtension: true` 可以直接通过 `getIt.init(...)` 调用，启用
/// `preferRelativeImports: true` 则让生成代码保持简洁的相对路径导入。
@InjectableInit(
  initializerName: 'init',
  preferRelativeImports: true,
  asExtension: true,
)
void configureDependencies({String env = Environment.dev}) =>
    getIt.init(environment: env);

/// 公共数据层与网络配置注册模块，把 `da_pkg_common` 中的纯 Dart 类以懒加载单例形式接入 `get_it`。
///
/// 【注解】`@module`（来自 `package:injectable`）：声明外部包的工厂配置抽象类，代码生成器会自动实现
/// 本类并将其中每一个方法和属性注册到容器中。
@module
abstract class DataDependencyModule {
  /// 创建全局共用的统一 REST 客户端，负责管理连接超时、统一响应解包及三个后端微服务地址。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：懒加载全局单例，直到首次发起业务请求时
  /// 才真正创建客户端，随后全应用共用同一份连接池与拦截器配置。
  @lazySingleton
  FlspApiClient apiClient(
    // 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：明确指定要注入代表简历微服务地址的
    // 字符串，避免与另外两个同样是 `String` 类型的服务地址产生冲突。
    @Named('resumeBaseUrl') String resumeBaseUrl,
    // 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：明确指定要注入代表访客互动微服务地址的
    // 字符串，供留言墙与点赞统计接口使用。
    @Named('visitorBaseUrl') String visitorBaseUrl,
    // 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：明确指定要注入代表 AI 数字分身微服务地址的
    // 字符串，供多轮智能问答接口使用。
    @Named('twinBaseUrl') String twinBaseUrl,
  ) => FlspApiClient(
    resumeBaseUrl: resumeBaseUrl,
    visitorBaseUrl: visitorBaseUrl,
    twinBaseUrl: twinBaseUrl,
  );

  /// 注册简历与技能统计报表数据仓储单例，统一承担双接口并发请求和离线演示回退。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：无状态仓储可以作为全局懒加载单例复用，
  /// 并由容器自动注入给 `ResumeCubit`。
  @lazySingleton
  ResumeRepository resumeRepository(FlspApiClient apiClient) =>
      ResumeRepository(apiClient);

  /// 注册访客留言与项目点赞统计数据仓储单例，统一封装远程读写与断网本地演示收录规则。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：作为全局懒加载单例注册，注入给 `VisitorCubit`。
  @lazySingleton
  VisitorRepository visitorRepository(FlspApiClient apiClient) =>
      VisitorRepository(apiClient);

  /// 注册 AI 数字分身问答数据仓储单例，统一封装远程大模型问答和本地简历关键词智能回复。
  ///
  /// 【注解】`@lazySingleton`（来自 `package:injectable`）：作为全局懒加载单例注册，注入给 `TwinChatCubit`。
  @lazySingleton
  TwinRepository twinRepository(FlspApiClient apiClient) =>
      TwinRepository(apiClient);

  // --- 开发环境地址配置：本地联调时直连本机 8081、8082、8083 三个微服务端口 ---

  /// 提供本地开发环境的简历微服务地址。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：只在开发环境初始化容器时注册此本地地址。
  /// 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：将该地址标注为简历微服务入口。
  @dev
  @Named('resumeBaseUrl')
  String get devResumeBaseUrl => 'http://localhost:8081';

  /// 提供本地开发环境的访客互动微服务地址。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：只在开发环境初始化容器时注册此本地地址。
  /// 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：将该地址标注为访客微服务入口。
  @dev
  @Named('visitorBaseUrl')
  String get devVisitorBaseUrl => 'http://localhost:8082';

  /// 提供本地开发环境的 AI 数字分身微服务地址。
  ///
  /// 【注解】`@dev`（来自 `package:injectable`）：只在开发环境初始化容器时注册此本地地址。
  /// 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：将该地址标注为数字分身微服务入口。
  @dev
  @Named('twinBaseUrl')
  String get devTwinBaseUrl => 'http://localhost:8083';

  // --- 生产环境地址配置：打包时传入 `--dart-define=FLSP_ENV=prod` 自动切至统一云端网关 ---

  /// 提供线上生产环境的简历服务统一网关地址。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：只在生产环境激活时注册，防止开发地址进入线上构建。
  /// 【注解】`@Named('resumeBaseUrl')`（来自 `package:injectable`）：将该域名标注为简历微服务入口。
  @prod
  @Named('resumeBaseUrl')
  String get prodResumeBaseUrl => 'https://api.eneisyou.me';

  /// 提供线上生产环境的访客服务统一网关地址。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：只在生产环境激活时注册。
  /// 【注解】`@Named('visitorBaseUrl')`（来自 `package:injectable`）：将该域名标注为访客微服务入口。
  @prod
  @Named('visitorBaseUrl')
  String get prodVisitorBaseUrl => 'https://api.eneisyou.me';

  /// 提供线上生产环境的数字分身服务统一网关地址。
  ///
  /// 【注解】`@prod`（来自 `package:injectable`）：只在生产环境激活时注册。
  /// 【注解】`@Named('twinBaseUrl')`（来自 `package:injectable`）：将该域名标注为数字分身微服务入口。
  @prod
  @Named('twinBaseUrl')
  String get prodTwinBaseUrl => 'https://api.eneisyou.me';
}
