// =============================================================================
// 【文件定位】AI 数字分身对话 Riverpod 状态控制器（fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（features/twin/provider/）。
// - 【作用与原理】
//   通过 `@Riverpod(keepAlive: true)` 声明 `TwinChatNotifier`（代码生成器去掉 `Notifier` 后缀导出为 `twinChatProvider`），
//   管理 Stage 4「04 AI 数字分身」的多轮聊天消息、会话编号、推荐快捷提问以及用来联动左侧 3D 人物思考光环的
//   `isThinking` 布尔开关。消息构造与问答请求统一委托给 `AskDigitalTwinUseCase`。
// - 【依赖来源】
//   * `askDigitalTwinUseCaseProvider`：定义于 `lib/providers/data_providers.dart` 的 `@Riverpod(keepAlive: true)`
//     函数 `askDigitalTwinUseCase(Ref ref)`，内部通过 `ref.watch(twinRepositoryProvider)` 拿到常驻缓存的
//     `TwinRepository` 并注入 `AskDigitalTwinUseCase`。
// - 【调用链路】
//   * 上游调用方：`lib/pages/portfolio_shell_page.dart`（用户在聊天面板提问、重置对话，或在项目详情页点击一键追问）；
//   * 下游依赖方：`AskDigitalTwinUseCase` ──▶ `TwinRepository.ask(...)`；
//   * 结果去向：页面通过 `ref.watch(twinChatProvider)` 渲染聊天气泡，并用
//     `ref.watch(twinChatProvider.select((s) => s.isThinking))` 仅监听思考状态驱动左侧 3D 光环。
// - 【数据流向】
//   用户发送提问文本
//   ──▶ 若上一轮仍在思考中则直接忽略，否则由 `AskDigitalTwinUseCase.buildUserEntry` 清理空白并生成用户气泡
//   ──▶ 第一阶段更新 `state`：追加用户气泡并置 `isThinking = true`
//   ──▶ 调用 `AskDigitalTwinUseCase.fetchAssistantTurn` 获取 AI 回复与更新后的 `sessionId`
//   ──▶ 第二阶段更新 `state`：追加 AI 气泡、刷新推荐提问并置 `isThinking = false`。
// - 【对比学习】
//   页面层用 `ref.watch(twinChatProvider.select((s) => s.isThinking))` 只订阅单个布尔字段，
//   效果等同于 `flutter_bloc` 的 `BlocSelector`，写法更扁平，不需要额外嵌套一层 Builder 组件。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:riverpod_annotation/riverpod_annotation.dart';

import '../../../providers/data_providers.dart';

// 【规则级别】[框架强制] 引入 Freezed 生成的不可变状态实现文件与 Riverpod 生成的 Provider 文件，严禁手改。
part 'twin_chat_provider.freezed.dart';
part 'twin_chat_provider.g.dart';

// 【分区】一、AI 数字分身不可变对话状态模型

/// AI 数字分身多轮对话不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：自动生成不可变实现类 `_TwinChatState`、
//   值相等判断和 `copyWith`，让 `twinChatProvider.select((s) => s.isThinking)` 准确识别单字段变化。
// 【规则级别】[框架强制] Freezed 3 规定单个构造器的不可变类需写作 `abstract class 类名 with _$类名`。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 创建一个带有安全默认值的数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：默认空消息列表，
    //   控制器初始化和重置时会改用 `TwinChatNotifier.initialState` 预装开场欢迎气泡。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：展示在输入框上方的推荐提问列表。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 多轮对话持续携带的会话编号；首轮回答后由仓储返回，后续追问原样传回给后端关联上下文。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记数字分身是否正在生成回复，
    //   同时防止用户连点重复发请求，并通知左侧 3D 人物点亮思考光环。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：标记最近一轮回复是否走了降级或本地离线简历回答。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】二、AI 数字分身对话控制器

/// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：设为常驻状态控制器，
//   保证访客点进项目详情页再返回主画布后，之前聊过的面试问答历史依然完整保留。
@Riverpod(keepAlive: true)
class TwinChatNotifier extends _$TwinChatNotifier {
  /// 首次打开聊天栏与点击“重置对话”时共用的初始状态常量，预装开场欢迎语和默认推荐问题。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  // 【注解】@override（Dart 内置注解）：覆写生成基类的 `build()`，返回预装欢迎气泡的初始状态。
  @override
  TwinChatState build() => initialState;

  /// 向 AI 数字分身发起一轮提问：先立刻上屏用户气泡并打开 `isThinking`，随后追加 AI 回复并关闭思考态。
  ///
  /// 【依赖来源】通过 `ref.read(askDigitalTwinUseCaseProvider)` 获取 `data_providers.dart` 缓存的
  /// `AskDigitalTwinUseCase`（内部依赖 `twinRepositoryProvider`）。
  Future<void> askQuestion(String question) async {
    // 如果上一轮提问还在等待回答，先拦截重复点击，防止多轮消息顺序错乱。
    if (state.isThinking) return;

    final askUseCase = ref.read(askDigitalTwinUseCaseProvider);
    final userEntry = askUseCase.buildUserEntry(question);
    // 纯空白提问不发送请求，也不在聊天区添加空消息。
    if (userEntry == null) return;

    // 第一阶段：立刻把用户的提问气泡加进聊天流，并把 `isThinking` 设为 `true` 点亮左侧 3D 人物呼吸光环。
    state = state.copyWith(
      messages: <TwinChatEntry>[...state.messages, userEntry],
      isThinking: true,
    );

    // 第二阶段：调用业务用例请求后端 Spring AI 或本地离线关键词规则，返回后追加 AI 气泡并关闭思考态。
    final replyTurn = await askUseCase.fetchAssistantTurn(
      question: userEntry.content,
      sessionId: state.sessionId,
    );
    // 异步等待结束后检查存活状态，防止容器已销毁时写入 `state` 报错。
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: <TwinChatEntry>[...state.messages, replyTurn.assistantEntry],
      suggestedQuestions: replyTurn.suggestedQuestions,
      sessionId: replyTurn.sessionId,
      isThinking: false,
      usingDemoFallback: replyTurn.isDemoMode,
    );
  }

  /// 清空当前聊天记录与会话编号，恢复到仅含开场欢迎语和默认推荐问题的初始状态。
  void resetConversation() {
    state = initialState;
  }
}
