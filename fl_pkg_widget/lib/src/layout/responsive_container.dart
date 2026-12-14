// =============================================================================
// 【文件定位】容器级响应式宽度约束容器与自适应多列栅格（fl_pkg_widget/lib/src/layout/responsive_container.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 布局基础组件（layout/）。
// - 【作用与原理】
//   本文件提供 `ResponsiveContainer` 和 `ResponsiveGrid` 两个无状态布局组件，全部依据父容器传入的
//   真实可用宽度（`BoxConstraints.maxWidth`）来动态计算左右留白与卡片列数，而不是盲目读取整个浏览器窗口宽度。
// - 【对比学习】
//   为什么这里必须用 `LayoutBuilder` 而不是只看 `MediaQuery.sizeOf(context)`？
//   因为 `MediaQuery.sizeOf(context)` 返回的是整个浏览器视口总宽（例如 1440px），而在 Stage 4 分屏布局中，
//   右侧杂志面板只占 72% 宽，单个专栏实际只有约 460~680px 宽。如果卡片栅格误看整屏宽度，就会在窄栏里硬排 3 列，
//   立刻造成内容挤压和溢出报错；使用 `LayoutBuilder` 按父级实际宽度计算列数，相当于 CSS Container Query 的容器级响应式效果。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 消费方：
//     - `ResponsiveContainer` 被 `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart` 用于限制项目详情正文最宽 820px；
//     - `ResponsiveGrid` 被 `fl_pkg_widget/lib/src/views/skills_section_view.dart` 用于排布 Monorepo 模块对照卡片；
//     - 两者共同由 `fl_pkg_widget/test/fl_pkg_widget_test.dart` 做无头组合渲染测试。
// =============================================================================

// 引入 Material 3 组件库，提供 `StatelessWidget`、`LayoutBuilder`、`Align`、`ConstrainedBox`、`Padding`、`Wrap` 与 `SizedBox`。
import 'package:material_ui/material_ui.dart';

// 【分区】最大阅读宽度居中容器

/// 最大阅读宽度居中容器：在宽屏上将内容区最宽封顶在 `maxWidth`（默认 `1120px`）并水平居中，同时按容器实际宽度阶梯调整左右留白。
///
/// 【作用与原理】本组件没有任何内部可变状态，完全由父容器布局约束与构造参数决定输出结果，因此继承 `StatelessWidget`。
class ResponsiveContainer extends StatelessWidget {
  /// 创建最大阅读宽度居中容器。
  const ResponsiveContainer({
    // 组件标识键，由调用方按需传入，用于协助 Flutter 在重建时复用对应 Element。
    super.key,
    // 需要居中限宽的内容子树，由外部视图（如 `ScopedProjectDetailView` 中的 `FadeSlideEntrance`）传入。
    required this.child,
    // 内容区最大阅读宽度上限（像素，默认 `1120`，`ScopedProjectDetailView` 传入 `820` 以控制长文每行字数）。
    this.maxWidth = 1120,
    // 可选自定义内边距；未传入（`null`）时按容器实际可用宽度自动选择三档水平留白（12px / 20px / 28px）。
    this.padding,
  });

  /// 被包裹的业务内容子树，会获得封顶最大宽度与自适应左右留白。
  final Widget child;

  /// 内容区最大阅读宽度上限（默认 `1120px`），避免在超宽显示器上出现过长的单行文字。
  final double maxWidth;

  /// 可选的自定义内边距；未传入时按容器可用宽度自动计算三档水平留白（`<520 -> 12px`、`<900 -> 20px`、`>=900 -> 28px`）。
  final EdgeInsetsGeometry? padding;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，依据父级真实可用宽度排布居中限宽容器；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架在布局/渲染阶段自动传入。
    BuildContext context,
  ) {
    // 【Widget】LayoutBuilder（Flutter 官方布局期约束感知组件）：在布局阶段读取父容器传来的真实 `BoxConstraints`，
    // 无论组件放在全屏页面还是右侧窄栏里，都能按实际可用宽度算出合适的左右留白。
    return LayoutBuilder(
      builder:
          (
            // 布局构建阶段的子上下文，由 `LayoutBuilder` 框架传入。
            context,
            // 父级下发给本容器的真实宽高约束，从中读取 `maxWidth` 计算水平边距。
            constraints,
          ) {
            // 读取父级允许的最大可用宽度（像素）。
            final availableWidth = constraints.maxWidth;
            // 按三档容器宽度阶梯决定水平内边距：极窄容器 12px、中等容器 20px、宽容器 28px。
            final horizontalPadding = availableWidth < 520
                ? 12.0
                : availableWidth < 900
                ? 20.0
                : 28.0;

            // 【Widget】Align（Flutter 官方单子对齐容器）：把限宽后的内容区顶部水平居中摆放，
            // 同时将父级传下来的紧约束放松为松约束，避免外层强行把内部的 `ConstrainedBox` 撑到满宽；
            // 相比会同时垂直居中的 `Center`，`Alignment.topCenter` 让页面正文从顶部自然向下流式展开。
            return Align(
              alignment: Alignment.topCenter,
              // 【Widget】ConstrainedBox（Flutter 官方额外尺寸约束器）：只负责把子组件最大宽度封顶在 `maxWidth`，不附带背景绘制开销，比 `Container` 更轻量。
              child: ConstrainedBox(
                constraints: BoxConstraints(maxWidth: maxWidth),
                // 【Widget】Padding（Flutter 官方留白组件）：优先使用调用方指定的 `padding`，否则使用刚算出的对称水平留白包裹 `child`。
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

/// 防溢出自适应多列流式栅格：按父容器实际可用宽度自动决定列数，并让每张子卡片的高度随自身文字内容自然撑开。
///
/// 【对比学习】为什么在可滚动页面里排布多列卡片时选用 `LayoutBuilder + Wrap`，而不是 `GridView.count(shrinkWrap: true)`？
/// 1. `GridView` 会强迫所有格子遵循固定宽高比（`childAspectRatio`），遇到多行中文文字在窄屏换行时很容易触发垂直溢出；
/// 2. `shrinkWrap: true` 会迫使 `GridView` 一次性测量所有子项，既失去懒加载优势，也容易与外层滚动容器争夺滚轮事件；
/// 3. `LayoutBuilder + Wrap` 先精确算出每列宽度 `(maxWidth - spacing * (cols - 1)) / cols`，再把高度留给每张卡片自由撑开，彻底杜绝溢出和嵌套滚动冲突。
/// 【规则级别】《架构取舍》 适合条目数量适中、每张卡片高度不固定的对照卡片与统计卡片区域。
class ResponsiveGrid extends StatelessWidget {
  /// 创建容器级自适应多列流式栅格。
  const ResponsiveGrid({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 需要在栅格内排布的全部子组件列表（例如 `SkillsSectionView` 传入的 3 个 `_ArchPairRow` 模块对照单元）。
    required this.children,
    // 单列卡片期望的最小舒适宽度（像素，默认 `220`，容器变窄导致放不下当前列数时自动减少列数）。
    this.minItemWidth = 220,
    // 允许同时并排的最大列数上限（默认 `3`，`SkillsSectionView` 传入 `2` 形成双列模块对照）。
    this.maxColumns = 3,
    // 同一行内相邻两列卡片之间的水平间距（像素，默认 `12`）。
    this.spacing = 12,
    // 相邻两行卡片之间的垂直行间距（像素，默认 `12`）。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，依据父容器真实宽度计算列数并排布卡片；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架传入。
    BuildContext context,
  ) {
    // 子组件列表为空时提前短路，省去创建 `LayoutBuilder` 与后续列宽除法计算。
    if (children.isEmpty) {
      // 【Widget】SizedBox.shrink（Flutter 官方零宽高空占位组件）：编译期常量零尺寸盒子，避免返回多余渲染节点。
      return const SizedBox.shrink();
    }
    // 【Widget】LayoutBuilder（Flutter 官方布局期约束感知组件）：实时读取父容器可用宽度，窗口缩放时自动重新计算列数与单列宽度。
    return LayoutBuilder(
      builder:
          (
            // 布局构建子上下文，由 `LayoutBuilder` 传入。
            context,
            // 父容器传入的布局约束，用于读取真实的 `maxWidth`。
            constraints,
          ) {
            // 防御性判断 `isFinite`：若外层意外处于无界水平滚动容器中（`maxWidth == double.infinity`），
            // 则回退使用 `minItemWidth` 单列排布，防止除法算出 `Infinity` 或 `NaN` 引起布局异常。
            final maxWidth = constraints.maxWidth.isFinite
                ? constraints.maxWidth
                : minItemWidth;
            // 列数推导：排 N 列需要满足 `N * minItemWidth + (N - 1) * spacing <= maxWidth`，
            // 整理不等式得 `N <= (maxWidth + spacing) / (minItemWidth + spacing)`，向下取整即最大可容纳列数。
            final rawCols = ((maxWidth + spacing) / (minItemWidth + spacing))
                .floor();
            // 把列数钳位在 `[1, maxColumns]` 之间，保证极窄屏至少 1 列、宽屏不超过上限。
            final columns = rawCols.clamp(1, maxColumns);
            // 扣除列间 `spacing` 总宽后均分给每一列，使每行左右两侧严丝合缝对齐父容器边缘。
            final itemWidth = (maxWidth - spacing * (columns - 1)) / columns;

            // 【Widget】Wrap（Flutter 官方流式换行布局组件）：按行从左到右排布所有子项并在行满时自动折行，
            // 仅固定每项宽度而不锁死高度，避免多行中文卡片出现像素溢出。
            return Wrap(
              spacing: spacing,
              runSpacing: runSpacing,
              children: <Widget>[
                for (final child in children)
                  // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：仅锁定单张卡片宽度为 `itemWidth`，高度保持无上限随内容自然撑开。
                  SizedBox(width: itemWidth, child: child),
              ],
            );
          },
    );
  }
}
