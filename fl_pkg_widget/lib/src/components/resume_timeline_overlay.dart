// =============================================================================
// 【文件定位】Stage 2 无卡片悬浮履历时间线叠层（fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 叙事叠层组件（components/）。
// - 【作用与原理】
//   本组件负责在 Stage 2 环绕特写幕的右侧（移动端贴底）画出无卡片式悬浮履历时间轴：
//   不套厚重边框盒，直接以斜体衬线大标题 `Résumé` 搭配贯穿全部经历的 `1px` 青->暖白->橙纵线呈现；
//   随着滚动进度 `orbitProgress` 从 `0.0` 推向 `1.0`，当前聚焦经历的暖日落橙圆点亮起并放大，
//   其余节点退后到 `0.50` 半透明，同时整块时间线产生 `±22px` 的轻微纵向景深视差。
//   最外层套用 `IgnorePointer` 让所有鼠标移动和滚轮事件直接落到底层 3D 舞台上。
// - 【依赖来源】
//   * `experiences`：来自 `PortfolioShellView` 传入的 `ResumeBundleDto.experiences`（后端 `t_experience`）；
//   * `orbitProgress`：来自 `NarrativeScrollController.orbitProgress`；
//   * `visibility`：由 `PortfolioShellView` 根据当前主进度算出的进出场透明度包络。
// - 【数据流向】
//   后端履历列表 + 滚轮进度 ──▶ `PortfolioShellView` ──▶ `ResumeTimelineOverlay`（纯只读视觉呈现，不修改任何状态）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

// 【分区】Stage 2 无卡片时间线悬浮叠层

/// Stage 2 履历环绕阶段的无卡片悬浮时间线组件，按滚轮进度高亮对应履历里程碑，同时不阻挡鼠标与底层 3D 舞台交互。
class ResumeTimelineOverlay extends StatelessWidget {
  const ResumeTimelineOverlay({
    super.key,
    required this.experiences,
    required this.orbitProgress,
    required this.visibility,
  });

  /// 按 `displayOrder` 升序排列的履历里程碑列表。
  final List<ExperienceDto> experiences;

  /// Stage 2 归一化环绕进度（范围 `0.0..1.0`），同时决定高亮节点下标和纵向视差位移量。
  final double orbitProgress;

  /// 由 `PortfolioShellView` 计算的进出场可见度（`0.0` 隐藏、`1.0` 清晰展示）。
  final double visibility;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，依据可见度与环绕进度纯函数式绘制时间线叠层。
  @override
  Widget build(BuildContext context) {
    // 当可见度接近 0 或履历列表为空时提前返回零尺寸占位盒，跳过 `Opacity` 离屏绘制和整棵时间线子树的构建。
    if (visibility <= 0.01 || experiences.isEmpty) {
      // 【Widget】SizedBox.shrink（Flutter 官方零尺寸空占位组件）：不可见时彻底省去时间线子树的布局与光栅化开销。
      return const SizedBox.shrink();
    }

    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;
    // 把连续进度 `0.0..1.0` 均匀划分到 `[0, experiences.length - 1]` 区间，确定当前高亮的履历下标。
    final activeIndex = (orbitProgress * experiences.length).floor().clamp(
      0,
      experiences.length - 1,
    );

    // 随着 `orbitProgress` 从 `0.0` 推向 `1.0`，`verticalShift` 从 `+22px` 滑向 `-22px`，营造轻盈的镜头景深视差。
    final verticalShift = (0.5 - orbitProgress) * 44.0;

    // 【Widget】IgnorePointer（Flutter 官方指针穿透组件）：让整块时间线在命中检测时直接放行所有点击、悬停和滚轮事件，
    // 确保鼠标划过文字上方时依然能驱动底层 3D 舞台的眼神追踪与滚轮推进。
    return IgnorePointer(
      // 【Widget】Opacity（Flutter 官方实时透明度组件）：按每帧传进来的 `visibility` 精确控制整层淡入淡出，
      // 相比自带延迟补间的 `AnimatedOpacity`，能确保文字透明度与 3D 镜头进度逐帧对齐。
      child: Opacity(
        opacity: visibility.clamp(0.0, 1.0),
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：桌面端靠右居中停放以避开左侧 3D 人物特写，移动端则贴底居中摆放。
        child: Align(
          alignment: isMobile ? Alignment.bottomCenter : Alignment.centerRight,
          // 【Widget】Container（Flutter 官方布局容器）：桌面端限制时间线阅读栏宽度为 470 像素、移动端占满宽度，并加上避开顶部导航栏的四周安全留白。
          child: Container(
            width: isMobile ? double.infinity : 470,
            padding: EdgeInsets.only(
              top: isMobile ? 96 : 108,
              bottom: isMobile ? 36 : 48,
              left: isMobile ? 24 : 36,
              right: isMobile ? 24 : 56,
            ),
            // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：在绘制阶段把整块内容按 `verticalShift` 平滑微移 `±22px`，
            // 只改绘制矩阵不触发布局重算，滚轮快速拖动时同样顺滑。
            child: Transform.translate(
              offset: Offset(0, verticalShift),
              // 【Widget】Column（Flutter 官方垂直线性布局）：设置 `MainAxisSize.min` 紧凑包裹标题、滚动提示和时间轴本体，便于外层 `Align` 居中定位。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisAlignment: MainAxisAlignment.center,
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Text（Flutter 官方文本组件）：使用杂志感斜体衬线字体渲染 `Résumé` 主标题。
                  Text(
                    'Résumé',
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 36 : 46,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在大标题与滚动提示之间插入 6 像素紧凑间距。
                  const SizedBox(height: 6),
                  // 【Widget】Text（Flutter 官方文本组件）：以荧光青等宽字体提示访客继续滚动即可环绕浏览履历轨迹。
                  Text(
                    'SCROLL TO ORBIT · 经历轨迹',
                    style: tokens.monoStyle(
                      fontSize: 11,
                      color: tokens.accentCyan.withValues(alpha: 0.85),
                      letterSpacing: 1.6,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在页眉与下方时间轴列表之间留出 28 像素舒展留白。
                  const SizedBox(height: 28),
                  // 【Widget】Stack（Flutter 官方层叠布局组件）：让非定位的里程碑 `Column` 自然撑出总高度，
                  // 再用绝对定位的 `Positioned` 让 1 像素渐变竖线从首行圆心贯穿到末行圆心，避免逐行拼接竖线出现像素断缝。
                  Stack(
                    children: <Widget>[
                      // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：锁定 `left: 6`、`top: 6` 与 `bottom: 6`，精准对齐每行 14 像素圆点槽的中心轴。
                      Positioned(
                        left: 6,
                        top: 6,
                        bottom: 6,
                        // 【Widget】Container（Flutter 官方装饰盒组件）：绘制 1 像素宽的荧光青 -> 暖白 -> 落日橙竖向渐变引导线。
                        child: Container(
                          width: 1,
                          decoration: BoxDecoration(
                            gradient: LinearGradient(
                              begin: Alignment.topCenter,
                              end: Alignment.bottomCenter,
                              colors: <Color>[
                                tokens.accentCyan.withValues(alpha: 0.55),
                                tokens.textPrimary.withValues(alpha: 0.30),
                                tokens.accentOrange.withValues(alpha: 0.55),
                              ],
                            ),
                          ),
                        ),
                      ),
                      // 【Widget】Column（Flutter 官方垂直线性布局）：按顺序排布全部履历里程碑行，同时撑起外层 `Stack` 的实际高度。
                      Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          for (var i = 0; i < experiences.length; i++)
                            // 【Widget】_TimelineMilestoneRow（本文件私有单条履历里程碑行组件）：按 `isActive` 切换发光圆点尺寸与文字聚光透明度。
                            _TimelineMilestoneRow(
                              experience: experiences[i],
                              isActive: i == activeIndex,
                              isLast: i == experiences.length - 1,
                            ),
                        ],
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}

// 【分区】单条履历里程碑行

/// 单条履历里程碑展示行，利用 `AnimatedOpacity` 与 `AnimatedContainer` 在焦点切换时平滑点亮暖橙发光圆点并将整行提亮。
class _TimelineMilestoneRow extends StatelessWidget {
  const _TimelineMilestoneRow({
    required this.experience,
    required this.isActive,
    required this.isLast,
  });

  final ExperienceDto experience;
  final bool isActive;
  final bool isLast;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，渲染「左发光圆点 + 右经历文字」的隐式过渡行。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】AnimatedOpacity（Flutter 官方隐式透明度过渡组件）：在激活全亮（`1.0`）与退后半透明（`0.50`）之间平滑过渡 260 毫秒，形成聚光灯焦点切换感。
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 260),
      opacity: isActive ? 1.0 : 0.50,
      // 【Widget】Padding（Flutter 官方留白组件）：给除最后一条外的每条经历底部加上 26 像素行距，末行归零让竖线终点齐平。
      child: Padding(
        padding: EdgeInsets.only(bottom: isLast ? 0 : 26),
        // 【Widget】Row（Flutter 官方水平线性布局）：左侧放固定 14 像素宽的圆点槽，右侧放弹性文字柱，顶部对齐使圆点正对年份首行。
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：锁死 `14x22` 的圆点槽，保证圆点从 `6px` 放大到 `10px` 时中心始终对齐纵轴而不左右晃动。
            SizedBox(
              width: 14,
              height: 22,
              // 【Widget】Center（Flutter 官方居中容器）：把发光圆点居中摆放在 `14x22` 槽位正中，同时放松尺寸约束让圆点按自身直径绘制。
              child: Center(
                // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：激活时在 260 毫秒内把圆点从 `6x6` 灰青小点放大成 `10x10` 暖橙光点并亮起外光晕。
                child: AnimatedContainer(
                  duration: const Duration(milliseconds: 260),
                  width: isActive ? 10 : 6,
                  height: isActive ? 10 : 6,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: isActive
                        ? tokens.accentOrange
                        : tokens.textSecondary.withValues(alpha: 0.7),
                    boxShadow: isActive
                        ? <BoxShadow>[
                            BoxShadow(
                              color: tokens.accentOrange.withValues(
                                alpha: 0.75,
                              ),
                              blurRadius: 14,
                              spreadRadius: 2,
                            ),
                          ]
                        : null,
                  ),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在圆点槽和右侧经历正文之间留出 18 像素水平间距。
            const SizedBox(width: 18),
            // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把剩余水平宽度全部交给右侧履历文案，保证多行要点自动折行不溢出。
            Expanded(
              // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布年份行、组织名称、岗位头衔与成果亮点列表。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  // 【Widget】Row（Flutter 官方水平线性布局）：并排展示年份区间文字与对应的小图标。
                  Row(
                    children: <Widget>[
                      // 【Widget】Text（Flutter 官方文本组件）：以等宽字体展示履历年份区间，激活时点亮为暖日落橙。
                      Text(
                        experience.period,
                        style: tokens.monoStyle(
                          fontSize: 12,
                          color: isActive
                              ? tokens.accentOrange
                              : tokens.textSecondary,
                          fontWeight: FontWeight.w600,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：在年份文字与小图标之间隔出 8 像素间距。
                      const SizedBox(width: 8),
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制后端图标代号对应的分类图标，激活时提亮为荧光青。
                      Icon(
                        _mapExperienceIcon(experience.icon),
                        size: 14,
                        color: isActive
                            ? tokens.accentCyan
                            : tokens.textSecondary,
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在年份行与组织名之间留出 4 像素间距。
                  const SizedBox(height: 4),
                  // 【Widget】Text（Flutter 官方文本组件）：用 17 像素粗体暖米白色展示公司、学校或阶段主名称。
                  Text(
                    experience.organization,
                    style: TextStyle(
                      color: tokens.textPrimary,
                      fontSize: 17,
                      fontWeight: FontWeight.w700,
                      letterSpacing: -0.2,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：在组织名与头衔之间隔出 2 像素紧凑距离。
                  const SizedBox(height: 2),
                  // 【Widget】Text（Flutter 官方文本组件）：用荧光青色渲染该阶段担任的角色或专业头衔。
                  Text(
                    experience.role,
                    style: TextStyle(
                      color: tokens.accentCyan.withValues(alpha: 0.92),
                      fontSize: 13,
                      fontWeight: FontWeight.w500,
                    ),
                  ),
                  if (experience.highlights.isNotEmpty) ...<Widget>[
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：在头衔和成就要点之间隔出 8 像素间距。
                    const SizedBox(height: 8),
                    for (final bullet in experience.highlights)
                      // 【Widget】Padding（Flutter 官方留白组件）：给每条成就要点底部加上 4 像素行距。
                      Padding(
                        padding: const EdgeInsets.only(bottom: 4),
                        // 【Widget】Text（Flutter 官方文本组件）：用中点符号 `· ` 开头展示该段经历的具体成果说明。
                        child: Text(
                          '· $bullet',
                          style: TextStyle(
                            color: tokens.textPrimary.withValues(alpha: 0.82),
                            fontSize: 12.5,
                            height: 1.5,
                          ),
                        ),
                      ),
                  ],
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  /// 使用 Dart 3 switch 表达式把后端存储的图标代号转换为 Material Icons；遇到未知代号时回退为通用公文包图标，确保前后端新增类型时不报错。
  IconData _mapExperienceIcon(String icon) {
    return switch (icon) {
      'school' => Icons.school_outlined,
      'cloud' => Icons.cloud_outlined,
      'auto_awesome' => Icons.auto_awesome_outlined,
      _ => Icons.work_outline_rounded,
    };
  }
}
