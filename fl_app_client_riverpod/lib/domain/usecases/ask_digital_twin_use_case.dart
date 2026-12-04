// =============================================================================
// 【文件定位】AI 数字分身提问业务用例（fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），纯 Dart 实现，不依赖界面组件。
// - 【作用与原理】
//   把一轮完整的 AI 数字分身对话拆成两个职责单一的步骤，供状态管理器分段刷新界面：
//   1. `buildUserEntry(...)`：先清理提问文字前后空白，空白提问直接返回 `null` 拦下；合法提问则生成带唯一编号
//      和时间戳的用户侧气泡 `TwinChatEntry`，让界面立刻显示访客发出的问题并点亮 3D 思考光环；
//   2. `fetchAssistantTurn(...)`：带着清理后的提问和当前 `sessionId` 调用 `TwinRepository.ask(...)`，
//      把返回的回复转换成右侧/左侧气泡和推荐追问打包进 `TwinReplyTurn` 交回状态层。
// - 【依赖来源】
//   * 构造器参数 `_twinRepository`（类型 `TwinRepository` 定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）：
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，由 `@Riverpod(keepAlive: true)` 函数
//     `askDigitalTwinUseCase(Ref ref)` 通过 `ref.watch(twinRepositoryProvider)` 取出常驻仓储单例并注入，
//     对外暴露为 `askDigitalTwinUseCaseProvider`。
// - 【调用链路】
//   * 上游调用方：`lib/features/twin/provider/twin_chat_provider.dart` 中的 `TwinChatNotifier.askQuestion(...)`，
//     通过 `ref.read(askDigitalTwinUseCaseProvider)` 依次调用 `buildUserEntry` 与 `fetchAssistantTurn`；
//   * 下游依赖方：`TwinRepository.ask(message: ..., sessionId: ...)`；
//   * 结果去向：生成的 `TwinChatEntry` 与 `TwinReplyTurn` 更新 `TwinChatState`，进而驱动聊天气泡列表与 3D 思考光环。
// - 【数据流向】
//   用户输入提问文本
//   ──▶ `buildUserEntry` 清理空白并产出用户气泡（空白输入直接返回 `null` 退出）
//   ──▶ 状态层先上屏用户气泡并把 `isThinking` 设为 `true`
//   ──▶ `fetchAssistantTurn` 请求后端 Spring AI 或本地离线规则回复并打包成 `TwinReplyTurn`
//   ──▶ 状态层追加 AI 回复气泡、更新 `sessionId` 与推荐问题并关闭 `isThinking`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】AI 单轮回复结果不可变对象

/// AI 数字分身单轮回答的整理结果，包含可直接上屏的 AI 气泡、推荐追问、会话编号和演示标志。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：确保本结果类的全部字段为只读 `final`。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果对象。
  const TwinReplyTurn({
    required this.assistantEntry,
    required this.suggestedQuestions,
    required this.sessionId,
    required this.isDemoMode,
  });

  /// 已转换好、可直接追加进聊天列表的 AI 回复气泡对象。
  final TwinChatEntry assistantEntry;

  /// 展示在输入框上方的下一轮快捷提问建议列表。
  final List<String> suggestedQuestions;

  /// 多轮对话持续携带的会话编号，便于后端关联上下文记忆。
  final String? sessionId;

  /// 为 `true` 表示本轮回答走了后端降级或本地离线简历应答；为 `false` 表示后端大模型正常回答。
  final bool isDemoMode;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，逐项比对回复气泡、推荐问题列表和会话状态。
  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! TwinReplyTurn || runtimeType != other.runtimeType) {
      return false;
    }
    if (assistantEntry != other.assistantEntry ||
        sessionId != other.sessionId ||
        isDemoMode != other.isDemoMode ||
        suggestedQuestions.length != other.suggestedQuestions.length) {
      return false;
    }
    for (var i = 0; i < suggestedQuestions.length; i++) {
      if (suggestedQuestions[i] != other.suggestedQuestions[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(
    assistantEntry,
    Object.hashAll(suggestedQuestions),
    sessionId,
    isDemoMode,
  );

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便打印日志和查看测试断言失败原因。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, sessionId: $sessionId, '
      'isDemoMode: $isDemoMode, suggestedQuestions: ${suggestedQuestions.length})';
}

// 【分区】AI 数字分身提问用例实现

/// 负责构造用户提问气泡并向数字分身仓储获取单轮回答的纯 Dart 业务用例。
class AskDigitalTwinUseCase {
  /// 通过构造器接收 `TwinRepository`，由 Riverpod 依赖图或单元测试负责注入具体实现。
  const AskDigitalTwinUseCase(this._twinRepository);

  /// AI 数字分身数据仓储，负责调用后端 Spring AI 服务或在后端未连接时走本地关键词回复。
  final TwinRepository _twinRepository;

  /// 第一阶段同步处理：去掉用户提问首尾空白；若为空白输入返回 `null`，否则构造用户侧聊天气泡。
  ///
  /// 【作用与原理】提供可选参数 `now` 方便单元测试传入固定时间点，从而精确断言生成的气泡编号与时间戳。
  TwinChatEntry? buildUserEntry(String rawQuestion, {DateTime? now}) {
    final trimmed = rawQuestion.trim();
    if (trimmed.isEmpty) {
      return null;
    }
    final ts = now ?? DateTime.now();
    return TwinChatEntry(
      id: 'u-${ts.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: ts,
    );
  }

  /// 第二阶段异步请求：向仓储发送清理后的提问与当前 `sessionId`，并将回答封装为 `TwinReplyTurn`。
  Future<TwinReplyTurn> fetchAssistantTurn({
    required String question,
    String? sessionId,
  }) async {
    final replyResult = await _twinRepository.ask(
      message: question,
      sessionId: sessionId,
    );
    return TwinReplyTurn(
      assistantEntry: replyResult.toAssistantEntry(),
      suggestedQuestions: replyResult.suggestedQuestions,
      sessionId: replyResult.sessionId,
      isDemoMode: replyResult.isDemoMode,
    );
  }
}
