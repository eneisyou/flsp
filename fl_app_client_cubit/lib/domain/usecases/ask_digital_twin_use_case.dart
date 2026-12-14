// =============================================================================
// 【文件定位】AI 数字分身问答用例（fl_app_client_cubit/lib/domain/usecases/ask_digital_twin_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（lib/domain/usecases/），位于 `TwinChatCubit` 与
//   `TwinRepository` 之间，封装单轮 AI 问答的用户气泡构造与回复对象转换规则。
// - 【作用与原理】
//   为了在用户点击发送按钮的瞬间就能立即显示右侧用户提问气泡并开启左侧 3D 舞台的思考光环，
//   本用例将单轮对话拆为两个独立步骤：
//   1. `buildUserEntry(...)`：去掉用户原始输入首尾空白；若为空白直接返回 `null` 阻止发问，
//      否则按 `u-<微秒时间戳>` 生成唯一编号并构造右侧用户消息气泡 `TwinChatEntry`；
//   2. `fetchAssistantTurn(...)`：携带已清洗的问题文本与当前多轮 `sessionId` 调用
//      `TwinRepository.ask(...)`，再把仓储返回的 `TwinReplyResult` 组装为不可变的 `TwinReplyTurn`。
// - 【依赖来源】
//   * 构造器参数 `_twinRepository`（类型 `TwinRepository` 定义于
//     `da_pkg_common/lib/src/repository/twin_repository.dart`）：
//     - 运行期由 `fl_app_client_cubit/lib/di/injection.dart` 中的 `DataDependencyModule.twinRepository`
//       注册为 `@lazySingleton`，由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注入本类；
//     - 单元测试直接传入 `mocktail` 模拟仓储验证入参透传与返回值转换。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart` 中的
//     `TwinChatCubit.askQuestion(...)`；
//   * 下游依赖方：`da_pkg_common/lib/src/repository/twin_repository.dart` 中的 `TwinRepository.ask(...)`；
//   * 返回产物：`TwinChatEntry?`（用户提问气泡）与 `TwinReplyTurn`（本轮 AI 回复汇总）。
// - 【数据流向】
//   用户输入字符串 ──▶ `buildUserEntry` 去空白并构造用户气泡（纯空白返回 `null` 直接终止）
//   ──▶ `TwinChatCubit` 立刻发出 `isThinking: true` 并展示用户气泡
//   ──▶ `fetchAssistantTurn` 调用 `TwinRepository.ask`（后端 `sp_svc_twin_vt` / `sp_svc_twin_r4j` 或离线降级）
//   ──▶ 组装不可变 `TwinReplyTurn` ──▶ `TwinChatCubit` 追加 AI 回复气泡并关闭 `isThinking`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/ask_digital_twin_use_case.dart` 职责对称；
//   注意本版本的 `fetchAssistantTurn` 直接透传调用方提供的 `question`（在 `TwinChatCubit.askQuestion`
//   中传入的是已经由 `buildUserEntry` 清理过的 `userEntry.content`）。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `TwinRepository` 与 `TwinChatEntry`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `freezed_annotation` 包，仅复用其导出的 `@immutable` 只读类静态检查注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，使用 `@injectable` 注解把本用例注册进 `get_it` 编译期容器。
import 'package:injectable/injectable.dart';

// 【分区】单轮 AI 问答结果不可变对象

/// AI 数字分身单轮回答的不可变汇总结果，打包左侧 AI 气泡、新推荐追问、会话编号与演示标志。
// 【注解】@immutable（来自 `package:meta`，经由 `package:freezed_annotation` 导出）：
//   1. 实际效果：让静态分析器强制校验本类所有字段均为 `final` 只读，防止状态层中途修改结果字段；
//   2. 等效写法：直接导入 `package:meta/meta.dart` 使用 `@immutable`（两者完全等价）；
//   3. 选择原因：复用当前包已依赖的 `freezed_annotation` 导出，保持依赖列表精简。
@immutable
final class TwinReplyTurn {
  /// 创建一个不可变的单轮 AI 回复结果快照。
  const TwinReplyTurn({
    // 已转换完成的左侧 AI 聊天气泡对象，由 `TwinReplyResult.toAssistantEntry()` 生成。
    required this.assistantEntry,
    // 本轮回答结束后展示在输入框上方的不可修改推荐追问列表，来自 `TwinReplyResult.suggestedQuestions`。
    required this.suggestedQuestions,
    // 贯穿多轮对话上下文的会话编号，来自 `TwinReplyResult.sessionId`（首次问答时由后端或仓储生成）。
    required this.sessionId,
    // 本轮回复是否来自后端降级或本地离线演示快照，来自 `TwinReplyResult.isDemoMode`。
    required this.isDemoMode,
  });

  /// 已经转换完毕的左侧 AI 聊天气泡对象（含正文、时间戳与工具调用标签 `toolsUsed`），可直接追加到消息列表。
  final TwinChatEntry assistantEntry;

  /// 本轮结束后更新到输入框上方的不可修改推荐快捷提问列表。
  final List<String> suggestedQuestions;

  /// 用于串联下一轮多轮记忆上下文的会话编号，首次问答时由后端或仓储层自动生成。
  final String? sessionId;

  /// 为 `true` 表示本次回答走了后端降级或本地离线简历匹配；为 `false` 表示后端大模型正常返回。
  final bool isDemoMode;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.==`，逐字段及逐元素判断两轮 AI 回复是否完全一致；
  //   2. 等效写法：省略注解语法等效但会触发 `annotate_overrides` 告警；或改用 `@freezed` 生成；
  //   3. 选择原因：结果类字段固定且无需多态分支，手写精确相等判断更轻量且不额外生成文件。
  @override
  bool operator ==(
    // 待与当前 `TwinReplyTurn` 比较的目标对象，由 `==` 运算符或测试断言传入。
    Object other,
  ) {
    // 同一内存对象直接短路返回 `true`。
    if (identical(this, other)) return true;
    // 类型不符或运行期具体类型不同，直接返回 `false`。
    if (other is! TwinReplyTurn || runtimeType != other.runtimeType) {
      return false;
    }
    // 先比对气泡对象、会话编号、离线标志与推荐列表长度，任意不匹配即返回 `false`。
    if (assistantEntry != other.assistantEntry ||
        sessionId != other.sessionId ||
        isDemoMode != other.isDemoMode ||
        suggestedQuestions.length != other.suggestedQuestions.length) {
      return false;
    }
    // 逐项比对推荐问题文案及顺序，确保列表内容完全一致。
    for (var i = 0; i < suggestedQuestions.length; i++) {
      if (suggestedQuestions[i] != other.suggestedQuestions[i]) return false;
    }
    // 全部字段和列表元素均一致，判定相等。
    return true;
  }

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：与 `operator ==` 配套覆写 `Object.hashCode`，把列表元素一并纳入哈希计算；
  //   2. 等效写法：省略注解会触发分析告警；不覆写会破坏哈希集合一致性；
  //   3. 选择原因：使用 `Object.hash` 与 `Object.hashAll` 生成稳定的组合哈希码。
  @override
  int get hashCode => Object.hash(
    assistantEntry,
    Object.hashAll(suggestedQuestions),
    sessionId,
    isDemoMode,
  );

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.toString`，返回便于测试与日志排查的摘要文本；
  //   2. 等效写法：继承默认 `Object.toString()` 只会打印类名，不利于排查问题；
  //   3. 选择原因：在控制台或失败断言里一目了然地展示回复内容、推荐问题数、会话编号和降级标志。
  @override
  String toString() =>
      'TwinReplyTurn(assistantEntry: $assistantEntry, '
      'suggestedQuestions: ${suggestedQuestions.length}, '
      'sessionId: $sessionId, isDemoMode: $isDemoMode)';
}

// 【分区】AI 数字分身问答用例实现

/// 构造用户提问气泡并向数字分身仓储请求单轮 AI 回复的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：通知 `injectable_generator` 在 `fl_app_client_cubit/lib/di/injection.config.dart` 中
//      自动注册本用例并注入 `TwinRepository` 单例，随后自动注入到 `TwinChatCubit`；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => AskDigitalTwinUseCase(getIt()))`；
//   3. 选择原因：保持全应用五个领域用例统一的编译期自动装配风格。
@injectable
class AskDigitalTwinUseCase {
  /// 通过构造器注入数字分身数据仓储，方便 `get_it` 容器自动装配以及单元测试替换模拟对象。
  const AskDigitalTwinUseCase(
    // AI 数字分身数据仓储；运行期由 `getIt` 注入单例，测试期由测试代码传入模拟对象。
    this._twinRepository,
  );

  /// AI 数字分身数据仓储实例（定义于 `da_pkg_common/lib/src/repository/twin_repository.dart`）。
  final TwinRepository _twinRepository;

  /// 清理用户输入的原始问题并构造右侧用户聊天气泡；若去除首尾空白后为空则返回 `null`。
  ///
  /// 【作用与原理】提供可选参数 `now` 允许单元测试注入固定时间点，使生成的气泡唯一编号
  /// `u-<微秒时间戳>` 与 `timestamp` 字段完全确定，消除测试对系统时钟的依赖。
  TwinChatEntry? buildUserEntry(
    // 用户在输入框键入或点击推荐胶囊传入的原始提问字符串，来自 `TwinChatCubit.askQuestion(question)`。
    String rawQuestion, {
    // 可选的自定义当前时间点；生产调用省略以取 `DateTime.now()`，单元测试传入固定 `DateTime.utc(...)`。
    DateTime? now,
  }) {
    // 去掉用户输入前后的多余空格和换行。
    final trimmed = rawQuestion.trim();
    // 纯空白输入视为无效发问，返回 `null` 通知调用方直接忽略本次发送。
    if (trimmed.isEmpty) return null;

    // 确定本次提问气泡的时间戳：优先使用测试注入时间，否则获取当前系统时间。
    final timestamp = now ?? DateTime.now();
    // 组装右侧用户消息气泡（`isUser: true`），编号以 `u-` 前缀加微秒时间戳确保唯一。
    return TwinChatEntry(
      id: 'u-${timestamp.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: timestamp,
    );
  }

  /// 调用数字分身仓储发起单轮问答，并把原始 `TwinReplyResult` 转换成供状态层直接消费的 `TwinReplyTurn`。
  Future<TwinReplyTurn> fetchAssistantTurn({
    // 已确认非空的提问正文；由 `TwinChatCubit.askQuestion` 传入清洗后的 `userEntry.content`。
    required String question,
    // 当前多轮对话的会话编号（首轮为 `null`，由后端或仓储返回后保存于 `TwinChatState.sessionId`）。
    String? sessionId,
  }) async {
    // 向后端 `POST /api/v1/twin/chat` 发起问答请求；后端不可达时由 `TwinRepository` 自动返回本地离线回答。
    final replyResult = await _twinRepository.ask(
      message: question,
      sessionId: sessionId,
    );
    // 将仓储响应打包为不可变单轮结果，并把推荐问题列表封口为不可修改集合，防止外部篡改。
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
