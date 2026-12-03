// =============================================================================
// 【L1 文件定位】纯 Riverpod 极薄页面胶水层（fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 职责：继承 `ConsumerWidget`，用极度扁平、无多层 Widget 嵌套金字塔的现代 Riverpod 写法，
//   把全部状态订阅、一次性副作用监听与单字段切片监听集中连接至 `fl_pkg_widget` 共享视图
//   `PortfolioShellView`，与 Bloc/Cubit 版本形成最直观的代码可读性对照。
// - 四大 Riverpod 消费原语与 Bloc 对照：
//   1) `ref.listen(resumeSnapshotProvider, ...)` & `ref.listen(visitorProvider, ...)`：
//      对标 `BlocListener` / `BlocConsumer.listener`，只负责离线提示与留言提交 `SnackBar`；
//   2) `ref.watch(resumeSnapshotProvider)` / `ref.watch(visitorProvider)`：
//      对标 `BlocBuilder`，自动建立响应式订阅，数据变更时精准触发当前组件重绘；
//   3) `ref.watch(twinChatProvider.select((s) => s.isThinking))`：
//      对标 `BlocSelector`，用一行表达式仅抽取 `isThinking` 单个布尔值驱动 3D 思考光环；
//   4) `ref.read(...notifier)`：
//      对标 `context.read<...>()`, 在按钮与表单回调中触发业务动作而不建立额外重建订阅。
// - 上下游联动：
//   * 上游挂载方：`lib/router/app_router.dart` 中的 `ShellRoute.builder`；
//   * 下游展示层：`fl_pkg_widget` 中的 `PortfolioShellView` 与 `ScopedProjectDetailView`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/provider/resume_providers.dart';
import '../features/twin/provider/twin_chat_provider.dart';
import '../features/visitor/provider/visitor_provider.dart';

/// 纯 Riverpod 对照应用的持久化外壳胶水页面，直接以 `ConsumerWidget` 扁平消费全部状态 Provider。
class PortfolioShellPage extends ConsumerWidget {
  /// 构造外壳胶水页面，接收当前激活的项目详情路由标识与可选子路由覆盖层。
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前浏览器路径处于 `/projects/:slug` 时的项目唯一标识，主画布 `/` 下为 `null`。
  final String? activeProjectSlug;

  /// 由 `ShellRoute` 注入的右侧项目详情子路由组件，非空时在右侧面板内原地替换四专栏视图。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染策略，便于测试或扩展真实 3D 渲染引擎。
  final AvatarStageRenderer? stageRenderer;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `ConsumerWidget.build`，借助 `WidgetRef ref`
  // 以零嵌套扁平写法完成副作用监听、状态订阅与共享外壳视图装配。
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 副作用监听 1（对标 `BlocListener`）：捕获首屏简历快照首次切入离线演示模式时输出日志并提示。
    ref.listen<AsyncValue<ResumeLoadResult>>(resumeSnapshotProvider, (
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
          // 【Widget】SnackBar（Flutter 官方底部悬浮轻提示条组件）：告知访客当前已平滑切入离线演示模式。
          messenger.showSnackBar(
            SnackBar(
              // 【Widget】Text（Flutter 官方文本渲染组件）：展示由简历仓储提供的降级提示文案。
              content: Text(currentResult.notice!),
              behavior: SnackBarBehavior.floating,
            ),
          );
        }
      }
    });

    // 副作用监听 2（对标 `BlocConsumer.listener`）：访客留言提交产生新回执时弹出悬浮提示条并立即清零。
    ref.listen<VisitorState>(visitorProvider, (previous, next) {
      final message = next.feedbackMessage;
      if (message == null || message == previous?.feedbackMessage) return;
      final messenger = ScaffoldMessenger.maybeOf(context);
      if (messenger != null) {
        // 【Widget】SnackBar（Flutter 官方底部悬浮轻提示条组件）：向访客反馈留言提交已入库或演示收录。
        messenger.showSnackBar(
          SnackBar(
            // 【Widget】Text（Flutter 官方文本渲染组件）：展示访客仓储返回的统一中文回执文案。
            content: Text(message),
            behavior: SnackBarBehavior.floating,
          ),
        );
      }
      ref.read(visitorProvider.notifier).clearFeedback();
    });

    // 订阅异步简历快照（`AsyncValue` 自动承载 loading / data / error 三态，加载期以本地演示数据铺底防白屏）。
    final resumeAsync = ref.watch(resumeSnapshotProvider);
    final resumeResult = resumeAsync.value;
    final bundle = resumeResult?.bundle ?? DemoResumeData.bundle;
    final analytics = resumeResult?.analytics ?? DemoResumeData.analytics;

    // 订阅当前选中的技能分类过滤值、访客互动状态与数字分身对话状态。
    final selectedCategory = ref.watch(selectedSkillCategoryProvider);
    final visitorState = ref.watch(visitorProvider);
    // 精准单字段切片订阅（对标 `BlocSelector`）：仅抽取 `isThinking` 驱动左侧 3D 人物思考光环。
    final isTwinThinking = ref.watch(
      twinChatProvider.select((state) => state.isThinking),
    );
    final twinState = ref.watch(twinChatProvider);

    // 【Widget】PortfolioShellView（fl_pkg_widget 共享 3D 叙事外壳组件）：
    // 与 Bloc、Cubit 两个对照应用 100% 复用同一套界面，仅左下角徽章标识为 `STATE · Riverpod`。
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

/// 局域项目详情路由覆盖层胶水组件：示范使用 Riverpod Family 带参 Provider 按 `slug` 精准检索项目。
///
/// 当浏览器进入 `/projects/:slug` 时，本组件直接订阅 `projectBySlugProvider(slug)` 与 `visitorProvider`，
/// 若地址栏输入了不存在的 `slug`，则平滑兜底至演示项目列表首项避免详情页报错空白。
class ProjectDetailRouteOverlay extends ConsumerWidget {
  /// 构造项目详情路由胶水组件，接收地址栏解析出的项目唯一业务标识 `slug`。
  const ProjectDetailRouteOverlay({super.key, required this.slug});

  /// 从 `/projects/:slug` 路径参数解析出的项目唯一标识。
  final String slug;

  // 【注解】`@override`（Dart 核心内置注解）：准确覆写 `ConsumerWidget.build`，使用 Family Provider
  // 获取项目详情并交由共享组件 `ScopedProjectDetailView` 完成纯展示渲染。
  @override
  Widget build(BuildContext context, WidgetRef ref) {
    // 直接消费带参 Family Provider `projectBySlugProvider(slug)`，按路径标识精准定位单个项目。
    final matchedProject = ref.watch(projectBySlugProvider(slug));
    final project =
        matchedProject ??
        ScopedProjectDetailView.resolveProject(slug, DemoResumeData.projects);
    final visitorState = ref.watch(visitorProvider);

    // 【Widget】ScopedProjectDetailView（fl_pkg_widget 共享局域项目详情视图组件）：
    // 纯展示渲染单个项目的架构高亮展板、工程决策正文及点赞和 AI 追问按钮。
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
