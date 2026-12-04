// =============================================================================
// 【文件定位】纯 Bloc 页面连接层（fl_app_client_bloc/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面装配层（pages/）。
// - 【作用与原理】
//   本文件作为 `go_router` `ShellRoute` 挂载的常驻页面，自己不写 3D 舞台动画和四栏视觉排版，
//   而是集中示范 `flutter_bloc` 的四个核心消费组件（`BlocListener`、`BlocBuilder`、`BlocConsumer`、
//   `BlocSelector`），把三个 Bloc 里的最新状态和事件回调传给 `fl_pkg_widget` 中的纯展示共享组件
//   `PortfolioShellView` 与 `ScopedProjectDetailView`：
//   1. `BlocListener<ResumeBloc, ResumeState>`：只在首次切入本地离线演示模式时打一次日志，不触发页面重绘；
//   2. `BlocBuilder<ResumeBloc, ResumeState>`：订阅主简历包、统计报表、加载标志与当前选中的技能分类；
//   3. `BlocConsumer<VisitorBloc, VisitorState>`：既在 `listener` 里弹出表单反馈 `SnackBar` 并清零提示，
//      又在 `builder` 里把留言墙和点赞统计传给界面；
//   4. `BlocSelector<TwinChatBloc, TwinChatState, bool>`：只订阅 `isThinking` 单个布尔值，专门联动左侧 3D 人物光环。
// - 【依赖来源】
//   * 三个 Bloc（`ResumeBloc`、`VisitorBloc`、`TwinChatBloc`）均已在 `lib/main.dart` 的 `MultiBlocProvider`
//     中注册到顶层 `BuildContext`，本文件通过 `BlocBuilder` / `BlocListener` / `BlocConsumer` /
//     `BlocSelector` 和 `context.read<...>()` 从上下文直接获取；
//   * 共享纯展示视图 `PortfolioShellView` 与 `ScopedProjectDetailView` 来自兄弟包 `fl_pkg_widget`。
// - 【调用链路】
//   * 上游挂载方：`lib/router/app_router.dart` 中的 `ShellRoute.builder` 与 `/projects/:slug` 子路由；
//   * 下游渲染方：`fl_pkg_widget` 中的 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// - 【数据流向】
//   三大 Bloc 产出不可变状态 ──▶ 四个 `flutter_bloc` 订阅组件按需取出字段并交给 `PortfolioShellView` 渲染
//   ──▶ 用户点击筛选、提交留言、点赞或向 AI 提问 ──▶ 回调里通过 `context.read<...>().add(...)` 发送新事件回到对应 Bloc。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/bloc/resume_bloc.dart';
import '../features/twin/bloc/twin_chat_bloc.dart';
import '../features/visitor/bloc/visitor_bloc.dart';

// 【分区】一、常驻主画布连接页面

/// 纯 Bloc 对照应用的常驻主页面，把三个事件驱动状态机和共享的 3D 滚轮展示组件衔接在一起。
class PortfolioShellPage extends StatelessWidget {
  /// 创建常驻主页面，接收当前项目详情路径参数、右侧详情子页面以及可选的自定义 3D 渲染器。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前浏览器地址位于 `/projects/:slug` 时对应的项目标识；停留在首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情子页面，非空时会在右侧面板原地替换四栏长卷。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染实现，方便测试或后续切换其他 3D 渲染方案。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，依次组合四个 Bloc 订阅组件
  //   并把聚合后的状态数据与事件派发函数交给共享视图 `PortfolioShellView`。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocListener<ResumeBloc, ResumeState>（`flutter_bloc` 副作用监听组件）：
    // 只在首次从在线态切到离线演示模式时输出一条调试日志，完全不会引发多余的子树重建。
    return BlocListener<ResumeBloc, ResumeState>(
      listenWhen: (previous, current) =>
          current is ResumeLoaded &&
          current.usingDemoFallback &&
          !(previous is ResumeLoaded && previous.usingDemoFallback),
      listener: (context, state) {
        if (state is ResumeLoaded && state.notice != null) {
          debugPrint('[flsp·Bloc] ${state.notice}');
        }
      },
      // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（`flutter_bloc` 状态构建组件）：
      // 订阅简历状态机；在首屏请求尚未回来前先用本地演示数据垫底，避免刚打开网页出现白屏。
      child: BlocBuilder<ResumeBloc, ResumeState>(
        builder: (context, resumeState) {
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
          // `listener` 负责在收到新的表单提示或回执时弹出底部悬浮提示条并立即派发清零事件，
          // `builder` 负责把最新的留言墙、项目点赞表和已赞集合交给页面渲染。
          return BlocConsumer<VisitorBloc, VisitorState>(
            listenWhen: (previous, current) =>
                current.feedbackMessage != null &&
                current.feedbackMessage != previous.feedbackMessage,
            listener: (context, visitorState) {
              final message = visitorState.feedbackMessage;
              if (message == null) return;
              final messenger = ScaffoldMessenger.maybeOf(context);
              if (messenger != null) {
                // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：向访客展示校验提醒或提交结果回执。
                messenger.showSnackBar(
                  SnackBar(
                    // 【Widget】Text（Flutter 官方文本组件）：渲染来自留言提交用例或仓储层的中文提示文字。
                    content: Text(message),
                    behavior: SnackBarBehavior.floating,
                  ),
                );
              }
              // 提示已经弹出，立刻派发清零事件，避免页面下次重建时再次弹出同一条消息。
              context.read<VisitorBloc>().add(
                const VisitorEvent.feedbackCleared(),
              );
            },
            builder: (context, visitorState) {
              // 【Widget】BlocSelector<TwinChatBloc, TwinChatState, bool>（`flutter_bloc` 单字段切片订阅组件）：
              // 只提取 `isThinking` 单个布尔值用于驱动左侧 3D 人物思考光环，示范按需订阅单个字段的写法。
              return BlocSelector<TwinChatBloc, TwinChatState, bool>(
                selector: (state) => state.isThinking,
                builder: (context, isTwinThinking) {
                  // 【Widget】BlocBuilder<TwinChatBloc, TwinChatState>（`flutter_bloc` 状态构建组件）：
                  // 订阅数字分身的完整消息列表与推荐提问列表，传给共享外壳视图。
                  return BlocBuilder<TwinChatBloc, TwinChatState>(
                    builder: (context, twinState) {
                      // 【Widget】PortfolioShellView（`fl_pkg_widget` 共享 3D 叙事主视图）：
                      // 不依赖任何状态管理框架和路由库，统一绘制五层 Z 轴 3D 舞台、滚轮正倒放动效和四栏杂志内容。
                      return PortfolioShellView(
                        bundle: bundle,
                        analytics: analytics,
                        isLoading: isLoading,
                        selectedCategory: selectedCategory,
                        onCategorySelected: (category) =>
                            context.read<ResumeBloc>().add(
                              ResumeEvent.skillFilterChanged(category),
                            ),
                        visitorMessages: visitorState.messages,
                        projectStats: visitorState.projectStats,
                        likedSlugs: visitorState.likedSlugs,
                        isSubmittingVisitor: visitorState.isSubmitting,
                        onSubmitVisitorMessage: (request) =>
                            context.read<VisitorBloc>().add(
                              VisitorEvent.messageSubmitted(request),
                            ),
                        onLikeProject: (slug) => context
                            .read<VisitorBloc>()
                            .add(VisitorEvent.projectLiked(slug)),
                        twinMessages: twinState.messages,
                        isTwinThinking: isTwinThinking,
                        suggestedQuestions: twinState.suggestedQuestions,
                        onAskTwin: (question) => context
                            .read<TwinChatBloc>()
                            .add(TwinChatEvent.questionAsked(question)),
                        onResetTwin: () => context.read<TwinChatBloc>().add(
                          const TwinChatEvent.conversationReset(),
                        ),
                        activeProjectSlug: activeProjectSlug,
                        detailOverlay: detailChild,
                        onOpenProjectDetail: (project) =>
                            context.go('/projects/${project.slug}'),
                        onCloseProjectDetail: () => context.go('/'),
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

/// 局域项目详情连接组件：挂在 `/projects/:slug` 子路由下，把单个项目资料与点赞状态交给共享详情视图。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 创建项目详情路由页面，接收浏览器地址栏里的项目路由标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出来的项目唯一标识。
  final String slug;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，读取项目资料和点赞状态并交给展示组件。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（`flutter_bloc` 状态构建组件）：取出项目列表并按 `slug` 查找详情。
    return BlocBuilder<ResumeBloc, ResumeState>(
      builder: (context, resumeState) {
        final projects = switch (resumeState) {
          ResumeLoaded(:final bundle) => bundle.projects,
          _ => DemoResumeData.projects,
        };
        final project = ScopedProjectDetailView.resolveProject(slug, projects);

        // 【Widget】BlocBuilder<VisitorBloc, VisitorState>（`flutter_bloc` 状态构建组件）：实时同步该项目的点赞数和已赞状态。
        return BlocBuilder<VisitorBloc, VisitorState>(
          builder: (context, visitorState) {
            // 【Widget】ScopedProjectDetailView（`fl_pkg_widget` 共享项目详情展示组件）：
            // 纯展示呈现项目架构要点、详细介绍、仓库演示外链以及点赞与向 AI 追问按钮。
            return ScopedProjectDetailView(
              project: project,
              stats: visitorState.projectStats[project.slug],
              isLiked: visitorState.likedSlugs.contains(project.slug),
              onBack: () => context.go('/'),
              onLikeProject: () => context.read<VisitorBloc>().add(
                VisitorEvent.projectLiked(project.slug),
              ),
              onAskTwinAboutProject: () {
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
