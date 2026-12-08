// =============================================================================
// 【文件定位】纯 Cubit 三域完整单元测试套件（fl_app_client_cubit/test/cubit_suite_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端单元测试层（test/），使用 `bloc_test` 与 `mocktail` 验证三大 Cubit 的完整状态流转。
// - 【作用与原理】
//   在测试中通过真实业务用例包装模拟数据仓储，重点验证：
//   1. `ResumeCubit`：首屏在线/离线加载、技能排序与分类提取、以及切换分类更新 `filteredSkills`；
//   2. `VisitorCubit`：首屏加载、空白提交被用例拦截不改列表、有效提交插入首位并清空提示、两阶段乐观点赞；
//   3. `TwinChatCubit`：提问时先开 `isThinking` 再追加 AI 回复，以及重置对话回到初始状态。
// - 【调用链路】
//   * 被测源码：`ResumeCubit`、`VisitorCubit`、`TwinChatCubit` 及 5 个真实领域用例；
//   * 模拟依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository`、`TwinRepository`。
// - 【对比学习】
//   与 `fl_app_client_bloc/test/bloc_suite_test.dart` 逐项对应，直观展示 Cubit 测试中
//   `act: (cubit) => cubit.load()` 相比 `bloc.add(const ResumeEvent.started())` 的简洁写法。
// =============================================================================

import 'package:bloc_test/bloc_test.dart';
import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/toggle_project_like_use_case.dart';
import 'package:fl_app_client_cubit/features/resume/cubit/resume_cubit.dart';
import 'package:fl_app_client_cubit/features/twin/cubit/twin_chat_cubit.dart';
import 'package:fl_app_client_cubit/features/visitor/cubit/visitor_cubit.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】数据仓储模拟替身声明

/// 简历数据仓储的模拟替身类，隔离真实网络请求并按需返回在线或离线结果。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储的模拟替身类，模拟首屏数据合并、留言提交与点赞计数同步。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储的模拟替身类，模拟问答回复并跳过离线等待时间。
class MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】三大 Cubit 状态流转测试套件

void main() {
  setUpAll(() {
    // 为强类型自定义参数注册默认值样例，供 `mocktail` 的 `any()` 参数匹配器使用。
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

  ResumeCubit createResumeCubit() => ResumeCubit(
    LoadResumeOverviewUseCase(resumeRepository),
    const FilterSkillsByCategoryUseCase(),
  );

  VisitorCubit createVisitorCubit() => VisitorCubit(
    visitorRepository,
    SubmitVisitorInquiryUseCase(visitorRepository),
    ToggleProjectLikeUseCase(visitorRepository),
  );

  TwinChatCubit createTwinChatCubit() =>
      TwinChatCubit(AskDigitalTwinUseCase(twinRepository));

  setUp(() {
    resumeRepository = MockResumeRepository();
    visitorRepository = MockVisitorRepository();
    twinRepository = MockTwinRepository();
  });

  group('ResumeCubit', () {
    blocTest<ResumeCubit, ResumeState>(
      'emits [loading, loaded] with sorted skills and categories when load() succeeds',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return createResumeCubit();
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
            .having(
              (s) => s.filteredSkills.length,
              'filteredSkills.length',
              DemoResumeData.skills.length,
            )
            .having((s) => s.skillCategories.first, 'first category', '全部')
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
        return createResumeCubit();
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
      'updates selectedCategory and recalculates filteredSkills when selectCategory() is called',
      build: () {
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (_) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return createResumeCubit();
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
        isA<ResumeLoaded>()
            .having(
              (s) => s.selectedCategory,
              'selectedCategory',
              'Flutter / Dart',
            )
            .having(
              (s) => s.filteredSkills.every(
                (skill) => skill.category == 'Flutter / Dart',
              ),
              'all filtered skills match category',
              isTrue,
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
        return createVisitorCubit();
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
      'emits validation feedback without appending message when inquiry is invalid',
      build: createVisitorCubit,
      act: (cubit) => cubit.submitMessage(
        const SubmitVisitorMessageRequest(
          visitorName: '   ',
          content: '测试无效留言',
        ),
      ),
      expect: () => <dynamic>[
        isA<VisitorState>().having(
          (s) => s.isSubmitting,
          'isSubmitting',
          isTrue,
        ),
        isA<VisitorState>()
            .having((s) => s.isSubmitting, 'isSubmitting', isFalse)
            .having((s) => s.messages, 'messages unchanged', isEmpty)
            .having(
              (s) => s.feedbackMessage,
              'validation feedback',
              SubmitVisitorInquiryUseCase.emptyVisitorNameFeedback,
            ),
      ],
      verify: (_) {
        verifyNever(() => visitorRepository.submitMessageDetailed(any()));
      },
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
        return createVisitorCubit();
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
        return createVisitorCubit();
      },
      act: (cubit) => cubit.likeProject('flsp-monorepo'),
      expect: () => <dynamic>[
        isA<VisitorState>()
            .having(
              (s) => s.likedSlugs,
              'likedSlugs',
              contains('flsp-monorepo'),
            )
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
        return createTwinChatCubit();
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
        return createTwinChatCubit();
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
