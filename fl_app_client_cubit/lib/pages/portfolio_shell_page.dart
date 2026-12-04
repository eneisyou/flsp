// =============================================================================
// 【文件定位】纯 Cubit 页面状态组装层（fl_app_client_cubit/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面组装（pages/），连接 `flutter_bloc` 状态与共享纯展示组件。
// - 【作用与原理】
//   本文件刻意写得非常薄，不包含任何视觉排版或 3D 动效代码，只做两件纯粹的连接工作：
//   1. 用 `flutter_bloc` 的四种消费组件（`BlocListener`、`BlocBuilder`、`BlocConsumer`、`BlocSelector`）
//      按需订阅三个 Cubit 的最新状态，其中 `BlocSelector` 只盯住 `isThinking` 布尔值，避免聊天气泡更新时无谓重绘 3D 舞台；
//   2. 把所有用户点击、筛选、表单提交、点赞和提问回调直接转给对应 Cubit 的公开方法，并把数据原样交给
//      `fl_pkg_widget` 中的零依赖共享视图 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// - 【依赖来源】
//   * `ResumeCubit`、`VisitorCubit`、`TwinChatCubit`：均由上游 `lib/main.dart` 中的 `MultiBlocProvider`
//     挂载到组件树顶部，在本文件里通过 `BlocListener`/`BlocBuilder`/`BlocConsumer`/`BlocSelector`
//     和 `context.read<...>()` 从 `BuildContext` 自动向上查找获得；
//   * 路由跳转能力 `context.go(...)`：由 `lib/main.dart` 的 `MaterialApp.router` 与 `lib/router/app_router.dart` 提供。
// - 【调用链路】
//   * 上游挂载方：`lib/router/app_router.dart` 中的 `ShellRoute.builder` 与 `/projects/:slug` 子路由；
//   * 下游状态层：`ResumeCubit`、`VisitorCubit`、`TwinChatCubit`；
//   * 下游展示层：`fl_pkg_widget` 中的 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// - 【数据流向】
//   1. 状态流向界面：三大 Cubit 发出新状态 ──▶ 四个 `flutter_bloc` 订阅组件按粒度刷新 ──▶ 传入共享纯展示组件重绘；
//   2. 交互流向状态：用户操作界面 ──▶ 触发 `onCategorySelected` / `onSubmitVisitorMessage` / `onLikeProject` / `onAskTwin`
//      ──▶ 直接调用对应 Cubit 的公开业务方法 ──▶ 经领域用例更新状态并回流界面。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart` 使用一模一样的四大 `flutter_bloc` 消费组件；
//   区别仅在于交互回调里无需 `context.read<...>().add(SomeEvent(...))`，而是直接调用 `context.read<...>().method(...)`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/cubit/resume_cubit.dart';
import '../features/twin/cubit/twin_chat_cubit.dart';
import '../features/visitor/cubit/visitor_cubit.dart';

// 【分区】主 3D 展示页常驻组装组件

/// 纯 Cubit 对照应用的常驻主页面组件，把三个 Cubit 的状态和业务方法接入共享的 `PortfolioShellView`。
class PortfolioShellPage extends StatelessWidget {
  /// 构造常驻主页面组件，接收可选的当前详情项目标识 `activeProjectSlug` 和右侧详情覆盖层 `detailChild`。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前浏览器处于 `/projects/:slug` 路径时的项目标识；在首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情覆盖层组件；非空时在右侧原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染器，便于测试替身或后续接入其他 3D 渲染方案。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组合四个 `flutter_bloc` 订阅组件
  //   并将状态快照与方法回调传给共享的 `PortfolioShellView`。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocListener<ResumeCubit, ResumeState>（flutter_bloc 副作用监听组件）：
    //   因为 Cubit 与 Bloc 共享同一基类 `BlocBase`，同样支持 `BlocListener`；只在首次切入离线演示模式时打印一次日志，不触发整树重建。
    return BlocListener<ResumeCubit, ResumeState>(
      listenWhen: (previous, current) =>
          current is ResumeLoaded &&
          current.usingDemoFallback &&
          !(previous is ResumeLoaded && previous.usingDemoFallback),
      listener: (context, state) {
        if (state is ResumeLoaded && state.notice != null) {
          debugPrint('[flsp·Cubit] ${state.notice}');
        }
      },
      // 【Widget】BlocBuilder<ResumeCubit, ResumeState>（flutter_bloc 状态订阅构建组件）：
      //   订阅简历总览与技能筛选状态；在首屏尚未加载完成时先展示本地演示常量数据，确保打开网页瞬间不白屏。
      child: BlocBuilder<ResumeCubit, ResumeState>(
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

          // 【Widget】BlocConsumer<VisitorCubit, VisitorState>（flutter_bloc 监听与构建二合一组件）：
          //   在 `listener` 里捕捉一次性反馈提示并弹出底部 `SnackBar`，弹完立刻调用 `clearFeedback()` 清空；
          //   在 `builder` 里把最新留言列表、点赞表和提交状态传给下层视图。
          return BlocConsumer<VisitorCubit, VisitorState>(
            listenWhen: (previous, current) =>
                current.feedbackMessage != null &&
                current.feedbackMessage != previous.feedbackMessage,
            listener: (context, visitorState) {
              final message = visitorState.feedbackMessage;
              if (message == null) return;
              final messenger = ScaffoldMessenger.maybeOf(context);
              if (messenger != null) {
                // 【Widget】SnackBar（Flutter 官方底部悬浮提示条组件）：向访客展示校验提醒或提交确认文案。
                messenger.showSnackBar(
                  SnackBar(
                    // 【Widget】Text（Flutter 官方文本组件）：渲染由用例层或仓储层返回的中文反馈消息。
                    content: Text(message),
                    behavior: SnackBarBehavior.floating,
                  ),
                );
              }
              context.read<VisitorCubit>().clearFeedback();
            },
            builder: (context, visitorState) {
              // 【Widget】BlocSelector<TwinChatCubit, TwinChatState, bool>（flutter_bloc 单字段切片订阅组件）：
              //   只监听 `isThinking` 布尔值变化，精确驱动左侧 3D 人物思考光环，减少不必要的重绘范围。
              return BlocSelector<TwinChatCubit, TwinChatState, bool>(
                selector: (state) => state.isThinking,
                builder: (context, isTwinThinking) {
                  // 【Widget】BlocBuilder<TwinChatCubit, TwinChatState>（flutter_bloc 状态构建组件）：
                  //   读取数字分身完整聊天记录和推荐快捷问题列表，交给共享外壳视图展示。
                  return BlocBuilder<TwinChatCubit, TwinChatState>(
                    builder: (context, twinState) {
                      // 【Widget】PortfolioShellView（fl_pkg_widget 共享 3D 叙事主视图组件）：
                      //   与 Bloc、Riverpod 两个对照应用 100% 共用同一份 UI 代码，只把左下角状态标识设为 `Cubit`。
                      return PortfolioShellView(
                        bundle: bundle,
                        analytics: analytics,
                        isLoading: isLoading,
                        selectedCategory: selectedCategory,
                        onCategorySelected: (category) => context
                            .read<ResumeCubit>()
                            .selectCategory(category),
                        visitorMessages: visitorState.messages,
                        projectStats: visitorState.projectStats,
                        likedSlugs: visitorState.likedSlugs,
                        isSubmittingVisitor: visitorState.isSubmitting,
                        onSubmitVisitorMessage: (request) =>
                            context.read<VisitorCubit>().submitMessage(request),
                        onLikeProject: (slug) =>
                            context.read<VisitorCubit>().likeProject(slug),
                        twinMessages: twinState.messages,
                        isTwinThinking: isTwinThinking,
                        suggestedQuestions: twinState.suggestedQuestions,
                        onAskTwin: (question) => context
                            .read<TwinChatCubit>()
                            .askQuestion(question),
                        onResetTwin: () =>
                            context.read<TwinChatCubit>().resetConversation(),
                        activeProjectSlug: activeProjectSlug,
                        detailOverlay: detailChild,
                        onOpenProjectDetail: (project) =>
                            context.go('/projects/${project.slug}'),
                        onCloseProjectDetail: () => context.go('/'),
                        stageRenderer: stageRenderer,
                        stateBadgeLabel: 'Cubit',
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

// 【分区】右侧局域项目详情覆盖层组装组件

/// 供 `/projects/:slug` 子路由挂载的项目详情组装组件，在右侧面板原地覆盖展示单个项目详情。
///
/// 【作用与原理】分别从 `ResumeCubit` 取出项目资料、从 `VisitorCubit` 取出实时点赞数据，
/// 并把点赞与“向 AI 追问该项目”按钮的回调直接连到对应 Cubit 的公开方法。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 构造项目详情路由覆盖层组件，接收路由路径参数解析出的项目唯一标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一标识。
  final String slug;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组装项目详情展示视图与交互回调。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocBuilder<ResumeCubit, ResumeState>（flutter_bloc 状态订阅组件）：按 `slug` 查找当前项目详细资料。
    return BlocBuilder<ResumeCubit, ResumeState>(
      builder: (context, resumeState) {
        final projects = switch (resumeState) {
          ResumeLoaded(:final bundle) => bundle.projects,
          _ => DemoResumeData.projects,
        };
        final project = ScopedProjectDetailView.resolveProject(slug, projects);

        // 【Widget】BlocBuilder<VisitorCubit, VisitorState>（flutter_bloc 状态订阅组件）：实时同步该项目的点赞数与高亮状态。
        return BlocBuilder<VisitorCubit, VisitorState>(
          builder: (context, visitorState) {
            // 【Widget】ScopedProjectDetailView（fl_pkg_widget 共享项目详情视图组件）：
            //   纯展示渲染项目架构亮点与工程决策，并将返回、点赞和 AI 追问操作交回给外层路由与 Cubit。
            return ScopedProjectDetailView(
              project: project,
              stats: visitorState.projectStats[project.slug],
              isLiked: visitorState.likedSlugs.contains(project.slug),
              onBack: () => context.go('/'),
              onLikeProject: () =>
                  context.read<VisitorCubit>().likeProject(project.slug),
              onAskTwinAboutProject: () {
                context.go('/');
                context.read<TwinChatCubit>().askQuestion(
                  '请详细介绍项目《${project.title}》的核心架构与工程亮点？',
                );
              },
            );
          },
        );
      },
    );
  }
}
