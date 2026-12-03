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

/// 【Widget】`ResumeTimelineOverlay`（本包自定义 Stage 2 无卡片纵滑时间线悬浮叠层）：随滚动进度高亮展示每段履历里程碑并让指针事件穿透到底层 3D 舞台。
///
/// - 职责：将后端返回的履历列表渲染为覆盖在 3D 舞台右侧（移动端贴底）的无卡片时间轴，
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

    // 【Widget】IgnorePointer（Flutter 官方指针穿透拦截器）：让整层悬浮时间线在点击和悬停命中检测时直接放行，
    // 因为这里只做视觉展示，不拦截指针才能确保鼠标划过右侧文字时照样能正常驱动底层 3D 舞台的眼神追踪和滚轮滚动。
    return IgnorePointer(
      // 【Widget】child（放进指针穿透层里的整体可见度包装）：由外层滚动进度连续控制整块时间线的淡入与淡出。
      // 【Widget】Opacity（Flutter 官方实时透明度图层组件）：按每帧算出的 `visibility` 直接设置整层透明度，
      // 相比自带延迟补间的 `AnimatedOpacity`，用它才能在用户上下拖动滚轮时与 3D 镜头一帧不差地严格同步。
      child: Opacity(
        opacity: visibility.clamp(0.0, 1.0),
        // 【Widget】child（受整体淡入淡出控制的屏幕定位节点）：在桌面端贴右居中、在手机端贴底居中停放。
        // 【Widget】Align（Flutter 官方单子相对定位组件）：桌面端对齐到右侧居中以避开左侧 3D 人物特写脸部，移动端则沉到底部居中排列。
        child: Align(
          alignment: isMobile ? Alignment.bottomCenter : Alignment.centerRight,
          // 【Widget】child（定位好之后的时间线阅读内容容器）：桌面端限制在 470 像素宽，移动端铺满屏宽。
          // 【Widget】Container（Flutter 官方组合式布局容器）：同时设定时间线阅读栏的宽度以及避开顶部悬浮导航栏的四周安全留白。
          child: Container(
            width: isMobile ? double.infinity : 470,
            padding: EdgeInsets.only(
              top: isMobile ? 96 : 108,
              bottom: isMobile ? 36 : 48,
              left: isMobile ? 24 : 36,
              right: isMobile ? 24 : 56,
            ),
            // 【Widget】child（施加纵向景深视差位移的时间线主体）：只通过变换矩阵轻微上下漂移而不打扰布局测量。
            // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：在绘制阶段把整块文字随滚动进度平滑上下微移 `±22px` 营造景深视差，
            // 相比每帧改边距会触发布局重排，纯矩阵平移能保证 60fps 滚轮拖动丝滑不卡顿。
            child: Transform.translate(
              offset: Offset(0, verticalShift),
              // 【Widget】child（包含法语大标题、操作提示和时间轴本体的纵向列）：按实际内容高度紧凑包裹并垂直居中。
              // 【Widget】Column（Flutter 官方垂直线性布局）：把 `MainAxisSize.min` 设为紧凑高度，配合外层 `Align` 让整段履历自然垂直居中。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisAlignment: MainAxisAlignment.center,
                mainAxisSize: MainAxisSize.min,
                // 【Widget】children（斜体衬线大标题、等宽滚动提示与贯穿竖线的时间轴节点）：自上而下依次排布。
                children: <Widget>[
                  // 【Widget】Text（Flutter 官方文本渲染组件）：使用杂志感斜体衬线体 `displaySerifStyle` 渲染法语标杆标题 `Résumé`。
                  Text(
                    'Résumé',
                    style: tokens.displaySerifStyle(
                      fontSize: isMobile ? 36 : 46,
                      fontStyle: FontStyle.italic,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在大标题与等宽滚动提示语之间插入 6 像素的紧凑垂直间隔。
                  const SizedBox(height: 6),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：用高辨识度的荧光青等宽字体提示访客继续滚动即可环绕浏览每段经历。
                  Text(
                    'SCROLL TO ORBIT · 经历轨迹',
                    style: tokens.monoStyle(
                      fontSize: 11,
                      color: tokens.accentCyan.withValues(alpha: 0.85),
                      letterSpacing: 1.6,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在标题区与下方时间轴正文之间留出 28 像素的舒展视觉呼吸距离。
                  const SizedBox(height: 28),
                  // 【Widget】Stack（Flutter 官方层叠布局组件）：让非定位的里程碑列表自然撑出总高度，再让绝对定位的 1 像素渐变竖线铺满整段高度，
                  // 这样每行左侧 14 像素圆点槽的正中心（X=7）都能严丝合缝落在竖线上，避免逐行拼接竖线产生像素断缝。
                  Stack(
                    // 【Widget】children（底层是贯穿全高的 1 像素三色竖向引导线，顶层是逐条排列的里程碑节点）：沿前后方向叠放。
                    children: <Widget>[
                      // 【Widget】Positioned（Flutter 官方层叠定位组件）：同时锁定 `left: 6`、`top: 6` 与 `bottom: 6`，把 1 像素竖线从首节点圆心一路连到末节点圆心。
                      Positioned(
                        left: 6,
                        top: 6,
                        bottom: 6,
                        // 【Widget】child（纵向三色渐变轴线本体）：高度由外层 `Positioned` 的上下边界自动拉满。
                        // 【Widget】Container（Flutter 官方装饰盒组件）：绘制 1 像素宽的荧光青到暖白再到落日橙的纵向渐变引导线。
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
                      // 【Widget】Column（Flutter 官方垂直线性布局）：按后端顺序依次排布全部里程碑行，同时撑起外层 `Stack` 的真实高度。
                      Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          for (var i = 0; i < experiences.length; i++)
                            // 【Widget】_TimelineMilestoneRow（本文件私有单条里程碑行组件）：按 `isActive` 驱动暖橙光点放大与透明度聚光灯过渡。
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

/// 【Widget】`_TimelineMilestoneRow`（本文件私有单条履历里程碑行组件）：在滚轮切换焦点时平滑点亮暖橙发光圆点并把文字从半透明提亮到全亮。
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
    // 【Widget】AnimatedOpacity（Flutter 官方隐式透明度过渡组件）：当当前经历在激活全亮（`1.0`）与退后半透明（`0.50`）之间切换时，
    // 自动在 260 毫秒内柔和淡入淡出，相比手写显式动画更适合这种布尔开关切换。
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 260),
      opacity: isActive ? 1.0 : 0.50,
      // 【Widget】child（带底部条目间隔的里程碑行内容）：最后一条经历把底边距归零，好让竖线终点刚好齐平。
      // 【Widget】Padding（Flutter 官方留白容器）：给非末尾的每段履历在底部加上 `26` 像素的舒展间隔，避免相邻经历挤在一起。
      child: Padding(
        padding: EdgeInsets.only(bottom: isLast ? 0 : 26),
        // 【Widget】child（左侧 14 像素圆点槽、18 像素间隔与右侧弹性经历文字柱的水平组合）：顶部对齐让圆点正对年份首行。
        // 【Widget】Row（Flutter 官方水平线性布局）：把左侧的时间轴发光圆点槽和右侧的多行履历文案横向并排放在一起。
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸占位盒）：锁定 `14x22` 的固定圆点槽位，确保圆点从 `6px` 放大到 `10px` 时始终稳稳居中不左右抖动。
            SizedBox(
              width: 14,
              height: 22,
              // 【Widget】child（在 14x22 槽位正中定位的发光圆点）：圆心横坐标正好对齐 `left: 6` 的 1 像素纵轴细线。
              // 【Widget】Center（Flutter 官方居中容器）：把里面的圆点牢牢居中在固定大小的槽位里，同时放松尺寸约束让圆点按自身直径渲染。
              child: Center(
                // 【Widget】child（随激活状态缩放发光的圆点实体）：激活时放大并散发出柔和的暖橙光晕。
                // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：当这一条履历成为当前焦点时，在 260 毫秒内把圆点从 `6x6` 灰青点放大成 `10x10` 暖橙光点并点亮外圈柔光。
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
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在左侧时间轴圆点槽与右侧经历文字块之间隔出 18 像素水平留白。
            const SizedBox(width: 18),
            // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把时间线容器剩下的全部水平宽度交给右侧经历文字区，确保多行亮点说明自动换行不溢出。
            Expanded(
              // 【Widget】child（纵向堆叠年份图标、组织名、头衔与成就要点的文字区）：统一靠左对齐便于快速扫读。
              // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布单段经历的年份行、组织名称、担任角色与要点列表四层信息。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: <Widget>[
                  // 【Widget】Row（Flutter 官方水平线性布局）：在单段经历的第一行并排摆放等宽年份区间与对应的类别小图标。
                  Row(
                    children: <Widget>[
                      // 【Widget】Text（Flutter 官方文本渲染组件）：用等宽字体渲染履历年份区间（如 `2024 - 至今`），激活时点亮为暖日落橙。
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
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在年份文字和右侧类别小图标之间留出 8 像素水平间距。
                      const SizedBox(width: 8),
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：渲染由后端字符串安全转换出的经历类别小图标，激活态提亮为荧光青。
                      Icon(
                        _mapExperienceIcon(experience.icon),
                        size: 14,
                        color: isActive
                            ? tokens.accentCyan
                            : tokens.textSecondary,
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在年份图标首行和下方组织名称之间插入 4 像素紧凑垂直间距。
                  const SizedBox(height: 4),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：用 17 像素粗体暖米白色突出展示当前经历所属的公司、学校或阶段主名称。
                  Text(
                    experience.organization,
                    style: TextStyle(
                      color: tokens.textPrimary,
                      fontSize: 17,
                      fontWeight: FontWeight.w700,
                      letterSpacing: -0.2,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在组织名称与角色头衔之间留出 2 像素极近间距，让两行标题紧密成组。
                  const SizedBox(height: 2),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：用荧光青次主视觉色渲染这段经历中担任的岗位角色或专业方向头衔。
                  Text(
                    experience.role,
                    style: TextStyle(
                      color: tokens.accentCyan.withValues(alpha: 0.92),
                      fontSize: 13,
                      fontWeight: FontWeight.w500,
                    ),
                  ),
                  if (experience.highlights.isNotEmpty) ...<Widget>[
                    // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在角色头衔和下方具体成就要点列表之间隔出 8 像素垂直留白。
                    const SizedBox(height: 8),
                    for (final bullet in experience.highlights)
                      // 【Widget】Padding（Flutter 官方留白容器）：为每条经历成就要点的底部加上 4 像素间隔，让多条要点之间清晰可辨。
                      Padding(
                        padding: const EdgeInsets.only(bottom: 4),
                        // 【Widget】child（单条履历成就要点文本）：在剩余宽度内自动折行，并以 `1.5` 舒适行高展示细节。
                        // 【Widget】Text（Flutter 官方文本渲染组件）：在每条亮点前面拼上中点符号 `· ` 渲染经历里的具体成果说明。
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
