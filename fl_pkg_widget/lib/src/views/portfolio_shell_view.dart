// =============================================================================
// 【文件定位】全视口四阶段 3D 滚轮叙事共享主视图（fl_pkg_widget/lib/src/views/portfolio_shell_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 顶层共享总外壳视图（views/）。
// - 【作用与原理】
//   本组件把 5 层前后叠加的 3D 滚轮叙事舞台与全站交互区封装成一个零状态管理、零路由库依赖的纯展示总外壳：
//   - 第 1 层（最底层）：始终常驻不卸载的 3D 舞台（`AvatarStageRenderer`）；
//   - 第 2 层：Stage 1 底部无卡片开场文案叠层（`_Stage1IntroOverlay`）；
//   - 第 3 层：Stage 2 无卡片悬浮履历时间线（`ResumeTimelineOverlay`）；
//   - 第 4 层：Stage 4 右侧 72%（移动端底部 70%）黑·青·橙杂志滑动面板，支持四专栏画廊与右侧局域项目详情原地交叉切换；
//   - 可选角标：左下角 3D 舞台安全区的前端状态方案角标（`_StateArchitectureBadge`）；
//   - 第 5 层（最顶层）：顶部常驻悬浮磨砂胶囊导航栏（`FloatingCapsuleNavbar`）与 2px 非阻塞加载进度细线。
//   三套前端应用只需各自把状态快照和事件回调传入本组件，即可 100% 复用完全相同的 3D 视觉与交互体验。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 上游挂载方（三套控制变量前端应用）：
//     - `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`（订阅 3 个 Bloc 后传入参数）；
//     - `fl_app_client_cubit/lib/pages/portfolio_shell_page.dart`（订阅 3 个 Cubit 后传入参数）；
//     - `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`（通过 `ref.watch` 订阅各 Provider 后传入参数）；
//   * 数据模型：`da_pkg_common/lib/src/model/resume_models.dart` 与 `da_pkg_common/lib/src/repository/twin_repository.dart`；
//   * 下游子组件：`AvatarStageRenderer`、`ScrollytellingViewport`、`NarrativeScrollController`、`ResumeTimelineOverlay`、
//     `FloatingCapsuleNavbar`、`ProjectsSectionView`、`SkillsSectionView`、`VisitorSectionView`、`TwinChatSectionView`、`ScopedProjectDetailView`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart` 及三套应用的 `test/widget_test.dart` 与 `integration_test/app_e2e_test.dart`。
// - 【数据流向】
//   只读业务 DTO 自三套应用的 `PortfolioShellPage` 传入本组件并分发给四个子专栏和详情页；
//   用户点赞、筛选、留言、提问、点击顶栏或打开/关闭详情时，通过回调函数向上汇报给外层状态层与路由层处理。
// =============================================================================

// 引入数学库 `dart:math`，用于桌面端四专栏横滑计算 `maxOffset = math.max(0.0, totalWidth - panelWidth)` 防止负值。
import 'dart:math' as math;

// 引入纯 Dart 数据包，使用 `ResumeBundleDto`、`ResumeAnalyticsDto`、`VisitorMessageDto`、`ProjectLikeStatsDto`、`SubmitVisitorMessageRequest`、`ProjectDto`、`ProfileDto` 与 `TwinChatEntry`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Flutter 系统服务库，用于顶栏点击 GitHub 图标时调用 `Clipboard.setData` 复制仓库链接。
import 'package:flutter/services.dart';
// 引入 Material 3 组件库，提供 `Scaffold`、`ListenableBuilder`、`Stack`、`AnimatedSwitcher`、`LayoutBuilder`、`OverflowBox`、`Transform` 与 `LinearProgressIndicator`。
import 'package:material_ui/material_ui.dart';

// 引入同包 Stage 2 无卡片履历时间线叠层。
import '../components/resume_timeline_overlay.dart';
// 引入同包顶部常驻悬浮磨砂胶囊导航栏。
import '../navbar/floating_capsule_navbar.dart';
// 引入同包 3D 舞台抽象接口、状态快照、默认 2.5D 引擎与全屏滚轮容器 `ScrollytellingViewport`。
import '../stage/avatar_stage.dart';
// 引入同包四阶段单轴物理阻尼控制器与章节枚举 `NarrativeChapter`。
import '../stage/narrative_scroll_controller.dart';
// 引入同包黑·青·橙电影配色主题扩展。
import '../theme/flsp_theme.dart';
// 引入 Stage 4 四个共享专栏视图与右侧局域项目深度详情视图。
import 'projects_section_view.dart';
import 'scoped_project_detail_view.dart';
import 'skills_section_view.dart';
import 'twin_chat_section_view.dart';
import 'visitor_section_view.dart';

// 【分区】全视口四阶段 3D 叙事主视图

/// 全视口四阶段 3D 滚轮叙事共享主视图，不依赖任何状态管理或路由库。
///
/// 【作用与原理】内部只保存纯视觉与视口交互状态（滚轮阻尼控制器 `_scrollController`、鼠标归一化向量 `_pointerOffset`、
/// 内层列表悬停滚轮锁 `_innerScrollHovered` 以及移动端底部标签下标 `_mobilePanelTab`），
/// 确保无论外层使用 Bloc、Cubit 还是 Riverpod，3D 滚轮正倒放和面板滑入表现完全一致。
class PortfolioShellView extends StatefulWidget {
  /// 创建四阶段 3D 叙事共享主视图，通过只读数据和回调函数与外层状态管理代码彻底解耦。
  const PortfolioShellView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 首屏主简历数据快照（`ResumeBundleDto`），来自三套应用各自的简历状态层，供 Stage 1/2 与 01/02 专栏渲染。
    required this.bundle,
    // 可选的后端简历聚合统计报表（`ResumeAnalyticsDto?`），非空时透传给 `SkillsSectionView` 展示分类汇总条。
    this.analytics,
    // 主简历数据是否仍在首次拉取（默认 `false`）；为 `true` 时在屏幕顶边显示 `2px` 非阻塞细进度条。
    this.isLoading = false,
    // 「02 技术栈与架构」当前选中的技能分类过滤值（`null` 表示显示全部），由外层状态层受控传入。
    this.selectedCategory,
    // 用户点击技能分类筛选胶囊时的回调，由外层接到 Bloc 事件、Cubit 方法或 Riverpod Notifier 更新筛选值。
    required this.onCategorySelected,
    // 公开展示的访客留言与面试邀约列表（`List<VisitorMessageDto>`），透传给 `VisitorSectionView`。
    required this.visitorMessages,
    // 按项目 `slug` 索引的实时点赞数与浏览量映射表（`Map<String, ProjectLikeStatsDto>`），供 `ProjectsSectionView` 与 `ScopedProjectDetailView` 共用。
    required this.projectStats,
    // 当前会话已经点过赞的项目 `slug` 集合（`Set<String>`），保持列表与详情页点赞高亮状态一致。
    required this.likedSlugs,
    // 访客留言表单是否正在提交（默认 `false`），透传给 `VisitorSectionView` 禁用按钮并展示加载圈。
    this.isSubmittingVisitor = false,
    // 访客留言表单通过校验并提交时的回调，交由外层调用 `VisitorRepository.submitMessage`。
    required this.onSubmitVisitorMessage,
    // 用户在项目列表或详情页点击点赞按钮时的回调，传入项目 `slug`，交由外层执行乐观点赞与后端同步。
    required this.onLikeProject,
    // 「04 AI 数字分身」当前多轮对话记录列表（`List<TwinChatEntry>`），透传给 `TwinChatSectionView`。
    required this.twinMessages,
    // AI 数字分身是否正在思考回复（默认 `false`）；同时驱动对话流末尾加载气泡和左侧 3D 人物说话口型与光环脉冲。
    this.isTwinThinking = false,
    // 显示在 AI 对话流上方的快捷推荐问题列表，默认来自 `TwinRepository.defaultSuggestedQuestions`。
    required this.suggestedQuestions,
    // 用户向 AI 数字分身发问（或从项目详情点击「问问 AI 分身」）时触发的回调，交由外层调用 `TwinRepository.ask`。
    required this.onAskTwin,
    // 用户点击 AI 专栏右上角「重置」按钮时的回调，交由外层清空历史对话并恢复欢迎气泡。
    required this.onResetTwin,
    // 可选的当前展开项目标识 `slug`；未传 `detailOverlay` 但此值非空时，本组件自动构建内置 `ScopedProjectDetailView`。
    this.activeProjectSlug,
    // 可选的外部详情覆盖层组件（三套应用通过 `go_router` 的 `ShellRoute` 把 `/projects/:slug` 子路由页面直接传给此槽位）。
    this.detailOverlay,
    // 用户在「01 精选项目」点击预览横幅或项目行时的回调，交由外层路由跳转至 `/projects/:slug` 或更新选中项。
    required this.onOpenProjectDetail,
    // 用户从项目详情返回四专栏或点击顶栏章节离开详情时的回调，交由外层关闭详情并返回首页路由 `/`。
    required this.onCloseProjectDetail,
    // 可选自定义 3D 舞台渲染引擎（`AvatarStageRenderer`）；为 `null` 时默认创建 `InteractiveStylizedAvatarStage`。
    this.stageRenderer,
    // 可选前端状态管理架构角标文案（如 `'Bloc'`、`'Cubit'`、`'Riverpod'`），非空时在左下角渲染一枚磨砂标识微胶囊。
    this.stateBadgeLabel,
  });

  /// 首屏主简历数据，用来渲染 Stage 1 名片、Stage 2 履历时间线、01 项目栏和 02 技能栏。
  final ResumeBundleDto bundle;

  /// 可选的简历技能与项目统计报表，非空时传给 `SkillsSectionView` 展示分类汇总卡片。
  final ResumeAnalyticsDto? analytics;

  /// 主数据是否仍在首次加载；为 `true` 时在屏幕最顶边显示一条细进度线，不遮挡现有内容。
  final bool isLoading;

  /// 「02 技术栈与架构」当前选中的技能分类过滤值，为 `null` 时表示查看全部分类。
  final String? selectedCategory;

  /// 用户点击技能分类筛选胶囊时的回调，交由外层状态层更新当前选中分类。
  final ValueChanged<String?> onCategorySelected;

  /// 公开展示的访客留言与面试邀约列表，传给「03 访客留言与邀约」专栏渲染。
  final List<VisitorMessageDto> visitorMessages;

  /// 按项目 `slug` 建立索引的实时点赞数与浏览量映射表，供作品集列表和详情页共同读取。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 当前会话已经点过赞的项目 `slug` 集合，保持列表行和详情页的点赞高亮状态一致。
  final Set<String> likedSlugs;

  /// 访客留言表单是否正在提交中，用于禁用提交按钮并展示加载圈。
  final bool isSubmittingVisitor;

  /// 访客留言表单通过校验并点击提交时的回调，交由外层执行提交请求。
  final ValueChanged<SubmitVisitorMessageRequest> onSubmitVisitorMessage;

  /// 用户在作品集列表或项目详情页点击点赞时的回调，传入对应项目的 `slug`。
  final ValueChanged<String> onLikeProject;

  /// 「04 AI 数字分身」当前多轮对话记录列表，使用 `da_pkg_common` 中的 `TwinChatEntry`。
  final List<TwinChatEntry> twinMessages;

  /// AI 数字分身是否正在思考回复；同时控制对话流加载气泡和左侧 3D 人物说话光环。
  final bool isTwinThinking;

  /// 显示在 AI 对话流上方的快捷推荐问题列表。
  final List<String> suggestedQuestions;

  /// 用户向 AI 数字分身发问（或从项目详情页点击一键追问）时触发的回调。
  final ValueChanged<String> onAskTwin;

  /// 用户点击 AI 专栏右上角重置按钮时的回调，用于清空历史对话并恢复欢迎语。
  final VoidCallback onResetTwin;

  /// 当前打开的右侧局域项目详情标识；为 `null` 且 `detailOverlay` 为空时展示四专栏画廊。
  final String? activeProjectSlug;

  /// 可选的外部详情覆盖组件（例如由 `go_router` 的 `ShellRoute` 传入）；若未提供但传了 `activeProjectSlug`，会自动渲染内置 `ScopedProjectDetailView`。
  final Widget? detailOverlay;

  /// 用户在「01 精选项目」点击封面横幅或项目行时触发的回调，交由外层打开详情。
  final ValueChanged<ProjectDto> onOpenProjectDetail;

  /// 用户从项目详情返回四专栏或点击顶栏章节离开详情时触发的回调，交由外层关闭详情。
  final VoidCallback onCloseProjectDetail;

  /// 可选的自定义 3D 舞台渲染实现，方便单元测试替换或日后接入真 3D 引擎。
  final AvatarStageRenderer? stageRenderer;

  /// 可选的前端状态管理版本标识（如 `'Bloc'`、`'Cubit'`、`'Riverpod'`），非空时在左下角展示一枚小型磨砂角标。
  final String? stateBadgeLabel;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建持有滚轮控制器和帧同步 Ticker 的私有状态类；无等效替代注解。
  @override
  State<PortfolioShellView> createState() => _PortfolioShellViewState();
}

/// 主视图状态类，混入 `SingleTickerProviderStateMixin` 为 `NarrativeScrollController` 提供屏幕刷新节拍。
class _PortfolioShellViewState extends State<PortfolioShellView>
    with SingleTickerProviderStateMixin {
  // 驱动全视口四阶段 3D 叙事正倒放与顶栏章节飞行的单轴物理阻尼控制器。
  late final NarrativeScrollController _scrollController;
  // 当前鼠标指针相对视口中心的归一化向量（`[-1.0, 1.0]`），用于驱动 3D 人物眼神与头部微动。
  Offset _pointerOffset = Offset.zero;
  // 鼠标当前是否正悬停在「03 留言墙」或「04 AI 对话流」内部滚动列表上，用于协同启停外层滚轮锁。
  bool _innerScrollHovered = false;
  // 移动端底部 70% 面板当前选中的专栏标签下标（`0` 项目 / `1` 技能 / `2` 邀约 / `3` 分身）。
  int _mobilePanelTab = 0;

  /// 当前是否正处于右侧项目详情展开状态（兼容外部路由传 `detailOverlay` 或只传 `activeProjectSlug` 两种接入方式）。
  bool get _hasActiveDetail =>
      widget.detailOverlay != null || widget.activeProjectSlug != null;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.initState`，根据首屏是否直达项目详情决定初始叙事进度，并启动滚轮控制器；无等效替代注解。
  @override
  void initState() {
    super.initState();
    // 若用户直接打开 `/projects/:slug` 详情深链，初始化主进度到 `projects`（`1.90`）确保右侧面板已完全到位；否则从 `0.00` 开场幕开始。
    final initialProgress = _hasActiveDetail
        ? NarrativeChapter.projects.targetProgress
        : NarrativeScrollController.minProgress;
    _scrollController = NarrativeScrollController(
      initialProgress: initialProgress,
    );
    // 将当前 `State` 作为 `TickerProvider` 挂接到滚轮控制器并同步初始滚轮锁状态。
    _scrollController.attach(this);
    _syncScrollLock();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.didUpdateWidget`，当外部打开或切换项目详情时自动把右侧面板滑入到位并更新滚轮锁；无等效替代注解。
  @override
  void didUpdateWidget(
    // 上一次构建对应的旧 `PortfolioShellView` 配置对象，用于对比详情展开状态或目标 `slug` 是否变化。
    covariant PortfolioShellView oldWidget,
  ) {
    super.didUpdateWidget(oldWidget);
    final oldHasDetail =
        oldWidget.detailOverlay != null || oldWidget.activeProjectSlug != null;
    if (_hasActiveDetail != oldHasDetail ||
        widget.activeProjectSlug != oldWidget.activeProjectSlug) {
      // 如果此时还停在 Stage 1/2/3（右侧面板尚未完全滑出），自动平滑飞到 `projects` 位置让详情页完整展现。
      if (_hasActiveDetail && _scrollController.dockProgress < 0.98) {
        _scrollController.animateToChapter(NarrativeChapter.projects);
      }
      _syncScrollLock();
    }
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，销毁滚轮控制器及其底层 `Ticker`，防止页面卸载后继续回调；无等效替代注解。
  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  /// 同步外层 3D 主轴滚轮锁：只要当前展开了项目详情页，或者鼠标停在留言墙/AI 聊天列表上，就锁定外层滚轮把事件让给内部滚动。
  void _syncScrollLock() {
    _scrollController.lockScroll = _hasActiveDetail || _innerScrollHovered;
  }

  /// 响应「03 留言墙」和「04 AI 对话流」的鼠标悬停状态变化，动态启停外层滚轮锁避免内外滚轮争抢。
  void _handleInnerScrollHover(
    // 鼠标是否正悬停在内部可滚动列表区域内，由 `VisitorSectionView` 或 `TwinChatSectionView` 的 `MouseRegion` 回调传入。
    bool hovered,
  ) {
    if (_innerScrollHovered == hovered) return;
    _innerScrollHovered = hovered;
    _syncScrollLock();
  }

  /// 处理顶栏章节导航点击：如果正停在项目详情页就先通知外层关闭详情，同步移动端标签下标，再平滑快进或倒放到目标章节。
  void _handleChapterSelected(
    // 用户在顶栏点击的目标章节，来自 `FloatingCapsuleNavbar.onChapterSelected` 或详情页追问 AI 分身逻辑。
    NarrativeChapter chapter,
  ) {
    if (_hasActiveDetail) {
      widget.onCloseProjectDetail();
    }
    // 切换章节时立即解除可能残留的内滚锁，保证跳转后外层滚轮立即可用。
    _innerScrollHovered = false;
    _scrollController.lockScroll = false;

    // 若目标属于 Stage 4 四专栏之一，同步切好移动端底部面板对应的标签下标。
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

    // 通过 Animated Scrub Jump 连续播完途经的全部 3D 环绕、停靠与横移画面，不生硬瞬移。
    _scrollController.animateToChapter(chapter);
  }

  /// 处理内置详情页「问问 AI 分身」一键追问：关闭详情、平滑飞往 `04 AI 分身` 专栏并自动代发项目追问。
  void _handleAskTwinAboutProject(
    // 当前正在查看的项目对象，来自 `_resolveDetailWidget()` 解析出的 `ProjectDto`。
    ProjectDto project,
  ) {
    _handleChapterSelected(NarrativeChapter.twin);
    widget.onAskTwin('请详细介绍项目《${project.title}》的核心架构与工程亮点？');
  }

  /// 处理顶栏 GitHub 图标点击：把源码仓库链接复制到剪贴板并弹出悬浮轻提示条。
  void _handleGithubTap(
    // 当前个人名片信息对象，来自 `widget.bundle.profile`，从中读取 `githubUrl`（为空时回退默认仓库地址）。
    ProfileDto profile,
  ) {
    final url = profile.githubUrl ?? 'https://github.com/eneisyou/flsp';
    Clipboard.setData(ClipboardData(text: url));
    final messenger = ScaffoldMessenger.maybeOf(context);
    if (messenger == null) return;
    // 【Widget】SnackBar（Flutter 官方底部轻提示条）：以悬浮样式通知用户仓库地址已复制成功。
    messenger.showSnackBar(
      SnackBar(
        // 【Widget】Text（Flutter 官方文本组件）：展示已复制到剪贴板的完整仓库链接。
        content: Text('已复制 GitHub 仓库地址：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，用 `ListenableBuilder` 驱动五层 3D 叙事视口、Stage 1–4 内容与悬浮顶栏；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色、视口尺寸与移动端断点。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 仅订阅窗口宽高变化，避免软键盘弹出或系统亮度变化触发整棵主视图树重建。
    final size = MediaQuery.sizeOf(context);
    final isMobile = context.isMobileViewport;
    // 优先使用外部注入的 `stageRenderer`，否则使用默认内置的 7 层 Canvas 2.5D 舞台引擎。
    final renderer =
        widget.stageRenderer ??
        InteractiveStylizedAvatarStage(compactMobileDock: isMobile);
    // 提前抽取全部履历里程碑对应的 3D 机位预设名列表，供每帧查询当前机位。
    final cameraPresets = widget.bundle.experiences
        .map((e) => e.cameraPreset)
        .toList(growable: false);

    // 【Widget】Scaffold（Flutter 官方页面基础框架）：提供曜石黑底色、`ScaffoldMessenger` 轻提示宿主和基础安全区环境；
    // 因为顶部采用常驻悬浮胶囊导航栏，刻意不设置传统固定高度的 `appBar`。
    return Scaffold(
      backgroundColor: tokens.obsidian,
      // 【Widget】ListenableBuilder（Flutter 官方轻量局部监听组件）：直接监听 `_scrollController` 的逐帧 `notifyListeners()`，
      // 仅重绘内部视口层，不会引起外层 Bloc/Cubit/Riverpod 业务状态树的额外重建。
      body: ListenableBuilder(
        listenable: _scrollController,
        builder:
            (
              // 帧更新局部构建上下文，由 `ListenableBuilder` 传入。
              context,
              // 静态缓存子组件（本处未使用，以 `_` 忽略）。
              _,
            ) {
              // 一次性读取当前帧的主进度与 4 个阶段的归一化子进度。
              final progress = _scrollController.masterProgress;
              final introOpacity = (1.0 - _scrollController.introFadeProgress)
                  .clamp(0.0, 1.0);
              final orbitProgress = _scrollController.orbitProgress;
              final dockProgress = _scrollController.dockProgress;
              final panelProgress = _scrollController.panelProgress;

              // Stage 2 时间线在主进度超过 `0.22` 后经 `0.16` 跨度渐现，并在 Stage 3 停靠到 `55%` 前完全淡出，避免与滑入面板重叠。
              final timelineIn = ((progress - 0.22) / 0.16).clamp(0.0, 1.0);
              final timelineOut = (1.0 - (dockProgress / 0.55)).clamp(0.0, 1.0);
              final timelineVisibility = timelineIn * timelineOut;

              // 组装引擎无关的不可变单帧舞台快照传给 `AvatarStageRenderer`。
              final stageState = AvatarStageState(
                orbitProgress: orbitProgress,
                dockProgress: dockProgress,
                cameraPreset: _scrollController.activeCameraPreset(
                  cameraPresets,
                ),
                pointerOffset: _pointerOffset,
                isSpeaking: widget.isTwinThinking,
              );

              // 【Widget】ScrollytellingViewport（本包自定义全屏滚轮与指针追踪容器）：捕获桌面滚轮增量和归一化鼠标坐标，驱动 3D 正倒放和眼神跟随。
              return ScrollytellingViewport(
                lockScroll: _scrollController.lockScroll,
                onScrollDelta: _scrollController.handleScrollDelta,
                onPointerNormalized:
                    (
                      // 归一化鼠标坐标向量（`dx`、`dy` 均在 `[-1.0, 1.0]`），由 `ScrollytellingViewport` 计算并回调。
                      offset,
                    ) {
                      // 过滤鼠标静止或微颤时的极小位移（平方距离 <= `0.0004`，即约 `2%` 视口），减少高刷屏下的无谓重建。
                      if ((offset - _pointerOffset).distanceSquared > 0.0004) {
                        setState(() => _pointerOffset = offset);
                      }
                    },
                // 【Widget】Stack（Flutter 官方层叠布局组件）：设为 `StackFit.expand` 让底层舞台铺满整个视口，
                // 再按绘制顺序从底到顶依次叠放 3D 舞台、Stage 1、Stage 2、Stage 4 面板、版本角标、顶栏与加载细线。
                child: Stack(
                  fit: StackFit.expand,
                  children: <Widget>[
                    // 第 1 层（最底层）：始终常驻不卸载的 3D 舞台，响应滚轮进度、鼠标视线与 AI 说话状态。
                    renderer.buildStage(context, stageState),

                    // 第 2 层（Stage 1 开场文案）：底部居中无卡片大标题与简介，透明度低于 `0.01` 时直接从树上移除省去绘制。
                    if (introOpacity > 0.01)
                      // 【Widget】_Stage1IntroOverlay（本文件私有开场文案叠层）：展示斜体衬线标题、职业标语与向下滚动引导。
                      _Stage1IntroOverlay(
                        profile: widget.bundle.profile,
                        opacity: introOpacity,
                        onExploreTap: () => _scrollController.animateToChapter(
                          NarrativeChapter.resume,
                        ),
                      ),

                    // 第 3 层（Stage 2 悬浮履历时间线）：
                    // 【Widget】ResumeTimelineOverlay（本包自定义无卡片时间线叠层）：按环绕进度高亮履历里程碑并在停靠前平滑淡出。
                    ResumeTimelineOverlay(
                      experiences: widget.bundle.experiences,
                      orbitProgress: orbitProgress,
                      visibility: timelineVisibility,
                    ),

                    // 第 4 层（Stage 4 杂志滑动面板）：停靠进度大于 `0.01` 时才挂载，支持四专栏与右侧项目详情原地交叉切换。
                    if (dockProgress > 0.01)
                      _buildSlidingPanel(
                        context: context,
                        viewportSize: size,
                        isMobile: isMobile,
                        dockProgress: dockProgress,
                        panelProgress: panelProgress,
                      ),

                    // 可选前端状态管理版本角标，固定在左下角 3D 舞台安全区域，外包 `IgnorePointer` 不拦截任何点击和滚轮。
                    if (widget.stateBadgeLabel != null &&
                        widget.stateBadgeLabel!.isNotEmpty)
                      // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：把架构版本角标固定在左下角安全边距处。
                      Positioned(
                        left: isMobile ? 14 : 20,
                        bottom: isMobile ? 14 : 20,
                        // 【Widget】IgnorePointer（Flutter 官方指针穿透组件）：确保角标完全放行鼠标和滚轮事件。
                        child: IgnorePointer(
                          // 【Widget】_StateArchitectureBadge（本文件私有版本角标组件）：展示当前运行的是 Bloc、Cubit 还是 Riverpod 版本。
                          child: _StateArchitectureBadge(
                            label: widget.stateBadgeLabel!,
                          ),
                        ),
                      ),

                    // 第 5 层（最顶层常驻悬浮导航栏）：
                    // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：把悬浮胶囊导航栏固定在屏幕最上方全宽区域内居中。
                    Positioned(
                      top: 0,
                      left: 0,
                      right: 0,
                      // 【Widget】FloatingCapsuleNavbar（本包自定义常驻悬浮胶囊导航栏）：高亮当前章节，点击后平滑快进或倒放到目标章节。
                      child: FloatingCapsuleNavbar(
                        activeChapter: _hasActiveDetail
                            ? NarrativeChapter.projects
                            : _scrollController.activeChapter,
                        brandName: widget.bundle.profile.fullName.toLowerCase(),
                        onChapterSelected: _handleChapterSelected,
                        onGithubTap: () =>
                            _handleGithubTap(widget.bundle.profile),
                      ),
                    ),

                    // 顶部 2 像素非阻塞加载细线：只在首次同步后端数据时短暂显示，避免弹出遮挡整屏的加载遮罩。
                    if (widget.isLoading)
                      // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：贴着屏幕最顶边铺开 `2px` 高的进度条。
                      Positioned(
                        top: 0,
                        left: 0,
                        right: 0,
                        // 【Widget】LinearProgressIndicator（Flutter 官方线性进度条组件）：以荧光青细条动效提示后端数据正在同步。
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

  /// 构建 Stage 4 滑动杂志面板：用 `AnimatedSwitcher` 淡入淡出切换四专栏与详情页，并用矩阵平移将整块面板滑入屏幕。
  Widget _buildSlidingPanel({
    // Flutter 当前构建上下文，用于读取配色令牌。
    required BuildContext context,
    // 当前浏览器/屏幕视口总宽高，来自 `MediaQuery.sizeOf(context)`，用来计算 72% 宽或 70% 高面板尺寸。
    required Size viewportSize,
    // 是否为移动端窄屏（`< 768px`），决定面板从底部上滑（70% 高）还是从右侧左滑（72% 宽）。
    required bool isMobile,
    // Stage 3 停靠进度（`0.0..1.0`），经 `Curves.easeOutCubic` 缓动后计算面板入场平移偏移量。
    required double dockProgress,
    // Stage 4 杂志横滑进度（`0.0..1.0`），传给桌面端四专栏长卷计算横向平移距离。
    required double panelProgress,
  }) {
    final tokens = context.flspTokens;
    // 对停靠进度施加缓出曲线，让面板入场最后一段减速贴合边缘。
    final slideCurve = Curves.easeOutCubic.transform(dockProgress);
    // 解析当前是否应展示项目详情覆盖视图；返回 `null` 时展示四专栏主内容。
    final resolvedDetail = _resolveDetailWidget();

    // 【Widget】AnimatedSwitcher（Flutter 官方子组件交叉淡变切换器）：通过对比 `ValueKey`，在 280ms 内平滑切换四专栏画廊和单项目详情。
    final panelContent = AnimatedSwitcher(
      duration: const Duration(milliseconds: 280),
      switchInCurve: Curves.easeOutCubic,
      switchOutCurve: Curves.easeInCubic,
      child: resolvedDetail != null
          // 【Widget】KeyedSubtree（Flutter 官方键值包装器）：给详情视图挂上与项目 slug 对应的 `ValueKey`，切换项目或关闭详情时准确触发过渡动画。
          ? KeyedSubtree(
              key: ValueKey<String>(
                'detail-${widget.activeProjectSlug ?? 'overlay'}',
              ),
              child: resolvedDetail,
            )
          // 【Widget】KeyedSubtree（Flutter 官方键值包装器）：为四专栏主内容分配固定键值，关闭详情退回列表时触发干净的淡入过渡。
          : KeyedSubtree(
              key: const ValueKey<String>('editorial-columns'),
              child: isMobile
                  ? _buildMobileTabbedColumns()
                  : _buildDesktopHorizontalColumns(
                      panelProgress: panelProgress,
                    ),
            ),
    );

    // 移动端布局：上方留 30% 给 3D 舞台，下方 70% 面板随 `dockProgress` 从底边上滑入场。
    if (isMobile) {
      final sheetHeight = viewportSize.height * 0.70;
      final translateY = (1.0 - slideCurve) * sheetHeight;

      // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：移动端把面板固定在屏幕下方 70% 高度，上方留出 30% 继续展示 3D 舞台。
      return Positioned(
        left: 0,
        right: 0,
        bottom: 0,
        height: sheetHeight,
        // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：在绘制阶段完成底部面板上滑动画，避免每帧触发布局重算。
        child: Transform.translate(
          offset: Offset(0, translateY),
          // 【Widget】_EditorialPanelBackdrop（本文件私有面板背景容器）：铺设深海青黑渐变底色、顶部圆角边框与双角径向光斑。
          child: _EditorialPanelBackdrop(
            borderTop: true,
            tokens: tokens,
            child: panelContent,
          ),
        ),
      );
    }

    // 桌面端布局：左侧 28% 3D 舞台保持常驻，右侧 72% 杂志面板从右边缘平滑滑入。
    final panelWidth = viewportSize.width * 0.72;
    final translateX = (1.0 - slideCurve) * panelWidth;

    // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：桌面端把面板固定在屏幕右侧并占据 72% 宽度。
    return Positioned(
      top: 0,
      bottom: 0,
      right: 0,
      width: panelWidth,
      // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：只改绘制平移矩阵驱动桌面端右侧横推入场，不触发布局重排。
      child: Transform.translate(
        offset: Offset(translateX, 0),
        // 【Widget】_EditorialPanelBackdrop（本文件私有面板背景容器）：铺设左缘青色发光边界与渐变底面。
        child: _EditorialPanelBackdrop(
          borderTop: false,
          tokens: tokens,
          child: panelContent,
        ),
      ),
    );
  }

  /// 解析右侧详情内容：优先使用外部路由传入的 `detailOverlay`，否则根据 `activeProjectSlug` 自动渲染内置 `ScopedProjectDetailView`。
  Widget? _resolveDetailWidget() {
    if (widget.detailOverlay != null) return widget.detailOverlay;
    final slug = widget.activeProjectSlug;
    if (slug == null) return null;

    final project = ScopedProjectDetailView.resolveProject(
      slug,
      widget.bundle.projects,
    );
    // 【Widget】ScopedProjectDetailView（本包共享项目详情视图）：外部仅通过 `activeProjectSlug` 控制详情时，自动挂载完整详情页并接通点赞、返回与 AI 追问回调。
    return ScopedProjectDetailView(
      project: project,
      stats: widget.projectStats[project.slug],
      isLiked: widget.likedSlugs.contains(project.slug),
      onBack: widget.onCloseProjectDetail,
      onLikeProject: () => widget.onLikeProject(project.slug),
      onAskTwinAboutProject: () => _handleAskTwinAboutProject(project),
    );
  }

  /// 构建桌面端横向四专栏长卷：把纵向滚轮进度 `panelProgress` 线性换算成四栏整体向左平移像素距离。
  Widget _buildDesktopHorizontalColumns({
    // Stage 4 杂志面板横滑归一化进度（`0.0..1.0`），来自 `_scrollController.panelProgress`。
    required double panelProgress,
  }) {
    // 【Widget】LayoutBuilder（Flutter 官方布局期约束感知组件）：读取右侧 72% 面板的实际宽度，动态计算单栏宽度与四栏总长，缩放窗口时滚动边界始终准确。
    return LayoutBuilder(
      builder:
          (
            // 布局阶段构建上下文，由 `LayoutBuilder` 传入。
            context,
            // 右侧 72% 面板下发的真实宽高约束，从中读取 `maxWidth` 与 `maxHeight`。
            constraints,
          ) {
            final panelWidth = constraints.maxWidth;
            // 面板极窄（`< 520px`）时单栏占满整宽；常规桌面宽屏时单栏取面板宽度的 78% 并钳位在 `460~680px`，以便露出下一栏边角提示可继续横滑。
            final columnWidth = panelWidth < 520
                ? panelWidth
                : (panelWidth * 0.78).clamp(460.0, 680.0);
            // 四个等宽专栏拼接后的总宽度与最大可向左平移偏移量。
            final totalWidth = columnWidth * 4;
            final maxOffset = math.max(0.0, totalWidth - panelWidth);
            final scrollOffset = panelProgress.clamp(0.0, 1.0) * maxOffset;

            // 【Widget】ClipRect（Flutter 官方矩形裁剪组件）：严格裁掉滑出右侧 72% 面板左边界的内容，防止盖住左侧 28% 的 3D 舞台。
            return ClipRect(
              // 【Widget】OverflowBox（Flutter 官方放宽尺寸限制容器）：让内部四栏 `Row` 拿到大于可视面板宽度的真实总宽 `totalWidth`，
              // 从而不用嵌套水平 `ScrollView`，避免与外层单轴叙事滚轮互相冲突。
              child: OverflowBox(
                alignment: Alignment.centerLeft,
                minWidth: totalWidth,
                maxWidth: totalWidth,
                minHeight: constraints.maxHeight,
                maxHeight: constraints.maxHeight,
                // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：按 `-scrollOffset` 平滑横移四专栏长卷，实现纵向滚轮驱动横向翻阅的效果。
                child: Transform.translate(
                  offset: Offset(-scrollOffset, 0),
                  // 【Widget】Row（Flutter 官方水平线性布局）：设置交叉轴拉伸，让四栏等高占满面板垂直高度。
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: <Widget>[
                      // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把第 1 栏宽度固定为 `columnWidth`。
                      SizedBox(
                        width: columnWidth,
                        // 【Widget】ProjectsSectionView（本包共享「01 精选项目」专栏视图）：展示悬停预览横幅与项目列表。
                        child: ProjectsSectionView(
                          projects: widget.bundle.projects,
                          projectStats: widget.projectStats,
                          likedSlugs: widget.likedSlugs,
                          onProjectSelected: widget.onOpenProjectDetail,
                          onLikeProject: widget.onLikeProject,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把第 2 栏宽度固定为 `columnWidth`。
                      SizedBox(
                        width: columnWidth,
                        // 【Widget】SkillsSectionView（本包共享「02 技术栈与架构」专栏视图）：展示分类筛选、统计摘要与技能卡片。
                        child: SkillsSectionView(
                          skills: widget.bundle.skills,
                          analytics: widget.analytics,
                          selectedCategory: widget.selectedCategory,
                          onCategorySelected: widget.onCategorySelected,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把第 3 栏宽度固定为 `columnWidth`。
                      SizedBox(
                        width: columnWidth,
                        // 【Widget】VisitorSectionView（本包共享「03 访客留言与邀约」专栏视图）：展示提交表单与留言墙。
                        child: VisitorSectionView(
                          messages: widget.visitorMessages,
                          isSubmitting: widget.isSubmittingVisitor,
                          onSubmitMessage: widget.onSubmitVisitorMessage,
                          onToggleScrollLock: _handleInnerScrollHover,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把第 4 栏宽度固定为 `columnWidth`。
                      SizedBox(
                        width: columnWidth,
                        // 【Widget】TwinChatSectionView（本包共享「04 AI 数字分身」专栏视图）：展示推荐提问与实时对话流。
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

  /// 构建移动端底部面板的四标签切换布局：用顶部分段胶囊替代桌面横滑长卷，更贴合小屏单手触控操作。
  Widget _buildMobileTabbedColumns() {
    final tokens = context.flspTokens;
    // 移动端 4 枚等宽分段标签文案，与下标 `0..3` 一一对应。
    const labels = <String>['01 项目', '02 技能', '03 邀约', '04 分身'];

    // 【Widget】Column（Flutter 官方垂直线性布局）：顶部放四枚等宽分段标签胶囊，下方弹性区域展示当前选中的单个专栏。
    return Column(
      children: <Widget>[
        // 【Widget】Padding（Flutter 官方留白组件）：给顶部分段胶囊栏留出四周安全边距。
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
          // 【Widget】Row（Flutter 官方水平线性布局）：把四枚分段标签胶囊水平均分排在一行内。
          child: Row(
            children: <Widget>[
              for (var i = 0; i < labels.length; i++)
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：让四枚标签等分水平宽度，防止窄屏溢出。
                Expanded(
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击时把 `_mobilePanelTab` 切换到对应栏位。
                  child: GestureDetector(
                    onTap: () => setState(() => _mobilePanelTab = i),
                    // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200ms 内平滑切换选中青橙渐变与未选中暗青玻璃底色。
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
                      // 【Widget】Text（Flutter 官方文本组件）：居中绘制标签名称，选中态切换为深黑粗体提高对比度。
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
        // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除顶部标签栏后剩下的全部垂直高度交给当前激活的专栏，让内部列表顺畅上下滚动。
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

// 【分区】Stage 1 开场文案、架构角标与面板背景子组件

/// Stage 1 底部无卡片开场文案叠层，随前段滚轮进度淡出并在透明度过低时自动放行指针事件。
class _Stage1IntroOverlay extends StatelessWidget {
  /// 创建 Stage 1 开场文案叠层。
  const _Stage1IntroOverlay({
    // 个人名片数据，来自 `PortfolioShellView` 传入的 `widget.bundle.profile`。
    required this.profile,
    // 当前帧计算出的开场可见度（`0.0..1.0`），随 `introFadeProgress` 从 `1.0` 线性降到 `0.0`。
    required this.opacity,
    // 点击底部「向下滚动开启 3D 叙事旅程」提示时的回调，触发平滑飞行至 Stage 2 履历幕。
    required this.onExploreTap,
  });

  /// 个人名片信息（姓名、定位标语与简介）。
  final ProfileDto profile;

  /// 当前帧透明度（`0.0..1.0`）。
  final double opacity;

  /// 点击向下探索提示时的回调函数。
  final VoidCallback onExploreTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染底部居中的衬线主标题、职业定位标语、简介与向下滚动提示；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色与移动端断点。
    BuildContext context,
  ) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】IgnorePointer（Flutter 官方指针穿透开关）：透明度低于 `0.2` 时不再拦截点击，防止快消失的残影挡住底层交互。
    return IgnorePointer(
      ignoring: opacity < 0.2,
      // 【Widget】Opacity（Flutter 官方实时透明度组件）：直接应用外部按帧计算的连续透明度，避免叠加隐式动画造成拖影。
      child: Opacity(
        opacity: opacity,
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：把开场文案定位在屏幕底部水平居中位置。
        child: Align(
          alignment: Alignment.bottomCenter,
          // 【Widget】Padding（Flutter 官方留白组件）：按移动端和桌面端分别设置底部和左右安全边距。
          child: Padding(
            padding: EdgeInsets.fromLTRB(24, 0, 24, isMobile ? 34 : 52),
            // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把开场简介区域最宽封顶在 680px，保持宽屏构图平衡。
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 680),
              // 【Widget】Column（Flutter 官方垂直线性布局）：设为 `MainAxisSize.min` 紧凑包裹开场标题、简介和滚动提示。
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Text（Flutter 官方文本组件）：以大号斜体衬线字体呈现首屏标题 `About <Name>`。
                  Text(
                    'About ${profile.fullName}',
                    textAlign: TextAlign.center,
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 40 : 58,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：大标题与职业定位副标题之间的 12 像素间距。
                  const SizedBox(height: 12),
                  // 【Widget】Text（Flutter 官方文本组件）：荧光青等宽字体展示个人全栈定位标语。
                  Text(
                    profile.headline,
                    textAlign: TextAlign.center,
                    style: tokens.monoStyle(
                      fontSize: isMobile ? 11.5 : 13,
                      color: tokens.accentCyan,
                      letterSpacing: 0.9,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：副标题与个人简介之间的 8 像素间距。
                  const SizedBox(height: 8),
                  // 【Widget】Text（Flutter 官方文本组件）：最多两行展示个人简介，超出部分以省略号收尾。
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
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：简介与向下滚动提示之间的 18 像素间距。
                  const SizedBox(height: 18),
                  // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停在引导语上时切为手型点击光标。
                  MouseRegion(
                    cursor: SystemMouseCursors.click,
                    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击引导语后平滑推进到 Stage 2 履历幕。
                    child: GestureDetector(
                      onTap: onExploreTap,
                      // 【Widget】Row（Flutter 官方水平线性布局）：紧凑并排引导文案与暖橙向下双箭头图标。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Text（Flutter 官方文本组件）：提示访客向下滚动开启 3D 叙事旅程。
                          Text(
                            '向下滚动开启 3D 叙事旅程',
                            style: tokens.monoStyle(
                              fontSize: 11.5,
                              color: tokens.textSecondary,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：引导文字与双箭头之间的 6 像素间距。
                          const SizedBox(width: 6),
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：暖日落橙向下双箭头强化向下滚动提示。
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

/// 左下角可选前端状态管理版本标识微胶囊，展示当前运行的是 `Bloc`、`Cubit` 还是 `Riverpod` 版本。
class _StateArchitectureBadge extends StatelessWidget {
  /// 创建状态管理架构标识微胶囊。
  const _StateArchitectureBadge({
    // 状态管理方案名称（如 `'Bloc'`、`'Cubit'`、`'Riverpod'`），来自 `PortfolioShellView.stateBadgeLabel`。
    required this.label,
  });

  /// 状态管理方案名称。
  final String label;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染带青橙发光圆点的版本标识微胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    final tokens = context.flspTokens;
    // 【Widget】Container（Flutter 官方装饰容器）：半透明曜石黑圆角胶囊与淡青边框，在暗色 3D 背景上清晰可读且不喧宾夺主。
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 6),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(999),
        color: tokens.obsidian.withValues(alpha: 0.72),
        border: Border.all(color: tokens.accentCyan.withValues(alpha: 0.34)),
      ),
      // 【Widget】Row（Flutter 官方水平线性布局）：紧凑并排发光状态圆点与等宽架构名称文字。
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          // 【Widget】Container（Flutter 官方装饰盒组件）：绘制 `6x6` 青橙渐变圆形指示点。
          Container(
            width: 6,
            height: 6,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              gradient: tokens.topBarCtaGradient,
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：圆点与标签文字之间的 7 像素间距。
          const SizedBox(width: 7),
          // 【Widget】Text（Flutter 官方文本组件）：以等宽字体显示 `STATE · <label>` 状态方案标识。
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

/// Stage 4 杂志滑动面板背景容器，统一铺设深海青黑渐变底面、单边发光分隔线以及两层不拦截交互的双角径向光斑。
class _EditorialPanelBackdrop extends StatelessWidget {
  /// 创建 Stage 4 杂志滑动面板背景容器。
  const _EditorialPanelBackdrop({
    // 是否为移动端顶部圆角+顶边框样式（`true` 移动端底部上滑面板，`false` 桌面端右侧左滑面板）。
    required this.borderTop,
    // 全站黑·青·橙配色令牌，由 `_buildSlidingPanel` 传入。
    required this.tokens,
    // 面板内部实际内容（`AnimatedSwitcher` 包裹的四专栏长卷/标签页或项目深度详情页）。
    required this.child,
  });

  /// `true` 时绘制顶部圆角与顶边框（移动端），`false` 时绘制左边框（桌面端）。
  final bool borderTop;

  /// 全站配色令牌。
  final FlspThemeTokens tokens;

  /// 面板内部展示的主内容子树。
  final Widget child;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，组装面板渐变底色、单侧发光边框和两层氛围光斑；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架自动传入。
    BuildContext context,
  ) {
    // 【Widget】Container（Flutter 官方装饰容器）：绘制面板主渐变背景、移动端顶部圆角、单侧青色发光分隔线与柔和深色阴影。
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
      // 【Widget】Stack（Flutter 官方层叠布局组件）：设为 `StackFit.expand` 铺满面板，在内容背后叠加两层氛围光斑。
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          // 【Widget】IgnorePointer（Flutter 官方指针穿透组件）：确保右下暖橙装饰光斑不拦截任何点击或滚轮。
          IgnorePointer(
            // 【Widget】DecoratedBox（Flutter 官方纯绘制装饰盒）：只绘制右下角暖橙径向光晕，比 `Container` 少一层多余包装。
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
          // 【Widget】IgnorePointer（Flutter 官方指针穿透组件）：确保左上冷青装饰光斑不拦截任何点击或滚轮。
          IgnorePointer(
            // 【Widget】DecoratedBox（Flutter 官方纯绘制装饰盒）：在面板左上方铺设柔和冷青径向光晕，与左侧 28% 3D 舞台光影呼应。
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
          // 最上层放置四专栏画廊或项目深度详情页。
          child,
        ],
      ),
    );
  }
}
