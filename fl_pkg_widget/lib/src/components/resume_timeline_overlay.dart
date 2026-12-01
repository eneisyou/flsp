// =============================================================================
// 【L1 文件定位】Stage 2 无卡片悬浮 `Résumé` 纵滑时间线叠层（完整内化 `vision.md` Stage 2 规范）
// -----------------------------------------------------------------------------
// - 视觉设计规范（1:1 致敬参考 3D 简历演示视频 `00:04–00:10`）：
//   * **严格无卡片（Cardless）**：绝不包裹任何厚重白底/灰底边框盒，文字直接轻盈悬浮于左侧 3D 侧颜特写
//     与右侧暗青电影遮罩之上；
//   * 斜体衬线大标题 `Résumé` + 贯穿整段里程碑的 `1px` 青->暖白->橙纵向极细引导线；
//   * 随主进度 `orbitProgress ∈ [0.0, 1.0]` 推进，当前高亮经历节点亮起 `10px` 暖日落橙发光圆点，
//     非激活节点柔和半透明退后至 `0.50`，同时整块叠层产生 `±22px` 微妙纵轴视差漂移（Parallax Drift）。
// - 上下游联动：
//   * 数据源：后端 `sp_svc_resume` 表 `t_experience` -> `ExperienceDto` 列表；
//   * 进度源：`NarrativeScrollController.orbitProgress` 与 `PortfolioShellPage` 计算的 `visibility` 包络曲线；
//   * 3D 联动：当前激活里程碑的 `cameraPreset` 同步驱动底层 `AvatarStage` 平滑旋转特写机位。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

/// 【Widget】`ResumeTimelineOverlay`（自定义 Stage 2 无卡片纵滑时间线悬浮叠层）
///
/// - 职责：将后端下发的履历列表渲染为覆盖在 3D 舞台右侧（移动端贴底）的无卡片时间轴，
///   同时通过 `IgnorePointer` 确保指针事件 100% 穿透至底层 3D 舞台，不阻断鼠标视线追踪与滚轮捕获！
class ResumeTimelineOverlay extends StatelessWidget {
  const ResumeTimelineOverlay({
    super.key,
    required this.experiences,
    required this.orbitProgress,
    required this.visibility,
  });

  /// 后端履历节点列表（按 `displayOrder` 升序排列）。
  final List<ExperienceDto> experiences;

  /// Stage 2 归一化环绕进度 `∈ [0.0, 1.0]`，同时决定当前高亮节点索引与视差纵移量。
  final double orbitProgress;

  /// 由 `PortfolioShellPage` 计算的 Stage 2 进出场可见度包络（`0.0` 隐藏 -> `1.0` 清晰 -> `0.0` 让位给 Stage 3）。
  final double visibility;

  // 【注解】@override：覆写 `StatelessWidget.build`，依据 `visibility` 与 `orbitProgress` 纯函数式渲染时间线叠层。
  @override
  Widget build(BuildContext context) {
    // 【性能守卫】[规范] 不可见或数据为空时直接短路返回 `const SizedBox.shrink()`，
    // 跳过后续 `Opacity`（涉及离屏 saveLayer 开销）与整棵时间线子树的构建与绘制！
    if (visibility <= 0.01 || experiences.isEmpty) {
      // 【Widget】SizedBox.shrink：零尺寸常量占位，彻底裁剪不可见叠层的布局与光栅化成本。
      return const SizedBox.shrink();
    }

    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;
    // 将连续进度 [0.0, 1.0] 均匀映射为离散高亮节点下标 [0, experiences.length - 1]
    final activeIndex = (orbitProgress * experiences.length)
        .floor()
        .clamp(0, experiences.length - 1);

    // 【视差算法】当 `orbitProgress` 从 0.0 推向 1.0 时，`verticalShift` 由 +22px 线性滑向 -22px，
    // 让悬浮文字以轻盈反向漂移营造出真实的镜头景深视差！
    final verticalShift = (0.5 - orbitProgress) * 44.0;

    // 【Widget】IgnorePointer（官方指针命中穿透拦截器）：
    //   【作用/原理】令本叠层及其全部后代在 HitTest 阶段直接返回 `false`，不消费任何点击与鼠标 Hover 事件；
    //   【为什么必须用它？】本组件是纯视觉悬浮层，盖在 `AvatarStage` 与 `ScrollytellingViewport` 上方；
    //               若不加 `IgnorePointer`，鼠标划过右侧文字时可能干扰底层悬停反馈。[强制]
    return IgnorePointer(
      // 【Widget】child（对指针完全透明的可见度包络层）：由外部滚动进度连续控制淡入淡出。
      // 【Widget】Opacity（官方实时透明度图层组件）：
      //   【作用/原理】根据外部每帧驱动的连续进度值 `visibility ∈ [0.0, 1.0]` 直接设定整块叠层透明度。
      //   【对比取舍】相比 `AnimatedOpacity`（自带固定时长补间，会滞后于用户滚轮正倒放），
      //               滚轮逐帧直驱场景必须用同步 `Opacity` 保证与 3D 镜头帧率 1:1 锁步！[取舍]
      child: Opacity(
        opacity: visibility.clamp(0.0, 1.0),
        // 【Widget】child（受整体淡入淡出控制的定位锚点）：桌面靠右居中、移动贴底居中。
        // 【Widget】Align（官方单子相对定位组件）：桌面端对齐 `Alignment.centerRight` 避开左侧 3D 特写脸部，移动端沉底对齐。
        child: Align(
          alignment: isMobile ? Alignment.bottomCenter : Alignment.centerRight,
          // 【Widget】child（受对齐定位的时间线阅读容器）：锁定桌面 470px 舒适阅读列宽。
          // 【Widget】Container：组合宽度限制（桌面 470px / 移动撑满）与避让顶栏的四周安全留白。
          child: Container(
            width: isMobile ? double.infinity : 470,
            padding: EdgeInsets.only(
              top: isMobile ? 96 : 108,
              bottom: isMobile ? 36 : 48,
              left: isMobile ? 24 : 36,
              right: isMobile ? 24 : 56,
            ),
            // 【Widget】child（应用纵轴视差平移的内容柱）：纯 GPU 矩阵位移不引发父级重排。
            // 【Widget】Transform.translate（官方矩阵平移组件）：
            //   【作用/原理】仅在绘制阶段修改 Canvas 平移矩阵实现 `±22px` 纵轴视差漂移；
            //   【对比取舍】相比动态改 `Padding` 或 `Positioned.top`（每帧触发 Relayout），
            //               `Transform.translate` 完全跳过布局阶段，60fps 滚轮拖动零卡顿！[规范]
            child: Transform.translate(
              offset: Offset(0, verticalShift),
              // 【Widget】child（时间线标题与轴体主列）：垂直居中紧凑包裹。
              // 【Widget】Column：设置 `MainAxisSize.min` 仅占内容自然高度，配合外层 `Align` 优雅垂直居中。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisAlignment: MainAxisAlignment.center,
                mainAxisSize: MainAxisSize.min,
                // 【Widget】children（斜体衬线大标题 + 等宽操作提示 + 纵轴引导线与节点叠层）：自上而下排布。
                children: <Widget>[
                  // 【Widget】Text：使用杂志感斜体衬线体 `displaySerifStyle` 渲染法语标杆标题 `Résumé`。
                  Text(
                    'Résumé',
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 36 : 46,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox：`const` 6px 标题与微提示间距。
                  const SizedBox(height: 6),
                  // 【Widget】Text：以高辨识度荧光青等宽体提示用户“滚动即可 3D 环绕浏览经历”。
                  Text(
                    'SCROLL TO ORBIT · 经历轨迹',
                    style: tokens.monoStyle(
                      fontSize: 11,
                      color: tokens.accentCyan.withValues(alpha: 0.85),
                      letterSpacing: 1.6,
                    ),
                  ),
                  // 【Widget】SizedBox：`const` 28px 标题区与时间轴正文区呼吸留白。
                  const SizedBox(height: 28),
                  // 【Widget】Stack（官方 Z 轴层叠布局组件）：
                  //   【作用/原理】让非定位子项（里程碑 `Column`）决定整体宽高，再由定位子项（`Positioned` 1px 竖线）
                  //               自动拉伸贴合整段里程碑高度，保证每个圆点（左宽 14px 中心 = 7px）精准落在 `left: 6` 的 1px 细线上！
                  //   【对比取舍】相比手算每行高度拼碎片竖线，`Stack + Positioned` 零像素接缝误差且自适应多行文案。[规范]
                  Stack(
                    // 【Widget】children（底层：贯穿全高的 1px 青->白->橙引导线；顶层：里程碑节点列表）：Z 轴由下到上叠放。
                    children: <Widget>[
                      // 【Widget】Positioned（官方 Stack 绝对定位组件）：
                      //   【作用/原理】同时指定 `top: 6` 与 `bottom: 6`，将 `1px` 竖线从首节点圆心精准拉到末节点圆心。
                      Positioned(
                        left: 6,
                        top: 6,
                        bottom: 6,
                        // 【Widget】child（1px 宽纵向三色渐变轴线）：由 `Positioned` 的上下锚点撑满高度。
                        // 【Widget】Container：绘制 `width: 1` 青->暖白->橙纵向渐变引导线。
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
                      // 【Widget】Column：顺序渲染全部里程碑行，撑起外层 `Stack` 的真实总高度。
                      Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          for (var i = 0; i < experiences.length; i++)
                            // 【Widget】_TimelineMilestoneRow（私有里程碑行组件）：按 `isActive` 驱动暖橙光点与透明度聚光灯效果。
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

/// 【Widget】`_TimelineMilestoneRow`（私有单个履历里程碑行组件）
///
/// - 职责：借助 `AnimatedOpacity` + `AnimatedContainer` 双隐式动画，在滚轮切换高亮经历时，
///   平滑点亮暖日落橙发光圆点并将当前节点透明度从 `0.50` 提亮至 `1.0`，形成电影聚光灯式焦点转移。
class _TimelineMilestoneRow extends StatelessWidget {
  const _TimelineMilestoneRow({
    required this.experience,
    required this.isActive,
    required this.isLast,
  });

  final ExperienceDto experience;
  final bool isActive;
  final bool isLast;

  // 【注解】@override：覆写 `StatelessWidget.build`，渲染“左光点 + 右经历详情”的隐式过渡行。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】AnimatedOpacity（官方隐式透明度过渡组件）：
    //   【作用/原理】当节点在激活态（`1.0`）与退后态（`0.50`）之间离散切换时，自动在 260ms 内柔和淡入淡出。
    //   【对比取舍】此处状态为布尔离散跳变（非逐帧连续），用隐式 `AnimatedOpacity` 过渡最优雅且零样板。[规范]
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 260),
      opacity: isActive ? 1.0 : 0.50,
      // 【Widget】child（带底部行间距的里程碑主体）：末项底部留白清零以对齐竖线终点。
      // 【Widget】Padding：为非末尾里程碑提供 `26px` 呼吸下边距。
      child: Padding(
        padding: EdgeInsets.only(bottom: isLast ? 0 : 26),
        // 【Widget】child（左 14px 轴点槽 + 18px 间距 + 右弹性文字柱）：顶部对齐确保圆点正对年份首行。
        // 【Widget】Row：横向排布时间轴节点圆点与右侧多行经历内容。
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            // 【Widget】SizedBox：固定 `14x22` 占位盒，保证圆点无论放大为 `10px` 还是缩为 `6px` 都稳稳居中不抖动！[规范]
            SizedBox(
              width: 14,
              height: 22,
              // 【Widget】child（在 14x22 槽位内绝对居中的发光圆点）：中心 X=7 精准对齐 `left: 6` 的 1px 竖线。
              // 【Widget】Center（官方二维居中容器）：将圆点稳定锁定在固定槽位正中。
              child: Center(
                // 【Widget】child（激活态放大发光的圆点实体）：受 Center 松弛约束按自身宽高渲染。
                // 【Widget】AnimatedContainer（官方隐式尺寸与光晕过渡容器）：
                //   【作用/原理】激活时 260ms 内由 `6x6` 灰青点放大为 `10x10` 暖日落橙圆点并绽放 `blurRadius: 14` 光晕。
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
            // 【Widget】SizedBox：`const` 18px 轴点与经历文本水平间距。
            const SizedBox(width: 18),
            // 【Widget】Expanded：将时间线容器剩余全部宽度交给经历文字柱，保证多行亮点 bullet 自动折行不溢出。
            Expanded(
              // 【Widget】child（纵向堆叠年份图标、组织名、岗位名与成就要点）：左对齐排布。
              // 【Widget】Column：垂直排布单段经历的四层信息层级。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  // 【Widget】Row：首行并排展示等宽年份区间与语义分类小图标。
                  Row(
                    children: <Widget>[
                      // 【Widget】Text：渲染等宽年份区间（如 `2024 - 至今`），激活态高亮为暖日落橙。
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
                      // 【Widget】SizedBox：`const` 8px 年份与图标间距。
                      const SizedBox(width: 8),
                      // 【Widget】Icon：渲染由后端字符串安全映射出的经历类别图标，激活态点亮荧光青。
                      Icon(
                        _mapExperienceIcon(experience.icon),
                        size: 14,
                        color: isActive
                            ? tokens.accentCyan
                            : tokens.textSecondary,
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox：`const` 4px 紧凑间距。
                  const SizedBox(height: 4),
                  // 【Widget】Text：渲染组织/阶段主名称（暖米白 17px 粗体）。
                  Text(
                    experience.organization,
                    style: TextStyle(
                      color: tokens.textPrimary,
                      fontSize: 17,
                      fontWeight: FontWeight.w700,
                      letterSpacing: -0.2,
                    ),
                  ),
                  // 【Widget】SizedBox：`const` 2px 紧贴间距。
                  const SizedBox(height: 2),
                  // 【Widget】Text：渲染角色/方向头衔（荧光青次主视觉色）。
                  Text(
                    experience.role,
                    style: TextStyle(
                      color: tokens.accentCyan.withValues(alpha: 0.92),
                      fontSize: 13,
                      fontWeight: FontWeight.w500,
                    ),
                  ),
                  if (experience.highlights.isNotEmpty) ...<Widget>[
                    // 【Widget】SizedBox：`const` 8px 角色名与亮点列表隔离间距。
                    const SizedBox(height: 8),
                    for (final bullet in experience.highlights)
                      // 【Widget】Padding：为每条亮点要点添加 `4px` 底部条目间隔。
                      Padding(
                        padding: const EdgeInsets.only(bottom: 4),
                        // 【Widget】child（单条要点文本）：自动折行且保持 `1.5` 舒适行高。
                        // 【Widget】Text：渲染带中点前缀 `· ` 的经历成就要点。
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

  /// 【Dart 3 Switch 表达式】将后端数据库存储的字符串图标名安全映射为 Material Icons 常量，
  /// 遇到未知字符串自动兜底为通用公文包图标，确保前后端新增枚举时前端永不崩溃。
  IconData _mapExperienceIcon(String icon) {
    return switch (icon) {
      'school' => Icons.school_outlined,
      'cloud' => Icons.cloud_outlined,
      'auto_awesome' => Icons.auto_awesome_outlined,
      _ => Icons.work_outline_rounded,
    };
  }
}
