// =============================================================================
// 【文件定位】AI 数字分身对话数据仓储（da_pkg_common/lib/src/repository/twin_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   集中管理 AI 数字分身问答通信、多轮会话编号维护、推荐提问拉取，以及后端离线时的本地简历关键词应答逻辑，
//   让 Bloc / Cubit / Riverpod 三套客户端共用同一份对话模型与离线规则，避免三边重复实现。
// - 【多对多关联文件】
//   * 依赖注入创建方（均传入全局唯一 FlspApiClient 单例）：
//     - fl_app_client_bloc/lib/di/injection.dart（DataDependencyModule.twinRepository，@lazySingleton）
//     - fl_app_client_cubit/lib/di/injection.dart（DataDependencyModule.twinRepository，@lazySingleton）
//     - fl_app_client_riverpod/lib/providers/data_providers.dart（twinRepositoryProvider）
//   * 上游调用方：
//     - fl_app_client_{bloc,cubit,riverpod}/lib/domain/usecases/ask_digital_twin_use_case.dart
//     - 三套客户端的 TwinChat 状态管理器（TwinChatBloc / TwinChatCubit / TwinChatController）
//   * 下游依赖方：
//     - da_pkg_common/lib/src/client/flsp_api_client.dart（/api/v1/twin/chat 与 /suggestions）
//     - da_pkg_common/lib/src/local/demo_resume_data.dart（DemoResumeData.profile）
//   * UI 复用数据类：
//     - TwinChatEntry 直接被 fl_pkg_widget/lib/src/views/twin_chat_section_view.dart 渲染为对话气泡。
// =============================================================================

// 导入 Dart 官方不可变检查注解 @immutable
import 'package:meta/meta.dart';

// 导入同包远程客户端与本地离线演示常量
import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';

// 【分区】一、共享聊天气泡与单轮问答结果不可变数据类

/// 单条聊天消息不可变数据对象，供三套状态管理层与共享展示组件 `TwinChatSectionView` 共用。
///
/// 【作用与原理】把消息实体下沉到纯 Dart 数据层而不是放在某一个客户端里，
/// 使 Bloc、Cubit、Riverpod 与 `fl_pkg_widget` 之间直接传递同一强类型对象，零重复映射。
// 【注解】@immutable（来自 package:meta）：
//   - 实际效果：静态检查本类全部字段均为 final，允许 const 构造（如 TwinRepository.welcomeEntry）并防止气泡中途被修改。
//   - 等效写法：贴 @freezed 生成同等值对象。
//   - 选择原因：本类只在前端流转无需 JSON 序列化，手写零 build_runner 负担。
@immutable
final class TwinChatEntry {
  /// 创建一条不可变的聊天记录对象。
  ///
  /// 参数说明：
  /// - [id]：气泡唯一标识（用于列表稳定区分）；
  /// - [isUser]：`true` 表示访客提问气泡（靠右），`false` 表示 AI 回答气泡（靠左）；
  /// - [content]：展示在聊天气泡里的纯文本正文；
  /// - [timestamp]：可选消息生成时间戳；
  /// - [provider]：可选回答来源标识（如 `'spring-ai-2.0'` / `'spring-ai-degraded'` / `'local-resume-snapshot'`）；
  /// - [toolsUsed]：本轮回答触发的后端工具名列表（气泡顶部渲染青色徽标，默认空列表）；
  /// - [isDegraded]：是否经过后端熔断降级或本地离线规则回复（默认 `false`）。
  const TwinChatEntry({
    // 形参 id：单条消息气泡唯一编号
    required this.id,
    // 形参 isUser：是否为用户发出的消息（true=用户，false=AI 数字分身）
    required this.isUser,
    // 形参 content：消息正文文本
    required this.content,
    // 形参 timestamp：消息创建时间（可选）
    this.timestamp,
    // 形参 provider：回答来源引擎标识（用户消息为 null）
    this.provider,
    // 形参 toolsUsed：本轮回答调用的工具名集合（默认空不可变列表）
    this.toolsUsed = const <String>[],
    // 形参 isDegraded：是否走了降级或离线兜底路径（默认 false）
    this.isDegraded = false,
  });

  /// 当前这条消息的唯一编号。
  final String id;

  /// 为 `true` 表示访客或面试官提问（靠右）；为 `false` 表示 AI 数字分身回答（靠左）。
  final bool isUser;

  /// 聊天气泡正文内容。
  final String content;

  /// 消息创建时间戳（可选）。
  final DateTime? timestamp;

  /// 回答来源引擎标识（例如 `'spring-ai-2.0'`、`'spring-ai-degraded'` 或 `'local-resume-snapshot'`）。
  final String? provider;

  /// 本轮回答触发的 Spring AI 工具或本地知识模块名称列表。
  final List<String> toolsUsed;

  /// 为 `true` 表示走过后端断路器降级或前端本地离线应答，为 `false` 表示在线正常回答。
  final bool isDegraded;

  // 【注解】@override（来自 dart:core）：覆写 Object.==，逐字段及逐元素比对 toolsUsed（Dart 默认 List == 仅比引用）。
  // 形参 other：参与相等比较的右侧对象。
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

  // 【注解】@override（来自 dart:core）：与 == 配套覆写 Object.hashCode（使用 Object.hashAll 按顺序混合工具列表）。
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

  // 【注解】@override（来自 dart:core）：覆写 Object.toString 便于日志与测试输出排查。
  @override
  String toString() =>
      'TwinChatEntry(id: $id, isUser: $isUser, provider: $provider, '
      'toolsUsed: $toolsUsed, isDegraded: $isDegraded)';
}

/// 单轮 AI 问答返回的结构化结果，封装回复文本、会话编号、来源引擎、推荐追问与调用工具列表。
// 【注解】@immutable（来自 package:meta）：保证单轮问答结果全字段只读不可变。
@immutable
final class TwinReplyResult {
  /// 创建一个不可变的单轮问答结果对象。
  ///
  /// 参数说明：
  /// - [reply]：AI 生成的回复正文；
  /// - [sessionId]：本轮及后续多轮对话关联用的会话 ID；
  /// - [provider]：回答来源引擎标识；
  /// - [suggestedQuestions]：推荐给面试官继续点击的快捷追问列表；
  /// - [isDemoMode]：是否为后端降级或本地离线应答；
  /// - [toolsUsed]：本轮调用到的工具名列表（默认空列表）。
  const TwinReplyResult({
    // 形参 reply：AI 数字分身生成的回复正文
    required this.reply,
    // 形参 sessionId：当前对话会话编号
    required this.sessionId,
    // 形参 provider：回答提供者标识
    required this.provider,
    // 形参 suggestedQuestions：输入框上方推荐快捷问题集合
    required this.suggestedQuestions,
    // 形参 isDemoMode：是否处于降级或本地演示应答模式
    required this.isDemoMode,
    // 形参 toolsUsed：本轮触发的工具名称列表
    this.toolsUsed = const <String>[],
  });

  /// AI 数字分身生成的中文回复正文。
  final String reply;

  /// 多轮对话的会话编号；首次提问未传时由 `TwinRepository.ask` 自动生成并供后续轮次沿用。
  final String sessionId;

  /// 本次回答的来源渠道标识（在线 Spring AI、后端降级或前端本地简历快照）。
  final String provider;

  /// 推荐快捷提问列表，供 `TwinChatSectionView` 渲染可一键点选的提问胶囊。
  final List<String> suggestedQuestions;

  /// 为 `true` 表示本次回答走了后端降级或前端本地离线回复；为 `false` 表示后端在线正常应答。
  final bool isDemoMode;

  /// 本轮问答实际调用的后端工具或本地知识模块名称列表。
  final List<String> toolsUsed;

  /// 将当前问答结果转换为左侧 AI 气泡对象 [TwinChatEntry]，供 `AskDigitalTwinUseCase` 追加到消息列表。
  ///
  /// 参数说明：
  /// - [id]：可选气泡唯一编号（未传时按微秒时间戳生成 `'a-...'`）；
  /// - [timestamp]：可选消息时间戳（未传时取当前时间 `DateTime.now()`）。
  TwinChatEntry toAssistantEntry({
    // 形参 id：可选自定义消息 ID（单测常传入固定值便于断言）
    String? id,
    // 形参 timestamp：可选自定义消息时间
    DateTime? timestamp,
  }) {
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

  // 【注解】@override（来自 dart:core）：覆写 Object.==，逐字段与逐列表元素比对两次问答结果。
  // 形参 other：参与比较的右侧对象。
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

  // 【注解】@override（来自 dart:core）：与 == 配套覆写 Object.hashCode。
  @override
  int get hashCode => Object.hash(
    reply,
    sessionId,
    provider,
    Object.hashAll(suggestedQuestions),
    isDemoMode,
    Object.hashAll(toolsUsed),
  );

  // 【注解】@override（来自 dart:core）：覆写 Object.toString 输出核心诊断字段。
  @override
  String toString() =>
      'TwinReplyResult(sessionId: $sessionId, provider: $provider, '
      'isDemoMode: $isDemoMode, toolsUsed: $toolsUsed)';
}

// 【分区】二、AI 数字分身数据仓储实现类

/// AI 数字分身数据仓储，负责远程问答调用并在后端不可达时通过本地简历关键词规则即时应答。
class TwinRepository {
  /// 创建数字分身仓储实例。
  ///
  /// 参数说明：
  /// - [_apiClient]：全局共享的 [FlspApiClient] 实例（由各 App 的 DI 模块或 Provider 注入）；
  /// - [offlineThinkingDelay]：离线演示模式下模拟思考停顿的时长（默认 450ms，使左侧 3D 人物思考光环自然过渡；
  ///   单元测试传 `Duration.zero` 跳过等待加快执行）。
  const TwinRepository(
    // 形参 _apiClient：由 DataDependencyModule 或 flspApiClientProvider 注入的远程客户端
    this._apiClient, {
    // 形参 offlineThinkingDelay：离线回复前的人为思考停顿时长（默认 450 毫秒）
    this.offlineThinkingDelay = const Duration(milliseconds: 450),
  });

  /// 远程 HTTP 客户端，访问双后端单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）的 `/api/v1/twin/**` 端点。
  final FlspApiClient _apiClient;

  /// 离线模式下的思考过渡时长（默认 450ms）。
  final Duration offlineThinkingDelay;

  /// 默认面试官快捷提问列表，用于首屏预填及推荐接口离线回退。
  static const List<String> defaultSuggestedQuestions = <String>[
    '介绍一下 flsp 项目的核心架构亮点？',
    '你在 Java 25 和 Spring Boot 4 方面有哪些工程实践？',
    '如何向你发送面试邀约或查看源码？',
  ];

  /// 聊天面板初始化或重置对话后展示的默认欢迎气泡，三套前端应用共用。
  static const TwinChatEntry welcomeEntry = TwinChatEntry(
    id: 'welcome',
    isUser: false,
    content:
        '你好！我是 Eneisyou 的 AI 数字分身（由 Spring AI 2.0 + Java 25 虚拟线程 / Resilience4j + 同进程模块契约驱动）。'
        '你可以点击下方快捷问题，或直接向我询问简历经历、模块化单体架构细节与面试安排。',
    provider: 'spring-ai-2.0',
    toolsUsed: <String>['resumeBundleReady'],
  );

  /// 拉取后端推荐的快捷提问列表；若远端不可达或返回空列表，则回退为 [defaultSuggestedQuestions]。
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

  /// 向 AI 数字分身发起一轮提问：优先请求远端 `/api/v1/twin/chat`，失败时自动改由本地关键词规则生成回答。
  ///
  /// 参数说明：
  /// - [message]：访客输入的原始提问文本（来自 `AskDigitalTwinUseCase`）；
  /// - [sessionId]：可选多轮对话会话编号（首次为空时由本方法自动分配微秒级编号）。
  ///
  /// 【数据流向】
  /// 清理输入空白并确定 `activeSessionId` -> 调用 `FlspApiClient.askDigitalTwin` ->
  /// 成功则封装远端回复与 `toolsUsed` 返回；失败则按 `offlineThinkingDelay` 短暂过渡后调用 `_buildOfflineDemoReply`。
  Future<TwinReplyResult> ask({
    // 形参 message：用户输入的问题文本
    required String message,
    // 形参 sessionId：已有会话编号（首轮可传 null 或空串）
    String? sessionId,
  }) async {
    // 清理首尾空白字符
    final trimmed = message.trim();
    // 已有有效会话号则继续沿用，否则生成新的唯一会话编号
    final activeSessionId = (sessionId != null && sessionId.isNotEmpty)
        ? sessionId
        : 'twin-${DateTime.now().microsecondsSinceEpoch}';

    try {
      // 向后端单体 /api/v1/twin/chat 发送问题并等待结构化回复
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
      // 远端不可达时按配置停顿，让界面思考指示动画平滑过渡
      if (offlineThinkingDelay > Duration.zero) {
        await Future<void>.delayed(offlineThinkingDelay);
      }
      // 切换本地简历关键词规则生成离线演示回复
      return _buildOfflineDemoReply(
        question: trimmed,
        sessionId: activeSessionId,
      );
    }
  }

  /// 后端离线时的本地关键词应答逻辑：匹配问题关键词并结合 `DemoResumeData` 生成有针对性的中文回答。
  ///
  /// 参数说明：
  /// - [question]：已去首尾空白的提问文本（来自上方 [ask]）；
  /// - [sessionId]：当前对话会话编号（原样回传保持多轮连贯）。
  TwinReplyResult _buildOfflineDemoReply({
    // 形参 question：已清理空白的用户提问
    required String question,
    // 形参 sessionId：保持不变的会话 ID
    required String sessionId,
  }) {
    final lower = question.toLowerCase();
    final String reply;
    final List<String> tools;

    // 分支 1：询问 flsp 整体架构或项目亮点时，介绍双栈 Monorepo 与双静态模块化单体设计
    if (lower.contains('flsp') ||
        lower.contains('架构') ||
        lower.contains('项目')) {
      reply =
          'flsp 是一个平铺式双栈 Monorepo（12 个 Java 后端模块 + 5 个 Flutter 前端包），采用日本 SIer 主流的模块化单体架构：'
          '后端基于 Java 25 + Spring Boot 4 在 4 个业务域提供控制变量对照库（sp_svc_resume_mybatis / sp_svc_resume_jpa、'
          'sp_svc_visitor_mybatis / sp_svc_visitor_jpa、sp_svc_twin_vt / sp_svc_twin_r4j、sp_svc_admin_vendor / sp_svc_admin_vanilla），'
          '静态装入 sp_app_flsp_mybatis（部署 GCP Cloud Run）与 sp_app_flsp_jpa（部署阿里云 FC 3.0）并直连托管 PostgreSQL 与 Redis；'
          '前端基于 Pub Workspaces 共享 3D 滚轮舞台，并用 Riverpod、Bloc、Cubit 分别实现完整交互。';
      tools = const <String>['queryResumeBundle', 'listFeaturedProjects'];
    } else if (lower.contains('java') ||
        lower.contains('spring') ||
        lower.contains('技能')) {
      // 分支 2：询问 Java / Spring 工程实践时，概述后端核心技术栈与中间件实践
      reply =
          '在后端工程方面，Eneisyou 深度实践 Java 25 模块化单体与虚拟线程、ScopedValue、Spring Boot 4 自定义 '
          '@AutoConfiguration Starter、MyBatis 与 JPA 双持久层选型、进程内模块契约（ResumeModuleApi / VisitorModuleApi）、'
          'Spring Security 7 双过滤链、托管 Redis 缓存与分布式 Session、Liquibase 多 Schema 迁移以及双云 Serverless 单容器交付。';
      tools = const <String>['querySkillsMatrix'];
    } else if (lower.contains('面试') ||
        lower.contains('联系') ||
        lower.contains('邀约') ||
        lower.contains('github')) {
      // 分支 3：询问联系方式或源码仓库时，直接从 DemoResumeData.profile 拼出邮箱与仓库地址
      reply =
          '欢迎直接切换到「03 访客留言与邀约」提交公司与岗位信息，或发送邮件至 '
          '${DemoResumeData.profile.email}。项目完整双栈源码托管在 '
          '${DemoResumeData.profile.githubUrl}，期待与你进一步技术交流！';
      tools = const <String>['queryContactProfile'];
    } else {
      // 分支 4：其他通用提问，用本地名片快照输出个人简介并说明当前处于离线演示模式
      reply =
          '${DemoResumeData.profile.fullName}（${DemoResumeData.profile.headline}）'
          '目前位于 ${DemoResumeData.profile.location}，${DemoResumeData.profile.bio} '
          '当前后端单体服务未连接，已由本地简历数据为你即时应答。';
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
