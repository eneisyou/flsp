// =============================================================================
// 【文件定位】五大业务用例纯 Dart 单元测试套件（fl_app_client_riverpod/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> Domain 业务用例单元测试（`test/`）。
// - 【作用与原理】
//   在不启动 Flutter 界面树和 Riverpod 容器的前提下，逐一验证 `fl_app_client_riverpod/lib/domain/usecases/`
//   下的 5 个纯 Dart 业务用例：
//   1. `LoadResumeOverviewUseCase`：技能按熟练度降序与名称升序排序、履历按 `displayOrder` 升序排序、
//      提取以 `'全部'` 开头的去重不可修改分类清单，且绝不改动仓储返回的原始列表；
//   2. `FilterSkillsByCategoryUseCase`：`null` / 空白 / `'全部'` 保留全部并排序，具体分类精确过滤并排序；
//   3. `SubmitVisitorInquiryUseCase`：称呼或正文为空时本地拦截且不调仓储，合法输入去空白、空可选字段转 `null`、
//      规范化 `messageType` 后委托仓储提交；
//   4. `ToggleProjectLikeUseCase`：同步计算加一乐观计数（含新项目从 0 到 1）并异步同步后端真实统计；
//   5. `AskDigitalTwinUseCase`：空白提问返回 `null`、合法提问构造带确定时间戳的用户气泡，并将仓储回复映射为 `TwinReplyTurn`。
// - 【调用链路】
//   * 本地离线验证：在 `fl_app_client_riverpod/` 目录下执行 `flutter test test/usecases_test.dart`；
//   * CI 质量门禁：由 `.github/workflows/put.yaml` 自动执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取仓储接口类型、DTO 模型与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入待测的 5 个 Domain 层业务用例源码。
import 'package:fl_app_client_riverpod/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_riverpod/domain/usecases/toggle_project_like_use_case.dart';
// 引入 Flutter 测试框架断言工具。
import 'package:flutter_test/flutter_test.dart';
// 引入免代码生成的 Mock 工具 `mocktail`，用于给三大仓储打桩并校验调用次数与入参。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储测试替身类

/// 简历数据仓储模拟替身，用于在纯单元测试中自由构造乱序输入与演示模式标志。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身，用于校验表单非法时零调用、合法时收到清理后的请求对象。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身，用于直接返回预设问答结果与工具列表。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五大业务用例单元测试

/// 五大 Domain 业务用例测试入口。
void main() {
  setUpAll(() {
    // 为 `mocktail` 注册自定义不可变参数类型的回退样本值，使 `any()` 与 `captureAny()` 满足 Dart 空安全要求。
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

  // 测试组 1：首屏简历总览排序与去重分类用例。
  group('LoadResumeOverviewUseCase', () {
    test('sorts skills by proficiency desc then name asc, sorts experiences by displayOrder asc, and deduplicates categories', () async {
      final resumeRepository = _MockResumeRepository();
      // 故意构造乱序技能（含同熟练度大小写不同项）与乱序履历，并包成不可修改列表验证用例不会原地 `.sort()` 报错。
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
        (
          // Mock 调用上下文对象（本处无需读取入参）。
          _,
        ) async => ResumeLoadResult(
          bundle: rawBundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: true,
          notice: ResumeRepository.demoFallbackNotice,
        ),
      );

      final useCase = LoadResumeOverviewUseCase(resumeRepository);
      final overview = await useCase();

      // 验证技能排序：先按熟练度从高到低，再按名称忽略大小写升序（`dart` 排在 `Riverpod` 前，`Java 25` 排在 `Spring Boot` 前）。
      expect(
        overview.bundle.skills.map((skill) => skill.name).toList(),
        <String>['Java 25', 'Spring Boot', 'dart', 'Riverpod', 'Docker'],
      );
      // 验证履历按 `displayOrder` 从小到大排列。
      expect(overview.bundle.experiences.map((exp) => exp.id).toList(), <int>[
        1,
        2,
      ]);
      // 验证分类列表以 `'全部'` 开头并按排序后首次出现顺序去重，且返回列表不可变。
      expect(overview.skillCategories, <String>['全部', '后端', '前端', '基础设施']);
      expect(overview.isDemoMode, isTrue);
      expect(overview.notice, ResumeRepository.demoFallbackNotice);
      expect(
        () => overview.skillCategories.add('非法写入'),
        throwsUnsupportedError,
      );
    });
  });

  // 测试组 2：技能分类筛选与排序用例。
  group('FilterSkillsByCategoryUseCase', () {
    const useCase = FilterSkillsByCategoryUseCase();
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: '前端', name: 'Flutter', proficiency: 92),
      SkillDto(id: 2, category: '后端', name: 'Spring', proficiency: 95),
      SkillDto(id: 3, category: '前端', name: 'Dart', proficiency: 92),
      SkillDto(id: 4, category: 'AI', name: 'Spring AI', proficiency: 88),
    ];

    test('returns all sorted skills for null, blank, and 全部', () {
      // 验证 5 种代表「不筛选」的边界输入全部返回排好序且不可修改的完整技能列表。
      for (final category in <String?>[null, '', '   ', '全部', ' 全部 ']) {
        final result = useCase(
          allSkills: sampleSkills,
          selectedCategory: category,
        );
        expect(result.map((skill) => skill.name).toList(), <String>[
          'Spring',
          'Dart',
          'Flutter',
          'Spring AI',
        ]);
        expect(() => result.add(sampleSkills.first), throwsUnsupportedError);
      }
    });

    test('filters exact trimmed category and sorts matching skills', () {
      // 验证带首尾空格的分类名先裁剪空白后精确匹配，且匹配结果仍按熟练度/名称排序。
      final result = useCase(allSkills: sampleSkills, selectedCategory: ' 前端 ');
      expect(result.map((skill) => skill.name).toList(), <String>[
        'Dart',
        'Flutter',
      ]);
    });
  });

  // 测试组 3：访客留言清理、必填校验与提交用例。
  group('SubmitVisitorInquiryUseCase', () {
    test('rejects missing visitorName or missing content without calling repository', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);

      // 称呼纯空白时直接拦截并返回明确中文提示。
      final missingNameOutcome = await useCase(
        const SubmitVisitorMessageRequest(
          visitorName: '   ',
          content: '很期待进一步面试沟通。',
        ),
      );
      expect(missingNameOutcome.isValid, isFalse);
      expect(missingNameOutcome.submission, isNull);
      expect(missingNameOutcome.feedbackMessage, '请填写您的称呼后再提交留言。');

      // 正文纯空白时同样本地拦截。
      final missingContentOutcome = await useCase(
        const SubmitVisitorMessageRequest(visitorName: 'Alice', content: '   '),
      );
      expect(missingContentOutcome.isValid, isFalse);
      expect(missingContentOutcome.submission, isNull);
      expect(missingContentOutcome.feedbackMessage, '请填写留言或面试邀约内容后再提交。');

      // 断言两次非法输入均未触达仓储网络层。
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test('trims fields, converts blank optional fields to null, normalizes messageType, and delegates to repository', () async {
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

      when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
        (
          // Mock 调用上下文对象（本处无需使用）。
          _,
        ) async => expectedSubmission,
      );

      // 传入含前后空格、空可选字段与非标准 `messageType` 的请求，验证送往仓储前已全部规范化。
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
          verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                  .captured
                  .single
              as SubmitVisitorMessageRequest;
      expect(captured.visitorName, 'Bob');
      expect(captured.company, 'CloudTech');
      expect(captured.role, isNull);
      expect(captured.contact, isNull);
      expect(captured.messageType, 'GUESTBOOK');
      expect(captured.content, '架构对比非常清晰！');
    });

    test(
      'preserves INTERVIEW_INVITE regardless of surrounding spaces or case',
      () async {
        final visitorRepository = _MockVisitorRepository();
        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (
            // Mock 调用上下文对象。
            _,
          ) async => const VisitorSubmitResult(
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

        // 验证小写且带空格的 `' interview_invite '` 会被规范化为标准大写 `'INTERVIEW_INVITE'`。
        await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: 'HR',
            contact: ' hr@example.com ',
            messageType: ' interview_invite ',
            content: '约一面',
          ),
        );

        final captured =
            verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                    .captured
                    .single
                as SubmitVisitorMessageRequest;
        expect(captured.messageType, 'INTERVIEW_INVITE');
        expect(captured.contact, 'hr@example.com');
      },
    );
  });

  // 测试组 4：项目两阶段乐观点赞用例。
  group('ToggleProjectLikeUseCase', () {
    test('builds optimistic stats from existing or absent slug and syncs with repository', () async {
      final visitorRepository = _MockVisitorRepository();
      final useCase = ToggleProjectLikeUseCase(visitorRepository);

      // 项目尚无统计记录时，本地乐观计数从 0 起步加到 1。
      final fromAbsent = useCase.buildOptimisticStats(
        slug: 'new-project',
        currentStats: const <String, ProjectLikeStatsDto>{},
      );
      expect(fromAbsent.projectSlug, 'new-project');
      expect(fromAbsent.likeCount, 1);

      // 已有统计记录时，完整保留原浏览量且点赞数准确加一。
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

      // 第二阶段与后端同步后返回服务端最新真实点赞与浏览统计。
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
      ).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => serverSynced,
      );

      final reconciled = await useCase.syncWithServer(
        slug: 'flsp-monorepo',
        optimisticStats: fromExisting,
      );
      expect(reconciled, serverSynced);
    });
  });

  // 测试组 5：AI 数字分身提问与回复打包用例。
  group('AskDigitalTwinUseCase', () {
    test('returns null for blank questions and builds trimmed user entry with fixed timestamp', () {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);

      // 纯空白与换行提问直接拦截返回 `null`。
      expect(useCase.buildUserEntry('   \n\t '), isNull);

      // 传入固定时间点 `fixedNow` 验证气泡编号格式与去空白后的正文内容。
      final fixedNow = DateTime(2026, 12, 4, 12, 30);
      final entry = useCase.buildUserEntry(
        '  介绍一下 Riverpod 依赖图？ ',
        now: fixedNow,
      );
      expect(entry, isNotNull);
      expect(entry!.id, 'u-${fixedNow.microsecondsSinceEpoch}');
      expect(entry.isUser, isTrue);
      expect(entry.content, '介绍一下 Riverpod 依赖图？');
      expect(entry.timestamp, fixedNow);
    });

    test(
      'fetches assistant turn and maps TwinReplyResult into TwinReplyTurn',
      () async {
        final twinRepository = _MockTwinRepository();
        final useCase = AskDigitalTwinUseCase(twinRepository);

        when(
          () => twinRepository.ask(
            message: 'Riverpod 如何做 DI？',
            sessionId: 'sess-1',
          ),
        ).thenAnswer(
          (
            // Mock 调用上下文对象。
            _,
          ) async => const TwinReplyResult(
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
      },
    );
  });
}
