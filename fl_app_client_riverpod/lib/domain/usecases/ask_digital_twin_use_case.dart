// =============================================================================
// 【文件定位】AI 数字分身提问业务用例（fl_app_client_riverpod/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，零界面组件依赖。
// - 【作用与原理】
//   将一轮完整的 AI 数字分身问答拆成两个独立步骤，供状态控制器分两阶段刷新界面：
//   1. `buildUserEntry(...)`：同步清理提问文本首尾空白，纯空白直接返回 `null` 拦下；合法输入则构造带唯一 ID
//      和时间戳的用户侧气泡 `TwinChatEntry`，让界面立刻展示用户问题并点亮 3D 人物说话状态；
//   2. `fetchAssistantTurn(...)`：携清理后的提问和当前 `sessionId` 调用 `TwinRepository.ask(...)`，
//      把仓储回复封装成包含 AI 气泡、下一轮推荐追问与会话编号的 `TwinReplyTurn` 交回状态层。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`TwinRepository`（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`），
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中由 `askDigitalTwinUseCase(Ref ref)` 注入并缓存；
//   * 上游调用方：`fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart` 中的 `TwinChatNotifier.askQuestion(...)`；
//   * 单测覆盖：`fl_app_client_riverpod/test/usecases_test.dart` 与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   用户输入提问文本 ──▶ `buildUserEntry` 过滤空白并产出用户气泡
//   ──▶ 状态层先上屏用户气泡并置 `isThinking = true`
//   ──▶ `fetchAssistantTurn` 请求后端 Spring AI 或本地离线关键词回复并打包成 `TwinReplyTurn`
//   ──▶ 状态层追加 AI 回复气泡、更新 `sessionId` 与推荐问题并关闭 `isThinking`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `TwinRepository`、`TwinChatEntry` 与 `TwinReplyResult`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 仅按需导入 `@immutable` 元数据注解（由 `package:freezed_annotation` 转发自 `package:meta`）。
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】AI 单轮回复结果不可变对象

/// AI 数字分身单轮回答的整理结果，包含可直接上屏的 AI 气泡、推荐追问、会话编号和演示标志。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：要求静态分析器校验全部实例字段为 `final` 只读；
// Dart 中无替代注解，配合 `final class` 保证回复结果对象绝对不可变。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果对象。
  const TwinReplyTurn({
    // 已由 `TwinReplyResult.toAssistantEntry()` 转换好的 AI 侧对话气泡（含回复文本与 `@Tool` 调用标签）。
    required this.assistantEntry,
    // 后端或本地演示规则返回的下一轮推荐快捷提问列表，供 `TwinChatSectionView` 顶部胶囊刷新。
    required this.suggestedQuestions,
    // 多轮对话上下文会话编号（可能为 `null`），下次继续提问时原样传回给后端关联历史上下文。
    required this.sessionId,
    // 是否走了后端降级或本地离线规则回复（`false` 表示后端大模型正常回答）。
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

  // 【注解】@override（Dart 内置常量注解）：覆写基类 `Object.==`，逐项比对回复气泡、推荐问题列表和会话状态；无等效替代注解。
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
    // 逐项比较推荐问题列表内容，避免 Dart 默认 `List ==` 只比较引用地址。
    for (var i = 0; i < suggestedQuestions.length; i++) {
      if (suggestedQuestions[i] != other.suggestedQuestions[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写基类 `Object.hashCode`；无等效替代注解。
  @override
  int get hashCode => Object.hash(
    assistantEntry,
    Object.hashAll(suggestedQuestions),
    sessionId,
    isDemoMode,
  );

  // 【注解】@override（Dart 内置常量注解）：覆写基类 `Object.toString`，方便打印日志和查看测试断言失败原因；无等效替代注解。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, sessionId: $sessionId, '
      'isDemoMode: $isDemoMode, suggestedQuestions: ${suggestedQuestions.length})';
}

// 【分区】AI 数字分身提问用例实现

/// 负责构造用户提问气泡并向数字分身仓储获取单轮回答的纯 Dart 业务用例。
class AskDigitalTwinUseCase {
  /// 通过构造器接收 `TwinRepository`，由 `data_providers.dart` 或单元测试提供具体实现。
  const AskDigitalTwinUseCase(
    // AI 数字分身数据仓储实例，来自 `data_providers.dart` 的 `ref.watch(twinRepositoryProvider)` 或单测 Mock。
    this._twinRepository,
  );

  /// AI 数字分身数据仓储，负责调用后端 Spring AI 服务或在后端不可达时走本地关键词回复。
  final TwinRepository _twinRepository;

  /// 第一阶段同步处理：去掉用户提问首尾空白；若为空白输入返回 `null`，否则构造用户侧聊天气泡。
  ///
  /// 【作用与原理】暴露可选参数 `now` 方便 `test/usecases_test.dart` 传入固定时间点，精确断言生成的气泡 ID 与时间戳。
  TwinChatEntry? buildUserEntry(
    // 访客输入的原始提问字符串（可能含首尾空格或换行）。
    String rawQuestion, {
    // 可选自定义时间戳；生产调用不传（默认 `DateTime.now()`），单元测试可传固定时刻确保断言稳定。
    DateTime? now,
  }) {
    final trimmed = rawQuestion.trim();
    if (trimmed.isEmpty) {
      return null;
    }
    final ts = now ?? DateTime.now();
    // 使用微秒级时间戳拼接 `'u-'` 前缀生成单会话内唯一用户消息 ID。
    return TwinChatEntry(
      id: 'u-${ts.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: ts,
    );
  }

  /// 第二阶段异步请求：向仓储发送清理后的提问与当前 `sessionId`，并将回答封装为 `TwinReplyTurn`。
  Future<TwinReplyTurn> fetchAssistantTurn({
    // 第一阶段已去空白的合法提问内容，来自 `userEntry.content`。
    required String question,
    // 当前多轮对话的会话编号（首轮为 `null`，续轮来自 `TwinChatState.sessionId`）。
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
