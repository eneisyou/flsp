// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「02 技术栈与架构」（fl_pkg_widget/lib/src/views/skills_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件是无状态的纯展示视图，负责渲染「02 技术栈与架构」专栏：
//   顶部展示技能分类筛选胶囊和后端分组统计摘要条，中部用交错入场动画配合声明式进度条展示每项技能，
//   底部再用磨砂卡片与自适应多列栅格展示前后端对称的 Monorepo 模块对照表。
// - 【依赖来源】
//   * `skills`、`analytics`、`selectedCategory` 均由 `PortfolioShellView` 从三套前端应用的状态层读取后传入；
//   * `onCategorySelected` 回调由外层状态层接收，用来更新筛选分类并重新过滤技能列表。
// - 【调用链路】
//   `PortfolioShellView`（桌面第 2 栏 / 移动第 2 个标签页）──▶ `SkillsSectionView`
//   ──▶ `EditorialColumn` + `_CategoryFilterChip` + `_AnalyticsSummaryStrip` + `FadeSlideEntrance` + `GlassCard` + `ResponsiveGrid`。
// - 【数据流向】
//   技能列表与统计报表向下流入组件渲染；用户点击分类胶囊时通过 `onCategorySelected` 把分类名或 `null` 回传给外层状态层。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../animation/fade_slide_entrance.dart';
import '../components/editorial_column.dart';
import '../components/glass_card.dart';
import '../layout/responsive_container.dart';
import '../testing/flsp_test_keys.dart';
import '../theme/flsp_theme.dart';

// 【分区】02 技术栈与架构共享专栏视图

/// Stage 4 第二专栏「02 技术栈与架构」纯展示无状态共享视图。
///
/// 【作用与原理】本组件不保留任何内部可变状态，分类筛选值完全由外部通过 `selectedCategory` 和 `onCategorySelected` 控制，
/// 方便三套前端应用直接复用，也方便单元测试直接验证不同筛选状态下的渲染结果。
class SkillsSectionView extends StatelessWidget {
  /// 创建「02 技术栈与架构」专栏视图，接收技能列表、可选统计报表、当前筛选分类与切换回调。
  const SkillsSectionView({
    super.key,
    required this.skills,
    this.analytics,
    required this.selectedCategory,
    required this.onCategorySelected,
    this.showRightDivider = true,
  });

  /// 全部技能列表，来自后端单体简历模块或本地演示常量。
  final List<SkillDto> skills;

  /// 可选的简历全局统计报表，非空时在筛选胶囊下方显示一行统计摘要条。
  final ResumeAnalyticsDto? analytics;

  /// 当前选中的技能分类名称；为 `null` 时表示查看全部分类。
  final String? selectedCategory;

  /// 用户点击分类筛选胶囊时触发的回调，传入 `null` 表示恢复查看全部技能。
  final ValueChanged<String?> onCategorySelected;

  /// 是否在桌面端右侧绘制 1 像素青橙渐变细竖线分隔邻栏；移动端标签页模式传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组装专栏容器、分类胶囊流、统计摘要条、交错技能列表和架构对照卡片。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 用集合字面量去重并保持后端返回的分类顺序，避免每次重绘打乱筛选胶囊排列。
    final categories = <String>{for (final s in skills) s.category}.toList();
    final filtered = selectedCategory == null
        ? skills
        : skills.where((s) => s.category == selectedCategory).toList();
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
          // 【Widget】Wrap（Flutter 官方流式换行布局）：分类变多或面板变窄时自动折行，避免普通 `Row` 横向溢出。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊）：点击「全部」时传回 `null` 清除过滤条件。
              _CategoryFilterChip(
                key: FlspTestKeys.skillFilterAll,
                label: '全部 (${skills.length})',
                selected: selectedCategory == null,
                onTap: () => onCategorySelected(null),
              ),
              for (final category in categories)
                // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊）：再次点击已选中的分类会自动取消筛选回到全部。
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
          if (analytics != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：筛选胶囊流与统计摘要条之间的 10 像素间距。
            const SizedBox(height: 10),
            // 【Widget】_AnalyticsSummaryStrip（本文件私有统计摘要条）：展示后端分组统计出的总数或当前分类均分与峰值。
            _AnalyticsSummaryStrip(
              analytics: analytics!,
              selectedCategoryStat: selectedStat,
            ),
          ],
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：头部筛选区与下方滚动技能列表之间的 18 像素留白。
          const SizedBox(height: 18),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为内部 `ListView` 提供扣除头部后的精确剩余高度，避免无界高度报错。
          Expanded(
            // 【Widget】ListView（Flutter 官方垂直滚动列表）：展示筛选后的全部技能行与底部的对称架构拓扑卡片。
            child: ListView(
              padding: EdgeInsets.zero,
              children: <Widget>[
                for (var i = 0; i < filtered.length; i++) ...<Widget>[
                  // 【Widget】FadeSlideEntrance（本包自定义显式交错入场组件）：按条目下标以 55 毫秒间隔依次淡入并轻盈上浮。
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
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：技能列表与底部拓扑卡片之间的额外 6 像素缓冲。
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
                      // 【Widget】ResponsiveGrid（本包自定义容器级多列栅格）：按卡片自身可用宽度自动决定排 2 列还是降为 1 列。
                      const ResponsiveGrid(
                        minItemWidth: 210,
                        maxColumns: 2,
                        spacing: 10,
                        runSpacing: 10,
                        children: <Widget>[
                          // 【Widget】_ArchPairRow（本文件私有模块对照项）：纯数据模型与仓储层的前后端对照。
                          _ArchPairRow(
                            leftLabel: 'ja_lib_common',
                            rightLabel: 'da_pkg_common',
                            description: '零框架契约 DTO · Repository · 统一异常',
                          ),
                          // 【Widget】_ArchPairRow（本文件私有模块对照项）：后端公共配置包与前端共享界面包的对照。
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

  /// 如果当前选中了具体技能分类且统计报表已加载，则查找该分类对应的分组统计数据。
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
  const _AnalyticsSummaryStrip({
    required this.analytics,
    required this.selectedCategoryStat,
  });

  final ResumeAnalyticsDto analytics;
  final SkillCategoryStatDto? selectedCategoryStat;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，按是否选中单个分类动态切换统计文案。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final summaryText = selectedCategoryStat != null
        ? 'ANALYTICS · ${selectedCategoryStat!.category}：'
              '${selectedCategoryStat!.skillCount} 项技能 · '
              '均分 ${selectedCategoryStat!.avgProficiency.toStringAsFixed(0)}% · '
              '峰值 ${selectedCategoryStat!.maxProficiency}%'
        : 'ANALYTICS · ${analytics.totalSkills} 项技能 · '
              '${analytics.totalProjects} 个项目 · '
              '${analytics.highlightedProjects} 个精选';

    // 【Widget】Container（Flutter 官方装饰盒组件）：轻量深青半透圆角小底条，低调呈现一行统计摘要。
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
  const _CategoryFilterChip({
    super.key,
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，绘制单个分类筛选胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停时显示手型光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：点击时回调外层切换选中分类。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：选中态改变时在 200 毫秒内平滑切换青橙高亮渐变和深青玻璃底色。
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

/// 单项技能熟练度展示行，依次展示技能名称与百分比、声明式补间进度条以及一句话实战说明。
class _SkillProficiencyRow extends StatelessWidget {
  const _SkillProficiencyRow({super.key, required this.skill});

  final SkillDto skill;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组合名称行、声明式动画进度条与工程说明。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final fraction = (skill.proficiency / 100.0).clamp(0.0, 1.0);

    // 【Widget】Column（Flutter 官方垂直线性布局）：纵向紧贴排布名称百分比行、进度条和可选说明。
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
        // 【Widget】TweenAnimationBuilder<double>（Flutter 官方声明式补间动画组件）：不需要改写成 `StatefulWidget` 管理控制器，
        // 挂载后自动在 680 毫秒内沿缓出曲线把填充比例从 0 平滑涨到目标熟练度。
        TweenAnimationBuilder<double>(
          tween: Tween<double>(begin: 0, end: fraction),
          duration: const Duration(milliseconds: 680),
          curve: Curves.easeOutCubic,
          builder: (context, value, _) {
            // 【Widget】Container（Flutter 官方装饰盒组件）：5 像素高的半透明深黑圆角进度底轨。
            return Container(
              height: 5,
              width: double.infinity,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(999),
                color: tokens.obsidian.withValues(alpha: 0.55),
              ),
              // 【Widget】FractionallySizedBox（Flutter 官方按父容器比例定宽组件）：直接用 `0.0..1.0` 的 `widthFactor` 控制进度条宽度，免去手算像素值。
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
        if (skill.summary.isNotEmpty) ...<Widget>[
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：进度条与实战说明之间隔出 6 像素间距。
          const SizedBox(height: 6),
          // 【Widget】Text（Flutter 官方文本组件）：以青灰辅助色和 `1.45` 行高展示技能工程要点说明。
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
  const _ArchPairRow({
    required this.leftLabel,
    required this.rightLabel,
    required this.description,
  });

  final String leftLabel;
  final String rightLabel;
  final String description;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，渲染单个前后端模块对照单元。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】Column（Flutter 官方垂直线性布局）：上方流式排布前后端模块名称，下方附上一行职责说明。
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Wrap（Flutter 官方流式换行布局）：列宽极窄时自动换行，避免模块名称拼接溢出。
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
            // 【Widget】Text（Flutter 官方文本组件）：暖橙双向箭头符号体现前后端结构对称。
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
        // 【Widget】Text（Flutter 官方文本组件）：青灰辅助字体说明这一对模块的共同职责。
        Text(
          description,
          style: TextStyle(color: tokens.textSecondary, fontSize: 12),
        ),
      ],
    );
  }
}
