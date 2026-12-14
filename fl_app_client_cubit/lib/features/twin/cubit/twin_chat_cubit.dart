// =============================================================================
// 【文件定位】AI 数字分身对话方法驱动状态管理器（fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 状态管理（lib/features/twin/cubit/），管理「04 AI 数字分身」
//   专栏的多轮聊天记录、推荐追问胶囊、多轮会话编号 `sessionId` 以及思考光环开关 `isThinking`。
// - 【作用与原理】
//   对外仅暴露 `askQuestion(...)` 与 `resetConversation()` 两个公开方法，把输入空白拦截、
//   用户气泡构造与单轮回复转换全部交给 `AskDigitalTwinUseCase` 处理：
//   1. 初始进入页面时以 `initialState` 常量启动（预置欢迎气泡与默认推荐快捷提问）；
//   2. 发起提问时先用 `state.isThinking` 拦住重入请求，再立即追加用户气泡并置 `isThinking = true`，
//      待后端（`sp_svc_twin_vt` / `sp_svc_twin_r4j`）或离线引擎返回后追加 AI 气泡并关闭思考态；
//   3. 重置对话时直接发回 `initialState`，清空聊天历史与 `sessionId`。
// - 【依赖来源】
//   * 构造器参数 `_askDigitalTwinUseCase`（定义于
//     `fl_app_client_cubit/lib/domain/usecases/ask_digital_twin_use_case.dart`）：
//     标有 `@injectable`，由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动从 `getIt`
//     解析 `TwinRepository` 单例构造并注入；
//   * 本类自身标有 `@injectable`，在 `fl_app_client_cubit/lib/main.dart` 的 `MultiBlocProvider` 中解析。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/pages/portfolio_shell_page.dart` 中的 `PortfolioShellPage`
//     （发送提问、点击推荐问题、重置对话）与 `ProjectDetailRouteOverlay`（点击“向 AI 追问该项目”）；
//   * 下游依赖方：`AskDigitalTwinUseCase`；
//   * 界面订阅方：`PortfolioShellPage` 用 `BlocSelector` 读取 `isThinking` 驱动 3D 光环，
//     并用 `BlocBuilder` 渲染完整对话列表与推荐追问按钮。
// - 【数据流向】
//   用户发送问题 ──▶ `askQuestion(question)` ──▶ `state.isThinking` 守卫 ──▶ `buildUserEntry` 清理输入
//   ──▶ 第一阶段：`emit(messages: [...旧消息, 用户气泡], isThinking: true)`
//   ──▶ `fetchAssistantTurn(question, sessionId)` 请求回复
//   ──▶ 第二阶段：`emit(messages: [...当前消息, AI 气泡], suggestedQuestions, sessionId, isThinking: false)`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart` 逻辑对称，
//   用 `askQuestion(...)` 与 `resetConversation()` 两个直接方法替代了 `TwinChatEvent` 密封事件类。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `TwinChatEntry` 与 `TwinRepository` 常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `flutter_bloc` 包，提供方法驱动状态基类 `Cubit<State>`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 `freezed_annotation` 包，提供 `@freezed` 与 `@Default` 不可变状态声明注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，提供 `@injectable` 注解把本 Cubit 注册到 `get_it` 容器。
import 'package:injectable/injectable.dart';

// 引入 AI 数字分身问答领域用例（`fl_app_client_cubit/lib/domain/usecases/ask_digital_twin_use_case.dart`）。
import '../../../domain/usecases/ask_digital_twin_use_case.dart';

// 【规则级别】《框架强制》引入由 `freezed` 生成的不可变状态文件；严禁手改，
// 调整下方 `TwinChatState` 字段后需在 `fl_app_client_cubit/` 执行 `dart run build_runner build`。
part 'twin_chat_cubit.freezed.dart';

// 【分区】AI 数字分身对话不可变状态定义

/// AI 数字分身多轮对话的不可变状态快照。
// 【注解】@freezed（来自 `package:freezed_annotation`）：
//   1. 实际效果：由 `freezed` 在 `twin_chat_cubit.freezed.dart` 中生成不可变实现类 `_TwinChatState`、
//      集合深比较 `==`/`hashCode`、`toString()` 与空安全 `copyWith(...)`；
//   2. 等效写法：手写不可变类并手动实现消息列表/推荐问题列表逐项比较及 `copyWith`；
//   3. 选择原因：保证每次 `emit` 都产出全新不可变对象，且支持在测试里直接 `expect(TwinChatCubit.initialState)` 按值相等断言。
@freezed
abstract class TwinChatState with _$TwinChatState {
  /// 构造数字分身对话状态快照；所有集合和开关字段均设有安全的默认值。
  const factory TwinChatState({
    // 【注解】@Default(<TwinChatEntry>[])（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认为空消息列表；
    //   2. 等效写法：普通构造器参数 `List<TwinChatEntry> messages = const []`；
    //   3. 选择原因：`freezed` 工厂构造器统一用 `@Default` 声明默认值；
    // 字段含义与来源：按时间顺序排列的全部用户与 AI 聊天气泡列表，初始加载采用下方 `initialState`。
    @Default(<TwinChatEntry>[]) List<TwinChatEntry> messages,
    // 【注解】@Default(<String>[])（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认为空推荐问题列表；
    //   2. 等效写法：普通构造器参数 `List<String> suggestedQuestions = const []`；
    //   3. 选择原因：`freezed` 工厂构造器默认空集合声明规范；
    // 字段含义与来源：展示在聊天输入框上方的推荐追问列表，首轮用默认问题，每轮回答后由服务端动态刷新。
    @Default(<String>[]) List<String> suggestedQuestions,
    // 贯穿多轮对话上下文记忆的会话编号；首次问答前为 `null`，首轮返回后缓存并于后续轮次带回后端。
    String? sessionId,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认为 `false`（空闲可提问）；
    //   2. 等效写法：普通构造器默认参数 `bool isThinking = false`；
    //   3. 选择原因：符合 `freezed` 工厂默认值语法；
    // 字段含义与来源：数字分身是否正在生成回答，同时用于防重复发问和驱动左侧 3D 舞台思考光环。
    @Default(false) bool isThinking,
    // 【注解】@Default(false)（来自 `package:freezed_annotation`）：
    //   1. 实际效果：未传参时默认为 `false`；
    //   2. 等效写法：普通构造器默认参数 `bool usingDemoFallback = false`；
    //   3. 选择原因：符合 `freezed` 工厂默认值语法；
    // 字段含义与来源：标识最近一轮回复是否来自后端降级策略或前端本地离线简历匹配引擎。
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

// 【分区】AI 数字分身方法驱动状态管理器实现

/// AI 数字分身多轮对话的方法驱动状态管理器，对外暴露 `askQuestion(...)` 与 `resetConversation()`。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：注册为工厂依赖，每次调用 `getIt<TwinChatCubit>()` 创建全新实例，并自动注入 `AskDigitalTwinUseCase`；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => TwinChatCubit(getIt()))`；
//   3. 选择原因：Cubit 状态流生命周期交由 `MultiBlocProvider` 托管（销毁时关闭），不能注册为全局单例。
@injectable
class TwinChatCubit extends Cubit<TwinChatState> {
  /// 通过构造器注入 AI 问答用例，并以预置欢迎气泡与默认快捷问题的 `initialState` 启动。
  TwinChatCubit(
    // AI 数字分身单轮问答业务用例；运行期由 `getIt` 自动注入，测试期由测试代码包装模拟仓储传入。
    this._askDigitalTwinUseCase,
  ) : super(initialState);

  /// 首次进入页面及点击「重置对话」时共用的编译期常量初始状态（`sessionId` 为 `null`、`isThinking` 为 `false`）。
  static const TwinChatState initialState = TwinChatState(
    messages: <TwinChatEntry>[TwinRepository.welcomeEntry],
    suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
  );

  /// 负责构造用户提问气泡并向数字分身仓储请求单轮 AI 回复的领域用例。
  final AskDigitalTwinUseCase _askDigitalTwinUseCase;

  /// 向 AI 数字分身发起单轮提问：先立刻展示用户提问气泡并开启思考态，收到回复后再追加 AI 气泡。
  ///
  /// 【避坑提醒】入口必须先判断 `if (state.isThinking) return;`，防止用户在上一轮大模型推理尚未返回时
  /// 连续点击推荐提问胶囊，造成多个异步请求并发返回并把对话气泡顺序打乱。
  Future<void> askQuestion(
    // 用户输入的原始提问文本或项目详情页拼接的追问语句，由 `PortfolioShellPage` 或 `ProjectDetailRouteOverlay` 传入。
    String question,
  ) async {
    // 重入保护：上一轮回答仍在进行中时直接忽略新的提问调用。
    if (state.isThinking) return;

    // 委托用例去除首尾空白并构造用户气泡；若为纯空白输入返回 `null` 直接结束。
    final userEntry = _askDigitalTwinUseCase.buildUserEntry(question);
    if (userEntry == null) return;

    // 第一阶段：立刻把用户气泡追加到消息列表末尾并把 `isThinking` 设为 `true`，界面和 3D 光环即时响应。
    emit(
      state.copyWith(
        messages: <TwinChatEntry>[...state.messages, userEntry],
        isThinking: true,
      ),
    );

    // 第二阶段：携带清洗后的提问文本和已有会话编号调用用例拉取在线或离线回复。
    final replyTurn = await _askDigitalTwinUseCase.fetchAssistantTurn(
      question: userEntry.content,
      sessionId: state.sessionId,
    );
    // 将 AI 回复气泡追加到当前消息列表末尾，更新推荐追问与会话编号，并关闭思考状态开关。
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

  /// 清空当前全部聊天记录与多轮会话编号，恢复到仅含欢迎语和默认快捷问题的 `initialState`。
  void resetConversation() {
    // 直接发出预置的常量初始状态，让下一轮提问重新开启全新会话。
    emit(initialState);
  }
}
