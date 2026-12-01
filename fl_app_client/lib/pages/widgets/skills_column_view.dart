// =============================================================================
// 【L1 文件定位】Stage 4 专栏「02 技术栈与架构」（fl_app_client/lib/pages/widgets/skills_column_view.dart）
// -----------------------------------------------------------------------------
// - 职责：展示后端 MyBatis 持久化的个人技能熟练度矩阵，支持按分类胶囊筛选、
//   交错淡入动画与进度条平滑填充，并在底部通过 `GlassCard` + `ResponsiveGrid`
//   直观呈现 `flsp` 前后端对称 Monorepo 模块拓扑对照表。
// - 设计系统与官方组件教学亮点：
//   同一专栏内集中实战 `Wrap`（防溢出筛选芯片）、`TweenAnimationBuilder` + `FractionallySizedBox`
//   （零 `AnimationController` 声明式进度条动效）以及 `fl_pkg_widget` 三大组件
//   （`FadeSlideEntrance` + `GlassCard` + `ResponsiveGrid`）！
// - 上下游引用：
//   * 上游挂载：由 `PortfolioShellPage`（桌面端第 2 栏 & 移动端 Tab 1）传入 `skills`、
//     `selectedCategory` 与 `onCategoryChanged`（派发 `ResumeEvent.skillFilterChanged`）；
//   * 对应后端服务：数据源自 `sp_svc_resume`（8081，MyBatis Mapper 查询 `t_skill` 表）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:material_ui/material_ui.dart';

/// Stage 4 第二专栏「02 技术栈与架构」纯展示无状态组件（筛选状态提升至 `ResumeBloc` 管理）。
class SkillsColumnView extends StatelessWidget {
  const SkillsColumnView({
    super.key,
    required this.skills,
    required this.selectedCategory,
    required this.onCategoryChanged,
    this.showRightDivider = true,
  });

  final List<SkillDto> skills;
  final String? selectedCategory;
  final ValueChanged<String?> onCategoryChanged;
  final bool showRightDivider;

  // 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），构建技能筛选区、进度条列表与架构拓扑卡
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 利用 Set 去重并保持首次出现顺序，动态抽取后端返回的所有技能分类
    final categories = <String>{for (final s in skills) s.category}.toList();
    final filtered = selectedCategory == null
        ? skills
        : skills.where((s) => s.category == selectedCategory).toList();

    // 【Widget】EditorialColumn（自定义 `fl_pkg_widget` 杂志专栏统一骨架）：提供「02」编号、标题、副标题与右侧细分割线
    return EditorialColumn(
      indexLabel: '02',
      title: '技术栈与架构',
      subtitle: 'Java 25 / Spring Boot 4 微服务基座 ↔ Flutter 3.50 / Dart 3.14 跨端工作区',
      showRightDivider: showRightDivider,
      // 【Widget】child（`EditorialColumn.child`）：专栏正文垂直布局
      // 【Widget】Column（官方垂直线性布局组件）：上方固定分类芯片流 + 下方弹性可滚动技能与拓扑区
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        // 【Widget】children（`Column.children`）：筛选胶囊流 -> 间距 -> 撑满剩余高度的滚动列表
        children: <Widget>[
          // 【Widget】Wrap（官方流式自动换行布局组件）
          // - 原理：当技能分类芯片超过单栏宽度时自动折行，绝不触发 `Row` 水平溢出，且支持统一横纵间距。[规范]
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              // 【Widget】_CategoryFilterChip（本文件私有分类筛选胶囊）：“全部”芯片，点击传 `null` 清除筛选
              _CategoryFilterChip(
                label: '全部 (${skills.length})',
                selected: selectedCategory == null,
                onTap: () => onCategoryChanged(null),
              ),
              for (final category in categories)
                // 【Widget】_CategoryFilterChip：单个分类芯片，再次点击已选中分类自动反选回“全部”
                _CategoryFilterChip(
                  label: category,
                  selected: selectedCategory == category,
                  onTap: () => onCategoryChanged(
                    selectedCategory == category ? null : category,
                  ),
                ),
            ],
          ),
          // 【Widget】SizedBox（官方固定间距盒）：芯片区与技能列表之间的 18px 垂直留白
          const SizedBox(height: 18),
          // 【Widget】Expanded（官方弹性撑满子项）
          // - 原理：为下方 `ListView` 赋予父 `Column` 的剩余有界高度，避免无限高度约束冲突。[强制]
          Expanded(
            // 【Widget】ListView（官方垂直滚动列表）
            // - 原理：此处条目总数有限（技能项 + 底部 1 张架构卡）且包含异构子项，直接使用 `ListView(children: ...)`
            //   比 `ListView.builder` 在多类型分支判断上更直观清晰。[取舍]
            child: ListView(
              padding: EdgeInsets.zero,
              children: <Widget>[
                for (var i = 0; i < filtered.length; i++) ...<Widget>[
                  // 【Widget】FadeSlideEntrance（自定义 `fl_pkg_widget` 显式交错入场动效组件）
                  // - 原理：按索引 `i * 55ms` 错峰触发淡入上浮，营造杂志目录瀑布流般优雅的视觉节奏。
                  FadeSlideEntrance(
                    delay: Duration(milliseconds: i * 55),
                    // 【Widget】_SkillProficiencyRow（本文件私有技能熟练度行）：渲染技能名、百分比、动画进度条与经验说明
                    child: _SkillProficiencyRow(skill: filtered[i]),
                  ),
                  // 【Widget】SizedBox：相邻技能项之间的 14px 垂直间距
                  const SizedBox(height: 14),
                ],
                // 【Widget】SizedBox：技能列表与底部拓扑卡片之间的额外 6px 缓冲留白
                const SizedBox(height: 6),
                // 【Widget】GlassCard（自定义 `fl_pkg_widget` 毛玻璃卡片组件）
                // - 原理：带半透深色玻璃底板与鼠标悬停微浮起交互，承载 `flsp` 对称 Monorepo 架构速览表。
                GlassCard(
                  padding: const EdgeInsets.all(16),
                  // 【Widget】child（`GlassCard.child`）：卡片内的标题行与响应式双列网格
                  // 【Widget】Column：纵向排列拓扑卡眉标行与双列网格内容
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: <Widget>[
                      // 【Widget】Row（官方水平线性布局组件）：横向排列层级图标与大写等宽眉标
                      Row(
                        children: <Widget>[
                          // 【Widget】Icon（官方矢量图标组件）：多层架构图标，象征前后端分层体系
                          Icon(
                            Icons.layers_outlined,
                            size: 16,
                            color: tokens.accentCyan,
                          ),
                          // 【Widget】SizedBox：图标与眉标间的 8px 水平间距
                          const SizedBox(width: 8),
                          // 【Widget】Text（官方文本组件）：青色等宽架构卡片眉标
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
                      // 【Widget】SizedBox：眉标行与下方网格之间的 12px 垂直间距
                      const SizedBox(height: 12),
                      // 【Widget】ResponsiveGrid（自定义 `fl_pkg_widget` 容器级自适应网格）
                      // - 原理：底层基于 `LayoutBuilder` 测量自身卡片实际宽度（而非全局屏幕宽度），
                      //   在满足每列至少 `210px` 时自动排成 2 列，窄栏自动优雅降级为 1 列，实现真正的组件级响应式！[规范]
                      const ResponsiveGrid(
                        minItemWidth: 210,
                        maxColumns: 2,
                        spacing: 10,
                        runSpacing: 10,
                        // 【Widget】children（`ResponsiveGrid.children`）：三组“Java 后端 ↔ Dart/Flutter 前端”对称模块映射项
                        children: <Widget>[
                          // 【Widget】_ArchPairRow（本文件私有架构对照项）：基础契约层对照
                          _ArchPairRow(
                            leftLabel: 'ja_lib_common',
                            rightLabel: 'da_pkg_common',
                            description: '零框架契约 DTO · ApiResponse · 统一异常',
                          ),
                          // 【Widget】_ArchPairRow：基础设施与组件库层对照
                          _ArchPairRow(
                            leftLabel: 'sp_lib_config',
                            rightLabel: 'fl_pkg_widget',
                            description: 'Spring Starter 自动装配 ↔ 黑青橙 3D 设计系统',
                          ),
                          // 【Widget】_ArchPairRow：同域技术双对照亮点说明
                          _ArchPairRow(
                            leftLabel: 'JPA + MyBatis / VT',
                            rightLabel: 'Bloc + Cubit',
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
}

/// 技能分类筛选胶囊：支持鼠标手型光标与 200ms 选中态渐变平滑切换。
class _CategoryFilterChip extends StatelessWidget {
  const _CategoryFilterChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建可点击的隐式动画筛选芯片
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（官方鼠标悬停感知组件）：桌面/Web 端悬停切换为手型点击光标
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（官方手势识别器）：点击通知父层切换技能分类
      child: GestureDetector(
        onTap: onTap,
        // 【Widget】AnimatedContainer（官方隐式动画容器）
        // - 原理：选中态切换时在 200ms 内平滑插值渐变背景、暗色底面与描边颜色，无需手写 `AnimationController`。[规范]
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
          // 【Widget】Text：等宽体芯片文案，选中态切为深黑粗体确保高对比度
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

/// 单条技能熟练度展示行：含名称/百分比标题行、声明式补间进度条与可选一句话实战说明。
class _SkillProficiencyRow extends StatelessWidget {
  const _SkillProficiencyRow({required this.skill});

  final SkillDto skill;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，组合技能指标行与平滑填充进度条
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final fraction = (skill.proficiency / 100.0).clamp(0.0, 1.0);

    // 【Widget】Column：纵向排列“名称+百分比行 -> 渐变进度条 -> 技能摘要”
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Row：左侧弹性技能名称 + 右侧暖橙色百分比数字
        Row(
          children: <Widget>[
            // 【Widget】Expanded：确保超长技能名自动占满左侧空间并在必要时折行，不把右侧百分比挤出边界
            Expanded(
              // 【Widget】Text：加粗高亮技能名称
              child: Text(
                skill.name,
                style: TextStyle(
                  color: tokens.textPrimary,
                  fontSize: 15,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ),
            // 【Widget】Text：暖橙色等宽熟练度百分比数值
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
        // 【Widget】SizedBox：标题行与进度条之间的 6px 间距
        const SizedBox(height: 6),
        // 【Widget】TweenAnimationBuilder<double>（Flutter 官方声明式隐式补间动画组件）
        // - 原理：无需将组件改成 `StatefulWidget` 也不必管理 `AnimationController` 与 `dispose()`，
        //   首次挂载即自动以 `easeOutCubic` 曲线在 680ms 内从 `0` 平滑插值到目标比例 `fraction`！
        // - 选型对比：[规范] 单向入场或数值变化过渡首选 `TweenAnimationBuilder`，代码量比显式动画减少 70%。
        TweenAnimationBuilder<double>(
          tween: Tween<double>(begin: 0, end: fraction),
          duration: const Duration(milliseconds: 680),
          curve: Curves.easeOutCubic,
          builder: (context, value, _) {
            // 【Widget】Container（官方装饰盒）：5px 高度的半透黑底全圆角进度条轨道
            return Container(
              height: 5,
              width: double.infinity,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(999),
                color: tokens.obsidian.withValues(alpha: 0.55),
              ),
              // 【Widget】FractionallySizedBox（Flutter 官方按父容器比例定尺寸组件）
              // - 原理：直接接收 `[0.0, 1.0]` 的 `widthFactor: value` 相对父轨道宽度等比伸缩，
              //   无需外包 `LayoutBuilder` 手动拿像素宽度做乘法，配合 `TweenAnimationBuilder` 堪称黄金搭档！[规范]
              child: FractionallySizedBox(
                alignment: Alignment.centerLeft,
                widthFactor: value,
                // 【Widget】Container：青橙渐变填充条本体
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
          // 【Widget】SizedBox：进度条与补充说明之间的 6px 间距
          const SizedBox(height: 6),
          // 【Widget】Text：灰蓝次级色渲染技能实战简述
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

/// 架构拓扑对称映射单元：展示一对“后端模块 ↔ 前端模块”及其职责说明。
class _ArchPairRow extends StatelessWidget {
  const _ArchPairRow({
    required this.leftLabel,
    required this.rightLabel,
    required this.description,
  });

  final String leftLabel;
  final String rightLabel;
  final String description;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建单个模块对照网格单元
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】Column：上方“左模块 ↔ 右模块”标签行 + 下方职责说明文字
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        // 【Widget】Wrap：防止极窄屏下模块名拼接超宽溢出，自动折行保持居中对齐
        Wrap(
          crossAxisAlignment: WrapCrossAlignment.center,
          spacing: 6,
          runSpacing: 4,
          children: <Widget>[
            // 【Widget】Text：科技青等宽后端模块名
            Text(
              leftLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentCyan),
            ),
            // 【Widget】Text：暖橙双向对照符号
            Text(
              '↔',
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
            // 【Widget】Text：暖橙等宽前端模块名
            Text(
              rightLabel,
              style: tokens.monoStyle(fontSize: 11, color: tokens.accentOrange),
            ),
          ],
        ),
        // 【Widget】SizedBox：模块对与职责说明间的 2px 微距
        const SizedBox(height: 2),
        // 【Widget】Text：灰蓝次级说明文案
        Text(
          description,
          style: TextStyle(color: tokens.textSecondary, fontSize: 12),
        ),
      ],
    );
  }
}
