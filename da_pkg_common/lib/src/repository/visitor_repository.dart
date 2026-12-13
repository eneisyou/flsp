// =============================================================================
// 【文件定位】访客留言与项目点赞数据仓储（da_pkg_common/lib/src/repository/visitor_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   统一管理与访客互动域（`/api/v1/visitor/**`）相关的全部数据读写：
//   1. `loadInitialData()`：同时拉取公开留言墙和项目点赞统计，并把远程统计合并到本地初始数据上，
//      这样即便远程库里只记录了部分项目，页面上展示的每一个项目依然都有完整的默认数字；
//   2. `likeProject(...)`：把项目点赞请求发给后端，成功时返回后端的真实点赞数，断网时原样返回上层算好的本地乐观计数，
//      避免页面点赞数字先加一又突然弹回原数；
//   3. `submitMessageDetailed(...)`：把留言提交给后端写入数据库，断网时在本地临时构造一条展示用留言并返回明确提示。
// - 【依赖来源】
//   * 构造器参数 `_apiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）：
//     - 在 `fl_app_client_bloc/lib/di/injection.dart` 和 `fl_app_client_cubit/lib/di/injection.dart` 中，
//       由 `NetworkModule.visitorRepository(FlspApiClient apiClient)` 创建并注册为 `@lazySingleton`；
//     - 在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，
//       由 `visitorRepositoryProvider` 通过 `ref.watch(flspApiClientProvider)` 创建并常驻缓存。
// - 【调用链路】
//   * 上游调用方：三个前端应用中的 `SubmitVisitorInquiryUseCase`、`ToggleProjectLikeUseCase` 及各自访客状态管理器；
//   * 下游依赖方：`FlspApiClient`（调用后端单体 `sp_app_flsp_{mybatis,jpa}` 的 `/api/v1/visitor/**`）与本地静态数据 `DemoResumeData`。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';
import '../model/resume_models.dart';

// 【分区】仓储返回结果不可变数据类

/// 访客模块首屏初始化结果快照，把公开留言列表、按项目 `slug` 索引的点赞表和演示标志打包在一起返回。
// 【注解】@immutable（来自 `package:meta`）：确保本结果类的所有字段在编译期都是只读 `final`，防止外部误改快照内容。
@immutable
final class VisitorInitialResult {
  /// 创建一个不可变的访客首屏数据快照。
  const VisitorInitialResult({
    required this.messages,
    required this.projectStats,
    required this.isDemoMode,
  });

  /// 已审核通过、可以展示在访客留言墙上的留言列表。
  final List<VisitorMessageDto> messages;

  /// 以项目路由标识 `slug` 为键的点赞与浏览量查询表，让作品列表和详情页可以按 `slug` 直接取出对应统计。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 为 `true` 表示当前连不上后端访客接口，这份快照来自本地演示数据 `local/demo_resume_data.dart`。
  final bool isDemoMode;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，逐项比对列表、Map 内容和布尔标志，支持单元测试直接断言相等。
  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! VisitorInitialResult || runtimeType != other.runtimeType) {
      return false;
    }
    if (isDemoMode != other.isDemoMode ||
        messages.length != other.messages.length ||
        projectStats.length != other.projectStats.length) {
      return false;
    }
    // 逐条比较留言列表里的每个对象，因为 Dart 默认的 `List ==` 只比较引用地址而不比较内部元素。
    for (var i = 0; i < messages.length; i++) {
      if (messages[i] != other.messages[i]) return false;
    }
    // 逐键比较点赞统计表里的每一项，确保内容相同的两个 Map 实例判定相等。
    for (final entry in projectStats.entries) {
      if (other.projectStats[entry.key] != entry.value) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`，把列表元素、Map 键值对和布尔标志一起算进哈希值。
  @override
  int get hashCode => Object.hash(
    Object.hashAll(messages),
    Object.hashAllUnordered(
      projectStats.entries.map((entry) => Object.hash(entry.key, entry.value)),
    ),
    isDemoMode,
  );

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，输出留言条数、统计项数和演示状态，便于日志调试。
  @override
  String toString() =>
      'VisitorInitialResult(messages: ${messages.length}, '
      'projectStats: ${projectStats.length}, isDemoMode: $isDemoMode)';
}

/// 访客提交留言或面试邀约的返回结果对象，同时携带新生成的留言对象、是否离线模式以及提示语。
// 【注解】@immutable（来自 `package:meta`）：声明本结果对象所有字段只读不可变，保证在用例层和状态层传递过程中不被改写。
@immutable
final class VisitorSubmitResult {
  /// 创建一个不可变的访客提交结果对象。
  const VisitorSubmitResult({
    required this.message,
    required this.isDemoMode,
    required this.feedbackMessage,
  });

  /// 后端保存进数据库后返回的真实留言记录，或断网时在本地临时拼出来用于页面立刻上墙展示的留言记录。
  final VisitorMessageDto message;

  /// 为 `false` 表示已真正保存到后端数据库；为 `true` 表示后端未连接，仅在当前浏览器内存中做演示展示。
  final bool isDemoMode;

  /// 要通过底部 SnackBar 展示给访客的中文确认提示语。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，按三个字段的值判断两次提交结果是否完全一致。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is VisitorSubmitResult &&
          runtimeType == other.runtimeType &&
          message == other.message &&
          isDemoMode == other.isDemoMode &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(message, isDemoMode, feedbackMessage);

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便测试断言失败时迅速看清差异。
  @override
  String toString() =>
      'VisitorSubmitResult(message: $message, isDemoMode: $isDemoMode, '
      'feedbackMessage: $feedbackMessage)';
}

// 【分区】访客互动数据仓储实现类

/// 访客留言墙与项目点赞统计的数据仓储类，统一封装远程请求与断网本地切换策略。
class VisitorRepository {
  /// 通过构造器接收 `FlspApiClient` 实例，便于全局共享同一份网络连接池并在单元测试里替换为模拟客户端。
  const VisitorRepository(this._apiClient);

  /// 远程 HTTP 请求客户端，统一访问模块化单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）暴露的 `/api/v1/visitor/**` 接口（底层由 `sp_svc_visitor_mybatis` 或 `sp_svc_visitor_jpa` 实现）。
  final FlspApiClient _apiClient;

  /// 提交到真实后端成功后的统一中文提示语。
  static const String remoteSubmitFeedback = '已成功提交至 sp_svc_visitor，感谢你的留言与邀约！';

  /// 后端未连接时在浏览器本地临时收录留言的中文提示语，如实告知访客当前未写入真实数据库。
  static const String demoSubmitFeedback = '演示模式已收录你的留言（连接后端后将持久化至 PostgreSQL）';

  /// 并发拉取公开访客留言与项目点赞统计；断网时自动切回本地演示数据。
  ///
  /// 【数据流向】
  /// 先拷贝一份本地 `DemoResumeData.initialProjectStats` 当作基础数据
  /// ──▶ 并发请求 `/api/v1/visitor/messages` 与 `/api/v1/visitor/stats`
  /// ──▶ 成功则用后端返回的真实统计覆盖对应项目的条目，并返回不可修改的新集合；
  /// ──▶ 失败则直接返回本地演示留言与本地统计表，并把 `isDemoMode` 设为 `true`。
  Future<VisitorInitialResult> loadInitialData() async {
    // 先把本地默认统计拷贝成一份新的可写 Map，绝不直接往静态全局对象里写数据，避免多次调用或测试间互相污染。
    final statsMap = <String, ProjectLikeStatsDto>{
      ...DemoResumeData.initialProjectStats,
    };

    try {
      // 同时发出两个互不依赖的接口请求，缩短首屏等待时间。
      final (messages, statsList) = await (
        _apiClient.fetchVisitorMessages(),
        _apiClient.fetchProjectStats(),
      ).wait;
      for (final stat in statsList) {
        statsMap[stat.projectSlug] = stat;
      }
      return VisitorInitialResult(
        messages: List<VisitorMessageDto>.unmodifiable(messages),
        projectStats: Map<String, ProjectLikeStatsDto>.unmodifiable(statsMap),
        isDemoMode: false,
      );
    } catch (_) {
      return VisitorInitialResult(
        messages: List<VisitorMessageDto>.unmodifiable(
          DemoResumeData.visitorMessages,
        ),
        projectStats: Map<String, ProjectLikeStatsDto>.unmodifiable(statsMap),
        isDemoMode: true,
      );
    }
  }

  /// 向后端发送“给某个项目点赞加一”的请求；如果后端连不上，就原样返回调用方传入的本地乐观数值 `fallback`。
  ///
  /// 【调用链路】由三个前端应用的 `ToggleProjectLikeUseCase` 调用：用例层会先算出本地加一后的 `fallback` 让界面立刻变亮，
  /// 再调用本方法与后端对齐最终计数。
  Future<ProjectLikeStatsDto> likeProject(
    String slug, {
    required ProjectLikeStatsDto fallback,
  }) async {
    try {
      return await _apiClient.likeProject(slug);
    } catch (_) {
      // 后端离线时保留这次本地加一结果，不让界面刚涨上去的点赞数又弹回去。
      return fallback;
    }
  }

  /// 提交访客留言或面试邀约的简版入口，只返回最终留言对象；底层直接复用 `submitMessageDetailed`。
  Future<VisitorMessageDto> submitMessage(
    SubmitVisitorMessageRequest request,
  ) async {
    final result = await submitMessageDetailed(request);
    return result.message;
  }

  /// 提交访客留言或面试邀约的完整入口，返回包含留言对象、演示状态和中文提示语的 `VisitorSubmitResult`。
  ///
  /// 【调用链路】由三个前端应用的 `SubmitVisitorInquiryUseCase` 在做完空白清理与必填校验后调用。
  Future<VisitorSubmitResult> submitMessageDetailed(
    SubmitVisitorMessageRequest request,
  ) async {
    try {
      final created = await _apiClient.submitVisitorMessage(request);
      return VisitorSubmitResult(
        message: created,
        isDemoMode: false,
        feedbackMessage: remoteSubmitFeedback,
      );
    } catch (_) {
      // 后端未连接时在前端本地构造一条带当前时间戳编号的展示记录，让访客在纯静态网页上也能看到提交效果。
      final now = DateTime.now();
      final localMessage = VisitorMessageDto(
        id: now.millisecondsSinceEpoch,
        visitorName: request.visitorName,
        company: request.company,
        role: request.role,
        contact: request.contact,
        messageType: request.messageType,
        content: request.content,
        approved: true,
        createdAt: now,
      );
      return VisitorSubmitResult(
        message: localMessage,
        isDemoMode: true,
        feedbackMessage: demoSubmitFeedback,
      );
    }
  }
}
