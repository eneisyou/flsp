// =============================================================================
// 【L1 文件定位】纯 Dart `ProviderContainer` 毫秒级单元测试套件（fl_app_client_riverpod/test/riverpod_suite_test.dart）
// -----------------------------------------------------------------------------
// - 职责：展示 Riverpod 最具吸引力的测试优势——**完全不需要启动 Widget 树或 `pumpWidget`**，
//   直接构造轻量的 `ProviderContainer(overrides: [...])`，即可在纯 Dart 环境下毫秒级验证：
//   1) `resumeSnapshotProvider`（`AsyncNotifier` 自动管理在线加载、离线降级与手动刷新）；
//   2) `filteredSkillsProvider`（派生组合 Provider 随上游选中分类变化自动重算）；
//   3) `projectBySlugProvider(slug)`（Family 带参 Provider 按 slug 精确查询与缺失兜底）；
//   4) `visitorProvider`（并发加载、表单提交、一次性反馈清理与两阶段乐观点赞）；
//   5) `twinChatProvider`（多轮问答、`isThinking` 状态翻转追踪与会话一键重置）。
// - 上下游联动：
//   * 被测源码：`data_providers.dart`、`resume_providers.dart`、`visitor_provider.dart`、`twin_chat_provider.dart`；
//   * 替身依赖：`da_pkg_common` 中的三大仓储类（通过 `overrideWithValue` 局部注入容器）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/features/resume/provider/resume_providers.dart';
import 'package:fl_app_client_riverpod/features/twin/provider/twin_chat_provider.dart';
import 'package:fl_app_client_riverpod/features/visitor/provider/visitor_provider.dart';
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

/// 简历数据仓储的 Mock 替身类，用来在容器覆写中模拟在线数据或离线降级快照。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储的 Mock 替身类，用来模拟留言提交与项目点赞计数校准。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的 Mock 替身类，用来零延迟返回模拟回答与工具溯源信息。
class MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  setUpAll(() {
    // 为 `mocktail` 的 `any()` 匹配器注册自定义值对象兜底样例，保证强类型参数打桩正常生效。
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

  /// 辅助工厂：创建已覆写三大仓储的独立 `ProviderContainer`，并自动注册 `addTearDown` 防止测试串扰。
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
      'loads online resume snapshot via AsyncNotifier and supports manual refresh',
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

        // 模拟后续后端断开后执行刷新，验证 `AsyncNotifier.refresh()` 正确切到离线演示模式。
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
      'filteredSkillsProvider automatically recomputes when selectedSkillCategoryProvider changes',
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

        // 保持派生 Provider 活跃监听，验证上游分类切换时下游会自动触发重算。
        final subscription = container.listen<List<SkillDto>>(
          filteredSkillsProvider,
          (_, _) {},
          fireImmediately: true,
        );
        addTearDown(subscription.close);

        expect(subscription.read().length, DemoResumeData.skills.length);

        // 选中某个具体技能分类后，派生结果只保留该分类条目。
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

        // 传 `null` 清除筛选条件后，自动恢复全量技能列表。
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
      'loads initial data, submits message with feedback, and clears feedback cleanly',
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
          content: 'Riverpod 的原生 DI 和派生状态太顺手了！',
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

        await container
            .read(visitorProvider.notifier)
            .submitMessage(
              const SubmitVisitorMessageRequest(
                visitorName: 'Carol',
                company: 'RiverLabs',
                content: 'Riverpod 的原生 DI 和派生状态太顺手了！',
              ),
            );
        expect(container.read(visitorProvider).messages.first.visitorName, 'Carol');
        expect(
          container.read(visitorProvider).feedbackMessage,
          VisitorRepository.remoteSubmitFeedback,
        );

        container.read(visitorProvider.notifier).clearFeedback();
        expect(container.read(visitorProvider).feedbackMessage, isNull);
      },
    );

    test(
      'optimistically increments project like count and reconciles with remote stats',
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

        // 断言经历了“瞬间本地加一”与“后端权威计数 33 覆盖校准”两个连续状态。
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
      'flips isThinking around askQuestion() and resets cleanly on resetConversation()',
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

        await container
            .read(twinChatProvider.notifier)
            .askQuestion('为什么选择 Riverpod？');

        expect(emittedStates.length, 2);
        expect(emittedStates.first.isThinking, isTrue);
        expect(emittedStates.first.messages.length, 2);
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
