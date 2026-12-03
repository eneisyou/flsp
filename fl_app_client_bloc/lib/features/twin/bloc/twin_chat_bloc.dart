// =============================================================================
// 【L1 文件定位】AI 数字分身对话事件驱动状态机（fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart）
// -----------------------------------------------------------------------------
// - 职责：在纯 Bloc 对照应用中管理 Stage 4「04 AI 数字分身」的多轮会话记录、会话 ID 延续、
//   推荐快捷提问胶囊以及控制左侧 3D 人物光环呼吸的 `isThinking` 思考状态位。
// - 架构减负亮点：
//   聊天气泡数据模型直接使用 `da_pkg_common` 提供的 `TwinChatEntry`，离线简历关键词回答策略也
//   已抽离至 `TwinRepository`，因此本文件不再重复定义消息实体和本地兜底问答逻辑。
// - 上下游联动：
//   * 上游依赖：通过构造函数注入 `TwinRepository`；
//   * 下游消费：`lib/pages/portfolio_shell_page.dart` 使用 `BlocSelector` 精准订阅 `isThinking`
//     联动左侧 3D 舞台，同时将消息列表与快捷问题透传给共享的 `PortfolioShellView`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 引入由 Freezed 编译器自动生成的对话事件联合类与状态类实现文件。
part 'twin_chat_bloc.freezed.dart';

/// AI 数字分身对话模块的输入事件联合类型，涵盖用户发起提问与重置会话两种核心交互。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：为两个不可变事件子类生成构造器与值相等比较，
/// 并配合 `sealed` 在编译期保证事件匹配完整无遗漏。
@freezed
sealed class TwinChatEvent with _$TwinChatEvent {
  /// 用户在输入框提交问题、点击快捷提问胶囊或在项目详情页点击一键追问时派发。
  const factory TwinChatEvent.questionAsked(String question) =
      TwinChatQuestionAsked;

  /// 用户点击 AI 专栏页眉重置按钮、希望清空对话历史并恢复开场欢迎语时派发。
  const factory TwinChatEvent.conversationReset() = TwinChatConversationReset;
}

/// AI 数字分身多轮对话状态快照，集中承载对话气泡流、推荐提问、会话编号与思考标志。
///
/// 【注解】`@freezed`（来自 `package:freezed_annotation`）：生成不可变状态类与安全 `copyWith`，
/// 使 `BlocSelector` 可以基于字段值相等精确判断 `isThinking` 是否发生变化。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】`@Default(<TwinChatEntry>[])`（来自 `package:freezed_annotation`）：默认空消息列表，
    // 在状态机初始化时会通过 `TwinChatBloc.initialState` 预装标准开场欢迎气泡。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】`@Default(<String>[])`（来自 `package:freezed_annotation`）：默认空推荐提问列表，
    // 初始状态与每轮回复后都会同步填入最新推荐追问引导词。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 跨轮次持续透传的会话标识，首次发问由仓储自动分配并在后续追问中沿用。
    String? sessionId,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识 AI 是否正在生成回答，
    // 既用于防止连点并发发问，也用于点亮左侧 3D 人物思考光环。
    @Default(false) bool isThinking,
    // 【注解】`@Default(false)`（来自 `package:freezed_annotation`）：标识最近一轮回复是否命中了降级演示通道。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

/// AI 数字分身多轮问答纯事件驱动状态机。
///
/// 【注解】`@injectable`（来自 `package:injectable`）：注册为每次获取新建独立实例的工厂依赖，
/// 生命周期跟随根部 `MultiBlocProvider` 自动释放。
@injectable
class TwinChatBloc extends Bloc<TwinChatEvent, TwinChatState> {
  /// 构造数字分身对话状态机，注入标准欢迎语与默认快捷提问，并注册各类事件对应的处理函数。
  TwinChatBloc(this._twinRepository) : super(initialState) {
    on<TwinChatQuestionAsked>(_onQuestionAsked);
    on<TwinChatConversationReset>(_onConversationReset);
  }

  /// 对话初始化与点击重置时复用的标准开场状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// 纯 Dart 数字分身数据仓储，封装远程 Spring AI 请求与断网离线简历关键词应答。
  final TwinRepository _twinRepository;

  /// 处理用户发问事件：先立即把用户气泡上屏并点亮思考态，再等待仓储返回结果并追加分身回复。
  Future<void> _onQuestionAsked(
    TwinChatQuestionAsked event,
    Emitter<TwinChatState> emit,
  ) async {
    final trimmed = event.question.trim();
    // 忽略纯空白输入，并在上一轮推理尚未完成时拦截重复提交。
    if (trimmed.isEmpty || state.isThinking) return;

    final now = DateTime.now();
    final userEntry = TwinChatEntry(
      id: 'u-${now.microsecondsSinceEpoch}',
      isUser: true,
      content: trimmed,
      timestamp: now,
    );

    // 第一阶段：立刻把用户的提问气泡加入列表并打开 `isThinking`，驱动 3D 人物光环开始呼吸。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：委托仓储层请求后端或执行本地离线应答，随后把回复气泡追加进会话并关闭思考态。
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

  /// 处理会话重置事件：清空历史气泡并立刻恢复到只包含开场欢迎语的初始状态。
  void _onConversationReset(
    TwinChatConversationReset event,
    Emitter<TwinChatState> emit,
  ) {
    emit(initialState);
  }
}
