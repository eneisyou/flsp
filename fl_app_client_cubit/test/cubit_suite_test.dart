// =============================================================================
// 【文件定位】纯 Cubit 三域完整单元测试套件（fl_app_client_cubit/test/cubit_suite_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端单元测试层（PUT / test/），使用 `bloc_test` 与 `mocktail` 校验三大 Cubit 的
//   完整状态流转序列。
// - 【作用与原理】
//   本套件不在 Cubit 层模拟业务用例，而是用 5 个真实领域用例包住 3 个模拟数据仓储来驱动
//   三大 Cubit，共覆盖 9 条 `blocTest` 状态流断言：
//   1. `ResumeCubit`（3 条）：在线首屏加载（`loading -> loaded`）、离线演示降级标志与提示语透传、
//      调用 `selectCategory('Flutter / Dart')` 同步刷新 `selectedCategory` 与 `filteredSkills`；
//   2. `VisitorCubit`（4 条）：首屏并发加载留言与点赞表、空白称呼提交被用例拦截不污染列表且不调仓储、
//      有效提交把新留言置顶插入并经 `clearFeedback()` 清空提示、两阶段乐观点赞（先本地 1 再对齐远端 22）；
//   3. `TwinChatCubit`（2 条）：发起提问先开启 `isThinking` 并展示用户气泡再追加 AI 回复、
//      调用 `resetConversation()` 完整恢复为 `TwinChatCubit.initialState`。
// - 【调用链路】
//   * 触发方式：`cd fl_app_client_cubit && flutter test test/cubit_suite_test.dart`
//     以及 `.github/workflows/put.yaml` 前端 PUT 作业；
//   * 被测源码：`fl_app_client_cubit/lib/features/{resume,visitor,twin}/cubit/*_cubit.dart`
//     及 `fl_app_client_cubit/lib/domain/usecases/` 全部 5 个真实领域用例；
//   * 模拟依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository`、`TwinRepository`。
// - 【对比学习】
//   与 `fl_app_client_bloc/test/bloc_suite_test.dart` 逐项对称，可直接对比 Cubit 测试中
//   `act: (cubit) => cubit.load()` 与 Bloc 测试中 `act: (bloc) => bloc.add(const ResumeEvent.started())`。
// =============================================================================

// 引入 `bloc_test` 测试辅助库，提供 `blocTest<Cubit, State>(...)` 断言完整状态流序列。
import 'package:bloc_test/bloc_test.dart';
// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供仓储类型、DTO 与 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 5 个真实领域业务用例，与三大 Cubit 联合测试以验证真实业务规则与状态管理协作。
import 'package:fl_app_client_cubit/domain/usecases/ask_digital_twin_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/filter_skills_by_category_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/load_resume_overview_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/submit_visitor_inquiry_use_case.dart';
import 'package:fl_app_client_cubit/domain/usecases/toggle_project_like_use_case.dart';
// 引入被测的三大方法驱动状态管理器及其不可变状态类。
import 'package:fl_app_client_cubit/features/resume/cubit/resume_cubit.dart';
import 'package:fl_app_client_cubit/features/twin/cubit/twin_chat_cubit.dart';
import 'package:fl_app_client_cubit/features/visitor/cubit/visitor_cubit.dart';
// 引入 Flutter 测试框架，提供 `group`、`setUpAll`、`setUp`、`isA`、`isTrue`、`isFalse`、`isNull`、`contains` 等匹配器。
import 'package:flutter_test/flutter_test.dart';
// 引入 `mocktail` 模拟库，提供 `Mock`、`when`、`any`、`verifyNever` 与 `registerFallbackValue`。
import 'package:mocktail/mocktail.dart';

// 【分区】数据仓储模拟替身声明

/// 简历数据仓储模拟替身类，隔离真实 HTTP 请求并按测试需要返回在线或离线结果。
class MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身类，模拟首屏数据并发加载、留言提交与点赞计数远端对齐。
class MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身类，模拟在线/离线问答回复并跳过本地演示等待延时。
class MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】三大 Cubit 状态流转单元测试主入口

/// 注册并运行 `ResumeCubit`、`VisitorCubit` 与 `TwinChatCubit` 的全部状态流转单元测试。
void main() {
  // 在套件执行前注册自定义参数类型的回退样例，供 `mocktail` 的 `any()` 匹配器使用。
  setUpAll(() {
    // 为 `VisitorRepository.likeProject(..., fallback: any(named: 'fallback'))` 注册 `ProjectLikeStatsDto` 回退值。
    registerFallbackValue(
      const ProjectLikeStatsDto(projectSlug: 'fallback-project'),
    );
    // 为 `VisitorRepository.submitMessageDetailed(any())` 注册 `SubmitVisitorMessageRequest` 回退值。
    registerFallbackValue(
      const SubmitVisitorMessageRequest(
        visitorName: 'Fallback Visitor',
        content: 'Fallback content',
      ),
    );
  });

  // 声明三条测试组共用的模拟仓储变量，由下方 `setUp` 在每条用例执行前重新实例化。
  late MockResumeRepository resumeRepository;
  late MockVisitorRepository visitorRepository;
  late MockTwinRepository twinRepository;

  // 工厂辅助函数：用真实简历加载用例和技能筛选用例包装模拟仓储构造 `ResumeCubit`。
  ResumeCubit createResumeCubit() => ResumeCubit(
    LoadResumeOverviewUseCase(resumeRepository),
    const FilterSkillsByCategoryUseCase(),
  );

  // 工厂辅助函数：用模拟访客仓储及两个真实访客用例构造 `VisitorCubit`。
  VisitorCubit createVisitorCubit() => VisitorCubit(
    visitorRepository,
    SubmitVisitorInquiryUseCase(visitorRepository),
    ToggleProjectLikeUseCase(visitorRepository),
  );

  // 工厂辅助函数：用真实 AI 问答用例包装模拟数字分身仓储构造 `TwinChatCubit`。
  TwinChatCubit createTwinChatCubit() =>
      TwinChatCubit(AskDigitalTwinUseCase(twinRepository));

  // 每条 `blocTest` 启动前重建模拟仓储，避免上一条测试的打桩或调用记录影响下一条。
  setUp(() {
    resumeRepository = MockResumeRepository();
    visitorRepository = MockVisitorRepository();
    twinRepository = MockTwinRepository();
  });

  // 第一组：测试 `ResumeCubit` 的首屏在线加载、离线降级与按分类筛选技能。
  group('ResumeCubit', () {
    blocTest<ResumeCubit, ResumeState>(
      'emits [loading, loaded] with sorted skills and categories when load() succeeds',
      build: () {
        // 打桩：模拟后端在线返回演示简历主包与统计报表（`isDemoMode: false`）。
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return createResumeCubit();
      },
      act: (
        // 由 `blocTest` 注入的当前被测 `ResumeCubit` 实例。
        cubit,
      ) => cubit.load(),
      expect: () => <dynamic>[
        // 第一帧应先发出加载中状态。
        const ResumeState.loading(),
        // 第二帧应发出已加载状态，包含正确姓名、技能总数、全量排序技能、以 `'全部'` 开头的分类且非离线模式。
        isA<ResumeLoaded>()
            .having(
              // 读取个人资料姓名用于断言。
              (s) => s.bundle.profile.fullName,
              'fullName',
              'Eneisyou',
            )
            .having(
              // 读取统计报表技能总数用于断言。
              (s) => s.analytics.totalSkills,
              'totalSkills',
              DemoResumeData.analytics.totalSkills,
            )
            .having(
              // 读取筛选用例算出的初始技能列表长度用于断言。
              (s) => s.filteredSkills.length,
              'filteredSkills.length',
              DemoResumeData.skills.length,
            )
            .having(
              // 断言分类标签首位固定为 `'全部'`。
              (s) => s.skillCategories.first,
              'first category',
              '全部',
            )
            .having(
              // 断言在线加载时 `usingDemoFallback` 为 `false`。
              (s) => s.usingDemoFallback,
              'usingDemoFallback',
              isFalse,
            ),
      ],
    );

    blocTest<ResumeCubit, ResumeState>(
      'marks usingDemoFallback when repository returns offline snapshot',
      build: () {
        // 打桩：模拟后端离线触发本地演示快照降级并返回中文提示语。
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: true,
            notice: ResumeRepository.demoFallbackNotice,
          ),
        );
        return createResumeCubit();
      },
      act: (
        // 当前被测 `ResumeCubit` 实例。
        cubit,
      ) => cubit.load(),
      expect: () => <dynamic>[
        const ResumeState.loading(),
        // 断言离线标志 `usingDemoFallback` 置为 `true` 且完整保留 `notice` 文案。
        isA<ResumeLoaded>()
            .having(
              // 读取离线降级布尔标志用于断言。
              (s) => s.usingDemoFallback,
              'usingDemoFallback',
              isTrue,
            )
            .having(
              // 读取离线中文提示文案用于断言。
              (s) => s.notice,
              'notice',
              ResumeRepository.demoFallbackNotice,
            ),
      ],
    );

    blocTest<ResumeCubit, ResumeState>(
      'updates selectedCategory and recalculates filteredSkills when selectCategory() is called',
      build: () {
        // 打桩：模拟首屏简历在线加载成功。
        when(() => resumeRepository.loadResumeSnapshot()).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const ResumeLoadResult(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            isDemoMode: false,
          ),
        );
        return createResumeCubit();
      },
      act:
          (
            // 当前被测 `ResumeCubit` 实例：先等待首屏加载完成，再同步切换分类为 `'Flutter / Dart'`。
            cubit,
          ) async {
            await cubit.load();
            cubit.selectCategory('Flutter / Dart');
          },
      expect: () => <dynamic>[
        const ResumeState.loading(),
        // 首次加载完成时 `selectedCategory` 为 `null`（展示全部技能）。
        isA<ResumeLoaded>().having(
          // 读取初始选中的分类字段用于断言。
          (s) => s.selectedCategory,
          'selectedCategory',
          isNull,
        ),
        // 切换分类后 `selectedCategory` 变为 `'Flutter / Dart'`，且 `filteredSkills` 每项都属于该分类。
        isA<ResumeLoaded>()
            .having(
              // 读取切换后的分类字段用于断言。
              (s) => s.selectedCategory,
              'selectedCategory',
              'Flutter / Dart',
            )
            .having(
              // 检查筛选结果中的每一项技能都精确匹配目标分类。
              (s) => s.filteredSkills.every(
                // 逐项检查技能对象的分类名是否等于 `'Flutter / Dart'`。
                (skill) => skill.category == 'Flutter / Dart',
              ),
              'all filtered skills match category',
              isTrue,
            ),
      ],
    );
  });

  // 第二组：测试 `VisitorCubit` 的首屏并发加载、空白表单拦截、成功提交加清提示以及两阶段乐观点赞。
  group('VisitorCubit', () {
    blocTest<VisitorCubit, VisitorState>(
      'loads initial visitor messages and project stats via loadInitial()',
      build: () {
        // 打桩：模拟仓储并发返回演示留言墙与项目点赞统计表。
        when(() => visitorRepository.loadInitialData()).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => VisitorInitialResult(
            messages: DemoResumeData.visitorMessages,
            projectStats: DemoResumeData.initialProjectStats,
            isDemoMode: false,
          ),
        );
        return createVisitorCubit();
      },
      act: (
        // 当前被测 `VisitorCubit` 实例。
        cubit,
      ) => cubit.loadInitial(),
      expect: () => <dynamic>[
        // 第一帧开启 `isLoading: true`。
        isA<VisitorState>().having(
          // 读取首屏加载开关用于断言。
          (s) => s.isLoading,
          'isLoading',
          isTrue,
        ),
        // 第二帧关闭 `isLoading: false` 并填入留言列表和 `flsp-monorepo` 的点赞统计。
        isA<VisitorState>()
            .having(
              // 断言加载完成标志已复位。
              (s) => s.isLoading,
              'isLoading',
              isFalse,
            )
            .having(
              // 断言公开留言数量与仓储返回一致。
              (s) => s.messages.length,
              'messages.length',
              DemoResumeData.visitorMessages.length,
            )
            .having(
              // 断言项目统计表已包含核心项目 `flsp-monorepo`。
              (s) => s.projectStats.containsKey('flsp-monorepo'),
              'has flsp-monorepo stats',
              isTrue,
            ),
      ],
    );

    blocTest<VisitorCubit, VisitorState>(
      'emits validation feedback without appending message when inquiry is invalid',
      build: createVisitorCubit,
      act:
          (
            // 当前被测 `VisitorCubit` 实例：提交称呼全为空格的无效表单请求。
            cubit,
          ) => cubit.submitMessage(
            const SubmitVisitorMessageRequest(
              visitorName: '   ',
              content: '测试无效留言',
            ),
          ),
      expect: () => <dynamic>[
        // 第一帧进入提交中状态。
        isA<VisitorState>().having(
          // 读取提交中开关用于断言。
          (s) => s.isSubmitting,
          'isSubmitting',
          isTrue,
        ),
        // 第二帧结束提交态、保持留言列表为空，并携带称呼必填提示文案。
        isA<VisitorState>()
            .having(
              // 断言提交态已关闭。
              (s) => s.isSubmitting,
              'isSubmitting',
              isFalse,
            )
            .having(
              // 断言无效留言未被插入留言墙。
              (s) => s.messages,
              'messages unchanged',
              isEmpty,
            )
            .having(
              // 断言一次性反馈文案等于用例常量 `emptyVisitorNameFeedback`。
              (s) => s.feedbackMessage,
              'validation feedback',
              SubmitVisitorInquiryUseCase.emptyVisitorNameFeedback,
            ),
      ],
      verify:
          (
            // `blocTest` 回调传入的 `VisitorCubit` 实例，此处仅校验模拟仓储未被调用。
            _,
          ) {
            // 断言在用例前置校验被拦截后，从未发起过仓储提交请求。
            verifyNever(() => visitorRepository.submitMessageDetailed(any()));
          },
    );

    blocTest<VisitorCubit, VisitorState>(
      'prepends submitted message and clears feedbackMessage via clearFeedback()',
      build: () {
        // 准备仓储模拟返回的已落库访客留言。
        final created = VisitorMessageDto(
          id: 108,
          visitorName: 'Bob',
          company: 'CloudLab',
          content: 'Cubit 版本非常清爽！',
          approved: true,
          createdAt: DateTime(2026, 12, 3),
        );
        // 打桩：模拟远端提交成功。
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
        return createVisitorCubit();
      },
      act:
          (
            // 当前被测 `VisitorCubit` 实例：先提交有效留言，再调用 `clearFeedback()` 模拟弹窗消费提示。
            cubit,
          ) async {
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
          // 第一帧开启提交态。
          (s) => s.isSubmitting,
          'isSubmitting',
          isTrue,
        ),
        // 第二帧结束提交态、将新留言置顶插入列表首位，并写入远端提交确认提示。
        isA<VisitorState>()
            .having(
              // 断言提交态已关闭。
              (s) => s.isSubmitting,
              'isSubmitting',
              isFalse,
            )
            .having(
              // 断言列表第一条即为刚提交的访客 `'Bob'`。
              (s) => s.messages.first.visitorName,
              'first visitor',
              'Bob',
            )
            .having(
              // 断言提示文案为远端提交成功文案。
              (s) => s.feedbackMessage,
              'feedbackMessage',
              VisitorRepository.remoteSubmitFeedback,
            ),
        // 第三帧：调用 `clearFeedback()` 后 `feedbackMessage` 必须被重置回 `null`。
        isA<VisitorState>().having(
          // 断言一次性反馈文案已清空。
          (s) => s.feedbackMessage,
          'cleared feedbackMessage',
          isNull,
        ),
      ],
    );

    blocTest<VisitorCubit, VisitorState>(
      'optimistically increments project like count and reconciles with remote count',
      build: () {
        // 打桩：模拟服务端对齐后返回最新点赞数 22、浏览量 160。
        when(
          () => visitorRepository.likeProject(
            'flsp-monorepo',
            fallback: any(named: 'fallback'),
          ),
        ).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const ProjectLikeStatsDto(
            projectSlug: 'flsp-monorepo',
            likeCount: 22,
            viewCount: 160,
          ),
        );
        return createVisitorCubit();
      },
      act: (
        // 当前被测 `VisitorCubit` 实例：触发对 `'flsp-monorepo'` 的两阶段乐观点赞。
        cubit,
      ) => cubit.likeProject('flsp-monorepo'),
      expect: () => <dynamic>[
        // 第一阶段：尚未有基线统计时先在本地乐观加一得到 1，并把 `slug` 加入 `likedSlugs`。
        isA<VisitorState>()
            .having(
              // 断言当前会话已点赞集合包含 `'flsp-monorepo'`。
              (s) => s.likedSlugs,
              'likedSlugs',
              contains('flsp-monorepo'),
            )
            .having(
              // 断言第一阶段乐观计数立刻变为 1。
              (s) => s.projectStats['flsp-monorepo']?.likeCount,
              'optimistic likeCount',
              1,
            ),
        // 第二阶段：后端响应返回后对齐为服务端最新权威计数 22。
        isA<VisitorState>().having(
          // 断言最终点赞数已更新为服务端返回的 22。
          (s) => s.projectStats['flsp-monorepo']?.likeCount,
          'reconciled likeCount',
          22,
        ),
      ],
    );
  });

  // 第三组：测试 `TwinChatCubit` 的两阶段提问（思考态 + 回复追加）与重置对话。
  group('TwinChatCubit', () {
    blocTest<TwinChatCubit, TwinChatState>(
      'updates isThinking and appends user + assistant entries on askQuestion()',
      build: () {
        // 打桩：模拟数字分身仓储返回在线 Java 25 实践回答与会话编号。
        when(
          () => twinRepository.ask(
            message: '你在 Java 25 有哪些实践？',
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const TwinReplyResult(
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
      act: (
        // 当前被测 `TwinChatCubit` 实例。
        cubit,
      ) => cubit.askQuestion('你在 Java 25 有哪些实践？'),
      expect: () => <dynamic>[
        // 第一阶段：立刻开启思考态，消息条数从初始 1 条欢迎语变为 2 条（欢迎语 + 用户气泡）。
        isA<TwinChatState>()
            .having(
              // 断言思考光环与防重入开关已开启。
              (s) => s.isThinking,
              'isThinking',
              isTrue,
            )
            .having(
              // 断言用户气泡已立即追加到消息列表。
              (s) => s.messages.length,
              'messages.length',
              2,
            ),
        // 第二阶段：收到 AI 回复后关闭思考态、保存会话编号，消息总数升至 3 条且最后一条为 AI 回复。
        isA<TwinChatState>()
            .having(
              // 断言思考开关已复位。
              (s) => s.isThinking,
              'isThinking',
              isFalse,
            )
            .having(
              // 断言后端下发的 `sessionId` 已写入状态用于下一轮上下文记忆。
              (s) => s.sessionId,
              'sessionId',
              'session-cubit-1',
            )
            .having(
              // 断言消息总数为 3 条（欢迎语 + 用户提问 + AI 回复）。
              (s) => s.messages.length,
              'messages.length',
              3,
            )
            .having(
              // 断言最新一条气泡正文为预期 AI 回复文本。
              (s) => s.messages.last.content,
              'assistant reply',
              '使用 Java 25 虚拟线程与 ScopedValue 支撑高并发。',
            ),
      ],
    );

    blocTest<TwinChatCubit, TwinChatState>(
      'restores initialState when resetConversation() is called',
      build: () {
        // 打桩：模拟任意提问返回一条离线演示回答。
        when(
          () => twinRepository.ask(
            message: any(named: 'message'),
            sessionId: any(named: 'sessionId'),
          ),
        ).thenAnswer(
          (
            // `mocktail` 调用上下文，此处忽略。
            _,
          ) async => const TwinReplyResult(
            reply: '离线演示回答',
            sessionId: 'session-cubit-reset',
            provider: 'local-resume-snapshot',
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            isDemoMode: true,
          ),
        );
        return createTwinChatCubit();
      },
      act:
          (
            // 当前被测 `TwinChatCubit` 实例：先完成一轮提问写入历史和会话号，再调用 `resetConversation()` 清空。
            cubit,
          ) async {
            await cubit.askQuestion('测试重置');
            cubit.resetConversation();
          },
      expect: () => <dynamic>[
        isA<TwinChatState>().having(
          // 提问第一阶段开启思考态。
          (s) => s.isThinking,
          'isThinking',
          isTrue,
        ),
        isA<TwinChatState>().having(
          // 提问第二阶段消息数变为 3 条。
          (s) => s.messages.length,
          'len',
          3,
        ),
        // 调用 `resetConversation()` 后应精确回到 `TwinChatCubit.initialState`（依托 `freezed` 值相等匹配）。
        TwinChatCubit.initialState,
      ],
    );
  });
}
