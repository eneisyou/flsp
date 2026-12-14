// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「01 精选项目」（fl_pkg_widget/lib/src/views/projects_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件负责展示 Stage 4 第一专栏「01 精选项目」，由三部分组成：
//   1. 顶部固定高度的项目架构封面预览横幅（`_ProjectPreviewBanner`），随鼠标悬停列表行通过 `AnimatedSwitcher` 300ms 交叉淡变；
//   2. 中部 `1px` 青橙水平渐变分割线；
//   3. 下方按需懒构建的项目索引列表（`EditorialHairlineRow`）及行尾独立点赞胶囊（`_LikePill`）。
//   本组件不依赖任何状态管理框架或路由库，全部业务数据与动作回调均由外部注入，让 Bloc、Cubit、Riverpod 三套前端应用共用同一套界面。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（桌面端第 1 栏 / 移动端第 1 个标签页）；
//   * 数据模型：`da_pkg_common/lib/src/model/resume_models.dart`（`ProjectDto`、`ProjectLikeStatsDto`）；
//   * 复用基础组件：`fl_pkg_widget/lib/src/components/editorial_column.dart`（`EditorialColumn`、`EditorialHairlineRow`）、
//     `fl_pkg_widget/lib/src/testing/flsp_test_keys.dart`（`FlspTestKeys`）、`fl_pkg_widget/lib/src/theme/flsp_theme.dart`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart`（验证点赞胶囊与打开详情点击互不误触）及三套应用的 `integration_test/app_e2e_test.dart`。
// - 【数据流向】
//   只读项目列表、点赞统计与已赞集合自 `PortfolioShellView` 向下流入渲染；
//   鼠标悬停某行仅更新本组件私有 `_hoveredSlug` 切换顶部预览横幅；
//   用户点击项目行/横幅或点赞胶囊时，分别通过 `onProjectSelected` 和 `onLikeProject` 回调向上传给外层状态层与路由层。
// =============================================================================

// 引入纯 Dart 数据包，使用不可变项目模型 `ProjectDto` 与实时统计模型 `ProjectLikeStatsDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Material 3 组件库，提供 `StatefulWidget`、`AnimatedSwitcher`、`ListView.builder`、`AnimatedContainer`、`Wrap` 与 `GestureDetector`。
import 'package:material_ui/material_ui.dart';

// 引入同包专栏容器 `EditorialColumn` 与细分割线交互列表行 `EditorialHairlineRow`。
import '../components/editorial_column.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，为预览横幅、项目行和点赞胶囊挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，读取 `context.flspTokens` 与 `context.isMobileViewport`。
import '../theme/flsp_theme.dart';

// 【分区】01 精选项目共享专栏视图

/// Stage 4 第一专栏「01 精选项目」纯展示共享视图。
///
/// 【作用与原理】本组件内部只保留一个瞬时 UI 状态 `_hoveredSlug`，用来决定顶部封面横幅当前预览哪一个项目；
/// 这类纯界面悬停状态不需要放进外层 Bloc/Cubit/Riverpod 全局状态，保留在私有 `State` 内更简洁高效。
class ProjectsSectionView extends StatefulWidget {
  /// 创建「01 精选项目」专栏视图，接收只读项目列表、统计映射表、已赞集合以及选中和点赞回调。
  const ProjectsSectionView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 需要展示的精选项目列表，来自 `PortfolioShellView` 传入的 `widget.bundle.projects`（`List<ProjectDto>`）。
    required this.projects,
    // 按项目 `slug` 建立索引的点赞数与浏览量映射表，来自 `PortfolioShellView.projectStats`（`Map<String, ProjectLikeStatsDto>`）。
    required this.projectStats,
    // 当前会话已经点过赞的项目 `slug` 集合，来自 `PortfolioShellView.likedSlugs`（`Set<String>`），决定行尾爱心高亮态。
    required this.likedSlugs,
    // 用户点击顶部封面横幅或任意项目行时的回调，传入对应 `ProjectDto`，由外层触发详情打开或路由跳转。
    required this.onProjectSelected,
    // 用户点击单行末尾点赞胶囊时的回调，传入对应项目 `slug`，由外层执行乐观点赞与后端同步。
    required this.onLikeProject,
    // 是否在桌面端右侧显示 `1px` 青橙竖向细分割线分隔邻栏（默认 `true`；移动端标签页模式由 `PortfolioShellView` 传 `false`）。
    this.showRightDivider = true,
  });

  /// 需要展示的精选项目列表，来自后端单体简历模块或 `DemoResumeData.projects`。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建保存鼠标悬停预览标识的私有 State；无等效替代注解。
  @override
  State<ProjectsSectionView> createState() => _ProjectsSectionViewState();
}

/// `ProjectsSectionView` 的私有状态类，仅保存桌面鼠标当前悬停项目的 `slug` 以驱动顶部封面预览切换。
class _ProjectsSectionViewState extends State<ProjectsSectionView> {
  // 当前鼠标悬停项目行的唯一标识 `slug`；未悬停时为 `null`，顶部预览横幅默认展示列表第 1 项。
  String? _hoveredSlug;

  /// 选出顶部预览横幅当前要展示的项目：优先返回 `_hoveredSlug` 命中的项，未悬停或未命中时回退到列表第 1 项，列表为空时返回 `null`。
  ProjectDto? get _previewProject {
    if (widget.projects.isEmpty) return null;
    if (_hoveredSlug != null) {
      for (final project in widget.projects) {
        if (project.slug == _hoveredSlug) return project;
      }
    }
    return widget.projects.first;
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，组装专栏页眉、交叉淡变预览横幅、水平细线与懒加载项目列表；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题令牌与移动端断点。
    BuildContext context,
  ) {
    // 读取全站黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 解析当前应展示在顶部封面横幅中的项目对象。
    final preview = _previewProject;

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：统一排布「01」序号、主副标题、顶部避让留白与桌面右侧细分割线。
    return EditorialColumn(
      indexLabel: '01',
      title: '精选项目',
      subtitle: '悬停预览架构封面，点击原地进入右侧面板深度详情（左侧 3D 视窗全程常驻）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局）：设为交叉轴拉伸，让上方预览横幅、1px 细线和下方列表均铺满本栏宽度。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          // 仅当存在至少一个项目时才渲染顶部预览横幅及下方 18px 间隔。
          if (preview != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方固定高度盒）：锁定预览横幅高度（移动端 168px、桌面端 204px），保持版面整齐且防止窄栏溢出。
            SizedBox(
              height: context.isMobileViewport ? 168 : 204,
              // 【Widget】AnimatedSwitcher（Flutter 官方子组件交叉淡变切换器）：通过对比新旧 `ValueKey(preview.slug)`，在 300ms 内平滑切换不同项目封面。
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 300),
                switchInCurve: Curves.easeOutCubic,
                switchOutCurve: Curves.easeInCubic,
                // 【Widget】_ProjectPreviewBanner（本文件私有项目封面预览横幅）：展示分类徽标、浏览数、标题摘要与前五枚技术栈标签。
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
          // 【Widget】Container（Flutter 官方装饰盒组件）：绘制 1px 高的青橙水平渐变分割线衔接上方封面和下方列表。
          Container(
            height: 1,
            decoration: BoxDecoration(gradient: tokens.horizontalDivider),
          ),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：给内部 `ListView.builder` 提供扣除横幅后的有界垂直高度，避免无限高度布局报错。
          Expanded(
            // 【Widget】ListView.builder（Flutter 官方按需懒构建滚动列表）：只构建视口可见的项目行，`padding: EdgeInsets.zero` 使其紧贴上方细分割线。
            child: ListView.builder(
              padding: EdgeInsets.zero,
              itemCount: widget.projects.length,
              itemBuilder:
                  (
                    // 列表单项构建上下文，由 `ListView.builder` 传入。
                    context,
                    // 当前要渲染的项目在 `widget.projects` 中的 0 起始下标。
                    index,
                  ) {
                    // 取出当前行对应的项目对象、实时点赞统计、是否已赞标志与点赞数字。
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
                      onHoverChanged:
                          (
                            // 鼠标是否移入当前行，由 `EditorialHairlineRow` 的 `MouseRegion` 回调传入。
                            hovered,
                          ) {
                            if (hovered) {
                              setState(() => _hoveredSlug = project.slug);
                            }
                          },
                      onTap: () => widget.onProjectSelected(project),
                      // 【Widget】_LikePill（本文件私有行尾点赞胶囊按钮）：自带独立 `GestureDetector`，点击仅触发 `onLikeProject` 而不会误触整行打开详情。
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
  /// 创建顶部项目封面预览横幅。
  const _ProjectPreviewBanner({
    // 组件标识键，由外层 `AnimatedSwitcher` 传入 `ValueKey<String>(preview.slug)` 以便准确识别项目切换。
    super.key,
    // 当前正在预览的项目对象，来自 `_ProjectsSectionViewState._previewProject`。
    required this.project,
    // 当前预览项目的实时点赞与浏览统计，来自 `widget.projectStats[preview.slug]`（可能为 `null`）。
    required this.stats,
    // 点击整张预览横幅时触发的回调，由 `ProjectsSectionView` 接到 `widget.onProjectSelected(preview)`。
    required this.onOpen,
  });

  /// 当前预览的完整项目数据。
  final ProjectDto project;

  /// 当前预览项目的实时点赞数与浏览量统计。
  final ProjectLikeStatsDto? stats;

  /// 点击预览横幅打开项目详情的回调。
  final VoidCallback onOpen;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，用双层嵌套容器拼出 `1px` 渐变描边与深青至暖棕三段对角渐变内卡片；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;

    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停在横幅上时切换成手型点击光标，提示可点击打开详情。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.projectPreviewBanner`，捕获整张横幅的点击并调用 `onOpen`。
      child: GestureDetector(
        key: FlspTestKeys.projectPreviewBanner,
        onTap: onOpen,
        // 【Widget】Container（Flutter 官方装饰容器）：外层留 1px 内边距并铺设青橙渐变底色，与内层小 1px 圆角卡片嵌套形成渐变描边与双侧阴影。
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
          // 【Widget】Container（Flutter 官方装饰容器）：铺设深海青到暖棕三段对角渐变卡片底面，并留出水平 20px / 垂直 16px 内边距。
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
                // 【Widget】Row（Flutter 官方水平线性布局）：左侧放精选分类徽标，右侧放累计浏览量。
                Row(
                  children: <Widget>[
                    // 【Widget】Container（Flutter 官方装饰容器）：全圆角青橙高饱和渐变胶囊，突出项目分类（精选项目额外加上 `FEATURED · ` 前缀）。
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Text（Flutter 官方文本组件）：深曜石黑粗体等宽文字，与亮青橙渐变底色形成高对比度。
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
                    // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：吃满中间空隙，把浏览量计数推到右侧边缘。
                    const Spacer(),
                    // 【Widget】Text（Flutter 官方文本组件）：以荧光青等宽字体渲染累计浏览量，统计尚未返回时默认回退显示 `500+ views`。
                    Text(
                      '${stats?.viewCount ?? 500}+ views',
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentCyan,
                      ),
                    ),
                  ],
                ),
                // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：确保标题与简介在移动端 168px 紧凑高度下不会挤破底部技术栈行引发 RenderFlex 溢出。
                Flexible(
                  // 【Widget】Column（Flutter 官方垂直线性布局）：左对齐竖直排列项目主标题与最多两行的简介摘要。
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Text（Flutter 官方文本组件）：单行展示项目主标题，超长时末尾省略，避免撑破定高横幅。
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
                // 【Widget】Wrap（Flutter 官方流式换行布局）：按 6px 横纵间距排布前 5 枚技术栈标签，窄屏时自动换行不溢出。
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

/// 项目行尾内嵌点赞胶囊按钮，利用隐式动画平滑过渡未赞与已赞两种样式并实时显示累计点赞数。
class _LikePill extends StatelessWidget {
  /// 创建行尾点赞胶囊按钮。
  const _LikePill({
    // 组件标识键，由 `ProjectsSectionView` 传入 `FlspTestKeys.projectLikePill(project.slug)` 供测试精确定位。
    super.key,
    // 当前项目的累计点赞数，来自 `stats?.likeCount ?? 0`。
    required this.count,
    // 当前会话是否已为该项目点赞，来自 `widget.likedSlugs.contains(project.slug)`。
    required this.liked,
    // 点击点赞胶囊时的回调，由 `ProjectsSectionView` 接到 `() => widget.onLikeProject(project.slug)`。
    required this.onTap,
  });

  /// 当前累计点赞数字。
  final int count;

  /// 当前会话是否已点赞。
  final bool liked;

  /// 点击点赞胶囊触发的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染带隐式底色与边框过渡的紧凑点赞胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：在手势竞技场中胜出并单独截获点赞胶囊点击，避免误触外层 `EditorialHairlineRow` 的整行打开详情回调。
    return GestureDetector(
      onTap: onTap,
      // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：当 `liked` 切换时在 200ms 内平滑点亮背景和青色边框。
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
            // 【Widget】Icon（Flutter 官方矢量图标组件）：已赞显示实心暖橙爱心，未赞显示镂空荧光青爱心。
            Icon(
              liked ? Icons.favorite_rounded : Icons.favorite_border_rounded,
              size: 13,
              color: liked ? tokens.accentOrange : tokens.accentCyan,
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：爱心图标与数字之间留出 4 像素间距。
            const SizedBox(width: 4),
            // 【Widget】Text（Flutter 官方文本组件）：以等宽数字渲染该项目当前的累计点赞数。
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
