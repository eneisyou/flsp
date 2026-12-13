// =============================================================================
// 【文件定位】da_pkg_common 纯 Dart 单元测试套件（da_pkg_common/test/da_pkg_common_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试金字塔最底层（纯 Dart 单元测试，不启动 Flutter 图形引擎，几百毫秒跑完）。
// - 【作用与原理】
//   集中验证纯 Dart 数据层的所有关键行为：
//   1. `ApiException` 的文字格式化（`@useResult`）、按值比较与测试专用模拟方法（`@visibleForTesting`）；
//   2. `local/demo_resume_data.dart` 中本地演示数据的完整性，防止路由演示用的 slug 丢失；
//   3. Freezed 3 与 `json_serializable` 的蛇形 JSON 往返转换以及泛型 `ApiResponse<T>` 解包；
//   4. `ResumeRepository`、`VisitorRepository`、`TwinRepository` 在后端正常与后端断网两种情况下的真实表现。
// - 【调用链路】
//   通过包的总出口 `package:da_pkg_common/da_pkg_common.dart` 导入被测代码（同时顺便验证了导出清单没有遗漏）；
//   在 `da_pkg_common/` 目录下执行 `dart test` 即可运行，同时被 `.github/workflows/ci.yaml` 自动执行。
// =============================================================================

import 'dart:convert';
import 'dart:typed_data';

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:dio/dio.dart';
import 'package:test/test.dart';

// 【分区】测试专用模拟网络适配器（免真实后端即可测试完整 HTTP 解包与断网切换）

/// 轻量测试替身适配器：拦截 Dio 发出的每一个 HTTP 请求，直接交给测试回调返回固定 JSON 或模拟断网异常。
///
/// 【作用与原理】通过把本类挂到 `dio.httpClientAdapter` 再传入 `FlspApiClient(dio: dio)`，
/// 我们不需要引入额外的 Mock 库，也不需要启动真实后端服务，就能端到端验证请求路径、JSON 解析和异常切换逻辑。
class _StubHttpClientAdapter implements HttpClientAdapter {
  _StubHttpClientAdapter(this._handler);

  final Future<ResponseBody> Function(RequestOptions options) _handler;

  // 【注解】@override（Dart 内置注解）：覆写 Dio 的 `HttpClientAdapter.fetch`，把实际发网动作替换成测试回调函数。
  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) => _handler(options);

  // 【注解】@override（Dart 内置注解）：覆写适配器关闭方法；这个内存替身没有真正打开系统 Socket，因此无需额外清理。
  @override
  void close({bool force = false}) {}
}

/// 辅助函数：把业务数据按后端 `ApiResponse.ok` 的真实 JSON 格式包成 HTTP 200 响应体，供在线测试复用。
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

/// 辅助函数：构造一个永远抛出“连接被拒绝”异常的 `FlspApiClient`，用来测试后端未启动时仓储层能否平稳切到本地演示数据。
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

/// 单元测试主入口，共包含 6 个测试分组。
void main() {
  // 【分区】测试组 1：统一异常类 `ApiException`（验证常量构造、提示格式化、按值相等与测试专用工厂）
  group('ApiException', () {
    test('formats user-friendly message and supports value equality', () {
      // 验证带有 `@immutable` 的异常类支持编译期 `const` 构造。
      const error = ApiException(
        code: 404,
        message: '项目不存在',
        traceId: 'trace-abc',
        statusCode: 404,
      );
      // 必须接收并断言 `@useResult` 方法的返回值，验证输出格式符合 `[错误码] 中文提示`。
      expect(error.toUserFriendlyMessage(), '[404] 项目不存在');
      // 验证覆写后的 `==` 与 `hashCode` 按四个字段的实际值判断相等。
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
      // 在 `test/` 目录里调用带 `@visibleForTesting` 的模拟工厂是合法的；如果在 `lib/` 正式代码里误用会被分析器拦截。
      final mockError = ApiException.mockServerError();
      expect(mockError.code, 500);
      expect(mockError.statusCode, 500);
      expect(mockError.traceId, isNotNull);
    });
  });

  // 【分区】测试组 2：本地离线演示数据 `DemoResumeData`（防止本地演示条目数量和关键路由标识被误删）
  group('DemoResumeData', () {
    test('matches backend seed data integrity', () {
      const bundle = DemoResumeData.bundle;
      expect(bundle.profile.fullName, 'Eneisyou');
      expect(bundle.profile.openToWork, isTrue);
      expect(bundle.experiences.length, 3);
      expect(bundle.skills.length, 4);
      expect(bundle.projects.length, 3);
      expect(DemoResumeData.analytics.categoryStats.length, 3);
      // 确保 3 个核心项目的 `slug` 全部存在，保证离线打开 `/projects/:slug` 详情页时不会找不到项目。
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

  // 【分区】测试组 3：零反射 JSON 双向转换与泛型 `ApiResponse<T>` 解包测试
  group('JSON serialization & ApiResponse', () {
    test(
      'round-trips ProjectDto with snake_case keys matching Java contracts',
      () {
        // 模拟后端单体简历模块返回的蛇形命名 JSON 数据。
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

        // 第一步：验证 `fromJson` 能把蛇形 JSON 字段正确读进 Dart 驼峰属性。
        final dto = ProjectDto.fromJson(json);
        expect(dto.slug, 'flsp-monorepo');
        expect(dto.techStack, <String>['Java 25', 'Flutter Web']);
        expect(dto.highlight, isTrue);

        // 第二步：验证再调用 `toJson()` 能无损还原成同样的蛇形字段名，防止提交给后端时丢字段。
        final encoded = dto.toJson();
        expect(encoded['tech_stack'], <String>['Java 25', 'Flutter Web']);
        expect(encoded['display_order'], 1);
        expect(encoded['repo_url'], 'https://github.com/eneisyou/flsp');
      },
    );

    test(
      'parses ResumeAnalyticsDto matching backend MyBatis GROUP BY payload',
      () {
        // 模拟后端 `/api/v1/resume/analytics` 返回的分组统计 JSON。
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

        final analytics = ResumeAnalyticsDto.fromJson(payload);
        expect(analytics.totalSkills, 4);
        expect(analytics.highlightedProjects, 2);
        expect(analytics.categoryStats.single.category, 'Java / Spring');
        expect(analytics.categoryStats.single.avgProficiency, 90.0);
      },
    );

    test('parses generic ApiResponse<TwinChatResponseDto>', () {
      // 模拟后端数字分身服务经 `ApiResponse.ok(...)` 包装后的完整 JSON。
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

      // 验证 `genericArgumentFactories: true` 生成的泛型解析回调能正确还原外层状态和内层 `TwinChatResponseDto`。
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

  // 【分区】测试组 4：`ResumeRepository`（验证在线并发拉取与断网切换本地演示数据）
  group('ResumeRepository', () {
    test(
      'loads remote bundle and analytics in parallel when backend is healthy',
      () async {
        final remoteBundle = DemoResumeData.bundle.copyWith(
          profile: DemoResumeData.profile.copyWith(
            fullName: 'Remote Architect',
          ),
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
      },
    );

    test('falls back to DemoResumeData when backend is unreachable', () async {
      final repository = ResumeRepository(_buildOfflineApiClient());
      final result = await repository.loadResumeSnapshot();

      expect(result.isDemoMode, isTrue);
      expect(result.bundle, equals(DemoResumeData.bundle));
      expect(result.analytics, equals(DemoResumeData.analytics));
      expect(result.notice, isNotNull);
    });
  });

  // 【分区】测试组 5：`VisitorRepository`（验证在线数据合并、点赞校准以及断网本地回退）
  group('VisitorRepository', () {
    test(
      'loads remote visitor messages and merges project stats when online',
      () async {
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
          if (options.path.endsWith(
                '/api/v1/visitor/stats/flsp-monorepo/like',
              ) &&
              options.method == 'POST') {
            return _okEnvelopeResponse(
              remoteStat.copyWith(likeCount: 257).toJson(),
            );
          }
          if (options.path.endsWith('/api/v1/visitor/messages') &&
              options.method == 'POST') {
            return _okEnvelopeResponse(remoteMessage.toJson());
          }
          throw StateError(
            'Unexpected request: ${options.method} ${options.path}',
          );
        });

        final repository = VisitorRepository(FlspApiClient(dio: dio));

        final initial = await repository.loadInitialData();
        expect(initial.isDemoMode, isFalse);
        expect(initial.messages, hasLength(1));
        expect(initial.messages.first.visitorName, 'Mina Takahashi');
        // 后端返回了 `flsp-monorepo` 的真实点赞数 256，而后端未返回的 `digital-twin-engine` 依然保留本地默认基数 96。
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
        expect(
          submitted.feedbackMessage,
          VisitorRepository.remoteSubmitFeedback,
        );
      },
    );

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
        content: '离线模式下测试留言提交降级逻辑。',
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

  // 【分区】测试组 6：`TwinRepository`（验证在线 Spring AI 回复与断网本地关键词回答）
  group('TwinRepository', () {
    test(
      'returns remote Spring AI answer and preserves sessionId when online',
      () async {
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
          throw StateError(
            'Unexpected request: ${options.method} ${options.path}',
          );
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
      },
    );

    test(
      'returns intelligent local demo reply for matched keywords when offline',
      () async {
        final repository = TwinRepository(
          _buildOfflineApiClient(),
          offlineThinkingDelay: Duration.zero,
        );

        final archResult = await repository.ask(message: '介绍一下 flsp 项目的架构亮点');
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
      },
    );
  });
}
