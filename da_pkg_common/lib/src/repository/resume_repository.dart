// =============================================================================
// 【文件定位】简历与统计报表数据仓储（da_pkg_common/lib/src/repository/resume_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   遵循 Flutter 官方 App Architecture 分层，状态管理与用例层不直接编写 try-catch 判断网络状态，
//   而是统一通过本仓储拉取数据：并发请求后端的简历主数据包与技能统计报表；
//   当后端未启动、超时或网络不可达时，自动切回 `local/demo_resume_data.dart` 返回离线演示数据并附带提示文案。
// - 【多对多关联文件】
//   * 依赖注入创建方（均传入全局唯一 FlspApiClient 单例）：
//     - fl_app_client_bloc/lib/di/injection.dart（DataDependencyModule.resumeRepository，@lazySingleton）
//     - fl_app_client_cubit/lib/di/injection.dart（DataDependencyModule.resumeRepository，@lazySingleton）
//     - fl_app_client_riverpod/lib/providers/data_providers.dart（resumeRepositoryProvider）
//   * 上游调用方：
//     - fl_app_client_{bloc,cubit,riverpod}/lib/domain/usecases/load_resume_overview_use_case.dart
//   * 下游依赖方：
//     - da_pkg_common/lib/src/client/flsp_api_client.dart（fetchResumeBundle / fetchResumeAnalytics）
//     - da_pkg_common/lib/src/local/demo_resume_data.dart（DemoResumeData.bundle / analytics）
// =============================================================================

// 导入 Dart 官方不可变检查注解 @immutable
import 'package:meta/meta.dart';

// 导入远程客户端、本地演示常量与业务模型
import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';
import '../model/resume_models.dart';

/*
【数据流向】首屏并发拉取与断网自动切换本地离线演示数据（VS Code 光标置内按 Alt+D / Option+D 预览）
@startuml
skinparam shadowing false
participant "LoadResumeOverviewUseCase" as UC
participant "ResumeRepository" as Repo
participant "FlspApiClient (Dio)" as Api
participant "DemoResumeData (Local)" as Demo
UC -> Repo : loadResumeSnapshot()
activate Repo
Repo -> Api : 并发等待 (fetchResumeBundle(), fetchResumeAnalytics()).wait
alt 两个远端接口全部成功
  Api --> Repo : (ResumeBundleDto, ResumeAnalyticsDto)
  Repo --> UC : ResumeLoadResult(isDemoMode: false, notice: null)
else 后端未启动 / 网络超时 / 任一请求抛 ApiException
  Api --> Repo : 抛出异常（被仓储统一捕获，不外泄给界面）
  Repo -> Demo : 读取编译期常量 DemoResumeData.bundle & analytics
  Demo --> Repo : 完整 3D 本地演示快照
  Repo --> UC : ResumeLoadResult(isDemoMode: true, notice: demoFallbackNotice)
end
deactivate Repo
@enduml
*/

// 【分区】一、仓储返回结果不可变数据类

/// 首屏简历数据加载结果对象，将主简历包、统计报表、演示模式标志与可选提示文案打包返回。
// 【注解】@immutable（来自 package:meta）：
//   - 实际效果：静态检查本类全部实例字段均为只读 final，允许在离线分支中使用 const 常量构造，防止结果对象在中途被篡改。
//   - 等效写法：贴 @freezed 生成同等不可变类，但本类仅 4 个字段且无需 JSON 编解码，手写零生成开销。
//   - 选择原因：轻量无生成代码，且编译期检查不可变契约。
@immutable
final class ResumeLoadResult {
  /// 创建一个不可变的简历加载结果快照。
  ///
  /// 参数说明：
  /// - [bundle]：首屏简历数据包（来自远端 `/api/v1/resume/bundle` 或 `DemoResumeData.bundle`）；
  /// - [analytics]：简历统计报表（来自远端 `/api/v1/resume/analytics` 或 `DemoResumeData.analytics`）；
  /// - [isDemoMode]：是否为本地离线演示数据（`false` 来自真实后端，`true` 来自本地兜底）；
  /// - [notice]：进入离线演示模式时附带的中文提示条文案（在线模式为 `null`）。
  const ResumeLoadResult({
    // 形参 bundle：首屏名片、履历、技能与项目集合
    required this.bundle,
    // 形参 analytics：技能分类统计与项目计数报表
    required this.analytics,
    // 形参 isDemoMode：是否处于本地离线演示模式
    required this.isDemoMode,
    // 形参 notice：离线回退时的中文提示文案（在线时为 null）
    this.notice,
  });

  /// 首屏主简历数据（包含个人名片、履历时间线、技能列表和项目列表）。
  final ResumeBundleDto bundle;

  /// 简历统计报表（包含技能总数、项目总数、精选项目数和各技能分类的平均/最高熟练度）。
  final ResumeAnalyticsDto analytics;

  /// 为 `true` 表示后端不可达，当前数据取自 `local/demo_resume_data.dart`；为 `false` 表示来自真实后端。
  final bool isDemoMode;

  /// 进入离线演示模式时附带的中文提示语，供上层弹出一次性提示条；在线模式为 `null`。
  final String? notice;

  // 【注解】@override（来自 dart:core）：覆写 Object.== 按 4 个字段的值判断相等，支撑状态对比与单元测试。
  // 形参 other：参与相等性比较的右侧对象。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is ResumeLoadResult &&
          runtimeType == other.runtimeType &&
          bundle == other.bundle &&
          analytics == other.analytics &&
          isDemoMode == other.isDemoMode &&
          notice == other.notice;

  // 【注解】@override（来自 dart:core）：与 == 配套覆写 Object.hashCode。
  @override
  int get hashCode => Object.hash(bundle, analytics, isDemoMode, notice);

  // 【注解】@override（来自 dart:core）：覆写 Object.toString 便于日志排查与单测断言定位。
  @override
  String toString() =>
      'ResumeLoadResult(bundle: $bundle, analytics: $analytics, '
      'isDemoMode: $isDemoMode, notice: $notice)';
}

// 【分区】二、简历数据仓储实现类

/// 简历与统计报表的数据仓储类，统一屏蔽“走远程后端还是切本地演示数据”的底层判断。
///
/// 【作用与原理】本类无可变实例状态且不依赖 Flutter SDK，适合注册为全局单例并在纯 Dart 单测中直接替换 [_apiClient]。
class ResumeRepository {
  /// 通过构造器注入远程 HTTP 客户端（不自行在内部 new），便于 DI 容器统一复用连接池及单测打桩。
  ///
  /// 参数说明：
  /// - [_apiClient]：全局共享的 [FlspApiClient] 实例（来自 `flsp_api_client.dart`，由各 App DI 模块注入）。
  const ResumeRepository(
    // 形参 _apiClient：由 DataDependencyModule 或 flspApiClientProvider 注入的统一远程客户端
    this._apiClient,
  );

  /// 远程 HTTP 请求客户端，对接双后端单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）的 `/api/v1/resume/**` 接口。
  final FlspApiClient _apiClient;

  /// 后端不可达时的统一中文提示文案，保证 Bloc / Cubit / Riverpod 三套客户端提示口径一致。
  static const String demoFallbackNotice = '后端服务未连接，已自动切换至本地离线演示数据集';

  /// 并发拉取首屏简历主包与统计报表；任意远程请求失败时自动切回本地编译期演示快照。
  ///
  /// 【作用与原理】使用 Dart 3 Record 并发扩展 `(future1, future2).wait` 同时发出 `/bundle` 与 `/analytics`：
  /// 两者互不依赖，并发请求可将首屏等待时间缩短近半，且相比 `Future.wait<dynamic>` 能在编译期直接保留两个强类型返回值。
  Future<ResumeLoadResult> loadResumeSnapshot() async {
    try {
      // 并发等待两个独立接口，解构得到强类型 (ResumeBundleDto, ResumeAnalyticsDto)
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
      // 捕获 ApiException 或 ParallelWaitError 等任意故障，零拷贝返回本地编译期常量演示快照
      return const ResumeLoadResult(
        bundle: DemoResumeData.bundle,
        analytics: DemoResumeData.analytics,
        isDemoMode: true,
        notice: demoFallbackNotice,
      );
    }
  }
}
