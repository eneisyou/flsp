// =============================================================================
// 【文件定位】响应式宽度约束容器与自适应多列栅格（fl_pkg_widget/lib/src/layout/responsive_container.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 布局基础组件（layout/）。
// - 【作用与原理】
//   本文件提供 `ResponsiveContainer` 和 `ResponsiveGrid` 两个无状态布局组件，全部依据父容器传入的
//   真实可用宽度（`BoxConstraints.maxWidth`）来动态决定左右留白和卡片列数，而不是盲目读取整张浏览器窗口宽度。
// - 【对比学习】
//   为什么必须用 `LayoutBuilder` 而不是只看 `MediaQuery.sizeOf(context)`？
//   因为 `MediaQuery.sizeOf(context)` 反映的是整个浏览器窗口总宽（例如 1440px），而在 Stage 4 分屏布局里，
//   右侧面板只占 72% 宽，单个专栏实际只有约 480px 宽。如果卡片栅格误看整屏宽度，就会在 480px 窄栏里硬排 3 列，
//   立刻造成内容挤压和溢出报错；使用 `LayoutBuilder` 就能像 CSS Container Query 一样按实际容器宽度精确排布。
// - 【调用链路】
//   被 `SkillsSectionView`（技能分析卡片）与 `ScopedProjectDetailView`（项目详情主容器）直接复用。
// =============================================================================

import 'package:material_ui/material_ui.dart';

// 【分区】最大阅读宽度居中容器

/// 最大阅读宽度居中容器，在宽屏显示器上封顶内容区最大宽度（默认 `1120px`）并自动居中，同时按容器实际宽度阶梯调整左右留白。
///
/// 【作用与原理】本组件没有任何内部可变状态，完全由父容器的布局约束与构造参数决定渲染结果，因此继承 `StatelessWidget`。
class ResponsiveContainer extends StatelessWidget {
  const ResponsiveContainer({
    super.key,
    required this.child,
    this.maxWidth = 1120,
    this.padding,
  });

  /// 被包裹的业务内容子树，会获得封顶最大宽度与自适应左右留白。
  final Widget child;

  /// 内容区最大阅读宽度上限（默认 `1120px`），避免在超宽显示器上出现过长的单行文字。
  final double maxWidth;

  /// 可选的自定义内边距；未传入时按容器可用宽度自动计算三档水平留白（`<520 -> 12px`、`<900 -> 20px`、`>=900 -> 28px`）。
  final EdgeInsetsGeometry? padding;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，依据父级真实可用宽度排布居中限宽容器。
  @override
  Widget build(BuildContext context) {
    // 【Widget】LayoutBuilder（Flutter 官方布局期约束感知组件）：在布局阶段读取父容器传来的真实 `BoxConstraints`，
    // 这样无论组件放在全屏详情页还是窄侧栏里，都能按实际可用宽度算出合适的左右留白。
    return LayoutBuilder(
      builder: (context, constraints) {
        final availableWidth = constraints.maxWidth;
        final horizontalPadding = availableWidth < 520
            ? 12.0
            : availableWidth < 900
            ? 20.0
            : 28.0;

        // 【Widget】Align（Flutter 官方单子对齐容器）：把限宽后的内容区顶部居中摆放，同时把父级传下来的紧约束放松为松约束，
        // 避免外层强行把内部的 `ConstrainedBox` 撑到满宽；相比垂直居中的 `Center`，它能让内容从顶部自然向下展开。
        return Align(
          alignment: Alignment.topCenter,
          // 【Widget】ConstrainedBox（Flutter 官方额外尺寸约束器）：只负责把子组件的最大宽度封顶在 `maxWidth`，不增加背景绘制开销，比 `Container` 更轻量。
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: maxWidth),
            // 【Widget】Padding（Flutter 官方留白组件）：从封顶后的可用宽度里扣除四周留白，再把剩余空间交给外部传入的 `child` 排版。
            child: Padding(
              padding:
                  padding ??
                  EdgeInsets.symmetric(horizontal: horizontalPadding),
              child: child,
            ),
          ),
        );
      },
    );
  }
}

// 【分区】防溢出自适应多列流式栅格

/// 防溢出自适应多列流式栅格，按父容器实际宽度自动决定列数，并让每张卡片的高度随自身内容自然撑开。
///
/// 【对比学习】为什么在可滚动页面里排布多列卡片时选用 `LayoutBuilder + Wrap`，而不是 `GridView.count(shrinkWrap: true)`？
/// 1. `GridView` 会强制所有格子使用固定宽高比（`childAspectRatio`），遇到中文多行文字在不同屏幕宽度下换行时很容易触发垂直溢出；
/// 2. `shrinkWrap: true` 会迫使 `GridView` 一次性测量所有子项，既失去懒加载收益，也容易和外层滚动视图争夺滚轮事件；
/// 3. `LayoutBuilder + Wrap` 先精确算出每列宽度 `(maxWidth - spacing * (cols - 1)) / cols`，再把高度留给每张卡片按内容自由撑开，彻底告别溢出与嵌套滚动冲突。
/// 【规则级别】[架构取舍] 适合数据量不大、每张卡片文字行数不固定的统计卡片和技能卡片区域。
class ResponsiveGrid extends StatelessWidget {
  const ResponsiveGrid({
    super.key,
    required this.children,
    this.minItemWidth = 220,
    this.maxColumns = 3,
    this.spacing = 12,
    this.runSpacing = 12,
  });

  /// 栅格内需要排布的全部子卡片列表。
  final List<Widget> children;

  /// 单列卡片期望的最小舒适宽度（像素），用来决定容器变窄时何时自动减少列数。
  final double minItemWidth;

  /// 允许同时排布的最大列数上限（默认 3 列）。
  final int maxColumns;

  /// 同一行相邻卡片之间的水平列间距。
  final double spacing;

  /// 相邻两行卡片之间的垂直行间距。
  final double runSpacing;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，依据父容器真实宽度计算列数并排布卡片。
  @override
  Widget build(BuildContext context) {
    if (children.isEmpty) {
      // 【Widget】SizedBox.shrink（Flutter 官方零尺寸空占位组件）：子列表为空时直接返回一个编译期零宽高盒子，省去后续布局计算。
      return const SizedBox.shrink();
    }
    // 【Widget】LayoutBuilder（Flutter 官方布局期约束感知组件）：实时获取父容器可用宽度，动态重新计算当前列数和每张卡片的精确像素宽度。
    return LayoutBuilder(
      builder: (context, constraints) {
        // 防御性判断 `isFinite`：万一外层是无界水平滚动容器，则回退使用 `minItemWidth` 单列排布，避免算出 `Infinity` 或 `NaN` 导致布局崩溃。
        final maxWidth = constraints.maxWidth.isFinite
            ? constraints.maxWidth
            : minItemWidth;
        // 列数推导：放 N 列需要满足 `N * minItemWidth + (N - 1) * spacing <= maxWidth`，整理得 `N <= (maxWidth + spacing) / (minItemWidth + spacing)`。
        final rawCols = ((maxWidth + spacing) / (minItemWidth + spacing))
            .floor();
        final columns = rawCols.clamp(1, maxColumns);
        final itemWidth = (maxWidth - spacing * (columns - 1)) / columns;

        // 【Widget】Wrap（Flutter 官方流式换行布局组件）：按行从左到右摆放所有子项并在放不下时自动折行，
        // 通过 `spacing` 和 `runSpacing` 控制横纵间距，同时不强行锁死卡片高度，避免多行文案被裁切或报溢出。
        return Wrap(
          spacing: spacing,
          runSpacing: runSpacing,
          children: <Widget>[
            for (final child in children)
              // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：只把单张卡片的宽度锁死为刚算出的 `itemWidth`，高度保持无上限让内容自然撑开。
              SizedBox(width: itemWidth, child: child),
          ],
        );
      },
    );
  }
}
