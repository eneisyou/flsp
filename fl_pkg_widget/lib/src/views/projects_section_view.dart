// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「01 精选项目」（fl_pkg_widget/lib/src/views/projects_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件负责展示「01 精选项目」专栏，包括顶部的项目架构封面预览横幅、下方的无卡片项目索引列表
//   以及行尾的实时点赞胶囊按钮。它不依赖任何状态管理框架或路由库，全部数据和交互都通过构造参数传入，
//   让 Bloc、Cubit、Riverpod 三套前端应用直接共用同一份界面代码。
// - 【依赖来源】
//   * `projects`、`projectStats`、`likedSlugs` 来自 `PortfolioShellView` 向下分发的只读业务数据；
//   * `onProjectSelected` 和 `onLikeProject` 由 `PortfolioShellView` 传入，最终回传给三套应用的状态层与路由层。
// - 【调用链路】
//   `PortfolioShellView`（桌面第 1 栏 / 移动第 1 个标签页）──▶ `ProjectsSectionView`
//   ──▶ `EditorialColumn` + `_ProjectPreviewBanner` + `EditorialHairlineRow` + `_LikePill`。
// - 【数据流向】
//   项目列表与点赞统计自上而下传入组件渲染；鼠标悬停列表行仅在组件内部切换顶部预览项目；
//   用户点击项目或点赞胶囊时，通过 `onProjectSelected` / `onLikeProject` 回调向上汇报给状态层处理。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../components/editorial_column.dart';
import '../testing/flsp_test_keys.dart';
import '../theme/flsp_theme.dart';

// 【分区】01 精选项目共享专栏视图

/// Stage 4 第一专栏「01 精选项目」纯展示共享视图。
///
/// 【作用与原理】本组件内部只保存一个临时悬停标识 `_hoveredSlug`，用来决定顶部封面横幅预览哪一个项目；
/// 这类纯视觉瞬时状态留在组件内部即可，不需要放进全局状态容器。
class ProjectsSectionView extends StatefulWidget {
  /// 创建「01 精选项目」专栏视图，接收只读项目列表、统计映射表、已赞集合以及选中和点赞回调。
  const ProjectsSectionView({
    super.key,
    required this.projects,
    required this.projectStats,
    required this.likedSlugs,
    required this.onProjectSelected,
    required this.onLikeProject,
    this.showRightDivider = true,
  });

  /// 需要展示的精选项目列表，来自后端单体简历模块或本地演示数据。
  final List<ProjectDto> projects;

  /// 按项目 `slug` 索引的点赞数与浏览量映射表，用来显示封面浏览数和行尾点赞数。
  final Map<String, ProjectLikeStatsDto> projectStats;

  /// 当前会话已经点过赞的项目 `slug` 集合，决定行尾爱心显示实心暖橙还是镂空荧光青。
  final Set<String> likedSlugs;

  /// 用户点击顶部封面横幅或任意项目行时触发的回调，交由外层打开右侧项目详情。
  final ValueChanged<ProjectDto> onProjectSelected;

  /// 用户点击单行末尾点赞胶囊时触发的回调，传入对应项目的 `slug`。
  final ValueChanged<String> onLikeProject;

  /// 是否在桌面端右侧显示 1 像素青橙渐变细竖线分隔邻栏；移动端标签页模式传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建保存鼠标悬停预览标识的私有 State。
  @override
  State<ProjectsSectionView> createState() => _ProjectsSectionViewState();
}

class _ProjectsSectionViewState extends State<ProjectsSectionView> {
  String? _hoveredSlug;

  /// 选出顶部预览横幅当前要展示的项目：优先显示鼠标正悬停的那一项，未悬停时默认显示第一项。
  ProjectDto? get _previewProject {
    if (widget.projects.isEmpty) return null;
    if (_hoveredSlug != null) {
      for (final project in widget.projects) {
        if (project.slug == _hoveredSlug) return project;
      }
    }
    return widget.projects.first;
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，把只读项目数据组装成杂志专栏页眉、交叉淡变预览横幅和懒加载项目列表。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final preview = _previewProject;

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：统一排布「01」序号、主副标题、顶部避让留白与桌面右侧细分割线。
    return EditorialColumn(
      indexLabel: '01',
      title: '精选项目',
      subtitle: '悬停预览架构封面，点击原地进入右侧面板深度详情（左侧 3D 视窗全程常驻）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局）：设为交叉轴拉伸，让上方预览横幅、1 像素细线和下方列表都铺满本栏宽度。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          if (preview != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方固定高度盒）：把顶部预览横幅锁定在移动端 168px、桌面端 204px，兼顾留白呼吸感并杜绝窄栏换行溢出。
            SizedBox(
              height: context.isMobileViewport ? 168 : 204,
              // 【Widget】AnimatedSwitcher（Flutter 官方子组件交叉淡变切换器）：比对新旧 `ValueKey(preview.slug)`，在 300 毫秒内平滑交叉切换预览横幅。
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 300),
                switchInCurve: Curves.easeOutCubic,
                switchOutCurve: Curves.easeInCubic,
                // 【Widget】_ProjectPreviewBanner（本文件私有项目封面预览横幅）：展示分类徽章、浏览数、标题摘要与前五枚技术栈标签。
                child: _ProjectPreviewBanner(
                  key: ValueKey<String>(preview.slug),
                  project: preview,
                  stats: widget.projectStats[preview.slug],
                  onOpen: () => widget.onProjectSelected(preview),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在预览横幅与下方分割线之间留出 18 像素垂直间距。
            const SizedBox(height: 18),
          ],
          // 【Widget】Container（Flutter 官方装饰盒组件）：绘制 1 像素高的青橙水平渐变分割线衔接上方封面和下方列表。
          Container(
            height: 1,
            decoration: BoxDecoration(gradient: tokens.horizontalDivider),
          ),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：给内部 `ListView.builder` 提供扣除横幅后剩余的有界垂直高度，避免无限高度布局报错。
          Expanded(
            // 【Widget】ListView.builder（Flutter 官方按需懒构建滚动列表）：只构建视口内可见的项目行，零顶部内边距使其紧贴上方细分割线。
            child: ListView.builder(
              padding: EdgeInsets.zero,
              itemCount: widget.projects.length,
              itemBuilder: (context, index) {
                final project = widget.projects[index];
                final stats = widget.projectStats[project.slug];
                final liked = widget.likedSlugs.contains(project.slug);
                final likeCount = stats?.likeCount ?? 0;

                // 【Widget】EditorialHairlineRow（本包自定义杂志细分割线列表行）：悬停时切换顶部预览项目并亮起淡青底光，点击则通知外层打开项目详情。
                return EditorialHairlineRow(
                  key: FlspTestKeys.projectRow(project.slug),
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
                  // 【Widget】_LikePill（本文件私有行尾点赞胶囊按钮）：独立响应点击并发起点赞，不误触整行的进入详情操作。
                  trailing: _LikePill(
                    key: FlspTestKeys.projectLikePill(project.slug),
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

// 【分区】顶部架构封面预览横幅与行尾点赞胶囊

/// 顶部项目架构封面预览横幅，集中展示精选分类徽标、浏览量、项目标题摘要与前五枚技术栈标签。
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

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，用双层嵌套容器拼出 1 像素渐变外描边和深青至暖棕三段对角渐变内卡片。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停在横幅上时切换成手型点击光标，提示可点击打开详情。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获整张横幅的点击事件并调用 `onOpen`。
      child: GestureDetector(
        key: FlspTestKeys.projectPreviewBanner,
        onTap: onOpen,
        // 【Widget】Container（Flutter 官方装饰容器）：外层留 1 像素内边距并铺设青橙渐变底色，与内层小 1 像素圆角的卡片嵌套形成渐变描边。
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
          // 【Widget】Container（Flutter 官方装饰容器）：铺设深海青到暖棕对角渐变卡片底面，并留出适度内边距承载图文内容。
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 16),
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
            // 【Widget】Column（Flutter 官方垂直线性布局）：用 `spaceBetween` 在定高横幅内把顶行元信息、中间标题摘要与底部技术栈芯片均匀分布。
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: <Widget>[
                // 【Widget】Row（Flutter 官方水平线性布局）：左侧放精选分类徽标，右侧放浏览量计数。
                Row(
                  children: <Widget>[
                    // 【Widget】Container（Flutter 官方装饰容器）：全圆角青橙高饱和渐变胶囊，突出项目分类。
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Text（Flutter 官方文本组件）：深曜石黑粗体等宽文字，与亮青橙渐变底色形成清晰对比。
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
                    // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：吃满中间空隙，把浏览量计数稳稳推到右侧边缘。
                    const Spacer(),
                    // 【Widget】Text（Flutter 官方文本组件）：以荧光青等宽字体渲染累计浏览量，统计未返回时默认显示 `500+ views`。
                    Text(
                      '${stats?.viewCount ?? 500}+ views',
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentCyan,
                      ),
                    ),
                  ],
                ),
                // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：保证标题与简介在紧凑视口高度下不会顶破底部技术栈标签引发 RenderFlex 溢出。
                Flexible(
                  // 【Widget】Column（Flutter 官方垂直线性布局）：左对齐竖直排列项目主标题与两行简介摘要。
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Text（Flutter 官方文本组件）：单行展示项目主标题，超长时末尾省略，避免撑爆定高横幅。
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
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：主标题与简介摘要之间隔出 6 像素间距。
                      const SizedBox(height: 6),
                      // 【Widget】Text（Flutter 官方文本组件）：最多两行展示项目摘要，超出部分末尾省略。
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
                ),
                // 【Widget】Wrap（Flutter 官方流式换行布局）：按 6 像素横纵间距排布前五枚技术栈标签，窄屏时自动换行绝不溢出。
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: <Widget>[
                    for (final tech in project.techStack.take(5))
                      // 【Widget】Container（Flutter 官方装饰盒组件）：半透明黑底搭配淡青边框的小号圆角技术栈芯片。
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
                        // 【Widget】Text（Flutter 官方文本组件）：用小号等宽字体展示单项技术栈名称。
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

/// 项目行尾内嵌点赞胶囊按钮，利用隐式动画平滑过渡未赞与已赞两种样式并实时显示点赞数。
class _LikePill extends StatelessWidget {
  const _LikePill({
    super.key,
    required this.count,
    required this.liked,
    required this.onTap,
  });

  final int count;
  final bool liked;
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，渲染带隐式底色与边框过渡的紧凑点赞胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：单独捕获点赞胶囊点击，避免冒泡误触整行的进入项目详情回调。
    return GestureDetector(
      onTap: onTap,
      // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：当 `liked` 切换时在 200 毫秒内平滑点亮背景和青色边框。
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
        // 【Widget】Row（Flutter 官方水平线性布局）：设为 `MainAxisSize.min` 紧包爱心图标和点赞数字。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Icon（Flutter 官方矢量图标组件）：已赞时显示实心暖橙爱心，未赞时显示镂空荧光青爱心。
            Icon(
              liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
              size: 13,
              color: liked ? tokens.accentOrange : tokens.accentCyan,
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：爱心图标与数字之间留出 4 像素间距。
            const SizedBox(width: 4),
            // 【Widget】Text（Flutter 官方文本组件）：以等宽数字渲染该项目的累计点赞数。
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
