// =============================================================================
// 【文件定位】纯 Bloc 三域完整单元测试套件（fl_app_client_bloc/test/bloc_suite_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 状态机单元测试（`test/`）。
// - 【作用与原理】
//   使用 `bloc_test` 的 `blocTest<B, S>(...)` 与 `mocktail` 验证三大事件驱动状态机（`ResumeBloc`、`VisitorBloc`、
//   `TwinChatBloc`）与全部五个真实领域用例的协同流转，覆盖：
//   1. 简历在线加载、离线演示模式标记、技能排序、`skillCategories` 提取与按分类筛选 `filteredSkills`；
//   2. 访客首屏加载、空表单拦截、合法留言提交与清零提示、以及项目两阶段乐观点赞与后端计数校准；
//   3. AI 数字分身问答期间的 `isThinking` 开关切换、用户/AI 气泡追加、会话编号保持与重置会话。
// - 【调用链路】
//   * 本地离线验证：在 `fl_app_client_bloc/` 目录运行 `flutter test test/bloc_suite_test.dart`；
//   * CI 质量门禁：由 `.github/workflows/put.yaml` 自动执行。
// =============================================================================

// 引入 Bloc 官方测试工具，使用 `blocTest<Bloc, State>` 自动管理状态机订阅、断言状态序列并关闭 Bloc。
import 'package:bloc_test/bloc_test.dart';
// 引入纯 Dart 共享数据层，获取仓储接口类型、DTO 模型与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 5 个真实 Domain 用例（本套件只 Mock 最底层仓储，用例与 Bloc 均走真实生产代码）。
import 'package:fl_app_client_bloc/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_bloc/domain/usecases/toggle_project_like_use_case.dart';
// 引入待测的三个事件驱动 Bloc。
import 'package:fl_app_client_bloc/features/resume/bloc/resume_bloc.dart';
import 'package:fl_app_client_bloc/features/twin/bloc/twin_chat_bloc.dart';
import 'package:fl_app_client_bloc/features/visitor/bloc/visitor_bloc.dart';
// 引入 Flutter 测试框架断言工具。
import 'package:flutter_test/flutter_test.dart';
// 引入 Mock 工具 `mocktail`。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身定义

/// 简历数据仓储模拟替身，用于控制在线返回与离线降级快照。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身，用于模拟首屏加载、留言提交和点赞同步结果。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身，用于模拟单轮问答返回并跳过真实网络等待。
class MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】三大 Bloc 状态流转测试套件

/// 三大 Bloc 状态机集成单测入口。
void main() {
  setUpAll(() {
    // 为 `mocktail` 的 `any()` 匹配器注册自定义值对象样例，满足 Dart 空安全参数匹配校验。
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

  // 每条用例独立实例化三套 Mock 仓储，避免调用记录跨用例污染。
  late MockResumeRepository resumeRepository;
  late MockVisitorRepository visitorRepository;
  late MockTwinRepository twinRepository;

  /// 组装注入了真实简历用例的待测 `ResumeBloc`。
  ResumeBloc buildResumeBloc() => ResumeBloc(
    LoadResumeOverviewUseCase(resumeRepository),
    const FilterSkillsByCategoryUseCase(),
  );

  /// 组装注入了真实访客提交/点赞用例的待测 `VisitorBloc`。
  VisitorBloc buildVisitorBloc() => VisitorBloc(
    visitorRepository,
    SubmitVisitorInquiryUseCase(visitorRepository),
    ToggleProjectLikeUseCase(visitorRepository),
  );

  /// 组装注入了真实数字分身提问用例的待测 `TwinChatBloc`。
  TwinChatBloc buildTwinChatBloc() =>
      TwinChatBloc(AskDigitalTwinUseCase(twinRepository));

  setUp(() {
    resumeRepository = MockResumeRepository();
    visitorRepository = MockVisitorRepository();
    twinRepository = MockTwinRepository();
  });

  // 测试组 1：简历状态机 `ResumeBloc`。
  group('ResumeBloc', () {
    blocTest<ResumeBloc, ResumeState>(
      'emits [loading, loaded] with sorted overview, skillCategories, and filteredSkills',
      build: () {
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
        return buildResumeBloc();
      },
      act: (
        // `blocTest` 构造出的被测 `ResumeBloc` 实例。
        bloc,
      ) => bloc.add(const ResumeEvent.started()),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        isA<ResumeLoaded>()
            .having((s) => s.bundle.profile.fullName, 'fullName', 'Eneisyou')
            .having(
              (s) => s.analytics.totalProjects,
              'totalProjects',
              DemoResumeData.analytics.totalProjects,
            )
            .having((s) => s.skillCategories.first, 'first category', '全部')
            .having(
              (s) => s.filteredSkills.length,
              'initial filteredSkills length',
              DemoResumeData.bundle.skills.length,
            )
            .having((s) => s.usingDemoFallback, 'usingDemoFallback', isFalse),
      ],
    );

    blocTest<ResumeBloc, ResumeState>(
      'propagates demo fallback flag and notice when repository falls back offline',
      build: () {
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
        return buildResumeBloc();
      },
      act: (
        // 被测 `ResumeBloc` 实例。
        bloc,
      ) => bloc.add(const ResumeEvent.started()),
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
      'updates selectedCategory and recomputes filteredSkills when skillFilterChanged is dispatched',
      build: () {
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
        return buildResumeBloc();
      },
      act:
          (
            // 被测 `ResumeBloc` 实例：先加载完成进入 `ResumeLoaded`，再派发分类切换事件验证重算。
            bloc,
          ) async {
            final targetCategory = DemoResumeData.bundle.skills.first.category;
            bloc.add(const ResumeEvent.started());
            await Future<void>.delayed(Duration.zero);
            bloc.add(ResumeEvent.skillFilterChanged(targetCategory));
          },
      expect: () {
        final targetCategory = DemoResumeData.bundle.skills.first.category;
        return <dynamic>[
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
                targetCategory,
              )
              .having(
                (s) => s.filteredSkills.every(
                  (skill) => skill.category == targetCategory,
                ),
                'all filtered skills match selected category',
                isTrue,
              ),
        ];
      },
    );
  });

  // 测试组 2：访客互动状态机 `VisitorBloc`。
  group('VisitorBloc', () {
    blocTest<VisitorBloc, VisitorState>(
      'loads initial messages and project stats when started is dispatched',
      build: () {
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
        return buildVisitorBloc();
      },
      act: (
        // 被测 `VisitorBloc` 实例。
        bloc,
      ) => bloc.add(const VisitorEvent.started()),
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
      'emits validation feedback without appending a message when request is invalid',
      build: buildVisitorBloc,
      act:
          (
            // 被测 `VisitorBloc` 实例：派发空白称呼请求，验证用例拦截并仅写回中文校验提示。
            bloc,
          ) => bloc.add(
            const VisitorEvent.messageSubmitted(
              SubmitVisitorMessageRequest(visitorName: '   ', content: '测试留言'),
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
            .having((s) => s.messages, 'messages remain empty', isEmpty)
            .having(
              (s) => s.feedbackMessage,
              'validation feedback',
              SubmitVisitorInquiryUseCase.missingVisitorNameMessage,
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
          (
            // Mock 调用上下文对象。
            _,
          ) async => VisitorSubmitResult(
            message: created,
            isDemoMode: false,
            feedbackMessage: VisitorRepository.remoteSubmitFeedback,
          ),
        );
        return buildVisitorBloc();
      },
      act:
          (
            // 被测 `VisitorBloc` 实例：先提交合法留言，再派发清零提示事件验证一次性消费。
            bloc,
          ) async {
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
            .having(
              (s) => s.messages.first.visitorName,
              'first visitor',
              'Alice',
            )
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
          (
            // Mock 调用上下文对象。
            _,
          ) async => const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 15,
            viewCount: 120,
          ),
        );
        return buildVisitorBloc();
      },
      act: (
        // 被测 `VisitorBloc` 实例：验证先后经历「本地立即加一至 1」与「后端返回 15 覆盖校准」。
        bloc,
      ) => bloc.add(const VisitorEvent.projectLiked('flsp-monorepo')),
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
          15,
        ),
      ],
    );
  });

  // 测试组 3：AI 数字分身状态机 `TwinChatBloc`。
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
          (
            // Mock 调用上下文对象。
            _,
          ) async => const TwinReplyResult(
            reply: 'flsp 采用平铺双栈 Monorepo 架构。',
            sessionId: 'session-bloc-1',
            provider: 'spring-ai-2.0',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: false,
            toolsUsed: <String>['queryResumeBundle'],
          ),
        );
        return buildTwinChatBloc();
      },
      act: (
        // 被测 `TwinChatBloc` 实例。
        bloc,
      ) => bloc.add(const TwinChatEvent.questionAsked('介绍一下 flsp 架构？')),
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
          (
            // Mock 调用上下文对象。
            _,
          ) async => const TwinReplyResult(
            reply: '示例回答',
            sessionId: 'session-reset-1',
            provider: 'local-resume-snapshot',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: true,
          ),
        );
        return buildTwinChatBloc();
      },
      act:
          (
            // 被测 `TwinChatBloc` 实例：先完成一轮提问，再派发重置事件验证恢复初始常量。
            bloc,
          ) async {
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
