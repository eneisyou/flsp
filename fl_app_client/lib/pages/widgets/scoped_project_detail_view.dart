// =============================================================================
// 【L1 文件定位】局域项目详情视图（fl_app_client/lib/pages/widgets/scoped_project_detail_view.dart）
// -----------------------------------------------------------------------------
// - 职责：承接路由 `/projects/:slug`，严格渲染于右侧 72% 杂志面板（移动端底部 70% 抽屉）内部，
//   展示项目架构亮点、工程决策详述、技术栈标签、乐观点赞按钮与 Live Demo / GitHub 复制 CTA。
// - 路由与滚轮协作机制：
//   * 由 `lib/router/app_router.dart` 的 `ShellRoute` 注入 `PortfolioShellPage.detailChild`，
//     左侧 28% 3D 舞台与顶栏胶囊全程常驻不销毁；
//   * 本页激活期间，`PortfolioShellPage` 自动置 `_scrollController.lockScroll = true`，
//     让本页的 `SingleChildScrollView` 独立顺滑滚动，绝不误触外层 3D 叙事主轴。
// - 上下游引用：
//   * 上游挂载：`lib/router/app_router.dart`（`/projects/:slug`）-> `PortfolioShellPage`；
//   * 状态消费：嵌套订阅 `ResumeBloc`（按 `slug` 匹配 `ProjectDto`）与 `VisitorCubit`（点赞计数与乐观更新）；
//   * 对应后端服务：`sp_svc_resume`（8081，项目详情）+ `sp_svc_visitor`（8082，项目点赞计数）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/resume/bloc/resume_bloc.dart';
import '../../features/visitor/cubit/visitor_cubit.dart';

/// 局域项目详情页组件，按路径参数 `slug` 渲染对应项目的深度架构介绍。
class ScopedProjectDetailView extends StatelessWidget {
  const ScopedProjectDetailView({
    super.key,
    required this.slug,
  });

  /// URL 路径参数（如 `flsp-monorepo`），对应数据库 `t_project.slug` 业务唯一标识。
  final String slug;

  // 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），实现无状态详情视图树构建
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】BlocBuilder<ResumeBloc, ResumeState>（flutter_bloc 状态渲染组件）
    // - 原理：订阅全局 `ResumeBloc`，从中按 `slug` 检索目标项目详情（加载前安全回退 `DemoResumeData.projects`，确保直链秒开无空白）。
    return BlocBuilder<ResumeBloc, ResumeState>(
      builder: (context, resumeState) {
        final projects = switch (resumeState) {
          ResumeLoaded(:final bundle) => bundle.projects,
          _ => DemoResumeData.projects,
        };
        final project = projects.firstWhere(
          (p) => p.slug == slug,
          orElse: () => DemoResumeData.projects.first,
        );

        // 【Widget】BlocBuilder<VisitorCubit, VisitorState>（flutter_bloc 嵌套状态渲染组件）
        // - 原理：在已获取 `project` 的前提下单独消费 `VisitorCubit` 实时点赞态，点赞变化仅重绘详情页内容而不影响其他专栏。
        return BlocBuilder<VisitorCubit, VisitorState>(
          builder: (context, visitorState) {
            final stats = visitorState.projectStats[project.slug];
            final liked = visitorState.likedSlugs.contains(project.slug);

            // 【Widget】SingleChildScrollView（官方单子垂直滚动视图）
            // - 原理：项目详情由固定数目的非列表区块组成（头部、标签、亮点卡、正文卡、CTA），
            //   内容量有限，直接用 `SingleChildScrollView` 搭配 `Column` 比 `ListView` 更简洁且保留整体 `FadeSlideEntrance` 入场动画。[取舍]
            return SingleChildScrollView(
              padding: EdgeInsets.only(
                top: isMobile ? 20 : 94,
                left: isMobile ? 12 : 20,
                right: isMobile ? 12 : 20,
                bottom: 40,
              ),
              // 【Widget】child（`SingleChildScrollView.child`）：受最大阅读宽约束并带入场动效的详情内容体
              // 【Widget】ResponsiveContainer（自定义 `fl_pkg_widget` 响应式阅读容器）
              // - 原理：将内容最大宽度封顶在 `820px` 并自动居中，防止超宽显示器下长段技术文字拉得过长影响可读性。[规范]
              child: ResponsiveContainer(
                maxWidth: 820,
                // 【Widget】FadeSlideEntrance（自定义 `fl_pkg_widget` 显式淡入微滑入场动效组件）
                // - 原理：首次进入详情页时以 340ms 完成淡入 + 轻微上浮，强化杂志专题页的精致揭幕质感。
                child: FadeSlideEntrance(
                  duration: const Duration(milliseconds: 340),
                  // 【Widget】Column（官方垂直线性布局组件）：自上而下依次排列返回链、标题行、技术栈、架构亮点、工程正文与外链按钮
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                  // 严格限定在右侧面板顶部的轻量返回链接（点击仅切回 `/`，左侧 3D 舞台零重建）
                  // 【Widget】MouseRegion（官方鼠标悬停组件）：桌面/Web 端悬停显示手型点击光标
                  MouseRegion(
                    cursor: SystemMouseCursors.click,
                    // 【Widget】GestureDetector（官方手势识别器）：点击调用 `context.go('/')` 退回 4 专栏杂志视图
                    child: GestureDetector(
                      onTap: () => context.go('/'),
                      // 【Widget】Row（官方水平线性布局组件）：`MainAxisSize.min` 仅包裹箭头图标与返回文案的点击热区
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Icon（官方矢量图标组件）：科技青向左返回箭头
                          Icon(
                            Icons.arrow_back_rounded,
                            size: 16,
                            color: tokens.accentCyan,
                          ),
                          // 【Widget】SizedBox（官方固定间距盒）：箭头与返回文案之间的 8px 水平留白
                          const SizedBox(width: 8),
                          // 【Widget】Text（官方文本组件）：等宽青色返回导航文案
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
                  // 【Widget】SizedBox：返回链接与项目大标题区之间的 22px 间距
                  const SizedBox(height: 22),
                  // 【Widget】Row：头部信息行——左侧弹性标题列 + 右侧固定尺寸点赞按钮，顶部对齐
                  Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Expanded（官方弹性占满组件）
                      // - 原理：让左侧标题列占据除去点赞按钮外的全部可用宽度，防止长项目标题在 `Row` 内向右溢出报错。[强制]
                      Expanded(
                        // 【Widget】Column：纵向排布 slug 眉标、项目主标题与副标题
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: <Widget>[
                            // 【Widget】Text：暖橙色大写等宽项目 slug 眉标
                            Text(
                              'PROJECT / ${project.slug.toUpperCase()}',
                              style: tokens.monoStyle(
                                fontSize: 11,
                                color: tokens.accentOrange,
                                letterSpacing: 1.4,
                              ),
                            ),
                            // 【Widget】SizedBox：眉标与主标题之间的 8px 间距
                            const SizedBox(height: 8),
                            // 【Widget】Text：响应式字号（移动端 24 / 桌面端 32）项目主标题
                            Text(
                              project.title,
                              style: TextStyle(
                                color: tokens.textPrimary,
                                fontSize: isMobile ? 24 : 32,
                                fontWeight: FontWeight.w700,
                                letterSpacing: -0.5,
                              ),
                            ),
                            // 【Widget】SizedBox：主标题与副标题之间的 6px 间距
                            const SizedBox(height: 6),
                            // 【Widget】Text：次级灰蓝副标题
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
                      // 【Widget】SizedBox：标题列与点赞按钮之间的 12px 水平安全间距
                      const SizedBox(width: 12),
                      // 【Widget】_DetailLikeButton（本文件私有详情页点赞按钮）：直调 `VisitorCubit.likeProject` 触发乐观点赞
                      _DetailLikeButton(
                        count: stats?.likeCount ?? 0,
                        liked: liked,
                        onTap: () => context
                            .read<VisitorCubit>()
                            .likeProject(project.slug),
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox：头部与技术栈标签组之间的 18px 间距
                  const SizedBox(height: 18),
                  // 等宽技术栈标签组：青橙交替描边，呼应全站电影双主色
                  // 【Widget】Wrap（官方流式自动换行布局组件）
                  // - 原理：自动将超出容器宽度的技术栈标签折行排列并保持 `8px` 横纵间距，适配任意屏幕宽度无溢出。[规范]
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: <Widget>[
                      for (var i = 0; i < project.techStack.length; i++)
                        // 【Widget】Container（官方装饰盒）：单枚技术栈圆角胶囊，偶数列青色描边、奇数列暖橙描边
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
                          // 【Widget】Text：等宽体渲染技术栈名称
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
                  // 【Widget】SizedBox：技术栈组与架构亮点展板之间的 22px 间距
                  const SizedBox(height: 22),
                  // 宽幅圆角架构亮点视觉展板
                  // 【Widget】Container：铺满宽度的三段渐变圆角卡，突出项目核心架构提炼摘要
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
                    // 【Widget】Column：展板内部纵向排布“图标标题行”与“摘要正文”
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Row：展板小标题行（拓扑图标 + `ARCHITECTURE HIGHLIGHTS`）
                        Row(
                          children: <Widget>[
                            // 【Widget】Icon：网络拓扑节点图标，强化系统架构语境
                            Icon(
                              Icons.hub_outlined,
                              size: 18,
                              color: tokens.accentCyan,
                            ),
                            // 【Widget】SizedBox：图标与标题间的 8px 水平间距
                            const SizedBox(width: 8),
                            // 【Widget】Text：青色全大写等宽小节眉标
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
                        // 【Widget】SizedBox：展板标题与摘要文案间的 12px 间距
                        const SizedBox(height: 12),
                        // 【Widget】Text：高行高（1.65）项目核心摘要文本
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
                  // 【Widget】SizedBox：架构展板与工程决策玻璃卡之间的 20px 间距
                  const SizedBox(height: 20),
                  // 【Widget】GlassCard（自定义 `fl_pkg_widget` 毛玻璃交互卡片）
                  // - 原理：内置半透明玻璃质感表面与桌面端悬停微浮起（implicit hover lift）动效，承托深度工程设计长文。[规范]
                  GlassCard(
                    // 【Widget】child（`GlassCard.child`）：卡片内的“工程设计与关键决策”正文列
                    // 【Widget】Column：纵向排布小节标题与长文详述
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text：工程正文小节标题
                        Text(
                          '工程设计与关键决策',
                          style: TextStyle(
                            color: tokens.textPrimary,
                            fontSize: 16,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        // 【Widget】SizedBox：小节标题与正文段落间的 10px 间距
                        const SizedBox(height: 10),
                        // 【Widget】Text：宽松行距（1.75）长文阅读体，正文为空时兜底展示 `summary`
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
                  // 【Widget】SizedBox：正文卡片与底部 CTA 操作按钮组之间的 22px 间距
                  const SizedBox(height: 22),
                  // 青橙渐变描边/实心 CTA 按钮组（窄屏自动折行）
                  // 【Widget】Wrap：自动换行排布 `Live Demo` 与 `GitHub 源码` 两枚操作按钮
                  Wrap(
                    spacing: 12,
                    runSpacing: 12,
                    children: <Widget>[
                      if (project.demoUrl != null &&
                          project.demoUrl!.isNotEmpty)
                        // 【Widget】_GradientOutlineCta（本文件私有渐变胶囊按钮）：实心渐变主 CTA（复制 Live Demo 链接）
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
                      if (project.repoUrl != null &&
                          project.repoUrl!.isNotEmpty)
                        // 【Widget】_GradientOutlineCta：镂空渐变描边次 CTA（复制 GitHub 源码仓库链接）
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
                    ],
                  ),
                ],
              ),
                ),
              ),
            );
          },
        );
      },
    );
  }

  /// 将项目外链写入系统剪贴板并通过 `ScaffoldMessenger` 弹出悬浮复制回执。
  void _copyLinkSnack(BuildContext context, String label, String url) {
    Clipboard.setData(ClipboardData(text: url));
    // 【Widget】SnackBar（官方底部悬浮轻提示）：非阻塞告知用户链接已复制成功
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        // 【Widget】Text：展示已复制的链接类型与完整 URL
        content: Text('已复制 $label 链接：$url'),
        behavior: SnackBarBehavior.floating,
      ),
    );
  }
}

/// 项目详情页右上角点赞按钮：比列表行胶囊更大更易点击，与 `VisitorCubit` 保持实时同步。
class _DetailLikeButton extends StatelessWidget {
  const _DetailLikeButton({
    required this.count,
    required this.liked,
    required this.onTap,
  });

  final int count;
  final bool liked;
  final VoidCallback onTap;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建带点击手势与高亮反馈的圆角点赞按钮
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion：桌面/Web 悬停切换手型光标
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector：响应点击触发 `VisitorCubit.likeProject` 乐观点赞
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container：按 `liked` 状态切换暖橙高亮底/边框与暗色玻璃底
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
          // 【Widget】Row：`MainAxisSize.min` 紧凑横向排列爱心图标与点赞数
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon：按已赞状态在实心暖橙与镂空青色爱心间切换
              Icon(
                liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
                size: 16,
                color: liked ? tokens.accentOrange : tokens.accentCyan,
              ),
              // 【Widget】SizedBox：图标与点赞数字之间的 6px 间距
              const SizedBox(width: 6),
              // 【Widget】Text：等宽加粗点赞总数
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

/// 青橙渐变描边/实心胶囊 CTA 按钮：通过内外双层 `Container` 实现 Flutter 渐变圆角描边效果。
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

  // 【注解】`@override`：覆写 `StatelessWidget.build`，绘制实心渐变或镂空渐变描边胶囊按钮
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion：Web 端悬停切换为手型点击光标
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector：响应点击执行外部回调（复制对应 URL）
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】Container：外层 1.2px 渐变描边壳（用极窄 padding 透出渐变背景模拟渐变 border）
        child: Container(
          padding: const EdgeInsets.all(1.2),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            gradient: tokens.topBarCtaGradient,
          ),
          // 【Widget】Container：内层按钮主体——`filled == true` 铺满渐变底，`false` 则以深黑遮底仅保留外圈渐变描边
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(999),
              gradient: filled ? tokens.topBarCtaGradient : null,
              color: filled ? null : tokens.obsidian.withValues(alpha: 0.85),
            ),
            // 【Widget】Row：`MainAxisSize.min` 水平紧排图标与按钮文案
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                // 【Widget】Icon：按钮前置语义图标（实心底配深黑字色，暗底配高亮主字色）
                Icon(
                  icon,
                  size: 16,
                  color: filled ? const Color(0xFF091114) : tokens.textPrimary,
                ),
                // 【Widget】SizedBox：图标与按钮文字间的 8px 水平间距
                const SizedBox(width: 8),
                // 【Widget】Text：加粗 CTA 文案
                Text(
                  label,
                  style: TextStyle(
                    color: filled ? const Color(0xFF091114) : tokens.textPrimary,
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
