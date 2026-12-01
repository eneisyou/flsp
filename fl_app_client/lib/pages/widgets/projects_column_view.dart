// =============================================================================
// 【L1 文件定位】Stage 4 专栏「01 精选项目」（fl_app_client/lib/pages/widgets/projects_column_view.dart）
// -----------------------------------------------------------------------------
// - 职责：展示作品集精选项目列表，支持鼠标悬停行项时在顶部平滑交叉切换架构预览横幅、
//   点击项目行原地进入右侧 72% 面板的项目详情页（`/projects/:slug`），并集成实时乐观点赞胶囊。
// - 上下游引用：
//   * 上游挂载：由 `PortfolioShellPage`（桌面端第 1 栏 & 移动端 Tab 0）传入 `projects` 与 `onProjectSelected`；
//   * 状态消费：通过 `BlocBuilder<VisitorCubit, VisitorState>` 订阅 `VisitorCubit` 的点赞计数与已赞状态；
//   * 对应后端服务：项目元数据来自 `sp_svc_resume`（8081，JPA `t_project`），
//     点赞与浏览计数直连 `sp_svc_visitor`（8082，`GET /stats` & `POST /stats/{slug}/like`）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/visitor/cubit/visitor_cubit.dart';

/// Stage 4 第一专栏「01 精选项目」视图组件。
///
/// 采用 `StatefulWidget` 仅在本地维护轻量的鼠标悬停项 `_hoveredSlug`（纯 UI 瞬时预览态无需上升至全局 Bloc），
/// 悬停变化时驱动顶部 `AnimatedSwitcher` 交叉淡变预览卡。
class ProjectsColumnView extends StatefulWidget {
  const ProjectsColumnView({
    super.key,
    required this.projects,
    required this.onProjectSelected,
    this.showRightDivider = true,
  });

  final List<ProjectDto> projects;
  final ValueChanged<ProjectDto> onProjectSelected;
  final bool showRightDivider;

  /// 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），绑定管理悬停预览状态的对象。
  @override
  State<ProjectsColumnView> createState() => _ProjectsColumnViewState();
}

class _ProjectsColumnViewState extends State<ProjectsColumnView> {
  String? _hoveredSlug;

  /// 计算当前顶部预览横幅应展示的项目：优先命中鼠标悬停项，否则默认高亮列表第一项。
  ProjectDto? get _previewProject {
    if (widget.projects.isEmpty) return null;
    if (_hoveredSlug != null) {
      for (final project in widget.projects) {
        if (project.slug == _hoveredSlug) return project;
      }
    }
    return widget.projects.first;
  }

  // 【注解】`@override`：覆写 `State.build`，组合杂志专栏外壳、点赞状态消费层与项目列表
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final preview = _previewProject;

    // 【Widget】EditorialColumn（自定义 `fl_pkg_widget` 杂志专栏统一骨架）
    // - 原理：统一提供专栏编号（`01`）、大标题、副标题留白及可选右侧细分割线，保证 4 专栏排印节奏完全对齐。[规范]
    return EditorialColumn(
      indexLabel: '01',
      title: '精选项目',
      subtitle: '悬停预览架构封面，点击原地进入右侧面板深度详情（左侧 3D 视窗全程常驻）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】child（`EditorialColumn.child`）：专栏正文主体区域，交由 `BlocBuilder` 响应式驱动
      // 【Widget】BlocBuilder<VisitorCubit, VisitorState>（flutter_bloc 状态渲染组件）
      // - 原理：订阅方法驱动的 `VisitorCubit` 状态，当任意项目被点击点赞（乐观 +1 或后端回填校准）时，
      //   自动刷新预览横幅浏览数与每行点赞胶囊；无需牵连外层 `ResumeBloc` 重建。[规范]
      child: BlocBuilder<VisitorCubit, VisitorState>(
        builder: (context, visitorState) {
          // 【Widget】Column（官方垂直线性布局组件）
          // - 原理：`CrossAxisAlignment.stretch` 令顶部预览横幅、渐变细分割线与下方列表横向铺满整栏宽度。
          return Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            // 【Widget】children（`Column.children`）：自上而下依次排列“悬停预览卡 -> 1px 分割线 -> 可滚动项目行列表”
            children: <Widget>[
              if (preview != null) ...<Widget>[
                // 【Widget】SizedBox（官方固定尺寸约束盒）
                // - 原理：锁定预览横幅高度（移动端 156px / 桌面端 196px），防止切换不同简介长度的项目时下方列表发生跳动。[规范]
                SizedBox(
                  height: context.isMobileViewport ? 156 : 196,
                  // 【Widget】AnimatedSwitcher（官方子组件交叉淡变动画容器）
                  // - 原理：通过对比新旧子组件 `ValueKey(preview.slug)` 识别项目变更，自动执行 300ms 平滑淡出/淡入。
                  // - 强制要求：[强制] 子组件必须携带随项目唯一变化的 `ValueKey`，否则 Flutter 会复用旧节点跳过动画！
                  child: AnimatedSwitcher(
                    duration: const Duration(milliseconds: 300),
                    switchInCurve: Curves.easeOutCubic,
                    switchOutCurve: Curves.easeInCubic,
                    // 【Widget】_ProjectPreviewBanner（本文件私有架构预览横幅）：展示当前悬停/默认项目的封面与技术栈标签
                    child: _ProjectPreviewBanner(
                      key: ValueKey<String>(preview.slug),
                      project: preview,
                      stats: visitorState.projectStats[preview.slug],
                      onOpen: () => widget.onProjectSelected(preview),
                    ),
                  ),
                ),
                // 【Widget】SizedBox：预览横幅与下方分割线之间的 18px 垂直留白
                const SizedBox(height: 18),
              ],
              // 【Widget】Container（官方装饰盒）：绘制 1px 高度的水平渐变极细分割线（替代单色 `Divider` 提升杂志质感）
              Container(
                height: 1,
                decoration: BoxDecoration(gradient: tokens.horizontalDivider),
              ),
              // 【Widget】Expanded（官方弹性撑满子项，仅用于 `Row`/`Column` 内）
              // - 原理：`ListView.builder` 在纵轴方向具有无限展开倾向，必须由 `Expanded` 赋予父 `Column` 的剩余有界高度，
              //   否则会直接触发经典的 `Vertical viewport was given unbounded height` 运行时布局异常！[强制]
              Expanded(
                // 【Widget】ListView.builder（官方按需懒构建滚动列表）
                // - 原理：仅构建当前可视区域内的列表项，配合零内边距无缝衔接上方极细分割线，优于直接拼装 `Column`（支持长列表滚动且省内存）。[规范]
                child: ListView.builder(
                  padding: EdgeInsets.zero,
                  itemCount: widget.projects.length,
                  itemBuilder: (context, index) {
                    final project = widget.projects[index];
                    final stats = visitorState.projectStats[project.slug];
                    final liked = visitorState.likedSlugs.contains(project.slug);
                    final likeCount = stats?.likeCount ?? 0;

                    // 【Widget】EditorialHairlineRow（自定义 `fl_pkg_widget` 杂志极细线项目行）
                    // - 原理：自带悬停高亮底色、右推微动效箭头与底部发丝分割线；悬停触发本地 `_hoveredSlug` 切换顶部封面，
                    //   点击调用 `onProjectSelected` -> `context.go('/projects/:slug')` 在右侧面板原地展开详情。
                    return EditorialHairlineRow(
                      title: project.title,
                      subtitle: project.subtitle,
                      categoryTag: project.category,
                      isSelected: preview?.slug == project.slug,
                      onHoverChanged: (hovered) {
                        if (hovered) {
                          setState(() => _hoveredSlug = project.slug);
                        }
                      },
                      onTap: () => widget.onProjectSelected(project),
                      // 【Widget】_LikePill（本文件私有乐观点赞胶囊）：内嵌于行尾，独立响应点赞点击而不误触整行跳转
                      trailing: _LikePill(
                        count: likeCount,
                        liked: liked,
                        // 【Cubit 直调对比】无需构造 Event 类，直接调用 `VisitorCubit.likeProject(...)` 触发乐观 +1 更新
                        onTap: () => context
                            .read<VisitorCubit>()
                            .likeProject(project.slug),
                      ),
                    );
                  },
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

/// 顶部项目架构封面预览横幅：呈现分类渐变徽标、浏览量、项目标题摘要与核心技术栈芯片。
class _ProjectPreviewBanner extends StatelessWidget {
  const _ProjectPreviewBanner({
    super.key,
    required this.project,
    required this.stats,
    required this.onOpen,
  });

  final ProjectDto project;
  final ProjectLikeStatsDto? stats;
  final VoidCallback onOpen;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建双层渐变描边卡片
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】MouseRegion（官方指针悬停感知组件）：Web 端悬停于封面卡时显示手型光标，暗示点击可直达详情
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（官方手势识别器）：捕获卡片整体点击，调用 `onOpen` 跳转局域项目详情页
      child: GestureDetector(
        onTap: onOpen,
        // 【Widget】Container：外层 1px 渐变边框壳（Flutter `Border.all` 不支持渐变色，业界通用技巧是用 1px padding 的渐变 `Container` 套内层卡片）[取舍]
        child: Container(
          padding: const EdgeInsets.all(1),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            gradient: tokens.topBarBorder,
            boxShadow: <BoxShadow>[
              BoxShadow(
                color: tokens.accentCyan.withValues(alpha: 0.12),
                blurRadius: 24,
                offset: const Offset(-6, 8),
              ),
              BoxShadow(
                color: tokens.accentOrange.withValues(alpha: 0.12),
                blurRadius: 24,
                offset: const Offset(6, 8),
              ),
            ],
          ),
          // 【Widget】Container：内层卡片主体（圆角比外层小 1px 实现严丝合缝贴合），铺设深海青至暖棕三段对角渐变
          child: Container(
            padding: const EdgeInsets.all(20),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(15),
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: <Color>[
                  const Color(0xFF0D2129),
                  tokens.deepTeal.withValues(alpha: 0.85),
                  const Color(0xFF3E2618),
                ],
                stops: const <double>[0.0, 0.58, 1.0],
              ),
            ),
            // 【Widget】Column：`MainAxisAlignment.spaceBetween` 将顶部元信息、中部标题摘要与底部技术栈均匀分散在定高卡片内
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: <Widget>[
                // 【Widget】Row（官方水平线性布局组件）：顶部元信息行，左侧放置分类徽标、右侧放置浏览量统计
                Row(
                  children: <Widget>[
                    // 【Widget】Container：全圆角（999）渐变胶囊底板，突出精选项目分类标识
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Text（官方文本组件）：以高对比深黑等宽字渲染 `FEATURED · 分类` 文案
                      child: Text(
                        project.highlight ? 'FEATURED · ${project.category}' : project.category,
                        style: tokens.monoStyle(
                          fontSize: 10.5,
                          color: const Color(0xFF091114),
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    // 【Widget】Spacer（官方弹性空白占位，底层即 `Expanded(child: SizedBox.shrink())`）
                    // - 原理：吃掉中间全部剩余水平空间，将右侧浏览量统计推至卡片最右端。[规范]
                    const Spacer(),
                    // 【Widget】Text：以科技青等宽体展示项目浏览量（后端未就绪时回退 500+）
                    Text(
                      '${stats?.viewCount ?? 500}+ views',
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentCyan,
                      ),
                    ),
                  ],
                ),
                // 【Widget】Column：中部标题与两行摘要纵向紧凑组合
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Text：单行省略截断的项目主标题，防窄栏折行撑爆定高卡片
                    Text(
                      project.title,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        color: tokens.textPrimary,
                        fontSize: 20,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    // 【Widget】SizedBox：标题与简介之间的 6px 间距
                    const SizedBox(height: 6),
                    // 【Widget】Text：最多 2 行省略截断的项目架构简介
                    Text(
                      project.summary,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(
                        color: tokens.textPrimary.withValues(alpha: 0.82),
                        fontSize: 13,
                        height: 1.5,
                      ),
                    ),
                  ],
                ),
                // 【Widget】Wrap（官方流式自动换行布局组件）
                // - 原理：当 5 枚技术栈标签总宽超出窄栏宽度时自动折到下一行，彻底规避 `Row` 常见的黄黑溢出警告条。[规范]
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: <Widget>[
                    for (final tech in project.techStack.take(5))
                      // 【Widget】Container：半透黑底 + 青色细框的单片技术栈微标签
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 3,
                        ),
                        decoration: BoxDecoration(
                          borderRadius: BorderRadius.circular(6),
                          color: tokens.obsidian.withValues(alpha: 0.48),
                          border: Border.all(
                            color: tokens.accentCyan.withValues(alpha: 0.30),
                          ),
                        ),
                        // 【Widget】Text：等宽体渲染单个技术关键词
                        child: Text(
                          tech,
                          style: tokens.monoStyle(
                            fontSize: 10.5,
                            color: tokens.textPrimary,
                          ),
                        ),
                      ),
                  ],
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// 项目行尾内嵌乐观点赞胶囊按钮：支持已赞/未赞双态过渡动画与即时计数展示。
class _LikePill extends StatelessWidget {
  const _LikePill({
    required this.count,
    required this.liked,
    required this.onTap,
  });

  final int count;
  final bool liked;
  final VoidCallback onTap;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建带隐式配色过渡的点赞胶囊
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector：独立拦截爱心胶囊点击（阻止冒泡误触发整行进入详情页），回调 `VisitorCubit.likeProject`
    return GestureDetector(
      onTap: onTap,
      // 【Widget】AnimatedContainer（官方隐式动画容器）
      // - 原理：在 `liked` 从 `false` 变为 `true` 时，自动在 200ms 内平滑插值背景填充色与边框高亮色，无需手动管理控制器。[规范]
      child: AnimatedContainer(
        duration: const Duration(milliseconds: 200),
        padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(999),
          color: liked
              ? tokens.accentCyan.withValues(alpha: 0.18)
              : tokens.panelCardSurface,
          border: Border.all(
            color: liked
                ? tokens.accentCyan
                : tokens.accentCyan.withValues(alpha: 0.28),
          ),
        ),
        // 【Widget】Row：`MainAxisSize.min` 按爱心图标与数字自然宽度收缩胶囊尺寸
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Icon（官方矢量图标组件）：已赞切为实心暖橙爱心，未赞展示镂空青色爱心
            Icon(
              liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
              size: 13,
              color: liked ? tokens.accentOrange : tokens.accentCyan,
            ),
            // 【Widget】SizedBox：爱心与计数之间的 4px 间距
            const SizedBox(width: 4),
            // 【Widget】Text：等宽数字展示实时点赞总数
            Text(
              '$count',
              style: tokens.monoStyle(
                fontSize: 11,
                color: liked ? tokens.textPrimary : tokens.accentCyan,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
