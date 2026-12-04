// =============================================================================
// 【文件定位】磨砂玻璃拟态与桌面悬停微交互卡片（fl_pkg_widget/lib/src/components/glass_card.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 通用展示组件（components/）。
// - 【作用与原理】
//   本文件提供全站统一的 `GlassCard` 玻璃质感卡片：平时呈现半透明深青底色和极细青色边框；
//   桌面端鼠标悬停时，背景泛起深海青透光、边框切换为暖日落橙微光、整张卡片平滑放大 `1.012` 倍并投出淡青阴影；
//   单张需要透出底层光影的重点卡片还可以按需把 `enableBlur` 设为 `true` 来开启实时高斯模糊。
// - 【对比学习】
//   本文件演示「隐式动画（Implicit Animations）」：状态类里只维护一个布尔值 `_hovered`，
//   由 `AnimatedContainer` 和 `AnimatedScale` 自动负责起止补间和节拍管理，几乎没有样板代码；
//   同包的 `FadeSlideEntrance` 则演示「显式动画（Explicit Animations）」，由开发者直接掌控延迟和播放时间轴。
// - 【调用链路】
//   被 `SkillsSectionView`（技能与统计卡片）、`VisitorSectionView`（访客留言卡片）和 `ScopedProjectDetailView` 复用。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

// 【分区】磨砂玻璃交互卡片组件

/// 带有半透明深青玻璃底色、桌面端悬停暖橙微光缩放以及按需高斯模糊开关的通用卡片组件。
///
/// 【作用与原理】由于需要内部记录鼠标悬停状态 `_hovered` 来触发隐式过渡，因此采用 `StatefulWidget`。
class GlassCard extends StatefulWidget {
  const GlassCard({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(18),
    this.borderRadius,
    this.enableBlur = false,
    this.enableHoverEffect = true,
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
  /// 在浏览器 CanvasKit / Skwasm 渲染器下如果几十张列表卡片同时开启会造成明显掉帧。
  /// 因此列表卡片默认保持 `false`（仅用半透明深青底色），只有少数重点浮层或常驻顶栏才建议设为 `true`。
  /// 【规则级别】[架构取舍] 默认关闭实时背景模糊以保住 Web 端 60fps 流畅度。
  final bool enableBlur;

  /// 是否响应桌面端鼠标悬停放大与暖橙边框发光；移动端或纯静态块可以传 `false`。
  final bool enableHoverEffect;

  /// 可选点击回调；非空时会自动包裹 `GestureDetector` 并把桌面端鼠标指针切换为手型。
  final VoidCallback? onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建维护 `_hovered` 悬停状态的私有 State。
  @override
  State<GlassCard> createState() => _GlassCardState();
}

class _GlassCardState extends State<GlassCard> {
  bool _hovered = false;

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，按「装饰底框 -> 可选模糊裁剪 -> 缩放变换 -> 点击热区 -> 鼠标感知」逐层包裹。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final radius = widget.borderRadius ?? tokens.cardRadius;
    final active = widget.enableHoverEffect && _hovered;

    // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：当悬停态 `_hovered` 引起底色、暖橙边框或阴影变化时，
    // 在 220 毫秒内沿缓出曲线自动平滑过渡，把四周内边距与视觉样式一次性打包绘制。
    Widget cardBody = AnimatedContainer(
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      padding: widget.padding,
      decoration: BoxDecoration(
        color: active
            ? tokens.deepTeal.withValues(alpha: 0.56)
            : tokens.panelCardSurface,
        borderRadius: BorderRadius.circular(radius),
        border: Border.all(
          color: active
              ? tokens.accentOrange.withValues(alpha: 0.55)
              : tokens.panelCardBorder,
          width: active ? 1.2 : 1.0,
        ),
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

    if (widget.enableBlur) {
      // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：为开启实时毛玻璃模糊的卡片单独建立纹理缓存层，
      // 防止页面其他区域刷新动画时连累这张卡片反复重算昂贵的高斯模糊滤镜。
      cardBody = RepaintBoundary(
        // 【Widget】ClipRRect（Flutter 官方圆角矩形裁剪组件）：把背景模糊的采样范围严格限制在卡片自身的圆角边界内，
        // 避免 `BackdropFilter` 漏出边框把整张父画布一起糊掉。
        child: ClipRRect(
          borderRadius: BorderRadius.circular(radius),
          // 【Widget】BackdropFilter（Flutter 官方实时背景滤镜组件）：对卡片正后方已经画出的背景像素施加高斯模糊，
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

    // 【Widget】AnimatedScale（Flutter 官方隐式缩放过渡组件）：鼠标悬停时把整张卡片平滑放大到 `1.012` 倍，
    // 只改绘制阶段的变换矩阵而不改变布局尺寸，因此不会挤动周围卡片，也不会触发布局重排。
    cardBody = AnimatedScale(
      scale: active ? 1.012 : 1.0,
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      child: cardBody,
    );

    if (widget.onTap != null) {
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：只在传入 `onTap` 时挂载，并设为 `HitTestBehavior.opaque`
      // 让卡片内部空白区域也能响应点击；相比带水波纹的 `InkWell`，更符合这里的极简玻璃视觉风格。
      cardBody = GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        child: cardBody,
      );
    }

    // 【Widget】MouseRegion（Flutter 官方桌面鼠标感知组件）：监听指针移入移出以更新 `_hovered`，
    // 并在卡片可点击时把鼠标光标切换成手型，补足 `GestureDetector` 无法感知悬停和光标的短板。
    return MouseRegion(
      cursor: widget.onTap != null
          ? SystemMouseCursors.click
          : MouseCursor.defer,
      onEnter: widget.enableHoverEffect
          ? (_) => setState(() => _hovered = true)
          : null,
      onExit: widget.enableHoverEffect
          ? (_) => setState(() => _hovered = false)
          : null,
      child: cardBody,
    );
  }
}
