// =============================================================================
// 【文件定位】五大业务用例纯单元测试套件（fl_app_client_cubit/test/usecases_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端单元测试层（PUT / test/），完全脱离 Flutter 组件树与 `Cubit` 状态容器，
//   直接针对 `fl_app_client_cubit/lib/domain/usecases/` 下的 5 个纯业务用例逐项做白盒单元测试。
// - 【作用与原理】
//   通过 `mocktail` 构造三个数据仓储模拟替身，共包含 11 个测试用例，全面覆盖正常流程与边界异常：
//   1. `LoadResumeOverviewUseCase`（1 条）：检验技能按熟练度降序+名称升序、履历按 `displayOrder`
//      升序、分类列表以 `'全部'` 开头按首次出现顺序去重，以及离线降级标志与提示语完整透传；
//   2. `FilterSkillsByCategoryUseCase`（2 条）：检验 `null`/空串/纯空白/`'全部'` 展示全量排序技能，
//      指定分类去空白精确筛选，以及返回列表不可修改（调用 `add` 抛 `UnsupportedError`）；
//   3. `SubmitVisitorInquiryUseCase`（4 条）：检验空白称呼和空白正文被本地拦截且不调仓储、
//      可选字段纯空白清理为 `null`、非法类型归一化为 `'GUESTBOOK'`、忽略大小写保留 `'INTERVIEW_INVITE'`；
//   4. `ToggleProjectLikeUseCase`（2 条）：检验已有项目与未知项目的本地乐观计数加一，
//      以及 `syncWithServer` 正确把乐观快照作为 `fallback` 参数传给仓储；
//   5. `AskDigitalTwinUseCase`（2 条）：检验纯空白问题返回 `null`、固定时钟下气泡编号与内容准确，
//      以及 `fetchAssistantTurn` 正确组装 `TwinReplyTurn` 与工具调用标签 `toolsUsed`。
// - 【调用链路】
//   * 触发方式：本地执行 `cd fl_app_client_cubit && flutter test test/usecases_test.dart`
//     或由 `.github/workflows/put.yaml` 自动执行全部前端单元测试；
//   * 被测源码：`fl_app_client_cubit/lib/domain/usecases/` 下全部 5 个用例文件；
//   * 模拟依赖：`da_pkg_common/lib/src/repository/` 中的 `ResumeRepository`、`VisitorRepository`、`TwinRepository`。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供仓储类型、DTO 与 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入被测的 5 个领域业务用例（均位于 `fl_app_client_cubit/lib/domain/usecases/`）。
import 'package:fl_app_client_cubit/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/toggle_project_like_use_case.dart';
// 引入 Flutter 测试框架，提供 `group`、`test`、`setUp`、`setUpAll`、`expect` 与匹配器。
import 'package:flutter_test/flutter_test.dart';
// 引入 `mocktail` 模拟库，提供 `Mock`、`when`、`verify`、`verifyNever`、`any`、`captureAny`、`registerFallbackValue`。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身类声明

/// 简历数据仓储模拟替身，用来向 `LoadResumeOverviewUseCase` 注入可控的乱序技能和乱序履历数据。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客数据仓储模拟替身，用来验证留言提交的前置拦截与入参清洗、以及点赞同步的兜底参数传递。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身，用来验证问答用例的入参透传与 `TwinReplyTurn` 字段转换。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】五大业务用例单元测试主入口

/// 注册并运行 `fl_app_client_cubit` 全部 5 个领域业务用例的单元测试套件。
void main() {
  // 在整个测试文件启动前执行一次，向 `mocktail` 注册自定义非空参数类型的兜底样例，
  // 否则在测试里对这些类型使用 `any()` 或 `captureAny()` 匹配器会抛出缺少回退值的错误。
  setUpAll(() {
    // 为 `VisitorRepository.likeProject(..., fallback: ...)` 的 `ProjectLikeStatsDto` 参数注册兜底样例。
    registerFallbackValue(
      const ProjectLikeStatsDto(projectSlug: 'fallback-slug'),
    );
    // 为 `VisitorRepository.submitMessageDetailed(...)` 的 `SubmitVisitorMessageRequest` 参数注册兜底样例。
    registerFallbackValue(
      const SubmitVisitorMessageRequest(
        visitorName: 'Fallback',
        content: 'Fallback message',
      ),
    );
  });

  // 声明每个测试独立使用的模拟仓储引用，避免用例间打桩状态串扰。
  late _MockResumeRepository resumeRepository;
  late _MockVisitorRepository visitorRepository;
  late _MockTwinRepository twinRepository;

  // 每条测试用例执行前重建全新模拟对象，确保打桩记录与调用计数完全隔离。
  setUp(() {
    resumeRepository = _MockResumeRepository();
    visitorRepository = _MockVisitorRepository();
    twinRepository = _MockTwinRepository();
  });

  // 第一组：验证 `LoadResumeOverviewUseCase` 的技能排序、履历排序、分类去重提取与离线状态透传。
  group('LoadResumeOverviewUseCase', () {
    test('sorts skills by proficiency desc + name asc, sorts experiences, and extracts categories', () async {
      // 准备故意打乱熟练度与字母顺序的技能列表（包含同为 95 分与同为 85 分的平分项）。
      const unsortedSkills = <SkillDto>[
        SkillDto(id: 1, category: '前端', name: 'TypeScript', proficiency: 85),
        SkillDto(id: 2, category: '后端', name: 'Spring Boot', proficiency: 95),
        SkillDto(id: 3, category: '前端', name: 'Flutter', proficiency: 95),
        SkillDto(id: 4, category: '基础设施', name: 'Docker', proficiency: 85),
      ];
      // 准备故意倒序摆放 `displayOrder`（2 在 1 前面）的履历列表。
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
      // 将乱序技能与乱序履历替换进演示简历主包中作为仓储模拟返回数据。
      final bundle = DemoResumeData.bundle.copyWith(
        skills: unsortedSkills,
        experiences: unsortedExperiences,
      );

      // 打桩：模拟仓储返回带有乱序集合且处于离线演示模式的结果快照。
      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (
          // `mocktail` 传入的调用信息对象，本桩无需读取故忽略。
          _,
        ) async => ResumeLoadResult(
          bundle: bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: true,
          notice: ResumeRepository.demoFallbackNotice,
        ),
      );

      // 创建并执行被测用例。
      final useCase = LoadResumeOverviewUseCase(resumeRepository);
      final result = await useCase();

      // 断言技能排序结果：95 分组内 Flutter 在 Spring Boot 前，85 分组内 Docker 在 TypeScript 前。
      expect(
        result.bundle.skills
            .map(
              // 逐项提取技能对象的展示名称用于顺序比对。
              (s) => s.name,
            )
            .toList(),
        equals(<String>['Flutter', 'Spring Boot', 'Docker', 'TypeScript']),
      );
      // 断言履历已按 `displayOrder` 升序重排为 `[1, 2]`。
      expect(
        result.bundle.experiences
            .map(
              // 逐项提取履历对象主键编号用于顺序比对。
              (e) => e.id,
            )
            .toList(),
        equals(<int>[1, 2]),
      );
      // 断言分类标签以 `'全部'` 开头，且按排好序后的技能首次出现顺序去重提取。
      expect(
        result.skillCategories,
        equals(<String>['全部', '前端', '后端', '基础设施']),
      );
      // 断言离线降级标志与中文提示语被用例完整透传。
      expect(result.isDemoMode, isTrue);
      expect(result.notice, equals(ResumeRepository.demoFallbackNotice));
    });
  });

  // 第二组：验证 `FilterSkillsByCategoryUseCase` 的全量兜底、精确筛选与只读集合约束。
  group('FilterSkillsByCategoryUseCase', () {
    // 构造跨分类、含同熟练度项的样本技能列表。
    const sampleSkills = <SkillDto>[
      SkillDto(id: 1, category: '后端', name: 'PostgreSQL', proficiency: 90),
      SkillDto(id: 2, category: '后端', name: 'Java 25', proficiency: 95),
      SkillDto(id: 3, category: '前端', name: 'Dart', proficiency: 95),
      SkillDto(id: 4, category: '后端', name: 'MyBatis', proficiency: 90),
    ];
    // 使用编译期常量构造器复用无状态筛选用例。
    const useCase = FilterSkillsByCategoryUseCase();

    test('returns all skills sorted when category is null, blank, or 全部', () {
      // 依次检验 `null`、空串、纯空格、`'全部'` 与带首尾空格的 `' 全部 '` 均应返回全量排序技能。
      for (final category in <String?>[null, '', '   ', '全部', ' 全部 ']) {
        final filtered = useCase(
          allSkills: sampleSkills,
          selectedCategory: category,
        );
        // 断言 95 分组 Dart -> Java 25，90 分组 MyBatis -> PostgreSQL。
        expect(
          filtered
              .map(
                // 提取技能名称列表进行精确顺序比对。
                (s) => s.name,
              )
              .toList(),
          equals(<String>['Dart', 'Java 25', 'MyBatis', 'PostgreSQL']),
        );
      }
    });

    test(
      'filters exact category after trimming and returns unmodifiable list',
      () {
        // 传入带首尾空格的 `' 后端 '` 检验先 `trim()` 再精确过滤并排序。
        final filtered = useCase(
          allSkills: sampleSkills,
          selectedCategory: ' 后端 ',
        );
        // 断言只保留 `'后端'` 分类且按熟练度降序、名称升序排列。
        expect(
          filtered
              .map(
                // 提取过滤后的技能名称进行顺序断言。
                (s) => s.name,
              )
              .toList(),
          equals(<String>['Java 25', 'MyBatis', 'PostgreSQL']),
        );
        // 断言返回列表已由 `List.unmodifiable` 封口，尝试写入必须抛出 `UnsupportedError`。
        expect(() => filtered.add(sampleSkills.first), throwsUnsupportedError);
      },
    );
  });

  // 第三组：验证 `SubmitVisitorInquiryUseCase` 的空白拦截、可选字段清洗与 `messageType` 归一化。
  group('SubmitVisitorInquiryUseCase', () {
    test('rejects blank visitorName without calling repository', () async {
      // 构造待测提交用例并传入纯空格称呼。
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
      final outcome = await useCase(
        const SubmitVisitorMessageRequest(
          visitorName: '   ',
          content: '想约个技术交流',
        ),
      );

      // 断言被本地拦截：结果无效、无仓储提交对象、提示为称呼必填文案且绝未调用仓储。
      expect(outcome.isValid, isFalse);
      expect(outcome.submission, isNull);
      expect(
        outcome.feedbackMessage,
        equals(SubmitVisitorInquiryUseCase.emptyVisitorNameFeedback),
      );
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));
    });

    test('rejects blank content without calling repository', () async {
      // 传入有效称呼但正文全为空格，验证正文非空校验。
      final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
      final outcome = await useCase(
        const SubmitVisitorMessageRequest(visitorName: 'Alice', content: '   '),
      );

      // 断言被本地拦截并返回正文必填提示，且绝未调用仓储。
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
        // 准备仓储模拟返回的已落库留言实体。
        final created = VisitorMessageDto(
          id: 201,
          visitorName: 'Alice',
          company: 'Acme',
          messageType: 'GUESTBOOK',
          content: '很棒的双栈作品！',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );
        // 打桩：模拟后端提交成功并返回远端提交确认文案。
        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => VisitorSubmitResult(
            message: created,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );

        // 传入带首尾空格的称呼/公司/正文、纯空白职位/联系方式，以及非法的 `messageType`。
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

        // 断言返回有效结果并携带仓储返回的实体与确认提示文案。
        expect(outcome.isValid, isTrue);
        expect(outcome.submission?.message, equals(created));
        expect(
          outcome.feedbackMessage,
          equals(VisitorRepository.remoteSubmitFeedback),
        );

        // 捕获用例实际传给仓储的清洗后请求对象，逐字段验证清洗与归一化结果。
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
        // 准备模拟的面试邀约落库记录。
        final created = VisitorMessageDto(
          id: 202,
          visitorName: 'HR',
          messageType: 'INTERVIEW_INVITE',
          content: '诚邀参加一面',
          approved: true,
          createdAt: DateTime(2026, 12, 4),
        );
        // 打桩：模拟仓储提交成功。
        when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => VisitorSubmitResult(
            message: created,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );

        // 传入小写且带前后空格的 `' interview_invite '` 检验大小写不敏感归一化。
        final useCase = SubmitVisitorInquiryUseCase(visitorRepository);
        await useCase(
          const SubmitVisitorMessageRequest(
            visitorName: 'HR',
            messageType: ' interview_invite ',
            content: '诚邀参加一面',
          ),
        );

        // 断言传给仓储的 `messageType` 被规范为全大写 `'INTERVIEW_INVITE'`。
        final captured =
            verify(() => visitorRepository.submitMessageDetailed(captureAny()))
                    .captured
                    .single
                as SubmitVisitorMessageRequest;
        expect(captured.messageType, equals('INTERVIEW_INVITE'));
      },
    );
  });

  // 第四组：验证 `ToggleProjectLikeUseCase` 的本地乐观加一计算与远端同步兜底透传。
  group('ToggleProjectLikeUseCase', () {
    test('builds optimistic stats for existing and missing slugs', () {
      // 构造待测乐观点赞用例。
      final useCase = ToggleProjectLikeUseCase(visitorRepository);

      // 场景 1：已有统计条目的项目点赞数从 10 升至 11，且原有浏览量 80 保持不变。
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

      // 场景 2：统计表中尚无记录的新项目从 0 开始加一得到 `likeCount == 1, viewCount == 0`。
      final freshStats = useCase.buildOptimisticStats(
        slug: 'new-project',
        currentStats: const <String, ProjectLikeStatsDto>{},
      );
      expect(freshStats.projectSlug, equals('new-project'));
      expect(freshStats.likeCount, equals(1));
      expect(freshStats.viewCount, equals(0));
    });

    test('syncs with server passing optimistic snapshot as fallback', () async {
      // 准备第一阶段本地乐观快照与服务端返回的最新权威统计快照。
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
      // 打桩：验证入参精确匹配 `slug` 与 `fallback: optimistic` 时返回服务端权威数据。
      when(
        () => visitorRepository.likeProject(
          'flsp-monorepo',
          fallback: optimistic,
        ),
      ).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => reconciled,
      );

      // 调用 `syncWithServer` 并断言返回值为后端对齐后的结果、且仓储恰好被调用一次。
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

  // 第五组：验证 `AskDigitalTwinUseCase` 的用户气泡构造与单轮 AI 回复组装。
  group('AskDigitalTwinUseCase', () {
    test(
      'returns null for blank question and builds trimmed user entry otherwise',
      () {
        // 构造待测 AI 问答用例并验证纯空白输入直接返回 `null`。
        final useCase = AskDigitalTwinUseCase(twinRepository);
        expect(useCase.buildUserEntry('   '), isNull);

        // 注入固定 UTC 时间，检验去除首尾空白后的用户气泡编号、角色、正文与时间戳均准确无误。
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
        // 打桩：模拟数字分身仓储返回包含工具调用标签和推荐追问的在线回答。
        when(
          () => twinRepository.ask(message: '介绍一下架构亮点', sessionId: 'sess-42'),
        ).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const TwinReplyResult(
            reply: '前后端双栈控制变量设计。',
            sessionId: 'sess-42',
            provider: 'spring-ai-2.0',
            suggestedQuestions: <String>['下一个问题？'],
            isDemoMode: false,
            toolsUsed: <String>['queryResumeBundle'],
          ),
        );

        // 调用 `fetchAssistantTurn` 并逐字段校验转换后的 `TwinReplyTurn`。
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
