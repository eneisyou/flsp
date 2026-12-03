// =============================================================================
// 【L1 文件定位】AI 数字分身对话方法驱动 Cubit（fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Cubit 对照应用中管理 Stage 4「04 AI 数字分身」多轮对话流、推荐追问胶囊、
//   会话编号以及控制左侧 3D 人物光环的 `isThinking` 思考标志，直接提供 `askQuestion(...)`
//   和 `resetConversation()` 两个清晰方法供界面调用。
// - 上下游联动：
//   * 上游依赖：通过构造函数注入 `da_pkg_common` 的 `TwinRepository`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 用 `BlocSelector` 精准订阅 `isThinking`
//     联动左侧 3D 舞台，并用 `BlocBuilder` 把消息流与快捷问题传给共享 `PortfolioShellView`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的不可变数字分身状态实现文件。
part 'twin_chat_cubit.freezed.dart';

/// AI 数字分身多轮对话的不可变状态快照。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：自动生成不可变状态类与安全 `copyWith`，
/// 使 `BlocSelector` 能够依靠值相等判断仅在 `isThinking` 翻转时触发 3D 舞台重绘。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】`@Default(<TwinChatEntry>[])`（来自 `package:freezed_annotation`）：默认空消息列表，
    // 构造 `TwinChatCubit` 时会自动加载包含标准欢迎气泡的 `initialState`。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】`@Default(<String>[])`（来自 `package:freezed_annotation`）：默认空推荐问题列表。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 贯穿多轮追问的会话标识符，由仓储在首次问答时生成并持续复用。
    String? sessionId,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识数字分身是否正在组织回答，
    // 同步充当防重复提交锁和左侧 3D 人物光环呼吸开关。
    @Default(false) bool isThinking,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识最近一轮回答是否走离线降级路径。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

/// AI 数字分身多轮对话方法驱动状态管理器。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为每次获取新建独立实例的工厂依赖，
/// 生命周期交由根部 `MultiBlocProvider` 自动管理。
@injectable
class TwinChatCubit extends Cubit<TwinChatState> {
  /// 构造数字分身对话 Cubit，以标准开场欢迎语和默认快捷问题作为初始状态。
  TwinChatCubit(this._twinRepository) : super(initialState);

  /// 首次挂载及重置会话时复用的标准初始状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// 纯 Dart 数字分身数据仓储，封装在线 Spring AI 调用和断网离线简历关键词应答。
  final TwinRepository _twinRepository;

  /// 向 AI 数字分身发起单轮提问：先立即上屏用户气泡并点亮思考态，再等待仓储回复并落盘到消息流。
  Future<void> askQuestion(String question) async {
    final trimmed = question.trim();
    // 忽略纯空白输入，并在上一轮推理尚未返回时拒绝重入发问。
    if (trimmed.isEmpty || state.isThinking) return;

    final now = DateTime.now();
    final userEntry = TwinChatEntry(
      id: 'u-${now.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: now,
    );

    // 第一阶段：立刻把用户的提问消息加入列表并打开 `isThinking`，让 3D 舞台光环立即响应。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：调用仓储层获取在线或离线回答，把回复气泡追加到末尾并关闭思考状态。
    final replyResult = await _twinRepository.ask(
      message: trimmed,
      sessionId: state.sessionId,
    );
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[
          ...state.messages,
          replyResult.toAssistantEntry(),
        ],
        suggestedQuestions: replyResult.suggestedQuestions,
        sessionId: replyResult.sessionId,
        isThinking: false,
        usingDemoFallback: replyResult.isDemoMode,
      ),
    );
  }

  /// 清空当前聊天历史与会话编号，一键恢复到仅含开场欢迎语的初始对话状态。
  void resetConversation() {
    emit(initialState);
  }
}
