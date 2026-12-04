// =============================================================================
// 【文件定位】纯 Riverpod 页面组装与状态订阅文件（fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Presentation 层 -> 页面层（pages/），把 Riverpod 状态与回调接到共享展示组件 `PortfolioShellView`。
// - 【作用与原理】
//   本文件包含两个轻量的 `ConsumerWidget`：
//   1. `PortfolioShellPage`：监听简历、访客、数字分身三个模块的状态，把一次性提示条交给 `ref.listen`，
//      把数据字段交给 `ref.watch`，把用户点击事件交给 `ref.read(...notifier)`，再传进共享组件 `PortfolioShellView`；
//   2. `ProjectDetailRouteOverlay`：在 `/projects/:slug` 路径下直接订阅带参 Family Provider
//      `projectBySlugProvider(slug)`，按路径参数取出对应项目并传给共享组件 `ScopedProjectDetailView`。
// - 【依赖来源】
//   * `resumeSnapshotProvider`（返回 `AsyncValue<ResumeOverviewResult>`）：由 `lib/features/resume/provider/resume_providers.dart`
//     里的 `ResumeSnapshotNotifier` 创建并常驻缓存，底层调用 `loadResumeOverviewUseCaseProvider`；
//   * `selectedSkillCategoryProvider`：由 `resume_providers.dart` 里的 `SelectedSkillCategoryNotifier` 创建并常驻缓存；
//   * `projectBySlugProvider(slug)`：由 `resume_providers.dart` 里的 `projectBySlug(Ref ref, String slug)` 按参数缓存；
//   * `visitorProvider`：由 `lib/features/visitor/provider/visitor_provider.dart` 里的 `VisitorNotifier` 创建并常驻缓存；
//   * `twinChatProvider`：由 `lib/features/twin/provider/twin_chat_provider.dart` 里的 `TwinChatNotifier` 创建并常驻缓存。
// - 【调用链路】
//   * 上游挂载方：`lib/router/app_router.dart` 中的 `ShellRoute.builder` 和 `/projects/:slug` 子路由；
//   * 下游展示层：`fl_pkg_widget` 中的 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// - 【数据流向】
//   各个 Riverpod Provider 产出最新状态快照
//   ──▶ `PortfolioShellPage` 通过 `ref.watch` / `ref.listen` 读取状态并响应提示条
//   ──▶ 以普通只读参数和回调函数的形式传给 `PortfolioShellView` / `ScopedProjectDetailView`
//   ──▶ 用户点击按钮时回调再通过 `ref.read(...notifier)` 触发对应 Notifier 的方法更新状态。
// - 【对比学习】
//   * `ref.listen(...)` 对应 `flutter_bloc` 的 `BlocListener` / `BlocConsumer.listener`；
//   * `ref.watch(...)` 对应 `BlocBuilder`；
//   * `ref.watch(twinChatProvider.select((s) => s.isThinking))` 对应 `BlocSelector`；
//   * `ref.read(...notifier)` 对应 `context.read<...>()`，只在回调里触发动作而不订阅重建。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../domain/usecases/load_resume_overview_use_case.dart';
import '../features/resume/provider/resume_providers.dart';
import '../features/twin/provider/twin_chat_provider.dart';
import '../features/visitor/provider/visitor_provider.dart';

// 【分区】一、主画布常驻外壳页面

/// 纯 Riverpod 应用的主外壳页面，继承 `ConsumerWidget` 以扁平写法订阅全部模块状态并连接共享视图。
class PortfolioShellPage extends ConsumerWidget {
  /// 创建主外壳页面，接收当前激活的项目详情 `slug`、右侧详情子页面以及可选的 3D 舞台渲染策略。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前浏览器处于 `/projects/:slug` 路径时的项目路由标识；位于首页 `/` 时为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 传入的右侧项目详情子路由组件；非空时会在右侧面板原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染器，方便测试替换或日后接入其他 3D 渲染方案。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】@override（Dart 内置注解）：覆写 `ConsumerWidget.build`，使用 `WidgetRef ref` 订阅状态并装配共享外壳组件。
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 一次性提示监听 1：当 `resumeSnapshotProvider` 首次切入离线演示模式时打印日志并弹出底部提示条。
    // 【依赖来源】订阅 `resume_providers.dart` 中的 `resumeSnapshotProvider`（由 `ResumeSnapshotNotifier` 驱动）。
    ref.listen<AsyncValue<ResumeOverviewResult>>(resumeSnapshotProvider, (
      previous,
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
          // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：告诉访客当前已自动切换为本地离线演示数据。
          messenger.showSnackBar(
            SnackBar(
              // 【Widget】Text（Flutter 官方文本组件）：展示来自 `ResumeRepository` 的离线切换说明。
              content: Text(currentResult.notice!),
              behavior: SnackBarBehavior.floating,
            ),
          );
        }
      }
    });

    // 一次性提示监听 2：当 `visitorProvider` 产生新的提交结果或校验失败文案时弹出提示条，随后立即清空。
    // 【依赖来源】订阅 `visitor_provider.dart` 中的 `visitorProvider`（由 `VisitorNotifier` 驱动）。
    ref.listen<VisitorState>(visitorProvider, (previous, next) {
      final message = next.feedbackMessage;
      if (message == null || message == previous?.feedbackMessage) return;
      final messenger = ScaffoldMessenger.maybeOf(context);
      if (messenger != null) {
        // 【Widget】SnackBar（Flutter 官方底部悬浮提示条）：向访客展示表单校验提醒、成功保存或离线收录提示。
        messenger.showSnackBar(
          SnackBar(
            // 【Widget】Text（Flutter 官方文本组件）：显示 `SubmitVisitorInquiryOutcome.feedbackMessage`。
            content: Text(message),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
      // 弹窗安排完成后立刻清空 `feedbackMessage`，避免后续组件刷新时重复弹出同一条提示。
      ref.read(visitorProvider.notifier).clearFeedback();
    });

    // 订阅异步简历总览快照；在首屏数据尚未返回前先用本地演示数据垫底，防止页面闪白。
    // 【依赖来源】`resumeSnapshotProvider` 来自 `resume_providers.dart`，底层由 `loadResumeOverviewUseCaseProvider` 整理数据。
    final resumeAsync = ref.watch(resumeSnapshotProvider);
    final resumeResult = resumeAsync.value;
    final bundle = resumeResult?.bundle ?? DemoResumeData.bundle;
    final analytics = resumeResult?.analytics ?? DemoResumeData.analytics;

    // 订阅当前选中的技能分类、访客模块状态与数字分身对话状态。
    // 【依赖来源】分别来自 `selectedSkillCategoryProvider`、`visitorProvider` 与 `twinChatProvider`。
    final selectedCategory = ref.watch(selectedSkillCategoryProvider);
    final visitorState = ref.watch(visitorProvider);
    // 仅订阅 `isThinking` 这一个布尔值来控制左侧 3D 人物的思考光环，示范 Riverpod 的 `select` 精细订阅用法。
    final isTwinThinking = ref.watch(
      twinChatProvider.select((state) => state.isThinking),
    );
    final twinState = ref.watch(twinChatProvider);

    // 【Widget】PortfolioShellView（`fl_pkg_widget` 共享 3D 滚轮叙事外壳视图）：
    // Bloc、Cubit、Riverpod 三套前端应用共用这同一个界面组件，仅左下角徽章文字区分当前状态管理方案。
    return PortfolioShellView(
      bundle: bundle,
      analytics: analytics,
      isLoading: resumeAsync.isLoading,
      selectedCategory: selectedCategory,
      onCategorySelected: (category) =>
          ref.read(selectedSkillCategoryProvider.notifier).select(category),
      visitorMessages: visitorState.messages,
      projectStats: visitorState.projectStats,
      likedSlugs: visitorState.likedSlugs,
      isSubmittingVisitor: visitorState.isSubmitting,
      onSubmitVisitorMessage: (request) =>
          ref.read(visitorProvider.notifier).submitMessage(request),
      onLikeProject: (slug) =>
          ref.read(visitorProvider.notifier).likeProject(slug),
      twinMessages: twinState.messages,
      isTwinThinking: isTwinThinking,
      suggestedQuestions: twinState.suggestedQuestions,
      onAskTwin: (question) =>
          ref.read(twinChatProvider.notifier).askQuestion(question),
      onResetTwin: () =>
          ref.read(twinChatProvider.notifier).resetConversation(),
      activeProjectSlug: activeProjectSlug,
      detailOverlay: detailChild,
      onOpenProjectDetail: (project) => context.go('/projects/${project.slug}'),
      onCloseProjectDetail: () => context.go('/'),
      stageRenderer: stageRenderer,
      stateBadgeLabel: 'Riverpod',
    );
  }
}

// 【分区】二、右侧局域项目详情覆盖层页面

/// 右侧项目详情路由页面，示范通过带参 Family Provider `projectBySlugProvider(slug)` 按路径参数查找项目。
///
/// 【作用与原理】浏览器进入 `/projects/:slug` 时，本组件只订阅对应 `slug` 的项目资料与访客点赞状态；
/// 如果用户手工输入了不存在的 `slug`，则回退到演示项目列表的首项，防止详情面板空白或报错。
class ProjectDetailRouteOverlay extends ConsumerWidget {
  /// 创建右侧项目详情页面，接收路由路径参数里的项目唯一标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一标识。
  final String slug;

  // 【注解】@override（Dart 内置注解）：覆写 `ConsumerWidget.build`，读取对应项目详情并交给共享视图展示。
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 【依赖来源】`projectBySlugProvider(slug)` 定义于 `resume_providers.dart`，内部订阅 `resumeSnapshotProvider`
    // 并按 `slug` 缓存查找结果；`visitorProvider` 来自 `visitor_provider.dart`，提供最新点赞统计与已赞集合。
    final matchedProject = ref.watch(projectBySlugProvider(slug));
    final project =
        matchedProject ??
        ScopedProjectDetailView.resolveProject(slug, DemoResumeData.projects);
    final visitorState = ref.watch(visitorProvider);

    // 【Widget】ScopedProjectDetailView（`fl_pkg_widget` 共享右侧项目详情组件）：
    // 纯展示渲染单个项目的架构展板、工程正文、点赞按钮以及一键跳转问 AI 分身按钮。
    return ScopedProjectDetailView(
      project: project,
      stats: visitorState.projectStats[project.slug],
      isLiked: visitorState.likedSlugs.contains(project.slug),
      onBack: () => context.go('/'),
      onLikeProject: () =>
          ref.read(visitorProvider.notifier).likeProject(project.slug),
      onAskTwinAboutProject: () {
        context.go('/');
        ref
            .read(twinChatProvider.notifier)
            .askQuestion('请详细介绍项目《${project.title}》的核心架构与工程亮点？');
      },
    );
  }
}
