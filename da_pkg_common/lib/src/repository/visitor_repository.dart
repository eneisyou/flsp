// =============================================================================
// 【文件定位】访客留言与项目点赞数据仓储（da_pkg_common/lib/src/repository/visitor_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   统一管理访客互动域（`/api/v1/visitor/**`）的全部读写与离线回退策略：
//   1. `loadInitialData()`：先拷贝本地默认统计基线，再并发拉取公开留言墙与项目点赞统计并合并覆盖；
//   2. `likeProject(...)`：发送项目点赞加一请求，成功返回后端真实计数，断网时保留上层算好的乐观计数；
//   3. `submitMessageDetailed(...)`：向后端提交留言/面试邀约，断网时本地构造展示记录并给出如实提示。
// - 【多对多关联文件】
//   * 依赖注入创建方（均传入全局唯一 FlspApiClient 单例）：
//     - fl_app_client_bloc/lib/di/injection.dart（DataDependencyModule.visitorRepository，@lazySingleton）
//     - fl_app_client_cubit/lib/di/injection.dart（DataDependencyModule.visitorRepository，@lazySingleton）
//     - fl_app_client_riverpod/lib/providers/data_providers.dart（visitorRepositoryProvider）
//   * 上游调用方：
//     - fl_app_client_{bloc,cubit,riverpod}/lib/domain/usecases/submit_visitor_inquiry_use_case.dart
//     - fl_app_client_{bloc,cubit,riverpod}/lib/domain/usecases/toggle_project_like_use_case.dart
//     - 三套客户端的访客状态管理器（VisitorBloc / VisitorCubit / VisitorController）
//   * 下游依赖方：
//     - da_pkg_common/lib/src/client/flsp_api_client.dart（/api/v1/visitor/**）
//     - da_pkg_common/lib/src/local/demo_resume_data.dart（initialProjectStats / visitorMessages）
// =============================================================================

// 导入 Dart 官方不可变检查注解 @immutable
import 'package:meta/meta.dart';

// 导入远程客户端、本地演示常量与业务模型
import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';
import '../model/resume_models.dart';

// 【分区】一、仓储返回结果不可变数据类

/// 访客模块首屏初始化结果快照，封装公开留言列表、按项目 `slug` 索引的点赞表和演示状态标志。
// 【注解】@immutable（来自 package:meta）：
//   - 实际效果：静态检查全部字段均为 final 不可变，防止状态流转期间被外部误改。
//   - 等效写法：贴 @freezed 生成值对象；此处仅 3 个字段且不涉 JSON 序列化，手写更精简。
//   - 选择原因：零代码生成开销，同时确保不可变契约。
@immutable
final class VisitorInitialResult {
  /// 创建一个不可变的访客首屏数据快照。
  ///
  /// 参数说明：
  /// - [messages]：已审核公开的访客留言列表（不可修改列表）；
  /// - [projectStats]：以项目 `slug` 为键的点赞/浏览统计映射表（不可修改 Map）；
  /// - [isDemoMode]：是否为本地离线演示数据。
  const VisitorInitialResult({
    // 形参 messages：访客留言墙只读列表
    required this.messages,
    // 形参 projectStats：按项目 slug 索引的只读统计表
    required this.projectStats,
    // 形参 isDemoMode：是否因后端离线切换为演示数据
    required this.isDemoMode,
  });

  /// 已审核通过、可展示在访客留言墙上的留言列表。
  final List<VisitorMessageDto> messages;

  /// 以项目路由标识 `slug` 为键的点赞与浏览量查询表，供列表页与详情页按 `slug` 直接读取。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 为 `true` 表示当前连不上后端访客接口，快照来自 `local/demo_resume_data.dart`。
  final bool isDemoMode;

  // 【注解】@override（来自 dart:core）：覆写 Object.==，逐元素比对 List 与 Map 内容（Dart 默认集合 == 仅比引用地址）。
  // 形参 other：参与相等性比较的右侧对象。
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
    // 逐条按值比较留言列表元素
    for (var i = 0; i < messages.length; i++) {
      if (messages[i] != other.messages[i]) return false;
    }
    // 逐键按值比较项目统计映射表
    for (final entry in projectStats.entries) {
      if (other.projectStats[entry.key] != entry.value) return false;
    }
    return true;
  }

  // 【注解】@override（来自 dart:core）：与 == 配套覆写 Object.hashCode（Map 使用 hashAllUnordered 屏蔽键遍历顺序差异）。
  @override
  int get hashCode => Object.hash(
    Object.hashAll(messages),
    Object.hashAllUnordered(
      projectStats.entries.map((entry) => Object.hash(entry.key, entry.value)),
    ),
    isDemoMode,
  );

  // 【注解】@override（来自 dart:core）：覆写 Object.toString 输出条数与模式方便日志排查。
  @override
  String toString() =>
      'VisitorInitialResult(messages: ${messages.length}, '
      'projectStats: ${projectStats.length}, isDemoMode: $isDemoMode)';
}

/// 访客提交留言或面试邀约的返回结果对象，封装新生成的留言记录、离线标志与底部提示文案。
// 【注解】@immutable（来自 package:meta）：声明全部字段只读不可变。
@immutable
final class VisitorSubmitResult {
  /// 创建一个不可变的访客提交结果对象。
  ///
  /// 参数说明：
  /// - [message]：后端落库后返回的真实留言对象，或离线时本地构造的展示用留言对象；
  /// - [isDemoMode]：`false` 表示已写入后端数据库，`true` 表示仅在前端内存中演示展示；
  /// - [feedbackMessage]：用于底部 SnackBar 展示给用户的中文结果提示语。
  const VisitorSubmitResult({
    // 形参 message：新生成的访客留言展示对象
    required this.message,
    // 形参 isDemoMode：是否处于本地演示提交模式
    required this.isDemoMode,
    // 形参 feedbackMessage：界面底部提示条文案
    required this.feedbackMessage,
  });

  /// 后端保存后返回的真实记录，或断网时在本地临时构造用于立刻上墙展示的记录。
  final VisitorMessageDto message;

  /// 为 `false` 表示已持久化至后端数据库；为 `true` 表示仅当前浏览器会话演示。
  final bool isDemoMode;

  /// 展示给访客的中文确认反馈文案。
  final String feedbackMessage;

  // 【注解】@override（来自 dart:core）：覆写 Object.== 按 3 个字段的值判断相等。
  // 形参 other：参与比较的右侧对象。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is VisitorSubmitResult &&
          runtimeType == other.runtimeType &&
          message == other.message &&
          isDemoMode == other.isDemoMode &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（来自 dart:core）：与 == 配套覆写 Object.hashCode。
  @override
  int get hashCode => Object.hash(message, isDemoMode, feedbackMessage);

  // 【注解】@override（来自 dart:core）：覆写 Object.toString 便于日志与测试排错。
  @override
  String toString() =>
      'VisitorSubmitResult(message: $message, isDemoMode: $isDemoMode, '
      'feedbackMessage: $feedbackMessage)';
}

// 【分区】二、访客互动数据仓储实现类

/// 访客留言墙与项目点赞统计的数据仓储类，统一封装远程请求与断网本地回退。
class VisitorRepository {
  /// 通过构造器注入远程 HTTP 客户端，便于三套应用全局复用连接池及单测打桩。
  ///
  /// 参数说明：
  /// - [_apiClient]：全局共享的 [FlspApiClient] 实例（由各 App 的 DI 模块或 Provider 注入）。
  const VisitorRepository(
    // 形参 _apiClient：由 DataDependencyModule 或 flspApiClientProvider 注入的远程客户端
    this._apiClient,
  );

  /// 远程 HTTP 客户端，对接双后端单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）的 `/api/v1/visitor/**` 接口。
  final FlspApiClient _apiClient;

  /// 提交至真实后端成功后的统一中文反馈文案（注：保留既有测试断言文案）。
  static const String remoteSubmitFeedback = '已成功提交至 sp_svc_visitor，感谢你的留言与邀约！';

  /// 后端离线时本地临时收录留言的中文反馈文案，明确告知未持久化至真实数据库。
  static const String demoSubmitFeedback = '演示模式已收录你的留言（连接后端后将持久化至 PostgreSQL）';

  /// 并发拉取公开访客留言与项目点赞统计；断网时自动切回本地演示快照。
  ///
  /// 【数据流向】
  /// 浅拷贝本地 `DemoResumeData.initialProjectStats` 作为默认基线 ->
  /// 并发请求 `/api/v1/visitor/messages` 与 `/api/v1/visitor/stats` ->
  /// 成功则用后端真实统计覆盖对应 `slug` 条目并返回不可修改集合；失败则返回本地演示数据并标记 `isDemoMode = true`。
  Future<VisitorInitialResult> loadInitialData() async {
    // 拷贝一份新的局部可变 Map，避免直接修改静态基线 DemoResumeData.initialProjectStats 污染后续调用
    final statsMap = <String, ProjectLikeStatsDto>{
      ...DemoResumeData.initialProjectStats,
    };

    try {
      // 并发等待两个独立 GET 请求，缩短访客页初始化耗时
      final (messages, statsList) = await (
        _apiClient.fetchVisitorMessages(),
        _apiClient.fetchProjectStats(),
      ).wait;
      // 用后端返回的真实统计覆盖对应 slug，后端未返回的演示项目继续保留默认基数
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

  /// 向后端发送“给指定项目点赞加一”的请求；若后端不可达，原样保留调用方算好的本地乐观计数 [fallback]。
  ///
  /// 参数说明：
  /// - [slug]：被点赞项目的路由标识（由三套应用的 `ToggleProjectLikeUseCase` 传入）；
  /// - [fallback]：用例层先算好的本地乐观加一结果 [ProjectLikeStatsDto]，用于在断网时兜底避免数字回弹。
  Future<ProjectLikeStatsDto> likeProject(
    // 形参 slug：被点赞作品集项目的唯一 slug
    String slug, {
    // 形参 fallback：由 ToggleProjectLikeUseCase 预计算的本地乐观加一统计对象
    required ProjectLikeStatsDto fallback,
  }) async {
    try {
      return await _apiClient.likeProject(slug);
    } catch (_) {
      // 后端离线时保留本地乐观计数，确保界面数字不倒退
      return fallback;
    }
  }

  /// 提交访客留言或面试邀约的简版入口，仅返回最终 [VisitorMessageDto]；内部直接委托给 [submitMessageDetailed]。
  ///
  /// 参数说明：
  /// - [request]：访客留言提交载荷 [SubmitVisitorMessageRequest]。
  Future<VisitorMessageDto> submitMessage(
    // 形参 request：待提交的留言或面试邀约载荷
    SubmitVisitorMessageRequest request,
  ) async {
    final result = await submitMessageDetailed(request);
    return result.message;
  }

  /// 提交访客留言或面试邀约的完整入口，返回包含留言对象、离线状态和提示文案的 [VisitorSubmitResult]。
  ///
  /// 参数说明：
  /// - [request]：由三套应用的 `SubmitVisitorInquiryUseCase` 完成空白清理与必填校验后传入的 [SubmitVisitorMessageRequest]。
  Future<VisitorSubmitResult> submitMessageDetailed(
    // 形参 request：已校验通过的不可变留言请求对象
    SubmitVisitorMessageRequest request,
  ) async {
    try {
      // 优先请求后端 POST /api/v1/visitor/messages 真实落库
      final created = await _apiClient.submitVisitorMessage(request);
      return VisitorSubmitResult(
        message: created,
        isDemoMode: false,
        feedbackMessage: remoteSubmitFeedback,
      );
    } catch (_) {
      // 后端离线时在本地构造带时间戳 ID 的展示用记录，让纯静态演示页也能实时展示反馈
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
