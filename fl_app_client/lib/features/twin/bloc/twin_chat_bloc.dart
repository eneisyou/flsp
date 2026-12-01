// =============================================================================
// 【L1 文件定位】AI 数字分身对话状态机（fl_app_client/lib/features/twin/bloc/twin_chat_bloc.dart）
// -----------------------------------------------------------------------------
// - 职责：以事件驱动 `Bloc` 管理 Stage 4「04 AI 数字分身」多轮问答会话、防重入发问控制、
//   `@Tool` 调用溯源标签展示与离线本地简历快照降级应答。
// - 跨组件精准联动亮点：
//   `TwinChatState.isSpeaking` 暴露给 `PortfolioShellPage` 中的 `BlocSelector<TwinChatBloc, TwinChatState, bool>`，
//   仅当“正在思考回复”布尔位翻转时才通知左侧 28% 的 3D `AvatarStage` 亮起青橙呼吸光晕——
//   日常聊天气泡列表增长绝不会触发左侧 3D 舞台无谓重绘！
// - 上下游引用：
//   * 上游装配：由 `@injectable` 注册进 `lib/di/injection.dart`，在 `lib/main.dart` 的 `MultiBlocProvider` 挂载；
//   * 下游消费：`TwinChatColumnView`（`BlocBuilder` 渲染对话气泡与思考指示器）、
//     `PortfolioShellPage`（`BlocSelector` 订阅 `isSpeaking` 驱动 3D 语态微动）；
//   * 对应后端服务：调用 `FlspApiClient.askDigitalTwin()` -> `sp_svc_twin`（8083，
//     `POST /api/v1/twin/chat`，Spring AI 2.0 `@Tool` + Resilience4j 熔断降级 + `@RedisHash` 缓存）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【L4 代码生成边界】`twin_chat_bloc.freezed.dart` 自动生成消息实体、事件联合类与状态类的不可变实现。
part 'twin_chat_bloc.freezed.dart';

/// 单条数字分身对话消息不可变模型（区分访客提问与 AI 回复，并携带 `@Tool` 溯源信息）。
///
/// 【注解】`@freezed`：触发 Freezed 3 代码生成（对标 Java `record` / Lombok `@Value + @Builder`），
/// 自动生成不可变构造、`copyWith` 与深度值相等，使 `ListView` 差量更新与状态比对保持纯函数语义。[规范]
@freezed
abstract class TwinChatMessage with _$TwinChatMessage {
  const factory TwinChatMessage({
    required String id,
    required bool isUser,
    required String text,
    // 【注解】`@Default(<String>[])`：Freezed 编译期默认值注解（对标 Java `@Builder.Default`），
    // 默认空列表；后端 Spring AI 2.0 触发 `@Tool` 或降级工具时填充工具名，在气泡顶部渲染科技青徽标。
    @Default(<String>[]) List<String> toolsUsed,
    // 【注解】`@Default(false)`：标记该条回复是否来自熔断/离线本地降级兜底路径，默认正常实时生成
    @Default(false) bool degraded,
  }) = _TwinChatMessage;
}

/// 数字分身对话事件联合类型（支持发问与重置会话两类动作）。
///
/// 【注解】`@freezed`：为密封事件族生成不可变事件子类与值相等，配合 Dart 3 `sealed` 保障编译期分支穷尽性。
@freezed
sealed class TwinChatEvent with _$TwinChatEvent {
  /// 用户点击快捷提问胶囊或输入框回车提交问题时派发。
  const factory TwinChatEvent.questionAsked(String question) =
      TwinChatQuestionAsked;

  /// 清空当前聊天记录并恢复欢迎语时派发。
  const factory TwinChatEvent.conversationReset() = TwinChatConversationReset;
}

/// 数字分身整体对话状态快照。
///
/// 【注解】`@freezed`：生成不可变状态类与 `copyWith`，使 `BlocSelector` 能基于值相等精准判断是否仅更新 3D 舞台。
@freezed
abstract class TwinChatState with _$TwinChatState {
  const factory TwinChatState({
    // 【注解】`@Default(<TwinChatMessage>[])`：默认消息列表为空，构造 `TwinChatBloc` 时注入欢迎语作为首条气泡
    @Default(<TwinChatMessage>[]) List<TwinChatMessage> messages,
    // 【注解】`@Default(false)`：标记 AI 是否处于思考/请求中；同时作为发问防重入锁与 3D 舞台光环开关
    @Default(false) bool isSpeaking,
    // 【注解】`@Default(false)`：标记最近一轮对话是否命中了后端熔断降级或前端离线本地快照
    @Default(false) bool usingDemoFallback,
  }) = _TwinChatState;
}

/// AI 数字分身事件驱动 `Bloc`。
///
/// 【注解】`@injectable`：注册为原型作用域依赖（对标 Spring `@Scope("prototype")`），
/// 由 `MultiBlocProvider` 托管生命周期，避免单例 `Bloc` 被关闭后不可复用。[强制]
@injectable
class TwinChatBloc extends Bloc<TwinChatEvent, TwinChatState> {
  TwinChatBloc(this._apiClient)
    : super(const TwinChatState(messages: <TwinChatMessage>[_welcomeMessage])) {
    // 注册事件处理器：逐一映射用户发问与会话重置逻辑
    on<TwinChatQuestionAsked>(_onQuestionAsked);
    on<TwinChatConversationReset>(_onConversationReset);
  }

  /// 面向面试官的高频快捷提问胶囊文案，直接渲染于 `TwinChatColumnView` 顶部。
  static const List<String> presetQuestions = <String>[
    '介绍一下 flsp 项目的核心架构亮点？',
    '你在 Java 25 和 Spring Boot 4 方面有哪些工程实践？',
    '如何向你发送面试邀约或查看源码？',
  ];

  static const TwinChatMessage _welcomeMessage = TwinChatMessage(
    id: 'welcome',
    isUser: false,
    text:
        '你好！我是 Eneisyou 的 AI 数字分身（由 Spring AI 2.0 + Resilience4j + @HttpExchange 驱动）。'
        '你可以点击下方快捷问题，或直接向我询问简历经历、项目架构细节与面试安排。',
    toolsUsed: <String>['resumeBundleReady'],
  );

  final FlspApiClient _apiClient;

  /// 处理用户发问事件：先立即上屏用户气泡并置 `isSpeaking = true`，再请求后端或平滑降级。
  Future<void> _onQuestionAsked(
    TwinChatQuestionAsked event,
    Emitter<TwinChatState> emit,
  ) async {
    final trimmed = event.question.trim();
    // 防止空白提问或在上一轮 AI 尚未回答完时并发重入
    if (trimmed.isEmpty || state.isSpeaking) return;

    final userMsg = TwinChatMessage(
      id: 'u-${DateTime.now().microsecondsSinceEpoch}',
      isUser: true,
      text: trimmed,
    );

    // 1. 立即追加用户气泡并置 `isSpeaking = true`（同步经由 BlocSelector 点亮左侧 3D 人物思考光环）
    emit(
      state.copyWith(
        messages: <TwinChatMessage>[...state.messages, userMsg],
        isSpeaking: true,
      ),
    );

    try {
      final response = await _apiClient.askDigitalTwin(question: trimmed);
      final aiMsg = TwinChatMessage(
        id: 'a-${DateTime.now().microsecondsSinceEpoch}',
        isUser: false,
        text: response.answer,
        toolsUsed: response.toolsUsed,
        degraded: response.degraded,
      );
      emit(
        state.copyWith(
          messages: <TwinChatMessage>[...state.messages, aiMsg],
          isSpeaking: false,
          usingDemoFallback: response.degraded,
        ),
      );
    } catch (_) {
      // 后端离线时保留短暂自然思考节奏，让 3D 人物语态光晕完整呈现后再回退本地简历快照回答
      await Future<void>.delayed(const Duration(milliseconds: 450));
      final fallback = _buildOfflineFallbackAnswer(trimmed);
      emit(
        state.copyWith(
          messages: <TwinChatMessage>[...state.messages, fallback],
          isSpeaking: false,
          usingDemoFallback: true,
        ),
      );
    }
  }

  /// 处理会话重置事件：恢复到仅含初始欢迎语的干净状态。
  void _onConversationReset(
    TwinChatConversationReset event,
    Emitter<TwinChatState> emit,
  ) {
    emit(const TwinChatState(messages: <TwinChatMessage>[_welcomeMessage]));
  }

  /// 离线降级关键词路由：按“架构/项目”、“Java/Spring 技能”、“面试/联系”三类意图返回本地精准简历应答。
  TwinChatMessage _buildOfflineFallbackAnswer(String question) {
    final lower = question.toLowerCase();
    final String answer;
    final List<String> tools;

    if (lower.contains('flsp') || lower.contains('架构') || lower.contains('项目')) {
      answer =
          'flsp 是一个平铺式双栈 Monorepo：后端基于 Java 25 + Spring Boot 4 拆分出 '
          'sp_svc_resume（JPA+MyBatis 对照）、sp_svc_visitor（虚拟线程+ScopedValue）、'
          'sp_svc_twin（Resilience4j+@RedisHash+Spring AI 2.0）与 sp_svc_admin（Thymeleaf SSR+Spring 7 @Retryable）'
          '四个微服务；前端基于 Pub Workspaces + Bloc/Cubit + Freezed + go_router 实现四阶段 3D 滚轮正倒放。';
      tools = const <String>['queryResumeBundle', 'listFeaturedProjects'];
    } else if (lower.contains('java') ||
        lower.contains('spring') ||
        lower.contains('技能')) {
      answer =
          '在后端工程方面，Eneisyou 深度实践 Java 25 虚拟线程与 ScopedValue、Spring Boot 4 自定义 '
          '@AutoConfiguration Starter、JPA 与 MyBatis 独立双持久层、Spring Security 7、'
          '声明式 @HttpExchange、Liquibase YAML 迁移以及 GraalVM Native Serverless 毫秒冷启动部署。';
      tools = const <String>['querySkillsMatrix'];
    } else if (lower.contains('面试') ||
        lower.contains('联系') ||
        lower.contains('邀约') ||
        lower.contains('github')) {
      answer =
          '欢迎直接切换到「03 访客留言与邀约」提交公司与岗位信息，或发送邮件至 '
          '${DemoResumeData.profile.email}。项目完整双栈源码托管在 '
          '${DemoResumeData.profile.githubUrl}，期待与你进一步技术交流！';
      tools = const <String>['queryContactProfile'];
    } else {
      answer =
          '${DemoResumeData.profile.fullName}（${DemoResumeData.profile.headline}）'
          '目前位于 ${DemoResumeData.profile.location}，${DemoResumeData.profile.bio} '
          '当前后端 sp_svc_twin 未连接，已由本地简历快照为你即时应答。';
      tools = const <String>['localResumeSnapshot'];
    }

    return TwinChatMessage(
      id: 'a-${DateTime.now().microsecondsSinceEpoch}',
      isUser: false,
      text: answer,
      toolsUsed: tools,
      degraded: true,
    );
  }
}
