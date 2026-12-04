// =============================================================================
// 【文件定位】五个领域业务用例单元测试（fl_app_client_bloc/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 领域用例单元测试（test/）。
// - 【作用与原理】
//   逐个验证 `lib/domain/usecases/` 目录下的全部 5 个业务用例：
//   1. `LoadResumeOverviewUseCase`：验证技能按熟练度降序与名称升序排列、履历按 `displayOrder` 升序排列，
//      以及以 `'全部'` 开头的去重分类列表；
//   2. `FilterSkillsByCategoryUseCase`：验证 `null`、空字符串、`'全部'` 与指定分类名的筛选和排序行为；
//   3. `SubmitVisitorInquiryUseCase`：验证称呼为空与内容为空时的拦截、不调用仓储，以及合法提交时的空白清理
//      与 `messageType` 规范化；
//   4. `ToggleProjectLikeUseCase`：验证本地乐观点赞加一计算（含已有条目与新增条目）以及向仓储同步计数；
//   5. `AskDigitalTwinUseCase`：验证空白问题返回 `null`、正常问题构造用户气泡，以及单轮问答结果转换。
// - 【依赖来源】
//   使用 `mocktail` 模拟 `da_pkg_common` 中的三大仓储接口，不依赖网络也不启动 Flutter 渲染引擎。
// - 【调用链路】
//   运行 `flutter test` 时由测试框架自动发现并执行本文件里的 5 组测试用例。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_bloc/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/toggle_project_like_use_case.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身定义

/// 简历数据仓储的模拟替身，用于在纯单元测试里返回可控的乱序测试数据。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储的模拟替身，用于验证留言提交入参清理与点赞同步调用。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的模拟替身，用于模拟单轮问答返回而不触发网络请求。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五个领域用例单元测试套件

void main() {
  setUpAll(() {
    // 注册 `mocktail` 在 `any()` 或 `captureAny()` 匹配时需要的自定义类型兜底对象。
    registerFallbackValue(
      const ProjectLikeStatsDto(projectSlug: 'fallback-project'),
    );
    registerFallbackValue(
      const SubmitVisitorMessageRequest(
        visitorName: 'Fallback Visitor',
        content: 'Fallback content',
      ),
    );
  });

  group('LoadResumeOverviewUseCase', () {
    test(
      'sorts skills by proficiency desc then name asc, sorts experiences by displayOrder asc, and deduplicates categories',
      () async {
        final resumeRepository = _MockResumeRepository();
        final unsortedBundle = ResumeBundleDto(
          profile: DemoResumeData.profile,
          skills: const <SkillDto>[
            SkillDto(
              id: 1,
              category: 'Flutter / Dart',
              name: 'Riverpod',
              proficiency: 90,
            ),
            SkillDto(
              id: 2,
              category: 'Java / Spring',
              name: 'Spring Boot 4',
              proficiency: 95,
            ),
            SkillDto(
              id: 3,
              category: 'Flutter / Dart',
              name: 'Bloc',
              proficiency: 90,
            ),
            SkillDto(
              id: 4,
              category: 'Java / Spring',
              name: 'Java 25',
              proficiency: 95,
            ),
          ],
          experiences: const <ExperienceDto>[
            ExperienceDto(
              id: 2,
              period: '2024 - 2026',
              organization: 'Org B',
              role: 'Architect',
              displayOrder: 20,
            ),
            ExperienceDto(
              id: 1,
              period: '2021 - 2024',
              organization: 'Org A',
              role: 'Engineer',
              displayOrder: 5,
            ),
          ],
          projects: DemoResumeData.projects,
        );

        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => ResumeLoadResult(
            bundle: unsortedBundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: true,
            notice: ResumeRepository.demoFallbackNotice,
          ),
        );

        final useCase = LoadResumeOverviewUseCase(resumeRepository);
        final overview = await useCase();

        expect(
          overview.bundle.skills.map((s) => s.name).toList(),
          equals(<String>['Java 25', 'Spring Boot 4', 'Bloc', 'Riverpod']),
        );
        expect(
          overview.bundle.experiences.map((e) => e.id).toList(),
          equals(<int>[1, 2]),
        );
        expect(
          overview.skillCategories,
          equals(<String>['全部', 'Java / Spring', 'Flutter / Dart']),
        );
        expect(overview.isDemoMode, isTrue);
        expect(overview.notice, ResumeRepository.demoFallbackNotice);
      },
    );
  });

  group('FilterSkillsByCategoryUseCase', () {
    const useCase = FilterSkillsByCategoryUseCase();
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: 'Backend', name: 'Spring', proficiency: 90),
      SkillDto(id: 2, category: 'Frontend', name: 'Flutter', proficiency: 95),
      SkillDto(id: 3, category: 'Backend', name: 'Java', proficiency: 90),
    ];

    test('returns all skills sorted when category is null, blank, or 全部', () {
      final fromNull = useCase(
        allSkills: sampleSkills,
        selectedCategory: null,
      );
      final fromBlank = useCase(
        allSkills: sampleSkills,
        selectedCategory: '   ',
      );
      final fromAll = useCase(allSkills: sampleSkills, selectedCategory: '全部');

      const expectedNames = <String>['Flutter', 'Java', 'Spring'];
      expect(fromNull.map((s) => s.name).toList(), equals(expectedNames));
      expect(fromBlank.map((s) => s.name).toList(), equals(expectedNames));
      expect(fromAll.map((s) => s.name).toList(), equals(expectedNames));
    });

    test(
      'filters skills by trimmed category and preserves deterministic sorting',
      () {
        final result = useCase(
          allSkills: sampleSkills,
          selectedCategory: '  Backend  ',
        );

        expect(
          result.map((s) => s.name).toList(),
          equals(<String>['Java', 'Spring']),
        );
        expect(() => result.add(sampleSkills.first), throwsUnsupportedError);
      },
    );
  });

  group('SubmitVisitorInquiryUseCase', () {
    test('rejects blank visitorName without calling repository', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);

      final outcome = await useCase(
        const SubmitVisitorMessageRequest(
          visitorName: '   ',
          content: '想约一次技术面试',
        ),
      );

      expect(outcome.isValid, isFalse);
      expect(outcome.submission, isNull);
      expect(
        outcome.feedbackMessage,
        SubmitVisitorInquiryUseCase.missingVisitorNameMessage,
      );
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test('rejects blank content without calling repository', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);

      final outcome = await useCase(
        const SubmitVisitorMessageRequest(visitorName: 'Alice', content: '   '),
      );

      expect(outcome.isValid, isFalse);
      expect(outcome.submission, isNull);
      expect(
        outcome.feedbackMessage,
        SubmitVisitorInquiryUseCase.missingContentMessage,
      );
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test(
      'trims fields, normalizes messageType, and delegates valid submission to repository',
      () async {
        final visitorRepository = _MockVisitorRepository();
        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        final createdMessage = VisitorMessageDto(
          id: 101,
          visitorName: 'Alice',
          company: 'TechCorp',
          messageType: 'GUESTBOOK',
          content: '很喜欢这套双栈架构！',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );

        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (_) async => VisitorSubmitResult(
            message: createdMessage,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );

        final outcome = await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: '  Alice  ',
            company: '  TechCorp ',
            role: '   ',
            contact: '   ',
            messageType: 'guestbook',
            content: '  很喜欢这套双栈架构！  ',
          ),
        );

        expect(outcome.isValid, isTrue);
        expect(outcome.submission?.message, equals(createdMessage));
        expect(outcome.feedbackMessage, VisitorRepository.remoteSubmitFeedback);

        final captured =
            verify(
                  () => visitorRepository.submitMessageDetailed(captureAny()),
                ).captured.single
                as SubmitVisitorMessageRequest;
        expect(captured.visitorName, 'Alice');
        expect(captured.company, 'TechCorp');
        expect(captured.role, isNull);
        expect(captured.contact, isNull);
        expect(captured.messageType, 'GUESTBOOK');
        expect(captured.content, '很喜欢这套双栈架构！');
      },
    );
  });

  group('ToggleProjectLikeUseCase', () {
    test(
      'builds optimistic incremented stats for both existing and new slugs',
      () {
        final visitorRepository = _MockVisitorRepository();
        final useCase = ToggleProjectLikeUseCase(visitorRepository);
        final existingMap = <String, ProjectLikeStatsDto>{
          'flsp-monorepo': const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 10,
            viewCount: 88,
          ),
        };

        final updatedExisting = useCase.buildOptimisticStats(
          slug: 'flsp-monorepo',
          currentStats: existingMap,
        );
        final createdNew = useCase.buildOptimisticStats(
          slug: 'new-project',
          currentStats: existingMap,
        );

        expect(updatedExisting.likeCount, 11);
        expect(updatedExisting.viewCount, 88);
        expect(createdNew.projectSlug, 'new-project');
        expect(createdNew.likeCount, 1);
      },
    );

    test(
      'syncWithServer passes optimistic stats as fallback to VisitorRepository',
      () async {
        final visitorRepository = _MockVisitorRepository();
        final useCase = ToggleProjectLikeUseCase(visitorRepository);
        const optimistic = ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 11,
        );
        const serverStats = ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 15,
          viewCount: 120,
        );

        when(
          () => visitorRepository.likeProject(
            'flsp-monorepo',
            fallback: optimistic,
          ),
        ).thenAnswer((_) async => serverStats);

        final synced = await useCase.syncWithServer(
          slug: 'flsp-monorepo',
          optimisticStats: optimistic,
        );

        expect(synced, equals(serverStats));
        verify(
          () => visitorRepository.likeProject(
            'flsp-monorepo',
            fallback: optimistic,
          ),
        ).called(1);
      },
    );
  });

  group('AskDigitalTwinUseCase', () {
    test('returns null for blank question and builds trimmed user entry', () {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);
      final fixedTime = DateTime(2026, 12, 4, 12, 0);

      expect(useCase.buildUserEntry('   '), isNull);

      final entry = useCase.buildUserEntry(
        '  介绍一下 flsp 架构？  ',
        now: fixedTime,
      );
      expect(entry, isNotNull);
      expect(entry!.id, 'u-${fixedTime.microsecondsSinceEpoch}');
      expect(entry.isUser, isTrue);
      expect(entry.content, '介绍一下 flsp 架构？');
      expect(entry.timestamp, fixedTime);
    });

    test('fetches assistant turn and maps reply result accurately', () async {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);

      when(
        () => twinRepository.ask(message: 'Java 25 实践？', sessionId: 'sess-1'),
      ).thenAnswer(
        (_) async => const TwinReplyResult(
          reply: '已在微服务中落地虚拟线程与 ScopedValue。',
          sessionId: 'sess-1',
          provider: 'spring-ai-2.0',
          suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
          isDemoMode: false,
          toolsUsed: <String>['querySkillsMatrix'],
        ),
      );

      final turn = await useCase.fetchAssistantTurn(
        question: '  Java 25 实践？ ',
        sessionId: 'sess-1',
      );

      expect(turn.assistantEntry.isUser, isFalse);
      expect(turn.assistantEntry.content, '已在微服务中落地虚拟线程与 ScopedValue。');
      expect(turn.assistantEntry.toolsUsed, equals(<String>['querySkillsMatrix']));
      expect(turn.sessionId, 'sess-1');
      expect(turn.isDemoMode, isFalse);
      expect(
        turn.suggestedQuestions,
        equals(TwinRepository.defaultSuggestedQuestions),
      );
    });
  });
}
