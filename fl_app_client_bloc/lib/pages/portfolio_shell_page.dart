// =============================================================================
// 【文件定位】纯 Bloc 页面连接层（fl_app_client_bloc/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面装配层（`pages/`）。
// - 【作用与原理】
//   本文件作为 `go_router` `ShellRoute` 挂载的常驻页面，自己不编写 3D 舞台与四栏视觉布局，
//   而是集中示范 `flutter_bloc` 的四个核心消费组件（`BlocListener`、`BlocBuilder`、`BlocConsumer`、`BlocSelector`），
//   把三大 Bloc 里的最新状态和事件派发回调桥接到 `fl_pkg_widget` 中的纯展示共享组件 `PortfolioShellView` 与 `ScopedProjectDetailView`：
//   1. `BlocListener<ResumeBloc, ResumeState>`：只在首次切入本地离线演示模式时输出一条调试日志，不触发任何子树重建；
//   2. `BlocBuilder<ResumeBloc, ResumeState>`：订阅主简历包、统计报表、加载标志与当前选中的技能分类；
//   3. `BlocConsumer<VisitorBloc, VisitorState>`：`listener` 负责弹出表单反馈 `SnackBar` 并派发清零事件，
//      `builder` 负责把公开留言墙、项目点赞表和已赞集合传入共享视图；
//   4. `BlocSelector<TwinChatBloc, TwinChatState, bool>`：仅切片订阅 `isThinking` 单个布尔值用于联动左侧 3D 人物说话光环。
// - 【依赖来源与调用链路】
//   * 上游挂载方：`fl_app_client_bloc/lib/router/app_router.dart` 中的 `ShellRoute.builder` 与 `/projects/:slug` 子路由；
//   * 状态机来源：`fl_app_client_bloc/lib/main.dart` 的 `MultiBlocProvider` 注册到顶层上下文的三个 Bloc
//     （`resume_bloc.dart`、`visitor_bloc.dart`、`twin_chat_bloc.dart`）；
//   * 下游共享视图：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart` 与 `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`。
// - 【数据流向】
//   三大 Bloc 产出不可变状态 ──▶ 四个 `flutter_bloc` 订阅组件按需取出字段交给 `PortfolioShellView` / `ScopedProjectDetailView`
//   ──▶ 用户触发交互回调 ──▶ 通过 `context.read<...>().add(...)` 向对应 Bloc 派发新事件或调用 `context.go(...)` 切换路由。
// =============================================================================

// 引入纯 Dart 共享数据层，获取首屏未就绪时的本地演示兜底常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入共享 UI 组件库，获取 `PortfolioShellView`、`ScopedProjectDetailView` 与 `AvatarStageRenderer`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Bloc 9 Flutter 绑定库，获取 `BlocListener`、`BlocBuilder`、`BlocConsumer`、`BlocSelector` 与 `context.read<...>()`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入声明式路由库，使用 `context.go(...)` 在首页 `/` 与详情 `/projects/:slug` 间导航。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供 `ScaffoldMessenger`、`SnackBar`、`Text` 与 `debugPrint`。
import 'package:material_ui/material_ui.dart';

// 引入简历、AI 数字分身与访客三大事件驱动 Bloc 及其事件/状态定义。
import '../features/resume/bloc/resume_bloc.dart';
import '../features/twin/bloc/twin_chat_bloc.dart';
import '../features/visitor/bloc/visitor_bloc.dart';

// 【分区】一、常驻主画布连接页面

/// 纯 Bloc 对照应用的常驻主页面，把三个事件驱动状态机和共享的 3D 滚轮展示组件衔接在一起。
class PortfolioShellPage extends StatelessWidget {
  /// 创建常驻主页面，接收当前项目详情路径参数、右侧详情子页面以及可选的自定义 3D 渲染器。
  const PortfolioShellPage({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 当前浏览器路径位于 `/projects/:slug` 时的项目标识，由 `app_router.dart` 解析传入；首页 `/` 时为 `null`。
    this.activeProjectSlug,
    // 当前命中的右侧项目详情子路由组件（`ProjectDetailRouteOverlay`），首页 `/` 时为 `null`。
    this.detailChild,
    // 可选自定义 3D 舞台渲染实现（`AvatarStageRenderer`），未传时使用默认 7 层 Canvas 2.5D 舞台。
    this.stageRenderer,
  });

  /// 当前浏览器地址位于 `/projects/:slug` 时对应的项目标识；停留在首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情子页面，非空时会在右侧面板原地替换四栏长卷。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染实现，方便测试或后续切换其他 3D 渲染方案。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，依次组合四个 Bloc 订阅组件并把状态与事件回调传给 `PortfolioShellView`；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取顶层 `MultiBlocProvider` 提供的三大 Bloc 及路由导航。
    BuildContext context,
  ) {
    // 【Widget】BlocListener<ResumeBloc, ResumeState>（`flutter_bloc` 副作用监听组件）：
    // 仅在首次从非演示态切入离线演示态时打印调试日志，完全不引发多余子树重建。
    return BlocListener<ResumeBloc, ResumeState>(
      listenWhen:
          (
            // 状态切换前的旧 `ResumeState`。
            previous,
            // 状态切换后的新 `ResumeState`。
            current,
          ) =>
              current is ResumeLoaded &&
              current.usingDemoFallback &&
              !(previous is ResumeLoaded && previous.usingDemoFallback),
      listener:
          (
            // 副作用回调触发时的构建上下文。
            context,
            // 满足 `listenWhen` 条件的新简历状态对象。
            state,
          ) {
            if (state is ResumeLoaded && state.notice != null) {
              debugPrint('[flsp·Bloc] ${state.notice}');
            }
          },
      // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（`flutter_bloc` 状态构建组件）：
      // 订阅简历状态机；在首屏数据尚未返回前先用 `DemoResumeData` 垫底，防止打开页面时闪白。
      child: BlocBuilder<ResumeBloc, ResumeState>(
        builder:
            (
              // 当前构建上下文。
              context,
              // 最新的不可变 `ResumeState` 密封联合对象。
              resumeState,
            ) {
              // 利用 Dart 3 模式匹配从 `ResumeLoaded` 解构出主简历包、统计报表与当前选中分类，其余态回退演示数据。
              final bundle = switch (resumeState) {
                ResumeLoaded(:final bundle) => bundle,
                _ => DemoResumeData.bundle,
              };
              final analytics = switch (resumeState) {
                ResumeLoaded(:final analytics) => analytics,
                _ => DemoResumeData.analytics,
              };
              final isLoading =
                  resumeState is ResumeInitial || resumeState is ResumeLoading;
              final selectedCategory = switch (resumeState) {
                ResumeLoaded(:final selectedCategory) => selectedCategory,
                _ => null,
              };

              // 【Widget】BlocConsumer<VisitorBloc, VisitorState>（`flutter_bloc` 监听与构建二合一组件）：
              // `listener` 在收到新提示文案时弹出悬浮 `SnackBar` 并派发清零事件，`builder` 向界面传递留言墙与点赞表。
              return BlocConsumer<VisitorBloc, VisitorState>(
                listenWhen:
                    (
                      // 变更前的旧 `VisitorState`。
                      previous,
                      // 变更后的新 `VisitorState`，仅当 `feedbackMessage` 非空且不同于上一次时才触发弹窗。
                      current,
                    ) =>
                        current.feedbackMessage != null &&
                        current.feedbackMessage != previous.feedbackMessage,
                listener:
                    (
                      // 弹窗触发时的构建上下文，用于查找 `ScaffoldMessenger` 并通过 `context.read<VisitorBloc>()` 派发清零事件。
                      context,
                      // 携带新 `feedbackMessage` 的最新访客状态快照。
                      visitorState,
                    ) {
                      final message = visitorState.feedbackMessage;
                      if (message == null) return;
                      final messenger = ScaffoldMessenger.maybeOf(context);
                      if (messenger != null) {
                        // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：向访客展示校验提醒、真实保存或离线演示收录回执。
                        messenger.showSnackBar(
                          SnackBar(
                            // 【Widget】Text（Flutter 官方文本组件）：渲染来自 `SubmitVisitorInquiryOutcome.feedbackMessage` 的中文提示。
                            content: Text(message),
                            behavior: SnackBarBehavior.floating,
                          ),
                        );
                      }
                      // 弹窗安排完成后立即派发清零事件，防止后续状态刷新重复弹出同一条消息。
                      context.read<VisitorBloc>().add(
                        const VisitorEvent.feedbackCleared(),
                      );
                    },
                builder:
                    (
                      // 当前构建上下文。
                      context,
                      // 最新的不可变访客状态快照 `VisitorState`。
                      visitorState,
                    ) {
                      // 【Widget】BlocSelector<TwinChatBloc, TwinChatState, bool>（`flutter_bloc` 单字段切片订阅组件）：
                      // 单独提取 `isThinking` 布尔值用于驱动左侧 3D 人物说话光环，示范按需切片订阅写法。
                      return BlocSelector<TwinChatBloc, TwinChatState, bool>(
                        selector: (
                          // 当前 `TwinChatBloc` 状态快照，从中提取 `isThinking` 单字段。
                          state,
                        ) => state.isThinking,
                        builder:
                            (
                              // 当前构建上下文。
                              context,
                              // 切片提取出的 `isThinking` 布尔值。
                              isTwinThinking,
                            ) {
                              // 【Widget】BlocBuilder<TwinChatBloc, TwinChatState>（`flutter_bloc` 状态构建组件）：
                              // 订阅数字分身的完整消息列表与推荐提问列表，传给共享外壳视图。
                              return BlocBuilder<TwinChatBloc, TwinChatState>(
                                builder:
                                    (
                                      // 当前构建上下文。
                                      context,
                                      // 最新的不可变 AI 数字分身对话状态快照 `TwinChatState`。
                                      twinState,
                                    ) {
                                      // 【Widget】PortfolioShellView（`fl_pkg_widget` 共享 3D 叙事主视图）：
                                      // 不依赖任何状态管理框架和路由库，统一绘制五层 Z 轴 3D 舞台、滚轮正倒放动效和四栏杂志内容。
                                      return PortfolioShellView(
                                        bundle: bundle,
                                        analytics: analytics,
                                        isLoading: isLoading,
                                        selectedCategory: selectedCategory,
                                        onCategorySelected:
                                            (
                                              // 用户点击的技能分类名称（或 `null`），封装为 `ResumeEvent.skillFilterChanged` 派发给 `ResumeBloc`。
                                              category,
                                            ) => context.read<ResumeBloc>().add(
                                              ResumeEvent.skillFilterChanged(
                                                category,
                                              ),
                                            ),
                                        visitorMessages: visitorState.messages,
                                        projectStats: visitorState.projectStats,
                                        likedSlugs: visitorState.likedSlugs,
                                        isSubmittingVisitor:
                                            visitorState.isSubmitting,
                                        onSubmitVisitorMessage:
                                            (
                                              // 表单组装的提交请求对象，封装为 `VisitorEvent.messageSubmitted` 派发给 `VisitorBloc`。
                                              request,
                                            ) =>
                                                context.read<VisitorBloc>().add(
                                                  VisitorEvent.messageSubmitted(
                                                    request,
                                                  ),
                                                ),
                                        onLikeProject:
                                            (
                                              // 被点赞项目标识 `slug`，封装为 `VisitorEvent.projectLiked` 派发给 `VisitorBloc`。
                                              slug,
                                            ) =>
                                                context.read<VisitorBloc>().add(
                                                  VisitorEvent.projectLiked(
                                                    slug,
                                                  ),
                                                ),
                                        twinMessages: twinState.messages,
                                        isTwinThinking: isTwinThinking,
                                        suggestedQuestions:
                                            twinState.suggestedQuestions,
                                        onAskTwin:
                                            (
                                              // 用户输入的提问或快捷问题文本，封装为 `TwinChatEvent.questionAsked` 派发给 `TwinChatBloc`。
                                              question,
                                            ) => context
                                                .read<TwinChatBloc>()
                                                .add(
                                                  TwinChatEvent.questionAsked(
                                                    question,
                                                  ),
                                                ),
                                        onResetTwin: () =>
                                            context.read<TwinChatBloc>().add(
                                              const TwinChatEvent.conversationReset(),
                                            ),
                                        activeProjectSlug: activeProjectSlug,
                                        detailOverlay: detailChild,
                                        onOpenProjectDetail:
                                            (
                                              // 被选中的项目对象，使用其 `slug` 跳转至 `/projects/:slug`。
                                              project,
                                            ) => context.go(
                                              '/projects/${project.slug}',
                                            ),
                                        onCloseProjectDetail: () =>
                                            context.go('/'),
                                        stageRenderer: stageRenderer,
                                        stateBadgeLabel: 'Bloc',
                                      );
                                    },
                              );
                            },
                      );
                    },
              );
            },
      ),
    );
  }
}

// 【分区】二、右侧局域项目详情路由页面

/// 局域项目详情连接组件：挂载在 `/projects/:slug` 子路由下，把单个项目资料与点赞状态交给共享详情视图。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 创建项目详情路由页面，接收浏览器地址栏里的项目路由标识 `slug`。
  const ProjectDetailRouteOverlay({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 从 `/projects/:slug` 路径参数解析出的项目唯一标识，由 `app_router.dart` 传入。
    required this.slug,
  });

  /// 从 `/projects/:slug` 路径参数解析出来的项目唯一标识。
  final String slug;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，读取项目资料和点赞状态并交给共享详情组件；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取 Bloc 状态、派发事件以及调用 `context.go('/')` 返回列表。
    BuildContext context,
  ) {
    // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（`flutter_bloc` 状态构建组件）：取出最新项目列表并按 `slug` 解析对应项目。
    return BlocBuilder<ResumeBloc, ResumeState>(
      builder:
          (
            // 当前构建上下文。
            context,
            // 最新简历状态，未加载完成时回退本地 `DemoResumeData.projects`。
            resumeState,
          ) {
            final projects = switch (resumeState) {
              ResumeLoaded(:final bundle) => bundle.projects,
              _ => DemoResumeData.projects,
            };
            final project = ScopedProjectDetailView.resolveProject(
              slug,
              projects,
            );

            // 【Widget】BlocBuilder<VisitorBloc, VisitorState>（`flutter_bloc` 状态构建组件）：实时同步该项目的点赞数和已赞高亮态。
            return BlocBuilder<VisitorBloc, VisitorState>(
              builder:
                  (
                    // 当前构建上下文。
                    context,
                    // 最新访客互动状态快照，从中读取 `projectStats` 与 `likedSlugs`。
                    visitorState,
                  ) {
                    // 【Widget】ScopedProjectDetailView（`fl_pkg_widget` 共享项目详情展示组件）：
                    // 纯展示呈现项目架构展板、工程决策长文、点赞按钮与一键向 AI 追问按钮。
                    return ScopedProjectDetailView(
                      project: project,
                      stats: visitorState.projectStats[project.slug],
                      isLiked: visitorState.likedSlugs.contains(project.slug),
                      onBack: () => context.go('/'),
                      onLikeProject: () => context.read<VisitorBloc>().add(
                        VisitorEvent.projectLiked(project.slug),
                      ),
                      onAskTwinAboutProject: () {
                        // 先回到首页 `/` 展示四专栏，再向 `TwinChatBloc` 派发针对当前项目的架构追问事件。
                        context.go('/');
                        context.read<TwinChatBloc>().add(
                          TwinChatEvent.questionAsked(
                            '请详细介绍项目《${project.title}》的核心架构与工程亮点？',
                          ),
                        );
                      },
                    );
                  },
            );
          },
    );
  }
}
