// =============================================================================
// 【L1 文件定位】纯 Bloc 极薄页面胶水层（fl_app_client_bloc/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 职责：作为 `go_router` `ShellRoute` 托管的持久化外壳页面，不再手写任何 3D 舞台、滚轮状态机
//   或四专栏界面布局，而是专注示范 `flutter_bloc` 的四大核心消费组件（`BlocListener`、
//   `BlocBuilder`、`BlocConsumer`、`BlocSelector`），把三大 Bloc 的状态快照和事件派发回调
//   透传给 `fl_pkg_widget` 提供的零依赖共享视图 `PortfolioShellView`。
// - 四大 Bloc 消费组件职责分工：
//   1) `BlocListener<ResumeBloc, ResumeState>`：只在首次进入离线演示模式时执行一次性日志提示，绝不重绘子树；
//   2) `BlocBuilder<ResumeBloc, ResumeState>`：订阅主简历包、聚合报表、加载态与技能筛选分类；
//   3) `BlocConsumer<VisitorBloc, VisitorState>`：同时承担弹出表单提交 `SnackBar`（listener）与传递
//      留言墙和点赞数据（builder）两项职责；
//   4) `BlocSelector<TwinChatBloc, TwinChatState, bool>`：精准切片订阅 `isThinking` 单个布尔值，
//      专门驱动左侧 3D 人物思考光环。
// - 上下游联动：
//   * 上游挂载方：`lib/router/app_router.dart` 中的 `ShellRoute.builder`；
//   * 下游展示层：`fl_pkg_widget` 中的 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/bloc/resume_bloc.dart';
import '../features/twin/bloc/twin_chat_bloc.dart';
import '../features/visitor/bloc/visitor_bloc.dart';

/// 纯 Bloc 对照应用的持久化外壳胶水页面，把三大事件驱动状态机与共享 3D 叙事视图连接起来。
class PortfolioShellPage extends StatelessWidget {
  /// 构造外壳胶水页面，接收当前激活的项目详情路由标识及可选子路由覆盖层。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前浏览器路径处于 `/projects/:slug` 时对应的项目标识，主画布 `/` 下为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 注入的右侧项目详情子路由组件，非空时在右侧面板内原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染策略，便于测试或未来热切换真实 3D 引擎。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】`@override`（Dart 核心内置注解）：由编译器严格校验准确覆写 `StatelessWidget.build`，
  // 依次嵌套四大 Bloc 消费组件并把聚合后的状态数据与事件派发函数传入共享 `PortfolioShellView`。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocListener<ResumeBloc, ResumeState>（flutter_bloc 副作用监听组件）：
    // 只在状态从非降级首次切换到离线演示模式时打印诊断日志，不会触发任何额外界面重建。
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
      // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（flutter_bloc 状态订阅构建组件）：
      // 监听简历聚合状态，在数据尚未返回前先以本地演示数据包铺底，确保首屏打开瞬间零白屏。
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

          // 【Widget】BlocConsumer<VisitorBloc, VisitorState>（flutter_bloc 监听与构建二合一组件）：
          // 当访客表单提交完成后由 listener 弹出悬浮提示条并立即派发清零事件，同时由 builder 把最新
          // 留言墙列表、点赞字典与已赞集合同步给界面渲染。
          return BlocConsumer<VisitorBloc, VisitorState>(
            listenWhen: (previous, current) =>
                current.feedbackMessage != null &&
                current.feedbackMessage != previous.feedbackMessage,
            listener: (context, visitorState) {
              final message = visitorState.feedbackMessage;
              if (message == null) return;
              final messenger = ScaffoldMessenger.maybeOf(context);
              if (messenger != null) {
                // 【Widget】SnackBar（Flutter 官方底部悬浮轻提示条组件）：向访客反馈留言已入库或演示收录。
                messenger.showSnackBar(
                  SnackBar(
                    // 【Widget】Text（Flutter 官方文本渲染组件）：展示由访客仓储返回的统一中文回执文案。
                    content: Text(message),
                    behavior: SnackBarBehavior.floating,
                  ),
                );
              }
              context.read<VisitorBloc>().add(
                const VisitorEvent.feedbackCleared(),
              );
            },
            builder: (context, visitorState) {
              // 【Widget】BlocSelector<TwinChatBloc, TwinChatState, bool>（flutter_bloc 单字段切片订阅组件）：
              // 只提取 `isThinking` 布尔值用于驱动左侧 3D 人物思考光环，精准演示如何隔离高频状态切片。
              return BlocSelector<TwinChatBloc, TwinChatState, bool>(
                selector: (state) => state.isThinking,
                builder: (context, isTwinThinking) {
                  // 【Widget】BlocBuilder<TwinChatBloc, TwinChatState>（flutter_bloc 状态构建组件）：
                  // 订阅数字分身的完整对话气泡流和快捷提问胶囊列表，透传给共享外壳视图。
                  return BlocBuilder<TwinChatBloc, TwinChatState>(
                    builder: (context, twinState) {
                      // 【Widget】PortfolioShellView（fl_pkg_widget 共享 3D 叙事外壳组件）：
                      // 完全零状态管理依赖的纯展示层，统一负责渲染五层 Z 轴舞台、滚轮正倒放与四专栏杂志面板。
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

/// 局域项目详情路由覆盖层胶水组件：供 `/projects/:slug` 子路由挂载到右侧杂志面板内部。
///
/// 本组件只负责从 `ResumeBloc` 和 `VisitorBloc` 取出当前项目的资料与实时点赞数，然后交给
/// `fl_pkg_widget` 中的纯展示组件 `ScopedProjectDetailView` 完成全部排版渲染。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 构造项目详情路由胶水组件，接收地址栏路径参数中的项目唯一标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一业务标识。
  final String slug;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，组装详情数据与交互回调。
  @override
  Widget build(BuildContext context) {
    // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（flutter_bloc 状态订阅组件）：读取项目列表按 slug 查找详情。
    return BlocBuilder<ResumeBloc, ResumeState>(
      builder: (context, resumeState) {
        final projects = switch (resumeState) {
          ResumeLoaded(:final bundle) => bundle.projects,
          _ => DemoResumeData.projects,
        };
        final project = ScopedProjectDetailView.resolveProject(slug, projects);

        // 【Widget】BlocBuilder<VisitorBloc, VisitorState>（flutter_bloc 状态订阅组件）：实时同步该项目的点赞数与已赞态。
        return BlocBuilder<VisitorBloc, VisitorState>(
          builder: (context, visitorState) {
            // 【Widget】ScopedProjectDetailView（fl_pkg_widget 共享局域项目详情视图组件）：
            // 纯展示渲染单个项目的架构高亮展板、工程决策正文及外链与点赞操作按钮。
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
