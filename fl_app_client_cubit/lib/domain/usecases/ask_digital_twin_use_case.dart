// =============================================================================
// 【文件定位】AI 数字分身问答用例（fl_app_client_cubit/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），封装单轮问答的输入清洗与回复组装规则。
// - 【作用与原理】
//   为了在用户点击发送按钮的瞬间就能看到自己的提问气泡并点亮 3D 人物思考光环，本用例把一轮问答分成两步：
//   1. `buildUserEntry(...)`：去掉原始输入首尾空白；若为空白输入返回 `null` 阻止发送，否则生成标准用户消息对象；
//   2. `fetchAssistantTurn(...)`：携带已清理的问题文本和当前 `sessionId` 调用 `TwinRepository.ask(...)`，
//      把仓储返回的 `TwinReplyResult` 转成不可变的 `TwinReplyTurn`（内含左侧 AI 气泡、新推荐问题与会话编号）。
// - 【依赖来源】
//   * 构造器参数 `_twinRepository`（类型 `TwinRepository` 定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）：
//     - 具体实例由 `lib/di/injection.dart` 中的 `DataDependencyModule.twinRepository(FlspApiClient)` 创建并注册为 `@lazySingleton`；
//     - 运行 `dart run build_runner build` 后，由 `lib/di/injection.config.dart` 自动注入本类构造器。
// - 【调用链路】
//   * 上游调用方：`lib/features/twin/cubit/twin_chat_cubit.dart` 中的 `TwinChatCubit.askQuestion(...)`；
//   * 下游依赖方：`da_pkg_common` 中的 `TwinRepository.ask(...)`；
//   * 返回结果：`TwinChatEntry?`（用户气泡）与 `TwinReplyTurn`（本轮 AI 回答汇总），由 `TwinChatCubit` 写入状态流。
// - 【数据流向】
//   原始提问字符串 ──▶ `buildUserEntry` 去空白并构造用户气泡（纯空白返回 `null` 直接结束）
//   ──▶ `TwinChatCubit` 立刻发出 `isThinking: true` ──▶ `fetchAssistantTurn` 调用 `TwinRepository.ask`
//   ──▶ 组装 `TwinReplyTurn` ──▶ `TwinChatCubit` 追加 AI 气泡并把 `isThinking` 复位为 `false`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/ask_digital_twin_use_case.dart` 逻辑保持一致，
//   把提问校验、气泡编号规则和回复拼装从状态管理器中解耦出来。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】单轮 AI 问答结果不可变对象

/// AI 数字分身单轮回答的不可变汇总结果，打包 AI 聊天气泡、推荐追问、会话编号与演示标志。
// 【注解】@immutable（由 `package:freezed_annotation` 导出的只读检查注解）：
//   强制本类所有字段为只读 `final`，确保传递给 `TwinChatCubit` 后不会被中途修改。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果快照。
  const TwinReplyTurn({
    required this.assistantEntry,
    required this.suggestedQuestions,
    required this.sessionId,
    required this.isDemoMode,
  });

  /// 已经转换完毕的左侧 AI 聊天气泡对象，可直接追加到消息列表末尾。
  final TwinChatEntry assistantEntry;

  /// 本轮结束后更新到输入框上方的推荐快捷提问列表。
  final List<String> suggestedQuestions;

  /// 用于串联下一轮上下文的会话编号，首次问答时由仓储层自动生成。
  final String? sessionId;

  /// 为 `true` 表示本次回答走了后端降级或本地离线简历回答；为 `false` 表示后端大模型正常返回。
  final bool isDemoMode;

  // 【注解】@override（Dart 内置注解）：覆写 `Object.==`，逐字段和逐元素比较两轮 AI 回答是否完全一致。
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

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(
    assistantEntry,
    Object.hashAll(suggestedQuestions),
    sessionId,
    isDemoMode,
  );

  // 【注解】@override（Dart 内置注解）：覆写 `Object.toString`，输出会话编号与降级状态便于测试排查。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, '
      'suggestedQuestions: ${suggestedQuestions.length}, '
      'sessionId: $sessionId, isDemoMode: $isDemoMode)';
}

// 【分区】AI 数字分身问答用例实现

/// 构造用户提问气泡并向数字分身仓储请求单轮回复的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：标记本类由代码生成器自动注册到 `get_it`，
//   并从容器自动注入已注册的 `TwinRepository` 单例，再由容器注入给 `TwinChatCubit`。
@injectable
class AskDigitalTwinUseCase {
  /// 通过构造器注入数字分身数据仓储，方便依赖容器统一组装和单元测试传入模拟对象。
  const AskDigitalTwinUseCase(this._twinRepository);

  /// AI 数字分身数据仓储，由 `get_it` 容器自动注入。
  final TwinRepository _twinRepository;

  /// 清理用户输入的原始问题并构造右侧用户聊天气泡；若去除首尾空白后为空则返回 `null`。
  ///
  /// 【作用与原理】允许在单元测试中显式传入固定时间 `now`，从而让生成的气泡编号 `u-<微秒时间戳>`
  /// 与时间戳字段完全可预测，避免测试结果随系统时钟波动。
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

  /// 调用数字分身仓储发起单轮问答，并把原始仓储响应转换成供状态层直接消费的 `TwinReplyTurn`。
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
      suggestedQuestions: List<String>.unmodifiable(
        replyResult.suggestedQuestions,
      ),
      sessionId: replyResult.sessionId,
      isDemoMode: replyResult.isDemoMode,
    );
  }
}
