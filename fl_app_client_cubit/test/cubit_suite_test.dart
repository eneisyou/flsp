// =============================================================================
// 【L1 文件定位】纯 Cubit 三域完整单元测试套件（fl_app_client_cubit/test/cubit_suite_test.dart）
// -----------------------------------------------------------------------------
// - 职责：使用 `bloc_test` 与 `mocktail` 完整覆盖 `ResumeCubit`、`VisitorCubit` 与
//   `TwinChatCubit` 的核心方法调用与不可变状态流转；与 `fl_app_client_bloc/test/bloc_suite_test.dart`
//   形成一对一镜像，直观展示 `act: (cubit) => cubit.load()` 相比 `bloc.add(Event)` 的轻量写法。
// - 上下游联动：
//   * 被测源码：`ResumeCubit`、`VisitorCubit`、`TwinChatCubit`；
//   * 替身依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:bloc_test/bloc_test.dart';
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/features/resume/cubit/resume_cubit.dart';
import 'package:fl_app_client_cubit/features/twin/cubit/twin_chat_cubit.dart';
import 'package:fl_app_client_cubit/features/visitor/cubit/visitor_cubit.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

/// 简历数据仓储的 Mock 替身类，隔离真实网络请求并按需返回在线或离线结果。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储的 Mock 替身类，模拟首屏数据合并、留言提交与点赞计数同步。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的 Mock 替身类，模拟问答响应并消除离线演示等待延迟。
class MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  setUpAll(() {
    // 注册自定义值对象兜底样例，让 `mocktail` 的 `any()` 匹配器能够正常校验强类型参数。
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

  group('ResumeCubit', () {
    blocTest<ResumeCubit, ResumeState>(
      'emits [loading, loaded] with online snapshot when load() succeeds',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return ResumeCubit(resumeRepository);
      },
      act: (cubit) => cubit.load(),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.bundle.profile.fullName, 'fullName', 'Eneisyou')
            .having(
              (s) => s.analytics.totalSkills,
              'totalSkills',
              DemoResumeData.analytics.totalSkills,
            )
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isFalse),
      ],
    );

    blocTest<ResumeCubit, ResumeState>(
      'marks usingDemoFallback when repository returns offline snapshot',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: true,
            notice: ResumeRepository.demoFallbackNotice,
          ),
        );
        return ResumeCubit(resumeRepository);
      },
      act: (cubit) => cubit.load(),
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

    blocTest<ResumeCubit, ResumeState>(
      'updates selectedCategory directly when selectCategory() is called',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return ResumeCubit(resumeRepository);
      },
      act: (cubit) async {
        await cubit.load();
        cubit.selectCategory('Flutter / Dart');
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
          'Flutter / Dart',
        ),
      ],
    );
  });

  group('VisitorCubit', () {
    blocTest<VisitorCubit, VisitorState>(
      'loads initial visitor messages and project stats via loadInitial()',
      build: () {
        when(() => visitorRepository.loadInitialData()).thenAnswer(
          (_) async => VisitorInitialResult(
            messages: DemoResumeData.visitorMessages,
            projectStats: DemoResumeData.initialProjectStats,
            isDemoMode: false,
          ),
        );
        return VisitorCubit(visitorRepository);
      },
      act: (cubit) => cubit.loadInitial(),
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

    blocTest<VisitorCubit, VisitorState>(
      'prepends submitted message and clears feedbackMessage via clearFeedback()',
      build: () {
        final created = VisitorMessageDto(
          id: 108,
          visitorName: 'Bob',
          company: 'CloudLab',
          content: 'Cubit 版本非常清爽！',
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
        return VisitorCubit(visitorRepository);
      },
      act: (cubit) async {
        await cubit.submitMessage(
          const SubmitVisitorMessageRequest(
            visitorName: 'Bob',
            company: 'CloudLab',
            content: 'Cubit 版本非常清爽！',
          ),
        );
        cubit.clearFeedback();
      },
      expect: () => <dynamic>[
        isA<VisitorState>().having(
          (s) => s.isSubmitting,
          'isSubmitting',
          isTrue,
        ),
        isA<VisitorState>()
            .having((s) => s.isSubmitting, 'isSubmitting', isFalse)
            .having((s) => s.messages.first.visitorName, 'first visitor', 'Bob')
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

    blocTest<VisitorCubit, VisitorState>(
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
            likeCount: 22,
            viewCount: 160,
          ),
        );
        return VisitorCubit(visitorRepository);
      },
      act: (cubit) => cubit.likeProject('flsp-monorepo'),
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
          22,
        ),
      ],
    );
  });

  group('TwinChatCubit', () {
    blocTest<TwinChatCubit, TwinChatState>(
      'updates isThinking and appends user + assistant entries on askQuestion()',
      build: () {
        when(
          () => twinRepository.ask(
            message: '你在 Java 25 有哪些实践？',
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
            reply: '使用 Java 25 虚拟线程与 ScopedValue 支撑高并发。',
            sessionId: 'session-cubit-1',
            provider: 'spring-ai-2.0',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: false,
            toolsUsed: <String>['querySkillsMatrix'],
          ),
        );
        return TwinChatCubit(twinRepository);
      },
      act: (cubit) => cubit.askQuestion('你在 Java 25 有哪些实践？'),
      expect: () => <dynamic>[
        isA<TwinChatState>()
            .having((s) => s.isThinking, 'isThinking', isTrue)
            .having((s) => s.messages.length, 'messages.length', 2),
        isA<TwinChatState>()
            .having((s) => s.isThinking, 'isThinking', isFalse)
            .having((s) => s.sessionId, 'sessionId', 'session-cubit-1')
            .having((s) => s.messages.length, 'messages.length', 3)
            .having(
              (s) => s.messages.last.content,
              'assistant reply',
              '使用 Java 25 虚拟线程与 ScopedValue 支撑高并发。',
            ),
      ],
    );

    blocTest<TwinChatCubit, TwinChatState>(
      'restores initialState when resetConversation() is called',
      build: () {
        when(
          () => twinRepository.ask(
            message: any(named: 'message'),
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (_) async => const TwinReplyResult(
            reply: '离线演示回答',
            sessionId: 'session-cubit-reset',
            provider: 'local-resume-snapshot',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: true,
          ),
        );
        return TwinChatCubit(twinRepository);
      },
      act: (cubit) async {
        await cubit.askQuestion('测试重置');
        cubit.resetConversation();
      },
      expect: () => <dynamic>[
        isA<TwinChatState>().having((s) => s.isThinking, 'isThinking', isTrue),
        isA<TwinChatState>().having((s) => s.messages.length, 'len', 3),
        TwinChatCubit.initialState,
      ],
    );
  });
}
