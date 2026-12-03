// =============================================================================
// 【L1 文件定位】Stage 4 杂志画廊式专栏骨架、极细分割线交互列表行与静态玻璃表面
// -----------------------------------------------------------------------------
// - 视觉设计规范（完整内化 `vision.md` Stage 4 杂志排版体系）：
//   1) `EditorialColumn`：承载右侧 72% 横向多列画廊中的每一栏（`01 项目` / `02 技能` / `03 邀约` / `04 AI 分身`），
//      顶部预留 `92px` 呼吸区确保永不被悬浮胶囊顶栏遮挡，右侧附带 `1px` 青->橙流光竖线分隔邻栏；
//   2) `EditorialHairlineRow`：`01` 精选作品集专属无卡片极简列表行，悬停时点亮淡青底光并让右侧箭头
//      经 `AnimatedSlide` 平滑右移 `18%`，底部以 `1px` 青->橙极细水平线收束；
//   3) `FlspGlassSurface`：表单底板与 AI 聊天气泡使用的轻量静态深青半透明容器（零额外状态开销）。
// - 上下游联动：被 `fl_app_client/lib/pages/widgets/` 下的全部 4 个专栏视图与项目详情页复用。
// =============================================================================

import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

/// 【Widget】`EditorialColumn`（本包自定义 Stage 4 杂志画廊专栏骨架）：统一排布每一栏的序号标题页眉、可独立滚动的正文区以及桌面端右侧细分割线。
///
/// - 职责：统一规范每个专栏的编号（`01`–`04`）、主副标题、右上角操作槽（`trailingHeader`）、
///   主体可滚动区域弹性占位以及桌面端右侧 `1px` 竖向分割线。
/// - 布局约束契约：父级必须提供**有界高度（Bounded Height）**（如桌面横滑画廊全屏高度），
///   以便内部 `Expanded(child: child)` 将扣除页眉后的精确剩余高度交给 `ListView` / 表单 / 聊天框独立纵滚！
class EditorialColumn extends StatelessWidget {
  const EditorialColumn({
    super.key,
    required this.indexLabel,
    required this.title,
    required this.subtitle,
    required this.child,
    this.trailingHeader,
    this.showRightDivider = true,
    this.topPadding = 92,
  });

  /// 专栏等宽序号标识（如 `'01'`、`'02'`、`'03'`、`'04'`）。
  final String indexLabel;

  /// 专栏暖白粗体主标题（如 `'精选项目'`、`'技能矩阵'`）。
  final String title;

  /// 专栏青灰副标题说明文案。
  final String subtitle;

  /// 专栏主体内容（放入 `Expanded` 内，接收剩余全部垂直高度，支持内部列表独立滚动）。
  final Widget child;

  /// 可选右上角操作插槽（例如刷新按钮、数据来源徽标或过滤开关）。
  final Widget? trailingHeader;

  /// 是否在桌面端右侧绘制 `1px` 青->橙极细竖线分割（最后一栏 `04 AI 分身` 通常传 `false`）。
  final bool showRightDivider;

  /// 桌面端顶部安全呼吸区高度（默认 `92px` = 顶栏距顶 `16px` + 顶栏高 `54px` + 呼吸留白 `22px`）。
  final double topPadding;

  // 【注解】@override：覆写 `StatelessWidget.build`，构建自适应桌面/移动双端间距的专栏骨架。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】Row（Flutter 官方水平线性布局）：把当前专栏横向分成左侧可弹性伸展的内容主柱与右侧可选的 1 像素渐变竖线，
    // 同时用 `CrossAxisAlignment.stretch` 让右侧细线自动拉满父容器给出的整栏高度。
    return Row(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      // 【Widget】children（横向排列的两部分：弹性内容主柱与右缘竖向分割线）：共同遵循父容器传进来的整栏高度约束。
      children: <Widget>[
        // 【Widget】Expanded（Flutter 官方弹性空间占满组件）：吃满扣除右侧 1 像素细线后剩余的全部水平宽度，
        // 把明确的有限宽度传给内部的 `Column`，避免长标题在水平行里因为宽度无限而报错溢出。
        Expanded(
          // 【Widget】child（拿好固定水平宽度的专栏主体容器）：给里面的页眉与正文加上随桌面和手机端自动切换的四周留白。
          // 【Widget】Padding（Flutter 官方留白容器）：桌面端顶部空出 `topPadding` 避开悬浮导航栏，移动端收紧到 20 像素以留出更多阅读空间。
          child: Padding(
            padding: EdgeInsets.only(
              top: isMobile ? 20 : topPadding,
              left: isMobile ? 20 : 40,
              right: isMobile ? 20 : 40,
              bottom: isMobile ? 20 : 32,
            ),
            // 【Widget】child（扣完外圈留白后的专栏纵向主框架）：上方放固定高度的页眉，下方放可以独立滚动的业务内容。
            // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布专栏页眉、20 像素分隔留白与占满剩余高度的正文区域，
            // 并设置左对齐让编号、主标题和副标题形成利落的杂志版式。
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              // 【Widget】children（页眉区、呼吸留白槽与可滚动业务正文）：按父级提供的有界高度纵向依次排列。
              children: <Widget>[
                // 【Widget】Row（Flutter 官方水平线性布局）：把专栏页眉排成一行，左边放三段标题文字，右边按需放置外部传入的操作区 `trailingHeader`。
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  // 【Widget】children（左侧弹性标题文字组与右侧可选操作区）：避免长标题把右侧按钮挤出边界。
                  children: <Widget>[
                    // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除 `trailingHeader` 之后剩余的全部水平宽度交给左侧标题区，确保长标题和副标题自动换行。
                    Expanded(
                      // 【Widget】child（左对齐的三层专栏页眉文字块）：自上而下依次展示专栏编号、主标题和说明副标题。
                      // 【Widget】Column（Flutter 官方垂直线性布局）：把等宽编号、醒目主标题和青灰副标题紧凑地竖直叠放在一起。
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: <Widget>[
                          // 【Widget】Text（Flutter 官方文本渲染组件）：使用等宽 `monoStyle` 渲染专栏编号（`01`–`04`），拉大字距 `1.6` 增强索引感。
                          Text(
                            indexLabel,
                            style: tokens.monoStyle(
                              fontSize: 12,
                              color: tokens.textSecondary,
                              fontWeight: FontWeight.w600,
                              letterSpacing: 1.6,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：用编译期常量在编号与主标题之间隔出 8 像素垂直间距，避免额外对象分配。
                          const SizedBox(height: 8),
                          // 【Widget】Text（Flutter 官方文本渲染组件）：展示暖米白粗体专栏主标题，移动端自动降为 24 像素字号、桌面端保持 30 像素层级。
                          Text(
                            title,
                            style: TextStyle(
                              color: tokens.textPrimary,
                              fontSize: isMobile ? 24 : 30,
                              fontWeight: FontWeight.w700,
                              letterSpacing: -0.5,
                            ),
                          ),
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在主标题和副标题之间插入 6 像素的细腻垂直间隔，让字组紧密又不贴死。
                          const SizedBox(height: 6),
                          // 【Widget】Text（Flutter 官方文本渲染组件）：以青灰辅助色和 `1.5` 行高渲染专栏副标题，让多行中文说明读起来更透气。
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
                    if (trailingHeader != null) ...<Widget>[
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在左侧标题文字与右侧自定义操作槽之间隔出 16 像素安全水平间距。
                      const SizedBox(width: 16),
                      trailingHeader!,
                    ],
                  ],
                ),
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在固定页眉区域与下方业务正文之间留出 20 像素的清晰呼吸距离。
                const SizedBox(height: 20),
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除页眉后剩余的全部垂直高度直接交给外部传入的业务 `child`，让内部的列表或聊天区拿到有界高度并独立滚动。
                Expanded(
                  // 【Widget】child（外部传入的专栏正文业务视图）：在分到的有界高度区域里自由纵向滚动，不会撑破外层垂直布局。
                  child: child,
                ),
              ],
            ),
          ),
        ),
        if (showRightDivider && !isMobile)
          // 【Widget】Container（Flutter 官方组合式装饰容器）：把 `1` 像素固定宽度、上下 `28` 像素缩进留白和青橙竖向渐变合在一起，
          // 画出桌面端分隔相邻杂志专栏的极细竖线；这里同时需要尺寸、边距与渐变画刷，用 `Container` 一步写清最简洁。
          Container(
            width: 1,
            margin: const EdgeInsets.symmetric(vertical: 28),
            decoration: BoxDecoration(gradient: tokens.panelDivider),
          ),
      ],
    );
  }
}

/// 【Widget】`EditorialHairlineRow`（本包自定义杂志式极细分割线交互列表行）：用于在作品集列表里展示悬停亮青光且箭头轻推的无卡片索引行。
///
/// - 职责：用于 `01` 精选作品集列表，呈现高品味无卡片杂志索引条；点击后触发右侧面板局域路由 `/projects/:slug`。
/// - 动效组合（隐式动画双联动）：
///   1) `AnimatedContainer`：悬停/选中时平滑点亮 `8%` 荧光青底光与微圆角；
///   2) `AnimatedSlide`：悬停/选中时最右侧箭头图标向右轻推 `18%` 自身宽度，传递清晰“可进入详情”微交互暗示！
class EditorialHairlineRow extends StatefulWidget {
  const EditorialHairlineRow({
    super.key,
    required this.title,
    required this.categoryTag,
    this.subtitle,
    this.trailing,
    this.isSelected = false,
    this.onTap,
    this.onHoverChanged,
  });

  /// 项目主标题。
  final String title;

  /// 暖日落橙胶囊分类标签（如 `'全栈架构'`、`'AI 工程'`、`'云原生'`）。
  final String categoryTag;

  /// 可选单行项目副标题（超长自动末尾省略号截断）。
  final String? subtitle;

  /// 可选尾部附加指示器（如点赞数/浏览量迷你徽标）。
  final Widget? trailing;

  /// 是否处于当前选中激活态（例如局域路由正展示该项目详情）。
  final bool isSelected;

  /// 点击列表行回调（通常跳转 `/projects/:slug`）。
  final VoidCallback? onTap;

  /// 鼠标悬停状态变化回调（可联动预览或 3D 舞台交互）。
  final ValueChanged<bool>? onHoverChanged;

  // 【注解】@override：覆写 `StatefulWidget.createState`，创建持有 `_hovered` 状态的私有 State。
  @override
  State<EditorialHairlineRow> createState() => _EditorialHairlineRowState();
}

class _EditorialHairlineRowState extends State<EditorialHairlineRow> {
  bool _hovered = false;

  // 【注解】@override：覆写 `State.build`，组装指针悬停、整行点击热区、隐式底光与底部 1px 渐变细线。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final active = _hovered || widget.isSelected;

    // 【Widget】MouseRegion（Flutter 官方桌面指针悬停感知器）：在可点击时把鼠标指针变成手型，并在移入和移出时同步更新内部 `_hovered` 悬停态与外部 `onHoverChanged` 回调。
    return MouseRegion(
      cursor: widget.onTap != null
          ? SystemMouseCursors.click
          : MouseCursor.defer,
      onEnter: (_) {
        setState(() => _hovered = true);
        widget.onHoverChanged?.call(true);
      },
      onExit: (_) {
        setState(() => _hovered = false);
        widget.onHoverChanged?.call(false);
      },
      // 【Widget】child（放进悬停感知区里的整行点击容器）：把整条列表行包成统一的交互区域来响应点击。
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：把外部传入的 `onTap` 接到整行上，并用 `HitTestBehavior.opaque` 确保点到文字旁边的透明空白处也能触发跳转。
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（包裹内容条与底部分割线的紧凑纵向列）：按自身内容的真实高度贴合展开。
        // 【Widget】Column（Flutter 官方垂直线性布局）：设置 `MainAxisSize.min` 只占实际内容高度，让整行能安全地放进任意列表里。
        child: Column(
          mainAxisSize: MainAxisSize.min,
          // 【Widget】children（上方可悬停发光的列表内容条与下方 1 像素极细水平分割线）：上下紧贴排成一条杂志目录项。
          children: <Widget>[
            // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200 毫秒内平滑切换整行的透明底色与淡荧光青悬停底光，省去手写动画控制器。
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
              // 【Widget】child（横向串联主副标题、分类胶囊、尾部附加徽标与右向箭头的内容行）：宽度随列表行自适应。
              // 【Widget】Row（Flutter 官方水平线性布局）：把左侧弹性标题列与右侧固定宽度的分类胶囊、附加组件和箭头排在同一水平线上。
              child: Row(
                children: <Widget>[
                  // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除右侧胶囊、尾部徽标和箭头后剩下的水平宽度全交给标题区，防止长项目名把行撑破。
                  Expanded(
                    // 【Widget】child（左对齐的主副标题纵向文本组）：在分配到的有限宽度内排布，超出宽度时可正常截断省略。
                    // 【Widget】Column（Flutter 官方垂直线性布局）：把项目主标题与可选的单行副标题自上而下整齐堆叠在一起。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text（Flutter 官方文本渲染组件）：渲染项目主标题，当鼠标悬停或条目被选中时自动提亮到满亮度暖米白色。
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
                        if (widget.subtitle != null &&
                            widget.subtitle!.isNotEmpty) ...<Widget>[
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在项目主标题和副标题之间隔出 3 像素紧凑行距。
                          const SizedBox(height: 3),
                          // 【Widget】Text（Flutter 官方文本渲染组件）：渲染单行项目副标题，通过限制最多一行与末尾省略号防止窄屏下文字换行撑乱行高。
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
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在左侧标题区和右侧分类胶囊之间留出 12 像素水平间隔。
                  const SizedBox(width: 12),
                  // 【Widget】Container（Flutter 官方组合式装饰容器）：把内边距、全圆角底色和细描边组合起来，画出暖日落橙色调的分类标签胶囊。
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
                    // 【Widget】child（放在分类胶囊里的标签文字）：紧贴胶囊内边距居中展示项目所属领域。
                    // 【Widget】Text（Flutter 官方文本渲染组件）：用小号等宽字体呈现暖橙色分类标签，方便访客一眼区分项目技术方向。
                    child: Text(
                      widget.categoryTag,
                      style: tokens.monoStyle(
                        fontSize: 11,
                        color: tokens.accentOrange,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                  if (widget.trailing != null) ...<Widget>[
                    // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在分类胶囊与外部传入的尾部点赞或统计徽标之间插入 12 像素间隔。
                    const SizedBox(width: 12),
                    widget.trailing!,
                  ],
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在尾部箭头图标前面空出 8 像素留白，避免图标和左侧元素贴得太紧。
                  const SizedBox(width: 8),
                  // 【Widget】AnimatedSlide（Flutter 官方隐式相对位移过渡组件）：悬停或选中时在 200 毫秒内把箭头向右轻推自身宽度的 18%，
                  // 底层只改绘制平移矩阵不会触发布局重排，给用户明确“点击可进入详情”的微交互暗示。
                  AnimatedSlide(
                    duration: const Duration(milliseconds: 200),
                    offset: active ? const Offset(0.18, 0) : Offset.zero,
                    // 【Widget】child（接受右移微交互动画的箭头图标）：在悬停或选中状态下同步切换成高亮荧光青色。
                    // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制圆润右向箭头 `Icons.arrow_forward_rounded`，引导访客点击展开项目详情。
                    child: Icon(
                      Icons.arrow_forward_rounded,
                      size: 16,
                      color: active ? tokens.accentCyan : tokens.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
            // 【Widget】Container（Flutter 官方装饰盒组件）：在每条项目行底部铺设 1 像素高的青橙水平渐变极细分割线，勾勒杂志目录层次感。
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

/// 【Widget】`FlspGlassSurface`（本包自定义轻量静态深青半透明表面容器）：面向表单底板与聊天气泡提供无动画、无悬停状态的极简玻璃背景。
///
/// - 职责：用于访客表单底板、AI 数字分身聊天气泡与信息摘要面板。
/// - 对比取舍：与 `GlassCard` 相比，本组件为纯 `StatelessWidget`，省去了 `MouseRegion`、`_hovered` 状态、
///   `AnimatedContainer` 与 `AnimatedScale` 的节点层级，在无需悬停微交互的场景下内存与构建开销更极致！[取舍]
class FlspGlassSurface extends StatelessWidget {
  const FlspGlassSurface({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(18),
    this.borderRadius,
    this.borderColor,
  });

  /// 被玻璃底板包裹的内部子树。
  final Widget child;

  /// 内边距（默认四边 `18px`）。
  final EdgeInsetsGeometry padding;

  /// 可选圆角半径（未传时使用主题 `tokens.cardRadius`）。
  final double? borderRadius;

  /// 可选描边颜色（未传时使用主题 `tokens.panelCardBorder`）。
  final Color? borderColor;

  // 【注解】@override：覆写 `StatelessWidget.build`，直接渲染单层深青半透明圆角容器。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】Container：合并 `padding` 与圆角半透明深青 `BoxDecoration`，零动画与手势开销。
    return Container(
      padding: padding,
      decoration: BoxDecoration(
        color: tokens.panelCardSurface,
        borderRadius: BorderRadius.circular(borderRadius ?? tokens.cardRadius),
        border: Border.all(color: borderColor ?? tokens.panelCardBorder),
      ),
      // 【Widget】child（放进静态玻璃底板内部的业务内容）：让外层容器把表单或气泡内容直接包在里面并留出四周内边距。
      child: child,
    );
  }
}
