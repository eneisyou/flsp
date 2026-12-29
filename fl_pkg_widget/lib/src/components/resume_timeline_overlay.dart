// =============================================================================
// 【文件定位】Stage 2 无卡片悬浮履历时间线叠层（fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 叙事叠层组件（components/）。
// - 【作用与原理】
//   本组件负责在 Stage 2 环绕特写幕的右侧（移动端贴底）渲染无卡片式悬浮履历时间轴：
//   不包裹厚重卡片边框，而是直接以斜体衬线标题 `Résumé` 搭配贯穿全部经历的 `1px` 青->暖白->橙竖向引导线呈现；
//   随着滚轮进度 `orbitProgress` 从 `0.0` 推进到 `1.0`，当前焦点经历对应的暖日落橙圆点放大并亮起外发光，
//   非焦点行退后至 `0.50` 半透明，同时整块时间线叠加 `±22px` 的轻微纵向位移产生镜头视差效果。
//   最外层使用 `IgnorePointer` 放行全部指针事件，避免文字层截断底层 3D 舞台的滚轮推进与眼神追踪。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 唯一直接挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（主 `Stack` 第 3 层）；
//   * 数据与进度来源：
//     - `experiences`：来自 `da_pkg_common/lib/src/model/resume_models.dart` 的 `ResumeBundleDto.experiences`
//       （后端对应 `resume.t_experience` 表，初始化种子见 `sp_svc_resume_mybatis/src/main/resources/db/changelog/resume/002-seed-dev-resume-data.yaml`）；
//     - `orbitProgress`：来自 `fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart` 的 `NarrativeScrollController.orbitProgress`；
//     - `visibility`：由 `PortfolioShellView.build` 综合 `masterProgress` 与 `dockProgress` 计算出的渐入渐出透明度。
// - 【数据流向】
//   履历列表 + 滚轮进度 + 可见度 ──▶ `PortfolioShellView` ──▶ `ResumeTimelineOverlay`（纯只读无状态渲染，不反向修改任何业务状态）。
// =============================================================================

// 引入纯 Dart 数据包以使用不可变履历条目模型 `ExperienceDto`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Material 3 组件库，提供 `StatelessWidget`、`IgnorePointer`、`Opacity`、`Transform`、`Stack`、`AnimatedOpacity` 与 `AnimatedContainer`。
import 'package:material_ui/material_ui.dart';

// 引入同包黑·青·橙配色主题扩展，通过 `context.flspTokens` 与 `context.isMobileViewport` 读取配色和断点。
import '../theme/flsp_theme.dart';

// 【分区】Stage 2 无卡片时间线悬浮叠层

/// Stage 2 履历环绕阶段的无卡片悬浮时间线组件，按滚轮进度高亮对应履历里程碑，同时不阻挡鼠标与底层 3D 舞台交互。
class ResumeTimelineOverlay extends StatelessWidget {
  /// 创建 Stage 2 悬浮履历时间线叠层。
  const ResumeTimelineOverlay({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 按展示顺序排列的履历里程碑列表，来自 `PortfolioShellView` 传入的 `widget.bundle.experiences`。
    required this.experiences,
    // Stage 2 归一化环绕进度（`0.0..1.0`），来自 `NarrativeScrollController.orbitProgress`，决定当前高亮项和纵向位移。
    required this.orbitProgress,
    // 由 `PortfolioShellView` 按主进度包络算出的实时透明度（`0.0` 完全隐藏、`1.0` 完全显示）。
    required this.visibility,
  });

  /// 按 `displayOrder` 升序排列的履历里程碑列表。
  final List<ExperienceDto> experiences;

  /// Stage 2 归一化环绕进度（范围 `0.0..1.0`），同时决定高亮节点下标和纵向视差位移量。
  final double orbitProgress;

  /// 由 `PortfolioShellView` 计算的进出场可见度（`0.0` 隐藏、`1.0` 清晰展示）。
  final double visibility;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，依据可见度与环绕进度纯函数式绘制时间线叠层；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色与视口断点。
    BuildContext context,
  ) {
    // 当可见度接近 0 或履历列表为空时提前返回零尺寸占位盒，跳过 `Opacity` 离屏合成和整棵时间线子树构建。
    if (visibility <= 0.01 || experiences.isEmpty) {
      // 【Widget】SizedBox.shrink（Flutter 官方零宽高空占位组件）：不可见时彻底省去时间线子树的布局与光栅化开销。
      return const SizedBox.shrink();
    }

    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 判断是否为移动端窄屏（`< 768px`），以决定时间线靠右居中还是贴底居中。
    final isMobile = context.isMobileViewport;
    // 把连续进度 `0.0..1.0` 均匀划分到 `[0, experiences.length - 1]` 区间，算出当前高亮的履历下标。
    final activeIndex = (orbitProgress * experiences.length).floor().clamp(
      0,
      experiences.length - 1,
    );

    // 随着 `orbitProgress` 从 `0.0` 推向 `1.0`，`verticalShift` 从 `+22px` 滑向 `-22px`，
    // 使时间线整体随滚轮缓慢上移，与左侧 3D 人物的镜头环绕形成轻微纵向景深视差。
    final verticalShift = (0.5 - orbitProgress) * 44.0;

    // 【Widget】IgnorePointer（Flutter 官方指针穿透组件）：让整块时间线在命中测试时直接放行所有点击、悬停和滚轮事件，
    // 确保鼠标划过文字上方时依然能驱动底层 3D 舞台的眼神追踪与滚轮推进。
    return IgnorePointer(
      // 【Widget】Opacity（Flutter 官方实时透明度组件）：按每帧传入的 `visibility` 精确同步淡入淡出，
      // 相比自带补间延迟的 `AnimatedOpacity`，能确保文字透明度和 3D 镜头进度逐帧对齐无拖影。
      child: Opacity(
        opacity: visibility.clamp(0.0, 1.0),
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：桌面端靠右居中避让左侧 3D 人物特写，移动端则贴底居中摆放。
        child: Align(
          alignment: isMobile ? Alignment.bottomCenter : Alignment.centerRight,
          // 【Widget】Container（Flutter 官方布局容器）：桌面端限制阅读栏宽 470px、移动端占满宽度，并加上避开顶部悬浮导航栏的四周安全留白。
          child: Container(
            width: isMobile ? double.infinity : 470,
            padding: EdgeInsets.only(
              top: isMobile ? 96 : 108,
              bottom: isMobile ? 36 : 48,
              left: isMobile ? 24 : 36,
              right: isMobile ? 24 : 56,
            ),
            // 【Widget】Transform.translate（Flutter 官方矩阵平移组件）：在绘制阶段把整块时间线按 `verticalShift` 平移 `±22px`，
            // 只更新绘制变换矩阵而不触发布局重算，快速拖动滚轮时同样顺滑。
            child: Transform.translate(
              offset: Offset(0, verticalShift),
              // 【Widget】SingleChildScrollView（Flutter 官方单子滚动视口，配合 `NeverScrollableScrollPhysics`）：
              // 外层已有 `IgnorePointer` 不拦截滚轮，此处仅在较矮视口高度下防止 Stage 2 时间线列触发底部 RenderFlex 溢出报错。
              child: SingleChildScrollView(
                physics: const NeverScrollableScrollPhysics(),
                // 【Widget】Column（Flutter 官方垂直线性布局）：设为 `MainAxisSize.min` 紧凑包裹标题、滚动提示和时间轴本体，便于外层 `Align` 居中定位。
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisAlignment: MainAxisAlignment.center,
                  mainAxisSize: MainAxisSize.min,
                  children: <Widget>[
                    // 【Widget】Text（Flutter 官方文本组件）：使用斜体衬线标题样式渲染 `Résumé` 主标题。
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
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：在页眉与下方时间轴列表之间留出 28 像素垂直间距。
                    const SizedBox(height: 28),
                    // 【Widget】Stack（Flutter 官方层叠布局组件）：让非定位的里程碑 `Column` 自然撑出总高度，
                    // 再用绝对定位的 `Positioned` 让 `1px` 渐变竖线从首行圆心贯穿到末行圆心，避免逐行拼接竖线出现像素断缝。
                    Stack(
                      children: <Widget>[
                        // 【Widget】Positioned（Flutter 官方层叠绝对定位组件）：锁定 `left: 6`、`top: 6` 与 `bottom: 6`，精准对齐每行 `14px` 宽圆点槽的中轴线。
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
                              // 【Widget】_TimelineMilestoneRow（本文件私有单条履历里程碑行组件）：按 `isActive` 切换发光圆点尺寸与文字高亮透明度。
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
      ),
    );
  }
}

// 【分区】单条履历里程碑行

/// 单条履历里程碑展示行，利用 `AnimatedOpacity` 与 `AnimatedContainer` 在焦点切换时平滑放大暖橙发光圆点并提亮整行文字。
class _TimelineMilestoneRow extends StatelessWidget {
  /// 创建单条履历里程碑展示行。
  const _TimelineMilestoneRow({
    // 当前行对应的单条履历数据，来自 `ResumeTimelineOverlay.experiences[i]`。
    required this.experience,
    // 当前行是否为 `orbitProgress` 命中的焦点经历（`i == activeIndex`）。
    required this.isActive,
    // 当前行是否为履历列表最后一条（为 `true` 时底部留白归零，避免底部竖线多出一截）。
    required this.isLast,
  });

  /// 当前行要展示的不可变履历数据（年份、组织、角色、图标代号与成果亮点列表）。
  final ExperienceDto experience;

  /// 是否处于当前滚轮焦点高亮状态。
  final bool isActive;

  /// 是否是列表最后一条经历，用于控制行尾底部间距。
  final bool isLast;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，渲染「左发光圆点 + 右经历文字」的隐式过渡行；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】AnimatedOpacity（Flutter 官方隐式透明度过渡组件）：在焦点全亮（`1.0`）与非焦点半透明（`0.50`）之间平滑过渡 260 毫秒。
    return AnimatedOpacity(
      duration: const Duration(milliseconds: 260),
      opacity: isActive ? 1.0 : 0.50,
      // 【Widget】Padding（Flutter 官方留白组件）：给除最后一条外的每条经历底部加上 26 像素行距，末行归零让纵线终点与末行对齐。
      child: Padding(
        padding: EdgeInsets.only(bottom: isLast ? 0 : 26),
        // 【Widget】Row（Flutter 官方水平线性布局）：左侧放固定 `14px` 宽的圆点槽，右侧放弹性文字柱，顶部对齐使圆点正对年份首行。
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: <Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：锁死 `14x22` 的圆点槽，确保圆点从 `6px` 放大到 `10px` 时中心始终对齐纵线而不左右偏移。
            SizedBox(
              width: 14,
              height: 22,
              // 【Widget】Center（Flutter 官方居中容器）：把发光圆点居中摆放在 `14x22` 槽位正中，同时放松尺寸约束让圆点按自身直径绘制。
              child: Center(
                // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：激活时在 260 毫秒内把圆点从 `6x6` 灰青小点放大成 `10x10` 暖橙圆点并叠加外光晕。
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
                  // 【Widget】Row（Flutter 官方水平线性布局）：并排展示年份区间文字与对应分类小图标。
                  Row(
                    children: <Widget>[
                      // 【Widget】Text（Flutter 官方文本组件）：以等宽字体展示履历年份区间，激活时切换为暖日落橙。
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
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制后端图标代号映射出的 Material 图标，激活时提亮为荧光青。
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
                  // 【Widget】Text（Flutter 官方文本组件）：用 17px 粗体暖米白色展示公司、学校或阶段主名称。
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
                  // 仅当该段经历包含成果亮点条目时渲染 8px 间距及逐条要点。
                  if (experience.highlights.isNotEmpty) ...<Widget>[
                    // 【Widget】SizedBox（Flutter 官方固定留白盒）：在头衔和成就要点之间隔出 8 像素间距。
                    const SizedBox(height: 8),
                    for (final bullet in experience.highlights)
                      // 【Widget】Padding（Flutter 官方留白组件）：给每条成就要点底部加上 4 像素行距。
                      Padding(
                        padding: const EdgeInsets.only(bottom: 4),
                        // 【Widget】Text（Flutter 官方文本组件）：以中点符号 `· ` 开头展示该段经历的具体成果说明。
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

  /// 使用 Dart 3 switch 表达式把后端存储的图标代号字符串转换为 Material 图标；遇到未知代号时回退为通用公文包图标，确保前后端扩展新类型时不报错。
  IconData _mapExperienceIcon(
    // 图标代号字符串，来自 `ExperienceDto.icon`（对应后端 `resume.t_experience.icon`，如 `'school'`、`'cloud'`、`'auto_awesome'`）。
    String icon,
  ) {
    return switch (icon) {
      'school' => Icons.school_outlined,
      'cloud' => Icons.cloud_outlined,
      'auto_awesome' => Icons.auto_awesome_outlined,
      _ => Icons.work_outline_rounded,
    };
  }
}
