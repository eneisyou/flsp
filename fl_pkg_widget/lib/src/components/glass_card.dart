// =============================================================================
// 【文件定位】磨砂玻璃拟态与桌面悬停微交互卡片（fl_pkg_widget/lib/src/components/glass_card.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 通用展示组件（components/）。
// - 【作用与原理】
//   本文件提供全站统一的 `GlassCard` 交互卡片：常态呈现半透明深青底色和极细淡青边框；
//   桌面端鼠标悬停时，底色切换为 56% 深海青透光、边框切换为暖日落橙微光、整张卡片平滑放大 `1.012` 倍并投出淡青阴影；
//   少数需要实时透出底层光影的重点卡片，还可以按需将 `enableBlur` 设为 `true` 来开启 `BackdropFilter` 高斯模糊。
// - 【对比学习】
//   本文件演示「隐式动画（Implicit Animations）」：状态类内只维护一个布尔字段 `_hovered`，
//   由 `AnimatedContainer` 和 `AnimatedScale` 自动管理补间、节拍与销毁，样板代码极少；
//   同包的 `FadeSlideEntrance`（`fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart`）则演示「显式动画」，
//   由开发者用 `AnimationController` 主动控制入场延迟与时间轴。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 消费方：
//     - `fl_pkg_widget/lib/src/views/skills_section_view.dart`（底部的对称架构拓扑对照卡片）；
//     - `fl_pkg_widget/lib/src/views/visitor_section_view.dart`（访客留言墙每条公开留言卡片）；
//     - `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`（工程设计与关键决策长文卡片）；
//     - `fl_pkg_widget/test/fl_pkg_widget_test.dart`（验证组合渲染与点击回调）。
// =============================================================================

// 引入 `dart:ui` 图形基础库，仅在 `enableBlur == true` 时用于构造 `ImageFilter.blur` 高斯模糊滤镜。
import 'dart:ui';

// 引入 Material 3 组件库，提供 `StatefulWidget`、`AnimatedContainer`、`RepaintBoundary`、`ClipRRect`、`BackdropFilter`、`AnimatedScale`、`GestureDetector` 与 `MouseRegion`。
import 'package:material_ui/material_ui.dart';

// 引入同包电影配色主题扩展，通过 `context.flspTokens` 读取卡片默认圆角、底色、边框色与模糊标准差。
import '../theme/flsp_theme.dart';

// 【分区】磨砂玻璃交互卡片组件

/// 带有半透明深青玻璃底色、桌面端悬停暖橙微光缩放以及按需高斯模糊开关的通用交互卡片。
///
/// 【作用与原理】需要内部记录桌面鼠标悬停状态 `_hovered` 来驱动隐式补间动画，因此继承 `StatefulWidget`；
/// 如果只需要无悬停动效的静态玻璃底板（例如表单底框或聊天气泡），应改用同包 `editorial_column.dart` 中的 `FlspGlassSurface`。
class GlassCard extends StatefulWidget {
  /// 创建磨砂玻璃交互卡片。
  const GlassCard({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 卡片内部展示的业务内容子树（例如留言内容、工程决策长文或模块对照栅格）。
    required this.child,
    // 卡片内部四周留白（默认四边各 `18px`，列表密集卡片如 `VisitorSectionView` 会传 `EdgeInsets.all(14)`）。
    this.padding = const EdgeInsets.all(18),
    // 可选自定义圆角半径（像素）；未传入（`null`）时读取 `context.flspTokens.cardRadius`（`16px`）。
    this.borderRadius,
    // 是否在卡片背后开启实时 `BackdropFilter` 高斯模糊（默认 `false`，避免长列表多卡同时开启造成 Web 掉帧）。
    this.enableBlur = false,
    // 是否启用桌面端鼠标悬停放大与暖橙发光边框效果（默认 `true`；纯静态展示块可显式关闭）。
    this.enableHoverEffect = true,
    // 可选点击回调；非空时自动包裹 `GestureDetector` 并在桌面端悬停时把光标切换为手型。
    this.onTap,
  });

  /// 卡片内部展示的业务内容子树。
  final Widget child;

  /// 卡片四周内边距（默认 `18px`）。
  final EdgeInsetsGeometry padding;

  /// 可选自定义圆角半径，未传入时读取 `context.flspTokens.cardRadius`（`16px`）。
  final double? borderRadius;

  /// 是否在卡片背后开启实时 `BackdropFilter` 高斯模糊。
  ///
  /// 【避坑提醒】`BackdropFilter` 每一帧都要对卡片正后方已经绘制好的像素做 GPU 卷积采样，
  /// 在浏览器 CanvasKit / Skwasm 渲染器下若几十张列表卡片同时开启会造成明显掉帧。
  /// 因此列表卡片默认保持 `false`（仅用半透明深青底色），只有少数重点浮层或常驻顶栏才建议设为 `true`。
  /// 【规则级别】《架构取舍》 默认关闭实时背景模糊以保住 Web 端 60fps 流畅度。
  final bool enableBlur;

  /// 是否响应桌面端鼠标悬停放大与暖橙边框发光；移动端或纯静态块可以传 `false`。
  final bool enableHoverEffect;

  /// 可选点击回调；非空时会自动包裹 `GestureDetector` 并把桌面端鼠标指针切换为手型。
  final VoidCallback? onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建维护 `_hovered` 悬停状态的私有 State；无等效替代注解。
  @override
  State<GlassCard> createState() => _GlassCardState();
}

/// `GlassCard` 的私有状态类，仅保存桌面鼠标是否悬停在卡片上的布尔标志 `_hovered`。
class _GlassCardState extends State<GlassCard> {
  // 当前鼠标指针是否正悬停在卡片边界内；由 `MouseRegion` 的 `onEnter` / `onExit` 回调更新。
  bool _hovered = false;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，按「装饰底框 -> 可选模糊裁剪 -> 缩放变换 -> 点击热区 -> 鼠标感知」逐层组装卡片；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于通过 `context.flspTokens` 读取全局主题配色。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 优先使用调用方指定的圆角半径，否则回退到全局默认 `16px`。
    final radius = widget.borderRadius ?? tokens.cardRadius;
    // 只有同时开启了悬停开关且鼠标正停在卡片上时，才激活悬停高亮与缩放样式。
    final active = widget.enableHoverEffect && _hovered;

    // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：当 `active` 变化引起底色、边框色、边框粗细或阴影改变时，
    // 在 220 毫秒内沿缓出曲线自动平滑补间，免去手写 `AnimationController`。
    Widget cardBody = AnimatedContainer(
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      padding: widget.padding,
      decoration: BoxDecoration(
        // 悬停时提亮为 56% 深海青，常态保持半透明暗青底色。
        color: active
            ? tokens.deepTeal.withValues(alpha: 0.56)
            : tokens.panelCardSurface,
        borderRadius: BorderRadius.circular(radius),
        // 悬停时边框点亮为暖日落橙并微微加粗至 1.2px，常态保持 1.0px 极细淡青边框。
        border: Border.all(
          color: active
              ? tokens.accentOrange.withValues(alpha: 0.55)
              : tokens.panelCardBorder,
          width: active ? 1.2 : 1.0,
        ),
        // 悬停时投出淡荧光青柔和外光晕，常态不画阴影以减少 Web 端离屏渲染消耗。
        boxShadow: active
            ? <BoxShadow>[
                BoxShadow(
                  color: tokens.accentCyan.withValues(alpha: 0.14),
                  blurRadius: 22,
                  offset: const Offset(0, 8),
                ),
              ]
            : null,
      ),
      child: widget.child,
    );

    // 仅在调用方显式打开 `enableBlur` 时叠加实时毛玻璃滤镜链，默认列表场景直接跳过以节省 GPU 采样。
    if (widget.enableBlur) {
      // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：为开启实时毛玻璃模糊的卡片单独建立离屏图层缓存，
      // 防止页面其他区域的帧动画连累本卡片反复重算昂贵的高斯模糊滤镜。
      cardBody = RepaintBoundary(
        // 【Widget】ClipRRect（Flutter 官方圆角矩形裁剪组件）：将背景模糊的采样范围严格裁剪在卡片自身的圆角边界内，
        // 防止 `BackdropFilter` 溢出边框把整张父画布一起模糊。
        child: ClipRRect(
          borderRadius: BorderRadius.circular(radius),
          // 【Widget】BackdropFilter（Flutter 官方实时背景滤镜组件）：对卡片正后方已经绘制完成的像素施加高斯模糊，
          // 再把半透明卡片底面叠在上方形成磨砂玻璃质感。
          child: BackdropFilter(
            filter: ImageFilter.blur(
              sigmaX: tokens.glassBlurSigma,
              sigmaY: tokens.glassBlurSigma,
            ),
            child: cardBody,
          ),
        ),
      );
    }

    // 【Widget】AnimatedScale（Flutter 官方隐式缩放过渡组件）：悬停时将卡片平滑放大到 `1.012` 倍，
    // 仅在绘制阶段修改缩放矩阵而不改变布局占位尺寸，因此不会挤动相邻卡片或触发布局重算。
    cardBody = AnimatedScale(
      scale: active ? 1.012 : 1.0,
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      child: cardBody,
    );

    // 只有调用方传入了点击回调时才挂载手势层，避免无点击需求的纯展示卡片多占一层手势竞争节点。
    if (widget.onTap != null) {
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：设为 `HitTestBehavior.opaque` 让卡片内部空白处也响应点击；
      // 相比带 Material 水波纹的 `InkWell`，不会破坏这里的极简暗色磨砂卡片视觉。
      cardBody = GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        child: cardBody,
      );
    }

    // 【Widget】MouseRegion（Flutter 官方桌面鼠标感知组件）：监听指针移入移出以切换 `_hovered`，
    // 并在卡片可点击时将鼠标光标切换成手型，补足 `GestureDetector` 无法感知悬停和光标的短板。
    return MouseRegion(
      cursor: widget.onTap != null
          ? SystemMouseCursors.click
          : MouseCursor.defer,
      onEnter: widget.enableHoverEffect
          ? (
              // 鼠标进入事件对象，本处只需知道已移入，无需读取指针坐标。
              _,
            ) => setState(() => _hovered = true)
          : null,
      onExit: widget.enableHoverEffect
          ? (
              // 鼠标移出事件对象，本处只需重置悬停状态。
              _,
            ) => setState(() => _hovered = false)
          : null,
      child: cardBody,
    );
  }
}
