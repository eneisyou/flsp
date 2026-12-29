// =============================================================================
// 【文件定位】纯 Cubit 页面状态组装层（fl_app_client_cubit/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面组装（lib/pages/），作为 `flutter_bloc` 状态层与
//   共享纯展示组件包 `fl_pkg_widget` 之间的薄适配器，不包含任何视觉排版或 3D 动效实现。
// - 【作用与原理】
//   本文件只负责两件纯粹的连线工作：
//   1. 完整示范 `flutter_bloc` 的四种消费组件（`BlocListener`、`BlocBuilder`、`BlocConsumer`、
//      `BlocSelector`），分别订阅 `ResumeCubit`、`VisitorCubit` 与 `TwinChatCubit` 的状态切片
//      与一次性副作用（打印离线降级日志、弹出表单反馈 `SnackBar`）；
//   2. 将用户的技能筛选、留言提交、项目点赞、AI 提问、对话重置与项目详情跳转回调直接转给
//      对应 Cubit 的公开业务方法或 `GoRouter` 的 `context.go(...)`，并将组装后的纯数据交给
//      `fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（`PortfolioShellView`）与
//      `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`（`ScopedProjectDetailView`）。
// - 【依赖来源】
//   * `ResumeCubit`、`VisitorCubit`、`TwinChatCubit`：均由 `fl_app_client_cubit/lib/main.dart` 中的
//     `MultiBlocProvider` 挂载在组件树根部，本文件通过订阅组件和 `context.read<...>()` 从 `BuildContext` 查找获得；
//   * 声明式路由导航 `context.go(...)`：由 `fl_app_client_cubit/lib/main.dart` 的 `MaterialApp.router`
//     与 `fl_app_client_cubit/lib/router/app_router.dart` 中的 `GoRouter` 提供。
// - 【调用链路】
//   * 上游挂载方：`fl_app_client_cubit/lib/router/app_router.dart` 中的 `ShellRoute.builder`
//     （挂载 `PortfolioShellPage`）与 `/projects/:slug` 子路由（挂载 `ProjectDetailRouteOverlay`）；
//   * 下游状态层：`ResumeCubit`、`VisitorCubit`、`TwinChatCubit`；
//   * 下游展示层：`fl_pkg_widget` 导出的 `PortfolioShellView`、`ScopedProjectDetailView` 与 `AvatarStageRenderer`。
// - 【数据流向】
//   1. 状态流向界面：三大 Cubit `emit` 新状态 ──▶ 四个 `flutter_bloc` 订阅组件读取最新数据
//      ──▶ 传入共享纯展示视图渲染界面；
//   2. 交互流向状态：用户点击/输入 ──▶ 触发回调 ──▶ `context.read<...Cubit>().method(...)`
//      ──▶ Cubit 经领域用例更新状态并重新驱动界面。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart` 使用完全相同的四大 `flutter_bloc`
//   订阅组件；唯一区别在于事件派发从 `context.read<...Bloc>().add(SomeEvent(...))` 简化为
//   直接调用 `context.read<...Cubit>().method(...)`。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `DemoResumeData` 首屏占位常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入共享纯展示组件包（`fl_pkg_widget/lib/fl_pkg_widget.dart`），提供 `PortfolioShellView`、
// `ScopedProjectDetailView` 与 `AvatarStageRenderer`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 `flutter_bloc` 包，提供 `BlocListener`、`BlocBuilder`、`BlocConsumer`、`BlocSelector` 与 `context.read`。
import 'package:flutter_bloc/flutter_bloc.dart';
// 引入 `go_router` 包，为 `BuildContext` 提供声明式路由跳转扩展方法 `context.go(...)`。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供 `StatelessWidget`、`ScaffoldMessenger`、`SnackBar`、`Text`、`debugPrint`。
import 'package:material_ui/material_ui.dart';

// 引入简历域状态管理器与密封状态类（`fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart`）。
import '../features/resume/cubit/resume_cubit.dart';
// 引入 AI 数字分身对话状态管理器与状态类（`fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart`）。
import '../features/twin/cubit/twin_chat_cubit.dart';
// 引入访客留言与点赞状态管理器与状态类（`fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart`）。
import '../features/visitor/cubit/visitor_cubit.dart';

// 【分区】主 3D 展示页常驻组装组件

/// 纯 Cubit 对照应用的常驻主页面组件，把三个 Cubit 的状态和公开业务方法接入共享的 `PortfolioShellView`。
class PortfolioShellPage extends StatelessWidget {
  /// 构造常驻主页面组件，由 `fl_app_client_cubit/lib/router/app_router.dart` 的 `ShellRoute.builder` 创建。
  const PortfolioShellPage({
    // 透传给 `StatelessWidget` 基类的组件标识键。
    super.key,
    // 当前浏览器处于 `/projects/:slug` 路径时的项目标识；在首页 `/` 时由路由层传入 `null`。
    this.activeProjectSlug,
    // 由 `ShellRoute.builder` 传入的右侧项目详情覆盖层组件；非空时在右侧局部替换四专栏视图。
    this.detailChild,
    // 可选的自定义 3D 舞台渲染器；默认留空使用共享视图内置渲染器，测试或扩展时可替换。
    this.stageRenderer,
  });

  /// 当前浏览器处于 `/projects/:slug` 路径时的项目标识；在首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情覆盖层组件；非空时在右侧原地覆盖展示单个项目详情。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染器，便于测试替身或未来切换其他 3D 渲染后端。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `StatelessWidget.build`，嵌套组装四个 `flutter_bloc` 订阅组件并输出共享主视图；
  //   2. 等效写法：省略注解语法等效，但会触发 `flutter_lints` 的 `annotate_overrides` 告警；
  //   3. 选择原因：明确标识无状态组件的界面构建入口。
  @override
  Widget build(
    // Flutter 框架传入的当前组件树上下文，用于向上查找 `MultiBlocProvider` 提供的三大 Cubit 及 `GoRouter`。
    BuildContext context,
  ) {
    // 【Widget】BlocListener<ResumeCubit, ResumeState>（来自 `package:flutter_bloc`）：
    //   副作用监听组件（`Cubit` 与 `Bloc` 共享同一基类 `BlocBase`，因此完全通用）；
    //   仅在首次从在线/加载状态切入离线演示模式时打印一次中文诊断日志，自身不触发子树重建。
    return BlocListener<ResumeCubit, ResumeState>(
      listenWhen:
          (
            // 状态变更前的旧 `ResumeState` 快照，由 `BlocListener` 传入。
            previous,
            // 状态变更后的新 `ResumeState` 快照，由 `BlocListener` 传入。
            current,
          ) =>
              // 只有当前已加载且处于离线降级模式、同时上一状态并非离线降级时才触发一次，避免切换分类时反复刷日志。
              current is ResumeLoaded &&
              current.usingDemoFallback &&
              !(previous is ResumeLoaded && previous.usingDemoFallback),
      listener:
          (
            // 监听器触发时的上下文对象。
            context,
            // 满足 `listenWhen` 条件的新 `ResumeState` 快照。
            state,
          ) {
            // 如果离线降级附带了中文提示语，则输出带 `[flsp·Cubit]` 前缀的控制台日志便于联调排查。
            if (state is ResumeLoaded && state.notice != null) {
              debugPrint('[flsp·Cubit] ${state.notice}');
            }
          },
      // 【Widget】BlocBuilder<ResumeCubit, ResumeState>（来自 `package:flutter_bloc`）：
      //   订阅简历总览与技能筛选状态变化并重建界面；在首屏尚未加载完成前先用 `DemoResumeData` 占位避免白屏。
      child: BlocBuilder<ResumeCubit, ResumeState>(
        builder:
            (
              // 当前构建节点的 `BuildContext`。
              context,
              // `ResumeCubit` 当前最新发出的 `ResumeState` 密封状态快照。
              resumeState,
            ) {
              // 通过 Dart 3 模式匹配提取简历主包：已加载则用真实/用例排序数据，加载中先用本地常量兜底。
              final bundle = switch (resumeState) {
                ResumeLoaded(:final bundle) => bundle,
                _ => DemoResumeData.bundle,
              };
              // 通过模式匹配提取统计报表：已加载用最新报表，首屏加载前先用本地默认报表占位。
              final analytics = switch (resumeState) {
                ResumeLoaded(:final analytics) => analytics,
                _ => DemoResumeData.analytics,
              };
              // 初始态与加载中态均视为加载中，供共享视图展示对应加载指示状态。
              final isLoading =
                  resumeState is ResumeInitial || resumeState is ResumeLoading;
              // 提取当前选中的技能分类标签（未加载完成或展示「全部」时均为 `null`）。
              final selectedCategory = switch (resumeState) {
                ResumeLoaded(:final selectedCategory) => selectedCategory,
                _ => null,
              };

              // 【Widget】BlocConsumer<VisitorCubit, VisitorState>（来自 `package:flutter_bloc`）：
              //   将副作用监听 `listener` 与界面构建 `builder` 合二为一：
              //   `listener` 捕捉非空且发生变化的一次性 `feedbackMessage` 弹出悬浮 `SnackBar` 并立刻清空；
              //   `builder` 将留言墙、点赞统计表、已点赞集合与提交态透传给下层视图。
              return BlocConsumer<VisitorCubit, VisitorState>(
                listenWhen:
                    (
                      // 变更前的旧 `VisitorState` 快照。
                      previous,
                      // 变更后的新 `VisitorState` 快照。
                      current,
                    ) =>
                        // 仅当存在非空提示文案且与上次文案不同时才弹出提示条（配合 `submitMessage` 先置空机制）。
                        current.feedbackMessage != null &&
                        current.feedbackMessage != previous.feedbackMessage,
                listener:
                    (
                      // 用于查找外层 `ScaffoldMessenger` 与 `VisitorCubit` 的上下文对象。
                      context,
                      // 携带新 `feedbackMessage` 的 `VisitorState` 快照。
                      visitorState,
                    ) {
                      // 取出待展示的一次性中文反馈文案；为空则安全退出。
                      final message = visitorState.feedbackMessage;
                      if (message == null) return;
                      // 尝试查找最近的 `ScaffoldMessengerState`（使用 `maybeOf` 防止无 `Scaffold` 祖先时抛异常）。
                      final messenger = ScaffoldMessenger.maybeOf(context);
                      if (messenger != null) {
                        // 【Widget】SnackBar（来自 `package:material_ui`）：底部悬浮提示条，展示校验提醒或提交成功回执。
                        messenger.showSnackBar(
                          SnackBar(
                            // 【Widget】Text（来自 `package:material_ui`）：渲染用例层或仓储层返回的中文反馈文本。
                            content: Text(message),
                            behavior: SnackBarBehavior.floating,
                          ),
                        );
                      }
                      // 弹窗调度完毕后立即把状态里的 `feedbackMessage` 清回 `null`，避免组件重建重复触发提示。
                      context.read<VisitorCubit>().clearFeedback();
                    },
                builder:
                    (
                      // 当前构建节点的 `BuildContext`。
                      context,
                      // `VisitorCubit` 当前最新发出的 `VisitorState` 快照。
                      visitorState,
                    ) {
                      // 【Widget】BlocSelector<TwinChatCubit, TwinChatState, bool>（来自 `package:flutter_bloc`）：
                      //   示范按单字段切片订阅（只投影提取 `state.isThinking` 布尔值）；此处外层嵌套在
                      //   `BlocBuilder<TwinChatCubit, TwinChatState>` 外侧以集中展示四大消费组件用法，
                      //   独立使用 `BlocSelector` 包裹单个轻量子组件时可实现只在该字段变化时精准局部重绘。
                      return BlocSelector<TwinChatCubit, TwinChatState, bool>(
                        selector: (
                          // `TwinChatCubit` 发出的完整对话状态快照。
                          state,
                        ) => state.isThinking,
                        builder:
                            (
                              // 当前构建节点的 `BuildContext`。
                              context,
                              // 经由 `selector` 提取出的布尔值，标识 AI 数字分身是否正在思考（驱动左侧 3D 光环）。
                              isTwinThinking,
                            ) {
                              // 【Widget】BlocBuilder<TwinChatCubit, TwinChatState>（来自 `package:flutter_bloc`）：
                              //   读取完整对话历史 `messages` 与最新推荐问题 `suggestedQuestions` 交给共享主视图。
                              return BlocBuilder<TwinChatCubit, TwinChatState>(
                                builder:
                                    (
                                      // 当前构建节点的 `BuildContext`，供交互回调调用 `context.read<...>()` 与 `context.go(...)`。
                                      context,
                                      // `TwinChatCubit` 当前最新的对话状态快照。
                                      twinState,
                                    ) {
                                      // 【Widget】PortfolioShellView（定义于 `fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`）：
                                      //   三套对照应用 100% 共享的 3D 叙事主画布组件；仅通过 `stateBadgeLabel: 'Cubit'` 标明状态引擎。
                                      return PortfolioShellView(
                                        bundle: bundle,
                                        analytics: analytics,
                                        isLoading: isLoading,
                                        selectedCategory: selectedCategory,
                                        onCategorySelected:
                                            (
                                              // 用户点击的技能分类标签（或 `null` 表示全部），来自 `SkillsSectionView`。
                                              category,
                                            ) => context
                                                .read<ResumeCubit>()
                                                .selectCategory(category),
                                        visitorMessages: visitorState.messages,
                                        projectStats: visitorState.projectStats,
                                        likedSlugs: visitorState.likedSlugs,
                                        isSubmittingVisitor:
                                            visitorState.isSubmitting,
                                        onSubmitVisitorMessage:
                                            (
                                              // 用户在留言/邀约表单填写并提交的原始请求对象，来自 `VisitorSectionView`。
                                              request,
                                            ) => context
                                                .read<VisitorCubit>()
                                                .submitMessage(request),
                                        onLikeProject:
                                            (
                                              // 用户点击点赞按钮对应的项目唯一路由标识 `slug`，来自 `ProjectsSectionView`。
                                              slug,
                                            ) => context
                                                .read<VisitorCubit>()
                                                .likeProject(slug),
                                        twinMessages: twinState.messages,
                                        isTwinThinking: isTwinThinking,
                                        suggestedQuestions:
                                            twinState.suggestedQuestions,
                                        onAskTwin:
                                            (
                                              // 用户键入或点击推荐胶囊发出的提问文本，来自 `TwinChatSectionView`。
                                              question,
                                            ) => context
                                                .read<TwinChatCubit>()
                                                .askQuestion(question),
                                        onResetTwin: () => context
                                            .read<TwinChatCubit>()
                                            .resetConversation(),
                                        activeProjectSlug: activeProjectSlug,
                                        detailOverlay: detailChild,
                                        onOpenProjectDetail:
                                            (
                                              // 用户在作品列表中点击的项目 DTO 对象，读取其 `slug` 跳转到 `/projects/:slug`。
                                              project,
                                            ) => context.go(
                                              '/projects/${project.slug}',
                                            ),
                                        onCloseProjectDetail: () =>
                                            context.go('/'),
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
/// 【作用与原理】分别从 `ResumeCubit` 查找匹配的项目详情、从 `VisitorCubit` 读取实时点赞数与高亮态，
/// 并将返回、点赞和「向 AI 追问该项目」三个按钮回调直接连到 `GoRouter` 与对应 Cubit 的公开方法。
class ProjectDetailRouteOverlay extends StatelessWidget {
  /// 构造项目详情路由覆盖层组件，由 `fl_app_client_cubit/lib/router/app_router.dart` 在命中 `/projects/:slug` 时创建。
  const ProjectDetailRouteOverlay({
    // 透传给 `StatelessWidget` 基类的组件标识键。
    super.key,
    // 从浏览器路径 `/projects/:slug` 提取出的必填项目唯一标识。
    required this.slug,
  });

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一标识（如 `'flsp-monorepo'`）。
  final String slug;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `StatelessWidget.build`，组装项目详情展示视图与交互回调；
  //   2. 等效写法：省略注解语法等效，但会触发 `annotate_overrides` 规范告警；
  //   3. 选择原因：明确标识详情覆盖层无状态组件的界面构建入口。
  @override
  Widget build(
    // 当前路由子树上下文，用于订阅 `ResumeCubit`/`VisitorCubit` 并在点击按钮时读取 `TwinChatCubit` 与 `GoRouter`。
    BuildContext context,
  ) {
    // 【Widget】BlocBuilder<ResumeCubit, ResumeState>（来自 `package:flutter_bloc`）：
    //   读取最新项目列表，通过共享工具方法 `ScopedProjectDetailView.resolveProject` 解析当前 `slug` 对应项目。
    return BlocBuilder<ResumeCubit, ResumeState>(
      builder:
          (
            // 当前构建节点上下文。
            context,
            // `ResumeCubit` 最新状态快照。
            resumeState,
          ) {
            // 已加载完成时使用用例返回的全部项目列表，尚未加载完时先回退至本地 `DemoResumeData.projects` 以支持深链直达。
            final projects = switch (resumeState) {
              ResumeLoaded(:final bundle) => bundle.projects,
              _ => DemoResumeData.projects,
            };
            // 按 `slug` 查找项目详情；若路径包含未知 `slug`，共享工具会自动回退到首个项目防止空屏崩溃。
            final project = ScopedProjectDetailView.resolveProject(
              slug,
              projects,
            );

            // 【Widget】BlocBuilder<VisitorCubit, VisitorState>（来自 `package:flutter_bloc`）：
            //   实时同步该项目的点赞数、浏览量与当前会话是否已点赞的高亮状态。
            return BlocBuilder<VisitorCubit, VisitorState>(
              builder:
                  (
                    // 当前构建节点上下文。
                    context,
                    // `VisitorCubit` 最新状态快照。
                    visitorState,
                  ) {
                    // 【Widget】ScopedProjectDetailView（定义于 `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`）：
                    //   三套前端共享的纯展示项目详情视图，把返回、点赞与向 AI 追问三个动作通过回调交回本组装层。
                    return ScopedProjectDetailView(
                      project: project,
                      stats: visitorState.projectStats[project.slug],
                      isLiked: visitorState.likedSlugs.contains(project.slug),
                      onBack: () => context.go('/'),
                      onLikeProject: () => context
                          .read<VisitorCubit>()
                          .likeProject(project.slug),
                      onAskTwinAboutProject: () {
                        // 先切回首页 `/` 关闭右侧详情覆盖层以露出四专栏与 AI 对话区，再立即向分身发起针对该项目的提问。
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
