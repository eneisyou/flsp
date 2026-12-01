// =============================================================================
// 【L1 文件定位】全视口四阶段 3D 滚轮叙事持久化外壳（fl_app_client/lib/pages/portfolio_shell_page.dart）
// -----------------------------------------------------------------------------
// - 职责：作为 `go_router` `ShellRoute` 的常驻根页面，统一编排底层 3D `AvatarStage`、
//   Stage 1 底部开场文字、Stage 2 右侧悬浮履历时间线、Stage 4 右侧 72%（移动端底部 70%）
//   杂志滑动面板与顶部悬浮胶囊导航栏，并在 `/` 与 `/projects/:slug` 切换时仅原地替换右侧
//   `detailChild`，保证左侧 3D 舞台与滚轮叙事状态零闪烁、零重建。
// - Bloc 四大消费组件对照（本页实战 3 个，`VisitorColumnView` 实战第 4 个 `BlocConsumer`）：
//   1) `BlocListener<ResumeBloc, ResumeState>`：仅响应一次性副作用（离线降级日志），零多余重建；
//   2) `BlocBuilder<ResumeBloc, ResumeState>`：消费简历主数据渲染整页骨架；
//   3) `BlocSelector<TwinChatBloc, TwinChatState, bool>`：仅切片订阅 `isSpeaking` 布尔位驱动 3D 光环；
//   4) `ListenableBuilder(listenable: _scrollController)`：以 60/120Hz 响应滚轮阻尼进度重绘各层透明度与位移。
// - 上下游引用：
//   * 上游挂载：由 `lib/router/app_router.dart` 的 `ShellRoute.builder` 创建并持久化托管；
//   * 下游子视图：装配 `ProjectsColumnView`、`SkillsColumnView`、`VisitorColumnView`、`TwinChatColumnView`
//     与路由注入的 `detailChild`（`ScopedProjectDetailView`），以及 `fl_pkg_widget` 提供的 3D/导航/时间线组件；
//   * 对应后端服务：间接串联 `sp_svc_resume`（8081）、`sp_svc_visitor`（8082）与 `sp_svc_twin`（8083）全站数据。
// =============================================================================

import 'dart:math' as math;

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../features/resume/bloc/resume_bloc.dart';
import '../features/twin/bloc/twin_chat_bloc.dart';
import 'widgets/projects_column_view.dart';
import 'widgets/skills_column_view.dart';
import 'widgets/twin_chat_column_view.dart';
import 'widgets/visitor_column_view.dart';

/// 全视口四阶段 3D 滚轮叙事持久化外壳组件。
///
/// 由 `app_router.dart` 中的 `ShellRoute` 挂载：路由在 `/` 与 `/projects/:slug` 间跳转时，
/// 仅刷新 `activeProjectSlug` 与 `detailChild`，本组件的 `State` 与 `_scrollController` 全程存活。
class PortfolioShellPage extends StatefulWidget {
  const PortfolioShellPage({
    super.key,
    this.activeProjectSlug,
    this.detailChild,
    this.stageRenderer,
  });

  /// 当前激活的项目详情路由参数 `slug`；为 `null` 时展示 4 专栏杂志面板。
  final String? activeProjectSlug;

  /// `ShellRoute` 注入的子路由页面（`/projects/:slug` 时为 `ScopedProjectDetailView`）。
  final Widget? detailChild;

  /// 可选的自定义 3D 舞台渲染实现（便于单测或切换不同 3D 渲染引擎，体现双引擎解耦）。
  final AvatarStageRenderer? stageRenderer;

  /// 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），确保正确实现
  /// `StatefulWidget.createState` 并绑定持有滚轮控制器与 Ticker 的状态类 `_PortfolioShellPageState`。
  @override
  State<PortfolioShellPage> createState() => _PortfolioShellPageState();
}

/// 持久化外壳状态类：混入 `SingleTickerProviderStateMixin` 为 `NarrativeScrollController` 提供帧同步 `Ticker`。
class _PortfolioShellPageState extends State<PortfolioShellPage>
    with SingleTickerProviderStateMixin {
  late final NarrativeScrollController _scrollController;
  Offset _pointerOffset = Offset.zero;
  bool _innerScrollHovered = false;
  int _mobilePanelTab = 0;

  // 【注解】`@override`：覆写 `State.initState`，根据是否直链进入项目详情初始化叙事进度并挂载 Ticker
  @override
  void initState() {
    super.initState();
    final initialProgress = widget.activeProjectSlug != null
        ? NarrativeChapter.projects.targetProgress
        : NarrativeScrollController.minProgress;
    _scrollController = NarrativeScrollController(
      initialProgress: initialProgress,
    );
    _scrollController.attach(this);
    _syncScrollLock();
  }

  // 【注解】`@override`：覆写 `State.didUpdateWidget`，在 `ShellRoute` 切换 `activeProjectSlug` 时自动推入面板并同步滚轮锁
  @override
  void didUpdateWidget(covariant PortfolioShellPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.activeProjectSlug != oldWidget.activeProjectSlug) {
      if (widget.activeProjectSlug != null &&
          _scrollController.dockProgress < 0.98) {
        _scrollController.animateToChapter(NarrativeChapter.projects);
      }
      _syncScrollLock();
    }
  }

  // 【注解】`@override`：覆写 `State.dispose`，释放叙事滚轮控制器及其持有的动画 Ticker 防止内存泄漏
  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  /// 同步主叙事滚轮锁：当处于项目详情页或鼠标悬停在留言/聊天内滚区域时，锁定外层 3D 滚轮主轴。
  void _syncScrollLock() {
    _scrollController.lockScroll =
        widget.activeProjectSlug != null || _innerScrollHovered;
  }

  /// 接收子专栏（留言墙 / AI 对话流）的鼠标悬停状态变化，动态启停外层滚轮锁。
  void _handleInnerScrollHover(bool hovered) {
    if (_innerScrollHovered == hovered) return;
    _innerScrollHovered = hovered;
    _syncScrollLock();
  }

  /// 顶栏章节点击处理：若在项目详情页先退回 `/`，同步移动端 Tab 索引，再平滑滑行（Animated Scrub Jump）至目标章节。
  void _handleChapterSelected(NarrativeChapter chapter) {
    if (widget.activeProjectSlug != null) {
      context.go('/');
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

    // 通过 Animated Scrub Jump 连续播完中间全部 3D 帧，而非生硬瞬间跳转
    _scrollController.animateToChapter(chapter);
  }

  /// 点击项目卡片后通过 `go_router` 切入局域详情路由 `/projects/:slug`（左侧 3D 舞台保持常驻）。
  void _openProjectDetail(ProjectDto project) {
    context.go('/projects/${project.slug}');
  }

  /// 点击顶栏 GitHub 胶囊：复制仓库地址到剪贴板并弹出悬浮轻提示。
  void _handleGithubTap(ProfileDto profile) {
    final url = profile.githubUrl ?? 'https://github.com/eneisyou/flsp';
    Clipboard.setData(ClipboardData(text: url));
    // 【Widget】SnackBar（官方底部轻提示条）
    // - 原理：交由顶层 `ScaffoldMessenger` 调度入队显示并在数秒后自动淡出，`floating` 模式使其悬浮于底边之上更契合暗色电影风。
    // - 选型对比：[规范] 用于非阻塞操作回执，避免像 `AlertDialog` 那样粗暴打断用户阅读。
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        // 【Widget】Text（官方文本渲染组件）：负责以主题默认字号/颜色绘制复制成功提示文案
        content: Text('已复制 GitHub 仓库地址：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  // 【注解】`@override`：覆写 `State.build`，组合三大 Bloc 消费层、`ListenableBuilder` 与 5 层 `Stack` 视口
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MediaQuery（官方视口指标 InheritedModel）
    // - 原理：使用 Flutter 3.10+ 推荐的 `MediaQuery.sizeOf(context)` 仅订阅视口尺寸切片，
    //   避免传统 `MediaQuery.of(context).size` 在软键盘弹出或亮度变化时引发不必要的全树重建。[规范]
    final size = MediaQuery.sizeOf(context);
    final isMobile = context.isMobileViewport;
    // 【Widget】InteractiveStylizedAvatarStage（自定义 `fl_pkg_widget` 3D 风格化人物舞台）
    // - 原理：实现 `AvatarStageRenderer` 抽象契约，基于 `CustomPainter` + 鼠标视差 + 滚轮进度渲染永不卸载的 3D 舞台。
    final renderer =
        widget.stageRenderer ??
        InteractiveStylizedAvatarStage(compactMobileDock: isMobile);

    // 【Widget】Scaffold（Flutter 官方 Material 页面脚手架）
    // - 原理：提供标准视觉底板（`backgroundColor`）、`ScaffoldMessenger` 宿主（供 `SnackBar` 挂载）与安全区协调。
    // - 取舍：[规范] 本页采用沉浸式全视口自定义导航（`FloatingCapsuleNavbar`），因此不配置原生 `appBar`，直接由 `body` 占满全屏。
    return Scaffold(
      backgroundColor: tokens.obsidian,
      // 【Widget】BlocListener<ResumeBloc, ResumeState>（flutter_bloc 副作用监听组件 · 四件套 #1）
      // - 原理：仅订阅状态流并执行一次性副作用（日志、Toast、导航），**绝不调用 `builder` 重建子树**；
      //   配合 `listenWhen` 精准过滤“首次切入离线演示模式”的边沿跳变。
      // - 选型对比：[规范] 纯副作用必须用 `BlocListener`，避免把它塞进 `BlocBuilder` 导致每次 rebuild 重复触发。
      body: BlocListener<ResumeBloc, ResumeState>(
        listenWhen: (prev, curr) =>
            curr is ResumeLoaded &&
            curr.usingDemoFallback &&
            !(prev is ResumeLoaded && prev.usingDemoFallback),
        listener: (context, state) {
          debugPrint('[flsp] 后端微服务未连接，已优雅切换至本地 DemoResumeData 离线演示模式');
        },
        // 【Widget】child（`BlocListener.child`）：受监听包裹的主界面子树，监听触发时不会重建此子树
        // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（flutter_bloc 状态渲染组件 · 四件套 #2）
        // - 原理：订阅 `ResumeBloc` 状态变更并重绘子树；配合 Dart 3 模式匹配 `switch` 从 `ResumeLoaded` 解构数据，
        //   加载中或初始态先行渲染 `DemoResumeData.bundle` 保证首屏零白屏。
        child: BlocBuilder<ResumeBloc, ResumeState>(
          builder: (context, resumeState) {
            final bundle = switch (resumeState) {
              ResumeLoaded(:final bundle) => bundle,
              _ => DemoResumeData.bundle,
            };
            final selectedSkillCategory = switch (resumeState) {
              ResumeLoaded(:final selectedCategory) => selectedCategory,
              _ => null,
            };
            final cameraPresets = bundle.experiences
                .map((e) => e.cameraPreset)
                .toList(growable: false);

            // 【Widget】BlocSelector<TwinChatBloc, TwinChatState, bool>（flutter_bloc 精准切片订阅组件 · 四件套 #3）
            // - 原理：通过 `selector` 仅抽取 `state.isSpeaking` 单个布尔值，借助 `==` 比对过滤无关变化；
            //   仅当 AI 开始/结束思考时才重建内层 3D 舞台，聊天气泡新增 100 条也不会引发外层 Shell 重绘！
            // - 选型对比：[规范] 跨区共享单个字段时优先 `BlocSelector` 而非全量 `BlocBuilder`，极大降低重绘范围。
            return BlocSelector<TwinChatBloc, TwinChatState, bool>(
              selector: (state) => state.isSpeaking,
              builder: (context, isTwinSpeaking) {
                // 【Widget】ListenableBuilder（Flutter 3.10+ 官方轻量局部监听组件）
                // - 原理：直接监听 `ChangeNotifier`（`_scrollController`），每帧阻尼进度更新仅触发此 builder 重绘，
                //   不向上波及外层 Bloc 树；用于驱动 60/120Hz 叙事透明度与面板位移。
                // - 选型对比：[规范] 取代旧版把 `AnimatedBuilder` 误用于 `ChangeNotifier` 的写法，语义更清晰。
                return ListenableBuilder(
                  listenable: _scrollController,
                  builder: (context, _) {
                    final progress = _scrollController.masterProgress;
                    final introOpacity =
                        (1.0 - _scrollController.introFadeProgress).clamp(
                          0.0,
                          1.0,
                        );
                    final orbitProgress = _scrollController.orbitProgress;
                    final dockProgress = _scrollController.dockProgress;
                    final panelProgress = _scrollController.panelProgress;

                    // Stage 2 时间线在 0.22 淡入、Stage 3 停靠过半（dockProgress > 0.55）前淡出，与 3D 镜距无缝咬合
                    final timelineIn = ((progress - 0.22) / 0.16).clamp(
                      0.0,
                      1.0,
                    );
                    final timelineOut = (1.0 - (dockProgress / 0.55)).clamp(
                      0.0,
                      1.0,
                    );
                    final timelineVisibility = timelineIn * timelineOut;

                    final stageState = AvatarStageState(
                      orbitProgress: orbitProgress,
                      dockProgress: dockProgress,
                      cameraPreset: _scrollController.activeCameraPreset(
                        cameraPresets,
                      ),
                      pointerOffset: _pointerOffset,
                      isSpeaking: isTwinSpeaking,
                    );

                    // 【Widget】ScrollytellingViewport（自定义 `fl_pkg_widget` 全视口手势/滚轮捕获容器）
                    // - 原理：统一拦截桌面端鼠标滚轮、移动端垂直拖拽与鼠标归一化坐标，
                    //   在 `lockScroll == false` 时将滚轮增量转为叙事主轴正倒放进度。
                    return ScrollytellingViewport(
                      lockScroll: _scrollController.lockScroll,
                      onScrollDelta: _scrollController.handleScrollDelta,
                      onPointerNormalized: (offset) {
                        // 死区阈值过滤微小抖动，避免鼠标静止或极微偏移时高频 setState 浪费帧预算
                        if ((offset - _pointerOffset).distanceSquared >
                            0.0004) {
                          setState(() => _pointerOffset = offset);
                        }
                      },
                      // 【Widget】child（`ScrollytellingViewport.child`）：被手势层包裹的 5 层 Z 轴叠层舞台
                      // 【Widget】Stack（Flutter 官方 Z 轴层叠布局容器）
                      // - 原理：`StackFit.expand` 强制所有非 `Positioned` 子层铺满全视口，按 `children` 数组顺序
                      //   自底向上叠加：3D 舞台 -> Stage 1 开场文案 -> Stage 2 履历线 -> Stage 4 滑动面板 -> 顶栏胶囊。
                      // - 选型对比：[强制] 多阶段透明淡入淡出与悬浮导航必须用 `Stack` 控制图层深度（Z-index）。
                      child: Stack(
                        fit: StackFit.expand,
                        // 【Widget】children（`Stack.children`）：按从底到顶的渲染层级排列 5 大视觉层
                        children: <Widget>[
                          // 1. 最底层：永不卸载的双引擎解耦 3D 舞台（渲染 `AvatarStage` 视口）
                          renderer.buildStage(context, stageState),

                          // 2. Stage 1：底部居中无卡片大标题与两行简介（随滚轮平滑淡出，近乎全透明时从树移除省去绘制）
                          if (introOpacity > 0.01)
                            // 【Widget】_Stage1IntroOverlay（本页私有开场覆盖层）：渲染大字标题、标语与下拉引导
                            _Stage1IntroOverlay(
                              profile: bundle.profile,
                              opacity: introOpacity,
                              onExploreTap: () => _scrollController
                                  .animateToChapter(NarrativeChapter.resume),
                            ),

                          // 3. Stage 2：右侧无卡片悬浮 Résumé 时间线（随 orbitProgress 逐条高亮）
                          // 【Widget】ResumeTimelineOverlay（自定义 `fl_pkg_widget` 悬浮履历时间线组件）
                          // - 原理：根据 `orbitProgress` 映射当前高亮履历节点，随 `visibility` 淡入淡出且不遮挡 3D 人物主体。
                          ResumeTimelineOverlay(
                            experiences: bundle.experiences,
                            orbitProgress: orbitProgress,
                            visibility: timelineVisibility,
                          ),

                          // 4. Stage 4：右侧 72%（移动端底部 70%）黑·青·橙渐变杂志滑动面板（停靠进度 > 0.01 时才挂载）
                          if (dockProgress > 0.01)
                            _buildSlidingPanel(
                              context: context,
                              viewportSize: size,
                              isMobile: isMobile,
                              dockProgress: dockProgress,
                              panelProgress: panelProgress,
                              bundle: bundle,
                              selectedSkillCategory: selectedSkillCategory,
                            ),

                          // 5. 最顶层：全站常驻悬浮胶囊横 Bar（点击任意章节触发 Animated Scrub Jump）
                          // 【Widget】Positioned（官方 `Stack` 绝对定位组件）
                          // - 原理：仅能作为 `Stack` 直接子元素使用，通过 `top/left/right: 0` 将顶栏钉在视口最上方通栏。
                          Positioned(
                            top: 0,
                            left: 0,
                            right: 0,
                            // 【Widget】child（`Positioned.child`）：悬浮于全站顶端的胶囊导航条
                            // 【Widget】FloatingCapsuleNavbar（自定义 `fl_pkg_widget` 悬浮毛玻璃胶囊导航栏）
                            // - 原理：实时高亮当前章节（处于详情路由时强制点亮「01 项目」），响应章节跳转与 GitHub 复制。
                            child: FloatingCapsuleNavbar(
                              activeChapter: widget.activeProjectSlug != null
                                  ? NarrativeChapter.projects
                                  : _scrollController.activeChapter,
                              brandName: bundle.profile.fullName.toLowerCase(),
                              onChapterSelected: _handleChapterSelected,
                              onGithubTap: () =>
                                  _handleGithubTap(bundle.profile),
                            ),
                          ),
                        ],
                      ),
                    );
                  },
                );
              },
            );
          },
        ),
      ),
    );
  }

  /// 构建 Stage 4 滑动杂志面板：统一封装 `AnimatedSwitcher`（专栏 <-> 详情）与桌面/移动双态滑入位移。
  Widget _buildSlidingPanel({
    required BuildContext context,
    required Size viewportSize,
    required bool isMobile,
    required double dockProgress,
    required double panelProgress,
    required ResumeBundleDto bundle,
    required String? selectedSkillCategory,
  }) {
    final tokens = context.flspTokens;
    final slideCurve = Curves.easeOutCubic.transform(dockProgress);

    // 【Widget】AnimatedSwitcher（Flutter 官方子组件切换交叉淡变容器）
    // - 原理：对比新旧 `child.key`，一旦变化即以 280ms 淡出旧子树、淡入新子树，
    //   承接 `NoTransitionPage` 关闭路由转场后的精细局部过渡动画。
    // - 强制要求：[强制] 新旧分支必须持有不同 `Key`（此处用 `KeyedSubtree` + `ValueKey`），否则 Flutter 会复原组件而不播放动画！
    final panelContent = AnimatedSwitcher(
      duration: const Duration(milliseconds: 280),
      switchInCurve: Curves.easeOutCubic,
      switchOutCurve: Curves.easeInCubic,
      // 【Widget】child（`AnimatedSwitcher.child`）：按 `detailChild` 是否存在原地切换“项目详情”与“4 专栏视图”
      child: widget.detailChild != null
          // 【Widget】KeyedSubtree（Flutter 官方无额外布局开销的 Key 包装器）
          // - 原理：纯粹为任意子 Widget 附加稳定 `ValueKey`，避免套多余的 `Container` 影响约束传递。[规范]
          ? KeyedSubtree(
              key: ValueKey<String>('detail-${widget.activeProjectSlug}'),
              child: widget.detailChild!,
            )
          // 【Widget】KeyedSubtree：为 4 专栏主内容区赋予固定 Key，确保从详情页退回 `/` 时触发平滑交叉淡入
          : KeyedSubtree(
              key: const ValueKey<String>('editorial-columns'),
              child: isMobile
                  ? _buildMobileTabbedColumns(
                      bundle: bundle,
                      selectedSkillCategory: selectedSkillCategory,
                    )
                  : _buildDesktopHorizontalColumns(
                      bundle: bundle,
                      selectedSkillCategory: selectedSkillCategory,
                      panelProgress: panelProgress,
                    ),
            ),
    );

    if (isMobile) {
      final sheetHeight = viewportSize.height * 0.70;
      final translateY = (1.0 - slideCurve) * sheetHeight;

      // 【Widget】Positioned：移动端将杂志抽屉锚定在屏幕底部，占视口 70% 高度（上方 30% 保留 3D 舞台）
      return Positioned(
        left: 0,
        right: 0,
        bottom: 0,
        height: sheetHeight,
        // 【Widget】Transform.translate（Flutter 官方 GPU 合成层平移组件）
        // - 原理：在绘制/合成阶段直接施加二维平移矩阵，**不触发布局（Layout）重算**，
        //   驱动 60/120Hz 面板滑入滑出极其丝滑。
        // - 选型对比：[规范] 高频帧动画位移优先用 `Transform.translate` 而非每帧修改 `Positioned.bottom`（会引发重排）。
        child: Transform.translate(
          offset: Offset(0, translateY),
          // 【Widget】_EditorialPanelBackdrop（本页私有面板背景层）：绘制渐变底色、顶部圆角边框与青橙环境光晕
          child: _EditorialPanelBackdrop(
            borderTop: true,
            tokens: tokens,
            child: panelContent,
          ),
        ),
      );
    }

    // 桌面端：左侧 28% 持久化 3D 视口 + 右侧 72% 杂志面板从右向左滑入
    final panelWidth = viewportSize.width * 0.72;
    final translateX = (1.0 - slideCurve) * panelWidth;

    // 【Widget】Positioned：桌面端将杂志面板钉在右侧，占据 72% 视口宽度与 100% 视口高度
    return Positioned(
      top: 0,
      bottom: 0,
      right: 0,
      width: panelWidth,
      // 【Widget】Transform.translate：通过合成层 X 轴平移实现桌面端面板从右侧边缘零重排滑入
      child: Transform.translate(
        offset: Offset(translateX, 0),
        // 【Widget】_EditorialPanelBackdrop：桌面端采用左侧青色发光分隔线与青橙径向光晕承托 4 专栏
        child: _EditorialPanelBackdrop(
          borderTop: false,
          tokens: tokens,
          child: panelContent,
        ),
      ),
    );
  }

  /// 构建桌面端水平 4 专栏长卷：将纵向滚轮进度 `panelProgress` 映射为横向丝滑视差平移。
  Widget _buildDesktopHorizontalColumns({
    required ResumeBundleDto bundle,
    required String? selectedSkillCategory,
    required double panelProgress,
  }) {
    // 【Widget】LayoutBuilder（Flutter 官方父级约束感知构建器）
    // - 原理：在布局阶段拿到右侧面板实际可用 `BoxConstraints`（而非全局屏幕宽度），
    //   据此按 `panelWidth * 0.78` 动态计算单栏宽与 4 栏总长，确保缩放浏览器窗口时横移边界永远精准。[规范]
    return LayoutBuilder(
      builder: (context, constraints) {
        final panelWidth = constraints.maxWidth;
        final columnWidth = panelWidth < 520
            ? panelWidth
            : (panelWidth * 0.78).clamp(460.0, 680.0);
        final totalWidth = columnWidth * 4;
        final maxOffset = math.max(0.0, totalWidth - panelWidth);
        final scrollOffset = panelProgress.clamp(0.0, 1.0) * maxOffset;

        // 【Widget】ClipRect（Flutter 官方矩形裁剪组件）
        // - 原理：严格裁切超出右侧 72% 面板边界的横向长卷像素，防止向左滚出的专栏穿透覆盖到左侧 28% 的 3D 舞台。[强制]
        return ClipRect(
          // 【Widget】OverflowBox（Flutter 官方约束放宽容器）
          // - 原理：允许子元素 `Row` 获得大于父容器 `panelWidth` 的 `totalWidth`（4 栏总宽），
          //   突破 Flutter 默认“子不能大于父”的盒约束，从而免去 `SingleChildScrollView` 避免与外层滚轮争抢手势。[取舍]
          child: OverflowBox(
            alignment: Alignment.centerLeft,
            minWidth: totalWidth,
            maxWidth: totalWidth,
            minHeight: constraints.maxHeight,
            maxHeight: constraints.maxHeight,
            // 【Widget】Transform.translate：按 `-scrollOffset` 将 4 栏横卷平滑左移，实现“纵向滚轮驱动横向翻阅”
            child: Transform.translate(
              offset: Offset(-scrollOffset, 0),
              // 【Widget】Row（Flutter 官方水平线性布局组件）
              // - 原理：`CrossAxisAlignment.stretch` 令 4 个专栏等高撑满面板纵轴，沿水平主轴依次排布。
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                // 【Widget】children（`Row.children`）：依次横向排布 01 项目、02 技术栈、03 访客邀约、04 AI 分身四栏
                children: <Widget>[
                  // 【Widget】SizedBox（官方定尺寸约束盒）：锁定第 1 栏精确宽度 `columnWidth`
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】ProjectsColumnView（自定义专栏组件）：Stage 4 第 1 栏「01 精选项目」
                    child: ProjectsColumnView(
                      projects: bundle.projects,
                      onProjectSelected: _openProjectDetail,
                    ),
                  ),
                  // 【Widget】SizedBox：锁定第 2 栏宽度 `columnWidth`
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】SkillsColumnView（自定义专栏组件）：Stage 4 第 2 栏「02 技术栈与架构」
                    child: SkillsColumnView(
                      skills: bundle.skills,
                      selectedCategory: selectedSkillCategory,
                      onCategoryChanged: (cat) => context
                          .read<ResumeBloc>()
                          .add(ResumeEvent.skillFilterChanged(cat)),
                    ),
                  ),
                  // 【Widget】SizedBox：锁定第 3 栏宽度 `columnWidth`
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】VisitorColumnView（自定义专栏组件）：Stage 4 第 3 栏「03 访客留言与邀约」
                    child: VisitorColumnView(
                      onInnerScrollHoverChanged: _handleInnerScrollHover,
                    ),
                  ),
                  // 【Widget】SizedBox：锁定第 4 栏宽度 `columnWidth`
                  SizedBox(
                    width: columnWidth,
                    // 【Widget】TwinChatColumnView（自定义专栏组件）：Stage 4 第 4 栏「04 AI 数字分身」
                    child: TwinChatColumnView(
                      onInnerScrollHoverChanged: _handleInnerScrollHover,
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

  /// 构建移动端底部抽屉的 4 标签页切换布局（小屏下用胶囊分段栏替代横卷，提升触控易用性）。
  Widget _buildMobileTabbedColumns({
    required ResumeBundleDto bundle,
    required String? selectedSkillCategory,
  }) {
    final tokens = context.flspTokens;
    const labels = <String>['01 项目', '02 技能', '03 邀约', '04 分身'];

    // 【Widget】Column（Flutter 官方垂直线性布局组件）
    // - 原理：沿纵轴自上而下排布“顶部分段胶囊栏”与“撑满剩余高度的激活专栏内容区”。
    return Column(
      // 【Widget】children（`Column.children`）：上部固定高度标签行 + 下部 `Expanded` 专栏主体
      children: <Widget>[
        // 【Widget】Padding（官方单子内边距容器）：为移动端 4 个分段胶囊预留四周呼吸间距
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 14, 16, 6),
          // 【Widget】Row：将 4 个分段标签横向等分排布在同一行
          child: Row(
            children: <Widget>[
              for (var i = 0; i < labels.length; i++)
                // 【Widget】Expanded（Flutter 官方弹性撑满子项，仅用于 `Row`/`Column`/`Flex` 内）
                // - 原理：为 4 个胶囊分配相等 `flex: 1` 权重，强制按父行宽度 4 等分并防止窄屏下水平溢出。[规范]
                Expanded(
                  // 【Widget】GestureDetector（官方通用手势识别器）
                  // - 原理：捕获点击事件切换 `_mobilePanelTab`；相比 `InkWell` 不依赖 `Material` 祖先且不产生默认水波纹，更贴合定制胶囊动效。[取舍]
                  child: GestureDetector(
                    onTap: () => setState(() => _mobilePanelTab = i),
                    // 【Widget】AnimatedContainer（Flutter 官方隐式动画装饰容器）
                    // - 原理：当选中态切换导致 `gradient`/`color` 变化时，自动在 200ms 内平滑插值过渡，无需手写 `AnimationController`。[规范]
                    child: AnimatedContainer(
                      duration: const Duration(milliseconds: 200),
                      margin: const EdgeInsets.symmetric(horizontal: 3),
                      padding: const EdgeInsets.symmetric(vertical: 7),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient:
                            _mobilePanelTab == i ? tokens.topBarCtaGradient : null,
                        color: _mobilePanelTab == i
                            ? null
                            : tokens.panelCardSurface,
                      ),
                      // 【Widget】Text：居中绘制分段胶囊文案，选中态切换为深黑高对比文字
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
        // 【Widget】Expanded：撑满抽屉扣除顶部胶囊行后的全部剩余垂直空间，使内部 `ListView` 获得有界高度约束
        Expanded(
          // 【Widget】child（`Expanded.child`）：通过 Dart 3 `switch` 表达式按 `_mobilePanelTab` 渲染对应单一专栏（关闭右侧分割线）
          child: switch (_mobilePanelTab) {
            0 => ProjectsColumnView(
                projects: bundle.projects,
                onProjectSelected: _openProjectDetail,
                showRightDivider: false,
              ),
            1 => SkillsColumnView(
                skills: bundle.skills,
                selectedCategory: selectedSkillCategory,
                onCategoryChanged: (cat) => context
                    .read<ResumeBloc>()
                    .add(ResumeEvent.skillFilterChanged(cat)),
                showRightDivider: false,
              ),
            2 => VisitorColumnView(
                onInnerScrollHoverChanged: _handleInnerScrollHover,
                showRightDivider: false,
              ),
            _ => TwinChatColumnView(
                onInnerScrollHoverChanged: _handleInnerScrollHover,
              ),
          },
        ),
      ],
    );
  }
}

/// Stage 1 底部无卡片电影风开场文案层（随滚轮前段平滑淡出）。
class _Stage1IntroOverlay extends StatelessWidget {
  const _Stage1IntroOverlay({
    required this.profile,
    required this.opacity,
    required this.onExploreTap,
  });

  final ProfileDto profile;
  final double opacity;
  final VoidCallback onExploreTap;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建受透明度与指针透传控制的底部开场标题区
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】IgnorePointer（Flutter 官方命中测试拦截开关）
    // - 原理：当 `opacity < 0.2`（接近淡出完成）时令本层透明不拦截鼠标/触摸事件，防止隐形残影挡住下层交互。[规范]
    return IgnorePointer(
      ignoring: opacity < 0.2,
      // 【Widget】Opacity（官方实时透明度图层组件）
      // - 原理：将滚轮派生的连续浮点 `opacity` 实时应用到整块开场文字；因驱动源是外部逐帧 `ListenableBuilder`，
      //   直接用 `Opacity` 而非 `AnimatedOpacity`，避免两套动画插值打架。[取舍]
      child: Opacity(
        opacity: opacity,
        // 【Widget】Align（官方单子对齐定位组件）
        // - 原理：在不引入 `Stack` 二次嵌套的前提下，将开场文案精准锚定在视口底部水平居中位置。
        child: Align(
          alignment: Alignment.bottomCenter,
          // 【Widget】Padding：为底部开场文案留出左右安全边距与底部呼吸留白（区分移动/桌面端）
          child: Padding(
            padding: EdgeInsets.fromLTRB(
              24,
              0,
              24,
              isMobile ? 34 : 52,
            ),
            // 【Widget】ConstrainedBox（官方额外盒约束注入组件）
            // - 原理：限制 `maxWidth: 680`，避免超宽屏下简介文字横跨整屏导致阅读疲劳。[规范]
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 680),
              // 【Widget】Column：`MainAxisSize.min` 仅包裹文案内容自然高度，防止反向撑满整个视口
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Text：大号斜体衬线品牌标题（`About Eneisyou`）
                  Text(
                    'About ${profile.fullName}',
                    textAlign: TextAlign.center,
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 40 : 58,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox：标题与等宽副标语之间的 12px 垂直间距
                  const SizedBox(height: 12),
                  // 【Widget】Text：科技青等宽职业定位副标题
                  Text(
                    profile.headline,
                    textAlign: TextAlign.center,
                    style: tokens.monoStyle(
                      fontSize: isMobile ? 11.5 : 13,
                      color: tokens.accentCyan,
                      letterSpacing: 0.9,
                    ),
                  ),
                  // 【Widget】SizedBox：副标语与两行个人简介之间的 8px 垂直间距
                  const SizedBox(height: 8),
                  // 【Widget】Text：限 2 行省略显示的个人简介，保持电影首屏视觉克制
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
                  // 【Widget】SizedBox：简介与底部滚轮引导按钮之间的 18px 间距
                  const SizedBox(height: 18),
                  // 【Widget】MouseRegion（Flutter 官方桌面/Web 指针悬停感知组件）
                  // - 原理：将鼠标悬停光标切换为手型 `SystemMouseCursors.click`，弥补 `GestureDetector` 在 Web 端默认不变光标的缺憾。[规范]
                  MouseRegion(
                    cursor: SystemMouseCursors.click,
                    // 【Widget】GestureDetector：点击引导语直接触发 `animateToChapter(NarrativeChapter.resume)` 推进至 Stage 2
                    child: GestureDetector(
                      onTap: onExploreTap,
                      // 【Widget】Row：`MainAxisSize.min` 紧包“提示文字 + 向下双箭头图标”使其在父 `Column` 中自然居中
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Text：滚轮叙事引导提示语
                          Text(
                            '向下滚动开启 3D 叙事旅程',
                            style: tokens.monoStyle(
                              fontSize: 11.5,
                              color: tokens.textSecondary,
                            ),
                          ),
                          // 【Widget】SizedBox：文字与图标之间的 6px 水平间隔
                          const SizedBox(width: 6),
                          // 【Widget】Icon（官方矢量图标组件）：绘制暖橙色向下双箭头强化滚动手势暗示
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

/// Stage 4 杂志滑动面板专属背景外壳：统一铺设深海黑青渐变底、发光分隔边与双角青橙径向光晕。
class _EditorialPanelBackdrop extends StatelessWidget {
  const _EditorialPanelBackdrop({
    required this.borderTop,
    required this.tokens,
    required this.child,
  });

  final bool borderTop;
  final FlspThemeTokens tokens;
  final Widget child;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，组装渐变外框与双层环境光叠层
  @override
  Widget build(BuildContext context) {
    // 【Widget】Container（Flutter 官方多功能组合装饰盒）
    // - 原理：同时聚合渐变底色、条件圆角（移动端顶部圆角）、单边青色分隔线与方向性深色投影，
    //   在需要多重视觉修饰的壳层上比手拼多个单功能组件更简洁。[取舍]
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
      // 【Widget】child（`Container.child`）：用 `Stack` 把两层环境径向光晕铺在真实内容 `child` 背后
      // 【Widget】Stack：铺满面板区域，自底向上叠加右下暖橙光晕、左上冷青光晕与最上层交互内容
      child: Stack(
        fit: StackFit.expand,
        children: <Widget>[
          // 【Widget】IgnorePointer：确保纯装饰性的右下暖橙径向光晕绝不拦截点击与滚轮事件
          IgnorePointer(
            // 【Widget】DecoratedBox（Flutter 官方纯绘制装饰盒）
            // - 原理：仅绘制 `BoxDecoration`，不附带 `Container` 的 `Padding/Align/ConstrainedBox` 判断开销，
            //   是铺设纯背景渐变/光晕的最轻量选择。[规范]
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
          // 【Widget】IgnorePointer：确保左上冷青径向光晕完全透传交互事件
          IgnorePointer(
            // 【Widget】DecoratedBox：在面板左上方绘制低饱和冷青氛围光斑，呼应左侧 3D 舞台色调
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
          // 真实交互内容层（4 专栏或局域项目详情）
          child,
        ],
      ),
    );
  }
}
