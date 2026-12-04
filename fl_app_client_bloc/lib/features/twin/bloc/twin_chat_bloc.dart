// =============================================================================
// 【文件定位】AI 数字分身对话事件驱动状态机（fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/twin/bloc/）。
// - 【作用与原理】
//   管理 Stage 4「04 AI 数字分身」的多轮会话消息列表、跨轮次保留的会话编号 `sessionId`、
//   推荐快捷提问列表，以及联动左侧 3D 人物思考光环的 `isThinking` 布尔开关。
//   用户输入整理、右侧提问气泡构造与单轮问答请求全部交给 `AskDigitalTwinUseCase` 处理，
//   聊天气泡数据对象直接复用 `da_pkg_common` 中的 `TwinChatEntry`。
// - 【依赖来源】
//   * 构造器参数 `_askDigitalTwinUseCase`（类型定义于 `lib/domain/usecases/ask_digital_twin_use_case.dart`）：
//     标注了 `@injectable`，由 `lib/di/injection.config.dart` 自动从 `get_it` 取出 `TwinRepository`
//     单例后构造，再注入本类；
//   * 在测试或 `FlspApp` 覆写仓储时，由调用方直接构造 `AskDigitalTwinUseCase` 并传入本类。
// - 【调用链路】
//   * 上游调用方：`lib/main.dart` 的 `MultiBlocProvider` 创建本类；`lib/pages/portfolio_shell_page.dart`
//     通过 `BlocSelector` 单独监听 `isThinking` 驱动 3D 舞台光环，并通过 `BlocBuilder` 渲染聊天气泡；
//   * 下游依赖方：`AskDigitalTwinUseCase`（内部再调用 `TwinRepository.ask(...)`）。
// - 【数据流向】
//   用户发送问题或点击快捷提问 ──▶ 派发 `TwinChatEvent.questionAsked(question)`
//   ──▶ 若当前正在思考中直接忽略；否则调用 `AskDigitalTwinUseCase.buildUserEntry(...)`
//   ──▶ 若为空白输入直接忽略；否则立刻追加用户气泡并把 `isThinking` 设为 `true`
//   ──▶ 调用 `AskDigitalTwinUseCase.fetchAssistantTurn(...)` 等待回答
//   ──▶ 追加左侧 AI 气泡、更新 `sessionId` 与推荐提问，并把 `isThinking` 设回 `false`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/ask_digital_twin_use_case.dart';

// 【规则级别】[框架强制] 引入 Freezed 自动生成文件，绝不能手工编辑 `twin_chat_bloc.freezed.dart`。
part 'twin_chat_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// AI 数字分身对话模块的输入事件联合类型，涵盖发起提问和重置会话两种交互。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为两个事件子类生成不可变构造器与值相等比较，
//   并搭配 `sealed` 让编译器检查所有事件分支是否处理完整。
@freezed
sealed class TwinChatEvent with _$TwinChatEvent {
  /// 用户在输入框提交问题、点选快捷问题按钮或在项目详情页点击“向 AI 追问”时派发。
  const factory TwinChatEvent.questionAsked(String question) =
      TwinChatQuestionAsked;

  /// 用户点击聊天栏顶部重置按钮、希望清空历史记录并恢复欢迎语时派发。
  const factory TwinChatEvent.conversationReset() = TwinChatConversationReset;
}

// 【分区】二、不可变对话状态类

/// AI 数字分身多轮对话状态快照，集中保存消息列表、推荐提问、会话编号与思考标志。
// 【注解】@freezed（来自 `package:freezed_annotation`）：生成不可变状态类和 `copyWith(...)`，
//   让 `BlocSelector` 可以按字段值准确判断 `isThinking` 是否发生变化。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：默认空消息列表；
    //   状态机启动时会用 `TwinChatBloc.initialState` 预置开场欢迎消息。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：默认空推荐提问列表；
    //   初始状态和每轮回答后都会写入推荐提问引导词。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 多轮对话共用的会话编号；第一轮由仓储生成，后续提问持续原样回传给后端维持上下文。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识 AI 是否正在生成回答；
    //   既用来拦住重复连点提交，也用来点亮左侧 3D 人物的思考光环。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识最近一轮回复是否走了降级或本地离线通道。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】三、AI 数字分身事件驱动状态机

/// AI 数字分身多轮问答纯事件驱动状态机。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次获取新建独立实例的工厂依赖，
//   生命周期跟随根部 `MultiBlocProvider` 自动释放。
@injectable
class TwinChatBloc extends Bloc<TwinChatEvent, TwinChatState> {
  /// 创建数字分身对话状态机，预装标准开场欢迎语和默认快捷提问，并注册两类事件处理器。
  TwinChatBloc(this._askDigitalTwinUseCase) : super(initialState) {
    on<TwinChatQuestionAsked>(_onQuestionAsked);
    on<TwinChatConversationReset>(_onConversationReset);
  }

  /// 对话初始化与点击“重置会话”时复用的标准初始状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// AI 数字分身提问用例，负责清理用户输入、生成用户气泡并发起单轮问答。
  final AskDigitalTwinUseCase _askDigitalTwinUseCase;

  /// 处理用户发问事件：先立即把用户气泡显示到界面并打开思考态，再等待用例返回回答并追加回复气泡。
  Future<void> _onQuestionAsked(
    TwinChatQuestionAsked event,
    Emitter<TwinChatState> emit,
  ) async {
    // 上一轮回答还没回来时直接忽略，避免同一时间发出多条并发问答打乱气泡顺序。
    if (state.isThinking) return;

    final userEntry = _askDigitalTwinUseCase.buildUserEntry(event.question);
    // 如果输入去掉空格后是空字符串，直接忽略，不往列表加空气泡。
    if (userEntry == null) return;

    // 第一阶段：立刻把用户的提问气泡加入列表并把 `isThinking` 置为 `true`，点亮左侧 3D 人物思考光环。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：调用提问用例请求后端或获取本地离线回复，收到结果后追加 AI 气泡并关闭思考态。
    final turn = await _askDigitalTwinUseCase.fetchAssistantTurn(
      question: userEntry.content,
      sessionId: state.sessionId,
    );
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, turn.assistantEntry],
        suggestedQuestions: turn.suggestedQuestions,
        sessionId: turn.sessionId,
        isThinking: false,
        usingDemoFallback: turn.isDemoMode,
      ),
    );
  }

  /// 处理会话重置事件：清空全部历史消息并立刻恢复到只含欢迎语的 `initialState`。
  void _onConversationReset(
    TwinChatConversationReset event,
    Emitter<TwinChatState> emit,
  ) {
    emit(initialState);
  }
}
