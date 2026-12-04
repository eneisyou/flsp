// =============================================================================
// 【文件定位】纯 Dart `ProviderContainer` 单元测试套件（fl_app_client_riverpod/test/riverpod_suite_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> Riverpod 状态与派生 Provider 单元测试（test/）。
// - 【作用与原理】
//   展示 Riverpod 不依赖界面树即可直接测试全部业务逻辑的能力：只创建一个轻量的
//   `ProviderContainer(overrides: [...])`，替换最底层的三个仓储 Provider，就能把完整的
//   “仓储 -> 五大业务用例 -> Notifier / 派生 Provider”整条链路在毫秒内测完：
//   1. `resumeSnapshotProvider`：通过 `LoadResumeOverviewUseCase` 自动排序并生成分类列表，支持手动刷新；
//   2. `filteredSkillsProvider`：通过 `FilterSkillsByCategoryUseCase` 在选中分类变化时自动重算；
//   3. `projectBySlugProvider(slug)`：按路由标识查找对应项目，未知标识返回 `null`；
//   4. `visitorProvider`：通过 `SubmitVisitorInquiryUseCase` 拦截非法输入并提交合法留言，通过
//      `ToggleProjectLikeUseCase` 执行两阶段乐观点赞；
//   5. `twinChatProvider`：通过 `AskDigitalTwinUseCase` 过滤空白提问、切换 `isThinking` 并支持重置对话。
// - 【依赖来源】
//   测试通过 `ProviderContainer(overrides: [resumeRepositoryProvider.overrideWithValue(...), ...])`
//   替换最底层的仓储节点；上层的 5 个用例 Provider 与 3 个业务 Notifier 均自动走真实代码，不手工造假。
// - 【调用链路】
//   * 被测源码：`data_providers.dart`、5 个 `domain/usecases/*.dart`、`resume_providers.dart`、
//     `visitor_provider.dart` 与 `twin_chat_provider.dart`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/features/resume/provider/resume_providers.dart';
import 'package:fl_app_client_riverpod/features/twin/provider/twin_chat_provider.dart';
import 'package:fl_app_client_riverpod/features/visitor/provider/visitor_provider.dart';
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】三大仓储测试替身类

/// 简历数据仓储模拟类，用于控制首屏在线返回与离线切换场景。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟类，用于控制留言提交和项目点赞后端对齐返回。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟类，用于无延迟返回预设回答与工具列表。
class MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】ProviderContainer 状态管理集成单元测试

void main() {
  setUpAll(() {
    // 为 `mocktail` 的 `any()` 匹配器注册默认样本对象，满足 Dart 强类型空安全校验。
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

  late MockResumeRepository resumeRepository;
  late MockVisitorRepository visitorRepository;
  late MockTwinRepository twinRepository;

  setUp(() {
    resumeRepository = MockResumeRepository();
    visitorRepository = MockVisitorRepository();
    twinRepository = MockTwinRepository();
  });

  /// 创建覆写了三大仓储 Provider 的独立 `ProviderContainer`，并在每条用例结束时自动释放防止串扰。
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

  group('ResumeSnapshotNotifier & Derived Providers', () {
    test(
      'loads sorted ResumeOverviewResult via LoadResumeOverviewUseCase and supports manual refresh',
      () async {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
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
        // 验证技能已经过 `LoadResumeOverviewUseCase` 按熟练度降序排列。
        for (var i = 1; i < loaded.bundle.skills.length; i++) {
          expect(
            loaded.bundle.skills[i - 1].proficiency,
            greaterThanOrEqualTo(loaded.bundle.skills[i].proficiency),
          );
        }

        // 模拟后续后端不可达时手动触发刷新，验证切回离线演示模式并附带提示文案。
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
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
      },
    );

    test(
      'filteredSkillsProvider automatically recomputes via FilterSkillsByCategoryUseCase when category changes',
      () async {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );

        final container = createContainer();
        await container.read(resumeSnapshotProvider.future);

        // 保持 `filteredSkillsProvider` 处于活跃订阅状态，验证上游分类切换时自动重算。
        final subscription = container.listen<List<SkillDto>>(
          filteredSkillsProvider,
          (_, _) {},
          fireImmediately: true,
        );
        addTearDown(subscription.close);

        expect(subscription.read().length, DemoResumeData.skills.length);

        // 选中某个具体技能分类后，仅保留该分类的技能且仍按熟练度降序排列。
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

        // 选中 `'全部'` 或传入 `null` 时，均恢复展示全部技能。
        container.read(selectedSkillCategoryProvider.notifier).select('全部');
        expect(subscription.read().length, DemoResumeData.skills.length);

        container.read(selectedSkillCategoryProvider.notifier).select(null);
        expect(subscription.read().length, DemoResumeData.skills.length);
      },
    );

    test(
      'projectBySlugProvider(slug) resolves matching project and returns null for unknown slug',
      () async {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );

        final container = createContainer();
        await container.read(resumeSnapshotProvider.future);

        final existingSlug = DemoResumeData.projects.first.slug;
        final matched = container.read(projectBySlugProvider(existingSlug));
        final missing = container.read(
          projectBySlugProvider('non-existent-project-slug'),
        );

        expect(matched, isNotNull);
        expect(matched?.slug, existingSlug);
        expect(missing, isNull);
      },
    );
  });

  group('VisitorNotifier', () {
    test(
      'validates inquiry via SubmitVisitorInquiryUseCase, submits valid message, and clears feedback cleanly',
      () async {
        when(() => visitorRepository.loadInitialData()).thenAnswer(
          (_) async => VisitorInitialResult(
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
          (_) async => VisitorSubmitResult(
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
        expect(
          container.read(visitorProvider).feedbackMessage,
          '请填写您的称呼后再提交留言。',
        );
        verifyNever(() => visitorRepository.submitMessageDetailed(any()));

        // 再提交合法留言，验证裁剪后成功写入列表最顶端并返回后端提示语。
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

        container.read(visitorProvider.notifier).clearFeedback();
        expect(container.read(visitorProvider).feedbackMessage, isNull);
      },
    );

    test(
      'optimistically increments project like count via ToggleProjectLikeUseCase and reconciles with server stats',
      () async {
        when(
          () => visitorRepository.likeProject(
            'flsp-monorepo',
            fallback: any(named: 'fallback'),
          ),
        ).thenAnswer(
          (_) async => const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 33,
            viewCount: 210,
          ),
        );

        final container = createContainer();
        final emittedStates = <VisitorState>[];
        final sub = container.listen<VisitorState>(
          visitorProvider,
          (_, next) => emittedStates.add(next),
        );
        addTearDown(sub.close);

        await container
            .read(visitorProvider.notifier)
            .likeProject('flsp-monorepo');

        // 断言依次经历了“本地立即加一”和“后端真实点赞数 33 覆盖对齐”两个状态。
        expect(emittedStates.length, 2);
        expect(emittedStates.first.likedSlugs, contains('flsp-monorepo'));
        expect(
          emittedStates.first.projectStats['flsp-monorepo']?.likeCount,
          1,
        );
        expect(
          emittedStates.last.projectStats['flsp-monorepo']?.likeCount,
          33,
        );
      },
    );
  });

  group('TwinChatNotifier', () {
    test(
      'ignores blank questions, flips isThinking via AskDigitalTwinUseCase, and resets cleanly',
      () async {
        when(
          () => twinRepository.ask(
            message: '为什么选择 Riverpod？',
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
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
          (_, next) => emittedStates.add(next),
        );
        addTearDown(sub.close);

        // 纯空白提问应被 `AskDigitalTwinUseCase.buildUserEntry` 拦下，不发出状态变更也不调仓储。
        await container.read(twinChatProvider.notifier).askQuestion('   ');
        expect(emittedStates, isEmpty);
        verifyNever(
          () => twinRepository.ask(
            message: any(named: 'message'),
            sessionId: any(named: 'sessionId'),
          ),
        );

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

        container.read(twinChatProvider.notifier).resetConversation();
        expect(container.read(twinChatProvider), TwinChatNotifier.initialState);
      },
    );
  });
}
