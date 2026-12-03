// =============================================================================
// 【L1 文件定位】局域项目深度详情共享视图（fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart）
// -----------------------------------------------------------------------------
// - 职责：作为完全脱离状态管理框架与路由库（零 Bloc / Cubit / Riverpod / go_router 依赖）的
//   纯展示详情页组件，严格渲染于 Stage 4 右侧 72% 杂志面板（或移动端底部 70% 抽屉）内部，完整
//   展示返回导航链、项目标题与乐观点赞按钮、青橙交替技术栈标签、架构亮点视觉展板、工程决策
//   毛玻璃长文卡片，以及 Live Demo / GitHub 复制和一键向 AI 数字分身追问的行动号召按钮组。
// - 设计解耦思路：
//   原版详情页在内部直接读取了 `ResumeBloc`、`VisitorCubit` 与 `context.go('/')`，导致任何替换
//   状态管理或路由库的新应用都无法复用；重构为纯展示组件后，详情页只需接收当前 `project`、
//   `stats`、`isLiked` 以及 `onBack` / `onLikeProject` / `onAskTwinAboutProject` 回调，三套前端
//   应用既可以直接把它塞进 `ShellRoute` 的 `detailOverlay`，也能交由 `PortfolioShellView` 自动装配。
// - 上下游联动：
//   * 上游挂载方：`PortfolioShellView` 或各前端应用的局域详情路由页；
//   * 上游数据模型：消费 `da_pkg_common` 中的 `ProjectDto`、`ProjectLikeStatsDto` 与 `DemoResumeData`；
//   * 下游视觉积木：复用本包中的 `ResponsiveContainer`、`FadeSlideEntrance`、`GlassCard` 与主题令牌。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../animation/fade_slide_entrance.dart';
import '../components/glass_card.dart';
import '../layout/responsive_container.dart';
import '../theme/flsp_theme.dart';

/// 局域项目深度详情纯展示视图组件，用于渲染单个作品集项目的架构亮点、工程决策与互动操作。
class ScopedProjectDetailView extends StatelessWidget {
  /// 构造项目深度详情视图，直接接收已解析的项目数据、互动统计、点赞状态及交互回调函数。
  const ScopedProjectDetailView({
    super.key,
    required this.project,
    this.stats,
    this.isLiked = false,
    required this.onBack,
    required this.onLikeProject,
    this.onAskTwinAboutProject,
  });

  /// 当前要展示的项目完整数据模型，包含标题、副标题、摘要、深度正文、技术栈与仓库外链。
  final ProjectDto project;

  /// 当前项目的点赞数与浏览量实时统计；若暂未拉取到后端统计数据则可传 `null` 安全兜底。
  final ProjectLikeStatsDto? stats;

  /// 标识当前访客是否已在本次会话中为该项目点过赞，用于控制右上角点赞按钮的高亮配色。
  final bool isLiked;

  /// 点击顶部「返回 01 精选项目」导航链接时触发的回调，由外层负责退回四专栏列表视图。
  final VoidCallback onBack;

  /// 点击右上角点赞按钮时触发的回调，由外层状态管理层执行乐观点赞与后端计数同步。
  final VoidCallback onLikeProject;

  /// 可选的一键向 AI 数字分身提问回调；传入非空函数时会在底部按钮组额外渲染专属追问胶囊。
  final VoidCallback? onAskTwinAboutProject;

  /// 通用按 `slug` 解析项目辅助方法：优先在外部传入的实时列表中查找，缺失时回退本地演示首项防空崩溃。
  static ProjectDto resolveProject(String slug, List<ProjectDto> projects) {
    for (final item in projects) {
      if (item.slug == slug) return item;
    }
    if (projects.isNotEmpty) return projects.first;
    return DemoResumeData.projects.first;
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建带独立垂直滚动、
  // 阅读宽度约束与显式淡入上浮入场动效的完整项目专题详情视图。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】SingleChildScrollView（Flutter 官方单子垂直滚动容器）：项目详情由固定数目的结构化
    // 板块组成，相比 `ListView` 更适合把整页作为一个连贯整体包裹进 `FadeSlideEntrance` 同步揭幕。
    return SingleChildScrollView(
      padding: EdgeInsets.only(
        top: isMobile ? 20 : 94,
        left: isMobile ? 12 : 20,
        right: isMobile ? 12 : 20,
        bottom: 40,
      ),
      // 【Widget】ResponsiveContainer（本包自定义容器级最大阅读宽组件）：将正文最大宽度封顶在 820px
      // 并自动居中对齐，避免超宽显示器下长段落工程技术文字横向拉伸过长导致阅读疲劳。
      child: ResponsiveContainer(
        maxWidth: 820,
        // 【Widget】FadeSlideEntrance（本包自定义显式入场动效组件）：详情页首次挂载时在 340 毫秒内
        // 执行平滑淡入与轻微上浮动画，营造杂志专题页缓缓展开的高级质感。
        child: FadeSlideEntrance(
          duration: const Duration(milliseconds: 340),
          // 【Widget】Column（Flutter 官方垂直线性布局组件）：自上而下依次排布返回链、标题与点赞行、
          // 技术栈标签组、架构亮点展板、工程决策玻璃卡以及底部外链与分身追问按钮组。
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：悬停在顶部返回链接时切换为手型光标。
              MouseRegion(
                cursor: SystemMouseCursors.click,
                // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击触发 `onBack` 退回四专栏主界面。
                child: GestureDetector(
                  onTap: onBack,
                  // 【Widget】Row（Flutter 官方水平线性布局组件）：`MainAxisSize.min` 仅紧凑包裹箭头与返回文字。
                  child: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: <Widget>[
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制科技青向左返回箭头指示回退方向。
                      Icon(
                        Icons.arrow_back_rounded,
                        size: 16,
                        color: tokens.accentCyan,
                      ),
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：返回箭头与文案间的 8 像素间距。
                      const SizedBox(width: 8),
                      // 【Widget】Text（Flutter 官方文本渲染组件）：使用加粗青色等宽体展示「返回 01 精选项目」。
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
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：返回导航与项目主标题区之间的 22 像素留白。
              const SizedBox(height: 22),
              // 【Widget】Row（Flutter 官方水平线性布局组件）：左侧弹性排布项目标题信息，右侧顶部对齐点赞按钮。
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为左侧标题列分配除去点赞按钮外的全部
                  // 水平宽度，确保较长的项目标题可以自动换行而不会向右侧溢出报错。
                  Expanded(
                    // 【Widget】Column（Flutter 官方垂直线性布局组件）：纵向紧凑排布眉标、主标题与副标题。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text（Flutter 官方文本渲染组件）：暖橙色全大写等宽项目路由标识眉标。
                        Text(
                          'PROJECT / ${project.slug.toUpperCase()}',
                          style: tokens.monoStyle(
                            fontSize: 11,
                            color: tokens.accentOrange,
                            letterSpacing: 1.4,
                          ),
                        ),
                        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：眉标与主标题之间的 8 像素间距。
                        const SizedBox(height: 8),
                        // 【Widget】Text（Flutter 官方文本渲染组件）：按移动端与桌面端自适应字号渲染项目主标题。
                        Text(
                          project.title,
                          style: TextStyle(
                            color: tokens.textPrimary,
                            fontSize: isMobile ? 24 : 32,
                            fontWeight: FontWeight.w700,
                            letterSpacing: -0.5,
                          ),
                        ),
                        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：主标题与副标题间的 6 像素间距。
                        const SizedBox(height: 6),
                        // 【Widget】Text（Flutter 官方文本渲染组件）：以次级青灰色绘制项目副标题定位说明。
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
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：标题列与右上角点赞按钮间的 12 像素间隔。
                  const SizedBox(width: 12),
                  // 【Widget】_DetailLikeButton（本文件私有详情页点赞按钮组件）：相比列表胶囊拥有更大点击热区。
                  _DetailLikeButton(
                    count: stats?.likeCount ?? 0,
                    liked: isLiked,
                    onTap: onLikeProject,
                  ),
                ],
              ),
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：头部信息行与技术栈标签组间的 18 像素留白。
              const SizedBox(height: 18),
              // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：按 8 像素间距流式排布青橙交替描边的
              // 技术栈标签组，无论技术标签数量多少都能在不同屏幕宽度下优雅折行无溢出。
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: <Widget>[
                  for (var i = 0; i < project.techStack.length; i++)
                    // 【Widget】Container（Flutter 官方装饰盒组件）：单枚技术栈圆角标签，奇偶交替呼应青橙双主色。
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
                      // 【Widget】Text（Flutter 官方文本渲染组件）：以等宽体清晰呈现单项技术栈名称。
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
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：技术栈标签组与架构亮点展板间的 22 像素间距。
              const SizedBox(height: 22),
              // 【Widget】Container（Flutter 官方装饰盒组件）：通栏三段渐变圆角视觉展板，突出呈现项目核心
              // 架构摘要，强化专题详情页的第一视觉焦点。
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
                // 【Widget】Column（Flutter 官方垂直线性布局组件）：纵向排列架构亮点眉标行与核心摘要文字。
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Row（Flutter 官方水平线性布局组件）：并排展示网络拓扑图标与全大写等宽小节标题。
                    Row(
                      children: <Widget>[
                        // 【Widget】Icon（Flutter 官方矢量图标组件）：网络拓扑节点图标强化后端与分布式架构语境。
                        Icon(
                          Icons.hub_outlined,
                          size: 18,
                          color: tokens.accentCyan,
                        ),
                        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：图标与小节标题间的 8 像素间距。
                        const SizedBox(width: 8),
                        // 【Widget】Text（Flutter 官方文本渲染组件）：青色全大写等宽架构亮点小节眉标。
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
                    // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：眉标行与摘要正文之间的 12 像素间隔。
                    const SizedBox(height: 12),
                    // 【Widget】Text（Flutter 官方文本渲染组件）：采用 1.65 宽松行高呈现项目架构提炼概要。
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
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：架构亮点展板与工程正文玻璃卡间的 20 像素留白。
              const SizedBox(height: 20),
              // 【Widget】GlassCard（本包自定义磨砂玻璃悬停卡片组件）：提供统一暗色半透玻璃质感与微浮起
              // 交互反馈，用来稳重承托项目的深度工程设计与架构权衡长文。
              GlassCard(
                // 【Widget】Column（Flutter 官方垂直线性布局组件）：垂直排布「工程设计与关键决策」小节标题与正文。
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Text（Flutter 官方文本渲染组件）：用高亮加粗字体醒目展示「工程设计与关键决策」小节主标题，引出下方的详细设计说明。
                    Text(
                      '工程设计与关键决策',
                      style: TextStyle(
                        color: tokens.textPrimary,
                        fontSize: 16,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                    // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：标题与长文段落间的 10 像素间距。
                    const SizedBox(height: 10),
                    // 【Widget】Text（Flutter 官方文本渲染组件）：采用 1.75 舒适阅读行高渲染深度正文，当正文
                    // 字段为空时安全回退展示 `project.summary` 避免出现空白卡片。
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
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：正文玻璃卡与底部操作按钮组间的 22 像素间隔。
              const SizedBox(height: 22),
              // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：按 12 像素横纵间距排布 Live Demo、
              // GitHub 源码复制以及可选的 AI 分身追问按钮，在窄屏下自动折行防止挤压。
              Wrap(
                spacing: 12,
                runSpacing: 12,
                children: <Widget>[
                  if (project.demoUrl != null && project.demoUrl!.isNotEmpty)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊行动按钮组件）：实心青橙渐变主按钮，
                    // 点击将项目在线演示链接写入系统剪贴板并弹出轻提示。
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
                  if (project.repoUrl != null && project.repoUrl!.isNotEmpty)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊行动按钮组件）：镂空渐变描边次按钮，
                    // 点击复制项目开源仓库地址并弹出非阻塞提示条。
                    _GradientOutlineCta(
                      label: 'GitHub 源码',
                      icon: Icons.code_rounded,
                      filled: false,
                      onTap: () => _copyLinkSnack(
                        context,
                        'GitHub',
                        project.repoUrl!,
                      ),
                    ),
                  if (onAskTwinAboutProject != null)
                    // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊行动按钮组件）：可选的一键追问入口，
                    // 点击后将项目主题自动发往「04 AI 数字分身」并平滑跳转至对话专栏。
                    _GradientOutlineCta(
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

  /// 将项目外链地址写入系统剪贴板，并在当前上下文存在 `ScaffoldMessenger` 时弹出悬浮复制确认条。
  void _copyLinkSnack(BuildContext context, String label, String url) {
    Clipboard.setData(ClipboardData(text: url));
    final messenger = ScaffoldMessenger.maybeOf(context);
    if (messenger == null) return;
    // 【Widget】SnackBar（Flutter 官方底部轻提示条组件）：以悬浮样式呈现简短的链接复制确认回执，
    // 几秒后自动淡出而不会粗暴阻断用户继续阅读项目文档。
    messenger.showSnackBar(
      SnackBar(
        // 【Widget】Text（Flutter 官方文本渲染组件）：展示本次复制到剪贴板的链接类别与完整网址。
        content: Text('已复制 $label 链接：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }
}

/// 项目详情页右上角点赞按钮组件：以更大点击面积和暖橙高亮态提供清晰的互动计数反馈。
class _DetailLikeButton extends StatelessWidget {
  const _DetailLikeButton({
    required this.count,
    required this.liked,
    required this.onTap,
  });

  final int count;
  final bool liked;
  final VoidCallback onTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建圆角矩形点赞按钮。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：桌面与 Web 悬停时切换为手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获点击并回调父层执行点赞操作。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container（Flutter 官方装饰盒组件）：根据已赞与否切换暖橙高亮半透底板或默认深青玻璃底板。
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
          // 【Widget】Row（Flutter 官方水平线性布局组件）：`MainAxisSize.min` 紧凑排布爱心图标与点赞总数。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon（Flutter 官方矢量图标组件）：已赞展示实心暖橙爱心，未赞展示镂空青色爱心。
              Icon(
                liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                size: 16,
                color: liked ? tokens.accentOrange : tokens.accentCyan,
              ),
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：爱心与计数之间的 6 像素水平间隔。
              const SizedBox(width: 6),
              // 【Widget】Text（Flutter 官方文本渲染组件）：使用加粗等宽体渲染当前累计点赞数量。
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

/// 青橙渐变实心或描边胶囊行动按钮组件：通过内外双层嵌套容器精确呈现渐变圆角边框。
class _GradientOutlineCta extends StatelessWidget {
  const _GradientOutlineCta({
    required this.label,
    required this.icon,
    required this.filled,
    required this.onTap,
  });

  final String label;
  final IconData icon;
  final bool filled;
  final VoidCallback onTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，绘制实心渐变或镂空描边胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：桌面端悬停时切换为手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获按钮点击并调用外部传入的操作回调。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container（Flutter 官方装饰盒组件）：外层设置 1.2 像素内边距并铺设全圆角青橙渐变，
        // 为内层深黑按钮露出均匀细腻的流光渐变外描边。
        child: Container(
          padding: const EdgeInsets.all(1.2),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            gradient: tokens.topBarCtaGradient,
          ),
          // 【Widget】Container（Flutter 官方装饰盒组件）：内层按 `filled` 标志决定铺满高亮渐变或半透深黑底色。
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(999),
              gradient: filled ? tokens.topBarCtaGradient : null,
              color: filled ? null : tokens.obsidian.withValues(alpha: 0.85),
            ),
            // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑并排前置图标与加粗按钮文案。
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                // 【Widget】Icon（Flutter 官方矢量图标组件）：实心渐变底配深曜石黑图标，镂空暗底配暖米白图标。
                Icon(
                  icon,
                  size: 16,
                  color: filled ? const Color(0xFF091114) : tokens.textPrimary,
                ),
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：前置图标与文案之间的 8 像素间距。
                const SizedBox(width: 8),
                // 【Widget】Text（Flutter 官方文本渲染组件）：绘制高对比度加粗按钮行动号召文案。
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
