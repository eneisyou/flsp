// =============================================================================
// 【L1 文件定位】AI 数字分身对话 Riverpod 控制器（fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Riverpod 对照应用中通过 `@Riverpod(keepAlive: true)` 声明 `TwinChatNotifier`
//   （自动生成 `twinChatProvider`），管理 Stage 4「04 AI 数字分身」的多轮会话记录、会话标识、
//   快捷提问胶囊以及用来联动左侧 3D 人物思考光环的 `isThinking` 状态位。
// - 精准订阅亮点：
//   页面层可以直接使用 `ref.watch(twinChatProvider.select((s) => s.isThinking))`，等价于
//   `flutter_bloc` 的 `BlocSelector`，用一行表达式实现单字段精准订阅。
// - 上下游联动：
//   * 上游依赖：通过 `ref.read(twinRepositoryProvider)` 消费原生 DI 提供的 `TwinRepository`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 与 `test/riverpod_suite_test.dart`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../providers/data_providers.dart';

// 引入由 Freezed 自动生成的不可变数字分身对话状态实现文件。
part 'twin_chat_provider.freezed.dart';
// 引入由 Riverpod 代码生成器自动生成的 `twinChatProvider` 与 `_$TwinChatNotifier` 基类。
part 'twin_chat_provider.g.dart';

/// AI 数字分身多轮对话不可变状态快照。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：生成不可变状态类与安全 `copyWith`，
/// 使 `twinChatProvider.select((s) => s.isThinking)` 能够基于值相等精准判断是否需要触发重建。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】`@Default(<TwinChatEntry>[])`（来自 `package:freezed_annotation`）：默认空消息列表，
    // 控制器初始化时会通过 `TwinChatNotifier.initialState` 注入标准欢迎气泡。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】`@Default(<String>[])`（来自 `package:freezed_annotation`）：默认空推荐提问引导词列表。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 跨轮次透传的会话标识，首次问答由仓储生成并在后续追问中持续复用。
    String? sessionId,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识数字分身是否正在组织回复，
    // 兼作防连点重入锁和左侧 3D 人物光环的驱动开关。
    @Default(false) bool isThinking,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识最近一轮回答是否走离线降级路径。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

/// AI 数字分身多轮对话控制器（由生成器按规则去除 `Notifier` 后缀产出 `twinChatProvider`）。
///
/// 【注解】`@Riverpod(keepAlive: true)`（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
/// 防止切换项目详情页或短暂离开视野时丢失已经进行的面试问答历史。
@Riverpod(keepAlive: true)
class TwinChatNotifier extends _$TwinChatNotifier {
  /// 对话初始化与点击重置时共用的标准初始状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写生成基类的 `build()` 方法，返回预装欢迎语的初始状态。
  @override
  TwinChatState build() => initialState;

  /// 向 AI 数字分身发起单轮提问：立即上屏用户气泡并置 `isThinking = true`，随后追加仓储返回的回答。
  Future<void> askQuestion(String question) async {
    final trimmed = question.trim();
    // 过滤纯空白提问，并在上一轮推理尚未返回前阻断并发重入。
    if (trimmed.isEmpty || state.isThinking) return;

    final now = DateTime.now();
    final userEntry = TwinChatEntry(
      id: 'u-${now.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: now,
    );

    // 第一阶段：立刻把用户的提问消息加入气泡流并打开 `isThinking`，点亮左侧 3D 人物呼吸光环。
    state = state.copyWith(
      messages: <TwinChatEntry>[...state.messages, userEntry],
      isThinking: true,
    );

    // 第二阶段：委托仓储调用后端 Spring AI 或离线本地简历快照，返回后追加回复并关闭思考态。
    final replyResult = await ref
        .read(twinRepositoryProvider)
        .ask(message: trimmed, sessionId: state.sessionId);
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: <TwinChatEntry>[
        ...state.messages,
        replyResult.toAssistantEntry(),
      ],
      suggestedQuestions: replyResult.suggestedQuestions,
      sessionId: replyResult.sessionId,
      isThinking: false,
      usingDemoFallback: replyResult.isDemoMode,
    );
  }

  /// 清空当前会话历史并恢复到仅含开场欢迎语与默认推荐问题的初始状态。
  void resetConversation() {
    state = initialState;
  }
}
