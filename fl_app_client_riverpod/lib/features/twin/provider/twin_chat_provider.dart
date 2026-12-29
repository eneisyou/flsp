// =============================================================================
// 【文件定位】AI 数字分身对话 Riverpod 状态控制器（fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（`features/twin/provider/`）。
// - 【作用与原理】
//   本文件通过 `@freezed` 定义不可变对话状态 `TwinChatState`，并通过 `@Riverpod(keepAlive: true)` 声明
//   `TwinChatNotifier`（代码生成器去掉 `Notifier` 后缀导出为 `twinChatProvider`），
//   统一管理 Stage 4「04 AI 数字分身」的多轮聊天气泡、后端多轮会话编号 `sessionId`、快捷推荐提问列表
//   以及联动左侧 3D 人物说话口型与脉冲光环的 `isThinking` 开关。
//   消息校验构造与后端问答请求统一委托给 `AskDigitalTwinUseCase`。
// - 【依赖来源与调用链路】
//   * 上游依赖：`fl_app_client_riverpod/lib/providers/data_providers.dart` 中的 `askDigitalTwinUseCaseProvider`；
//   * 初始常量：`da_pkg_common/lib/src/repository/twin_repository.dart` 中的 `TwinRepository.welcomeEntry` 与
//     `TwinRepository.defaultSuggestedQuestions`；
//   * 下游消费方：`fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`（渲染聊天流、监听 `isThinking` 驱动 3D 光环、
//     以及从项目详情页点击「问问 AI 分身」跨栏提问）与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   用户输入提问文本 ──▶ 思考中直接拦截；否则调用 `AskDigitalTwinUseCase.buildUserEntry` 清理空白并生成用户气泡
//   ──▶ 第一阶段更新 `state`：追加用户气泡并置 `isThinking = true`
//   ──▶ 调用 `AskDigitalTwinUseCase.fetchAssistantTurn` 获取 AI 回复与新 `sessionId`
//   ──▶ 第二阶段更新 `state`：追加 AI 气泡、刷新推荐问题并置 `isThinking = false`。
// - 【对比学习】
//   页面层用 `ref.watch(twinChatProvider.select((s) => s.isThinking))` 精细监听单个布尔字段，
//   功能对应 `flutter_bloc` 的 `BlocSelector`，写法扁平无需额外套一层 Builder 组件。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `TwinChatEntry` 与 `TwinRepository` 开场常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Freezed 3 注解库，提供 `@freezed` 与 `@Default(...)` 用于生成不可变状态快照。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 Riverpod 代码生成注解库，提供 `@Riverpod(keepAlive: true)`。
import 'package:riverpod_annotation/riverpod_annotation.dart';

// 引入全局依赖与业务用例 Provider（`askDigitalTwinUseCaseProvider`）。
import '../../../providers/data_providers.dart';

// 【规则级别】《框架强制》 引入 `freezed` 与 `riverpod_generator` 自动生成的代码文件，严禁手动修改。
part 'twin_chat_provider.freezed.dart';
part 'twin_chat_provider.g.dart';

// 【分区】一、AI 数字分身不可变对话状态模型

/// AI 数字分身多轮对话不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
// - 实际效果：在 `twin_chat_provider.freezed.dart` 自动生成不可变实现类 `_TwinChatState`、值相等 `==`/`hashCode` 与 `copyWith`，
//   保证 `twinChatProvider.select((s) => s.isThinking)` 可以准确判断单字段是否变化；
// - 等效写法：手写全部 `final` 字段、`==`、`hashCode`、支持置空的 `copyWith` 与 `toString`；
// - 选用理由：避免手写不可变样板代码出错，并与三端其他状态模型风格完全一致。
// 【规则级别】《框架强制》 Freezed 3 要求单构造器不可变类写作 `abstract class 类名 with _$类名`。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 创建一个带有安全默认值的数字分身对话状态快照。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：默认空列表（等效于手写默认常量 `[]`）；
    // 控制器初始化和重置时会使用下方 `TwinChatNotifier.initialState` 预装开场欢迎气泡。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：默认空推荐问题列表，等效于手写默认常量 `[]`。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 多轮对话持续携带的后端会话编号；首轮回答后由仓储返回，后续追问原样传回关联对话记忆。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：默认 `false`；
    // 为 `true` 时一方面拦截连点重复请求，另一方面通知左侧 3D 人物切换说话口型并点亮声波光环。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：默认 `false`，标记最近一轮回答是否走了降级或本地离线简历回答。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】二、AI 数字分身对话控制器

/// AI 数字分身多轮对话控制器，代码生成器自动导出为 `twinChatProvider`。
// 【注解】@Riverpod(keepAlive: true)（来自 `package:riverpod_annotation`）：
// - 实际效果：生成全局常驻的 `NotifierProvider`（`twinChatProvider`），访客在首页和项目详情页之间来回切换时完整保留多轮聊天记录；
// - 等效写法：等效于手写 `class TwinChatNotifier extends Notifier<TwinChatState>` + `NotifierProvider<TwinChatNotifier, TwinChatState>(TwinChatNotifier.new)`；
// - 选用理由：兼顾代码生成简洁性与跨路由会话保活。
@Riverpod(keepAlive: true)
class TwinChatNotifier extends _$TwinChatNotifier {
  /// 首次打开聊天栏与点击「重置」对话时共用的编译期初始状态常量，预装开场欢迎气泡和默认推荐问题。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  // 【注解】@override（Dart 内置常量注解）：覆写生成基类的 `build()`，返回预装欢迎气泡的初始状态；无等效替代注解。
  @override
  TwinChatState build() => initialState;

  /// 向 AI 数字分身发起一轮提问：先立刻上屏用户气泡并打开 `isThinking`，随后追加 AI 回复并关闭思考态。
  ///
  /// 【依赖来源】通过 `ref.read(askDigitalTwinUseCaseProvider)` 获取 `data_providers.dart` 缓存的 `AskDigitalTwinUseCase`。
  Future<void> askQuestion(
    // 访客在输入框键入、点击推荐胶囊或从项目详情页一键追问传入的原始提问字符串。
    String question,
  ) async {
    // 上一轮回答尚未返回时直接忽略新的提问请求，防止多轮消息并发乱序。
    if (state.isThinking) return;

    final askUseCase = ref.read(askDigitalTwinUseCaseProvider);
    final userEntry = askUseCase.buildUserEntry(question);
    // 纯空白输入被用例拦截返回 `null`，既不发请求也不向聊天区写入空消息。
    if (userEntry == null) return;

    // 第一阶段：立刻把用户提问气泡追加到聊天流，并置 `isThinking = true` 联动左侧 3D 人物说话光环。
    state = state.copyWith(
      messages: <TwinChatEntry>[...state.messages, userEntry],
      isThinking: true,
    );

    // 第二阶段：调用用例请求后端 Spring AI 或本地离线规则，返回后追加 AI 气泡、刷新推荐问题并关闭思考态。
    final replyTurn = await askUseCase.fetchAssistantTurn(
      question: userEntry.content,
      sessionId: state.sessionId,
    );
    // 异步等待结束后检查存活状态，防止容器已释放后再写 `state` 触发异常。
    if (!ref.mounted) return;
    state = state.copyWith(
      messages: <TwinChatEntry>[...state.messages, replyTurn.assistantEntry],
      suggestedQuestions: replyTurn.suggestedQuestions,
      sessionId: replyTurn.sessionId,
      isThinking: false,
      usingDemoFallback: replyTurn.isDemoMode,
    );
  }

  /// 清空当前聊天记录与 `sessionId`，恢复到仅含开场欢迎语和默认推荐问题的 `initialState`。
  void resetConversation() {
    state = initialState;
  }
}
