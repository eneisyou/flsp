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

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:test/test.dart';

/// 单元测试总入口：按领域划分为 `ApiException`、`DemoResumeData` 与 `JSON serialization & ApiResponse` 三组。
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
}
