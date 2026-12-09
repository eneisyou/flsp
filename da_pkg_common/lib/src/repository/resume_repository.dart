// =============================================================================
// 【文件定位】简历与统计报表数据仓储（da_pkg_common/lib/src/repository/resume_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），负责统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   按照 Flutter 官方 App Architecture 指南，状态管理层与业务用例不应该直接自己写 try-catch 去判断网络通不通，
//   而是统一向仓储层要数据。本类负责并发拉取后端的简历主数据与技能统计报表；如果后端没启动或网络断开，
//   本类会自动改从 `local/demo_resume_data.dart` 返回本地演示数据并附上清晰提示，确保网页打开就能完整浏览。
// - 【依赖来源】
//   * 构造器参数 `_apiClient`（类型 `FlspApiClient` 定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）：
//     - 在 `fl_app_client_bloc/lib/di/injection.dart` 和 `fl_app_client_cubit/lib/di/injection.dart` 中，
//       由 `NetworkModule.resumeRepository(FlspApiClient apiClient)` 把容器里唯一那个 `FlspApiClient` 单例传进来并注册为 `@lazySingleton`；
//     - 在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，
//       由 `resumeRepositoryProvider` 通过 `ref.watch(flspApiClientProvider)` 取出客户端并构造本类实例。
// - 【调用链路】
//   * 上游调用方：三个前端应用 `lib/domain/usecases/load_resume_overview_use_case.dart` 中的 `LoadResumeOverviewUseCase`；
//   * 下游依赖方：`FlspApiClient.fetchResumeBundle()`、`FlspApiClient.fetchResumeAnalytics()` 与本地常量 `DemoResumeData`。
// - 【数据流向】
//   并发请求 `/api/v1/resume/bundle` 与 `/api/v1/resume/analytics`
//   ──▶ 全部成功：打包成 `ResumeLoadResult(isDemoMode: false)` 返回；
//   ──▶ 任意失败：捕获异常，改从 `DemoResumeData` 组装 `ResumeLoadResult(isDemoMode: true, notice: ...)` 返回。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';
import '../model/resume_models.dart';

// =============================================================================
// 【数据流向】首屏并发拉取与断网自动切换本地离线演示数据（VS Code 光标置内按 Option+D 预览）
// @startuml
// skinparam shadowing false
// participant "LoadResumeOverviewUseCase" as UC
// participant "ResumeRepository" as Repo
// participant "FlspApiClient (Dio)" as Api
// participant "DemoResumeData (Local)" as Demo
// UC -> Repo : loadResumeSnapshot()
// activate Repo
// Repo -> Api : 并发等待 (fetchResumeBundle(), fetchResumeAnalytics()).wait
// alt 两个远端接口全部成功
//   Api --> Repo : (ResumeBundleDto, ResumeAnalyticsDto)
//   Repo --> UC : ResumeLoadResult(isDemoMode: false, notice: null)
// else 后端未启动 / 网络超时 / 任一请求抛 ApiException
//   Api --> Repo : 抛出异常（被仓储统一捕获，不外泄给界面）
//   Repo -> Demo : 读取编译期常量 DemoResumeData.bundle & analytics
//   Demo --> Repo : 完整 3D 本地演示快照
//   Repo --> UC : ResumeLoadResult(isDemoMode: true, notice: demoFallbackNotice)
// end
// deactivate Repo
// @enduml
// =============================================================================

// 【分区】仓储返回结果不可变数据类

/// 首屏简历数据加载结果对象，把主简历包、统计报表、是否使用本地演示数据以及提示文案装在一起返回。
// 【注解】@immutable（来自 `package:meta`）：要求静态分析器检查本类全部字段均为只读 `final`，
//   这样结果对象一旦生成就不会在中途被意外修改，也允许在离线分支里直接写成 `const ResumeLoadResult(...)`。
@immutable
final class ResumeLoadResult {
  /// 创建一个不可变的简历加载结果快照。
  const ResumeLoadResult({
    required this.bundle,
    required this.analytics,
    required this.isDemoMode,
    this.notice,
  });

  /// 首屏主简历数据（包含个人名片、履历时间线、技能列表和项目列表）。
  final ResumeBundleDto bundle;

  /// 简历统计报表（包含技能总数、项目总数、精选项目数和各技能分类的平均/最高熟练度）。
  final ResumeAnalyticsDto analytics;

  /// 为 `true` 表示后端当前连不上，这份数据是从 `local/demo_resume_data.dart` 取出来的本地演示数据；为 `false` 表示来自真实后端。
  final bool isDemoMode;

  /// 当进入本地离线演示模式时附带的一句中文说明，供上层弹出一次性提示条；连上真实后端时为 `null`。
  final String? notice;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，让状态对比和单元测试按四个字段的实际值判断相等。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is ResumeLoadResult &&
          runtimeType == other.runtimeType &&
          bundle == other.bundle &&
          analytics == other.analytics &&
          isDemoMode == other.isDemoMode &&
          notice == other.notice;

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`，把四个字段混合算出一致的哈希码。
  @override
  int get hashCode => Object.hash(bundle, analytics, isDemoMode, notice);

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便打印日志和排查单元测试断言失败原因。
  @override
  String toString() =>
      'ResumeLoadResult(bundle: $bundle, analytics: $analytics, '
      'isDemoMode: $isDemoMode, notice: $notice)';
}

// 【分区】简历数据仓储实现类

/// 简历与统计报表的数据仓储类，统一对上层屏蔽“走远程后端还是切本地演示数据”的判断逻辑。
///
/// 【作用与原理】本类自身不保存任何可变状态，也不依赖 Flutter 界面库，因此可以安全作为全局单例被所有用例共享，
/// 并且在纯 Dart 测试里只需要传入模拟的 `FlspApiClient` 就能测遍在线和离线两条路径。
class ResumeRepository {
  /// 通过构造器接收远程 HTTP 客户端实例；不自己内部 `new FlspApiClient()`，方便依赖注入容器和单元测试按需替换。
  const ResumeRepository(this._apiClient);

  /// 远程 HTTP 请求客户端，负责真正往后端简历微服务发网络请求。
  final FlspApiClient _apiClient;

  /// 连不上后端时附带的默认中文说明文字，让三套前端应用弹出的提示保持完全一致。
  static const String demoFallbackNotice = '后端微服务未连接，已自动切换至本地离线演示数据集';

  /// 并发拉取首屏简历主包和统计报表；只要后端不可达就自动改用本地演示数据，绝不把网络错误直接甩给页面。
  ///
  /// 【作用与原理】为什么把两个请求放进 `(future1, future2).wait` 一起发，而不是先 `await` 第一个再 `await` 第二个？
  /// 因为 `/bundle` 和 `/analytics` 两个接口互不依赖，同时发出可以把首屏网络总耗时缩短近一半，
  /// 而且 Dart 3 的 Record 并发等待会在编译期直接保留两个返回值的准确类型，不需要手动强转。
  Future<ResumeLoadResult> loadResumeSnapshot() async {
    try {
      final (bundle, analytics) = await (
        _apiClient.fetchResumeBundle(),
        _apiClient.fetchResumeAnalytics(),
      ).wait;
      return ResumeLoadResult(
        bundle: bundle,
        analytics: analytics,
        isDemoMode: false,
      );
    } catch (_) {
      // 无论是后端未启动、请求超时抛出 `ApiException`，还是并发等待抛出 `ParallelWaitError`，
      // 都统一改从 `local/demo_resume_data.dart` 返回编译期常量快照，保证网页零白屏。
      return const ResumeLoadResult(
        bundle: DemoResumeData.bundle,
        analytics: DemoResumeData.analytics,
        isDemoMode: true,
        notice: demoFallbackNotice,
      );
    }
  }
}
