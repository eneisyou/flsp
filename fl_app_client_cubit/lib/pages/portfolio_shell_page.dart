// =============================================================================
// 【L1 文件定位】纯 Cubit 极薄页面胶水层（fl_app_client_cubit/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 职责：作为 `go_router` `ShellRoute` 挂载的持久化外壳页面，复刻与 `fl_app_client_bloc`
//   一模一样的四大消费组件结构（`BlocListener`、`BlocBuilder`、`BlocConsumer`、`BlocSelector`），
//   但所有用户交互回调全部改为直接调用 `Cubit` 的公开业务方法，不再构造与派发任何 Event 对象。
// - 上下游联动：
//   * 上游挂载方：`lib/router/app_router.dart` 的 `ShellRoute.builder`；
//   * 下游展示层：`fl_pkg_widget` 中的零依赖共享组件 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/cubit/resume_cubit.dart';
import '../features/twin/cubit/twin_chat_cubit.dart';
import '../features/visitor/cubit/visitor_cubit.dart';

/// 纯 Cubit 对照应用的持久化外壳胶水页面，把三大方法驱动 Cubit 与共享 3D 叙事视图组装到一起。
class PortfolioShellPage extends StatelessWidget {
  /// 构造外壳胶水页面，接收当前激活的项目详情路由标识与可选子路由覆盖层。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前处于 `/projects/:slug` 深链路由时的项目标识，主画布 `/` 下为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 提供的右侧项目详情覆盖层组件，非空时原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染策略，便于测试或扩展真实 3D 引擎。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，使用四大
  // `flutter_bloc` 消费组件订阅三个 Cubit 并透传给共享 `PortfolioShellView`。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocListener<ResumeCubit, ResumeState>（flutter_bloc 副作用监听组件）：
    // 因为 Cubit 继承自 BlocBase，同样可以直接搭配 BlocListener，在首次切入离线演示模式时打印日志而不重建子树。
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
      // 订阅简历与技能统计状态，首次加载期间先展示本地演示数据包保证零白屏。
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
          // 监听表单提交回执弹出悬浮 `SnackBar` 并直接调用 `clearFeedback()` 清零，同时向下传递留言墙与点赞表。
          return BlocConsumer<VisitorCubit, VisitorState>(
            listenWhen: (previous, current) =>
                current.feedbackMessage != null &&
                current.feedbackMessage != previous.feedbackMessage,
            listener: (context, visitorState) {
              final message = visitorState.feedbackMessage;
              if (message == null) return;
              final messenger = ScaffoldMessenger.maybeOf(context);
              if (messenger != null) {
                // 【Widget】SnackBar（Flutter 官方底部悬浮轻提示条组件）：向访客展示提交结果反馈。
                messenger.showSnackBar(
                  SnackBar(
                    // 【Widget】Text（Flutter 官方文本渲染组件）：显示仓储返回的中文确认文案。
                    content: Text(message),
                    behavior: SnackBarBehavior.floating,
                  ),
                );
              }
              context.read<VisitorCubit>().clearFeedback();
            },
            builder: (context, visitorState) {
              // 【Widget】BlocSelector<TwinChatCubit, TwinChatState, bool>（flutter_bloc 单字段切片订阅组件）：
              // 仅抽取 `isThinking` 布尔值驱动左侧 3D 人物思考光环，精准控制重绘边界。
              return BlocSelector<TwinChatCubit, TwinChatState, bool>(
                selector: (state) => state.isThinking,
                builder: (context, isTwinThinking) {
                  // 【Widget】BlocBuilder<TwinChatCubit, TwinChatState>（flutter_bloc 状态构建组件）：
                  // 读取数字分身完整消息列表与推荐提问胶囊，交给共享外壳视图渲染。
                  return BlocBuilder<TwinChatCubit, TwinChatState>(
                    builder: (context, twinState) {
                      // 【Widget】PortfolioShellView（fl_pkg_widget 共享 3D 叙事外壳组件）：
                      // 与 Bloc、Riverpod 两个对照应用 100% 复用同一套界面，仅左下角徽章标识为 `STATE · Cubit`。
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

/// 局域项目详情路由覆盖层胶水组件：供 `/projects/:slug` 子路由渲染在右侧杂志面板内部。
///
/// 通过 `ResumeCubit` 与 `VisitorCubit` 取出当前项目资料与点赞状态，再直接调用 Cubit 方法响应点赞和追问。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 构造项目详情路由胶水组件，接收地址栏路径参数中的项目唯一标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一业务标识。
  final String slug;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，组装项目详情展示视图。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocBuilder<ResumeCubit, ResumeState>（flutter_bloc 状态订阅组件）：按 slug 定位当前项目详情。
    return BlocBuilder<ResumeCubit, ResumeState>(
      builder: (context, resumeState) {
        final projects = switch (resumeState) {
          ResumeLoaded(:final bundle) => bundle.projects,
          _ => DemoResumeData.projects,
        };
        final project = ScopedProjectDetailView.resolveProject(slug, projects);

        // 【Widget】BlocBuilder<VisitorCubit, VisitorState>（flutter_bloc 状态订阅组件）：实时同步该项目的点赞计数与高亮态。
        return BlocBuilder<VisitorCubit, VisitorState>(
          builder: (context, visitorState) {
            // 【Widget】ScopedProjectDetailView（fl_pkg_widget 共享局域项目详情视图组件）：
            // 纯展示呈现项目架构亮点与工程决策，并将点赞与追问事件直接路由到对应 Cubit 方法。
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
