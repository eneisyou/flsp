// =============================================================================
// 【文件定位】纯 Riverpod 页面组装与状态订阅文件（fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面层（`pages/`），负责把 Riverpod 状态快照与回调接到共享纯展示组件。
// - 【作用与原理】
//   本文件包含两个轻量的 `ConsumerWidget`：
//   1. `PortfolioShellPage`：统一订阅简历、访客、AI 数字分身三个模块的 Provider，用 `ref.listen` 处理一次性底部提示条，
//      用 `ref.watch` 读取界面渲染数据，用 `ref.read(...notifier)` 转发用户点击动作，最终全部传给共享视图 `PortfolioShellView`；
//   2. `ProjectDetailRouteOverlay`：在 `/projects/:slug` 路径下直接订阅带参 Family Provider `projectBySlugProvider(slug)`
//      与 `visitorProvider`，把项目详情、点赞统计及操作回调交给共享视图 `ScopedProjectDetailView`。
// - 【依赖来源与调用链路】
//   * 上游挂载方：`fl_app_client_riverpod/lib/router/app_router.dart` 中的 `ShellRoute.builder` 与 `/projects/:slug` 子路由；
//   * 状态与动作来源：
//     - `fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart`（`resumeSnapshotProvider`、`selectedSkillCategoryProvider`、`projectBySlugProvider`）；
//     - `fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart`（`visitorProvider`）；
//     - `fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart`（`twinChatProvider`）；
//   * 下游共享展示层：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart` 与 `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`。
// - 【数据流向】
//   各 Riverpod Provider 产出不可变状态 ──▶ `PortfolioShellPage` 通过 `ref.watch` / `ref.listen` 读取状态并响应提示条
//   ──▶ 以纯只读参数与回调函数形式传入 `PortfolioShellView` / `ScopedProjectDetailView`
//   ──▶ 用户触发交互回调 ──▶ 通过 `ref.read(...notifier)` 调用 Notifier 方法或 `context.go(...)` 切换路由。
// - 【对比学习】
//   * `ref.listen(...)` 对应 `flutter_bloc` 的 `BlocListener` / `BlocConsumer.listener`；
//   * `ref.watch(...)` 对应 `BlocBuilder`；
//   * `ref.watch(twinChatProvider.select((s) => s.isThinking))` 对应 `BlocSelector`；
//   * `ref.read(...notifier)` 对应 `context.read<...>()`，只在交互回调里读取控制器而不订阅重建。
// =============================================================================

// 引入纯 Dart 共享数据层，获取首屏未就绪时的本地演示兜底常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入共享 UI 设计系统，获取 `PortfolioShellView`、`ScopedProjectDetailView` 与 `AvatarStageRenderer`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Riverpod 3 核心库，获取 `ConsumerWidget`、`WidgetRef` 与 `AsyncValue`。
import 'package:flutter_riverpod/flutter_riverpod.dart';
// 引入声明式路由库，使用 `BuildContext` 扩展方法 `context.go(...)` 在 `/` 与 `/projects/:slug` 间切换路径。
import 'package:go_router/go_router.dart';
// 引入 Material 3 组件库，提供 `ScaffoldMessenger`、`SnackBar`、`Text` 与 `debugPrint`。
import 'package:material_ui/material_ui.dart';

// 引入首屏简历总览用例结果类型 `ResumeOverviewResult`（供 `ref.listen` 泛型参数使用）。
import '../domain/usecases/load_resume_overview_use_case.dart';
// 引入简历、AI 分身与访客三域 Riverpod Provider。
import '../features/resume/provider/resume_providers.dart';
import '../features/twin/provider/twin_chat_provider.dart';
import '../features/visitor/provider/visitor_provider.dart';

// 【分区】一、主画布常驻外壳页面

/// 纯 Riverpod 应用的主外壳页面，继承 `ConsumerWidget` 以扁平写法订阅全部模块状态并连接共享视图。
class PortfolioShellPage extends ConsumerWidget {
  /// 创建主外壳页面，接收当前激活的项目详情 `slug`、右侧详情子页面以及可选的 3D 舞台渲染策略。
  const PortfolioShellPage({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 当前浏览器处于 `/projects/:slug` 时的项目唯一标识，由 `app_router.dart` 的 `ShellRoute.builder` 解析传入；首页 `/` 时为 `null`。
    this.activeProjectSlug,
    // 当前命中的右侧详情子路由组件（`ProjectDetailRouteOverlay`），由 `ShellRoute.builder` 传入；首页 `/` 时为 `null`。
    this.detailChild,
    // 可选的自定义 3D 舞台渲染实现（`AvatarStageRenderer`），未传时由 `PortfolioShellView` 默认创建 7 层 Canvas 2.5D 舞台。
    this.stageRenderer,
  });

  /// 当前浏览器处于 `/projects/:slug` 路径时的项目路由标识；位于首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情子路由组件；非空时会在右侧面板原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染器，方便测试替换或日后接入其他 3D 渲染方案。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置常量注解）：覆写 `ConsumerWidget.build`，使用 `WidgetRef ref` 订阅状态并装配共享外壳组件；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于查找 `ScaffoldMessenger` 弹出提示条和调用 `context.go(...)` 切换路由。
    BuildContext context,
    // Riverpod 组件级引用句柄，提供 `ref.watch`（订阅重建）、`ref.listen`（副作用监听）和 `ref.read`（回调内读取）。
    WidgetRef ref,
  ) {
    // 一次性副作用监听 1：当 `resumeSnapshotProvider` 首次切入离线演示模式时打印调试日志并弹出底部悬浮提示条。
    ref.listen<AsyncValue<ResumeOverviewResult>>(resumeSnapshotProvider, (
      // 上一次状态快照（首次通知时可能为 `null`），用于判断是否刚从非演示态切入演示态，防止重复弹窗。
      previous,
      // 本次最新状态快照，从中读取 `value` 中的 `isDemoMode` 与 `notice`。
      next,
    ) {
      final previousDemo = previous?.value?.isDemoMode ?? false;
      final currentResult = next.value;
      if (currentResult != null &&
          currentResult.isDemoMode &&
          !previousDemo &&
          currentResult.notice != null) {
        debugPrint('[flsp·Riverpod] ${currentResult.notice}');
        final messenger = ScaffoldMessenger.maybeOf(context);
        if (messenger != null) {
          // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：通知访客当前后端未连接，已自动切换本地演示数据。
          messenger.showSnackBar(
            SnackBar(
              // 【Widget】Text（Flutter 官方文本组件）：展示来自 `ResumeRepository.demoFallbackNotice` 的离线切换说明。
              content: Text(currentResult.notice!),
              behavior: SnackBarBehavior.floating,
            ),
          );
        }
      }
    });

    // 一次性副作用监听 2：当 `visitorProvider` 产出新的提交反馈或校验提示文案时弹出提示条，随后立即清空防止重弹。
    ref.listen<VisitorState>(visitorProvider, (
      // 上一次访客状态快照，用于对比 `feedbackMessage` 是否确实发生了变化。
      previous,
      // 本次最新访客状态快照，从中读取 `feedbackMessage`。
      next,
    ) {
      final message = next.feedbackMessage;
      if (message == null || message == previous?.feedbackMessage) return;
      final messenger = ScaffoldMessenger.maybeOf(context);
      if (messenger != null) {
        // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：向访客展示表单校验提醒、真实后端保存或离线演示收录提示。
        messenger.showSnackBar(
          SnackBar(
            // 【Widget】Text（Flutter 官方文本组件）：展示 `SubmitVisitorInquiryOutcome.feedbackMessage`。
            content: Text(message),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
      // 安排弹窗后立刻清空 `feedbackMessage`，避免后续无关状态重建时重复弹出同一条提示。
      ref.read(visitorProvider.notifier).clearFeedback();
    });

    // 订阅异步简历总览快照；在首屏远程数据尚未返回前先用 `DemoResumeData` 垫底，保证首屏即刻完整呈现不闪白。
    final resumeAsync = ref.watch(resumeSnapshotProvider);
    final resumeResult = resumeAsync.value;
    final bundle = resumeResult?.bundle ?? DemoResumeData.bundle;
    final analytics = resumeResult?.analytics ?? DemoResumeData.analytics;

    // 订阅当前选中的技能分类与访客模块完整状态快照。
    final selectedCategory = ref.watch(selectedSkillCategoryProvider);
    final visitorState = ref.watch(visitorProvider);
    // 示范通过 `Provider.select` 单独提取 `isThinking` 布尔字段（连同下方 `twinState` 一起分别驱动 3D 说话状态与聊天流）。
    final isTwinThinking = ref.watch(
      twinChatProvider.select(
        (
          // `TwinChatNotifier` 当前不可变状态快照。
          state,
        ) => state.isThinking,
      ),
    );
    final twinState = ref.watch(twinChatProvider);

    // 【Widget】PortfolioShellView（`fl_pkg_widget` 共享 3D 滚轮叙事外壳视图）：
    // Bloc、Cubit、Riverpod 三套前端应用共用这同一个纯展示组件，仅左下角角标文字 `stateBadgeLabel` 区分当前架构路线。
    return PortfolioShellView(
      bundle: bundle,
      analytics: analytics,
      isLoading: resumeAsync.isLoading,
      selectedCategory: selectedCategory,
      onCategorySelected: (
        // 用户点击的技能分类名（或 `null` 表示恢复全部），转发给 `SelectedSkillCategoryNotifier.select`。
        category,
      ) => ref.read(selectedSkillCategoryProvider.notifier).select(category),
      visitorMessages: visitorState.messages,
      projectStats: visitorState.projectStats,
      likedSlugs: visitorState.likedSlugs,
      isSubmittingVisitor: visitorState.isSubmitting,
      onSubmitVisitorMessage: (
        // 留言表单组装好的请求对象，转发给 `VisitorNotifier.submitMessage`。
        request,
      ) => ref.read(visitorProvider.notifier).submitMessage(request),
      onLikeProject: (
        // 被点赞的项目唯一标识 `slug`，转发给 `VisitorNotifier.likeProject`。
        slug,
      ) => ref.read(visitorProvider.notifier).likeProject(slug),
      twinMessages: twinState.messages,
      isTwinThinking: isTwinThinking,
      suggestedQuestions: twinState.suggestedQuestions,
      onAskTwin: (
        // 用户输入的提问或快捷问题文本，转发给 `TwinChatNotifier.askQuestion`。
        question,
      ) => ref.read(twinChatProvider.notifier).askQuestion(question),
      onResetTwin: () =>
          ref.read(twinChatProvider.notifier).resetConversation(),
      activeProjectSlug: activeProjectSlug,
      detailOverlay: detailChild,
      onOpenProjectDetail: (
        // 被选中的项目对象，使用其 `slug` 通过 `go_router` 导航至 `/projects/:slug`。
        project,
      ) => context.go('/projects/${project.slug}'),
      onCloseProjectDetail: () => context.go('/'),
      stageRenderer: stageRenderer,
      stateBadgeLabel: 'Riverpod',
    );
  }
}

// 【分区】二、右侧局域项目详情覆盖层页面

/// 右侧项目详情路由页面，示范通过带参 Family Provider `projectBySlugProvider(slug)` 按路径参数查找项目。
///
/// 【作用与原理】浏览器进入 `/projects/:slug` 时，本组件订阅该 `slug` 对应的项目资料与访客点赞状态；
/// 如果用户手工输入了不存在的 `slug`，则经 `ScopedProjectDetailView.resolveProject` 回退到演示首项，防止详情面板空白或报错。
class ProjectDetailRouteOverlay extends ConsumerWidget {
  /// 创建右侧项目详情页面，接收路由路径参数里的项目唯一标识 `slug`。
  const ProjectDetailRouteOverlay({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 从 `/projects/:slug` 路径参数解析出的项目唯一标识，由 `app_router.dart` 传入。
    required this.slug,
  });

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一标识。
  final String slug;

  // 【注解】@override（Dart 内置常量注解）：覆写 `ConsumerWidget.build`，读取对应项目详情并交给共享视图展示；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于调用 `context.go('/')` 返回四专栏画廊。
    BuildContext context,
    // Riverpod 组件级引用句柄，用于订阅 `projectBySlugProvider(slug)` 与 `visitorProvider`，并在点击回调中调用 Notifier。
    WidgetRef ref,
  ) {
    // 通过带参 Family Provider 按 `slug` 精确查找项目；若路径参数未知则回退到本地演示项目首项。
    final matchedProject = ref.watch(projectBySlugProvider(slug));
    final project =
        matchedProject ??
        ScopedProjectDetailView.resolveProject(slug, DemoResumeData.projects);
    final visitorState = ref.watch(visitorProvider);

    // 【Widget】ScopedProjectDetailView（`fl_pkg_widget` 共享右侧项目详情组件）：
    // 纯展示渲染单个项目的架构展板、工程决策正文、点赞按钮以及一键追问 AI 分身按钮。
    return ScopedProjectDetailView(
      project: project,
      stats: visitorState.projectStats[project.slug],
      isLiked: visitorState.likedSlugs.contains(project.slug),
      onBack: () => context.go('/'),
      onLikeProject: () =>
          ref.read(visitorProvider.notifier).likeProject(project.slug),
      onAskTwinAboutProject: () {
        // 先切回首页 `/` 展示四专栏，同时向 AI 数字分身自动发送针对当前项目的架构追问。
        context.go('/');
        ref
            .read(twinChatProvider.notifier)
            .askQuestion('请详细介绍项目《${project.title}》的核心架构与工程亮点？');
      },
    );
  }
}
