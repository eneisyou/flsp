// =============================================================================
// 【L1 文件定位】纯 Bloc 三域完整单元测试套件（fl_app_client_bloc/test/bloc_suite_test.dart）
// -----------------------------------------------------------------------------
// - 职责：使用 `bloc_test` 与零代码生成的 `mocktail` 替身库，完整验证纯 Bloc 对照应用中的
//   三个事件驱动状态机（`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`）的核心状态流转，包括
//   在线加载、离线演示降级、技能分类筛选、访客留言提交、项目乐观点赞校准以及 AI 多轮问答与重置。
// - 测试边界设计：
//   由于并发请求与断网兜底已下沉到 `da_pkg_common` 的三大 Repository，本测试套件直接面向
//   Repository 接口打桩，只检验状态机本身的事件编排与不可变状态迁移，定位问题一目了然。
// - 上下游联动：
//   * 被测源码：`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`；
//   * 替身依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:bloc_test/bloc_test.dart';
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_bloc/features/resume/bloc/resume_bloc.dart';
import 'package:fl_app_client_bloc/features/twin/bloc/twin_chat_bloc.dart';
import 'package:fl_app_client_bloc/features/visitor/bloc/visitor_bloc.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

/// 简历数据仓储的 Mock 替身类，用来隔离真实网络并按测试场景返回在线或离线快照。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储的 Mock 替身类，用来模拟首屏加载、留言提交与点赞同步返回。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的 Mock 替身类，用来模拟单轮问答响应并避免真实等待延迟。
class MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  setUpAll(() {
    // 为 `mocktail` 的 `any()` 匹配器注册自定义值对象兜底样例，防止参数匹配阶段报错。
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

  group('ResumeBloc', () {
    blocTest<ResumeBloc, ResumeState>(
      'emits [loading, loaded] with online snapshot when loadResumeSnapshot returns live data',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return ResumeBloc(resumeRepository);
      },
      act: (bloc) => bloc.add(const ResumeEvent.started()),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.bundle.profile.fullName, 'fullName', 'Eneisyou')
            .having(
              (s) => s.analytics.totalProjects,
              'totalProjects',
              DemoResumeData.analytics.totalProjects,
            )
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isFalse),
      ],
    );

    blocTest<ResumeBloc, ResumeState>(
      'propagates demo fallback flag and notice when repository falls back offline',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: true,
            notice: ResumeRepository.demoFallbackNotice,
          ),
        );
        return ResumeBloc(resumeRepository);
      },
      act: (bloc) => bloc.add(const ResumeEvent.started()),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isTrue)
            .having(
              (s) => s.notice,
              'notice',
              ResumeRepository.demoFallbackNotice,
            ),
      ],
    );

    blocTest<ResumeBloc, ResumeState>(
      'updates selectedCategory immutably when skillFilterChanged is dispatched',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return ResumeBloc(resumeRepository);
      },
      act: (bloc) async {
        bloc.add(const ResumeEvent.started());
        await Future<void>.delayed(Duration.zero);
        bloc.add(const ResumeEvent.skillFilterChanged('Java / Spring'));
      },
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>().having(
          (s) => s.selectedCategory,
          'selectedCategory',
          isNull,
        ),
        isA<ResumeLoaded>().having(
          (s) => s.selectedCategory,
          'selectedCategory',
          'Java / Spring',
        ),
      ],
    );
  });

  group('VisitorBloc', () {
    blocTest<VisitorBloc, VisitorState>(
      'loads initial messages and project stats when started is dispatched',
      build: () {
        when(() => visitorRepository.loadInitialData()).thenAnswer(
          (_) async => VisitorInitialResult(
            messages: DemoResumeData.visitorMessages,
            projectStats: DemoResumeData.initialProjectStats,
            isDemoMode: false,
          ),
        );
        return VisitorBloc(visitorRepository);
      },
      act: (bloc) => bloc.add(const VisitorEvent.started()),
      expect: () => <dynamic>[
        isA<VisitorState>().having((s) => s.isLoading, 'isLoading', isTrue),
        isA<VisitorState>()
            .having((s) => s.isLoading, 'isLoading', isFalse)
            .having(
              (s) => s.messages.length,
              'messages.length',
              DemoResumeData.visitorMessages.length,
            )
            .having(
              (s) => s.projectStats.containsKey('flsp-monorepo'),
              'has flsp-monorepo stats',
              isTrue,
            ),
      ],
    );

    blocTest<VisitorBloc, VisitorState>(
      'prepends submitted message, sets feedbackMessage, and clears it on feedbackCleared',
      build: () {
        final created = VisitorMessageDto(
          id: 99,
          visitorName: 'Alice',
          company: 'TechCorp',
          content: '很棒的 3D 简历架构！',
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
        return VisitorBloc(visitorRepository);
      },
      act: (bloc) async {
        bloc.add(
          const VisitorEvent.messageSubmitted(
            SubmitVisitorMessageRequest(
              visitorName: 'Alice',
              company: 'TechCorp',
              content: '很棒的 3D 简历架构！',
            ),
          ),
        );
        await Future<void>.delayed(Duration.zero);
        bloc.add(const VisitorEvent.feedbackCleared());
      },
      expect: () => <dynamic>[
        isA<VisitorState>().having(
          (s) => s.isSubmitting,
          'isSubmitting',
          isTrue,
        ),
        isA<VisitorState>()
            .having((s) => s.isSubmitting, 'isSubmitting', isFalse)
            .having((s) => s.messages.first.visitorName, 'first visitor', 'Alice')
            .having(
              (s) => s.feedbackMessage,
              'feedbackMessage',
              VisitorRepository.remoteSubmitFeedback,
            ),
        isA<VisitorState>().having(
          (s) => s.feedbackMessage,
          'cleared feedbackMessage',
          isNull,
        ),
      ],
    );

    blocTest<VisitorBloc, VisitorState>(
      'optimistically increments project like count and reconciles with remote count',
      build: () {
        when(
          () => visitorRepository.likeProject(
            'flsp-monorepo',
            fallback: any(named: 'fallback'),
          ),
        ).thenAnswer(
          (_) async => const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 15,
            viewCount: 120,
          ),
        );
        return VisitorBloc(visitorRepository);
      },
      act: (bloc) => bloc.add(const VisitorEvent.projectLiked('flsp-monorepo')),
      expect: () => <dynamic>[
        isA<VisitorState>()
            .having((s) => s.likedSlugs, 'likedSlugs', contains('flsp-monorepo'))
            .having(
              (s) => s.projectStats['flsp-monorepo']?.likeCount,
              'optimistic likeCount',
              1,
            ),
        isA<VisitorState>().having(
          (s) => s.projectStats['flsp-monorepo']?.likeCount,
          'reconciled likeCount',
          15,
        ),
      ],
    );
  });

  group('TwinChatBloc', () {
    blocTest<TwinChatBloc, TwinChatState>(
      'toggles isThinking around ask() and appends user + assistant entries',
      build: () {
        when(
          () => twinRepository.ask(
            message: '介绍一下 flsp 架构？',
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
            reply: 'flsp 采用平铺双栈 Monorepo 架构。',
            sessionId: 'session-bloc-1',
            provider: 'spring-ai-2.0',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: false,
            toolsUsed: <String>['queryResumeBundle'],
          ),
        );
        return TwinChatBloc(twinRepository);
      },
      act: (bloc) =>
          bloc.add(const TwinChatEvent.questionAsked('介绍一下 flsp 架构？')),
      expect: () => <dynamic>[
        isA<TwinChatState>()
            .having((s) => s.isThinking, 'isThinking', isTrue)
            .having((s) => s.messages.length, 'messages.length', 2)
            .having((s) => s.messages.last.isUser, 'last isUser', isTrue),
        isA<TwinChatState>()
            .having((s) => s.isThinking, 'isThinking', isFalse)
            .having((s) => s.sessionId, 'sessionId', 'session-bloc-1')
            .having((s) => s.messages.length, 'messages.length', 3)
            .having(
              (s) => s.messages.last.content,
              'assistant reply',
              'flsp 采用平铺双栈 Monorepo 架构。',
            ),
      ],
    );

    blocTest<TwinChatBloc, TwinChatState>(
      'resets conversation back to welcome entry on conversationReset',
      build: () {
        when(
          () => twinRepository.ask(
            message: any(named: 'message'),
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
            reply: '示例回答',
            sessionId: 'session-reset-1',
            provider: 'local-resume-snapshot',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: true,
          ),
        );
        return TwinChatBloc(twinRepository);
      },
      act: (bloc) async {
        bloc.add(const TwinChatEvent.questionAsked('你好'));
        await Future<void>.delayed(Duration.zero);
        bloc.add(const TwinChatEvent.conversationReset());
      },
      expect: () => <dynamic>[
        isA<TwinChatState>().having((s) => s.isThinking, 'isThinking', isTrue),
        isA<TwinChatState>().having((s) => s.messages.length, 'len', 3),
        TwinChatBloc.initialState,
      ],
    );
  });
}
