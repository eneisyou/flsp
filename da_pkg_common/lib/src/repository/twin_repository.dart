// =============================================================================
// 【文件定位】AI 数字分身对话数据仓储（da_pkg_common/lib/src/repository/twin_repository.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 仓储层（repository/），统筹远程请求 `client/` 与本地数据源 `local/`。
// - 【作用与原理】
//   统一管理 AI 数字分身的问答通信、会话编号维护、推荐提问拉取，以及当后端数字分身服务未启动时的
//   本地关键词应答逻辑，避免 Bloc、Cubit、Riverpod 三套前端应用各自重复写一套离线回复代码。
// - 【依赖来源】
//   * 构造器参数 `_apiClient`（定义于 `da_pkg_common/lib/src/client/flsp_api_client.dart`）：
//     - 在 `fl_app_client_bloc/lib/di/injection.dart` 和 `fl_app_client_cubit/lib/di/injection.dart` 中，
//       由 `NetworkModule.twinRepository(FlspApiClient apiClient)` 传入全局唯一客户端并注册为 `@lazySingleton`；
//     - 在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，
//       由 `twinRepositoryProvider` 通过 `ref.watch(flspApiClientProvider)` 构造并常驻缓存。
// - 【调用链路】
//   * 上游调用方：三个前端应用中的 `AskDigitalTwinUseCase` 与对话状态管理器；
//   * 下游依赖方：`FlspApiClient`（调用统一后端单体 `API_BASE_URL` 下的 `/api/v1/twin/**` 接口）与本地常量 `DemoResumeData`；
//   * 界面直接复用的数据对象：`TwinChatEntry` 同时被 `fl_pkg_widget/lib/src/views/twin_chat_section_view.dart` 渲染。
// =============================================================================

import 'package:meta/meta.dart';

import '../client/flsp_api_client.dart';
import '../local/demo_resume_data.dart';

// 【分区】一、共享聊天气泡与单轮问答结果数据类

/// 单条聊天消息不可变数据对象，供三套前端状态管理层与共享界面组件 `TwinChatSectionView` 直接共用。
///
/// 【作用与原理】把这个类放在共享数据包 `da_pkg_common` 里而不是藏在某一个 Bloc 文件里，
/// 这样 Bloc、Cubit、Riverpod 和 `fl_pkg_widget` 里的聊天气泡组件全都读写同一种类型，不需要来回拷贝转换。
// 【注解】@immutable（来自 `package:meta`）：确保每条消息对象创建之后字段不可被修改，配合界面列表高效局部刷新。
@immutable
final class TwinChatEntry {
  /// 创建一条不可变的聊天记录对象。
  const TwinChatEntry({
    required this.id,
    required this.isUser,
    required this.content,
    this.timestamp,
    this.provider,
    this.toolsUsed = const <String>[],
    this.isDegraded = false,
  });

  /// 当前这条消息的唯一编号，方便区分每条气泡并稳定标识列表项。
  final String id;

  /// 为 `true` 表示是访客或面试官发出的提问（靠右显示）；为 `false` 表示是 AI 数字分身的回答（靠左显示）。
  final bool isUser;

  /// 聊天气泡里显示的文字正文。
  final String content;

  /// 消息创建时的时间戳（可选），便于排序或调试日志追踪。
  final DateTime? timestamp;

  /// 回答来源标识（例如 `'spring-ai-2.0'`、`'spring-ai-degraded'` 或 `'local-resume-snapshot'`）。
  final String? provider;

  /// 本轮回答过程中触发的后端 Spring AI 工具名称列表，聊天气泡会在正文上方显示这些青色小徽标。
  final List<String> toolsUsed;

  /// 为 `true` 表示这条回答走过断路器降级或本地离线简历回答，为 `false` 表示正常在线回答。
  final bool isDegraded;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，逐字段和逐元素比较两条消息是否完全相同。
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

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`，混合全部字段与工具列表算出稳定哈希值。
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

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便在控制台和测试报错中迅速看清消息关键属性。
  @override
  String toString() =>
      'TwinChatEntry(id: $id, isUser: $isUser, provider: $provider, '
      'toolsUsed: $toolsUsed, isDegraded: $isDegraded)';
}

/// 单轮 AI 问答返回的结构化结果，包含回复文字、会话编号、来源标识、推荐追问与调用过的工具列表。
// 【注解】@immutable（来自 `package:meta`）：声明单轮问答结果的所有字段都是只读 `final`，避免中途被改写。
@immutable
final class TwinReplyResult {
  /// 创建一个不可变的单轮问答结果对象。
  const TwinReplyResult({
    required this.reply,
    required this.sessionId,
    required this.provider,
    required this.suggestedQuestions,
    required this.isDemoMode,
    this.toolsUsed = const <String>[],
  });

  /// AI 数字分身生成的中文回复正文。
  final String reply;

  /// 多轮对话的会话编号；如果调用方第一次提问没有传，仓储层会自动生成一个，后续轮次原样带着继续发给后端关联上下文。
  final String sessionId;

  /// 本次回答的来源渠道标识（在线 Spring AI、后端降级或前端本地简历快照）。
  final String provider;

  /// 显示在输入框上方的推荐快捷提问列表，方便面试官一键点选继续追问。
  final List<String> suggestedQuestions;

  /// 为 `true` 表示本次回答走了后端降级或前端本地离线回复；为 `false` 表示后端大模型正常应答。
  final bool isDemoMode;

  /// 本轮问答实际调用到的后端工具或本地知识模块名称列表。
  final List<String> toolsUsed;

  /// 把当前问答结果直接转成一条左侧 AI 气泡对象 `TwinChatEntry`，方便 `AskDigitalTwinUseCase` 组装对话列表。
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

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，按全部字段和列表元素比较两次问答结果是否相等。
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

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(
    reply,
    sessionId,
    provider,
    Object.hashAll(suggestedQuestions),
    isDemoMode,
    Object.hashAll(toolsUsed),
  );

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，输出会话号、来源与工具列表便于排查问题。
  @override
  String toString() =>
      'TwinReplyResult(sessionId: $sessionId, provider: $provider, '
      'isDemoMode: $isDemoMode, toolsUsed: $toolsUsed)';
}

// 【分区】二、AI 数字分身数据仓储实现类

/// AI 数字分身数据仓储，负责调用远程问答接口并在后端离线时改由本地简历关键词规则即时回复。
class TwinRepository {
  /// 创建数字分身仓储实例；`offlineThinkingDelay` 控制离线演示时的思考停顿，单元测试可传 `Duration.zero` 跳过等待。
  const TwinRepository(
    this._apiClient, {
    this.offlineThinkingDelay = const Duration(milliseconds: 450),
  });

  /// 远程 HTTP 请求客户端，统一访问模块化单体（`sp_app_flsp_mybatis` / `sp_app_flsp_jpa`）暴露的 `/api/v1/twin/**` 接口（底层由 `sp_svc_twin_vt` 或 `sp_svc_twin_r4j` 实现）。
  final FlspApiClient _apiClient;

  /// 后端未连接进入本地演示模式时模拟的思考延迟时长；留出 450 毫秒可以让左侧 3D 人物的思考光环自然亮起再熄灭。
  final Duration offlineThinkingDelay;

  /// 默认的面试官快捷提问列表，在首屏初始化或推荐接口连不上时使用。
  static const List<String> defaultSuggestedQuestions = <String>[
    '介绍一下 flsp 项目的核心架构亮点？',
    '你在 Java 25 和 Spring Boot 4 方面有哪些工程实践？',
    '如何向你发送面试邀约或查看源码？',
  ];

  /// 聊天面板刚打开或点击“重置对话”时展示的第一条欢迎消息常量，三套前端应用共用这一条欢迎语。
  static const TwinChatEntry welcomeEntry = TwinChatEntry(
    id: 'welcome',
    isUser: false,
    content:
        '你好！我是 Eneisyou 的 AI 数字分身（由 Spring AI 2.0 + Java 25 虚拟线程 / Resilience4j + 同进程模块契约驱动）。'
        '你可以点击下方快捷问题，或直接向我询问简历经历、模块化单体架构细节与面试安排。',
    provider: 'spring-ai-2.0',
    toolsUsed: <String>['resumeBundleReady'],
  );

  /// 拉取后端推荐的快捷提问列表；如果后端连不上或返回空列表，就改用上面的默认提问列表。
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

  /// 向 AI 数字分身发起一轮提问：优先走远程后端接口，断网时自动改用本地简历关键词规则生成回答。
  ///
  /// 【数据流向】
  /// 接收用户提问和可选 `sessionId`
  /// ──▶ 去掉首尾空白并确保存在有效的 `sessionId`
  /// ──▶ 尝试调 `FlspApiClient.askDigitalTwin` 访问后端单体 `/api/v1/twin/chat`
  /// ──▶ 成功则把后端回复和 `toolsUsed` 包装成 `TwinReplyResult` 返回；
  /// ──▶ 失败则等待短暂的 `offlineThinkingDelay` 后调用 `_buildOfflineDemoReply` 返回本地离线回答。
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
      if (offlineThinkingDelay > Duration.zero) {
        await Future<void>.delayed(offlineThinkingDelay);
      }
      return _buildOfflineDemoReply(
        question: trimmed,
        sessionId: activeSessionId,
      );
    }
  }

  /// 后端未启动时的本地关键词问答逻辑：根据问题里的关键词结合 `local/demo_resume_data.dart` 返回对应介绍。
  TwinReplyResult _buildOfflineDemoReply({
    required String question,
    required String sessionId,
  }) {
    final lower = question.toLowerCase();
    final String reply;
    final List<String> tools;

    // 分支 1：询问 flsp 整体架构或项目亮点时，介绍双栈 Monorepo + 双静态模块化单体设计。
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
      // 分支 2：询问 Java / Spring 工程技能时，列出核心技术栈实战点。
      reply =
          '在后端工程方面，Eneisyou 深度实践 Java 25 模块化单体与虚拟线程、ScopedValue、Spring Boot 4 自定义 '
          '@AutoConfiguration Starter、MyBatis 与 JPA 双持久层选型、进程内模块契约（ResumeModuleApi / VisitorModuleApi）、'
          'Spring Security 7 双过滤链、托管 Redis 缓存与分布式 Session、Liquibase 多 Schema 迁移以及双云 Serverless 单容器交付。';
      tools = const <String>['querySkillsMatrix'];
    } else if (lower.contains('面试') ||
        lower.contains('联系') ||
        lower.contains('邀约') ||
        lower.contains('github')) {
      // 分支 3：询问面试联系或开源地址时，直接给出访客留言指引、邮箱和仓库链接。
      reply =
          '欢迎直接切换到「03 访客留言与邀约」提交公司与岗位信息，或发送邮件至 '
          '${DemoResumeData.profile.email}。项目完整双栈源码托管在 '
          '${DemoResumeData.profile.githubUrl}，期待与你进一步技术交流！';
      tools = const <String>['queryContactProfile'];
    } else {
      // 分支 4：其他开放性问题，用本地名片信息给出自我介绍并提示当前处于本地演示模式。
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
