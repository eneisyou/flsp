// =============================================================================
// 【文件定位】纯 Dart `ProviderContainer` 单元测试套件（fl_app_client_riverpod/test/riverpod_suite_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> Riverpod 状态与派生 Provider 单元测试（`test/`）。
// - 【作用与原理】
//   无需渲染任何 Widget 界面树，只需创建一个轻量 `ProviderContainer(overrides: [...])` 替换最底层的三个仓储 Provider，
//   即可把整条「仓储 Mock -> 五大真实业务用例 -> 三域真实 Notifier / 派生 Provider」链路在毫秒级内验证完毕：
//   1. `resumeSnapshotProvider`：经 `LoadResumeOverviewUseCase` 自动排序并生成分类列表，支持手动 `refresh()` 切换离线演示态；
//   2. `filteredSkillsProvider`：在 `selectedSkillCategoryProvider` 变化时自动重算过滤后的技能列表；
//   3. `projectBySlugProvider(slug)`：按 `slug` 查找对应项目，未知 `slug` 返回 `null`；
//   4. `visitorProvider`：经 `SubmitVisitorInquiryUseCase` 拦截非法输入并提交合法留言，经 `ToggleProjectLikeUseCase` 执行两阶段乐观点赞；
//   5. `twinChatProvider`：经 `AskDigitalTwinUseCase` 过滤空白提问、依次翻转 `isThinking` 并支持 `resetConversation()` 重置。
// - 【调用链路】
//   * 本地离线验证：在 `fl_app_client_riverpod/` 目录下执行 `flutter test test/riverpod_suite_test.dart`；
//   * CI 质量门禁：由 `.github/workflows/put.yaml` 自动执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取仓储接口类型、DTO 模型与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入本应用简历、AI 分身与访客三域 Provider 以及底层仓储 Provider（用于测试覆写）。
import 'package:fl_app_client_riverpod/features/resume/provider/resume_providers.dart';
import 'package:fl_app_client_riverpod/features/twin/provider/twin_chat_provider.dart';
import 'package:fl_app_client_riverpod/features/visitor/provider/visitor_provider.dart';
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
// 引入 Riverpod 3 核心容器 `ProviderContainer`。
import 'package:flutter_riverpod/flutter_riverpod.dart';
// 引入 Flutter 测试断言框架。
import 'package:flutter_test/flutter_test.dart';
// 引入免代码生成 Mock 库 `mocktail`。
import 'package:mocktail/mocktail.dart';

// 【分区】三大仓储测试替身类

/// 简历数据仓储模拟类，用于控制首屏在线返回与离线切换场景。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟类，用于控制留言提交和项目点赞后端对齐返回。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟类，用于无延迟返回预设回答与工具列表。
class MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】ProviderContainer 状态管理集成单元测试

/// Riverpod 全链路状态管理测试入口。
void main() {
  setUpAll(() {
    // 为 `mocktail` 的 `any()` 匹配器注册默认样本对象，满足 Dart 空安全类型校验。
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

  // 每条测试用例独立重建三套 Mock 仓储，避免用例之间产生状态污染。
  late MockResumeRepository resumeRepository;
  late MockVisitorRepository visitorRepository;
  late MockTwinRepository twinRepository;

  setUp(() {
    resumeRepository = MockResumeRepository();
    visitorRepository = MockVisitorRepository();
    twinRepository = MockTwinRepository();
  });

  /// 创建覆写了三大底层仓储 Provider 的独立 `ProviderContainer`，并用 `addTearDown` 在测试结束后自动释放防止泄漏。
  ProviderContainer createContainer() {
    final container = ProviderContainer(
      overrides: [
        resumeRepositoryProvider.overrideWithValue(resumeRepository),
        visitorRepositoryProvider.overrideWithValue(visitorRepository),
        twinRepositoryProvider.overrideWithValue(twinRepository),
      ],
    );
    addTearDown(container.dispose);
    return container;
  }

  // 测试组 1：简历异步快照、自动派生筛选技能与带参 `projectBySlugProvider`。
  group('ResumeSnapshotNotifier & Derived Providers', () {
    test('loads sorted ResumeOverviewResult via LoadResumeOverviewUseCase and supports manual refresh', () async {
      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );

      final container = createContainer();
      final loaded = await container.read(resumeSnapshotProvider.future);
      expect(loaded.bundle.profile.fullName, 'Eneisyou');
      expect(loaded.isDemoMode, isFalse);
      expect(loaded.skillCategories.first, '全部');
      // 验证技能已由真实的 `LoadResumeOverviewUseCase` 按熟练度降序排列。
      for (var i = 1; i < loaded.bundle.skills.length; i++) {
        expect(
          loaded.bundle.skills[i - 1].proficiency,
          greaterThanOrEqualTo(loaded.bundle.skills[i].proficiency),
        );
      }

      // 模拟后续后端不可达时手动触发 `refresh()`，验证切入离线演示模式并携带提示文案。
      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: true,
          notice: ResumeRepository.demoFallbackNotice,
        ),
      );
      await container.read(resumeSnapshotProvider.notifier).refresh();

      final refreshed = container.read(resumeSnapshotProvider).value;
      expect(refreshed?.isDemoMode, isTrue);
      expect(refreshed?.notice, ResumeRepository.demoFallbackNotice);
    });

    test('filteredSkillsProvider automatically recomputes via FilterSkillsByCategoryUseCase when category changes', () async {
      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );

      final container = createContainer();
      await container.read(resumeSnapshotProvider.future);

      // `filteredSkillsProvider` 是 autoDispose 派生节点，需通过 `container.listen` 保持活跃订阅以观察上游变化。
      final subscription = container.listen<List<SkillDto>>(
        filteredSkillsProvider,
        (
          // 变更前的技能列表（本处无需使用）。
          _,
          // 变更后的技能列表（本处通过 `subscription.read()` 主动断言）。
          _,
        ) {},
        fireImmediately: true,
      );
      addTearDown(subscription.close);

      expect(subscription.read().length, DemoResumeData.skills.length);

      // 选中某个具体技能分类后，验证 `filteredSkillsProvider` 自动重算并仅保留该分类技能。
      final targetCategory = DemoResumeData.skills.first.category;
      container
          .read(selectedSkillCategoryProvider.notifier)
          .select(targetCategory);
      final filtered = subscription.read();
      expect(filtered, isNotEmpty);
      expect(
        filtered.every((skill) => skill.category == targetCategory),
        isTrue,
      );

      // 选中 `'全部'` 或 `null` 时均自动恢复全量技能列表。
      container.read(selectedSkillCategoryProvider.notifier).select('全部');
      expect(subscription.read().length, DemoResumeData.skills.length);

      container.read(selectedSkillCategoryProvider.notifier).select(null);
      expect(subscription.read().length, DemoResumeData.skills.length);
    });

    test('projectBySlugProvider(slug) resolves matching project and returns null for unknown slug', () async {
      when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );

      final container = createContainer();
      await container.read(resumeSnapshotProvider.future);

      // 验证带参 Family Provider 命中已有 `slug` 且对未知 `slug` 返回 `null`。
      final existingSlug = DemoResumeData.projects.first.slug;
      final matched = container.read(projectBySlugProvider(existingSlug));
      final missing = container.read(
        projectBySlugProvider('non-existent-project-slug'),
      );

      expect(matched, isNotNull);
      expect(matched?.slug, existingSlug);
      expect(missing, isNull);
    });
  });

  // 测试组 2：访客留言校验提交与两阶段乐观点赞控制器。
  group('VisitorNotifier', () {
    test('validates inquiry via SubmitVisitorInquiryUseCase, submits valid message, and clears feedback cleanly', () async {
      when(() => visitorRepository.loadInitialData()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );
      final created = VisitorMessageDto(
        id: 202,
        visitorName: 'Carol',
        company: 'RiverLabs',
        content: 'Riverpod 的原生依赖图和派生状态非常顺手！',
        approved: true,
        createdAt: DateTime(2026, 12, 3),
      );
      when(() => visitorRepository.submitMessageDetailed(any())).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => VisitorSubmitResult(
          message: created,
          isDemoMode: false,
          feedbackMessage: VisitorRepository.remoteSubmitFeedback,
        ),
      );

      final container = createContainer();
      await container.read(visitorProvider.notifier).loadInitial();
      expect(
        container.read(visitorProvider).messages.length,
        DemoResumeData.visitorMessages.length,
      );

      // 先提交空白称呼，验证被 `SubmitVisitorInquiryUseCase` 拦截且不调用仓储、不污染留言列表。
      await container
          .read(visitorProvider.notifier)
          .submitMessage(
            const SubmitVisitorMessageRequest(
              visitorName: '   ',
              content: '缺少称呼的测试留言',
            ),
          );
      expect(
        container.read(visitorProvider).messages.length,
        DemoResumeData.visitorMessages.length,
      );
      expect(container.read(visitorProvider).feedbackMessage, '请填写您的称呼后再提交留言。');
      verifyNever(() => visitorRepository.submitMessageDetailed(any()));

      // 再提交合法留言，验证新留言插到列表首位并返回真实后端确认提示语。
      await container
          .read(visitorProvider.notifier)
          .submitMessage(
            const SubmitVisitorMessageRequest(
              visitorName: '  Carol  ',
              company: ' RiverLabs ',
              content: ' Riverpod 的原生依赖图和派生状态非常顺手！ ',
            ),
          );
      expect(
        container.read(visitorProvider).messages.first.visitorName,
        'Carol',
      );
      expect(
        container.read(visitorProvider).feedbackMessage,
        VisitorRepository.remoteSubmitFeedback,
      );

      // 验证清空提示后 `feedbackMessage` 回到 `null`。
      container.read(visitorProvider.notifier).clearFeedback();
      expect(container.read(visitorProvider).feedbackMessage, isNull);
    });

    test('optimistically increments project like count via ToggleProjectLikeUseCase and reconciles with server stats', () async {
      when(
        () => visitorRepository.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 33,
          viewCount: 210,
        ),
      );

      final container = createContainer();
      final emittedStates = <VisitorState>[];
      final sub = container.listen<VisitorState>(
        visitorProvider,
        (
          // 上一次状态（本处仅记录每次新发出的状态序列）。
          _,
          // 本次最新状态快照，记录进 `emittedStates` 以便断言两阶段更新顺序。
          next,
        ) => emittedStates.add(next),
      );
      addTearDown(sub.close);

      await container
          .read(visitorProvider.notifier)
          .likeProject('flsp-monorepo');

      // 断言精确经历「第 1 阶段本地立即加一至 1」与「第 2 阶段服务端真实计数 33 对齐覆盖」两个状态。
      expect(emittedStates.length, 2);
      expect(emittedStates.first.likedSlugs, contains('flsp-monorepo'));
      expect(emittedStates.first.projectStats['flsp-monorepo']?.likeCount, 1);
      expect(emittedStates.last.projectStats['flsp-monorepo']?.likeCount, 33);
    });
  });

  // 测试组 3：AI 数字分身多轮对话控制器。
  group('TwinChatNotifier', () {
    test('ignores blank questions, flips isThinking via AskDigitalTwinUseCase, and resets cleanly', () async {
      when(
        () => twinRepository.ask(
          message: '为什么选择 Riverpod？',
          sessionId: any(named: 'sessionId'),
        ),
      ).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const TwinReplyResult(
          reply: 'Riverpod 原生整合编译期安全依赖注入、AsyncValue 与派生组合状态。',
          sessionId: 'session-riverpod-1',
          provider: 'spring-ai-2.0',
          suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
          isDemoMode: false,
          toolsUsed: <String>['queryResumeBundle'],
        ),
      );

      final container = createContainer();
      final emittedStates = <TwinChatState>[];
      final sub = container.listen<TwinChatState>(
        twinChatProvider,
        (
          // 上一次状态快照。
          _,
          // 本次最新状态快照，按序收集用于校验两阶段思考态切换。
          next,
        ) => emittedStates.add(next),
      );
      addTearDown(sub.close);

      // 纯空白提问应被 `AskDigitalTwinUseCase.buildUserEntry` 拦下，零状态变更且零仓储调用。
      await container.read(twinChatProvider.notifier).askQuestion('   ');
      expect(emittedStates, isEmpty);
      verifyNever(
        () => twinRepository.ask(
          message: any(named: 'message'),
          sessionId: any(named: 'sessionId'),
        ),
      );

      // 合法提问应经历「上屏用户气泡 + `isThinking = true`」与「追加 AI 回复 + `isThinking = false`」两阶段。
      await container
          .read(twinChatProvider.notifier)
          .askQuestion('  为什么选择 Riverpod？  ');

      expect(emittedStates.length, 2);
      expect(emittedStates.first.isThinking, isTrue);
      expect(emittedStates.first.messages.length, 2);
      expect(emittedStates.first.messages.last.content, '为什么选择 Riverpod？');
      expect(emittedStates.last.isThinking, isFalse);
      expect(emittedStates.last.sessionId, 'session-riverpod-1');
      expect(emittedStates.last.messages.length, 3);
      expect(
        emittedStates.last.messages.last.content,
        contains('Riverpod 原生整合'),
      );

      // 验证重置对话后完全恢复至 `TwinChatNotifier.initialState`。
      container.read(twinChatProvider.notifier).resetConversation();
      expect(container.read(twinChatProvider), TwinChatNotifier.initialState);
    });
  });
}
