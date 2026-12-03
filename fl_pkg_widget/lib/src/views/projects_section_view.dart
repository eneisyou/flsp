// =============================================================================
// 【L1 文件定位】Stage 4 共享专栏视图「01 精选项目」（fl_pkg_widget/lib/src/views/projects_section_view.dart）
// -----------------------------------------------------------------------------
// - 职责：作为完全独立于任何状态管理框架（零 Bloc / Cubit / Riverpod / go_router 依赖）的
//   纯展示业务组件，负责渲染作品集精选项目列表、支持鼠标悬停行项时在顶部平滑交叉切换架构预览
//   横幅、响应点击进入局域项目详情，以及内嵌实时乐观点赞胶囊按钮。
// - 为什么把业务展示视图从具体前端应用下沉到共享组件包？
//   因为本项目后续需要同时演进 Bloc、Cubit 与 Riverpod 三套独立前端架构应用，将全部界面
//   严格收敛为「只读数据入参 + 交互事件回调」的纯展示组件后，三套应用能够百分之百共享同一套
//   黑·青·橙杂志排版与动效细节，实现零界面代码重复与视觉风格完全统一。
// - 上下游联动：
//   * 上游挂载方：`PortfolioShellView`（桌面端横卷第 1 栏及移动端底部抽屉第 1 个标签页）；
//   * 上游数据模型：直接消费 `da_pkg_common` 中的 `ProjectDto` 与 `ProjectLikeStatsDto`；
//   * 下游基础积木：组合复用本包内的 `EditorialColumn`、`EditorialHairlineRow` 与 `FlspThemeTokens`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../components/editorial_column.dart';
import '../theme/flsp_theme.dart';

/// Stage 4 第一专栏「01 精选项目」纯展示共享视图组件。
///
/// 本组件仅在内部维护鼠标悬停预览所需的临时项目标识 `_hoveredSlug`，这类纯视觉瞬时状态
/// 无需上升到全局状态容器；所有业务数据与点击行为全部通过构造函数入参和回调透传给外层状态壳。
class ProjectsSectionView extends StatefulWidget {
  /// 构造精选项目共享专栏视图，接收项目列表、点赞统计字典、已赞集合以及选中/点赞事件回调。
  const ProjectsSectionView({
    super.key,
    required this.projects,
    required this.projectStats,
    required this.likedSlugs,
    required this.onProjectSelected,
    required this.onLikeProject,
    this.showRightDivider = true,
  });

  /// 需要展示的精选项目作品列表，通常来源于后端简历微服务或离线演示数据包。
  final List<ProjectDto> projects;

  /// 按项目唯一标识 `slug` 建立索引的实时点赞数与浏览量映射表，用于渲染封面与行尾计数。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 当前浏览器会话中已经点亮过爱心的项目标识集合，用于区分展示实心暖橙或镂空青色图标。
  final Set<String> likedSlugs;

  /// 用户点击顶部预览封面或任意项目列表行时触发的回调，交由外层路由或状态层打开项目详情。
  final ValueChanged<ProjectDto> onProjectSelected;

  /// 用户点击单行尾部爱心点赞胶囊时触发的回调，传入对应项目 `slug` 交由外层执行乐观点赞。
  final ValueChanged<String> onLikeProject;

  /// 是否在桌面端专栏右侧绘制一条极细渐变竖线以分隔邻栏；移动端标签页模式下通常传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 核心内置注解）：由编译器强制校验方法签名准确覆写父类 `StatefulWidget.createState`，
  // 为当前视图创建仅负责局部鼠标悬停预览切换的私有状态对象 `_ProjectsSectionViewState`。
  @override
  State<ProjectsSectionView> createState() => _ProjectsSectionViewState();
}

class _ProjectsSectionViewState extends State<ProjectsSectionView> {
  String? _hoveredSlug;

  /// 计算顶部架构封面横幅当前应当预览的项目：优先匹配鼠标正悬停的列表项，未悬停时默认取列表首项。
  ProjectDto? get _previewProject {
    if (widget.projects.isEmpty) return null;
    if (_hoveredSlug != null) {
      for (final project in widget.projects) {
        if (project.slug == _hoveredSlug) return project;
      }
    }
    return widget.projects.first;
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.build`，将外部注入的只读项目数据与统计
  // 映射为统一的杂志画廊专栏骨架、顶部交叉淡变封面横幅以及可独立滚动的极细分割线项目列表。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final preview = _previewProject;

    // 【Widget】EditorialColumn（本包自定义 Stage 4 杂志专栏骨架组件）：统一提供「01」等宽序号、
    // 主副标题排版间距、顶部悬浮导航安全留白以及桌面端右侧极细渐变分割线，确保四栏版式完全对齐。
    return EditorialColumn(
      indexLabel: '01',
      title: '精选项目',
      subtitle: '悬停预览架构封面，点击原地进入右侧面板深度详情（左侧 3D 视窗全程常驻）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局组件）：设置交叉轴拉伸对齐，使顶部预览封面、
      // 一像素水平分割线与下方项目列表都能严格铺满整个专栏的可用水平宽度。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          if (preview != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：将顶部预览横幅的高度锁定在移动端 156px
            // 与桌面端 196px，防止鼠标在不同摘要长度的项目间切换悬停时导致下方列表上下跳动。
            SizedBox(
              height: context.isMobileViewport ? 156 : 196,
              // 【Widget】AnimatedSwitcher（Flutter 官方子组件交叉淡变切换容器）：通过比对新旧子节点的
              // `ValueKey(preview.slug)` 感知悬停项目变化，并在 300 毫秒内自动完成平滑淡出与淡入过渡。
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 300),
                switchInCurve: Curves.easeOutCubic,
                switchOutCurve: Curves.easeInCubic,
                // 【Widget】_ProjectPreviewBanner（本文件私有架构预览横幅组件）：展示当前悬停或默认
                // 项目的精选分类标签、浏览量统计、核心架构摘要与前五枚技术栈关键词芯片。
                child: _ProjectPreviewBanner(
                  key: ValueKey<String>(preview.slug),
                  project: preview,
                  stats: widget.projectStats[preview.slug],
                  onOpen: () => widget.onProjectSelected(preview),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在顶部架构横幅与极细水平分割线之间
            // 插入 18 像素的稳定垂直呼吸间距，提升杂志目录区域的视觉层次感。
            const SizedBox(height: 18),
          ],
          // 【Widget】Container（Flutter 官方装饰盒组件）：绘制一条 1 像素高度的青橙水平渐变极细分割线，
          // 替代单调的纯色实线来自然衔接上方架构封面横幅与下方项目索引列表。
          Container(
            height: 1,
            decoration: BoxDecoration(gradient: tokens.horizontalDivider),
          ),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：必须包裹在 `Column` 内的 `ListView.builder`
          // 外层以向滚动视口传递父级剩余的有界高度约束，避免触发无限高度布局崩溃。
          Expanded(
            // 【Widget】ListView.builder（Flutter 官方按需懒构建滚动列表组件）：仅构建当前可视窗口内的
            // 项目条目，既能流畅展示更长的作品集列表，又能通过零内边距无缝紧贴上方极细分割线。
            child: ListView.builder(
              padding: EdgeInsets.zero,
              itemCount: widget.projects.length,
              itemBuilder: (context, index) {
                final project = widget.projects[index];
                final stats = widget.projectStats[project.slug];
                final liked = widget.likedSlugs.contains(project.slug);
                final likeCount = stats?.likeCount ?? 0;

                // 【Widget】EditorialHairlineRow（本包自定义杂志极细分割线列表行组件）：自带悬停淡青底光、
                // 右侧箭头微推隐式动画与底部发丝细线；悬停仅更新本地预览目标，点击则通知外层展开详情。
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
                  // 【Widget】_LikePill（本文件私有点赞胶囊按钮组件）：内嵌于项目列表行尾端，独立拦截
                  // 点击手势并向父层回调 `onLikeProject(project.slug)`，避免误触整行的进入详情逻辑。
                  trailing: _LikePill(
                    count: likeCount,
                    liked: liked,
                    onTap: () => widget.onLikeProject(project.slug),
                  ),
                );
              },
            ),
          ),
        ],
      ),
    );
  }
}

/// 顶部项目架构封面预览横幅组件：集中呈现精选分类渐变徽标、浏览量、项目摘要与核心技术栈芯片。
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

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，使用双层嵌套容器
  // 实现一像素流光渐变外描边与深海青至暖棕三段对角渐变内卡片的视觉层次。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：在桌面与 Web 浏览器下把悬停光标切为
    // 手型点击态，清晰提示访客整张架构封面卡片均可直接点击打开深度项目详情。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获封面横幅整体点击事件并触发 `onOpen`。
      child: GestureDetector(
        onTap: onOpen,
        // 【Widget】Container（Flutter 官方装饰盒组件）：外层设置 1 像素内边距并铺设青橙流光渐变背景，
        // 借助内外圆角相差 1 像素的经典嵌套技巧规避标准 `Border.all` 不支持渐变描边的限制。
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
          // 【Widget】Container（Flutter 官方装饰盒组件）：内层卡片主体铺设深海青至暖棕三段对角渐变，
          // 并提供 20 像素内边距承载顶部元信息、中部标题摘要与底部技术栈微标签。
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
            // 【Widget】Column（Flutter 官方垂直线性布局组件）：使用 `spaceBetween` 在定高横幅内把
            // 顶部元信息行、中部标题摘要组与底部技术栈标签均匀分布在上下与中央位置。
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: <Widget>[
                // 【Widget】Row（Flutter 官方水平线性布局组件）：横排展示左侧分类渐变徽标与右侧浏览量统计。
                Row(
                  children: <Widget>[
                    // 【Widget】Container（Flutter 官方装饰盒组件）：全圆角渐变胶囊底板，用于高亮展示精选分类。
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Text（Flutter 官方文本渲染组件）：使用深曜石黑粗体等宽字绘制分类徽标文字，
                      // 与高饱和青橙渐变底板形成清晰易读的对比度。
                      child: Text(
                        project.highlight
                            ? 'FEATURED · ${project.category}'
                            : project.category,
                        style: tokens.monoStyle(
                          fontSize: 10.5,
                          color: const Color(0xFF091114),
                          fontWeight: FontWeight.w700,
                        ),
                      ),
                    ),
                    // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：占据中间全部剩余水平空间，将右侧
                    // 项目浏览量计数稳定推齐到横幅最右侧边缘。
                    const Spacer(),
                    // 【Widget】Text（Flutter 官方文本渲染组件）：以科技青等宽数字渲染累计浏览量，若后端
                    // 统计尚未返回则优雅兜底展示 `500+ views` 避免出现空白数字。
                    Text(
                      '${stats?.viewCount ?? 500}+ views',
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentCyan,
                      ),
                    ),
                  ],
                ),
                // 【Widget】Column（Flutter 官方垂直线性布局组件）：紧凑组合项目主标题与两行架构概要文字。
                Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Text（Flutter 官方文本渲染组件）：单行末尾省略截断的项目主标题，确保在窄屏
                    // 或小窗状态下也不会多行折断撑爆固定高度的横幅容器。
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
                    // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：主标题与摘要段落间的 6 像素间距。
                    const SizedBox(height: 6),
                    // 【Widget】Text（Flutter 官方文本渲染组件）：最多保留两行的项目简介文案，超出部分以省略号收尾。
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
                // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：按 6 像素间距展示前五枚核心技术栈芯片，
                // 当面板较窄时自动换行而绝不触发水平溢出告警条。
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: <Widget>[
                    for (final tech in project.techStack.take(5))
                      // 【Widget】Container（Flutter 官方装饰盒组件）：半透明黑底搭配淡青色细描边的微标签外壳。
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
                        // 【Widget】Text（Flutter 官方文本渲染组件）：使用小号等宽体渲染单个技术栈关键词。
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

/// 项目行尾内嵌乐观点赞胶囊按钮：通过隐式动画平滑过渡未赞与已赞双态外观并实时呈现计数。
class _LikePill extends StatelessWidget {
  const _LikePill({
    required this.count,
    required this.liked,
    required this.onTap,
  });

  final int count;
  final bool liked;
  final VoidCallback onTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建带隐式底色与边框
  // 过渡的紧凑点赞胶囊按钮。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：单独响应爱心点赞胶囊的点击事件，防止点击冒泡
    // 误触发外层整行的打开项目详情操作。
    return GestureDetector(
      onTap: onTap,
      // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器组件）：当 `liked` 由假翻真时，无需手动
      // 维护动画控制器即可在 200 毫秒内平滑插值高亮背景色与青色描边。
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
        // 【Widget】Row（Flutter 官方水平线性布局组件）：设置 `MainAxisSize.min` 使胶囊按图标和数字自然紧包。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Icon（Flutter 官方矢量图标组件）：已赞状态下点亮实心暖橙爱心，未赞时展示镂空科技青爱心。
            Icon(
              liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
              size: 13,
              color: liked ? tokens.accentOrange : tokens.accentCyan,
            ),
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：爱心图标与数字之间的 4 像素紧凑间隔。
            const SizedBox(width: 4),
            // 【Widget】Text（Flutter 官方文本渲染组件）：使用等宽数字渲染当前项目的实时累计点赞总数。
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
