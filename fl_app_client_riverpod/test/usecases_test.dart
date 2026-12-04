// =============================================================================
// 【文件定位】五大业务用例纯 Dart 单元测试套件（fl_app_client_riverpod/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> Domain 业务用例单元测试（test/）。
// - 【作用与原理】
//   在不启动 Flutter 界面树和 Riverpod 容器的前提下，逐一验证 `lib/domain/usecases/` 下的 5 个纯 Dart 业务用例：
//   1. `LoadResumeOverviewUseCase`：技能按熟练度降序与名称升序排序、履历按 `displayOrder` 升序排序、
//      提取以 `'全部'` 开头的去重技能分类清单，且不修改仓储返回的原始列表；
//   2. `FilterSkillsByCategoryUseCase`：`null` / 空白 / `'全部'` 显示全部并排序，具体分类精确过滤并排序；
//   3. `SubmitVisitorInquiryUseCase`：称呼或正文缺失时本地拦下且不调仓储，合法输入去空白、空可选字段转 `null`
//      并规范化 `messageType` 后提交；
//   4. `ToggleProjectLikeUseCase`：同步计算加一乐观计数（含新项目从 0 到 1）并异步同步后端统计；
//   5. `AskDigitalTwinUseCase`：空白提问返回 `null`、合法提问构造带时间戳的用户气泡，并把仓储回复打包成 `TwinReplyTurn`。
// - 【调用链路】
//   * 被测源码：`lib/domain/usecases/` 下的 5 个业务用例类；
//   * 替身依赖：使用 `mocktail` 模拟 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/toggle_project_like_use_case.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储测试替身类

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五大业务用例单元测试

void main() {
  setUpAll(() {
    // 为 `mocktail` 注册自定义不可变模型的默认匹配对象，支持 `any()` 强类型打桩。
    registerFallbackValue(
      const ProjectLikeStatsDto(projectSlug: 'fallback-slug'),
    );
    registerFallbackValue(
      const SubmitVisitorMessageRequest(
        visitorName: 'Fallback',
        content: 'Fallback content',
      ),
    );
  });

  group('LoadResumeOverviewUseCase', () {
    test(
      'sorts skills by proficiency desc then name asc, sorts experiences by displayOrder asc, and deduplicates categories',
      () async {
        final resumeRepository = _MockResumeRepository();
        const unsortedSkills = <SkillDto>[
          SkillDto(id: 1, category: '前端', name: 'Riverpod', proficiency: 90),
          SkillDto(id: 2, category: '后端', name: 'Spring Boot', proficiency: 95),
          SkillDto(id: 3, category: '前端', name: 'dart', proficiency: 90),
          SkillDto(id: 4, category: '后端', name: 'Java 25', proficiency: 95),
          SkillDto(id: 5, category: '基础设施', name: 'Docker', proficiency: 85),
        ];
        const unsortedExperiences = <ExperienceDto>[
          ExperienceDto(
            id: 2,
            period: '2024 - 2026',
            organization: 'Second Org',
            role: 'Lead',
            displayOrder: 20,
          ),
          ExperienceDto(
            id: 1,
            period: '2022 - 2024',
            organization: 'First Org',
            role: 'Engineer',
            displayOrder: 10,
          ),
        ];
        final rawBundle = ResumeBundleDto(
          profile: DemoResumeData.profile,
          experiences: List<ExperienceDto>.unmodifiable(unsortedExperiences),
          skills: List<SkillDto>.unmodifiable(unsortedSkills),
          projects: DemoResumeData.projects,
        );
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => ResumeLoadResult(
            bundle: rawBundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: true,
            notice: ResumeRepository.demoFallbackNotice,
          ),
        );

        final useCase = LoadResumeOverviewUseCase(resumeRepository);
        final overview = await useCase();

        // 验证技能排序：先按熟练度从高到低，再按名称忽略大小写升序。
        expect(
          overview.bundle.skills.map((skill) => skill.name).toList(),
          <String>['Java 25', 'Spring Boot', 'dart', 'Riverpod', 'Docker'],
        );
        // 验证履历按 `displayOrder` 从小到大排列。
        expect(
          overview.bundle.experiences.map((exp) => exp.id).toList(),
          <int>[1, 2],
        );
        // 验证分类列表以 `'全部'` 开头并按排序后首次出现顺序去重。
        expect(overview.skillCategories, <String>['全部', '后端', '前端', '基础设施']);
        expect(overview.isDemoMode, isTrue);
        expect(overview.notice, ResumeRepository.demoFallbackNotice);
        expect(
          () => overview.skillCategories.add('非法写入'),
          throwsUnsupportedError,
        );
      },
    );
  });

  group('FilterSkillsByCategoryUseCase', () {
    const useCase = FilterSkillsByCategoryUseCase();
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: '前端', name: 'Flutter', proficiency: 92),
      SkillDto(id: 2, category: '后端', name: 'Spring', proficiency: 95),
      SkillDto(id: 3, category: '前端', name: 'Dart', proficiency: 92),
      SkillDto(id: 4, category: 'AI', name: 'Spring AI', proficiency: 88),
    ];

    test('returns all sorted skills for null, blank, and 全部', () {
      for (final category in <String?>[null, '', '   ', '全部', ' 全部 ']) {
        final result = useCase(
          allSkills: sampleSkills,
          selectedCategory: category,
        );
        expect(
          result.map((skill) => skill.name).toList(),
          <String>['Spring', 'Dart', 'Flutter', 'Spring AI'],
        );
        expect(() => result.add(sampleSkills.first), throwsUnsupportedError);
      }
    });

    test('filters exact trimmed category and sorts matching skills', () {
      final result = useCase(
        allSkills: sampleSkills,
        selectedCategory: ' 前端 ',
      );
      expect(result.map((skill) => skill.name).toList(), <String>[
        'Dart',
        'Flutter',
      ]);
    });
  });

  group('SubmitVisitorInquiryUseCase', () {
    test(
      'rejects missing visitorName or missing content without calling repository',
      () async {
        final visitorRepository = _MockVisitorRepository();
        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);

        final missingNameOutcome = await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: '   ',
            content: '很期待进一步面试沟通。',
          ),
        );
        expect(missingNameOutcome.isValid, isFalse);
        expect(missingNameOutcome.submission, isNull);
        expect(
          missingNameOutcome.feedbackMessage,
          '请填写您的称呼后再提交留言。',
        );

        final missingContentOutcome = await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: 'Alice',
            content: '   ',
          ),
        );
        expect(missingContentOutcome.isValid, isFalse);
        expect(missingContentOutcome.submission, isNull);
        expect(
          missingContentOutcome.feedbackMessage,
          '请填写留言或面试邀约内容后再提交。',
        );

        verifyNever(() => visitorRepository.submitMessageDetailed(any()));
      },
    );

    test(
      'trims fields, converts blank optional fields to null, normalizes messageType, and delegates to repository',
      () async {
        final visitorRepository = _MockVisitorRepository();
        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        final savedMessage = VisitorMessageDto(
          id: 501,
          visitorName: 'Bob',
          company: 'CloudTech',
          messageType: 'GUESTBOOK',
          content: '架构对比非常清晰！',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );
        final expectedSubmission = VisitorSubmitResult(
          message: savedMessage,
          isDemoMode: false,
          feedbackMessage: VisitorRepository.remoteSubmitFeedback,
        );

        when(
          () => visitorRepository.submitMessageDetailed(any()),
        ).thenAnswer((_) async => expectedSubmission);

        final outcome = await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: '  Bob  ',
            company: '  CloudTech ',
            role: '   ',
            contact: '',
            messageType: ' custom_note ',
            content: '  架构对比非常清晰！  ',
          ),
        );

        expect(outcome.isValid, isTrue);
        expect(outcome.submission, expectedSubmission);
        expect(outcome.feedbackMessage, VisitorRepository.remoteSubmitFeedback);

        final captured =
            verify(
                  () => visitorRepository.submitMessageDetailed(captureAny()),
                ).captured.single
                as SubmitVisitorMessageRequest;
        expect(captured.visitorName, 'Bob');
        expect(captured.company, 'CloudTech');
        expect(captured.role, isNull);
        expect(captured.contact, isNull);
        expect(captured.messageType, 'GUESTBOOK');
        expect(captured.content, '架构对比非常清晰！');
      },
    );

    test('preserves INTERVIEW_INVITE regardless of surrounding spaces or case', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
      when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
        (_) async => const VisitorSubmitResult(
          message: VisitorMessageDto(
            id: 502,
            visitorName: 'HR',
            messageType: 'INTERVIEW_INVITE',
            content: '约一面',
          ),
          isDemoMode: false,
          feedbackMessage: VisitorRepository.remoteSubmitFeedback,
        ),
      );

      await useCase(
        const SubmitVisitorMessageRequest(
          visitorName: 'HR',
          contact: ' hr@example.com ',
          messageType: ' interview_invite ',
          content: '约一面',
        ),
      );

      final captured =
          verify(
                () => visitorRepository.submitMessageDetailed(captureAny()),
              ).captured.single
              as SubmitVisitorMessageRequest;
      expect(captured.messageType, 'INTERVIEW_INVITE');
      expect(captured.contact, 'hr@example.com');
    });
  });

  group('ToggleProjectLikeUseCase', () {
    test('builds optimistic stats from existing or absent slug and syncs with repository', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = ToggleProjectLikeUseCase(visitorRepository);

      // 项目尚无统计记录时，乐观计数从 0 加到 1。
      final fromAbsent = useCase.buildOptimisticStats(
        slug: 'new-project',
        currentStats: const <String, ProjectLikeStatsDto>{},
      );
      expect(fromAbsent.projectSlug, 'new-project');
      expect(fromAbsent.likeCount, 1);

      // 已有统计记录时，保留浏览量并仅把点赞数加一。
      final fromExisting = useCase.buildOptimisticStats(
        slug: 'flsp-monorepo',
        currentStats: const <String, ProjectLikeStatsDto>{
          'flsp-monorepo': ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 19,
            viewCount: 300,
          ),
        },
      );
      expect(fromExisting.likeCount, 20);
      expect(fromExisting.viewCount, 300);

      const serverSynced = ProjectLikeStatsDto(
        projectSlug: 'flsp-monorepo',
        likeCount: 25,
        viewCount: 305,
      );
      when(
        () => visitorRepository.likeProject(
          'flsp-monorepo',
          fallback: fromExisting,
        ),
      ).thenAnswer((_) async => serverSynced);

      final reconciled = await useCase.syncWithServer(
        slug: 'flsp-monorepo',
        optimisticStats: fromExisting,
      );
      expect(reconciled, serverSynced);
    });
  });

  group('AskDigitalTwinUseCase', () {
    test('returns null for blank questions and builds trimmed user entry with fixed timestamp', () {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);

      expect(useCase.buildUserEntry('   \n\t '), isNull);

      final fixedNow = DateTime(2026, 12, 4, 12, 30);
      final entry = useCase.buildUserEntry('  介绍一下 Riverpod 依赖图？ ', now: fixedNow);
      expect(entry, isNotNull);
      expect(entry!.id, 'u-${fixedNow.microsecondsSinceEpoch}');
      expect(entry.isUser, isTrue);
      expect(entry.content, '介绍一下 Riverpod 依赖图？');
      expect(entry.timestamp, fixedNow);
    });

    test('fetches assistant turn and maps TwinReplyResult into TwinReplyTurn', () async {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);

      when(
        () => twinRepository.ask(
          message: 'Riverpod 如何做 DI？',
          sessionId: 'sess-1',
        ),
      ).thenAnswer(
        (_) async => const TwinReplyResult(
          reply: '通过 @Riverpod(keepAlive: true) 直接声明依赖图。',
          sessionId: 'sess-1',
          provider: 'spring-ai-2.0',
          suggestedQuestions: <String>['如何单测？'],
          isDemoMode: false,
          toolsUsed: <String>['queryResumeBundle'],
        ),
      );

      final turn = await useCase.fetchAssistantTurn(
        question: 'Riverpod 如何做 DI？',
        sessionId: 'sess-1',
      );

      expect(turn.assistantEntry.isUser, isFalse);
      expect(
        turn.assistantEntry.content,
        '通过 @Riverpod(keepAlive: true) 直接声明依赖图。',
      );
      expect(turn.assistantEntry.toolsUsed, <String>['queryResumeBundle']);
      expect(turn.suggestedQuestions, <String>['如何单测？']);
      expect(turn.sessionId, 'sess-1');
      expect(turn.isDemoMode, isFalse);
    });
  });
}
