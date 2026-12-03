// =============================================================================
// 【L1 文件定位】访客留言与项目点赞统计数据仓储层（da_pkg_common/lib/src/repository/visitor_repository.dart）
// -----------------------------------------------------------------------------
// - 职责：作为 `sp_svc_visitor`（访客留言墙、面试邀约提交与项目点赞计数）在客户端的唯一
//   数据仓储入口，统一封装首屏并发数据合并、项目点赞的断网本地回退以及访客留言的离线演示
//   入墙构造逻辑，确保 Bloc、Cubit、Riverpod 三套前端应用复用完全一致的业务规则与兜底行为。
// - 设计要点：
//   1) `loadInitialData()`：并发拉取远程留言与点赞统计，并以本地初始统计表为底座执行覆盖合并，
//      这样即便远程统计表只返回了部分热门项目，其余项目也依然保留完整初始基数；
//   2) `likeProject(...)`：配合前端乐观更新（Optimistic UI）模式，请求后端成功时返回服务端权威
//      最新计数，网络断开时无缝返回调用方传入的本地乐观回退快照，避免页面数字突然回跳；
//   3) `submitMessage(...)` 与 `submitMessageDetailed(...)`：既提供返回强类型留言 DTO 的精简方法，
//      也提供附带降级标记和用户提示语的详情结果方法，与原 `VisitorCubit` 的交互文案保持百分百一致。
// - 上下游联动：
//   * 上游通信层：依赖注入的 `FlspApiClient`；
//   * 降级数据源：`DemoResumeData.visitorMessages` 与 `DemoResumeData.initialProjectStats`；
//   * 下游消费方：三套前端架构应用中的访客状态管理层及 `da_pkg_common` 纯 Dart 单元测试。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../data/demo_resume_data.dart';
import '../model/resume_models.dart';

/// 访客模块首屏初始化结果不可变快照，同时承载公开留言墙列表、按项目标识索引的点赞映射表及演示标志。
///
/// 通过将两个并发接口的查询结果合并为单一不可变对象返回，上层状态管理层可以在一次状态更新中原子化地
/// 刷新作品集点赞数字与访客留言墙，避免界面出现先刷出留言再闪动刷新点赞数的割裂现象。
// 【注解】@immutable（来自 `package:meta`）：强制本快照类的所有字段在编译期保持只读不可变，防止下游
// 视图或状态管理器直接篡改快照内部引用，保障单向数据流的可预测性与状态去重准确性。
@immutable
final class VisitorInitialResult {
  /// 构造不可变的访客首屏数据快照，包含公开留言列表、项目互动统计字典与离线降级标志位。
  const VisitorInitialResult({
    required this.messages,
    required this.projectStats,
    required this.isDemoMode,
  });

  /// 已审核可公开展示的访客留言与面试邀约列表，按服务端返回顺序或离线演示数据顺序排列。
  final List<VisitorMessageDto> messages;

  /// 以项目唯一标识 `slug` 为键的点赞与浏览统计映射表，便于作品集列表与详情页以常量时间复杂度查询。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 标识本次初始化结果是否回退到了本地离线演示数据，为 `true` 时代表远程访客微服务暂不可达。
  final bool isDemoMode;

  // 【注解】@override（Dart 核心内置注解）：校验本方法准确覆写 `Object.==`，综合比较列表元素、
  // 映射表键值对与布尔标志，确保纯 Dart 单元测试能够直接对整个快照对象进行值相等断言。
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
    // 逐项比对有序留言列表，避免默认 List 引用比较导致同内容不同实例判定为不相等。
    for (var i = 0; i < messages.length; i++) {
      if (messages[i] != other.messages[i]) return false;
    }
    // 逐键比对项目点赞映射表，确保相同键值内容在不同 Map 实例间依然判定为相等。
    for (final entry in projectStats.entries) {
      if (other.projectStats[entry.key] != entry.value) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.hashCode`，结合集合内容哈希与降级标志
  // 计算稳定散列值，保证两个按值相等的初始化快照必然拥有完全一致的哈希码。
  @override
  int get hashCode => Object.hash(
    Object.hashAll(messages),
    Object.hashAllUnordered(
      projectStats.entries.map((entry) => Object.hash(entry.key, entry.value)),
    ),
    isDemoMode,
  );

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.toString`，输出留言数量、统计条目数与
  // 模式状态摘要，方便开发者在排查前后端联调问题时迅速看清初始化快照内容。
  @override
  String toString() =>
      'VisitorInitialResult(messages: ${messages.length}, '
      'projectStats: ${projectStats.length}, isDemoMode: $isDemoMode)';
}

/// 访客留言提交操作的结构化返回结果，在保留新留言实体的同时一并携带离线标识与反馈提示文案。
///
/// 当上层状态控制器既需要把新留言插入列表顶部，又需要向界面弹出区分“已入库”和“本地演示已收录”的
/// 轻提示时，直接消费本结果对象即可彻底消除状态层对底层网络异常的重复捕获。
// 【注解】@immutable（来自 `package:meta`）：声明本结果值对象全程只读不可变，确保在异步流传递与
// 状态更新链路中不会被中途改写属性。
@immutable
final class VisitorSubmitResult {
  /// 构造不可变的访客留言提交结果，封装已生成的留言对象、演示模式标志与友好反馈文案。
  const VisitorSubmitResult({
    required this.message,
    required this.isDemoMode,
    required this.feedbackMessage,
  });

  /// 服务端入库后返回的权威留言实体，或在断网离线演示模式下本地即时合成的展示用留言实体。
  final VisitorMessageDto message;

  /// 标识本次提交是否命中了离线演示降级通道；为 `false` 表示已成功落库至远程后端服务。
  final bool isDemoMode;

  /// 面向访客展示的一次性反馈提示语，与原版交互体验保持完全一致的中文确认措辞。
  final String feedbackMessage;

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.==`，按留言实体、降级标志与提示文案三项
  // 进行严格值相等比较，支撑状态机单元测试验证提交结果。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is VisitorSubmitResult &&
          runtimeType == other.runtimeType &&
          message == other.message &&
          isDemoMode == other.isDemoMode &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.hashCode`，确保与值相等判定规则严格对齐。
  @override
  int get hashCode => Object.hash(message, isDemoMode, feedbackMessage);

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.toString`，便于测试断言失败时清晰展示差异。
  @override
  String toString() =>
      'VisitorSubmitResult(message: $message, isDemoMode: $isDemoMode, '
      'feedbackMessage: $feedbackMessage)';
}

/// 访客留言墙与项目互动统计数据仓储类，收敛针对后端 `sp_svc_visitor` 微服务的全部数据读写与离线降级。
///
/// 通过把所有网络容错逻辑统一收口在本类内部，上层无论是事件驱动的 Bloc、方法驱动的 Cubit，
/// 还是响应式的 Riverpod Notifier，都能以极简的异步调用完成首屏加载、表单提交与乐观点赞同步。
class VisitorRepository {
  /// 通过构造函数注入底层统一 HTTP 客户端，便于生产环境复用单例连接池且支持测试环境替换模拟实现。
  const VisitorRepository(this._apiClient);

  /// 底层统一 REST 客户端实例，负责向访客互动微服务发起留言与统计相关接口调用。
  final FlspApiClient _apiClient;

  /// 远程后端提交成功后的标准中文确认提示语，确保多套前端应用向用户展示完全统一的回执文案。
  static const String remoteSubmitFeedback =
      '已成功提交至 sp_svc_visitor，感谢你的留言与邀约！';

  /// 后端离线时触发本地演示收录的标准中文提示语，明确告知访客连接后端后才会写入真实数据库。
  static const String demoSubmitFeedback =
      '演示模式已收录你的留言（连接后端后将持久化至 PostgreSQL）';

  /// 并发拉取公开访客留言与全部项目点赞统计，若后端不可达则无缝降级为本地离线演示快照。
  ///
  /// 无论远程接口是否成功，本方法都会先铺入 `DemoResumeData.initialProjectStats` 作为底座，
  /// 再用服务端返回的真实统计覆盖对应项目键，确保界面上展示的每一个精选项目都有完整的统计数据。
  Future<VisitorInitialResult> loadInitialData() async {
    // 以离线种子统计表拷贝作为基础字典，避免直接修改静态共享集合导致多测试间状态串扰。
    final statsMap = <String, ProjectLikeStatsDto>{
      ...DemoResumeData.initialProjectStats,
    };

    try {
      // 使用 Dart 3 Record 并发扩展同时请求留言列表与项目统计列表，大幅降低首屏互动数据总等待时间。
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
      // 当访客微服务离线、连接超时或并发请求任一环节失败时，平滑切入离线演示留言与默认统计表。
      return VisitorInitialResult(
        messages: List<VisitorMessageDto>.unmodifiable(
          DemoResumeData.visitorMessages,
        ),
        projectStats: Map<String, ProjectLikeStatsDto>.unmodifiable(statsMap),
        isDemoMode: true,
      );
    }
  }

  /// 向后端上报指定项目的点赞递增请求，若后端不可达则返回调用方提供的本地乐观回退统计对象。
  ///
  /// 该设计与前端乐观更新流程天然契合：用户点击点赞后界面先立刻加一，同时把加一后的快照作为
  /// `fallback` 传入本方法，在线时以服务端权威计数校准覆盖，离线时则稳妥保留本次本地点赞成果。
  Future<ProjectLikeStatsDto> likeProject(
    String slug, {
    required ProjectLikeStatsDto fallback,
  }) async {
    try {
      return await _apiClient.likeProject(slug);
    } catch (_) {
      // 网络断开或后端未启动时直接原样返还本地乐观快照，防止界面点赞数字发生回滚闪烁。
      return fallback;
    }
  }

  /// 提交访客留言或面试邀约并返回结果留言实体，断网时自动在本地合成演示留言以保持交互闭环。
  ///
  /// 若调用方还需要同时获知本次提交是否进入演示模式以及对应的提示横幅文案，可以直接调用下方
  /// `submitMessageDetailed` 方法，二者底层共享同一套提交与离线兜底实现。
  Future<VisitorMessageDto> submitMessage(
    SubmitVisitorMessageRequest request,
  ) async {
    final result = await submitMessageDetailed(request);
    return result.message;
  }

  /// 提交访客留言或面试邀约，并返回包含新留言实体、演示模式标记及反馈提示语的完整结果快照。
  ///
  /// 在线时把表单内容原样提交给后端入库并返回带服务端主键的记录；离线时严格复刻原有本地构造策略，
  /// 生成带当前时间戳主键且默认审核通过的展示实体，让离线访客也能立刻看到自己的留言上墙。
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
      // 后端不可达时构造本地演示留言实体，字段映射与原 VisitorCubit 离线降级行为保持完全一致。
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
