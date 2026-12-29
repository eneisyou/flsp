// =============================================================================
// 【文件定位】Stage 4 杂志画廊专栏容器、极细分割线列表行与静态玻璃底板（fl_pkg_widget/lib/src/components/editorial_column.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 通用展示组件（components/）。
// - 【作用与原理】
//   本文件集中提供三个风格统一的杂志画廊基础组件：
//   1. `EditorialColumn`：排布右侧 72% 面板（移动端底部 70% 标签面板）中的每一栏
//      （`01 精选项目`、`02 技术栈与架构`、`03 访客留言与邀约`、`04 AI 数字分身`），
//      桌面端顶部预留 `92px` 安全空白避让顶部悬浮导航栏，右侧按需附带 `1px` 青橙渐变竖向细分割线；
//   2. `EditorialHairlineRow`：`01 精选项目` 专栏使用的无卡片极简列表行，悬停或选中时亮起淡青底光并让右侧箭头
//      经 `AnimatedSlide` 平滑右移 18% 自身宽度，底部配 `1px` 青橙水平渐变细线；
//   3. `FlspGlassSurface`：访客表单底板与 AI 聊天气泡使用的轻量无状态深青半透明底板，不含悬停监听与动画开销。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 消费方：
//     - `EditorialColumn` 被 `projects_section_view.dart`、`skills_section_view.dart`、`visitor_section_view.dart`、`twin_chat_section_view.dart` 全部四个专栏复用；
//     - `EditorialHairlineRow` 被 `projects_section_view.dart` 用于渲染项目索引列表行；
//     - `FlspGlassSurface` 被 `visitor_section_view.dart`（留言表单外框）与 `twin_chat_section_view.dart`（AI 回复气泡及思考中气泡）复用。
// =============================================================================

// 引入 Material 3 组件库，提供基础布局组件、`AnimatedContainer`、`AnimatedSlide`、`MouseRegion` 与 `GestureDetector`。
import 'package:material_ui/material_ui.dart';

// 引入同包黑·青·橙配色主题扩展，通过 `context.flspTokens` 与 `context.isMobileViewport` 读取配色和屏幕断点。
import '../theme/flsp_theme.dart';

// 【分区】Stage 4 杂志画廊专栏容器

/// Stage 4 杂志画廊的单栏通用容器，负责统一摆放专栏序号、主副标题、右上角可选操作区、可滚动正文与桌面端右侧细竖线。
///
/// 【避坑提醒】外层父组件必须给本组件提供有限高度（Bounded Height，例如桌面端全屏高度或移动端的 `Expanded` 槽位），
/// 这样内部的 `Expanded(child: child)` 才能算出扣除页眉后的精确剩余高度，让里面的列表、表单或聊天流独立上下滚动。
class EditorialColumn extends StatelessWidget {
  /// 创建 Stage 4 单栏杂志画廊容器。
  const EditorialColumn({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 专栏左上角等宽编号（如 `'01'`、`'02'`、`'03'`、`'04'`），由四个共享专栏视图分别传入。
    required this.indexLabel,
    // 专栏暖米白粗体主标题（如 `'精选项目'`、`'技术栈与架构'`），由各专栏视图传入。
    required this.title,
    // 专栏青灰副标题说明文案，由各专栏视图传入。
    required this.subtitle,
    // 专栏正文子树，会被放进 `Expanded` 占满扣除页眉后剩余的全部垂直高度。
    required this.child,
    // 可选的右上角页眉附加操作区（例如 `TwinChatSectionView` 传入的「重置」对话按钮）。
    this.trailingHeader,
    // 是否在桌面端最右侧绘制 `1px` 青橙竖向细分割线分隔邻栏（默认 `true`；末栏 `TwinChatSectionView` 与移动端标签页模式传 `false`）。
    this.showRightDivider = true,
    // 桌面端顶部安全留白高度（默认 `92px`，等于顶栏距顶 `16px` + 顶栏高度约 `54px` + 下方间距 `22px`）。
    this.topPadding = 92,
  });

  /// 专栏等宽序号文字（如 `'01'`、`'02'`、`'03'`、`'04'`）。
  final String indexLabel;

  /// 专栏暖白粗体主标题（如 `'精选项目'`、`'技术栈与架构'`）。
  final String title;

  /// 专栏青灰副标题说明文案。
  final String subtitle;

  /// 专栏正文内容，会放进 `Expanded` 里占满扣除页眉后剩下的全部垂直高度。
  final Widget child;

  /// 可选的右上角操作区域（例如 AI 对话专栏的重置按钮）。
  final Widget? trailingHeader;

  /// 是否在桌面端最右侧绘制 `1px` 青到橙极细竖线分隔邻栏（最后一栏或移动端模式通常传 `false`）。
  final bool showRightDivider;

  /// 桌面端顶部安全留白高度（默认 `92px`）。
  final double topPadding;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，构建自适应桌面与移动两端的单栏杂志布局；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题令牌与移动端视口断点。
    BuildContext context,
  ) {
    // 读取全站黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 判断是否为移动端宽度（`< 768px`），以收紧内边距并隐藏右侧竖向分隔线。
    final isMobile = context.isMobileViewport;

    // 【Widget】Row（Flutter 官方水平线性布局）：把当前专栏横向分成左侧占满剩余宽度的主内容区和右侧可选的 1 像素渐变竖线；
    // 设置 `CrossAxisAlignment.stretch` 让右侧竖线自动拉满父容器传下来的整栏高度。
    return Row(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: <Widget>[
        // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：吃满扣除右侧 1 像素竖线后剩下的全部水平宽度，
        // 把有限宽度传给内部的 `Column`，避免长标题在水平行里因宽度无界而溢出。
        Expanded(
          // 【Widget】Padding（Flutter 官方留白组件）：桌面端顶部空出 `topPadding` 避开悬浮顶栏，移动端收紧四周内边距为 20px 以留出更多阅读空间。
          child: Padding(
            padding: EdgeInsets.only(
              top: isMobile ? 20 : topPadding,
              left: isMobile ? 20 : 40,
              right: isMobile ? 20 : 40,
              bottom: isMobile ? 20 : 32,
            ),
            // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布专栏页眉、20px 间隔和占满剩余高度的可滚动正文区，左对齐排版。
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                // 【Widget】Row（Flutter 官方水平线性布局）：把页眉左侧三段标题文字与右侧可选操作区 `trailingHeader` 并排放在一行，顶部对齐。
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除 `trailingHeader` 后的剩余宽度全交给左侧标题区，确保长标题和副标题自动折行。
                    Expanded(
                      // 【Widget】Column（Flutter 官方垂直线性布局）：把等宽序号、主标题和青灰副标题按左对齐竖直叠放。
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: <Widget>[
                          // 【Widget】Text（Flutter 官方文本组件）：用等宽字体 `monoStyle` 绘制专栏编号（`01`–`04`），拉宽字距增强目录索引感。
                          Text(
                            indexLabel,
                            style: tokens.monoStyle(
                              fontSize: 12,
                              color: tokens.textSecondary,
                              fontWeight: FontWeight.w600,
                              letterSpacing: 1.6,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：在编号和主标题之间留出 8 像素垂直间距。
                          const SizedBox(height: 8),
                          // 【Widget】Text（Flutter 官方文本组件）：渲染暖米白粗体专栏主标题，移动端字号降为 24px、桌面端保持 30px。
                          Text(
                            title,
                            style: TextStyle(
                              color: tokens.textPrimary,
                              fontSize: isMobile ? 24 : 30,
                              fontWeight: FontWeight.w700,
                              letterSpacing: -0.5,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：在主标题与副标题之间留出 6 像素紧凑间距。
                          const SizedBox(height: 6),
                          // 【Widget】Text（Flutter 官方文本组件）：用青灰辅助色和 `1.5` 行高渲染专栏副标题，让多行中文说明清晰易读。
                          Text(
                            subtitle,
                            style: TextStyle(
                              color: tokens.textSecondary,
                              fontSize: 13.5,
                              height: 1.5,
                            ),
                          ),
                        ],
                      ),
                    ),
                    // 仅当调用方传入右上角操作组件（如 AI 重置按钮）时才渲染间隔与该组件。
                    if (trailingHeader != null) ...<Widget>[
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：在左侧标题组与右上角操作区之间隔出 16 像素安全间距。
                      const SizedBox(width: 16),
                      trailingHeader!,
                    ],
                  ],
                ),
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：在页眉与下方业务正文之间留出 20 像素视觉间距。
                const SizedBox(height: 20),
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除页眉后剩余的全部垂直高度交给业务 `child`，让内部列表或聊天框拿到有界高度并独立滚动。
                Expanded(child: child),
              ],
            ),
          ),
        ),
        // 仅在桌面端且开启右侧分隔线时绘制 1px 青橙竖线；移动端采用单栏标签页，不需要右侧分隔线。
        if (showRightDivider && !isMobile)
          // 【Widget】Container（Flutter 官方组合式装饰容器）：画出桌面端分隔相邻专栏的 `1` 像素宽青橙竖向渐变细线，上下各缩进 28 像素留白。
          Container(
            width: 1,
            margin: const EdgeInsets.symmetric(vertical: 28),
            decoration: BoxDecoration(gradient: tokens.panelDivider),
          ),
      ],
    );
  }
}

// 【分区】杂志风极细分割线列表行

/// 无卡片杂志目录式交互列表行（被 `ProjectsSectionView` 使用），悬停或选中时亮起淡荧光青底光并让右侧箭头平滑右移。
///
/// 【作用与原理】本组件内部组合了两个隐式动画：
/// 1. `AnimatedContainer` 在悬停或选中时平滑切换透明底色与 8% 荧光青底光；
/// 2. `AnimatedSlide` 在悬停或选中时把最右侧箭头平滑右移自身宽度的 18%，提示点击可进入详情。
class EditorialHairlineRow extends StatefulWidget {
  /// 创建无卡片杂志目录式列表行。
  const EditorialHairlineRow({
    // 组件标识键（`ProjectsSectionView` 传入 `FlspTestKeys.projectRow(project.slug)` 供自动化测试定位）。
    super.key,
    // 列表行主标题（来自 `ProjectDto.title`）。
    required this.title,
    // 暖日落橙胶囊分类标签（来自 `ProjectDto.category`，如 `'全栈架构'`、`'AI 工程'`）。
    required this.categoryTag,
    // 可选单行副标题（来自 `ProjectDto.subtitle`），空间不足时末尾自动省略。
    this.subtitle,
    // 可选尾部附加组件（`ProjectsSectionView` 传入独立的 `_LikePill` 点赞胶囊）。
    this.trailing,
    // 是否处于选中高亮状态（例如当前行正是顶部封面横幅正在预览的项目）。
    this.isSelected = false,
    // 点击整行时的回调（`ProjectsSectionView` 传入 `() => widget.onProjectSelected(project)` 打开详情）。
    this.onTap,
    // 鼠标移入或移出整行时的回调（`ProjectsSectionView` 据此更新 `_hoveredSlug` 以切换顶部封面预览横幅）。
    this.onHoverChanged,
  });

  /// 列表行主标题（如项目名称）。
  final String title;

  /// 暖日落橙胶囊分类标签（如 `'全栈架构'`、`'AI 工程'`、`'云原生'`）。
  final String categoryTag;

  /// 可选单行副标题，空间不足时末尾自动显示省略号。
  final String? subtitle;

  /// 可选尾部附加徽章组件（如行尾点赞胶囊）。
  final Widget? trailing;

  /// 是否处于选中高亮状态（例如正在顶部横幅预览或右侧详情区查看这一项）。
  final bool isSelected;

  /// 点击整行时的回调，通常用于跳转到 `/projects/:slug` 局域详情页。
  final VoidCallback? onTap;

  /// 鼠标移入或移出整行时的回调，可供父级切换悬停封面预览图。
  final ValueChanged<bool>? onHoverChanged;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建保存 `_hovered` 状态的私有 State；无等效替代注解。
  @override
  State<EditorialHairlineRow> createState() => _EditorialHairlineRowState();
}

/// `EditorialHairlineRow` 的私有状态类，仅保存桌面鼠标是否悬停在当前行上的布尔标志 `_hovered`。
class _EditorialHairlineRowState extends State<EditorialHairlineRow> {
  // 当前鼠标是否正停在整行区域上，用于驱动淡青底光与右向箭头位移。
  bool _hovered = false;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，组装指针悬停感知、整行点击热区、隐式底光与底部 1px 渐变细线；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 鼠标悬停或外部指定选中任意其一成立时，整行进入高亮态。
    final active = _hovered || widget.isSelected;

    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：当 `onTap` 非空时切换成手型光标，并在鼠标移入和移出时更新 `_hovered` 及通知外部 `onHoverChanged`。
    return MouseRegion(
      cursor: widget.onTap != null
          ? SystemMouseCursors.click
          : MouseCursor.defer,
      onEnter:
          (
            // 指针进入事件对象，本处只需把悬停状态置为 `true` 并通知父级。
            _,
          ) {
            setState(() => _hovered = true);
            widget.onHoverChanged?.call(true);
          },
      onExit:
          (
            // 指针移出事件对象，本处只需把悬停状态置为 `false` 并通知父级。
            _,
          ) {
            setState(() => _hovered = false);
            widget.onHoverChanged?.call(false);
          },
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：监听整行点击并调用 `widget.onTap`；
      // 设为 `HitTestBehavior.opaque` 让标题右侧的空白区域也能响应点击（子组件如 `_LikePill` 自己的 `GestureDetector` 仍会优先截获局部点击）。
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】Column（Flutter 官方垂直线性布局）：设为 `MainAxisSize.min` 贴合内容自然高度，把上方列表条和下方 1px 水平分割线紧贴排列。
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200 毫秒内平滑切换透明背景与 8% 淡荧光青悬停底光，无需手写动画控制器。
            AnimatedContainer(
              duration: const Duration(milliseconds: 200),
              curve: Curves.easeOutCubic,
              padding: const EdgeInsets.symmetric(vertical: 15, horizontal: 12),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(10),
                color: active
                    ? tokens.accentCyan.withValues(alpha: 0.08)
                    : Colors.transparent,
              ),
              // 【Widget】Row（Flutter 官方水平线性布局）：把左侧弹性标题列与右侧固定宽度的分类胶囊、附加徽标和右向箭头排在同一行。
              child: Row(
                children: <Widget>[
                  // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除右侧胶囊、徽标和箭头后剩余的水平宽度全部交给标题区，防止长标题撑破整行。
                  Expanded(
                    // 【Widget】Column（Flutter 官方垂直线性布局）：把项目主标题和可选的单行副标题左对齐竖直堆叠。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text（Flutter 官方文本组件）：渲染项目主标题，悬停或选中时提亮为满亮度暖米白色，常态保持 90% 亮度。
                        Text(
                          widget.title,
                          style: TextStyle(
                            color: active
                                ? tokens.textPrimary
                                : tokens.textPrimary.withValues(alpha: 0.90),
                            fontSize: 15.5,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        // 仅当副标题非空时渲染 3px 间隔与单行省略副标题。
                        if (widget.subtitle != null &&
                            widget.subtitle!.isNotEmpty) ...<Widget>[
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：在主标题和副标题之间隔出 3 像素紧凑间距。
                          const SizedBox(height: 3),
                          // 【Widget】Text（Flutter 官方文本组件）：渲染单行项目副标题，限制最多一行并在超长时末尾显示省略号。
                          Text(
                            widget.subtitle!,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: TextStyle(
                              color: tokens.textSecondary,
                              fontSize: 12.5,
                            ),
                          ),
                        ],
                      ],
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在标题区与右侧分类胶囊之间留出 12 像素水平间隔。
                  const SizedBox(width: 12),
                  // 【Widget】Container（Flutter 官方装饰容器）：画出暖日落橙色调的全圆角分类标签胶囊。
                  Container(
                    padding: const EdgeInsets.symmetric(
                      horizontal: 9,
                      vertical: 4,
                    ),
                    decoration: BoxDecoration(
                      borderRadius: BorderRadius.circular(999),
                      color: tokens.accentOrange.withValues(alpha: 0.14),
                      border: Border.all(
                        color: tokens.accentOrange.withValues(alpha: 0.42),
                      ),
                    ),
                    // 【Widget】Text（Flutter 官方文本组件）：用小号等宽字体展示项目的暖橙色分类名称。
                    child: Text(
                      widget.categoryTag,
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentOrange,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                  // 仅当调用方传入尾部附加组件（如点赞胶囊）时才渲染间隔与该组件。
                  if (widget.trailing != null) ...<Widget>[
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：在分类胶囊与尾部自定义徽标之间留出 12 像素间距。
                    const SizedBox(width: 12),
                    widget.trailing!,
                  ],
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在最右侧箭头前留出 8 像素间距。
                  const SizedBox(width: 8),
                  // 【Widget】AnimatedSlide（Flutter 官方隐式位移过渡组件）：悬停或选中时在 200 毫秒内把箭头向右轻推自身宽度的 18%，
                  // 底层只改绘制平移矩阵而不触发布局重算，直观提示可以点击进入详情。
                  AnimatedSlide(
                    duration: const Duration(milliseconds: 200),
                    offset: active ? const Offset(0.18, 0) : Offset.zero,
                    // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制右向圆角箭头，悬停或选中时点亮为荧光青色。
                    child: Icon(
                      Icons.arrow_forward_rounded,
                      size: 16,
                      color: active ? tokens.accentCyan : tokens.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
            // 【Widget】Container（Flutter 官方装饰盒组件）：在每条列表行底部画出 1 像素高的青橙水平渐变极细分割线。
            Container(
              height: 1,
              decoration: BoxDecoration(gradient: tokens.horizontalDivider),
            ),
          ],
        ),
      ),
    );
  }
}

// 【分区】轻量静态深青半透明底板

/// 轻量静态半透明深青底板容器，用于访客留言表单底板（`visitor_section_view.dart`）与 AI 数字分身回复/思考气泡（`twin_chat_section_view.dart`）。
///
/// 【对比学习】相比带有悬停动画和鼠标感知的 `GlassCard`（`fl_pkg_widget/lib/src/components/glass_card.dart`），
/// 本组件是无状态的 `StatelessWidget`，省去了 `MouseRegion`、`_hovered` 状态、`AnimatedContainer` 和 `AnimatedScale` 的节点层级，
/// 适合表单打字区与静态气泡这类不需要悬停缩放反馈的区域，既稳重又降低构建开销。
/// 【规则级别】《架构取舍》 静态玻璃容器优先选 `FlspGlassSurface`，需要悬停反馈再选 `GlassCard`。
class FlspGlassSurface extends StatelessWidget {
  /// 创建轻量静态深青半透明底板容器。
  const FlspGlassSurface({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 被玻璃底板包裹的内部子组件（如 `Form` 或聊天气泡 `Column`）。
    required this.child,
    // 容器四周内边距（默认 `18px`，气泡和表单可按紧凑度自定义）。
    this.padding = const EdgeInsets.all(18),
    // 可选自定义圆角半径；未传入时默认读取 `context.flspTokens.cardRadius`（`16px`）。
    this.borderRadius,
    // 可选自定义边框颜色；未传入时默认读取 `context.flspTokens.panelCardBorder`。
    this.borderColor,
  });

  /// 被玻璃底板包裹的内部子组件。
  final Widget child;

  /// 容器四周内边距（默认 `18px`）。
  final EdgeInsetsGeometry padding;

  /// 可选自定义圆角半径，未传入时默认使用 `context.flspTokens.cardRadius`。
  final double? borderRadius;

  /// 可选自定义边框颜色，未传入时默认使用 `context.flspTokens.panelCardBorder`。
  final Color? borderColor;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，直接渲染单层深青半透明圆角容器；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取全局默认底色、圆角与边框色。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】Container（Flutter 官方组合式装饰容器）：一次完成内边距、深青半透明底色、圆角与 1px 细边框绘制，无多余动画或手势节点。
    return Container(
      padding: padding,
      decoration: BoxDecoration(
        color: tokens.panelCardSurface,
        borderRadius: BorderRadius.circular(borderRadius ?? tokens.cardRadius),
        border: Border.all(color: borderColor ?? tokens.panelCardBorder),
      ),
      child: child,
    );
  }
}
