// =============================================================================
// 【文件定位】AI 数字分身对话方法驱动状态管理器（fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/twin/cubit/），管理多轮对话记录与思考动画开关。
// - 【作用与原理】
//   负责管理「04 AI 数字分身」专栏的聊天记录、推荐快捷问题、多轮会话编号 `sessionId` 以及
//   控制左侧 3D 人物光环呼吸的 `isThinking` 开关，对外只暴露 `askQuestion(...)` 和 `resetConversation()` 两个方法。
//   输入清理、气泡构造与问答结果转换全部交由 `AskDigitalTwinUseCase` 完成。
// - 【依赖来源】
//   * 构造器参数 `_askDigitalTwinUseCase`（类型 `AskDigitalTwinUseCase` 定义于
//     `lib/domain/usecases/ask_digital_twin_use_case.dart`）：
//     - 该类标有 `@injectable`，由 `lib/di/injection.config.dart` 自动从 `get_it` 取出
//       `TwinRepository` 单例构造后注入本类；
//   * 本类自身标有 `@injectable`，在 `lib/main.dart` 的 `MultiBlocProvider` 中通过 `getIt<TwinChatCubit>()` 创建。
// - 【调用链路】
//   * 上游调用方：`PortfolioShellPage`（聊天输入发送、点击快捷问题、重置对话）与
//     `ProjectDetailRouteOverlay`（点击“向 AI 追问该项目”按钮）；
//   * 下游依赖方：`AskDigitalTwinUseCase`；
//   * 界面订阅方：`PortfolioShellPage` 用 `BlocSelector` 单独监听 `isThinking` 驱动 3D 光环，
//     并用 `BlocBuilder` 渲染聊天消息列表与推荐提问胶囊。
// - 【数据流向】
//   用户输入问题 ──▶ `askQuestion(question)` ──▶ 检查 `state.isThinking` 防止上一轮未完时重入
//   ──▶ `AskDigitalTwinUseCase.buildUserEntry` 清理输入并生成用户气泡（纯空白直接返回）
//   ──▶ 第一阶段立刻发出新消息列表与 `isThinking = true`
//   ──▶ `AskDigitalTwinUseCase.fetchAssistantTurn` 请求回复并转换成 `TwinReplyTurn`
//   ──▶ 第二阶段追加 AI 回复气泡、更新 `sessionId` 与推荐问题并关闭 `isThinking = false`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart` 相比，本类同样通过
//   `AskDigitalTwinUseCase` 完成单轮问答，只是把派发 `TwinChatQuestionAsked` / `TwinChatResetRequested`
//   事件替换成了直接调用两个公开方法。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

import '../../../domain/usecases/ask_digital_twin_use_case.dart';

// 【规则级别】[框架强制] 严禁手动编辑下面这行引入的自动生成文件；增删状态字段后需运行 `dart run build_runner build`。
part 'twin_chat_cubit.freezed.dart';

// 【分区】AI 数字分身对话不可变状态定义

/// AI 数字分身多轮对话的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变实现类 `_TwinChatState`、
//   值相等判断和 `copyWith`，让 `BlocSelector` 能够只在 `isThinking` 真正翻转时才重绘 3D 舞台光环。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：默认空消息列表，
    //   实际启动 `TwinChatCubit` 时会使用下方带欢迎语的 `initialState` 常量。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：默认空推荐问题列表。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 贯穿多轮对话的会话编号，首轮提问由仓储生成后保存在状态里，后续轮次原样带回给后端。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识数字分身是否正在组织回答，
    //   同时充当防重复发问开关和左侧 3D 人物思考光环动画开关。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标识最近一轮回答是否走了后端降级或本地离线回复。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】AI 数字分身方法驱动状态管理器实现

/// AI 数字分身多轮对话的方法驱动状态管理器。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次从容器获取都新建实例的工厂对象，
//   生命周期交给根部 `MultiBlocProvider` 自动管理。
@injectable
class TwinChatCubit extends Cubit<TwinChatState> {
  /// 通过构造器注入问答业务用例，并以包含欢迎语和默认快捷问题的 `initialState` 启动。
  TwinChatCubit(this._askDigitalTwinUseCase) : super(initialState);

  /// 首次进入页面以及点击“重置对话”时复用的初始状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// 负责构造用户提问气泡并向仓储请求单轮 AI 回复的业务用例。
  final AskDigitalTwinUseCase _askDigitalTwinUseCase;

  /// 向 AI 数字分身发起单轮提问：先立刻展示用户气泡并打开思考态，等待回复后再追加 AI 气泡。
  ///
  /// 【避坑提醒】必须先检查 `state.isThinking` 再进入异步等待，防止用户在上一轮回答尚未返回时
  /// 连续点击推荐问题按钮导致多轮响应乱序追加到对话列表中。
  Future<void> askQuestion(String question) async {
    if (state.isThinking) return;

    final userEntry = _askDigitalTwinUseCase.buildUserEntry(question);
    if (userEntry == null) return;

    // 第一阶段：立刻把用户的提问消息放进列表并打开 `isThinking`，让页面和 3D 舞台光环即时给出反馈。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：调用问答用例拉取在线或离线回答，把回复气泡追加到末尾并关闭思考状态。
    final replyTurn = await _askDigitalTwinUseCase.fetchAssistantTurn(
      question: userEntry.content,
      sessionId: state.sessionId,
    );
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, replyTurn.assistantEntry],
        suggestedQuestions: replyTurn.suggestedQuestions,
        sessionId: replyTurn.sessionId,
        isThinking: false,
        usingDemoFallback: replyTurn.isDemoMode,
      ),
    );
  }

  /// 清空当前聊天历史与会话编号，恢复到仅包含欢迎气泡和默认快捷问题的初始状态。
  void resetConversation() {
    emit(initialState);
  }
}
