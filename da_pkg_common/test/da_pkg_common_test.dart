// =============================================================================
// 【L1 文件定位】`da_pkg_common` 纯 Dart 单元测试套件（前端测试金字塔最底层，零 Flutter 引擎依赖）
// -----------------------------------------------------------------------------
// - 职责：在纯 Dart VM 下毫秒级验证跨端共享核心层的关键契约：
//   1) `ApiException`：格式化返回值（`@useResult`）、值相等 `==` / `hashCode` 以及测试专用工厂
//      （`@visibleForTesting`）的合法调用；
//   2) `DemoResumeData`：离线降级数据集与后端 Liquibase dev 种子数据的一致性守门；
//   3) JSON 编解码契约：Freezed 3 + `json_serializable` 蛇形键（`snake_case`）双向往返序列化、
//      MyBatis `GROUP BY` 聚合报表解析以及泛型 `ApiResponse<T>` 信封拆包。
// - 上下游联动：通过公共桶文件 `package:da_pkg_common/da_pkg_common.dart` 导入，同时验证桶文件导出完整性；
//   在 `da_pkg_common/` 目录下执行 `dart test` 即可运行。
// =============================================================================

import 'dart:convert';
import 'dart:typed_data';

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:dio/dio.dart';
import 'package:test/test.dart';

/// 测试专用轻量 HTTP 适配器：拦截 Dio 请求并按回调返回确定性 JSON 或抛出模拟网络错误。
///
/// 借助该替身类，无需在测试依赖中引入额外 Mock 框架，就能在纯 Dart VM 下毫秒级端到端验证
/// `FlspApiClient` 拆包逻辑与三大 Repository 的正常返回及断网平滑降级行为。
class _StubHttpClientAdapter implements HttpClientAdapter {
  _StubHttpClientAdapter(this._handler);

  final Future<ResponseBody> Function(RequestOptions options) _handler;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 Dio `HttpClientAdapter.fetch`，将所有模拟请求转交给测试回调。
  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) => _handler(options);

  // 【注解】@override（Dart 核心内置注解）：覆写适配器关闭方法，本内存测试替身无底层连接池需释放。
  @override
  void close({bool force = false}) {}
}

/// 构造标准后端 `ApiResponse.ok` JSON 响应体，供 Repository 在线模式单元测试直接复现真实链路。
ResponseBody _okEnvelopeResponse(Object data) {
  final payload = jsonEncode(<String, dynamic>{
    'code': 200,
    'message': 'OK',
    'trace_id': 'trace-test-ok',
    'timestamp': '2026-03-10T08:00:00Z',
    'data': data,
  });
  return ResponseBody.fromString(
    payload,
    200,
    headers: const <String, List<String>>{
      Headers.contentTypeHeader: <String>[Headers.jsonContentType],
    },
  );
}

/// 构造始终抛出断网连接错误的客户端实例，用于验证三大 Repository 在后端离线时的兜底行为。
FlspApiClient _buildOfflineApiClient() {
  final dio = Dio();
  dio.httpClientAdapter = _StubHttpClientAdapter((options) async {
    throw DioException(
      requestOptions: options,
      type: DioExceptionType.connectionError,
      message: 'Simulated connection refused',
    );
  });
  return FlspApiClient(dio: dio);
}

/// 单元测试总入口：覆盖异常模型、离线种子数据、JSON 契约以及三大 Data 仓储层完整测试组。
void main() {
  // ---------------------------------------------------------------------------
  // 测试组 1：统一异常模型（验证 @immutable、@useResult、@visibleForTesting 与值相等）
  // ---------------------------------------------------------------------------
  group('ApiException', () {
    test('formats user-friendly message and supports value equality', () {
      // 验证 `const` 编译期构造可用（依托 `@immutable` 全 final 字段约束）
      const error = ApiException(
        code: 404,
        message: '项目不存在',
        traceId: 'trace-abc',
        statusCode: 404,
      );
      // 消费带 `@useResult` 标注的格式化返回值，验证输出严格遵循 `[code] message` 规范
      expect(error.toUserFriendlyMessage(), '[404] 项目不存在');
      // 验证覆写的 `operator ==` 与 `hashCode` 按字段值判定相等，确保 Bloc/Cubit 状态去重准确
      expect(
        error,
        equals(
          const ApiException(
            code: 404,
            message: '项目不存在',
            traceId: 'trace-abc',
            statusCode: 404,
          ),
        ),
      );
    });

    test('mockServerError creates deterministic 500 error for tests', () {
      // 【注解契约验证】在 `test/` 目录下调用带 `@visibleForTesting` 标注的工厂方法完全合法；
      // 若在 `lib/` 生产代码中误调，`dart analyze` 会立刻产生静态告警拦截。
      final mockError = ApiException.mockServerError();
      expect(mockError.code, 500);
      expect(mockError.statusCode, 500);
      expect(mockError.traceId, isNotNull);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 2：离线降级兜底数据（防前后端种子数据漂移的契约守门测试）
  // ---------------------------------------------------------------------------
  group('DemoResumeData', () {
    test('matches backend seed data integrity', () {
      // 验证首屏聚合包可在编译期作为 `const` 直接引用，且数量严格对齐后端 Liquibase 种子表
      const bundle = DemoResumeData.bundle;
      expect(bundle.profile.fullName, 'Eneisyou');
      expect(bundle.profile.openToWork, isTrue);
      expect(bundle.experiences.length, 3);
      expect(bundle.skills.length, 4);
      expect(bundle.projects.length, 3);
      expect(DemoResumeData.analytics.categoryStats.length, 3);
      // 断言 3 个核心项目 slug 存在，保证局域路由 `/projects/:slug` 深链演示在离线模式下永不 404
      expect(
        bundle.projects.map((p) => p.slug),
        containsAll(<String>[
          'flsp-monorepo',
          'digital-twin-engine',
          'serverless-native-pipeline',
        ]),
      );
      expect(DemoResumeData.visitorMessages, isNotEmpty);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 3：零反射 JSON 契约往返测试（对齐后端 Java Jackson `@JsonProperty` 蛇形字段）
  // ---------------------------------------------------------------------------
  group('JSON serialization & ApiResponse', () {
    test('round-trips ProjectDto with snake_case keys matching Java contracts', () {
      // 模拟后端 `sp_svc_resume` JPA 接口返回的真实蛇形 JSON 载荷
      final json = <String, dynamic>{
        'id': 1,
        'slug': 'flsp-monorepo',
        'title': 'flsp',
        'subtitle': 'Java 25 + Flutter',
        'category': '全栈架构',
        'summary': 'Monorepo platform',
        'content': 'Deep architecture notes',
        'cover_url': 'https://example.com/cover.webp',
        'tech_stack': <String>['Java 25', 'Flutter Web'],
        'repo_url': 'https://github.com/eneisyou/flsp',
        'demo_url': 'https://eneisyou.me',
        'highlight': true,
        'display_order': 1,
      };

      // 正向反序列化：校验 `@JsonKey` 已将蛇形键精准映射到 Dart 驼峰属性
      final dto = ProjectDto.fromJson(json);
      expect(dto.slug, 'flsp-monorepo');
      expect(dto.techStack, <String>['Java 25', 'Flutter Web']);
      expect(dto.highlight, isTrue);

      // 反向序列化（Round-trip）：校验 `toJson()` 重新输出蛇形键，确保 POST/PUT 回写后端零字段丢失
      final encoded = dto.toJson();
      expect(encoded['tech_stack'], <String>['Java 25', 'Flutter Web']);
      expect(encoded['display_order'], 1);
      expect(encoded['repo_url'], 'https://github.com/eneisyou/flsp');
    });

    test('parses ResumeAnalyticsDto matching backend MyBatis GROUP BY payload', () {
      // 模拟后端 MyBatis `SkillMapper.findCategoryStats` 聚合查询输出的结构化 JSON
      final payload = <String, dynamic>{
        'total_skills': 4,
        'total_projects': 3,
        'highlighted_projects': 2,
        'category_stats': <Map<String, dynamic>>[
          <String, dynamic>{
            'category': 'Java / Spring',
            'skill_count': 2,
            'avg_proficiency': 90.0,
            'max_proficiency': 92,
          },
        ],
      };

      // 验证嵌套列表 `List<SkillCategoryStatDto>` 零反射反序列化与数值精度保持
      final analytics = ResumeAnalyticsDto.fromJson(payload);
      expect(analytics.totalSkills, 4);
      expect(analytics.highlightedProjects, 2);
      expect(analytics.categoryStats.single.category, 'Java / Spring');
      expect(analytics.categoryStats.single.avgProficiency, 90.0);
    });

    test('parses generic ApiResponse<TwinChatResponseDto>', () {
      // 模拟后端 `sp_svc_twin` 经 `ApiResponse.ok(...)` 包装后的完整信封 JSON（含 ISO-8601 时间戳）
      final payload = <String, dynamic>{
        'code': 200,
        'message': 'OK',
        'trace_id': 'req-9981',
        'timestamp': '2026-03-01T10:00:00Z',
        'data': <String, dynamic>{
          'answer': 'Eneisyou 擅长 Java 25 与 Flutter 全栈架构。',
          'tools_used': <String>['queryResumeBundle'],
          'degraded': false,
        },
      };

      // 验证 `@JsonSerializable(genericArgumentFactories: true)` 高阶解码回调管道
      final response = ApiResponse<TwinChatResponseDto>.fromJson(
        payload,
        (raw) => TwinChatResponseDto.fromJson(raw! as Map<String, dynamic>),
      );

      expect(response.isSuccess, isTrue);
      expect(response.traceId, 'req-9981');
      expect(response.data?.toolsUsed, <String>['queryResumeBundle']);
      expect(response.data?.degraded, isFalse);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 4：ResumeRepository（验证并发拉取正常返回与断网平滑降级）
  // ---------------------------------------------------------------------------
  group('ResumeRepository', () {
    test('loads remote bundle and analytics in parallel when backend is healthy', () async {
      // 模拟 sp_svc_resume 同时响应 /bundle 与 /analytics 两个并发请求。
      final remoteBundle = DemoResumeData.bundle.copyWith(
        profile: DemoResumeData.profile.copyWith(fullName: 'Remote Architect'),
      );
      final remoteAnalytics = DemoResumeData.analytics.copyWith(
        totalSkills: 12,
        totalProjects: 6,
      );

      final dio = Dio();
      dio.httpClientAdapter = _StubHttpClientAdapter((options) async {
        if (options.path.endsWith('/api/v1/resume/bundle')) {
          return _okEnvelopeResponse(remoteBundle.toJson());
        }
        if (options.path.endsWith('/api/v1/resume/analytics')) {
          return _okEnvelopeResponse(remoteAnalytics.toJson());
        }
        throw StateError('Unexpected path: ${options.path}');
      });

      final repository = ResumeRepository(FlspApiClient(dio: dio));
      final result = await repository.loadResumeSnapshot();

      expect(result.isDemoMode, isFalse);
      expect(result.notice, isNull);
      expect(result.bundle.profile.fullName, 'Remote Architect');
      expect(result.analytics.totalSkills, 12);
      expect(result.analytics.totalProjects, 6);
    });

    test('falls back to DemoResumeData when backend is unreachable', () async {
      // 模拟后端微服务离线抛出连接异常，验证仓储层自动切换至演示模式并附带降级提示。
      final repository = ResumeRepository(_buildOfflineApiClient());
      final result = await repository.loadResumeSnapshot();

      expect(result.isDemoMode, isTrue);
      expect(result.bundle, equals(DemoResumeData.bundle));
      expect(result.analytics, equals(DemoResumeData.analytics));
      expect(result.notice, isNotNull);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 5：VisitorRepository（验证首屏并发合并、点赞回退与留言离线收录）
  // ---------------------------------------------------------------------------
  group('VisitorRepository', () {
    test('loads remote visitor messages and merges project stats when online', () async {
      final remoteMessage = VisitorMessageDto(
        id: 88,
        visitorName: 'Mina Takahashi',
        company: 'Tokyo Cloud',
        messageType: 'INTERVIEW_INVITE',
        content: '期待与您沟通 Java 25 与 Flutter 架构岗位。',
        approved: true,
        createdAt: DateTime.utc(2026, 3, 12, 10, 0),
      );
      const remoteStat = ProjectLikeStatsDto(
        projectSlug: 'flsp-monorepo',
        likeCount: 256,
        viewCount: 2048,
      );

      final dio = Dio();
      dio.httpClientAdapter = _StubHttpClientAdapter((options) async {
        if (options.path.endsWith('/api/v1/visitor/messages') &&
            options.method == 'GET') {
          return _okEnvelopeResponse(<Map<String, dynamic>>[
            remoteMessage.toJson(),
          ]);
        }
        if (options.path.endsWith('/api/v1/visitor/stats') &&
            options.method == 'GET') {
          return _okEnvelopeResponse(<Map<String, dynamic>>[
            remoteStat.toJson(),
          ]);
        }
        if (options.path.endsWith('/api/v1/visitor/stats/flsp-monorepo/like') &&
            options.method == 'POST') {
          return _okEnvelopeResponse(
            remoteStat.copyWith(likeCount: 257).toJson(),
          );
        }
        if (options.path.endsWith('/api/v1/visitor/messages') &&
            options.method == 'POST') {
          return _okEnvelopeResponse(remoteMessage.toJson());
        }
        throw StateError('Unexpected request: ${options.method} ${options.path}');
      });

      final repository = VisitorRepository(FlspApiClient(dio: dio));

      final initial = await repository.loadInitialData();
      expect(initial.isDemoMode, isFalse);
      expect(initial.messages, hasLength(1));
      expect(initial.messages.first.visitorName, 'Mina Takahashi');
      // 远端返回的项目统计覆盖本地基座，同时未返回的其余项目仍保留默认基数。
      expect(initial.projectStats['flsp-monorepo']?.likeCount, 256);
      expect(initial.projectStats['digital-twin-engine']?.likeCount, 96);

      final liked = await repository.likeProject(
        'flsp-monorepo',
        fallback: const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 940,
        ),
      );
      expect(liked.likeCount, 257);

      final submitted = await repository.submitMessageDetailed(
        const SubmitVisitorMessageRequest(
          visitorName: 'Mina Takahashi',
          company: 'Tokyo Cloud',
          content: '期待与您沟通 Java 25 与 Flutter 架构岗位。',
        ),
      );
      expect(submitted.isDemoMode, isFalse);
      expect(submitted.message.id, 88);
      expect(submitted.feedbackMessage, VisitorRepository.remoteSubmitFeedback);
    });

    test('gracefully falls back on loadInitialData, likeProject, and submitMessage when offline', () async {
      final repository = VisitorRepository(_buildOfflineApiClient());

      final initial = await repository.loadInitialData();
      expect(initial.isDemoMode, isTrue);
      expect(initial.messages, equals(DemoResumeData.visitorMessages));
      expect(
        initial.projectStats['flsp-monorepo'],
        equals(DemoResumeData.initialProjectStats['flsp-monorepo']),
      );

      const fallbackStats = ProjectLikeStatsDto(
        projectSlug: 'flsp-monorepo',
        likeCount: 129,
        viewCount: 940,
      );
      final liked = await repository.likeProject(
        'flsp-monorepo',
        fallback: fallbackStats,
      );
      expect(liked, equals(fallbackStats));

      const request = SubmitVisitorMessageRequest(
        visitorName: '离线面试官',
        company: 'Demo Studio',
        messageType: 'GUESTBOOK',
        content: '离线模式下测试留言提交降级兜底逻辑。',
      );
      final created = await repository.submitMessage(request);
      expect(created.visitorName, '离线面试官');
      expect(created.company, 'Demo Studio');
      expect(created.messageType, 'GUESTBOOK');
      expect(created.content, request.content);
      expect(created.approved, isTrue);
      expect(created.createdAt, isNotNull);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 6：TwinRepository（验证在线 Spring AI 应答与离线智能关键词降级）
  // ---------------------------------------------------------------------------
  group('TwinRepository', () {
    test('returns remote Spring AI answer and preserves sessionId when online', () async {
      final dio = Dio();
      dio.httpClientAdapter = _StubHttpClientAdapter((options) async {
        if (options.path.endsWith('/api/v1/twin/chat') &&
            options.method == 'POST') {
          return _okEnvelopeResponse(
            const TwinChatResponseDto(
              answer: '这是来自远端 Spring AI 2.0 引擎的实时回答。',
              toolsUsed: <String>['queryResumeBundle'],
              degraded: false,
            ).toJson(),
          );
        }
        throw StateError('Unexpected request: ${options.method} ${options.path}');
      });

      final repository = TwinRepository(
        FlspApiClient(dio: dio),
        offlineThinkingDelay: Duration.zero,
      );
      final result = await repository.ask(
        message: '介绍一下你的架构经验',
        sessionId: 'session-fixed-001',
      );

      expect(result.isDemoMode, isFalse);
      expect(result.sessionId, 'session-fixed-001');
      expect(result.provider, 'spring-ai-2.0');
      expect(result.reply, contains('Spring AI 2.0'));
      expect(result.toolsUsed, <String>['queryResumeBundle']);
      expect(result.suggestedQuestions, isNotEmpty);

      final entry = result.toAssistantEntry(id: 'msg-1');
      expect(entry.isUser, isFalse);
      expect(entry.content, result.reply);
      expect(entry.provider, 'spring-ai-2.0');
      expect(entry.toolsUsed, <String>['queryResumeBundle']);
    });

    test('returns intelligent local demo reply for matched keywords when offline', () async {
      final repository = TwinRepository(
        _buildOfflineApiClient(),
        offlineThinkingDelay: Duration.zero,
      );

      final archResult = await repository.ask(
        message: '介绍一下 flsp 项目的架构亮点',
      );
      expect(archResult.isDemoMode, isTrue);
      expect(archResult.provider, 'local-resume-snapshot');
      expect(archResult.sessionId, isNotEmpty);
      expect(archResult.reply, contains('sp_svc_resume'));
      expect(archResult.toolsUsed, contains('queryResumeBundle'));

      final contactResult = await repository.ask(
        message: '如何联系面试或查看 github？',
        sessionId: archResult.sessionId,
      );
      expect(contactResult.isDemoMode, isTrue);
      expect(contactResult.sessionId, archResult.sessionId);
      expect(contactResult.reply, contains(DemoResumeData.profile.email));
      expect(contactResult.toolsUsed, contains('queryContactProfile'));
    });
  });
}
