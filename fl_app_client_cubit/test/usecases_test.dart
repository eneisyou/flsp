// =============================================================================
// 【文件定位】五大业务用例纯单元测试套件（fl_app_client_cubit/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端单元测试层（test/），脱离 Flutter 组件树与状态管理框架直接验证 5 个领域用例的业务规则。
// - 【作用与原理】
//   使用 `mocktail` 模拟三大数据仓储，对 `lib/domain/usecases/` 下的全部 5 个业务用例逐一验证正常路径与边界条件：
//   1. `LoadResumeOverviewUseCase`：验证技能按熟练度降序+名称升序排序、履历按 `displayOrder` 升序排序、
//      分类列表以 `'全部'` 开头并去重保留出现顺序，以及离线模式标志和提示语完整保留；
//   2. `FilterSkillsByCategoryUseCase`：验证 `null`/空串/`'全部'` 返回全量排序技能，指定分类精确过滤，
//      且结果列表为不可修改集合；
//   3. `SubmitVisitorInquiryUseCase`：验证空白称呼与空白正文被本地拦截、可选字段首尾空白被清理成 `null`、
//      `messageType` 归一化为 `'INTERVIEW_INVITE'` 或 `'GUESTBOOK'` 后再调用仓储；
//   4. `ToggleProjectLikeUseCase`：验证已有项目和未记录项目的本地加一乐观计算，以及向后端同步时传入回退快照；
//   5. `AskDigitalTwinUseCase`：验证纯空白问题返回 `null`、有效问题生成规范用户气泡，以及单轮问答结果封装。
// - 【调用链路】
//   * 被测源码：`lib/domain/usecases/` 下的全部 5 个用例类；
//   * 模拟依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository`、`TwinRepository`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/toggle_project_like_use_case.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身类声明

/// 简历数据仓储的模拟替身，用于提供乱序技能和乱序履历以检验用例的排序规则。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客数据仓储的模拟替身，用于检验留言前置校验拦截和点赞同步参数传递。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的模拟替身，用于检验单轮问答入参与返回结果转换。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五大业务用例测试用例

void main() {
  setUpAll(() {
    registerFallbackValue(
      const ProjectLikeStatsDto(projectSlug: 'fallback-slug'),
    );
    registerFallbackValue(
      const SubmitVisitorMessageRequest(
        visitorName: 'Fallback',
        content: 'Fallback message',
      ),
    );
  });

  late _MockResumeRepository resumeRepository;
  late _MockVisitorRepository visitorRepository;
  late _MockTwinRepository twinRepository;

  setUp(() {
    resumeRepository = _MockResumeRepository();
    visitorRepository = _MockVisitorRepository();
    twinRepository = _MockTwinRepository();
  });

  group('LoadResumeOverviewUseCase', () {
    test('sorts skills by proficiency desc + name asc, sorts experiences, and extracts categories', () async {
      const unsortedSkills = <SkillDto>[
        SkillDto(id: 1, category: '前端', name: 'TypeScript', proficiency: 85),
        SkillDto(id: 2, category: '后端', name: 'Spring Boot', proficiency: 95),
        SkillDto(id: 3, category: '前端', name: 'Flutter', proficiency: 95),
        SkillDto(id: 4, category: '基础设施', name: 'Docker', proficiency: 85),
      ];
      const unsortedExperiences = <ExperienceDto>[
        ExperienceDto(
          id: 2,
          period: '2024 - 2026',
          organization: 'Org B',
          role: 'Tech Lead',
          displayOrder: 2,
        ),
        ExperienceDto(
          id: 1,
          period: '2021 - 2024',
          organization: 'Org A',
          role: 'Engineer',
          displayOrder: 1,
        ),
      ];
      final bundle = DemoResumeData.bundle.copyWith(
        skills: unsortedSkills,
        experiences: unsortedExperiences,
      );

      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (_) async => ResumeLoadResult(
          bundle: bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: true,
          notice: ResumeRepository.demoFallbackNotice,
        ),
      );

      final useCase = LoadResumeOverviewUseCase(resumeRepository);
      final result = await useCase();

      expect(
        result.bundle.skills.map((s) => s.name).toList(),
        equals(<String>['Flutter', 'Spring Boot', 'Docker', 'TypeScript']),
      );
      expect(
        result.bundle.experiences.map((e) => e.id).toList(),
        equals(<int>[1, 2]),
      );
      expect(
        result.skillCategories,
        equals(<String>['全部', '前端', '后端', '基础设施']),
      );
      expect(result.isDemoMode, isTrue);
      expect(result.notice, equals(ResumeRepository.demoFallbackNotice));
    });
  });

  group('FilterSkillsByCategoryUseCase', () {
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: '后端', name: 'PostgreSQL', proficiency: 90),
      SkillDto(id: 2, category: '后端', name: 'Java 25', proficiency: 95),
      SkillDto(id: 3, category: '前端', name: 'Dart', proficiency: 95),
      SkillDto(id: 4, category: '后端', name: 'MyBatis', proficiency: 90),
    ];
    const useCase = FilterSkillsByCategoryUseCase();

    test('returns all skills sorted when category is null, blank, or 全部', () {
      for (final category in <String?>[null, '', '   ', '全部', ' 全部 ']) {
        final filtered = useCase(
          allSkills: sampleSkills,
          selectedCategory: category,
        );
        expect(
          filtered.map((s) => s.name).toList(),
          equals(<String>['Dart', 'Java 25', 'MyBatis', 'PostgreSQL']),
        );
      }
    });

    test(
      'filters exact category after trimming and returns unmodifiable list',
      () {
        final filtered = useCase(
          allSkills: sampleSkills,
          selectedCategory: ' 后端 ',
        );
        expect(
          filtered.map((s) => s.name).toList(),
          equals(<String>['Java 25', 'MyBatis', 'PostgreSQL']),
        );
        expect(() => filtered.add(sampleSkills.first), throwsUnsupportedError);
      },
    );
  });

  group('SubmitVisitorInquiryUseCase', () {
    test('rejects blank visitorName without calling repository', () async {
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
      final outcome = await useCase(
        const SubmitVisitorMessageRequest(
          visitorName: '   ',
          content: '想约个技术交流',
        ),
      );

      expect(outcome.isValid, isFalse);
      expect(outcome.submission, isNull);
      expect(
        outcome.feedbackMessage,
        equals(SubmitVisitorInquiryUseCase.emptyVisitorNameFeedback),
      );
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test('rejects blank content without calling repository', () async {
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
      final outcome = await useCase(
        const SubmitVisitorMessageRequest(visitorName: 'Alice', content: '   '),
      );

      expect(outcome.isValid, isFalse);
      expect(outcome.submission, isNull);
      expect(
        outcome.feedbackMessage,
        equals(SubmitVisitorInquiryUseCase.emptyContentFeedback),
      );
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test(
      'trims fields, normalizes messageType, and delegates to repository',
      () async {
        final created = VisitorMessageDto(
          id: 201,
          visitorName: 'Alice',
          company: 'Acme',
          messageType: 'GUESTBOOK',
          content: '很棒的双栈作品！',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );
        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (_) async => VisitorSubmitResult(
            message: created,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );

        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        final outcome = await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: '  Alice  ',
            company: ' Acme ',
            role: '   ',
            contact: '  ',
            messageType: 'unknown_type',
            content: '  很棒的双栈作品！  ',
          ),
        );

        expect(outcome.isValid, isTrue);
        expect(outcome.submission?.message, equals(created));
        expect(
          outcome.feedbackMessage,
          equals(VisitorRepository.remoteSubmitFeedback),
        );

        final captured =
            verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                    .captured
                    .single
                as SubmitVisitorMessageRequest;
        expect(captured.visitorName, equals('Alice'));
        expect(captured.company, equals('Acme'));
        expect(captured.role, isNull);
        expect(captured.contact, isNull);
        expect(captured.messageType, equals('GUESTBOOK'));
        expect(captured.content, equals('很棒的双栈作品！'));
      },
    );

    test(
      'preserves INTERVIEW_INVITE regardless of letter case or spaces',
      () async {
        final created = VisitorMessageDto(
          id: 202,
          visitorName: 'HR',
          messageType: 'INTERVIEW_INVITE',
          content: '诚邀参加一面',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );
        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (_) async => VisitorSubmitResult(
            message: created,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );

        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: 'HR',
            messageType: ' interview_invite ',
            content: '诚邀参加一面',
          ),
        );

        final captured =
            verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                    .captured
                    .single
                as SubmitVisitorMessageRequest;
        expect(captured.messageType, equals('INTERVIEW_INVITE'));
      },
    );
  });

  group('ToggleProjectLikeUseCase', () {
    test('builds optimistic stats for existing and missing slugs', () {
      final useCase = ToggleProjectLikeUseCase(visitorRepository);

      final existingStats = useCase.buildOptimisticStats(
        slug: 'flsp-monorepo',
        currentStats: const <String, ProjectLikeStatsDto>{
          'flsp-monorepo': ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 10,
            viewCount: 80,
          ),
        },
      );
      expect(existingStats.likeCount, equals(11));
      expect(existingStats.viewCount, equals(80));

      final freshStats = useCase.buildOptimisticStats(
        slug: 'new-project',
        currentStats: const <String, ProjectLikeStatsDto>{},
      );
      expect(freshStats.projectSlug, equals('new-project'));
      expect(freshStats.likeCount, equals(1));
      expect(freshStats.viewCount, equals(0));
    });

    test('syncs with server passing optimistic snapshot as fallback', () async {
      const optimistic = ProjectLikeStatsDto(
        projectSlug: 'flsp-monorepo',
        likeCount: 11,
        viewCount: 80,
      );
      const reconciled = ProjectLikeStatsDto(
        projectSlug: 'flsp-monorepo',
        likeCount: 15,
        viewCount: 92,
      );
      when(
        () => visitorRepository.likeProject(
          'flsp-monorepo',
          fallback: optimistic,
        ),
      ).thenAnswer((_) async => reconciled);

      final useCase = ToggleProjectLikeUseCase(visitorRepository);
      final actual = await useCase.syncWithServer(
        slug: 'flsp-monorepo',
        optimisticStats: optimistic,
      );

      expect(actual, equals(reconciled));
      verify(
        () => visitorRepository.likeProject(
          'flsp-monorepo',
          fallback: optimistic,
        ),
      ).called(1);
    });
  });

  group('AskDigitalTwinUseCase', () {
    test(
      'returns null for blank question and builds trimmed user entry otherwise',
      () {
        final useCase = AskDigitalTwinUseCase(twinRepository);
        expect(useCase.buildUserEntry('   '), isNull);

        final fixedTime = DateTime.utc(2026, 12, 4, 12, 0, 0);
        final entry = useCase.buildUserEntry('  你好架构师  ', now: fixedTime);
        expect(entry, isNotNull);
        expect(entry!.id, equals('u-${fixedTime.microsecondsSinceEpoch}'));
        expect(entry.isUser, isTrue);
        expect(entry.content, equals('你好架构师'));
        expect(entry.timestamp, equals(fixedTime));
      },
    );

    test(
      'fetches assistant turn and converts repository reply into TwinReplyTurn',
      () async {
        when(
          () => twinRepository.ask(message: '介绍一下架构亮点', sessionId: 'sess-42'),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
            reply: '前后端双栈控制变量设计。',
            sessionId: 'sess-42',
            provider: 'spring-ai-2.0',
            suggestedQuestions: <String>['下一个问题？'],
            isDemoMode: false,
            toolsUsed: <String>['queryResumeBundle'],
          ),
        );

        final useCase = AskDigitalTwinUseCase(twinRepository);
        final turn = await useCase.fetchAssistantTurn(
          question: '介绍一下架构亮点',
          sessionId: 'sess-42',
        );

        expect(turn.assistantEntry.isUser, isFalse);
        expect(turn.assistantEntry.content, equals('前后端双栈控制变量设计。'));
        expect(
          turn.assistantEntry.toolsUsed,
          equals(<String>['queryResumeBundle']),
        );
        expect(turn.suggestedQuestions, equals(<String>['下一个问题？']));
        expect(turn.sessionId, equals('sess-42'));
        expect(turn.isDemoMode, isFalse);
      },
    );
  });
}
