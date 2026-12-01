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

/// 【Widget】`ResponsiveContainer`（自定义最大阅读宽度居中容器）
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
    // 【Widget】LayoutBuilder（官方布局期约束感知器）：
    //   【作用/原理】在 Flutter Layout Phase（布局阶段）实时获取父节点下发的 `BoxConstraints`，
    //               而非等到绘制期或盲目读取整屏 `MediaQuery`。
    //   【对比取舍】相比 `MediaQuery.sizeOf`，`LayoutBuilder` 具备组件级封装性，无论放到全屏还是窄侧栏都能精确响应。[规范]
    return LayoutBuilder(
      builder: (context, constraints) {
        final availableWidth = constraints.maxWidth;
        final horizontalPadding = availableWidth < 520
            ? 12.0
            : availableWidth < 900
            ? 20.0
            : 28.0;

        // 【Widget】Align（官方单子对齐定位组件）：
        //   【作用/原理】将受 `maxWidth` 限制的内部盒子顶部居中对齐（`Alignment.topCenter`），
        //               同时向子节点松弛（loosen）紧约束，避免父级紧约束强行拉爆 `ConstrainedBox`！
        //   【对比取舍】相比 `Center`（水平+垂直居中），`Align(topCenter)` 保证流式内容从顶部自然排布。[强制]
        return Align(
          alignment: Alignment.topCenter,
          // 【Widget】child（松弛约束下的受限内容柱）：交由 `ConstrainedBox` 封顶最大宽度。
          // 【Widget】ConstrainedBox（官方额外尺寸约束施加器）：
          //   【作用/原理】向子树叠加 `BoxConstraints(maxWidth: maxWidth)` 上限约束；
          //   【对比取舍】比功能过重的 `Container` 更轻量，明确表达“只加约束、不做绘制”。[规范]
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: maxWidth),
            // 【Widget】child（宽度已封顶的内容柱）：继续向下施加呼吸内边距。
            // 【Widget】Padding（官方留白容器）：
            //   【作用/原理】从父级可用约束中扣除四周 `padding` 后再传给 `child`，零绘制开销（不创建 Paint 层）。
            //   【对比取舍】仅需留白时优先用 `Padding` 而非 `Container`，减少一层无用 `DecoratedBox` 嵌套。[规范]
            child: Padding(
              padding:
                  padding ??
                  EdgeInsets.symmetric(horizontal: horizontalPadding),
              // 【Widget】child（最终业务内容）：接收扣除 `padding` 后的精确可用宽度约束。
              child: child,
            ),
          ),
        );
      },
    );
  }
}

/// 【Widget】`ResponsiveGrid`（自定义防溢出自适应多列流式栅格）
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
      // 【Widget】SizedBox.shrink（官方零尺寸占位组件）：
      //   【原理/性能】声明为 `const` 零宽高空盒子，避免空列表继续进入 `LayoutBuilder` 与 `Wrap` 测量阶段。[规范]
      return const SizedBox.shrink();
    }
    // 【Widget】LayoutBuilder：监听父级实际宽度变化，动态重算列数与每个子项的精确像素宽度。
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

        // 【Widget】Wrap（官方流式自动换行布局组件）：
        //   【作用/原理】沿主轴（默认水平）依次排布 `children`，单行空间不足时自动折行（Run），
        //               通过 `spacing` 控制列间距、`runSpacing` 控制行间距，天然支持不定高子卡片。
        //   【对比取舍】相比 `Row`（单行不换行易溢出）与 `GridView`（固定宽高比），最适合多行文案卡片矩阵。[取舍]
        return Wrap(
          spacing: spacing,
          runSpacing: runSpacing,
          // 【Widget】children（等宽不定高栅格项集合）：每个子项由定宽 `SizedBox` 锁定精确列宽、高度自由伸展。
          children: <Widget>[
            for (final child in children)
              // 【Widget】SizedBox（官方定尺寸约束盒）：仅固定宽度为 `itemWidth`，`height` 留空以放行内容自然撑高。
              SizedBox(width: itemWidth, child: child),
          ],
        );
      },
    );
  }
}
