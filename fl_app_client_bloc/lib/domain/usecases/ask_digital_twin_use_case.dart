// =============================================================================
// 【文件定位】AI 数字分身提问用例（fl_app_client_bloc/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，负责构造用户提问气泡并执行单轮问答。
// - 【作用与原理】
//   将一轮多轮对话拆成两步供 `TwinChatBloc` 分阶段更新界面：
//   1. `buildUserEntry(...)`：同步裁剪输入空白（空白输入返回 `null` 拦下），构造带唯一 ID 和时间戳的用户侧气泡；
//   2. `fetchAssistantTurn(...)`：调用 `TwinRepository.ask(...)` 请求后端 Spring AI 或离线本地规则，
//      将回复气泡、不可修改推荐追问列表与会话编号封装成不可变 `TwinReplyTurn` 返回状态机。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`），
//     由 `fl_app_client_bloc/lib/di/injection.dart` 注册为 `@lazySingleton` 并经 `injection.config.dart` 自动注入本类；
//   * 上游调用方：`fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart` 中的 `TwinChatBloc._onQuestionAsked`；
//   * 单测覆盖：`fl_app_client_bloc/test/usecases_test.dart` 与 `fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   `TwinChatBloc` 收到 `TwinChatEvent.questionAsked(rawQuestion)`
//   ──▶ `buildUserEntry` 清理空白并生成用户气泡立刻上屏、打开 `isThinking`
//   ──▶ `fetchAssistantTurn` 请求仓储并返回 `TwinReplyTurn` ──▶ 更新 AI 气泡、`sessionId` 并关闭 `isThinking`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `TwinRepository`、`TwinChatEntry` 与 `TwinReplyResult`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Freezed 注解库以使用其转发的 `@immutable` 注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入依赖注入注解库，使用 `@injectable` 注册用例工厂。
import 'package:injectable/injectable.dart';

// 【分区】单轮 AI 回复不可变结果数据类

/// 单轮 AI 数字分身问答完成后返回给状态机的不可变结果对象。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：要求静态分析器校验全部字段为 `final` 只读；
// Dart 中无替代注解，配合 `final class` 保证对话结果对象绝对不可变。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果对象。
  const TwinReplyTurn({
    // 已由 `TwinReplyResult.toAssistantEntry()` 转换好的 AI 侧对话气泡（含正文与 `@Tool` 工具标签）。
    required this.assistantEntry,
    // 本轮回复附带的不可修改下一轮推荐提问列表，用于刷新 `TwinChatSectionView` 顶部快捷问题胶囊。
    required this.suggestedQuestions,
    // 后端或本地会话维护的上下文编号（可能为 `null`），下一轮继续回传以保持多轮记忆。
    required this.sessionId,
    // 为 `true` 表示本次回答走了后端降级或前端离线规则，为 `false` 表示在线正常回答。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.==`，按全部字段和推荐问题列表逐项比较相等；无等效替代注解。
  @override
  bool operator ==(
    // 待比较的另一个对象，由运行期或测试 `expect` 传入。
    Object other,
  ) {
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

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写 `Object.hashCode`；无等效替代注解。
  @override
  int get hashCode => Object.hash(
    assistantEntry,
    Object.hashAll(suggestedQuestions),
    sessionId,
    isDemoMode,
  );

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.toString`，方便排查日志和单元测试差异；无等效替代注解。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, '
      'suggestedQuestions: $suggestedQuestions, sessionId: $sessionId, '
      'isDemoMode: $isDemoMode)';
}

// 【分区】AI 数字分身提问用例实现类

/// 负责处理用户提问整理与 AI 数字分身单轮问答调用的纯 Dart 业务用例。
// 【注解】@injectable（来自 `package:injectable`）：在 `lib/di/injection.config.dart` 注册为工厂依赖（等效于 `@Injectable()`），
// 自动从 `get_it` 注入 `TwinRepository` 并装配给 `TwinChatBloc`。
@injectable
class AskDigitalTwinUseCase {
  /// 创建数字分身提问用例实例，通过构造器接收 `TwinRepository`。
  const AskDigitalTwinUseCase(
    // AI 数字分身数据仓储实例，生产环境来自 `DataDependencyModule.twinRepository`，测试环境来自 Mock。
    this._twinRepository,
  );

  /// AI 数字分身数据仓储，负责发起远程问答请求并在后端不可达时提供本地离线回答。
  final TwinRepository _twinRepository;

  /// 清理用户输入并生成一条右侧用户提问气泡；如果输入去掉空格后为空，则返回 `null` 表示无需发送。
  ///
  /// 【规则级别】《工程规范》 允许可选传入 `now` 时间戳，便于 `test/usecases_test.dart` 精确断言气泡 ID 与时间戳。
  TwinChatEntry? buildUserEntry(
    // 访客输入的原始提问字符串（可能含前后空格）。
    String rawQuestion, {
    // 可选自定义时间点；生产环境不传默认取 `DateTime.now()`，单元测试可传固定时刻确保断言稳定。
    DateTime? now,
  }) {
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

  /// 向数字分身仓储发送一轮正式提问，并把仓储结果组装成不可变的 `TwinReplyTurn`（同时确保推荐问题列表不可修改）。
  Future<TwinReplyTurn> fetchAssistantTurn({
    // 待发送的提问文本（本方法内部额外执行一次 `.trim()` 兜底防御空白），来自 `userEntry.content` 或单测直接调用。
    required String question,
    // 当前多轮对话上下文会话编号（首轮为 `null`，续轮来自 `TwinChatState.sessionId`）。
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
