// =============================================================================
// 【L1 文件定位】Stage 4 共享专栏视图「02 技术栈与架构」（fl_pkg_widget/lib/src/views/skills_section_view.dart）
// -----------------------------------------------------------------------------
// - 职责：作为完全独立于任何状态管理框架的纯展示无状态组件，负责呈现后端 MyBatis 持久化的
//   技能熟练度矩阵、可选的 MyBatis 分组聚合统计概览条、分类胶囊筛选器、交错淡入动画与声明式
//   补间进度条，并在列表底部通过 `GlassCard` + `ResponsiveGrid` 展示前后端对称 Monorepo 拓扑表。
// - 设计与组件亮点：
//   1) 全部业务数据（`skills`、`analytics`、`selectedCategory`）与筛选回调（`onCategorySelected`）
//      均从外部注入，使得 Bloc、Cubit、Riverpod 三套前端应用只需传递当前状态即可零代码复用；
//   2) 同步消费 `ResumeRepository` 并发拉回的 `ResumeAnalyticsDto` 聚合统计，既保留原有的视觉节奏，
//      又把后端 MyBatis `GROUP BY` 的真实统计指标直观展示给面试官；
//   3) 综合示范 `Wrap`、`TweenAnimationBuilder` + `FractionallySizedBox`、`FadeSlideEntrance`、
//      `GlassCard` 与容器级 `ResponsiveGrid` 等 Flutter 核心布局与动效组件。
// - 上下游联动：
//   * 上游挂载方：`PortfolioShellView`（桌面端第 2 栏及移动端底部抽屉第 2 个标签页）；
//   * 上游数据模型：消费 `da_pkg_common` 中的 `SkillDto` 与 `ResumeAnalyticsDto`；
//   * 下游视觉积木：组合复用本包内的 `EditorialColumn`、`FadeSlideEntrance`、`GlassCard`、`ResponsiveGrid`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../animation/fade_slide_entrance.dart';
import '../components/editorial_column.dart';
import '../components/glass_card.dart';
import '../layout/responsive_container.dart';
import '../theme/flsp_theme.dart';

/// Stage 4 第二专栏「02 技术栈与架构」纯展示无状态共享视图组件。
///
/// 分类筛选条件由外层状态管理层持有并通过 `selectedCategory` 与 `onCategorySelected` 双向驱动，
/// 本组件保持百分之百纯函数式渲染，便于在任意架构版本与单元测试中直接复现不同筛选状态。
class SkillsSectionView extends StatelessWidget {
  /// 构造技术栈与架构共享专栏视图，接收技能列表、可选聚合报表、当前筛选分类与切换回调。
  const SkillsSectionView({
    super.key,
    required this.skills,
    this.analytics,
    required this.selectedCategory,
    required this.onCategorySelected,
    this.showRightDivider = true,
  });

  /// 全量技能条目列表，由后端 MyBatis 持久层或离线演示常量集提供。
  final List<SkillDto> skills;

  /// 可选的简历与技能分类聚合报表，非空时在筛选芯片下方展示精炼的统计概览条。
  final ResumeAnalyticsDto? analytics;

  /// 当前激活的技能分类名称；为 `null` 时表示不设过滤条件并展示全部技能条目。
  final String? selectedCategory;

  /// 用户点击分类筛选胶囊时触发的回调；传入 `null` 代表切回「全部」视图。
  final ValueChanged<String?> onCategorySelected;

  /// 是否在桌面端专栏右侧绘制一像素流光竖向分割线；移动端单栏模式下通常传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，组装专栏外壳、
  // 分类筛选芯片流、可选聚合指标条、交错技能熟练度列表以及底部对称架构拓扑卡片。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 借助 Dart 集合字面量去重并严格保留后端返回的分类出现顺序，避免每次重绘打乱芯片排布。
    final categories = <String>{for (final s in skills) s.category}.toList();
    final filtered = selectedCategory == null
        ? skills
        : skills.where((s) => s.category == selectedCategory).toList();
    final selectedStat = _findSelectedCategoryStat();

    // 【Widget】EditorialColumn（本包自定义 Stage 4 杂志专栏骨架组件）：统一规范「02」序号、
    // 标题排印层级、顶部悬浮顶栏安全留白以及右侧细分割线。
    return EditorialColumn(
      indexLabel: '02',
      title: '技术栈与架构',
      subtitle: 'Java 25 / Spring Boot 4 微服务基座 ↔ Flutter 3.50 / Dart 3.14 跨端工作区',
      showRightDivider: showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方放置固定高度的分类芯片流与可选统计摘要，
      // 下方通过 `Expanded` 把全部剩余高度交给可独立滚动的技能进度条与架构拓扑列表。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：在分类数量增加或面板宽度变窄时自动折行，
          // 彻底避免使用 `Row` 拼接多个筛选胶囊造成的水平溢出异常。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊组件）：选中「全部」时传回 `null` 清除过滤。
              _CategoryFilterChip(
                label: '全部 (${skills.length})',
                selected: selectedCategory == null,
                onTap: () => onCategorySelected(null),
              ),
              for (final category in categories)
                // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊组件）：再次点击已激活分类自动取消筛选。
                _CategoryFilterChip(
                  label: category,
                  selected: selectedCategory == category,
                  onTap: () => onCategorySelected(
                    selectedCategory == category ? null : category,
                  ),
                ),
            ],
          ),
          if (analytics != null) ...<Widget>[
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：筛选芯片流与聚合指标条间的 10 像素间距。
            const SizedBox(height: 10),
            // 【Widget】_AnalyticsSummaryStrip（本文件私有聚合指标条组件）：将后端 MyBatis 分组聚合产出
            // 的技能总数、项目总数或当前选中分类的平均/最高熟练度以极简等宽徽标呈现出来。
            _AnalyticsSummaryStrip(
              analytics: analytics!,
              selectedCategoryStat: selectedStat,
            ),
          ],
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：头部筛选区与下方滚动技能列表间的 18 像素留白。
          const SizedBox(height: 18),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为下方 `ListView` 提供精确的剩余有界高度，
          // 保证技能列表与拓扑卡片能够在专栏内顺畅滚动且不触发无界高度报错。
          Expanded(
            // 【Widget】ListView（Flutter 官方垂直滚动列表组件）：此处包含有限条数的技能行以及底部的
            // 异构对称架构卡片，直接使用子列表构造方式在结构可读性上更加清晰直观。
            child: ListView(
              padding: EdgeInsets.zero,
              children: <Widget>[
                for (var i = 0; i < filtered.length; i++) ...<Widget>[
                  // 【Widget】FadeSlideEntrance（本包自定义显式交错入场动效组件）：按条目索引以 55 毫秒
                  // 步长依次触发淡入与轻柔上浮，打造杂志目录瀑布流式的视觉节奏感。
                  FadeSlideEntrance(
                    delay: Duration(milliseconds: i * 55),
                    // 【Widget】_SkillProficiencyRow（本文件私有技能熟练度行组件）：展示单条技能名称、
                    // 百分比数字、声明式补间填充进度条以及一句工程实战总结。
                    child: _SkillProficiencyRow(skill: filtered[i]),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：相邻技能条目之间的 14 像素均匀间距。
                  const SizedBox(height: 14),
                ],
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：技能条目与底部架构拓扑卡之间的额外 6 像素缓冲。
                const SizedBox(height: 6),
                // 【Widget】GlassCard（本包自定义磨砂玻璃悬停卡片组件）：承载前后端对称 Monorepo 模块映射表。
                GlassCard(
                  padding: const EdgeInsets.all(16),
                  // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方放置卡片眉标行，下方挂载自适应双列网格。
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Row（Flutter 官方水平线性布局组件）：并排展示分层图标与等宽大写拓扑卡片眉标。
                      Row(
                        children: <Widget>[
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：多层堆叠图标直观象征全栈分层工程体系。
                          Icon(
                            Icons.layers_outlined,
                            size: 16,
                            color: tokens.accentCyan,
                          ),
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：图标与眉标文案间的 8 像素间距。
                          const SizedBox(width: 8),
                          // 【Widget】Text（Flutter 官方文本渲染组件）：科技青等宽体展示对称架构拓扑标题。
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
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：眉标行与模块网格间的 12 像素留白。
                      const SizedBox(height: 12),
                      // 【Widget】ResponsiveGrid（本包自定义容器级响应式网格组件）：依托内部 `LayoutBuilder`
                      // 根据卡片自身可用宽度自动决定排成两列还是降级为单列，完全不依赖全局屏幕宽度断点。
                      const ResponsiveGrid(
                        minItemWidth: 210,
                        maxColumns: 2,
                        spacing: 10,
                        runSpacing: 10,
                        children: <Widget>[
                          // 【Widget】_ArchPairRow（本文件私有对称模块对照单元组件）：基础契约与仓储层前后端对照。
                          _ArchPairRow(
                            leftLabel: 'ja_lib_common',
                            rightLabel: 'da_pkg_common',
                            description: '零框架契约 DTO · Repository · 统一异常',
                          ),
                          // 【Widget】_ArchPairRow（本文件私有对称模块对照单元组件）：基础设施增强层与共享 UI 层对照。
                          _ArchPairRow(
                            leftLabel: 'sp_lib_config',
                            rightLabel: 'fl_pkg_widget',
                            description: 'Spring Starter 自动装配 ↔ 黑青橙 3D 共享视图',
                          ),
                          // 【Widget】_ArchPairRow（本文件私有对称模块对照单元组件）：同类核心技术多方案并排实战对照。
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

  /// 若当前选中了某个具体技能分类且聚合报表已就绪，则找出对应分类的统计记录供顶部指标条展示。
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

/// 精炼的聚合指标摘要条：以低视觉噪音的一行等宽文案呈现 MyBatis `GROUP BY` 统计亮点。
class _AnalyticsSummaryStrip extends StatelessWidget {
  const _AnalyticsSummaryStrip({
    required this.analytics,
    required this.selectedCategoryStat,
  });

  final ResumeAnalyticsDto analytics;
  final SkillCategoryStatDto? selectedCategoryStat;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，按是否选中单个分类动态
  // 切换展示全局统计总览或该分类的平均与最高熟练度指标。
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

    // 【Widget】Container（Flutter 官方装饰盒组件）：使用极轻量的深青半透底板与细框承托一行聚合数据。
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(8),
        color: tokens.obsidian.withValues(alpha: 0.36),
        border: Border.all(
          color: tokens.accentCyan.withValues(alpha: 0.22),
        ),
      ),
      // 【Widget】Text（Flutter 官方文本渲染组件）：以小号科技青等宽体展示聚合统计摘要文本。
      child: Text(
        summaryText,
        style: tokens.monoStyle(
          fontSize: 10.5,
          color: tokens.accentCyan,
        ),
      ),
    );
  }
}

/// 技能分类筛选胶囊组件：提供桌面端手型指针提示与 200 毫秒隐式渐变选中态过渡动效。
class _CategoryFilterChip extends StatelessWidget {
  const _CategoryFilterChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，渲染单个分类筛选胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：在桌面与 Web 端悬停时显示手型点击指针。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获点击并回调父层切换选中分类。
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器组件）：选中态变化时在 200 毫秒内平滑
        // 过渡青橙高亮渐变底面、半透玻璃底色与描边透明度，无需额外声明动画控制器。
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
          // 【Widget】Text（Flutter 官方文本渲染组件）：选中时采用深曜石黑粗体保证对比度，未选时用次级灰蓝。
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

/// 单条技能熟练度展示行组件：依次呈现技能标题与百分比、声明式补间进度条以及工程实践简介。
class _SkillProficiencyRow extends StatelessWidget {
  const _SkillProficiencyRow({required this.skill});

  final SkillDto skill;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，组合技能标题行、
  // 声明式补间进度条与可选的实战摘要段落。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final fraction = (skill.proficiency / 100.0).clamp(0.0, 1.0);

    // 【Widget】Column（Flutter 官方垂直线性布局组件）：纵向紧凑排布标题行、进度条与实战简述。
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Row（Flutter 官方水平线性布局组件）：左侧弹性承载技能名称，右侧对齐暖橙色百分比。
        Row(
          children: <Widget>[
            // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：防止较长的组合技能名称把右侧百分比挤出边界。
            Expanded(
              // 【Widget】Text（Flutter 官方文本渲染组件）：暖米白半粗体绘制技能名称。
              child: Text(
                skill.name,
                style: TextStyle(
                  color: tokens.textPrimary,
                  fontSize: 15,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
            // 【Widget】Text（Flutter 官方文本渲染组件）：暖日落橙加粗等宽体渲染熟练度百分比数值。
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
        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：技能名称行与下方进度条间的 6 像素间距。
        const SizedBox(height: 6),
        // 【Widget】TweenAnimationBuilder<double>（Flutter 官方声明式隐式补间动画组件）：无需把组件改成
        // `StatefulWidget` 或手动销毁动画控制器，挂载后自动按 `easeOutCubic` 曲线在 680 毫秒内平滑填充至目标比例。
        TweenAnimationBuilder<double>(
          tween: Tween<double>(begin: 0, end: fraction),
          duration: const Duration(milliseconds: 680),
          curve: Curves.easeOutCubic,
          builder: (context, value, _) {
            // 【Widget】Container（Flutter 官方装饰盒组件）：5 像素高的半透明深黑圆角进度条底轨。
            return Container(
              height: 5,
              width: double.infinity,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(999),
                color: tokens.obsidian.withValues(alpha: 0.55),
              ),
              // 【Widget】FractionallySizedBox（Flutter 官方按父容器比例定宽组件）：直接消费 `[0.0, 1.0]`
              // 的 `widthFactor` 实现相对轨道总宽的平滑伸缩，免去额外嵌套 `LayoutBuilder` 计算像素宽。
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
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：进度条与实战简述之间的 6 像素间隔。
          const SizedBox(height: 6),
          // 【Widget】Text（Flutter 官方文本渲染组件）：以青灰次级字色与 1.45 行高展示技能工程要点说明。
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

/// 对称架构拓扑映射单元组件：展示一对后端模块与前端模块的对应关系及其职责概述。
class _ArchPairRow extends StatelessWidget {
  const _ArchPairRow({
    required this.leftLabel,
    required this.rightLabel,
    required this.description,
  });

  final String leftLabel;
  final String rightLabel;
  final String description;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建单个双栈模块对照项。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方流式排布双模块标签，下方展示职责说明。
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：在极窄列宽下自动折行避免模块名拼接超宽溢出。
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 6,
          runSpacing: 4,
          children: <Widget>[
            // 【Widget】Text（Flutter 官方文本渲染组件）：科技青等宽体标识后端 Java / Spring 模块名。
            Text(
              leftLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentCyan),
            ),
            // 【Widget】Text（Flutter 官方文本渲染组件）：暖橙双向箭头符号直观传达对称设计理念。
            Text(
              '↔',
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
            // 【Widget】Text（Flutter 官方文本渲染组件）：暖橙等宽体标识前端 Dart / Flutter 模块名。
            Text(
              rightLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
          ],
        ),
        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：模块对照行与职责文字间的 2 像素微距。
        const SizedBox(height: 2),
        // 【Widget】Text（Flutter 官方文本渲染组件）：次级灰蓝字体呈现该层模块的简要职责说明。
        Text(
          description,
          style: TextStyle(color: tokens.textSecondary, fontSize: 12),
        ),
      ],
    );
  }
}
