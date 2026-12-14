// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「02 技术栈与架构」（fl_pkg_widget/lib/src/views/skills_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件是无状态的纯展示视图，负责渲染 Stage 4 第二专栏「02 技术栈与架构」：
//   顶部展示技能分类筛选胶囊流（`_CategoryFilterChip`）和可选的后端分组统计摘要条（`_AnalyticsSummaryStrip`），
//   中部使用交错入场组件 `FadeSlideEntrance` 配合声明式补间进度条 `TweenAnimationBuilder` 展示筛选后的每项技能，
//   底部再用 `GlassCard` 与容器级自适应多列栅格 `ResponsiveGrid` 展示前后端对称 Monorepo 模块对照表。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（桌面端第 2 栏 / 移动端第 2 个标签页）；
//   * 数据模型：`da_pkg_common/lib/src/model/resume_models.dart`（`SkillDto`、`ResumeAnalyticsDto`、`SkillCategoryStatDto`）；
//   * 复用基础组件：`EditorialColumn`、`FadeSlideEntrance`、`GlassCard`、`ResponsiveGrid`、`FlspTestKeys`、`FlspThemeTokens`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart`（验证按分类胶囊过滤技能条目及点击「全部」还原）。
// - 【数据流向】
//   技能列表、统计报表与当前选中分类自 `PortfolioShellView` 向下流入本组件渲染；
//   用户点击分类胶囊时通过 `onCategorySelected` 把分类名或 `null` 回传给外层 Bloc/Cubit/Riverpod 状态层更新。
// =============================================================================

// 引入纯 Dart 数据包，使用 `SkillDto`、`ResumeAnalyticsDto` 与 `SkillCategoryStatDto` 不可变模型。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Material 3 组件库，提供 `StatelessWidget`、`Wrap`、`ListView`、`AnimatedContainer`、`TweenAnimationBuilder` 与 `FractionallySizedBox`。
import 'package:material_ui/material_ui.dart';

// 引入同包显式交错入场动效组件 `FadeSlideEntrance`。
import '../animation/fade_slide_entrance.dart';
// 引入同包杂志画廊专栏容器 `EditorialColumn`。
import '../components/editorial_column.dart';
// 引入同包磨砂玻璃交互卡片 `GlassCard`，承载底部的对称架构拓扑对照模块。
import '../components/glass_card.dart';
// 引入同包容器级多列栅格 `ResponsiveGrid`，按卡片实际可用宽度自动排成 2 列或 1 列。
import '../layout/responsive_container.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，为「全部」胶囊、各分类胶囊和每条技能行挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，通过 `context.flspTokens` 读取配色与字体工厂。
import '../theme/flsp_theme.dart';

// 【分区】02 技术栈与架构共享专栏视图

/// Stage 4 第二专栏「02 技术栈与架构」纯展示无状态共享视图。
///
/// 【作用与原理】本组件不保留任何内部可变状态，分类筛选值完全由外部通过 `selectedCategory` 和 `onCategorySelected` 受控管理，
/// 方便三套客户端应用直接接入各自状态层，也方便单元测试通过 `StatefulBuilder` 直接验证不同筛选状态下的渲染结果。
class SkillsSectionView extends StatelessWidget {
  /// 创建「02 技术栈与架构」专栏视图，接收技能列表、可选统计报表、当前筛选分类与切换回调。
  const SkillsSectionView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 全部技能列表，来自 `PortfolioShellView` 传入的 `widget.bundle.skills`（`List<SkillDto>`）。
    required this.skills,
    // 可选的后端简历全局统计报表，来自 `PortfolioShellView.analytics`（`ResumeAnalyticsDto?`），非空时展示统计摘要条。
    this.analytics,
    // 当前选中的技能分类名称（`null` 表示显示全部分类），来自外层状态层通过 `PortfolioShellView.selectedCategory` 透传。
    required this.selectedCategory,
    // 用户点击分类筛选胶囊时的回调（传入分类名或 `null` 表示取消筛选），交由外层状态层更新。
    required this.onCategorySelected,
    // 是否在桌面端右侧绘制 `1px` 青橙竖向细分割线分隔邻栏（默认 `true`；移动端标签页模式传 `false`）。
    this.showRightDivider = true,
  });

  /// 全部技能列表，来自后端单体简历模块或 `DemoResumeData.skills`。
  final List<SkillDto> skills;

  /// 可选的简历全局统计报表，非空时在筛选胶囊下方显示一行统计摘要条。
  final ResumeAnalyticsDto? analytics;

  /// 当前选中的技能分类名称；为 `null` 时表示查看全部分类。
  final String? selectedCategory;

  /// 用户点击分类筛选胶囊时触发的回调，传入 `null` 表示恢复查看全部技能。
  final ValueChanged<String?> onCategorySelected;

  /// 是否在桌面端右侧绘制 1 像素青橙渐变细竖线分隔邻栏；移动端标签页模式传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，组装专栏容器、分类胶囊流、统计摘要条、交错技能列表和架构对照卡片；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取全站黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 用 Dart `LinkedHashSet` 集合字面量去重并严格保留后端返回的分类顺序，避免每次重绘打乱筛选胶囊排布。
    final categories = <String>{for (final s in skills) s.category}.toList();
    // 按 `selectedCategory` 过滤出当前需要展示的技能条目列表；为 `null` 时展示全部技能。
    final filtered = selectedCategory == null
        ? skills
        : skills.where((s) => s.category == selectedCategory).toList();
    // 若选中了具体分类且统计报表已就绪，则提取该分类对应的分组均分与峰值统计。
    final selectedStat = _findSelectedCategoryStat();

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：统一排布「02」序号、主副标题、顶部避让留白与桌面右侧细分割线。
    return EditorialColumn(
      indexLabel: '02',
      title: '技术栈与架构',
      subtitle:
          'Java 25 / Spring Boot 4 模块化单体基座 ↔ Flutter 3.50 / Dart 3.14 跨端工作区',
      showRightDivider: showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局）：上方放分类筛选胶囊与可选统计摘要条，下方用 `Expanded` 把剩余高度交给滚动技能列表。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          // 【Widget】Wrap（Flutter 官方流式换行布局）：分类增多或面板变窄时自动折行，避免普通 `Row` 发生横向溢出。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊）：挂载 `FlspTestKeys.skillFilterAll`，点击传回 `null` 清除过滤。
              _CategoryFilterChip(
                key: FlspTestKeys.skillFilterAll,
                label: '全部 (${skills.length})',
                selected: selectedCategory == null,
                onTap: () => onCategorySelected(null),
              ),
              for (final category in categories)
                // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊）：再次点击已选中的分类会自动传回 `null` 取消筛选回到全部。
                _CategoryFilterChip(
                  key: FlspTestKeys.skillFilterCategory(category),
                  label: category,
                  selected: selectedCategory == category,
                  onTap: () => onCategorySelected(
                    selectedCategory == category ? null : category,
                  ),
                ),
            ],
          ),
          // 仅当统计报表已加载（非空）时渲染 10px 间隔与统计摘要条。
          if (analytics != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：筛选胶囊流与统计摘要条之间的 10 像素间距。
            const SizedBox(height: 10),
            // 【Widget】_AnalyticsSummaryStrip（本文件私有统计摘要条）：展示全局汇总计数或当前选中分类的均分与峰值。
            _AnalyticsSummaryStrip(
              analytics: analytics!,
              selectedCategoryStat: selectedStat,
            ),
          ],
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：头部筛选区与下方滚动技能列表之间的 18 像素留白。
          const SizedBox(height: 18),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为内部 `ListView` 提供扣除头部后的精确剩余高度，避免无界高度报错。
          Expanded(
            // 【Widget】ListView（Flutter 官方垂直滚动列表）：展示筛选后的全部技能行与底部的对称架构拓扑对照卡片。
            child: ListView(
              padding: EdgeInsets.zero,
              children: <Widget>[
                for (var i = 0; i < filtered.length; i++) ...<Widget>[
                  // 【Widget】FadeSlideEntrance（本包自定义显式交错入场组件）：按列表下标以 55ms 步进依次淡入并轻微上浮。
                  FadeSlideEntrance(
                    delay: Duration(milliseconds: i * 55),
                    // 【Widget】_SkillProficiencyRow（本文件私有技能熟练度行）：展示技能名、百分比、声明式动画进度条和工程总结。
                    child: _SkillProficiencyRow(
                      key: FlspTestKeys.skillItem(filtered[i].name),
                      skill: filtered[i],
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：相邻技能条之间的 14 像素间距。
                  const SizedBox(height: 14),
                ],
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：技能列表与底部拓扑卡片之间的额外 6 像素间距。
                const SizedBox(height: 6),
                // 【Widget】GlassCard（本包自定义磨砂玻璃交互卡片）：展示前后端对称 Monorepo 模块对照表。
                GlassCard(
                  padding: const EdgeInsets.all(16),
                  // 【Widget】Column（Flutter 官方垂直线性布局）：上方放图标与英文眉标，下方放容器级自适应双列栅格。
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Row（Flutter 官方水平线性布局）：并排展示多层堆叠图标与等宽拓扑眉标。
                      Row(
                        children: <Widget>[
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：分层图标直观表达全栈对称架构。
                          Icon(
                            Icons.layers_outlined,
                            size: 16,
                            color: tokens.accentCyan,
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：图标与眉标之间的 8 像素间距。
                          const SizedBox(width: 8),
                          // 【Widget】Text（Flutter 官方文本组件）：荧光青等宽字体渲染对称拓扑标题。
                          Text(
                            'FLSP SYMMETRIC MONOREPO TOPOLOGY',
                            style: tokens.monoStyle(
                              fontSize: 10.5,
                              color: tokens.accentCyan,
                              letterSpacing: 1.2,
                            ),
                          ),
                        ],
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：眉标与模块栅格之间的 12 像素留白。
                      const SizedBox(height: 12),
                      // 【Widget】ResponsiveGrid（本包自定义容器级多列栅格）：按卡片自身可用宽度自动决定排 2 列还是降为 1 列，防窄栏溢出。
                      const ResponsiveGrid(
                        minItemWidth: 210,
                        maxColumns: 2,
                        spacing: 10,
                        runSpacing: 10,
                        children: <Widget>[
                          // 【Widget】_ArchPairRow（本文件私有模块对照项）：零框架契约公共底座的前后端对照。
                          _ArchPairRow(
                            leftLabel: 'ja_lib_common',
                            rightLabel: 'da_pkg_common',
                            description: '零框架契约 DTO · Repository · 统一异常',
                          ),
                          // 【Widget】_ArchPairRow（本文件私有模块对照项）：后端公共自动装配底座与前端共享界面包的对照。
                          _ArchPairRow(
                            leftLabel: 'sp_lib_config',
                            rightLabel: 'fl_pkg_widget',
                            description: 'Spring Starter 自动装配 ↔ 黑青橙 3D 共享视图',
                          ),
                          // 【Widget】_ArchPairRow（本文件私有模块对照项）：前后端多技术路线并排对照说明。
                          _ArchPairRow(
                            leftLabel: 'JPA + MyBatis / VT',
                            rightLabel: 'Bloc · Cubit · Riverpod',
                            description: '同类技术独立完整流程对照 · go_router SPA',
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  /// 如果当前选中了具体技能分类且统计报表已加载，则在 `analytics.categoryStats` 中查找该分类对应的分组统计条目。
  SkillCategoryStatDto? _findSelectedCategoryStat() {
    final target = selectedCategory;
    final report = analytics;
    if (target == null || report == null) return null;
    for (final stat in report.categoryStats) {
      if (stat.category == target) return stat;
    }
    return null;
  }
}

// 【分区】统计摘要条、分类筛选胶囊、技能进度行与架构对照单元

/// 一行精炼的等宽统计摘要条，用来展示后端分组聚合算出的全局计数或选中分类的平均/最高熟练度。
class _AnalyticsSummaryStrip extends StatelessWidget {
  /// 创建统计摘要条。
  const _AnalyticsSummaryStrip({
    // 全局简历统计报表，来自 `SkillsSectionView.analytics`（调用前已判空）。
    required this.analytics,
    // 当前选中技能分类对应的单项统计（未筛选时为 `null`，展示全局统计）。
    required this.selectedCategoryStat,
  });

  /// 全局简历统计报表对象。
  final ResumeAnalyticsDto analytics;

  /// 当前选中分类的单项统计对象，为 `null` 时展示全局计数。
  final SkillCategoryStatDto? selectedCategoryStat;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，按是否选中单个分类动态切换统计文案；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 选中单分类时展示该分类的技能数、四舍五入平均熟练度和峰值熟练度；否则展示全站技能/项目/精选总数。
    final summaryText = selectedCategoryStat != null
        ? 'ANALYTICS · ${selectedCategoryStat!.category}：'
              '${selectedCategoryStat!.skillCount} 项技能 · '
              '均分 ${selectedCategoryStat!.avgProficiency.toStringAsFixed(0)}% · '
              '峰值 ${selectedCategoryStat!.maxProficiency}%'
        : 'ANALYTICS · ${analytics.totalSkills} 项技能 · '
              '${analytics.totalProjects} 个项目 · '
              '${analytics.highlightedProjects} 个精选';

    // 【Widget】Container（Flutter 官方装饰盒组件）：轻量 36% 曜石黑半透圆角小底条，低调呈现一行统计摘要。
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(8),
        color: tokens.obsidian.withValues(alpha: 0.36),
        border: Border.all(color: tokens.accentCyan.withValues(alpha: 0.22)),
      ),
      // 【Widget】Text（Flutter 官方文本组件）：以小号荧光青等宽字体渲染统计指标文本。
      child: Text(
        summaryText,
        style: tokens.monoStyle(fontSize: 10.5, color: tokens.accentCyan),
      ),
    );
  }
}

/// 单个技能分类筛选胶囊，桌面端悬停显示手型光标并在选中态切换时平滑过渡 200 毫秒。
class _CategoryFilterChip extends StatelessWidget {
  /// 创建单个技能分类筛选胶囊。
  const _CategoryFilterChip({
    // 组件标识键，由 `SkillsSectionView` 传入 `FlspTestKeys.skillFilterAll` 或 `FlspTestKeys.skillFilterCategory(category)`。
    super.key,
    // 胶囊上显示的文字（如 `'全部 (8)'` 或 `'Java / Spring'`）。
    required this.label,
    // 当前胶囊是否处于选中激活状态。
    required this.selected,
    // 点击胶囊时触发的回调，通知外层切换或清除分类筛选。
    required this.onTap,
  });

  /// 胶囊展示文字。
  final String label;

  /// 是否处于选中激活状态。
  final bool selected;

  /// 点击胶囊时的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，绘制单个分类筛选胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停时显示手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击时回调外层切换选中分类。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：选中态改变时在 200ms 内平滑切换青橙高亮渐变和深青玻璃底色。
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            gradient: selected ? tokens.topBarCtaGradient : null,
            color: selected ? null : tokens.panelCardSurface,
            border: Border.all(
              color: selected ? Colors.transparent : tokens.panelCardBorder,
            ),
          ),
          // 【Widget】Text（Flutter 官方文本组件）：选中时采用深曜石黑粗体保证对比度，未选时用青灰次级色。
          child: Text(
            label,
            style: tokens.monoStyle(
              fontSize: 11.5,
              color: selected ? const Color(0xFF091114) : tokens.textSecondary,
              fontWeight: selected ? FontWeight.w700 : FontWeight.w500,
            ),
          ),
        ),
      ),
    );
  }
}

/// 单项技能熟练度展示行，依次展示技能名称与百分比、声明式补间进度条以及一句话工程要点说明。
class _SkillProficiencyRow extends StatelessWidget {
  /// 创建单项技能熟练度展示行。
  const _SkillProficiencyRow({
    // 组件标识键，由 `SkillsSectionView` 传入 `FlspTestKeys.skillItem(filtered[i].name)` 供筛选测试精准断言条目显隐。
    super.key,
    // 当前要展示的单条技能数据，来自 `SkillsSectionView` 过滤后的 `filtered[i]`。
    required this.skill,
  });

  /// 单条技能不可变数据对象（名称、分类、熟练度 0..100 与工程说明）。
  final SkillDto skill;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，组合名称行、声明式动画进度条与工程说明；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 把整数熟练度（0..100）归一化并钳位到 `[0.0, 1.0]`，作为 `FractionallySizedBox.widthFactor` 的目标比例。
    final fraction = (skill.proficiency / 100.0).clamp(0.0, 1.0);

    // 【Widget】Column（Flutter 官方垂直线性布局）：纵向紧贴排布名称百分比行、进度条和可选工程说明。
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Row（Flutter 官方水平线性布局）：左侧弹性放置技能名，右侧对齐暖橙百分比数字。
        Row(
          children: <Widget>[
            // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：防止较长技能名把右侧百分比挤出边界。
            Expanded(
              // 【Widget】Text（Flutter 官方文本组件）：暖米白半粗体展示技能名称。
              child: Text(
                skill.name,
                style: TextStyle(
                  color: tokens.textPrimary,
                  fontSize: 15,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
            // 【Widget】Text（Flutter 官方文本组件）：暖日落橙加粗等宽字体渲染熟练度百分比。
            Text(
              '${skill.proficiency}%',
              style: tokens.monoStyle(
                fontSize: 12,
                color: tokens.accentOrange,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
        // 【Widget】SizedBox（Flutter 官方固定留白盒）：名称行与进度条之间隔出 6 像素间距。
        const SizedBox(height: 6),
        // 【Widget】TweenAnimationBuilder<double>（Flutter 官方声明式补间动画组件）：无需把本类改成 `StatefulWidget` 手动管理 `AnimationController`，
        // 首次挂载后自动在 680ms 内沿 `Curves.easeOutCubic` 把填充比例从 `0.0` 平滑增长到 `fraction`。
        TweenAnimationBuilder<double>(
          tween: Tween<double>(begin: 0, end: fraction),
          duration: const Duration(milliseconds: 680),
          curve: Curves.easeOutCubic,
          builder:
              (
                // 补间局部构建上下文，由 `TweenAnimationBuilder` 传入。
                context,
                // 当前帧的插值比例（从 `0.0` 递增到 `fraction`），直接赋给下方 `FractionallySizedBox.widthFactor`。
                value,
                // 静态缓存子组件（本处未使用，以 `_` 忽略）。
                _,
              ) {
                // 【Widget】Container（Flutter 官方装饰盒组件）：5px 高的 55% 曜石黑圆角进度底轨。
                return Container(
                  height: 5,
                  width: double.infinity,
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(999),
                    color: tokens.obsidian.withValues(alpha: 0.55),
                  ),
                  // 【Widget】FractionallySizedBox（Flutter 官方按父容器比例定宽组件）：直接用 `0.0..1.0` 的 `widthFactor` 控制进度条宽度，免去手算像素宽。
                  child: FractionallySizedBox(
                    alignment: Alignment.centerLeft,
                    widthFactor: value,
                    // 【Widget】Container（Flutter 官方装饰盒组件）：青橙高饱和渐变进度填充条本体。
                    child: Container(
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarCtaGradient,
                      ),
                    ),
                  ),
                );
              },
        ),
        // 仅当技能附带非空工程实战说明时渲染 6px 间距和说明文本。
        if (skill.summary.isNotEmpty) ...<Widget>[
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：进度条与实战说明之间隔出 6 像素间距。
          const SizedBox(height: 6),
          // 【Widget】Text（Flutter 官方文本组件）：以雾青灰辅助色和 `1.45` 行高展示技能工程要点说明。
          Text(
            skill.summary,
            style: TextStyle(
              color: tokens.textSecondary,
              fontSize: 12.5,
              height: 1.45,
            ),
          ),
        ],
      ],
    );
  }
}

/// 对称架构拓扑对照单元，展示一组后端模块和前端模块的对应关系与职责说明。
class _ArchPairRow extends StatelessWidget {
  /// 创建对称架构拓扑对照单元（由 `SkillsSectionView` 底部 `ResponsiveGrid` 传入编译期常量）。
  const _ArchPairRow({
    // 左侧后端模块名称（如 `'ja_lib_common'`、`'sp_lib_config'`），以荧光青渲染。
    required this.leftLabel,
    // 右侧前端模块名称（如 `'da_pkg_common'`、`'fl_pkg_widget'`），以暖日落橙渲染。
    required this.rightLabel,
    // 这一对前后端模块的共同工程职责说明。
    required this.description,
  });

  /// 后端模块名称。
  final String leftLabel;

  /// 前端模块名称。
  final String rightLabel;

  /// 共同职责说明文字。
  final String description;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染单个前后端模块对照单元；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】Column（Flutter 官方垂直线性布局）：上方流式排布前后端模块名称，下方附上一行职责说明。
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Wrap（Flutter 官方流式换行布局）：列宽极窄时自动折行，避免模块名称拼接造成横向溢出。
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 6,
          runSpacing: 4,
          children: <Widget>[
            // 【Widget】Text（Flutter 官方文本组件）：荧光青等宽字体显示后端模块名。
            Text(
              leftLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentCyan),
            ),
            // 【Widget】Text（Flutter 官方文本组件）：暖橙双向箭头符号标示前后端职责对称。
            Text(
              '↔',
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
            // 【Widget】Text（Flutter 官方文本组件）：暖橙等宽字体显示前端模块名。
            Text(
              rightLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
          ],
        ),
        // 【Widget】SizedBox（Flutter 官方固定留白盒）：模块对照行与职责文字之间的 2 像素微距。
        const SizedBox(height: 2),
        // 【Widget】Text（Flutter 官方文本组件）：雾青灰辅助字体说明这一对模块的共同职责。
        Text(
          description,
          style: TextStyle(color: tokens.textSecondary, fontSize: 12),
        ),
      ],
    );
  }
}
