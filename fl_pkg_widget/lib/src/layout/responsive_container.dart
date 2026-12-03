// =============================================================================
// 【L1 文件定位】响应式断点布局容器与自适应多列栅格（`LayoutBuilder` 容器查询教学标杆）
// -----------------------------------------------------------------------------
// - 职责：依据**父级真实可用宽度**（而非整张浏览器窗口宽度）动态调整安全边距与多列栅格列数，
//   完美适配 Stage 4「右侧 72% 杂志面板」、独立窄专栏（420~560px）以及移动端 `<768px` 单列降级。
// - 核心布局认知辨析：为什么必须用 `LayoutBuilder` 而不是只读 `MediaQuery.sizeOf(context)`？
//   * `MediaQuery.sizeOf(context)` 反映的是「整个浏览器视口总宽」（如 1440px）；
//   * 在 Stage 4 分屏布局中，右侧面板仅占 72% 宽，单个专栏实际只有 ~480px 宽；
//   * 若卡片栅格误盯 `MediaQuery`，在 480px 专栏里也会硬排 3 列导致严重挤压与 RenderFlex 溢出！
//   * `LayoutBuilder` 获取父级传入的真实 `BoxConstraints.maxWidth`，实现 CSS Container Query 级别自适应。
// - 上下游联动：被 `fl_app_client` 的 `SkillsColumnView`（技能分析卡片）与项目详情统计区复用。
// =============================================================================

import 'package:material_ui/material_ui.dart';

/// 【Widget】`ResponsiveContainer`（本包自定义最大阅读宽度居中容器）：按父容器实际宽度自动限制最大阅读宽度并调整左右留白。
///
/// - 职责：在超宽显示器上封顶内容最大阅读宽度（默认 `1120px`）并自动居中，同时按容器实际宽度
///   阶梯式调整左右呼吸留白（`<520 -> 12px` / `<900 -> 20px` / `>=900 -> 28px`）。
/// - 选型：`StatelessWidget` 无内部可变状态，完全由父级布局约束与构造参数确定性渲染。
class ResponsiveContainer extends StatelessWidget {
  const ResponsiveContainer({
    super.key,
    required this.child,
    this.maxWidth = 1120,
    this.padding,
  });

  /// 被包裹的内容子树（将获得封顶最大宽度与自适应水平边距约束）。
  final Widget child;

  /// 内容区最大阅读宽度上限（默认 `1120px`，防止超宽带鱼屏单行文字过长影响阅读体验）。
  final double maxWidth;

  /// 可选自定义内边距；未传时按容器可用宽度自动计算三档响应式水平边距。
  final EdgeInsetsGeometry? padding;

  // 【注解】@override：覆写 `StatelessWidget.build`，静态校验签名防止拼写或返回类型错误。
  @override
  Widget build(BuildContext context) {
    // 【Widget】LayoutBuilder（Flutter 官方布局期尺寸约束感知器）：在布局阶段实时拿到父容器传进来的真实可用宽度 `BoxConstraints`，
    // 而不是盲目读取整张浏览器窗口的 `MediaQuery`，这样无论放在全屏还是窄侧栏里都能准确算出合适的左右留白。
    return LayoutBuilder(
      builder: (context, constraints) {
        final availableWidth = constraints.maxWidth;
        final horizontalPadding = availableWidth < 520
            ? 12.0
            : availableWidth < 900
            ? 20.0
            : 28.0;

        // 【Widget】Align（Flutter 官方单子对齐定位组件）：把限宽后的内容区顶部居中摆放，同时放松父级可能传来的紧约束，
        // 避免外层硬把内部的 `ConstrainedBox` 撑爆；相比会垂直居中的 `Center`，它能让内容从顶部自然往下排布。
        return Align(
          alignment: Alignment.topCenter,
          // 【Widget】child（放宽尺寸限制后居中放置的内容柱）：交给里面的 `ConstrainedBox` 把最大阅读宽度封顶在 `maxWidth`。
          // 【Widget】ConstrainedBox（Flutter 官方额外尺寸约束施加器）：只负责给子组件加上最大宽度上限，不增加任何背景绘制负担，比 `Container` 更轻量。
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: maxWidth),
            // 【Widget】child（宽度已经封顶的内容区）：继续往里套一层随容器宽度动态变化的左右呼吸留白。
            // 【Widget】Padding（Flutter 官方轻量留白容器）：从父级可用宽度里扣掉四周内边距后再把剩余空间交给业务内容，只做留白不产生多余绘制层。
            child: Padding(
              padding:
                  padding ??
                  EdgeInsets.symmetric(horizontal: horizontalPadding),
              // 【Widget】child（外部传入的最终业务内容）：拿到扣除左右留白与最大宽度限制后的精确空间来自由排版。
              child: child,
            ),
          ),
        );
      },
    );
  }
}

/// 【Widget】`ResponsiveGrid`（本包自定义防溢出自适应多列流式栅格）：依据父级实时宽度自动计算列数并让每张卡片高度随内容自然伸缩。
///
/// - 为什么在列表内部嵌套多列卡片时选用 `LayoutBuilder + Wrap`，而不是 `GridView.count(shrinkWrap: true)`？
///   【原理 / 性能与排版取舍】[取舍]
///   1) `GridView` 强迫每个格子锁定固定宽高比（`childAspectRatio`），中文多行摘要在不同屏宽下极易垂直溢出红黄条；
///   2) `shrinkWrap: true` 会迫使 `GridView` 一次性测量全部子项，既丧失懒加载优势又易引发嵌套滚动冲突；
///   3) `LayoutBuilder + Wrap` 精确计算每列宽度 `(maxWidth - spacing * (cols - 1)) / cols`，
///      同时高度随内容自然伸缩（Intrinsic Height），零溢出、零嵌套滚轮抢夺！
class ResponsiveGrid extends StatelessWidget {
  const ResponsiveGrid({
    super.key,
    required this.children,
    this.minItemWidth = 220,
    this.maxColumns = 3,
    this.spacing = 12,
    this.runSpacing = 12,
  });

  /// 栅格内的全部子卡片列表。
  final List<Widget> children;

  /// 单列卡片期望的最小舒适宽度（像素），决定容器变窄时何时自动折行降列。
  final double minItemWidth;

  /// 允许排布的最大列数上限（默认 3 列）。
  final int maxColumns;

  /// 同行相邻卡片之间的水平列间距。
  final double spacing;

  /// 相邻两行卡片之间的垂直行间距。
  final double runSpacing;

  // 【注解】@override：覆写 `StatelessWidget.build`，依据父级真实宽度实时排布多列栅格。
  @override
  Widget build(BuildContext context) {
    if (children.isEmpty) {
      // 【Widget】SizedBox.shrink（Flutter 官方零尺寸空占位组件）：列表为空时直接返回一个编译期零宽高空盒子，避免无意义地进入 `LayoutBuilder` 与 `Wrap` 测量流程。
      return const SizedBox.shrink();
    }
    // 【Widget】LayoutBuilder（Flutter 官方布局期尺寸约束感知器）：监听父容器真实可用宽度的变化，动态重新计算当前能放几列以及每张卡片的精确像素宽度。
    return LayoutBuilder(
      builder: (context, constraints) {
        // 防御性判断 `isFinite`：若外层意外处于无界水平滚动容器内，则回退为单列 `minItemWidth` 防止 `NaN/Infinity` 崩溃
        final maxWidth = constraints.maxWidth.isFinite
            ? constraints.maxWidth
            : minItemWidth;
        // 数学推导：若放 N 列需满足 N*minItemWidth + (N-1)*spacing <= maxWidth -> N <= (maxWidth+spacing)/(minItemWidth+spacing)
        final rawCols = ((maxWidth + spacing) / (minItemWidth + spacing))
            .floor();
        final columns = rawCols.clamp(1, maxColumns);
        final itemWidth = (maxWidth - spacing * (columns - 1)) / columns;

        // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：按行依次排布全部卡片并在单行放不下时自动折到下一行，
        // 同时用 `spacing` 和 `runSpacing` 控制列间距与行间距，比固定宽高比的 `GridView` 更适合多行文字卡片，不会把高卡片切掉或报溢出。
        return Wrap(
          spacing: spacing,
          runSpacing: runSpacing,
          // 【Widget】children（等宽但不限高的卡片列表）：把外部传入的每张卡片包进定宽 `SizedBox`，让宽度严格对齐列宽、高度按内容自然撑开。
          children: <Widget>[
            for (final child in children)
              // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：只把宽度锁死在刚算出的 `itemWidth`，不限制高度，让内部文字和元素自由撑高。
              SizedBox(width: itemWidth, child: child),
          ],
        );
      },
    );
  }
}
