// =============================================================================
// 【文件定位】右侧面板局域项目深度详情共享视图（fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享详情视图（views/）。
// - 【作用与原理】
//   本组件专门渲染在 Stage 4 右侧 72% 杂志面板（移动端底部 70% 面板）内部，保持左侧 28% 的 3D 舞台持续常驻，
//   依次展示单个作品集项目的返回链接、标题与点赞按钮、青橙交替技术栈标签、架构亮点展板、工程决策玻璃长文卡片，
//   以及 Live Demo / GitHub 复制和「问问 AI 分身」一键追问按钮组。
//   本组件不依赖任何状态管理或路由库，三套前端应用既可以通过 `go_router` 的 `ShellRoute` 把它作为
//   `PortfolioShellView.detailOverlay` 传入，也可以仅传入 `activeProjectSlug` 由 `PortfolioShellView` 自动挂载。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：
//     - `fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（当外部未传 `detailOverlay` 但传了 `activeProjectSlug` 时自动渲染）；
//     - `fl_app_client_bloc/lib/pages/portfolio_shell_page.dart`、`fl_app_client_cubit/lib/pages/portfolio_shell_page.dart`、
//       `fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart`（各自的 `/projects/:slug` 子路由页面直接实例化本组件）；
//   * 数据模型：`da_pkg_common/lib/src/model/resume_models.dart`（`ProjectDto`、`ProjectLikeStatsDto`）与
//     `da_pkg_common/lib/src/local/demo_resume_data.dart`（`DemoResumeData.projects` 兜底演示项）；
//   * 复用基础组件：`ResponsiveContainer`、`FadeSlideEntrance`、`GlassCard`、`FlspTestKeys`、`FlspThemeTokens`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart` 及三套应用的 `test/widget_test.dart` 与 `integration_test/app_e2e_test.dart`。
// - 【数据流向】
//   单个 `ProjectDto` 与点赞统计向下流入本组件渲染；点击返回、点赞或一键追问 AI 分身时通过回调回传给外层路由层与状态层。
// =============================================================================

// 引入纯 Dart 数据包，使用 `ProjectDto`、`ProjectLikeStatsDto` 与兜底演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Flutter 系统服务库，仅用于调用 `Clipboard.setData` 复制 Live Demo / GitHub 链接到系统剪贴板。
import 'package:flutter/services.dart';
// 引入 Material 3 组件库，提供 `SingleChildScrollView`、`ScaffoldMessenger`、`SnackBar`、`Wrap`、`MouseRegion` 与 `GestureDetector`。
import 'package:material_ui/material_ui.dart';

// 引入同包显式入场动效组件 `FadeSlideEntrance`，为整页详情内容附加 340ms 淡入上浮入场过渡。
import '../animation/fade_slide_entrance.dart';
// 引入同包磨砂玻璃卡片 `GlassCard`，承载「工程设计与关键决策」长文板块。
import '../components/glass_card.dart';
// 引入同包最大阅读宽度容器 `ResponsiveContainer`，将详情正文最宽封顶在 820px 并水平居中。
import '../layout/responsive_container.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，为返回链接、详情点赞按钮和追问 AI 按钮挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，读取 `context.flspTokens` 与 `context.isMobileViewport`。
import '../theme/flsp_theme.dart';

// 【分区】右侧局域项目深度详情主视图

/// 局域项目深度详情纯展示视图，用来呈现单个作品集项目的架构亮点、工程决策长文与互动按钮组。
class ScopedProjectDetailView extends StatelessWidget {
  /// 创建项目深度详情视图，接收已解析的项目数据、互动统计、点赞状态以及操作回调。
  const ScopedProjectDetailView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 当前要展示的项目完整数据，通常由 `resolveProject(slug, projects)` 从 `ResumeBundleDto.projects` 解析而来。
    required this.project,
    // 当前项目的点赞数与浏览量实时统计，来自外层 `projectStats[project.slug]`，尚未拉取时可传 `null`。
    this.stats,
    // 当前会话是否已为该项目点过赞（默认 `false`），来自外层 `likedSlugs.contains(project.slug)`。
    this.isLiked = false,
    // 点击顶部「返回 01 精选项目」时的回调，由外层 `PortfolioShellView` 或子路由页执行返回四专栏列表。
    required this.onBack,
    // 点击右上角点赞按钮时的回调，由外层状态层执行乐观点赞与后端同步。
    required this.onLikeProject,
    // 可选的一键向 AI 数字分身追问回调；非空时在底部操作按钮组渲染「问问 AI 分身」按钮。
    this.onAskTwinAboutProject,
  });

  /// 当前要展示的项目完整数据（标题、副标题、摘要、详细正文、技术栈及外链地址）。
  final ProjectDto project;

  /// 当前项目的点赞数与浏览量实时统计，暂未拉取到时可传 `null`。
  final ProjectLikeStatsDto? stats;

  /// 当前访客是否已在本会话为该项目点过赞，用来切换右上角点赞按钮的高亮样式。
  final bool isLiked;

  /// 点击顶部「返回 01 精选项目」时触发的回调，通知外层退回四专栏列表。
  final VoidCallback onBack;

  /// 点击右上角点赞按钮时触发的回调，交由外层执行乐观点赞和后端同步。
  final VoidCallback onLikeProject;

  /// 可选的一键向 AI 数字分身追问回调；非空时会在底部按钮组额外显示追问按钮。
  final VoidCallback? onAskTwinAboutProject;

  /// 按 `slug` 查找对应项目的通用辅助方法（被 `PortfolioShellView` 与三套客户端应用的 `portfolio_shell_page.dart` 共用）：
  /// 优先在当前实时项目列表中精确匹配，未命中时回退到列表首项，列表为空时兜底返回 `DemoResumeData.projects.first`，保证永不报空。
  static ProjectDto resolveProject(
    // 待查找的项目 URL 标识（如路由参数 `/projects/:slug` 中的 `'flsp-monorepo'`）。
    String slug,
    // 当前已加载的项目列表，通常来自 `ResumeBundleDto.projects`。
    List<ProjectDto> projects,
  ) {
    for (final item in projects) {
      if (item.slug == slug) return item;
    }
    if (projects.isNotEmpty) return projects.first;
    return DemoResumeData.projects.first;
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，构建可独立垂直滚动、限制最大阅读宽度并带淡入上浮动画的详情页；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色、视口断点及向上查找 `ScaffoldMessenger` 展示复制提示条。
    BuildContext context,
  ) {
    // 读取全站黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 判断是否为移动端窄屏（`< 768px`），以收紧顶部避让留白与标题字号。
    final isMobile = context.isMobileViewport;

    // 【Widget】SingleChildScrollView（Flutter 官方单子垂直滚动视口）：详情页由固定几个图文板块组成，
    // 包在单个可滚动视口内再套 `FadeSlideEntrance`，能让整页作为一个整体同步淡入上浮并在右侧面板内独立上下滚动。
    return SingleChildScrollView(
      padding: EdgeInsets.only(
        top: isMobile ? 20 : 94,
        left: isMobile ? 12 : 20,
        right: isMobile ? 12 : 20,
        bottom: 40,
      ),
      // 【Widget】ResponsiveContainer（本包自定义最大阅读宽度居中容器）：把详情正文最宽封顶在 820px 并居中，防止超宽屏下文字行过长降低阅读效率。
      child: ResponsiveContainer(
        maxWidth: 820,
        // 【Widget】FadeSlideEntrance（本包自定义显式入场动画组件）：进入详情页时在 340ms 内平滑淡入并轻微上浮落位。
        child: FadeSlideEntrance(
          duration: const Duration(milliseconds: 340),
          // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布返回链接、标题与点赞行、技术栈标签、架构亮点展板、工程决策玻璃卡及底部按钮组。
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停在返回链接上时切为手型点击光标。
              MouseRegion(
                cursor: SystemMouseCursors.click,
                // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.projectDetailBackButton`，点击后调用 `onBack` 退回四专栏列表。
                child: GestureDetector(
                  key: FlspTestKeys.projectDetailBackButton,
                  onTap: onBack,
                  // 【Widget】Row（Flutter 官方水平线性布局）：设为 `MainAxisSize.min` 紧包左箭头与返回文案。
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: <Widget>[
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制荧光青向左返回箭头。
                      Icon(
                        Icons.arrow_back_rounded,
                        size: 16,
                        color: tokens.accentCyan,
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：箭头和返回文字之间的 8 像素间距。
                      const SizedBox(width: 8),
                      // 【Widget】Text（Flutter 官方文本组件）：以加粗青色等宽字体渲染「返回 01 精选项目」。
                      Text(
                        '返回 01 精选项目',
                        style: tokens.monoStyle(
                          fontSize: 12.5,
                          color: tokens.accentCyan,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：返回链接与标题区之间的 22 像素垂直间距。
              const SizedBox(height: 22),
              // 【Widget】Row（Flutter 官方水平线性布局）：左侧弹性展示项目标题组，右侧顶部对齐点赞按钮。
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除点赞按钮后的全部水平宽度交给标题列，防止长标题水平溢出。
                  Expanded(
                    // 【Widget】Column（Flutter 官方垂直线性布局）：左对齐竖直排布路由眉标、项目主标题和副标题。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text（Flutter 官方文本组件）：暖橙色全大写等宽字体展示项目路由标识眉标 `PROJECT / <SLUG>`。
                        Text(
                          'PROJECT / ${project.slug.toUpperCase()}',
                          style: tokens.monoStyle(
                            fontSize: 11,
                            color: tokens.accentOrange,
                            letterSpacing: 1.4,
                          ),
                        ),
                        // 【Widget】SizedBox（Flutter 官方固定留白盒）：眉标与主标题之间的 8 像素间距。
                        const SizedBox(height: 8),
                        // 【Widget】Text（Flutter 官方文本组件）：按移动端 24px、桌面端 32px 自适应字号渲染项目主标题。
                        Text(
                          project.title,
                          style: TextStyle(
                            color: tokens.textPrimary,
                            fontSize: isMobile ? 24 : 32,
                            fontWeight: FontWeight.w700,
                            letterSpacing: -0.5,
                          ),
                        ),
                        // 【Widget】SizedBox（Flutter 官方固定留白盒）：主标题与副标题之间的 6 像素间距。
                        const SizedBox(height: 6),
                        // 【Widget】Text（Flutter 官方文本组件）：用雾青灰辅助色展示项目副标题。
                        Text(
                          project.subtitle,
                          style: TextStyle(
                            color: tokens.textSecondary,
                            fontSize: 14.5,
                          ),
                        ),
                      ],
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：标题列与点赞按钮之间的 12 像素间隔。
                  const SizedBox(width: 12),
                  // 【Widget】_DetailLikeButton（本文件私有详情页点赞按钮）：挂载 `FlspTestKeys.projectDetailLikeButton`，提供更宽敞的热区与已赞高亮。
                  _DetailLikeButton(
                    key: FlspTestKeys.projectDetailLikeButton,
                    count: stats?.likeCount ?? 0,
                    liked: isLiked,
                    onTap: onLikeProject,
                  ),
                ],
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：头部信息与技术栈标签组之间的 18 像素留白。
              const SizedBox(height: 18),
              // 【Widget】Wrap（Flutter 官方流式换行布局）：按 8px 横纵间距流式排布青橙交替描边的全部技术栈标签，窄屏自动折行。
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: <Widget>[
                  for (var i = 0; i < project.techStack.length; i++)
                    // 【Widget】Container（Flutter 官方装饰盒组件）：单枚圆角技术栈标签，偶下标青边、奇下标橙边呼应全站双强调色。
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 5,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(8),
                        color: tokens.panelCardSurface,
                        border: Border.all(
                          color: i.isEven
                              ? tokens.accentCyan.withValues(alpha: 0.42)
                              : tokens.accentOrange.withValues(alpha: 0.46),
                        ),
                      ),
                      // 【Widget】Text（Flutter 官方文本组件）：用等宽字体渲染单项技术栈名称。
                      child: Text(
                        project.techStack[i],
                        style: tokens.monoStyle(
                          fontSize: 11.5,
                          color: tokens.textPrimary,
                        ),
                      ),
                    ),
                ],
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：技术栈标签与架构亮点展板之间的 22 像素间距。
              const SizedBox(height: 22),
              // 【Widget】Container（Flutter 官方装饰容器）：通栏三段对角渐变圆角展板，突出展示项目的核心架构摘要。
              Container(
                width: double.infinity,
                padding: const EdgeInsets.all(22),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(18),
                  gradient: LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: <Color>[
                      const Color(0xFF0A1B22),
                      tokens.deepTeal.withValues(alpha: 0.90),
                      const Color(0xFF422618),
                    ],
                  ),
                  border: Border.all(
                    color: tokens.accentCyan.withValues(alpha: 0.28),
                  ),
                ),
                // 【Widget】Column（Flutter 官方垂直线性布局）：上方放图标与眉标行，下方展示核心架构概要正文。
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Row（Flutter 官方水平线性布局）：并排展示拓扑节点图标与全大写等宽小节标题。
                    Row(
                      children: <Widget>[
                        // 【Widget】Icon（Flutter 官方矢量图标组件）：网络拓扑图标点明系统架构小节。
                        Icon(
                          Icons.hub_outlined,
                          size: 18,
                          color: tokens.accentCyan,
                        ),
                        // 【Widget】SizedBox（Flutter 官方固定留白盒）：图标与小节标题之间的 8 像素间距。
                        const SizedBox(width: 8),
                        // 【Widget】Text（Flutter 官方文本组件）：荧光青全大写等宽架构亮点小节眉标。
                        Text(
                          'ARCHITECTURE HIGHLIGHTS',
                          style: tokens.monoStyle(
                            fontSize: 11,
                            color: tokens.accentCyan,
                            letterSpacing: 1.4,
                          ),
                        ),
                      ],
                    ),
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：眉标行与摘要正文之间的 12 像素间隔。
                    const SizedBox(height: 12),
                    // 【Widget】Text（Flutter 官方文本组件）：以 `1.65` 宽松行高呈现项目核心架构概要。
                    Text(
                      project.summary,
                      style: TextStyle(
                        color: tokens.textPrimary,
                        fontSize: 15,
                        height: 1.65,
                        fontWeight: FontWeight.w500,
                      ),
                    ),
                  ],
                ),
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：架构亮点展板与工程正文卡片之间的 20 像素间距。
              const SizedBox(height: 20),
              // 【Widget】GlassCard（本包自定义磨砂玻璃交互卡片）：用半透明深青玻璃卡片展示项目的工程设计与关键决策长文。
              GlassCard(
                // 【Widget】Column（Flutter 官方垂直线性布局）：纵向排布「工程设计与关键决策」小节标题和正文内容。
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Text（Flutter 官方文本组件）：加粗呈现「工程设计与关键决策」小节标题。
                    Text(
                      '工程设计与关键决策',
                      style: TextStyle(
                        color: tokens.textPrimary,
                        fontSize: 16,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：标题与长文段落之间的 10 像素间距。
                    const SizedBox(height: 10),
                    // 【Widget】Text（Flutter 官方文本组件）：以 `1.75` 行高展示详细正文；若 `project.content` 为空则回退显示 `project.summary` 避免出现空白卡片。
                    Text(
                      project.content.isNotEmpty
                          ? project.content
                          : project.summary,
                      style: TextStyle(
                        color: tokens.textPrimary.withValues(alpha: 0.88),
                        fontSize: 14.5,
                        height: 1.75,
                      ),
                    ),
                  ],
                ),
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：正文卡片与底部按钮组之间的 22 像素间距。
              const SizedBox(height: 22),
              // 【Widget】Wrap（Flutter 官方流式换行布局）：按 12px 间距排布外链复制按钮和可选的 AI 分身追问按钮，窄屏自动折行。
              Wrap(
                spacing: 12,
                runSpacing: 12,
                children: <Widget>[
                  // 仅当项目配置了非空 `demoUrl` 时渲染实心渐变 Live Demo 按钮。
                  if (project.demoUrl != null && project.demoUrl!.isNotEmpty)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊按钮）：实心青橙渐变主按钮，点击复制在线演示地址并弹轻提示。
                    _GradientOutlineCta(
                      label: 'Live Demo',
                      icon: Icons.open_in_new_rounded,
                      filled: true,
                      onTap: () => _copyLinkSnack(
                        context,
                        'Live Demo',
                        project.demoUrl!,
                      ),
                    ),
                  // 仅当项目配置了非空 `repoUrl` 时渲染描边 GitHub 源码按钮。
                  if (project.repoUrl != null && project.repoUrl!.isNotEmpty)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊按钮）：渐变描边次按钮，点击复制项目源码仓库地址并弹轻提示。
                    _GradientOutlineCta(
                      label: 'GitHub 源码',
                      icon: Icons.code_rounded,
                      filled: false,
                      onTap: () =>
                          _copyLinkSnack(context, 'GitHub', project.repoUrl!),
                    ),
                  // 仅当外层传入了 `onAskTwinAboutProject` 回调时渲染一键追问按钮（挂载 `FlspTestKeys.projectDetailAskTwinButton`）。
                  if (onAskTwinAboutProject != null)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊按钮）：点击后把当前项目自动发给「04 AI 数字分身」并平滑飞往对话栏。
                    _GradientOutlineCta(
                      key: FlspTestKeys.projectDetailAskTwinButton,
                      label: '问问 AI 分身',
                      icon: Icons.auto_awesome_rounded,
                      filled: false,
                      onTap: onAskTwinAboutProject!,
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  /// 把项目外链复制到系统剪贴板，并在当前组件树存在 `ScaffoldMessenger` 时弹出悬浮复制确认条。
  void _copyLinkSnack(
    // Flutter 当前构建上下文，用于调用 `ScaffoldMessenger.maybeOf(context)` 查找提示条宿主。
    BuildContext context,
    // 链接展示名称（如 `'Live Demo'` 或 `'GitHub'`），用于拼接提示语。
    String label,
    // 要写入剪贴板的完整 URL 字符串（来自 `project.demoUrl` 或 `project.repoUrl`）。
    String url,
  ) {
    Clipboard.setData(ClipboardData(text: url));
    final messenger = ScaffoldMessenger.maybeOf(context);
    if (messenger == null) return;
    // 【Widget】SnackBar（Flutter 官方底部轻提示条）：以悬浮样式确认链接已复制，几秒后自动收起不打断阅读。
    messenger.showSnackBar(
      SnackBar(
        // 【Widget】Text（Flutter 官方文本组件）：显示本次复制的链接名称和完整地址。
        content: Text('已复制 $label 链接：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }
}

// 【分区】详情页点赞按钮与渐变描边行动按钮

/// 详情页右上角点赞按钮，拥有更宽敞的点击区域，并按已赞与否切换暖橙高亮或深青玻璃底色。
class _DetailLikeButton extends StatelessWidget {
  /// 创建详情页右上角点赞按钮。
  const _DetailLikeButton({
    // 组件标识键，由 `ScopedProjectDetailView` 传入 `FlspTestKeys.projectDetailLikeButton`。
    super.key,
    // 当前项目的累计点赞数，来自 `stats?.likeCount ?? 0`。
    required this.count,
    // 当前会话是否已为该项目点赞，来自 `ScopedProjectDetailView.isLiked`。
    required this.liked,
    // 点击按钮触发的点赞回调，来自 `ScopedProjectDetailView.onLikeProject`。
    required this.onTap,
  });

  /// 当前累计点赞数。
  final int count;

  /// 当前会话是否已点过赞。
  final bool liked;

  /// 点击按钮时触发的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染圆角矩形点赞按钮；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停时切为手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并调用外部 `onTap` 触发点赞。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container（Flutter 官方装饰容器）：按 `liked` 状态切换 18% 暖橙半透明底色或深青玻璃底色。
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(12),
            color: liked
                ? tokens.accentOrange.withValues(alpha: 0.18)
                : tokens.panelCardSurface,
            border: Border.all(
              color: liked ? tokens.accentOrange : tokens.panelCardBorder,
            ),
          ),
          // 【Widget】Row（Flutter 官方水平线性布局）：设为 `MainAxisSize.min` 紧包爱心图标和点赞总数。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon（Flutter 官方矢量图标组件）：已赞显示实心暖橙爱心，未赞显示镂空荧光青爱心。
              Icon(
                liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                size: 16,
                color: liked ? tokens.accentOrange : tokens.accentCyan,
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：爱心图标与数字之间的 6 像素间距。
              const SizedBox(width: 6),
              // 【Widget】Text（Flutter 官方文本组件）：以加粗等宽字体渲染当前累计点赞数。
              Text(
                '$count',
                style: tokens.monoStyle(
                  fontSize: 13,
                  color: tokens.textPrimary,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// 青橙渐变实心或描边胶囊行动按钮，通过内外双层容器嵌套实现渐变圆角边框。
class _GradientOutlineCta extends StatelessWidget {
  /// 创建青橙渐变实心或描边胶囊按钮。
  const _GradientOutlineCta({
    // 组件标识键（例如「问问 AI 分身」传入 `FlspTestKeys.projectDetailAskTwinButton`）。
    super.key,
    // 按钮显示的文字文案（如 `'Live Demo'`、`'GitHub 源码'`、`'问问 AI 分身'`）。
    required this.label,
    // 按钮左侧的前置 Material 矢量图标。
    required this.icon,
    // 是否采用实心青橙渐变样式（`true` 为实心主按钮，配深黑字；`false` 为暗底渐变描边次按钮，配暖白字）。
    required this.filled,
    // 点击按钮时触发的回调函数。
    required this.onTap,
  });

  /// 按钮文字文案。
  final String label;

  /// 按钮前置矢量图标。
  final IconData icon;

  /// 是否填充实心青橙渐变背景。
  final bool filled;

  /// 点击按钮时触发的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，绘制实心青橙渐变或暗底渐变描边胶囊按钮；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停时切换成手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获按钮点击并执行 `onTap` 回调。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container（Flutter 官方装饰容器）：外层留 `1.2px` 内边距并铺设全圆角青橙渐变，为暗底次按钮露出 1.2px 渐变描边。
        child: Container(
          padding: const EdgeInsets.all(1.2),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            gradient: tokens.topBarCtaGradient,
          ),
          // 【Widget】Container（Flutter 官方装饰容器）：内层按 `filled` 决定铺满青橙渐变或 85% 曜石黑暗底。
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(999),
              gradient: filled ? tokens.topBarCtaGradient : null,
              color: filled ? null : tokens.obsidian.withValues(alpha: 0.85),
            ),
            // 【Widget】Row（Flutter 官方水平线性布局）：紧凑并排前置图标与加粗按钮文字。
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                // 【Widget】Icon（Flutter 官方矢量图标组件）：实心渐变配深曜石黑图标，描边暗底配暖米白图标。
                Icon(
                  icon,
                  size: 16,
                  color: filled ? const Color(0xFF091114) : tokens.textPrimary,
                ),
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：图标与按钮文字之间的 8 像素间距。
                const SizedBox(width: 8),
                // 【Widget】Text（Flutter 官方文本组件）：渲染高对比度加粗行动按钮文案。
                Text(
                  label,
                  style: TextStyle(
                    color: filled
                        ? const Color(0xFF091114)
                        : tokens.textPrimary,
                    fontSize: 13.5,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
