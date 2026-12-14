// =============================================================================
// 【文件定位】五个领域业务用例单元测试（fl_app_client_bloc/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> Domain 业务用例单元测试（`test/`）。
// - 【作用与原理】
//   不启动 Flutter 渲染引擎或 `get_it` 容器，逐个验证 `fl_app_client_bloc/lib/domain/usecases/` 下全部 5 个纯 Dart 用例：
//   1. `LoadResumeOverviewUseCase`：技能按熟练度降序与名称升序排列、履历按 `displayOrder` 升序排列、提取带 `'全部'` 的去重分类；
//   2. `FilterSkillsByCategoryUseCase`：`null` / 空白 / `'全部'` 保留全量排序，指定分类精确过滤并产出不可修改列表；
//   3. `SubmitVisitorInquiryUseCase`：空称呼或空正文本地拦截且零仓储调用，合法提交清理空白、空可选转 `null` 并规范 `messageType`；
//   4. `ToggleProjectLikeUseCase`：计算已有/新增项目的本地加一乐观计数并透传 fallback 同步后端；
//   5. `AskDigitalTwinUseCase`：空白提问返回 `null`、合法提问生成确定时间戳用户气泡，并准确映射 `TwinReplyTurn`。
// - 【调用链路】
//   * 本地离线验证：在 `fl_app_client_bloc/` 目录运行 `flutter test test/usecases_test.dart`；
//   * CI 质量门禁：由 `.github/workflows/put.yaml` 自动执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取仓储接口、DTO 模型与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入待测的 5 个 Domain 层业务用例源码。
import 'package:fl_app_client_bloc/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/toggle_project_like_use_case.dart';
// 引入 Flutter 测试框架断言工具。
import 'package:flutter_test/flutter_test.dart';
// 引入 Mock 工具 `mocktail` 模拟三大仓储。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身定义

/// 简历数据仓储模拟替身，用于在纯单元测试中构造可控乱序快照。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身，用于校验非法输入零调用以及合法提交入参清理结果。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身，用于模拟单轮问答返回并隔离网络。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五个领域用例单元测试套件

/// 五大 Domain 业务用例测试总入口。
void main() {
  setUpAll(() {
    // 为 `mocktail` 注册自定义不可变模型的回退样本值，使 `any()` 与 `captureAny()` 满足空安全要求。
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

  // 测试组 1：首屏简历总览排序与去重分类用例。
  group('LoadResumeOverviewUseCase', () {
    test('sorts skills by proficiency desc then name asc, sorts experiences by displayOrder asc, and deduplicates categories', () async {
      final resumeRepository = _MockResumeRepository();
      // 构造乱序技能（含同熟练度多项）与乱序履历验证排序与去重提取规则。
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
        (
          // Mock 调用上下文对象。
          _,
        ) async => ResumeLoadResult(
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
    });
  });

  // 测试组 2：技能分类筛选与排序用例。
  group('FilterSkillsByCategoryUseCase', () {
    const useCase = FilterSkillsByCategoryUseCase();
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: 'Backend', name: 'Spring', proficiency: 90),
      SkillDto(id: 2, category: 'Frontend', name: 'Flutter', proficiency: 95),
      SkillDto(id: 3, category: 'Backend', name: 'Java', proficiency: 90),
    ];

    test('returns all skills sorted when category is null, blank, or 全部', () {
      final fromNull = useCase(allSkills: sampleSkills, selectedCategory: null);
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
        // 断言返回结果是不可修改列表，防止外部意外写入污染。
        expect(() => result.add(sampleSkills.first), throwsUnsupportedError);
      },
    );
  });

  // 测试组 3：访客留言清理、必填校验与提交用例。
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

    test('trims fields, normalizes messageType, and delegates valid submission to repository', () async {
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
        (
          // Mock 调用上下文对象。
          _,
        ) async => VisitorSubmitResult(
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
          verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                  .captured
                  .single
              as SubmitVisitorMessageRequest;
      expect(captured.visitorName, 'Alice');
      expect(captured.company, 'TechCorp');
      expect(captured.role, isNull);
      expect(captured.contact, isNull);
      expect(captured.messageType, 'GUESTBOOK');
      expect(captured.content, '很喜欢这套双栈架构！');
    });
  });

  // 测试组 4：项目两阶段乐观点赞用例。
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
        ).thenAnswer(
          (
            // Mock 调用上下文对象。
            _,
          ) async => serverStats,
        );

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

  // 测试组 5：AI 数字分身提问与回复打包用例。
  group('AskDigitalTwinUseCase', () {
    test('returns null for blank question and builds trimmed user entry', () {
      final twinRepository = _MockTwinRepository();
      final useCase = AskDigitalTwinUseCase(twinRepository);
      final fixedTime = DateTime(2026, 12, 4, 12, 0);

      expect(useCase.buildUserEntry('   '), isNull);

      final entry = useCase.buildUserEntry('  介绍一下 flsp 架构？  ', now: fixedTime);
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
        (
          // Mock 调用上下文对象。
          _,
        ) async => const TwinReplyResult(
          reply: '已在模块化单体中落地虚拟线程与 ScopedValue。',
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
      expect(turn.assistantEntry.content, '已在模块化单体中落地虚拟线程与 ScopedValue。');
      expect(
        turn.assistantEntry.toolsUsed,
        equals(<String>['querySkillsMatrix']),
      );
      expect(turn.sessionId, 'sess-1');
      expect(turn.isDemoMode, isFalse);
      expect(
        turn.suggestedQuestions,
        equals(TwinRepository.defaultSuggestedQuestions),
      );
    });
  });
}
