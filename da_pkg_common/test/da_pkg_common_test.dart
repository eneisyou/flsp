// =============================================================================
// 【文件定位】da_pkg_common 纯 Dart 单元测试套件（da_pkg_common/test/da_pkg_common_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试金字塔最底层（纯 Dart 单元测试，不启动 Flutter 图形引擎，几百毫秒内跑完）。
// - 【作用与原理】
//   集中验收纯 Dart 共享数据层的 6 组核心行为：
//   1. `ApiException` 的 `@useResult` 格式化输出、值语义相等与 `@visibleForTesting` 测试工厂；
//   2. `local/demo_resume_data.dart` 中离线演示数据集的完整性，确保 `/projects/:slug` 演示标识不缺失；
//   3. Freezed 3 与 `json_serializable` 的蛇形 JSON 往返转换以及泛型 `ApiResponse<T>` 解包；
//   4. `ResumeRepository` 在线并发拉取与断网本地回退；
//   5. `VisitorRepository` 在线合并统计、点赞校准、留言提交与断网回退；
//   6. `TwinRepository` 在线 Spring AI 应答与离线关键词应答。
// - 【调用链路】
//   * 经包总出口 `package:da_pkg_common/da_pkg_common.dart` 导入被测类型（同步校验导出清单无遗漏）；
//   * 在 `da_pkg_common/` 目录执行 `dart test`，并由 `.github/workflows/put.yaml` 自动作为 PUT 门禁执行。
// =============================================================================

// 导入 dart:convert 将测试用 Dart Map 编码为标准 JSON 字符串
import 'dart:convert';
// 导入 dart:typed_data 提供 HttpClientAdapter.fetch 签名所需的 Uint8List 类型
import 'dart:typed_data';

// 经包唯一公开入口导入全部待测数据层符号
import 'package:da_pkg_common/da_pkg_common.dart';
// 导入 Dio 核心类型，用于构造挂接自定义内存适配器的客户端
import 'package:dio/dio.dart';
// 导入纯 Dart test 单元测试框架
import 'package:test/test.dart';

// 【分区】一、测试专用内存网络适配器与响应辅助构造器（零真实网络依赖）

/// 轻量测试替身适配器：拦截 Dio 发出的所有 HTTP 请求并直接转交给测试回调返回固定 JSON 或抛出断网异常。
///
/// 【作用与原理】将该适配器挂到 `dio.httpClientAdapter` 再传入 `FlspApiClient(dio: dio)`，
/// 无需额外 Mock 框架也无需启动后端单体，就能完整测试 URL 拼接、外层信封解包和异常翻译。
class _StubHttpClientAdapter implements HttpClientAdapter {
  /// 创建测试适配器实例（形参 [_handler] 为每条测试用例自定义的请求响应回调函数）。
  _StubHttpClientAdapter(
    // 形参 _handler：接收 Dio RequestOptions 并返回伪造 ResponseBody 或抛出 DioException 的回调
    this._handler,
  );

  /// 测试用例传入的请求拦截处理闭包。
  final Future<ResponseBody> Function(RequestOptions options) _handler;

  // 【注解】@override（来自 dart:core）：覆写 Dio HttpClientAdapter.fetch，用内存回调替代真实网络 Socket 发送。
  @override
  Future<ResponseBody> fetch(
    // 形参 options：本次 Dio 请求的完整配置（包含 method、path、headers、data 等）
    RequestOptions options,
    // 形参 requestStream：请求体字节流（本桩适配器直接读 options，不消费流）
    Stream<Uint8List>? requestStream,
    // 形参 cancelFuture：取消请求信号 Future（单测不模拟取消）
    Future<void>? cancelFuture,
  ) => _handler(options);

  // 【注解】@override（来自 dart:core）：覆写适配器资源释放方法；内存替身未持有真实 Socket 无需额外清理。
  @override
  void close({
    // 形参 force：是否强制关闭活跃连接（内存替身忽略该标志）
    bool force = false,
  }) {}
}

/// 辅助函数：将任意业务数据按后端 `ApiResponse.ok` 格式包装为 HTTP 200 JSON 响应体。
///
/// 参数说明：
/// - [data]：放入响应信封 `data` 字段的可 JSON 编码对象（来自下方各在线测试用例）。
ResponseBody _okEnvelopeResponse(
  // 形参 data：业务载荷 Map 或 List，会被写入标准外层信封的 data 字段
  Object data,
) {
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

/// 辅助函数：构造一个每次请求都抛出 `DioExceptionType.connectionError` 的 [FlspApiClient]，
/// 专门验证后端未启动时三大仓储能否平稳切换至本地离线演示数据集。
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

/// 单元测试主入口，按模块组织为 6 个测试分组。
void main() {
  // 【分区】测试组 1：统一异常类 ApiException（验证常量构造、提示格式化、值相等与测试专用工厂）
  group('ApiException', () {
    test('formats user-friendly message and supports value equality', () {
      // 验证带有 @immutable 的异常类支持编译期 const 构造
      const error = ApiException(
        code: 404,
        message: '项目不存在',
        traceId: 'trace-abc',
        statusCode: 404,
      );
      // 接收并断言 @useResult 方法返回值符合 '[错误码] 中文提示'
      expect(error.toUserFriendlyMessage(), '[404] 项目不存在');
      // 验证覆写后的 == 与 hashCode 按 4 个字段的值判定相等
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
      // 在 test/ 目录调用带 @visibleForTesting 的工厂方法受静态分析器允许
      final mockError = ApiException.mockServerError();
      expect(mockError.code, 500);
      expect(mockError.statusCode, 500);
      expect(mockError.traceId, isNotNull);
    });
  });

  // 【分区】测试组 2：本地离线演示数据 DemoResumeData（保障基线数量与详情页演示 slug 完好）
  group('DemoResumeData', () {
    test('matches backend seed data integrity', () {
      const bundle = DemoResumeData.bundle;
      expect(bundle.profile.fullName, 'Eneisyou');
      expect(bundle.profile.openToWork, isTrue);
      expect(bundle.experiences.length, 3);
      expect(bundle.skills.length, 4);
      expect(bundle.projects.length, 3);
      expect(DemoResumeData.analytics.categoryStats.length, 3);
      // 确保 3 个核心作品路由标识完好，离线点击 /projects/:slug 不会找不到详情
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

  // 【分区】测试组 3：零反射 JSON 双向转换与泛型 ApiResponse<T> 解包验证
  group('JSON serialization & ApiResponse', () {
    test(
      'round-trips ProjectDto with snake_case keys matching Java contracts',
      () {
        // 模拟后端单体简历域输出的蛇形命名 JSON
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

        // 第 1 步：验证 fromJson 把蛇形键正确映射到 Dart 驼峰属性
        final dto = ProjectDto.fromJson(json);
        expect(dto.slug, 'flsp-monorepo');
        expect(dto.techStack, <String>['Java 25', 'Flutter Web']);
        expect(dto.highlight, isTrue);

        // 第 2 步：验证 toJson 无损还原为同等蛇形键名
        final encoded = dto.toJson();
        expect(encoded['tech_stack'], <String>['Java 25', 'Flutter Web']);
        expect(encoded['display_order'], 1);
        expect(encoded['repo_url'], 'https://github.com/eneisyou/flsp');
      },
    );

    test(
      'parses ResumeAnalyticsDto matching backend MyBatis GROUP BY payload',
      () {
        // 模拟后端 /api/v1/resume/analytics 返回的分类聚合 JSON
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
      // 模拟后端 AI 数字分身经 ApiResponse.ok 包装后的完整响应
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

      // 验证 genericArgumentFactories: true 生成的泛型解码回调能完整还原外层与内层对象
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

  // 【分区】测试组 4：ResumeRepository（在线并发拉取与断网本地回退）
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

  // 【分区】测试组 5：VisitorRepository（在线统计合并、点赞校准、提交与断网回退）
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
        // 远端返回了 flsp-monorepo 的 256 赞，未返回的 digital-twin-engine 保留本地默认基数 96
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

  // 【分区】测试组 6：TwinRepository（在线 Spring AI 应答与断网本地关键词回答）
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
