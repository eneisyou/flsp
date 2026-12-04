// =============================================================================
// 【文件定位】AI 数字分身提问用例（fl_app_client_bloc/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责把用户输入整理为气泡消息对象，
//   并向数字分身数据仓储发起单轮问答。
// - 【作用与原理】
//   在多轮对话界面中，用户点击发送后，页面需要立刻显示右侧用户提问气泡并点亮思考状态，
//   随后再把 AI 的回答气泡、更新后的推荐问题和会话编号一起补进对话列表。
//   本用例把“校验空白并构造用户气泡”与“请求回复并转成助手气泡结果”封装成两个清晰方法，
//   让 `TwinChatBloc` 不必直接拼接气泡编号规则或直接操作 `TwinRepository`。
// - 【依赖来源】
//   * 构造器参数 `_twinRepository`（类型 `TwinRepository` 定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）：
//     - 在正式运行应用时，由 `lib/di/injection.dart` 中的 `DataDependencyModule.twinRepository(FlspApiClient apiClient)`
//       创建并注册为 `get_it` 懒加载单例；
//     - 因为本类标注了 `@injectable`，运行 `dart run build_runner build` 后，`lib/di/injection.config.dart`
//       会自动把 `TwinRepository` 传入本类，再把本类注入 `TwinChatBloc`。
// - 【调用链路】
//   * 上游调用方：`lib/features/twin/bloc/twin_chat_bloc.dart` 中的 `TwinChatBloc._onQuestionAsked`；
//   * 下游依赖方：`da_pkg_common` 中的 `TwinRepository.ask(...)`。
// - 【数据流向】
//   `TwinChatBloc` 收到 `TwinChatEvent.questionAsked(rawQuestion)`
//   ──▶ 调用 `buildUserEntry(rawQuestion)`：若为空白则返回 `null` 直接忽略，否则产出右侧用户气泡立刻展示
//   ──▶ 调用 `fetchAssistantTurn(question, sessionId)`：请求 `TwinRepository.ask(...)`
//   ──▶ 把返回内容整理成不可变的 `TwinReplyTurn` 交给 `TwinChatBloc` 更新对话列表与会话编号。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】单轮 AI 回复不可变结果数据类

/// 单轮 AI 数字分身问答完成后返回给状态机的不可变结果对象。
// 【注解】@immutable（来自 `package:freezed_annotation` 导出的 `meta` 注解）：要求静态分析器
//   检查全部字段为只读 `final`，保证对话状态快照在传递过程中不会被意外改写。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果对象。
  const TwinReplyTurn({
    required this.assistantEntry,
    required this.suggestedQuestions,
    required this.sessionId,
    required this.isDemoMode,
  });

  /// 已经转换好的左侧 AI 回复聊天气泡，可直接追加到当前对话列表末尾。
  final TwinChatEntry assistantEntry;

  /// 本轮回复附带的推荐后续提问列表，用于在输入框上方更新快捷问题按钮。
  final List<String> suggestedQuestions;

  /// 本轮问答确认使用的会话编号，下一轮继续带给后端以保持多轮上下文连贯。
  final String? sessionId;

  /// 为 `true` 表示本次回答走了后端降级或前端本地简历离线回答，为 `false` 表示在线正常回答。
  final bool isDemoMode;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，按全部字段和推荐问题列表逐项比较相等。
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

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便排查日志和单元测试差异。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, '
      'suggestedQuestions: $suggestedQuestions, sessionId: $sessionId, '
      'isDemoMode: $isDemoMode)';
}

// 【分区】AI 数字分身提问用例实现类

/// 负责处理用户提问整理与 AI 数字分身单轮问答调用的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：让代码生成器把本类注册进 `get_it`，
//   并自动注入给 `TwinChatBloc`。
@injectable
class AskDigitalTwinUseCase {
  /// 创建数字分身提问用例实例，通过构造器接收 `TwinRepository`。
  const AskDigitalTwinUseCase(this._twinRepository);

  /// AI 数字分身数据仓储，负责发起远程问答请求并在后端不可达时提供本地离线回答。
  final TwinRepository _twinRepository;

  /// 清理用户输入并生成一条右侧用户提问气泡；如果输入去掉空格后为空，则返回 `null` 表示无需发送。
  ///
  /// 【规则级别】[工程规范] 允许可选传入 `now` 时间戳，这样在单元测试里就能精确断言气泡的编号和时间，
  /// 不受当前系统时钟波动影响。
  TwinChatEntry? buildUserEntry(String rawQuestion, {DateTime? now}) {
    final trimmed = rawQuestion.trim();
    if (trimmed.isEmpty) return null;

    final timestamp = now ?? DateTime.now();
    return TwinChatEntry(
      id: 'u-${timestamp.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: timestamp,
    );
  }

  /// 向数字分身仓储发送一轮正式提问，并把仓储结果组装成可直接写入状态的 `TwinReplyTurn`。
  Future<TwinReplyTurn> fetchAssistantTurn({
    required String question,
    String? sessionId,
  }) async {
    final replyResult = await _twinRepository.ask(
      message: question.trim(),
      sessionId: sessionId,
    );
    return TwinReplyTurn(
      assistantEntry: replyResult.toAssistantEntry(),
      suggestedQuestions: List<String>.unmodifiable(
        replyResult.suggestedQuestions,
      ),
      sessionId: replyResult.sessionId,
      isDemoMode: replyResult.isDemoMode,
    );
  }
}
