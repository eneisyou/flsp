// =============================================================================
// 【L1 文件定位】Riverpod 原生响应式依赖注入层（fl_app_client_riverpod/lib/providers/data_providers.dart）
// -----------------------------------------------------------------------------
// - 职责：彻底替代 `get_it` 与 `injectable`，直接通过 `@Riverpod(keepAlive: true)` 声明
//   三个后端微服务地址、全局统一网络客户端 `FlspApiClient` 以及三大纯 Dart 数据仓储
//   （`ResumeRepository`、`VisitorRepository`、`TwinRepository`）。
// - 为什么用了 Riverpod 就可以省掉 `get_it` / `injectable`？
//   1) 编译期类型安全：下游通过 `ref.watch(resumeRepositoryProvider)` 显式声明依赖关系，
//      根本不会发生 `get_it` 在运行期才抛出 `Object not registered` 的低级失误；
//   2) 原生局部覆写测试：测试时只需向 `ProviderContainer` 或 `ProviderScope` 传入
//      `overrides: [resumeRepositoryProvider.overrideWithValue(mockRepo)]`，无需触碰任何全局单例；
//   3) 依赖图自动级联更新：如果某个底层配置 Provider 在运行期被刷新，所有依赖它的上游 Provider
//      会自动按拓扑顺序重建，真正把「依赖注入」与「响应式状态管理」合二为一。
// - 上下游联动：
//   * 上游环境配置：读取编译期环境变量 `--dart-define=FLSP_ENV=prod`（默认 `'dev'`）；
//   * 下游业务层：被 `resume_providers.dart`、`visitor_provider.dart` 与 `twin_chat_provider.dart` 订阅。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

// 引入由 `riverpod_generator` 自动生成的 Provider 定义与扩展文件。
part 'data_providers.g.dart';

/// 编译期环境标识常量：本地开发默认为 `'dev'`，执行线上打包时传入 `--dart-define=FLSP_ENV=prod`。
const String flspEnv = String.fromEnvironment('FLSP_ENV', defaultValue: 'dev');

/// 提供简历微服务（`sp_svc_resume`）的基础接口地址，根据 `FLSP_ENV` 在本地端口与生产网关间切换。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：指示代码生成器产出一个
/// 常驻内存的 `resumeBaseUrlProvider`，在整个应用生命周期内保持存活而不会在短暂无监听时被自动回收。
@Riverpod(keepAlive: true)
String resumeBaseUrl(Ref ref) =>
    flspEnv == 'prod' ? 'https://api.eneisyou.me' : 'http://localhost:8081';

/// 提供访客互动微服务（`sp_svc_visitor`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `visitorBaseUrlProvider`，供 `flspApiClientProvider` 组装访客接口连接配置。
@Riverpod(keepAlive: true)
String visitorBaseUrl(Ref ref) =>
    flspEnv == 'prod' ? 'https://api.eneisyou.me' : 'http://localhost:8082';

/// 提供 AI 数字分身微服务（`sp_svc_twin`）的基础接口地址，根据 `FLSP_ENV` 自动选择开发或生产入口。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻内存的
/// `twinBaseUrlProvider`，供 `flspApiClientProvider` 组装智能问答接口地址。
@Riverpod(keepAlive: true)
String twinBaseUrl(Ref ref) =>
    flspEnv == 'prod' ? 'https://api.eneisyou.me' : 'http://localhost:8083';

/// 提供全应用共享的统一 REST 客户端，自动订阅三个环境地址 Provider 并构造单例 `FlspApiClient`。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成常驻单例级别的
/// `flspApiClientProvider`，避免页面切换时反复重建底层 Dio 连接池。
@Riverpod(keepAlive: true)
FlspApiClient flspApiClient(Ref ref) => FlspApiClient(
  resumeBaseUrl: ref.watch(resumeBaseUrlProvider),
  visitorBaseUrl: ref.watch(visitorBaseUrlProvider),
  twinBaseUrl: ref.watch(twinBaseUrlProvider),
);

/// 提供简历与聚合分析报表数据仓储实例，把并发拉取与离线演示降级能力直接注入给简历状态层。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `resumeRepositoryProvider`，
/// 在单元测试中可以直接使用 `resumeRepositoryProvider.overrideWithValue(mockRepo)` 零侵入替换。
@Riverpod(keepAlive: true)
ResumeRepository resumeRepository(Ref ref) =>
    ResumeRepository(ref.watch(flspApiClientProvider));

/// 提供访客留言墙与项目点赞统计数据仓储实例，供访客互动 Notifier 统一执行读写与离线回退。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `visitorRepositoryProvider`，
/// 自动复用共享的网络客户端并保持整个会话期间常驻。
@Riverpod(keepAlive: true)
VisitorRepository visitorRepository(Ref ref) =>
    VisitorRepository(ref.watch(flspApiClientProvider));

/// 提供 AI 数字分身问答数据仓储实例，封装远程 Spring AI 请求与断网离线简历关键词应答。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：生成 `twinRepositoryProvider`，
/// 供数字分身对话 Notifier 发起多轮问答并在测试中便捷替换替身实现。
@Riverpod(keepAlive: true)
TwinRepository twinRepository(Ref ref) =>
    TwinRepository(ref.watch(flspApiClientProvider));
