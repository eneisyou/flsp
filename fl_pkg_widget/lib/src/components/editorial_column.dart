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

/// 【Widget】`EditorialColumn`（自定义 Stage 4 杂志画廊专栏骨架）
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

    // 【Widget】Row（官方水平线性弹性布局）：
    //   【作用/原理】将专栏切分为「左：自适应内容主柱（`Expanded`）」+「右：可选 `1px` 竖向渐变分割线」；
    //               `CrossAxisAlignment.stretch` 迫使右侧 `1px` 细线自动撑满父级下发的整栏垂直高度！[强制]
    return Row(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      // 【Widget】children（水平两段：弹性主体柱 + 右缘 1px 分割线）：共享同一高度紧约束。
      children: <Widget>[
        // 【Widget】Expanded（官方主轴剩余空间占满组件，本质为 `Flexible(fit: FlexFit.tight)`）：
        //   【作用/原理】吃满扣除右侧 `1px` 分割线后的全部水平宽度，并把有限宽度约束传递给内部 `Column`，
        //               避免标题长文案在 `Row` 中拿到无界宽度导致溢出报错。[强制]
        Expanded(
          // 【Widget】child（水平宽度已锁定的专栏主体）：施加响应式四周留白。
          // 【Widget】Padding（官方留白容器）：桌面端预留 `topPadding(92)` 避让悬浮顶栏，移动端收紧至 `20px` 提升屏效。
          child: Padding(
            padding: EdgeInsets.only(
              top: isMobile ? 20 : topPadding,
              left: isMobile ? 20 : 40,
              right: isMobile ? 20 : 40,
              bottom: isMobile ? 20 : 32,
            ),
            // 【Widget】child（扣除边距后的专栏纵轴框架）：上固定页眉 + 下弹性内容区。
            // 【Widget】Column（官方垂直线性布局）：
            //   【作用/原理】沿纵轴自上而下排布「固定高度页眉 Row」+「20px 间距」+「吃满剩余高度的 `Expanded(child)`」；
            //               `CrossAxisAlignment.start` 令编号、主标题与副标题严格左对齐呈现杂志版式。
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              // 【Widget】children（上页眉 + 20px 呼吸槽 + 下可滚动主体）：受父级有界高度约束。
              children: <Widget>[
                // 【Widget】Row：页眉横向行，左列承载标题文字组，右槽按需挂载 `trailingHeader` 操作区。
                Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  // 【Widget】children（弹性标题文字柱 + 可选尾部操作控件）：防止长标题顶飞右侧按钮。
                  children: <Widget>[
                    // 【Widget】Expanded：为左侧标题三行文本分配扣除 `trailingHeader` 后的全部剩余水平宽度，确保自动折行。
                    Expanded(
                      // 【Widget】child（左对齐三段式专栏页眉文字柱）：序号 -> 主标题 -> 副标题。
                      // 【Widget】Column：垂直紧凑排布专栏编号、主标题与副标题。
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: <Widget>[
                          // 【Widget】Text（官方文本渲染组件）：使用等宽 `monoStyle` 渲染专栏编号（`01`–`04`），拉大字距 `1.6` 增强索引感。
                          Text(
                            indexLabel,
                            style: tokens.monoStyle(
                              fontSize: 12,
                              color: tokens.textSecondary,
                              fontWeight: FontWeight.w600,
                              letterSpacing: 1.6,
                            ),
                          ),
                          // 【Widget】SizedBox（官方轻量占位留白）：`const` 8px 垂直间距，比空 `Container` 零额外对象分配。[规范]
                          const SizedBox(height: 8),
                          // 【Widget】Text：渲染专栏暖米白主标题，移动端字号降档至 `24px`、桌面端保持 `30px` 醒目层级。
                          Text(
                            title,
                            style: TextStyle(
                              color: tokens.textPrimary,
                              fontSize: isMobile ? 24 : 30,
                              fontWeight: FontWeight.w700,
                              letterSpacing: -0.5,
                            ),
                          ),
                          // 【Widget】SizedBox：`const` 6px 标题与副标题微间距。
                          const SizedBox(height: 6),
                          // 【Widget】Text：渲染青灰辅助副标题，行高 `1.5` 提升多行中文阅读透气感。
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
                      // 【Widget】SizedBox：`const` 16px 标题与右侧操作区安全隔离间距。
                      const SizedBox(width: 16),
                      trailingHeader!,
                    ],
                  ],
                ),
                // 【Widget】SizedBox：`const` 20px 页眉与正文内容分隔留白。
                const SizedBox(height: 20),
                // 【Widget】Expanded：将扣除页眉后的全部剩余垂直高度精确下发给业务 `child`（使内部 ListView/聊天区获得有界高度可独立滚动）。[强制]
                Expanded(
                  // 【Widget】child（专栏正文业务视图）：在有界视口内自由纵滑，不撑爆外层 Column。
                  child: child,
                ),
              ],
            ),
          ),
        ),
        if (showRightDivider && !isMobile)
          // 【Widget】Container（官方组合式盒模型容器）：
          //   【作用/原理】此处同时需要固定宽度 `width: 1`、上下缩进 `margin: vertical 28` 与渐变画刷 `decoration`，
          //               用 `Container` 一步合成 `Padding + ConstrainedBox + DecoratedBox`，绘制 `1px` 青->橙极细竖线。
          //   【对比取舍】若仅做背景装饰无 margin/size 可用 `DecoratedBox`；此处多属性合一用 `Container` 更清晰。[取舍]
          Container(
            width: 1,
            margin: const EdgeInsets.symmetric(vertical: 28),
            decoration: BoxDecoration(gradient: tokens.panelDivider),
          ),
      ],
    );
  }
}

/// 【Widget】`EditorialHairlineRow`（自定义杂志式极细分割线交互列表行）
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

    // 【Widget】MouseRegion（官方桌面指针悬停感知器）：
    //   【作用/原理】管理点击手型光标并在移入/移出时同步更新内部 `_hovered` 与外部 `onHoverChanged` 回调。[强制]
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
      // 【Widget】child（受鼠标热区包裹的整行手势容器）：承载点击事件。
      // 【Widget】GestureDetector（官方点击手势识别器）：
      //   【原理】`HitTestBehavior.opaque` 让透明背景区域也能命中点击，避免用户点在空白处无反应。[规范]
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（包含内容行与底部分割线的紧凑纵向组合）：按自身内容自然定高。
        // 【Widget】Column：设置 `MainAxisSize.min` 仅包裹实际内容高度，使其可安全放入任意列表或弹窗中。
        child: Column(
          mainAxisSize: MainAxisSize.min,
          // 【Widget】children（上：悬停发光内容条；下：1px 青->橙水平极细分割线）：贴合排布。
          children: <Widget>[
            // 【Widget】AnimatedContainer（官方隐式装饰过渡容器）：
            //   【作用/原理】200ms 缓出过渡行背景色（透明 <-> 8% 荧光青底光），无需手动管理 `AnimationController`。[规范]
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
              // 【Widget】child（水平排布的标题区、分类胶囊、可选尾部徽标与箭头）：自适应宽度。
              // 【Widget】Row：横向串联左侧弹性文本列与右侧定宽标签/箭头组。
              child: Row(
                children: <Widget>[
                  // 【Widget】Expanded：将扣除右侧胶囊与箭头后的剩余水平宽度全部分配给标题区，防止长项目名溢出。
                  Expanded(
                    // 【Widget】child（左对齐主副标题纵列）：受精确最大宽度约束以支持截断。
                    // 【Widget】Column：垂直排布主标题与可选单行副标题。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Text：渲染项目主标题，激活态提升至 100% 暖米白亮度。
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
                          // 【Widget】SizedBox：`const` 3px 紧凑行距。
                          const SizedBox(height: 3),
                          // 【Widget】Text：渲染单行副标题，显式配置 `maxLines: 1` + `TextOverflow.ellipsis` 严防窄屏溢出。[规范]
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
                  // 【Widget】SizedBox：`const` 12px 标题与分类胶囊水平间距。
                  const SizedBox(width: 12),
                  // 【Widget】Container：绘制暖日落橙圆角胶囊分类标签（融合 padding、圆角背景与描边）。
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
                    // 【Widget】child（胶囊内等宽分类字样）：紧贴内边距居中。
                    // 【Widget】Text：以等宽小号字体渲染分类标签文本。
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
                    // 【Widget】SizedBox：`const` 12px 胶囊与可选尾部组件间距。
                    const SizedBox(width: 12),
                    widget.trailing!,
                  ],
                  // 【Widget】SizedBox：`const` 8px 右侧箭头前置留白。
                  const SizedBox(width: 8),
                  // 【Widget】AnimatedSlide（官方隐式相对位移过渡组件）：
                  //   【作用/原理】当 `offset` 在 `Offset.zero` 与 `Offset(0.18, 0)` 间切换时，
                  //               底层仅修改合成平移矩阵，200ms 内让箭头轻快右推 18% 自身宽度，零布局重排！
                  //   【对比取舍】相比 `SlideTransition`（需手建 Controller），隐式 `AnimatedSlide` 最适合二态悬停反馈。[规范]
                  AnimatedSlide(
                    duration: const Duration(milliseconds: 200),
                    offset: active ? const Offset(0.18, 0) : Offset.zero,
                    // 【Widget】child（执行微位移的指向箭头图标）：激活态切换为荧光青。
                    // 【Widget】Icon（官方矢量图标组件）：绘制圆润右向箭头 `Icons.arrow_forward_rounded`。
                    child: Icon(
                      Icons.arrow_forward_rounded,
                      size: 16,
                      color: active ? tokens.accentCyan : tokens.textSecondary,
                    ),
                  ),
                ],
              ),
            ),
            // 【Widget】Container：铺设 `height: 1` 全宽水平青->橙极细渐变分割线，勾勒纸媒杂志列表层次。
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

/// 【Widget】`FlspGlassSurface`（自定义轻量静态深青半透明表面容器）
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
      // 【Widget】child（受玻璃表面内边距约束的业务内容）：原样透传。
      child: child,
    );
  }
}
