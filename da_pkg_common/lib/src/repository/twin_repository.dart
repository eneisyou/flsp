// =============================================================================
// 【L1 文件定位】AI 数字分身对话数据仓储层（da_pkg_common/lib/src/repository/twin_repository.dart）
// -----------------------------------------------------------------------------
// - 职责：将面向面试官的 AI 数字分身问答通信、会话标识维护、后端工具调用溯源解析，以及
//   后端离线时的本地简历关键词智能应答策略统一沉淀到纯 Dart 仓储层，彻底避免后续 Bloc、
//   Cubit、Riverpod 三套前端应用重复拷贝同一份离线演示回复代码。
// - 核心数据契约：
//   1) `TwinChatEntry`：纯 Dart 不可变单条聊天气泡值对象，同时供三套前端状态管理层与共享
//      展示组件 `TwinChatSectionView` 消费，真正打通「Data -> State -> Shared UI」零转换链路；
//   2) `TwinReplyResult`：单轮发问的结构化返回结果，包含回复正文、会话 ID、推理提供方标识、
//      推荐追问列表、触发的后端工具名列表以及是否进入本地离线演示模式；
//   3) `TwinRepository`：提供 `ask(...)` 统一问答入口、`loadSuggestedQuestions()` 推荐问题加载，
//      以及 `buildWelcomeEntry()` 标准开场欢迎语工厂。
// - 上下游联动：
//   * 上游通信层：依赖注入的 `FlspApiClient`（调用 `sp_svc_twin` 微服务 8083）；
//   * 降级数据源：复用 `DemoResumeData.profile` 生成贴合个人履历的本地精准应答；
//   * 下游消费方：`fl_pkg_widget` 中的 `TwinChatSectionView`、`PortfolioShellView` 以及三套前端应用。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../data/demo_resume_data.dart';

/// 纯 Dart 不可变单条数字分身聊天消息值对象，用于在多套前端应用与共享 UI 视图间无损传递对话记录。
///
/// 相比先前仅定义在某个 Bloc 文件内部的消息模型，将其提升到公共核心包 `da_pkg_common` 后，
/// Bloc、Cubit、Riverpod 三套前端应用和 `fl_pkg_widget` 共享视图都可以直接读写同一类型，
/// 彻底消除了跨层模型转换胶水代码。
// 【注解】@immutable（来自 `package:meta`）：强制静态分析器确认全部字段均为只读 `final`，确保
// 消息对象一旦创建便不可被修改，从而完美配合 Flutter 列表差量重绘与状态管理值相等去重机制。
@immutable
final class TwinChatEntry {
  /// 构造不可变的单条聊天消息值对象，支持编译期常量构造并可选携带工具溯源列表与降级标志。
  const TwinChatEntry({
    required this.id,
    required this.isUser,
    required this.content,
    this.timestamp,
    this.provider,
    this.toolsUsed = const <String>[],
    this.isDegraded = false,
  });

  /// 当前对话气泡在会话流中的唯一标识符，通常用于区分用户消息与 AI 回复并辅助列表稳定复用。
  final String id;

  /// 标识消息发送者角色；为 `true` 时表示访客或面试官的提问，为 `false` 时表示数字分身的回复。
  final bool isUser;

  /// 消息正文内容，用户侧展示原始提问文字，分身侧展示后端大模型或离线快照生成的回答文本。
  final String content;

  /// 可选的消息生成时间戳，便于按时间排序、展示发送时刻或做会话审计追踪。
  final DateTime? timestamp;

  /// 可选的推理来源或提供方标识（例如 `'spring-ai-2.0'`、`'spring-ai-degraded'` 或 `'local-resume-snapshot'`）。
  final String? provider;

  /// 本轮回复在后端触发的 Spring AI 工具名称列表，共享气泡组件会据此在正文上方渲染青色溯源徽标。
  final List<String> toolsUsed;

  /// 标识本条回复是否经由断路器熔断或前端本地离线简历快照降级产出，默认值为 `false`。
  final bool isDegraded;

  // 【注解】@override（Dart 核心内置注解）：校验精准覆写 `Object.==`，综合比对全部标量字段与
  // 工具名称列表内容，确保状态机与单元测试能够按值判定两条消息是否完全一致。
  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! TwinChatEntry || runtimeType != other.runtimeType) {
      return false;
    }
    if (id != other.id ||
        isUser != other.isUser ||
        content != other.content ||
        timestamp != other.timestamp ||
        provider != other.provider ||
        isDegraded != other.isDegraded ||
        toolsUsed.length != other.toolsUsed.length) {
      return false;
    }
    for (var i = 0; i < toolsUsed.length; i++) {
      if (toolsUsed[i] != other.toolsUsed[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.hashCode`，把全部字段与工具列表元素哈希
  // 混合为确定性散列值，维持与 `operator ==` 的严格数学一致性。
  @override
  int get hashCode => Object.hash(
    id,
    isUser,
    content,
    timestamp,
    provider,
    Object.hashAll(toolsUsed),
    isDegraded,
  );

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.toString`，输出精简可读的诊断字符串，
  // 方便在日志与单元测试断言失败时快速核对消息角色、提供方与工具调用列表。
  @override
  String toString() =>
      'TwinChatEntry(id: $id, isUser: $isUser, provider: $provider, '
      'toolsUsed: $toolsUsed, isDegraded: $isDegraded)';
}

/// 单轮 AI 数字分身问答的结构化返回结果，集中承载回复正文、会话延续标识、提供方与推荐追问。
///
/// 通过将该结果对象作为 `TwinRepository.ask` 的唯一输出契约，任何前端状态管理方案都能在收到
/// 回复后立即拼装 `TwinChatEntry` 上屏，并同步更新会话 ID、推荐提问胶囊与离线降级标志。
// 【注解】@immutable（来自 `package:meta`）：声明回复结果对象全部字段不可变，杜绝下游意外改写。
@immutable
final class TwinReplyResult {
  /// 构造不可变的单轮问答回复结果，附带默认空的工具溯源列表以兼顾在线推理与离线演示双模式。
  const TwinReplyResult({
    required this.reply,
    required this.sessionId,
    required this.provider,
    required this.suggestedQuestions,
    required this.isDemoMode,
    this.toolsUsed = const <String>[],
  });

  /// 本轮数字分身生成的完整中文回答正文。
  final String reply;

  /// 当前多轮对话的会话标识符；若调用方未传入则会由仓储层自动生成并在后续轮次持续透传。
  final String sessionId;

  /// 标识本次回复的实际推理引擎或降级通道，用于界面调试标识或审计统计。
  final String provider;

  /// 供界面快捷提问胶囊渲染的推荐问题列表，帮助面试官一键继续追问架构与履历细节。
  final List<String> suggestedQuestions;

  /// 标识本次回复是否命中了后端熔断降级或前端离线本地快照演示模式。
  final bool isDemoMode;

  /// 本轮回答过程中触发的后端工具名或离线本地工具标识列表，用于气泡顶部的溯源徽标展示。
  final List<String> toolsUsed;

  /// 便捷转换工厂：直接把本轮问答结果包装为可供 `TwinChatSectionView` 渲染的不可变聊天消息实体。
  TwinChatEntry toAssistantEntry({String? id, DateTime? timestamp}) {
    final createdAt = timestamp ?? DateTime.now();
    return TwinChatEntry(
      id: id ?? 'a-${createdAt.microsecondsSinceEpoch}',
      isUser: false,
      content: reply,
      timestamp: createdAt,
      provider: provider,
      toolsUsed: toolsUsed,
      isDegraded: isDemoMode,
    );
  }

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.==`，逐字段及逐元素比较回复结果内容，
  // 保障纯 Dart 单元测试中的期望值比对结果完全确定。
  @override
  bool operator ==(Object other) {
    if (identical(this, other)) return true;
    if (other is! TwinReplyResult || runtimeType != other.runtimeType) {
      return false;
    }
    if (reply != other.reply ||
        sessionId != other.sessionId ||
        provider != other.provider ||
        isDemoMode != other.isDemoMode ||
        suggestedQuestions.length != other.suggestedQuestions.length ||
        toolsUsed.length != other.toolsUsed.length) {
      return false;
    }
    for (var i = 0; i < suggestedQuestions.length; i++) {
      if (suggestedQuestions[i] != other.suggestedQuestions[i]) return false;
    }
    for (var i = 0; i < toolsUsed.length; i++) {
      if (toolsUsed[i] != other.toolsUsed[i]) return false;
    }
    return true;
  }

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.hashCode`，结合全部标量与列表元素生成一致哈希。
  @override
  int get hashCode => Object.hash(
    reply,
    sessionId,
    provider,
    Object.hashAll(suggestedQuestions),
    isDemoMode,
    Object.hashAll(toolsUsed),
  );

  // 【注解】@override（Dart 核心内置注解）：覆写 `Object.toString`，输出提供方、会话 ID 与降级模式摘要。
  @override
  String toString() =>
      'TwinReplyResult(sessionId: $sessionId, provider: $provider, '
      'isDemoMode: $isDemoMode, toolsUsed: $toolsUsed)';
}

/// AI 数字分身数据仓储类，统一封装远程问答调用、推荐问题拉取与断网离线简历关键词应答引擎。
///
/// 相比原先直接把离线关键词路由硬编码在单个 `TwinChatBloc` 中，将该能力下沉到本仓储层后，
/// 无论是 Bloc、Cubit 还是 Riverpod 版本的前端应用都能享有完全一致的在线对话与离线演示体验。
class TwinRepository {
  /// 构造数字分身仓储实例，支持通过 `offlineThinkingDelay` 配置离线演示模式的自然思考停顿时长。
  const TwinRepository(
    this._apiClient, {
    this.offlineThinkingDelay = const Duration(milliseconds: 450),
  });

  /// 底层统一 REST 客户端，用于向后端 `sp_svc_twin` 微服务发起问答与推荐提问列表请求。
  final FlspApiClient _apiClient;

  /// 后端不可达进入本地演示回答时的模拟思考延迟；默认 450 毫秒以便完整展现左侧 3D 人物光环呼吸，
  /// 在自动化单元测试中可按需传入 `Duration.zero` 以实现毫秒级零等待验证。
  final Duration offlineThinkingDelay;

  /// 面向面试官的默认高频快捷提问文案，既作首屏初始胶囊，也作推荐问题接口不可达时的离线兜底。
  static const List<String> defaultSuggestedQuestions = <String>[
    '介绍一下 flsp 项目的核心架构亮点？',
    '你在 Java 25 和 Spring Boot 4 方面有哪些工程实践？',
    '如何向你发送面试邀约或查看源码？',
  ];

  /// 构造标准开场欢迎气泡常量，供全部前端应用初始化会话以及点击重置会话时直接复用。
  static const TwinChatEntry welcomeEntry = TwinChatEntry(
    id: 'welcome',
    isUser: false,
    content:
        '你好！我是 Eneisyou 的 AI 数字分身（由 Spring AI 2.0 + Resilience4j + @HttpExchange 驱动）。'
        '你可以点击下方快捷问题，或直接向我询问简历经历、项目架构细节与面试安排。',
    provider: 'spring-ai-2.0',
    toolsUsed: <String>['resumeBundleReady'],
  );

  /// 拉取推荐提问引导词列表；若后端服务暂不可达或返回空列表，则平滑回退到内置默认推荐问题集。
  Future<List<String>> loadSuggestedQuestions() async {
    try {
      final remote = await _apiClient.fetchTwinSuggestions();
      if (remote.isNotEmpty) {
        return List<String>.unmodifiable(remote);
      }
      return defaultSuggestedQuestions;
    } catch (_) {
      return defaultSuggestedQuestions;
    }
  }

  /// 向 AI 数字分身发起单轮提问，在线调用后端 Spring AI 推理，断网时自动切换到本地智能演示应答。
  ///
  /// 本方法会自动修剪输入首尾空白并保证始终返回一个非空的 `sessionId`，调用方无需自己处理网络异常，
  /// 拿到 `TwinReplyResult` 后即可直接追加回复气泡并更新会话状态。
  Future<TwinReplyResult> ask({
    required String message,
    String? sessionId,
  }) async {
    final trimmed = message.trim();
    final activeSessionId = (sessionId != null && sessionId.isNotEmpty)
        ? sessionId
        : 'twin-${DateTime.now().microsecondsSinceEpoch}';

    try {
      final response = await _apiClient.askDigitalTwin(question: trimmed);
      return TwinReplyResult(
        reply: response.answer,
        sessionId: activeSessionId,
        provider: response.degraded ? 'spring-ai-degraded' : 'spring-ai-2.0',
        suggestedQuestions: defaultSuggestedQuestions,
        isDemoMode: response.degraded,
        toolsUsed: List<String>.unmodifiable(response.toolsUsed),
      );
    } catch (_) {
      // 在 UI 演示场景下保留短暂的自然思考节奏，让左侧 3D 人物思考光环能够完整浮现后再回落。
      if (offlineThinkingDelay > Duration.zero) {
        await Future<void>.delayed(offlineThinkingDelay);
      }
      return _buildOfflineDemoReply(
        question: trimmed,
        sessionId: activeSessionId,
      );
    }
  }

  /// 离线降级关键词路由引擎：严格复刻原有四分支意图匹配策略，结合本地简历快照产出高信息密度回答。
  TwinReplyResult _buildOfflineDemoReply({
    required String question,
    required String sessionId,
  }) {
    final lower = question.toLowerCase();
    final String reply;
    final List<String> tools;

    // 分支 1：命中项目架构与 Monorepo 相关提问时，概括展示后端四微服务与前端 3D 滚轮交互全景。
    if (lower.contains('flsp') || lower.contains('架构') || lower.contains('项目')) {
      reply =
          'flsp 是一个平铺式双栈 Monorepo：后端基于 Java 25 + Spring Boot 4 拆分出 '
          'sp_svc_resume（JPA+MyBatis 对照）、sp_svc_visitor（虚拟线程+ScopedValue）、'
          'sp_svc_twin（Resilience4j+@RedisHash+Spring AI 2.0）与 sp_svc_admin（Thymeleaf SSR+Spring 7 @Retryable）'
          '四个微服务；前端基于 Pub Workspaces + Bloc/Cubit/Riverpod + Freezed + go_router 实现四阶段 3D 滚轮正倒放。';
      tools = const <String>['queryResumeBundle', 'listFeaturedProjects'];
    } else if (lower.contains('java') ||
        lower.contains('spring') ||
        lower.contains('技能')) {
      // 分支 2：命中 Java / Spring 技术栈提问时，提炼展示核心后端工程实践与云原生部署经验。
      reply =
          '在后端工程方面，Eneisyou 深度实践 Java 25 虚拟线程与 ScopedValue、Spring Boot 4 自定义 '
          '@AutoConfiguration Starter、JPA 与 MyBatis 独立双持久层、Spring Security 7、'
          '声明式 @HttpExchange、Liquibase YAML 迁移以及 GraalVM Native Serverless 毫秒冷启动部署。';
      tools = const <String>['querySkillsMatrix'];
    } else if (lower.contains('面试') ||
        lower.contains('联系') ||
        lower.contains('邀约') ||
        lower.contains('github')) {
      // 分支 3：命中面试邀约与源码联系提问时，引导前往访客留言墙并附带邮箱与开源仓库链接。
      reply =
          '欢迎直接切换到「03 访客留言与邀约」提交公司与岗位信息，或发送邮件至 '
          '${DemoResumeData.profile.email}。项目完整双栈源码托管在 '
          '${DemoResumeData.profile.githubUrl}，期待与你进一步技术交流！';
      tools = const <String>['queryContactProfile'];
    } else {
      // 分支 4：其他开放式问题统一依据本地个人名片快照给出清晰自我介绍并说明当前处于离线模式。
      reply =
          '${DemoResumeData.profile.fullName}（${DemoResumeData.profile.headline}）'
          '目前位于 ${DemoResumeData.profile.location}，${DemoResumeData.profile.bio} '
          '当前后端 sp_svc_twin 未连接，已由本地简历快照为你即时应答。';
      tools = const <String>['localResumeSnapshot'];
    }

    return TwinReplyResult(
      reply: reply,
      sessionId: sessionId,
      provider: 'local-resume-snapshot',
      suggestedQuestions: defaultSuggestedQuestions,
      isDemoMode: true,
      toolsUsed: tools,
    );
  }
}
