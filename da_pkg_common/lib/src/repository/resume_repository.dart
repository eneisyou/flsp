// =============================================================================
// 【L1 文件定位】简历与统计报表数据仓储层（da_pkg_common/lib/src/repository/resume_repository.dart）
// -----------------------------------------------------------------------------
// - 职责：严格遵循 Flutter 官方 App Architecture Guide 的分层规范（UI Layer -> State
//   Holder -> Repository -> Service/ApiClient），把首屏简历主数据与 MyBatis 技能统计
//   报表的并发拉取、断网容错以及离线演示降级逻辑全部沉淀到本仓储层，作为全站简历数据的
//   单一可信事实来源（Single Source of Truth）。
// - 为什么把容错降级从前端状态管理层抽离到 Repository？
//   因为本项目后续会并行维护 Bloc、Cubit 与 Riverpod 三套独立前端状态管理实现，若每个
//   前端应用都各自编写 try-catch 和离线兜底逻辑，不仅会产生大量重复代码，还容易造成三端
//   降级文案与默认数据不一致；将其统一封装在纯 Dart 的 `da_pkg_common` 仓储层后，三套
//   前端状态层只需专心管理自身状态流转即可，同时可在纯 Dart VM 下实现毫秒级单元测试。
// - 上下游联动：
//   * 上游数据服务：通过构造函数注入 `FlspApiClient`，并发调用 `sp_svc_resume` 微服务
//     提供的聚合简历接口与聚合分析报表接口；
//   * 降级数据源：当后端微服务未启动或网络超时抛出异常时，无缝回退到 `DemoResumeData`；
//   * 下游消费方：`fl_app_client` 系列前端应用中的 Bloc、Cubit 或 Riverpod 状态控制器。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../data/demo_resume_data.dart';
import '../model/resume_models.dart';

/// 简历首屏快照加载结果不可变值对象，统一封装主简历包、聚合报表及当前是否处于离线演示模式。
///
/// 上层状态管理层消费本对象时，无需再关心底层请求是否抛出过网络异常，只需读取其中的数据载荷、
/// 演示模式开关与可选提示文案即可直接驱动界面渲染或弹出轻提示。
// 【注解】@immutable（来自 `package:meta`）：在静态分析阶段强制校验本类及子类全部实例字段必须
// 声明为 `final` 不可变，既支持编译期 `const` 零堆内存分配，也能确保状态管理层在比对新旧快照时
// 不会发生字段被中途意外修改的并发隐患。
@immutable
final class ResumeLoadResult {
  /// 构造不可变的简历快照加载结果，允许在降级分支中直接作为编译期常量返回。
  const ResumeLoadResult({
    required this.bundle,
    required this.analytics,
    required this.isDemoMode,
    this.notice,
  });

  /// 首屏完整简历聚合包，包含个人名片、成长履历时间线、技能矩阵以及精选项目作品集列表。
  final ResumeBundleDto bundle;

  /// 由后端 MyBatis 分组查询与 JPA 统计联合产出的技能分类聚合报表与项目计数指标。
  final ResumeAnalyticsDto analytics;

  /// 标识本次快照是否来自本地离线演示数据集；为 `true` 时前端可按需记录日志或展示降级提示。
  final bool isDemoMode;

  /// 可选的用户或调试提示文案，通常在后端服务不可达触发自动离线降级时填充具体说明信息。
  final String? notice;

  // 【注解】@override（Dart 核心内置注解）：由编译器严格校验当前运算符签名与父类 `Object.==`
  // 完全一致，确保不可变结果对象能够按照内部四个字段的值进行精确相等判定，支撑状态去重与单元测试断言。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is ResumeLoadResult &&
          runtimeType == other.runtimeType &&
          bundle == other.bundle &&
          analytics == other.analytics &&
          isDemoMode == other.isDemoMode &&
          notice == other.notice;

  // 【注解】@override（Dart 核心内置注解）：同步覆写父类 `Object.hashCode`，把全部参与相等比较的
  // 字段统一混合为稳定哈希值，严格遵守 Dart 语言“覆写相等运算符必须同步覆写哈希码”的核心契约。
  @override
  int get hashCode => Object.hash(bundle, analytics, isDemoMode, notice);

  // 【注解】@override（Dart 核心内置注解）：覆写父类 `Object.toString`，在测试失败报告与运行期
  // 调试日志中输出清晰的结构化字段摘要，方便开发者快速定位快照来源与降级原因。
  @override
  String toString() =>
      'ResumeLoadResult(bundle: $bundle, analytics: $analytics, '
      'isDemoMode: $isDemoMode, notice: $notice)';
}

/// 简历与聚合分析报表数据仓储类，封装与后端 `sp_svc_resume` 微服务通信的并发编排与离线兜底策略。
///
/// 该类本身不持有任何可变业务状态，也不依赖任何 Flutter 框架类型，因此既可以作为单例注册进依赖注入
/// 容器供多套前端应用共享，也可以在纯 Dart 测试环境中通过注入定制网络客户端轻松实现行为模拟。
class ResumeRepository {
  /// 通过构造函数依赖注入统一网络客户端，遵循依赖倒置原则以提升业务解耦度与单元测试可控性。
  const ResumeRepository(this._apiClient);

  /// 底层统一网络请求客户端，负责向后端简历微服务发起真实的 HTTP 请求并解包统一响应信封。
  final FlspApiClient _apiClient;

  /// 当后端微服务不可达时附带在降级快照上的默认中文提示文案，供各前端应用按需展示或打印日志。
  static const String demoFallbackNotice =
      '后端微服务未连接，已自动切换至本地离线演示数据集';

  /// 并发拉取首屏简历聚合包与 MyBatis 技能统计报表，并在后端不可达时统一平滑降级至本地演示快照。
  ///
  /// 相比依次串行等待两个接口返回，本方法借助 Dart 3 的 Record 并发等待语法同时发出两条请求，
  /// 在后端健康时能够把首屏网络等待耗时缩短约一半，并在任一接口报错时确保页面依然零白屏呈现。
  Future<ResumeLoadResult> loadResumeSnapshot() async {
    try {
      // 利用 Dart 3 元组并发扩展同时发出简历主包与聚合报表请求，编译期自动保留强类型返回结构，避免手动强转。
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
      // 无论后端未启动、超时抛出 ApiException，还是并发等待抛出 ParallelWaitError，都统一平稳降级到本地演示常量。
      return const ResumeLoadResult(
        bundle: DemoResumeData.bundle,
        analytics: DemoResumeData.analytics,
        isDemoMode: true,
        notice: demoFallbackNotice,
      );
    }
  }
}
