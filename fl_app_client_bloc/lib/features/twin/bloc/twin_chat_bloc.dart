// =============================================================================
// 【文件定位】AI 数字分身对话事件驱动状态机（fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/twin/bloc/`）。
// - 【作用与原理】
//   以纯事件驱动方式管理 Stage 4「04 AI 数字分身」的多轮会话消息列表、跨轮次保留的会话编号 `sessionId`、
//   推荐快捷提问列表以及联动左侧 3D 人物说话口型与光环的 `isThinking` 开关。
//   用户输入整理、右侧提问气泡构造与单轮问答调用全部委托给 `AskDigitalTwinUseCase`。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`AskDigitalTwinUseCase`（标注 `@injectable`，由 `fl_app_client_bloc/lib/di/injection.config.dart` 自动装配）；
//   * 初始常量：`da_pkg_common/lib/src/repository/twin_repository.dart` 的 `TwinRepository.welcomeEntry` 与 `defaultSuggestedQuestions`；
//   * 上游挂载与订阅：`fl_app_client_bloc/lib/main.dart` 与 `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`；
//   * 单测覆盖：`fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   用户提问 ──▶ 派发 `TwinChatEvent.questionAsked(question)` ──▶ 思考中或空白直接拦截
//   ──▶ 第一阶段立刻追加用户气泡并置 `isThinking = true`
//   ──▶ `AskDigitalTwinUseCase.fetchAssistantTurn` 获取回复 ──▶ 第二阶段追加 AI 气泡、刷新推荐问题并置 `isThinking = false`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `TwinChatEntry` 与 `TwinRepository` 默认欢迎常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Bloc 9 核心库，获取 `Bloc<Event, State>` 与 `Emitter`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 Freezed 3 注解库，获取 `@freezed` 与 `@Default(...)`。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入依赖注入注解库，使用 `@injectable` 将状态机注册为工厂依赖。
import 'package:injectable/injectable.dart';

// 引入 AI 数字分身提问业务用例。
import '../../../domain/usecases/ask_digital_twin_use_case.dart';

// 【规则级别】《框架强制》 引入 `freezed` 自动生成文件，严禁手工编辑 `twin_chat_bloc.freezed.dart`。
part 'twin_chat_bloc.freezed.dart';

// 【分区】一、输入事件密封联合类

/// AI 数字分身对话模块的输入事件密封联合类型，涵盖发起提问和重置会话两种用户动作。
// 【注解】@freezed（来自 `package:freezed_annotation`）：为两个事件子类自动生成不可变构造器与值相等比较；
// 配合 `sealed class` 在编译期强制穷尽检查，等效于手写 2 个 `Equatable` 事件子类。
@freezed
sealed class TwinChatEvent with _$TwinChatEvent {
  /// 用户在输入框提交问题、点选推荐问题胶囊或在项目详情页点击「问问 AI 分身」时派发。
  const factory TwinChatEvent.questionAsked(
    // 访客输入的原始提问字符串（由用例内部负责裁剪空白并过滤空提问）。
    String question,
  ) = TwinChatQuestionAsked;

  /// 用户点击聊天栏右上角「重置」按钮、清空历史记录并恢复开场欢迎语时派发。
  const factory TwinChatEvent.conversationReset() = TwinChatConversationReset;
}

// 【分区】二、不可变对话状态类

/// AI 数字分身多轮对话状态快照，集中保存消息列表、推荐提问、会话编号与思考标志。
// 【注解】@freezed（来自 `package:freezed_annotation`）：生成不可变实现类 `_TwinChatState`、`==`/`hashCode` 与 `copyWith(...)`，
// 让 `BlocSelector<TwinChatBloc, TwinChatState, bool>` 精准识别 `isThinking` 单字段变化。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：默认空列表（等效手写默认常量 `[]`）；
    // 状态机启动与重置时会用下方 `TwinChatBloc.initialState` 预装开场欢迎气泡。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：默认空推荐提问列表。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 多轮对话共用的后端会话编号；首轮回答后由仓储返回，后续追问原样回传关联上下文记忆。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记 AI 是否正在思考生成回复；
    // 既拦截连点并发提交，又联动左侧 3D 人物切换说话口型并点亮声波脉冲光环。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记最近一轮回复是否走了降级或本地离线通道。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】三、AI 数字分身事件驱动状态机

/// AI 数字分身多轮问答纯事件驱动状态机。
// 【注解】@injectable（来自 `package:injectable`）：注册为每次获取新建独立实例的工厂依赖（等效于 `@Injectable()`），
// 生命周期跟随根部 `MultiBlocProvider` 自动关闭释放。
@injectable
class TwinChatBloc extends Bloc<TwinChatEvent, TwinChatState> {
  /// 创建数字分身对话状态机，预装标准开场欢迎语和默认快捷提问，并注册两类事件处理器。
  TwinChatBloc(
    // AI 数字分身提问业务用例，生产环境由 `get_it` 自动注入，测试环境由调用方传入。
    this._askDigitalTwinUseCase,
  ) : super(initialState) {
    on<TwinChatQuestionAsked>(_onQuestionAsked);
    on<TwinChatConversationReset>(_onConversationReset);
  }

  /// 对话初始化与点击「重置」时复用的编译期标准初始状态常量。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// AI 数字分身提问用例，负责清理用户输入、生成用户气泡并发起单轮问答。
  final AskDigitalTwinUseCase _askDigitalTwinUseCase;

  /// 处理用户发问事件：先立即把用户气泡上屏并打开思考态，再等待用例返回回答并追加回复气泡。
  Future<void> _onQuestionAsked(
    // 提问事件实例，携带原始提问文本 `event.question`（来自 `PortfolioShellPage` 或 `ProjectDetailRouteOverlay`）。
    TwinChatQuestionAsked event,
    // Bloc 9 状态发射器。
    Emitter<TwinChatState> emit,
  ) async {
    // 上一轮回答尚未返回时直接忽略，避免同一时刻发出多条并发请求打乱气泡顺序。
    if (state.isThinking) return;

    final userEntry = _askDigitalTwinUseCase.buildUserEntry(event.question);
    // 纯空白输入被用例拦截返回 `null`，不追加空消息也不发请求。
    if (userEntry == null) return;

    // 第一阶段：立刻把用户的提问气泡加入列表并把 `isThinking` 置为 `true`，点亮左侧 3D 人物说话光环。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：调用提问用例请求后端或获取本地离线回复，收到结果后追加 AI 气泡、刷新推荐问题并关闭思考态。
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

  /// 处理会话重置事件：清空全部历史消息与 `sessionId` 并立刻恢复到只含欢迎语的 `initialState`。
  void _onConversationReset(
    // 会话重置事件实例（来自 `PortfolioShellPage` 转发的 `TwinChatSectionView.onResetConversation`）。
    TwinChatConversationReset event,
    // Bloc 9 状态发射器。
    Emitter<TwinChatState> emit,
  ) {
    emit(initialState);
  }
}
