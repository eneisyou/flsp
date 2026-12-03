// =============================================================================
// 【L1 文件定位】全视口四阶段 3D 滚轮叙事共享外壳视图（fl_pkg_widget/lib/src/views/portfolio_shell_view.dart）
// -----------------------------------------------------------------------------
// - 职责：将原 `PortfolioShellPage` 的全部五层 Z 轴 3D 滚轮叙事舞台、顶部常驻悬浮毛玻璃
//   胶囊导航栏、Stage 1 底部无卡片开场文案、Stage 2 右侧悬浮履历时间线、Stage 4 右侧 72%
//   （移动端底部 70%）黑·青·橙杂志滑动面板与局域项目详情覆盖层完整无损地抽离为**零状态管理
//   依赖、零路由库依赖**的纯展示壳层组件，供 Bloc、Cubit、Riverpod 三个独立前端应用 100% 共享！
// - 架构解耦价值：
//   1) 所有业务快照（`bundle`、`analytics`、`visitorMessages`、`projectStats`、`likedSlugs`、
//      `twinMessages` 等）与用户意图事件（`onCategorySelected`、`onLikeProject`、`onSubmitVisitorMessage`、
//      `onAskTwin`、`onResetTwin`、`onOpenProjectDetail`、`onCloseProjectDetail` 等）均通过纯参数注入；
//   2) 既支持由外部 `go_router` `ShellRoute` 直接注入自定义 `detailOverlay`，也支持在仅传入
//      `activeProjectSlug` 时自动渲染内置 `ScopedProjectDetailView`，灵活适配多路由与纯状态切换场景；
//   3) 新增可选的 `stateBadgeLabel`（例如 `'Bloc'` / `'Cubit'` / `'Riverpod'`）架构角标，以极简
//      磨砂微胶囊展示在左侧 3D 舞台左下角，方便面试官与评审者一眼识别当前运行的前端状态管理版本。
// - 上下游联动：
//   * 上游状态层：由各独立前端应用（Bloc / Cubit / Riverpod）负责订阅状态并传入本组件；
//   * 下游子视图：组装本包 `views/` 下的 `ProjectsSectionView`、`SkillsSectionView`、`VisitorSectionView`、
//     `TwinChatSectionView`、`ScopedProjectDetailView`，以及 `AvatarStage`、`NarrativeScrollController`、
//     `ResumeTimelineOverlay`、`FloatingCapsuleNavbar`。
// =============================================================================

import 'dart:math' as math;

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../components/resume_timeline_overlay.dart';
import '../navbar/floating_capsule_navbar.dart';
import '../stage/avatar_stage.dart';
import '../stage/narrative_scroll_controller.dart';
import '../theme/flsp_theme.dart';
import 'projects_section_view.dart';
import 'scoped_project_detail_view.dart';
import 'skills_section_view.dart';
import 'twin_chat_section_view.dart';
import 'visitor_section_view.dart';

/// 全视口四阶段 3D 滚轮叙事共享持久化外壳视图组件（零状态管理框架与路由库依赖）。
///
/// 内部仅维护纯粹的交互动效与视口状态（单轴物理阻尼滚轮控制器 `_scrollController`、鼠标归一化
/// 视差向量 `_pointerOffset`、嵌套滚轮悬停锁 `_innerScrollHovered` 以及移动端底部抽屉标签索引
/// `_mobilePanelTab`），确保无论外层采用何种状态管理架构，3D 滚轮正倒放与面板滑入动效始终丝滑如一。
class PortfolioShellView extends StatefulWidget {
  /// 构造四阶段 3D 滚轮叙事共享外壳视图，通过纯数据参数与语义化回调与外层状态管理层完全解耦。
  const PortfolioShellView({
    super.key,
    required this.bundle,
    this.analytics,
    this.isLoading = false,
    this.selectedCategory,
    required this.onCategorySelected,
    required this.visitorMessages,
    required this.projectStats,
    required this.likedSlugs,
    this.isSubmittingVisitor = false,
    required this.onSubmitVisitorMessage,
    required this.onLikeProject,
    required this.twinMessages,
    this.isTwinThinking = false,
    required this.suggestedQuestions,
    required this.onAskTwin,
    required this.onResetTwin,
    this.activeProjectSlug,
    this.detailOverlay,
    required this.onOpenProjectDetail,
    required this.onCloseProjectDetail,
    this.stageRenderer,
    this.stateBadgeLabel,
  });

  /// 首屏全量简历聚合包，驱动 Stage 1 名片、Stage 2 履历时间线、01 作品集与 02 技术栈专栏。
  final ResumeBundleDto bundle;

  /// 可选的简历技能与项目聚合分析报表，非空时透传给 `SkillsSectionView` 展示 MyBatis 分组指标。
  final ResumeAnalyticsDto? analytics;

  /// 标识主数据是否仍在首次加载中；为 `true` 时在视口最顶端展示一条不阻塞交互的细微加载流光线。
  final bool isLoading;

  /// 当前在「02 技术栈与架构」选中的技能分类过滤值；为 `null` 时表示展示全量技能。
  final String? selectedCategory;

  /// 用户点击技能分类筛选胶囊时触发的回调，交由外层状态层更新当前选中分类。
  final ValueChanged<String?> onCategorySelected;

  /// 当前公开展示的访客留言与面试邀约列表，透传给「03 访客留言与邀约」专栏渲染。
  final List<VisitorMessageDto> visitorMessages;

  /// 按项目 `slug` 建立索引的实时点赞数与浏览量映射表，供作品集列表与详情页共享展示。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 当前会话已点赞的项目 `slug` 集合，用于保持列表与详情页点赞高亮状态完全一致。
  final Set<String> likedSlugs;

  /// 标识访客留言表单是否正在异步提交中，用于置灰提交按钮并展示加载圈。
  final bool isSubmittingVisitor;

  /// 访客留言表单校验通过并点击发送时触发的回调，交由外层执行提交与提示反馈。
  final ValueChanged<SubmitVisitorMessageRequest> onSubmitVisitorMessage;

  /// 用户在作品集列表或项目详情页点击点赞时触发的回调，传入对应项目 `slug`。
  final ValueChanged<String> onLikeProject;

  /// 「04 AI 数字分身」当前多轮会话消息列表，使用 `da_pkg_common` 统一的 `TwinChatEntry` 值对象。
  final List<TwinChatEntry> twinMessages;

  /// 标识 AI 数字分身是否正在思考组织回答；同时驱动对话流加载气泡与左侧 3D 人物思考光环联动。
  final bool isTwinThinking;

  /// 渲染在 AI 对话流上方的推荐快捷提问引导词列表。
  final List<String> suggestedQuestions;

  /// 用户向 AI 数字分身发问（或从项目详情页一键追问）时触发的回调。
  final ValueChanged<String> onAskTwin;

  /// 用户点击 AI 专栏页眉重置按钮时触发的回调，用于清空会话历史并恢复欢迎语。
  final VoidCallback onResetTwin;

  /// 当前打开的局域项目详情唯一标识；为 `null` 且 `detailOverlay` 为空时展示四专栏杂志面板。
  final String? activeProjectSlug;

  /// 可选的外部路由详情覆盖层（例如由 `go_router` `ShellRoute` 注入的子路由页面）；若未提供但
  /// 传入了 `activeProjectSlug`，本组件会自动基于当前数据渲染内置的 `ScopedProjectDetailView`。
  final Widget? detailOverlay;

  /// 用户在「01 精选项目」点击预览横幅或项目行时触发的回调，由外层导航或更新激活详情标识。
  final ValueChanged<ProjectDto> onOpenProjectDetail;

  /// 用户从项目详情返回四专栏或点击顶栏章节离开详情时触发的回调，由外层关闭详情路由/状态。
  final VoidCallback onCloseProjectDetail;

  /// 可选的自定义 3D 舞台渲染策略实现（实现 `AvatarStageRenderer`），便于单测或热插拔真 3D 引擎。
  final AvatarStageRenderer? stageRenderer;

  /// 可选的前端状态管理路线角标文案（如 `'Bloc'`、`'Cubit'`、`'Riverpod'`），非空时在左下角渲染
  /// 精致磨砂架构徽章，方便面试官直观对比同一套 3D 界面背后的不同状态管理实现。
  final String? stateBadgeLabel;

  // 【注解】@override（Dart 核心内置注解）：由编译器严格校验准确覆写 `StatefulWidget.createState`，
  // 创建专门持有滚轮阻尼控制器与帧同步 Ticker 的私有状态对象 `_PortfolioShellViewState`。
  @override
  State<PortfolioShellView> createState() => _PortfolioShellViewState();
}

/// 持久化 3D 叙事外壳状态类：混入 `SingleTickerProviderStateMixin` 为 `NarrativeScrollController` 供帧。
class _PortfolioShellViewState extends State<PortfolioShellView>
    with SingleTickerProviderStateMixin {
  late final NarrativeScrollController _scrollController;
  Offset _pointerOffset = Offset.zero;
  bool _innerScrollHovered = false;
  int _mobilePanelTab = 0;

  /// 判断当前是否处于局域项目详情展开态（兼容外部注入 `detailOverlay` 或仅传 `activeProjectSlug`）。
  bool get _hasActiveDetail =>
      widget.detailOverlay != null || widget.activeProjectSlug != null;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.initState`，根据首屏是否直链进入项目详情
  // 决定初始叙事进度，挂载物理阻尼帧循环并同步外层滚轮锁。
  @override
  void initState() {
    super.initState();
    final initialProgress = _hasActiveDetail
        ? NarrativeChapter.projects.targetProgress
        : NarrativeScrollController.minProgress;
    _scrollController = NarrativeScrollController(
      initialProgress: initialProgress,
    );
    _scrollController.attach(this);
    _syncScrollLock();
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.didUpdateWidget`，当外部切换局域项目详情
  // 路由或详情标识时，自动把右侧杂志面板滑入到位并实时同步外层 3D 滚轮锁状态。
  @override
  void didUpdateWidget(covariant PortfolioShellView oldWidget) {
    super.didUpdateWidget(oldWidget);
    final oldHasDetail =
        oldWidget.detailOverlay != null || oldWidget.activeProjectSlug != null;
    if (_hasActiveDetail != oldHasDetail ||
        widget.activeProjectSlug != oldWidget.activeProjectSlug) {
      if (_hasActiveDetail && _scrollController.dockProgress < 0.98) {
        _scrollController.animateToChapter(NarrativeChapter.projects);
      }
      _syncScrollLock();
    }
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.dispose`，及时销毁滚轮控制器及其持有的
  // 动画 Ticker，防止页面卸载后后台帧回调继续运行引发资源泄漏。
  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  /// 同步外层 3D 叙事主轴滚轮锁：只要正处于项目详情页或鼠标正悬停在内部滚动列表上，就锁定外层滚轮。
  void _syncScrollLock() {
    _scrollController.lockScroll = _hasActiveDetail || _innerScrollHovered;
  }

  /// 响应「03 留言墙」与「04 AI 对话流」的鼠标悬停状态变化，动态启停外层滚轮锁避免滚轮争抢。
  void _handleInnerScrollHover(bool hovered) {
    if (_innerScrollHovered == hovered) return;
    _innerScrollHovered = hovered;
    _syncScrollLock();
  }

  /// 处理顶栏章节导航点击：若当前停留在项目详情页先通知外层退回主视图，再平滑滑行至目标章节。
  void _handleChapterSelected(NarrativeChapter chapter) {
    if (_hasActiveDetail) {
      widget.onCloseProjectDetail();
    }
    _innerScrollHovered = false;
    _scrollController.lockScroll = false;

    final mobileTab = switch (chapter) {
      NarrativeChapter.projects => 0,
      NarrativeChapter.skills => 1,
      NarrativeChapter.contact => 2,
      NarrativeChapter.twin => 3,
      _ => _mobilePanelTab,
    };
    if (mobileTab != _mobilePanelTab) {
      setState(() => _mobilePanelTab = mobileTab);
    }

    // 借助 Animated Scrub Jump 连续播完途经的全部 3D 环绕、停靠与横移过渡帧，而非生硬瞬移。
    _scrollController.animateToChapter(chapter);
  }

  /// 处理详情页「问问 AI 分身」一键追问：关闭详情覆盖层、飞往 04 AI 专栏并自动派发项目提问。
  void _handleAskTwinAboutProject(ProjectDto project) {
    _handleChapterSelected(NarrativeChapter.twin);
    widget.onAskTwin('请详细介绍项目《${project.title}》的核心架构与工程亮点？');
  }

  /// 处理顶栏 GitHub 图标点击：复制开源仓库地址到系统剪贴板并弹出非阻塞悬浮提示条。
  void _handleGithubTap(ProfileDto profile) {
    final url = profile.githubUrl ?? 'https://github.com/eneisyou/flsp';
    Clipboard.setData(ClipboardData(text: url));
    final messenger = ScaffoldMessenger.maybeOf(context);
    if (messenger == null) return;
    // 【Widget】SnackBar（Flutter 官方底部轻提示条组件）：以悬浮风格向用户确认仓库地址已成功复制。
    messenger.showSnackBar(
      SnackBar(
        // 【Widget】Text（Flutter 官方文本渲染组件）：展示已复制到剪贴板的完整仓库链接。
        content: Text('已复制 GitHub 仓库地址：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.build`，以 `ListenableBuilder` 驱动 60/120Hz
  // 五层 Z 轴 3D 叙事视口、Stage 1 开场、Stage 2 履历时间线、Stage 4 杂志滑动面板与顶栏胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 使用 `MediaQuery.sizeOf(context)` 仅订阅视口尺寸切片，避免软键盘或亮度变化引发整树重建。
    final size = MediaQuery.sizeOf(context);
    final isMobile = context.isMobileViewport;
    final renderer =
        widget.stageRenderer ??
        InteractiveStylizedAvatarStage(compactMobileDock: isMobile);
    final cameraPresets = widget.bundle.experiences
        .map((e) => e.cameraPreset)
        .toList(growable: false);

    // 【Widget】Scaffold（Flutter 官方 Material 页面脚手架组件）：提供曜石黑底板、`ScaffoldMessenger`
    // 轻提示宿主以及安全区基础环境；由于采用沉浸式悬浮胶囊顶栏，此处不配置传统 `appBar`。
    return Scaffold(
      backgroundColor: tokens.obsidian,
      // 【Widget】ListenableBuilder（Flutter 3.10+ 官方轻量局部监听组件）：直接订阅 `_scrollController`
      // 阻尼进度的逐帧更新，仅重绘内部视口层，完全不触发外层业务状态树的额外计算。
      body: ListenableBuilder(
        listenable: _scrollController,
        builder: (context, _) {
          final progress = _scrollController.masterProgress;
          final introOpacity = (1.0 - _scrollController.introFadeProgress)
              .clamp(0.0, 1.0);
          final orbitProgress = _scrollController.orbitProgress;
          final dockProgress = _scrollController.dockProgress;
          final panelProgress = _scrollController.panelProgress;

          // Stage 2 时间线在进度 0.22 后渐现，并在 Stage 3 停靠超过 55% 前平滑淡出以防与面板重叠。
          final timelineIn = ((progress - 0.22) / 0.16).clamp(0.0, 1.0);
          final timelineOut = (1.0 - (dockProgress / 0.55)).clamp(0.0, 1.0);
          final timelineVisibility = timelineIn * timelineOut;

          final stageState = AvatarStageState(
            orbitProgress: orbitProgress,
            dockProgress: dockProgress,
            cameraPreset: _scrollController.activeCameraPreset(cameraPresets),
            pointerOffset: _pointerOffset,
            isSpeaking: widget.isTwinThinking,
          );

          // 【Widget】ScrollytellingViewport（本包自定义全视口滚轮与指针捕获外壳组件）：统一拦截桌面端
          // 鼠标滚轮增量、移动端垂直拖拽手势以及归一化指针坐标，实现丝滑的双向滚轮正倒放叙事。
          return ScrollytellingViewport(
            lockScroll: _scrollController.lockScroll,
            onScrollDelta: _scrollController.handleScrollDelta,
            onPointerNormalized: (offset) {
              // 引入微小死区阈值过滤静止时的亚像素抖动，节省高刷新率屏幕的无谓重绘预算。
              if ((offset - _pointerOffset).distanceSquared > 0.0004) {
                setState(() => _pointerOffset = offset);
              }
            },
            // 【Widget】Stack（Flutter 官方 Z 轴层叠布局组件）：设置 `StackFit.expand` 令底层舞台铺满
            // 视口，并严格按视觉层级自底向上叠加 3D 舞台、Stage 1、Stage 2、Stage 4、角标与悬浮顶栏。
            child: Stack(
              fit: StackFit.expand,
              children: <Widget>[
                // 第 1 层（最底层）：永不卸载的双引擎解耦 3D 舞台，响应滚轮进度、鼠标视差与 AI 说话态。
                renderer.buildStage(context, stageState),

                // 第 2 层（Stage 1 开场文案）：底部居中无卡片大标题与简介，近乎完全淡出时移除省去绘制。
                if (introOpacity > 0.01)
                  // 【Widget】_Stage1IntroOverlay（本文件私有开场覆盖层组件）：呈现大号衬线标题、标语与下拉引导。
                  _Stage1IntroOverlay(
                    profile: widget.bundle.profile,
                    opacity: introOpacity,
                    onExploreTap: () => _scrollController.animateToChapter(
                      NarrativeChapter.resume,
                    ),
                  ),

                // 第 3 层（Stage 2 悬浮履历时间线）：
                // 【Widget】ResumeTimelineOverlay（本包自定义无卡片履历时间线组件）：随环绕进度逐条点亮
                // 成长里程碑并在停靠阶段前优雅淡出，绝不遮挡画面中央的 3D 人物主体。
                ResumeTimelineOverlay(
                  experiences: widget.bundle.experiences,
                  orbitProgress: orbitProgress,
                  visibility: timelineVisibility,
                ),

                // 第 4 层（Stage 4 杂志滑动面板）：停靠进度超过 0.01 后按需挂载，支持 4 专栏与详情原地切换。
                if (dockProgress > 0.01)
                  _buildSlidingPanel(
                    context: context,
                    viewportSize: size,
                    isMobile: isMobile,
                    dockProgress: dockProgress,
                    panelProgress: panelProgress,
                  ),

                // 可选状态管理路线标识徽章（常驻左下角 3D 舞台安全区域，纯装饰不拦截任何点击与滚轮）。
                if (widget.stateBadgeLabel != null &&
                    widget.stateBadgeLabel!.isNotEmpty)
                  // 【Widget】Positioned（Flutter 官方 Stack 绝对定位组件）：将架构路线角标固定在左下角。
                  Positioned(
                    left: isMobile ? 14 : 20,
                    bottom: isMobile ? 14 : 20,
                    // 【Widget】IgnorePointer（Flutter 官方命中透传组件）：确保标识徽章完全透传指针与滚轮事件。
                    child: IgnorePointer(
                      // 【Widget】_StateArchitectureBadge（本文件私有架构标识角标组件）：直观呈现当前运行的状态管理方案。
                      child: _StateArchitectureBadge(
                        label: widget.stateBadgeLabel!,
                      ),
                    ),
                  ),

                // 第 5 层（最顶层常驻悬浮导航）：
                // 【Widget】Positioned（Flutter 官方 Stack 绝对定位组件）：将悬浮胶囊导航栏锚定在视口最顶端。
                Positioned(
                  top: 0,
                  left: 0,
                  right: 0,
                  // 【Widget】FloatingCapsuleNavbar（本包自定义悬浮毛玻璃胶囊导航栏组件）：高亮当前章节，
                  // 点击任意入口触发 Animated Scrub Jump 完整播放中间 3D 帧。
                  child: FloatingCapsuleNavbar(
                    activeChapter: _hasActiveDetail
                        ? NarrativeChapter.projects
                        : _scrollController.activeChapter,
                    brandName: widget.bundle.profile.fullName.toLowerCase(),
                    onChapterSelected: _handleChapterSelected,
                    onGithubTap: () => _handleGithubTap(widget.bundle.profile),
                  ),
                ),

                // 顶部极细非阻塞首屏加载流光线：仅在外部主数据仍在首屏拉取时闪现，绝不制造全屏白屏遮罩。
                if (widget.isLoading)
                  // 【Widget】Positioned（Flutter 官方 Stack 绝对定位组件）：紧贴视口最顶边铺设 2 像素高度进度条。
                  Positioned(
                    top: 0,
                    left: 0,
                    right: 0,
                    // 【Widget】LinearProgressIndicator（Flutter 官方 Material 线性进度条组件）：以低干扰青色
                    // 细线提示后端数据正在异步同步，同时页面已无缝展示演示骨架。
                    child: LinearProgressIndicator(
                      minHeight: 2,
                      color: tokens.accentCyan,
                      backgroundColor: Colors.transparent,
                    ),
                  ),
              ],
            ),
          );
        },
      ),
    );
  }

  /// 构建 Stage 4 滑动杂志面板：使用 `AnimatedSwitcher` 平滑切换四专栏与详情覆盖层，并用 GPU 平移滑入。
  Widget _buildSlidingPanel({
    required BuildContext context,
    required Size viewportSize,
    required bool isMobile,
    required double dockProgress,
    required double panelProgress,
  }) {
    final tokens = context.flspTokens;
    final slideCurve = Curves.easeOutCubic.transform(dockProgress);
    final resolvedDetail = _resolveDetailWidget();

    // 【Widget】AnimatedSwitcher（Flutter 官方子组件交叉淡变切换容器）：通过对比新旧子树携带的
    // `ValueKey`，在 280 毫秒内丝滑完成「四专栏杂志画廊」与「单项目深度详情」之间的原地淡入淡出。
    final panelContent = AnimatedSwitcher(
      duration: const Duration(milliseconds: 280),
      switchInCurve: Curves.easeOutCubic,
      switchOutCurve: Curves.easeInCubic,
      child: resolvedDetail != null
          // 【Widget】KeyedSubtree（Flutter 官方无额外布局开销的 Key 包装器）：给详情覆盖层配上一个稳定的
          // 唯一键，确保在不同项目详情之间或详情与列表之间切换时准确触发淡变动画。
          ? KeyedSubtree(
              key: ValueKey<String>(
                'detail-${widget.activeProjectSlug ?? 'overlay'}',
              ),
              child: resolvedDetail,
            )
          // 【Widget】KeyedSubtree（Flutter 官方无额外布局开销的 Key 包装器）：为四专栏主内容赋予固定键，
          // 保证关闭项目详情退回列表时触发干净利落的交叉淡入效果。
          : KeyedSubtree(
              key: const ValueKey<String>('editorial-columns'),
              child: isMobile
                  ? _buildMobileTabbedColumns()
                  : _buildDesktopHorizontalColumns(
                      panelProgress: panelProgress,
                    ),
            ),
    );

    if (isMobile) {
      final sheetHeight = viewportSize.height * 0.70;
      final translateY = (1.0 - slideCurve) * sheetHeight;

      // 【Widget】Positioned（Flutter 官方 Stack 绝对定位组件）：移动端把杂志面板锚定于屏幕底部 70%
      // 高度区域，上方保留 30% 视口持续展示停靠状态的 3D 形象舞台。
      return Positioned(
        left: 0,
        right: 0,
        bottom: 0,
        height: sheetHeight,
        // 【Widget】Transform.translate（Flutter 官方 GPU 合成层平移组件）：在绘制阶段直接施加位移矩阵，
        // 避免每帧修改布局定位参数触发昂贵重排，保证高刷新率抽屉滑入极其顺滑。
        child: Transform.translate(
          offset: Offset(0, translateY),
          // 【Widget】_EditorialPanelBackdrop（本文件私有杂志面板背景外壳组件）：铺设深海渐变底与青橙光晕。
          child: _EditorialPanelBackdrop(
            borderTop: true,
            tokens: tokens,
            child: panelContent,
          ),
        ),
      );
    }

    // 桌面端：左侧 28% 持久化 3D 视口保持常驻，右侧 72% 黑·青·橙杂志面板自右边缘平滑推入。
    final panelWidth = viewportSize.width * 0.72;
    final translateX = (1.0 - slideCurve) * panelWidth;

    // 【Widget】Positioned（Flutter 官方 Stack 绝对定位组件）：桌面端将杂志面板钉在右侧并占据 72% 宽度。
    return Positioned(
      top: 0,
      bottom: 0,
      right: 0,
      width: panelWidth,
      // 【Widget】Transform.translate（Flutter 官方 GPU 合成层平移组件）：零布局重排驱动桌面端右侧横推入场。
      child: Transform.translate(
        offset: Offset(translateX, 0),
        // 【Widget】_EditorialPanelBackdrop（本文件私有杂志面板背景外壳组件）：采用左侧青色发光边界与双角光晕。
        child: _EditorialPanelBackdrop(
          borderTop: false,
          tokens: tokens,
          child: panelContent,
        ),
      ),
    );
  }

  /// 解析右侧详情覆盖层：优先使用外层路由传入的 `detailOverlay`，否则根据 `activeProjectSlug` 自动渲染内置详情页。
  Widget? _resolveDetailWidget() {
    if (widget.detailOverlay != null) return widget.detailOverlay;
    final slug = widget.activeProjectSlug;
    if (slug == null) return null;

    final project = ScopedProjectDetailView.resolveProject(
      slug,
      widget.bundle.projects,
    );
    // 【Widget】ScopedProjectDetailView（本包共享局域项目详情视图组件）：当外部仅通过状态字段驱动
    // `activeProjectSlug` 时自动挂载完整项目详情页，并与点赞、返回及一键追问回调无缝接通。
    return ScopedProjectDetailView(
      project: project,
      stats: widget.projectStats[project.slug],
      isLiked: widget.likedSlugs.contains(project.slug),
      onBack: widget.onCloseProjectDetail,
      onLikeProject: () => widget.onLikeProject(project.slug),
      onAskTwinAboutProject: () => _handleAskTwinAboutProject(project),
    );
  }

  /// 构建桌面端水平四专栏长卷：将纵向滚轮进度 `panelProgress` 线性映射为横向无重排视差平移。
  Widget _buildDesktopHorizontalColumns({required double panelProgress}) {
    // 【Widget】LayoutBuilder（Flutter 官方父级约束感知构建器）：读取右侧 72% 面板的实际像素宽度而非
    // 全局屏幕宽度，据此动态推算单栏宽与四栏总长，确保缩放浏览器窗口时横向滚动边界始终精准。
    return LayoutBuilder(
      builder: (context, constraints) {
        final panelWidth = constraints.maxWidth;
        final columnWidth = panelWidth < 520
            ? panelWidth
            : (panelWidth * 0.78).clamp(460.0, 680.0);
        final totalWidth = columnWidth * 4;
        final maxOffset = math.max(0.0, totalWidth - panelWidth);
        final scrollOffset = panelProgress.clamp(0.0, 1.0) * maxOffset;

        // 【Widget】ClipRect（Flutter 官方矩形裁剪组件）：严格裁切超出右侧 72% 面板边界的横卷内容，
        // 防止向左滑出的专栏穿透遮挡左侧 28% 常驻 3D 人物舞台。
        return ClipRect(
          // 【Widget】OverflowBox（Flutter 官方约束放宽容器）：允许内部四栏 `Row` 获得大于可视面板宽度
          // 的总宽 `totalWidth`，避免引入嵌套水平滚动视图与外层叙事滚轮争抢手势。
          child: OverflowBox(
            alignment: Alignment.centerLeft,
            minWidth: totalWidth,
            maxWidth: totalWidth,
            minHeight: constraints.maxHeight,
            maxHeight: constraints.maxHeight,
            // 【Widget】Transform.translate（Flutter 官方 GPU 合成层平移组件）：按 `-scrollOffset` 平滑
            // 横向推动四专栏长卷，实现标志性的“纵向滚轮驱动横向翻阅”电影画廊交互体验。
            child: Transform.translate(
              offset: Offset(-scrollOffset, 0),
              // 【Widget】Row（Flutter 官方水平线性布局组件）：设置交叉轴拉伸，令四栏等高撑满面板纵轴。
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: <Widget>[
                  // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：锁定第 1 栏精确宽度 `columnWidth`。
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】ProjectsSectionView（本包共享「01 精选项目」专栏视图组件）：展示项目预览与列表。
                    child: ProjectsSectionView(
                      projects: widget.bundle.projects,
                      projectStats: widget.projectStats,
                      likedSlugs: widget.likedSlugs,
                      onProjectSelected: widget.onOpenProjectDetail,
                      onLikeProject: widget.onLikeProject,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：锁定第 2 栏精确宽度 `columnWidth`。
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】SkillsSectionView（本包共享「02 技术栈与架构」专栏视图组件）：展示技能矩阵与统计。
                    child: SkillsSectionView(
                      skills: widget.bundle.skills,
                      analytics: widget.analytics,
                      selectedCategory: widget.selectedCategory,
                      onCategorySelected: widget.onCategorySelected,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：锁定第 3 栏精确宽度 `columnWidth`。
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】VisitorSectionView（本包共享「03 访客留言与邀约」专栏视图组件）：展示表单与留言墙。
                    child: VisitorSectionView(
                      messages: widget.visitorMessages,
                      isSubmitting: widget.isSubmittingVisitor,
                      onSubmitMessage: widget.onSubmitVisitorMessage,
                      onToggleScrollLock: _handleInnerScrollHover,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：锁定第 4 栏精确宽度 `columnWidth`。
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】TwinChatSectionView（本包共享「04 AI 数字分身」专栏视图组件）：展示实时问答流。
                    child: TwinChatSectionView(
                      messages: widget.twinMessages,
                      isThinking: widget.isTwinThinking,
                      suggestedQuestions: widget.suggestedQuestions,
                      onSendQuestion: widget.onAskTwin,
                      onResetConversation: widget.onResetTwin,
                      onToggleScrollLock: _handleInnerScrollHover,
                    ),
                  ),
                ],
              ),
            ),
          ),
        );
      },
    );
  }

  /// 构建移动端底部抽屉的四标签页切换布局：以顶部分段胶囊替代桌面横卷，显著提升小屏触控操作体验。
  Widget _buildMobileTabbedColumns() {
    final tokens = context.flspTokens;
    const labels = <String>['01 项目', '02 技能', '03 邀约', '04 分身'];

    // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方放置固定高度分段胶囊栏，下方弹性承托当前专栏。
    return Column(
      children: <Widget>[
        // 【Widget】Padding（Flutter 官方留白容器组件）：为移动端顶部分段胶囊栏提供四周舒适呼吸边距。
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
          // 【Widget】Row（Flutter 官方水平线性布局组件）：将四个分段标签胶囊在同一行内均匀等分排布。
          child: Row(
            children: <Widget>[
              for (var i = 0; i < labels.length; i++)
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为四枚胶囊等权分配宽度，防止窄屏溢出。
                Expanded(
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击立即切换当前激活的移动端标签索引。
                  child: GestureDetector(
                    onTap: () => setState(() => _mobilePanelTab = i),
                    // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器组件）：200 毫秒内平滑过渡选中
                    // 胶囊的青橙高亮渐变与未选中胶囊的暗色玻璃底板。
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 200),
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      padding: const EdgeInsets.symmetric(vertical: 7),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: _mobilePanelTab == i
                            ? tokens.topBarCtaGradient
                            : null,
                        color: _mobilePanelTab == i
                            ? null
                            : tokens.panelCardSurface,
                      ),
                      // 【Widget】Text（Flutter 官方文本渲染组件）：居中绘制分段标签文字，选中态切为深黑粗体。
                      child: Text(
                        labels[i],
                        textAlign: TextAlign.center,
                        style: tokens.monoStyle(
                          fontSize: 11,
                          color: _mobilePanelTab == i
                              ? const Color(0xFF091114)
                              : tokens.textSecondary,
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ),
        // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除顶部分段胶囊行之后剩余的全部抽屉高度直接交给
        // 当前激活的单一专栏视图使用，让里面的列表拿到有界高度并顺畅上下滚动。
        Expanded(
          child: switch (_mobilePanelTab) {
            0 => ProjectsSectionView(
              projects: widget.bundle.projects,
              projectStats: widget.projectStats,
              likedSlugs: widget.likedSlugs,
              onProjectSelected: widget.onOpenProjectDetail,
              onLikeProject: widget.onLikeProject,
              showRightDivider: false,
            ),
            1 => SkillsSectionView(
              skills: widget.bundle.skills,
              analytics: widget.analytics,
              selectedCategory: widget.selectedCategory,
              onCategorySelected: widget.onCategorySelected,
              showRightDivider: false,
            ),
            2 => VisitorSectionView(
              messages: widget.visitorMessages,
              isSubmitting: widget.isSubmittingVisitor,
              onSubmitMessage: widget.onSubmitVisitorMessage,
              onToggleScrollLock: _handleInnerScrollHover,
              showRightDivider: false,
            ),
            _ => TwinChatSectionView(
              messages: widget.twinMessages,
              isThinking: widget.isTwinThinking,
              suggestedQuestions: widget.suggestedQuestions,
              onSendQuestion: widget.onAskTwin,
              onResetConversation: widget.onResetTwin,
              onToggleScrollLock: _handleInnerScrollHover,
              showRightDivider: false,
            ),
          },
        ),
      ],
    );
  }
}

/// Stage 1 底部无卡片电影风开场文案层组件：随滚轮前段进度平滑淡出并在近乎透明时自动透传交互。
class _Stage1IntroOverlay extends StatelessWidget {
  const _Stage1IntroOverlay({
    required this.profile,
    required this.opacity,
    required this.onExploreTap,
  });

  final ProfileDto profile;
  final double opacity;
  final VoidCallback onExploreTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建受滚轮进度驱动的
  // 底部居中大号衬线开场标题、科技青职业标语、两行个人简介与向下探索引导入口。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】IgnorePointer（Flutter 官方命中测试拦截开关组件）：当透明度低于 0.2 时令本层不再拦截
    // 指针事件，防止几乎看不见的淡出残影阻挡用户操作下层元素。
    return IgnorePointer(
      ignoring: opacity < 0.2,
      // 【Widget】Opacity（Flutter 官方实时透明度组件）：直接应用外部逐帧驱动的连续透明度值，避免与
      // 隐式 `AnimatedOpacity` 产生双层插值叠加导致画面拖影。
      child: Opacity(
        opacity: opacity,
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：将开场文案精准锚定在全视口底部水平居中位置。
        child: Align(
          alignment: Alignment.bottomCenter,
          // 【Widget】Padding（Flutter 官方留白容器组件）：按移动与桌面视口区分设置底部呼吸边距与左右留白。
          child: Padding(
            padding: EdgeInsets.fromLTRB(
              24,
              0,
              24,
              isMobile ? 34 : 52,
            ),
            // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束组件）：将开场简介区域最宽封顶为 680px，
            // 防止超宽屏幕下文字拉得过长破坏电影首屏构图平衡。
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 680),
              // 【Widget】Column（Flutter 官方垂直线性布局组件）：设置 `MainAxisSize.min` 仅紧凑包裹开场文案高度。
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Text（Flutter 官方文本渲染组件）：大号斜体衬线体呈现品牌首屏标题 `About <Name>`。
                  Text(
                    'About ${profile.fullName}',
                    textAlign: TextAlign.center,
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 40 : 58,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：大标题与职业定位副标题间的 12 像素间隔。
                  const SizedBox(height: 12),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：科技青等宽体展示全栈技术定位标语。
                  Text(
                    profile.headline,
                    textAlign: TextAlign.center,
                    style: tokens.monoStyle(
                      fontSize: isMobile ? 11.5 : 13,
                      color: tokens.accentCyan,
                      letterSpacing: 0.9,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：副标题与简介正文之间的 8 像素间距。
                  const SizedBox(height: 8),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：限制最多两行省略展示的简短个人介绍。
                  Text(
                    profile.bio,
                    textAlign: TextAlign.center,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(
                      color: tokens.textPrimary.withValues(alpha: 0.88),
                      fontSize: isMobile ? 13.5 : 15,
                      height: 1.6,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：简介与底部滚轮引导之间的 18 像素留白。
                  const SizedBox(height: 18),
                  // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：桌面与 Web 端悬停引导语切换手型光标。
                  MouseRegion(
                    cursor: SystemMouseCursors.click,
                    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击引导入口平滑推进至 Stage 2 履历。
                    child: GestureDetector(
                      onTap: onExploreTap,
                      // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑横向排布引导文字与暖橙向下双箭头。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Text（Flutter 官方文本渲染组件）：提示用户向下滚动开启 3D 叙事旅程。
                          Text(
                            '向下滚动开启 3D 叙事旅程',
                            style: tokens.monoStyle(
                              fontSize: 11.5,
                              color: tokens.textSecondary,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：提示语与双箭头图标间的 6 像素间距。
                          const SizedBox(width: 6),
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：暖日落橙向下双箭头强化滚轮交互暗示。
                          Icon(
                            Icons.keyboard_double_arrow_down_rounded,
                            size: 16,
                            color: tokens.accentOrange,
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

/// 左下角可选前端状态管理路线架构标识徽章：以低干扰磨砂微胶囊展示当前运行的架构版本名。
class _StateArchitectureBadge extends StatelessWidget {
  const _StateArchitectureBadge({required this.label});

  final String label;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建带青橙发光圆点的架构微胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】Container（Flutter 官方装饰盒组件）：半透明曜石黑圆角胶囊与青色细描边，确保在暗色 3D
    // 舞台上清晰可读同时绝不喧宾夺主。
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 6),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(999),
        color: tokens.obsidian.withValues(alpha: 0.72),
        border: Border.all(
          color: tokens.accentCyan.withValues(alpha: 0.34),
        ),
      ),
      // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑并排发光状态指示圆点与等宽架构标签文案。
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          // 【Widget】Container（Flutter 官方装饰盒组件）：6x6 像素青橙渐变圆形发光指示点。
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              gradient: tokens.topBarCtaGradient,
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：圆点与标签文字之间的 7 像素水平间距。
          const SizedBox(width: 7),
          // 【Widget】Text（Flutter 官方文本渲染组件）：使用等宽体展示 `STATE · <label>` 架构路线标识。
          Text(
            'STATE · $label',
            style: tokens.monoStyle(
              fontSize: 10.5,
              color: tokens.textPrimary,
              fontWeight: FontWeight.w600,
              letterSpacing: 0.8,
            ),
          ),
        ],
      ),
    );
  }
}

/// Stage 4 杂志滑动面板专属背景外壳组件：统一铺设深海黑青渐变底面、青色边界光带与双角氛围光晕。
class _EditorialPanelBackdrop extends StatelessWidget {
  const _EditorialPanelBackdrop({
    required this.borderTop,
    required this.tokens,
    required this.child,
  });

  final bool borderTop;
  final FlspThemeTokens tokens;
  final Widget child;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，组装面板渐变外壳、单边
  // 发光分隔线以及两层不拦截交互的青橙径向氛围光晕。
  @override
  Widget build(BuildContext context) {
    // 【Widget】Container（Flutter 官方装饰盒组件）：聚合渐变底色、移动端顶部圆角、单侧青色发光边界与深色投影。
    return Container(
      decoration: BoxDecoration(
        gradient: tokens.panelSurface,
        borderRadius: borderTop
            ? const BorderRadius.vertical(top: Radius.circular(24))
            : null,
        border: borderTop
            ? Border(
                top: BorderSide(
                  color: tokens.accentCyan.withValues(alpha: 0.35),
                ),
              )
            : Border(
                left: BorderSide(
                  color: tokens.accentCyan.withValues(alpha: 0.24),
                ),
              ),
        boxShadow: <BoxShadow>[
          BoxShadow(
            color: tokens.obsidian.withValues(alpha: 0.52),
            blurRadius: 36,
            offset: borderTop ? const Offset(0, -10) : const Offset(-12, 0),
          ),
        ],
      ),
      // 【Widget】Stack（Flutter 官方 Z 轴层叠布局组件）：铺满面板区域，在真实业务内容背后叠加两层氛围光斑。
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          // 【Widget】IgnorePointer（Flutter 官方命中透传组件）：确保装饰性右下暖橙径向光晕不拦截任何交互。
          IgnorePointer(
            // 【Widget】DecoratedBox（Flutter 官方纯绘制装饰盒组件）：仅绘制右下角径向暖橙氛围渐变，
            // 相比 `Container` 省去多余的尺寸与内边距节点开销。
            child: DecoratedBox(
              decoration: BoxDecoration(
                gradient: RadialGradient(
                  center: const Alignment(0.88, 0.86),
                  radius: 0.95,
                  colors: <Color>[
                    tokens.accentOrange.withValues(alpha: 0.14),
                    Colors.transparent,
                  ],
                ),
              ),
            ),
          ),
          // 【Widget】IgnorePointer（Flutter 官方命中透传组件）：确保装饰性左上冷青径向光晕完全透传手势。
          IgnorePointer(
            // 【Widget】DecoratedBox（Flutter 官方纯绘制装饰盒组件）：在面板左上方铺设低饱和冷青氛围光晕，
            // 与左侧 28% 常驻 3D 舞台的电影光影自然衔接。
            child: DecoratedBox(
              decoration: BoxDecoration(
                gradient: RadialGradient(
                  center: const Alignment(-0.75, -0.65),
                  radius: 0.90,
                  colors: <Color>[
                    tokens.accentCyan.withValues(alpha: 0.10),
                    Colors.transparent,
                  ],
                ),
              ),
            ),
          ),
          // 最上层承载真实的四专栏杂志画廊或局域项目深度详情内容。
          child,
        ],
      ),
    );
  }
}
