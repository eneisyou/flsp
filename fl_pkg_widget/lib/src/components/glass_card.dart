// =============================================================================
// 【L1 文件定位】黑·青·橙磨砂玻璃拟态 + 桌面悬停微交互卡片（**隐式动画教学标杆**）
// -----------------------------------------------------------------------------
// - 动画双范式对照（本项目核心架构设计）：
//   * 本文件演示 **方案 A：隐式动画（Implicit Animations）** —— `State` 仅维护布尔值 `_hovered`，
//     状态变化时由官方 `AnimatedContainer` 与 `AnimatedScale` 自动托管起止插值与 Ticker，零样板代码；
//   * 同库 `FadeSlideEntrance` 演示 **方案 B：显式动画（Explicit Animations）** —— 手控时间轴与交错延迟。
// - 视觉规范（内化自 `vision.md`）：
//   * 半透明深青玻璃底色 + 按需开启的 `BackdropFilter` 实时高斯模糊；
//   * 桌面端指针悬停时：底色泛起深海青透光、边框由淡青过渡为暖日落橙微光、卡片轻盈放大 `1.012x` 并投出柔和青影。
// - 上下游联动：被 `fl_app_client` 的技能聚合卡片、访客留言卡片、项目详情元信息块广泛复用。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

/// 【Widget】`GlassCard`（本包自定义磨砂玻璃拟态交互卡片）：封装全站统一的半透明深青玻璃底色、悬停暖橙发光微放大与按需高斯模糊效果。
///
/// - 职责：提供全站统一的深青半透明玻璃表面、桌面端悬停发光微浮起动效以及可选点击与实时毛玻璃模糊开关。
/// - 选型：因需维护内部鼠标悬停态 `_hovered`，采用 `StatefulWidget` 配合隐式动画组件实现。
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

  /// 卡片内部留白（默认四边 `18px`）。
  final EdgeInsetsGeometry padding;

  /// 可选自定义圆角半径；未传时读取 `context.flspTokens.cardRadius`（`16px`）。
  final double? borderRadius;

  /// 【Web 60fps 性能开关】是否在卡片背面启用实时 `BackdropFilter` 高斯模糊。
  /// 【原理 / Flutter Web 渲染铁律】[取舍] `BackdropFilter` 每帧都要对背后已绘制像素做 GPU 卷积采样；
  /// 全局常驻的单一悬浮顶栏可以开启，但列表内的几十张卡片默认设为 `false`（仅使用半透明深青玻璃底色），
  /// 避免在 CanvasKit / Skwasm 渲染器上触发过多离屏纹理拷贝导致掉帧！单张重点浮层再按需设为 `true`。
  final bool enableBlur;

  /// 是否响应桌面端鼠标悬停放大与暖橙边框发光（移动端或静态展示块可设为 `false`）。
  final bool enableHoverEffect;

  /// 可选点击回调；非空时自动叠加 `GestureDetector` 并将鼠标光标切换为手型 `SystemMouseCursors.click`。
  final VoidCallback? onTap;

  // 【注解】@override（覆写 `StatefulWidget.createState`）：创建承载 `_hovered` 悬停状态的私有 State。
  @override
  State<GlassCard> createState() => _GlassCardState();
}

class _GlassCardState extends State<GlassCard> {
  bool _hovered = false;

  // 【注解】@override：覆写 `State.build`，按“背景容器 -> 可选模糊裁剪层 -> 缩放层 -> 手势层 -> 鼠标感知层”逐层包裹。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final radius = widget.borderRadius ?? tokens.cardRadius;
    final active = widget.enableHoverEffect && _hovered;

    // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：内部自带补间动画控制器，只要悬停态 `_hovered` 引起背景色、
    // 暖橙描边或阴影发生变化，就会在 220 毫秒内沿缓出曲线平滑过渡，既比普通 `Container` 柔和，又省去了手写显式动画的样板代码。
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
      // 【Widget】child（外部传进卡片里的具体业务内容）：直接放进带有内边距和玻璃边框的卡片主体内部展示。
      child: widget.child,
    );

    if (widget.enableBlur) {
      // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：为开启实时毛玻璃模糊的卡片建立单独的 GPU 纹理缓存层，
      // 避免页面其他区域发生动画刷新时，连累这张卡片反复重算昂贵的高斯模糊滤镜。
      cardBody = RepaintBoundary(
        // 【Widget】child（放进独立缓存层里的毛玻璃结构）：先用圆角把模糊区域裁齐，再叠加高斯模糊滤镜和半透明卡片底面。
        // 【Widget】ClipRRect（Flutter 官方圆角矩形裁剪组件）：把背景模糊的采样范围严格限制在卡片自己的圆角边界内，
        // 因为 `BackdropFilter` 默认会模糊整张父画布，如果不紧贴外层包上 `ClipRRect`，模糊效果就会漏出去铺满整个屏幕。
        child: ClipRRect(
          borderRadius: BorderRadius.circular(radius),
          // 【Widget】child（已被圆角边界裁切好的模糊滤镜层）：确保高斯模糊只作用在卡片轮廓内部而绝不向外溢出。
          // 【Widget】BackdropFilter（Flutter 官方实时背景像素滤镜组件）：对卡片正后方已经画好的背景像素做实时高斯模糊，
          // 再把半透明玻璃底面叠在上面，只在调用方显式开启 `enableBlur` 时才挂载以兼顾长列表 60fps 流畅度。
          child: BackdropFilter(
            filter: ImageFilter.blur(
              sigmaX: tokens.glassBlurSigma,
              sigmaY: tokens.glassBlurSigma,
            ),
            // 【Widget】child（叠在模糊背景之上的半透明玻璃卡片主体）：让背后柔化后的光影自然透出，形成磨砂玻璃质感。
            child: cardBody,
          ),
        ),
      );
    }

    // 【Widget】AnimatedScale（Flutter 官方隐式缩放过渡组件）：鼠标悬停时把整张卡片平滑放大到 `1.012` 倍，
    // 因为它只修改最终绘制时的变换矩阵，不会改变卡片原本占用的布局尺寸，所以完全不会挤动旁边的卡片，也不会触发布局重排。
    cardBody = AnimatedScale(
      scale: active ? 1.012 : 1.0,
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      // 【Widget】child（接受微放大动画变换的完整卡片本体）：包含装饰底框以及按需开启的毛玻璃滤镜层。
      child: cardBody,
    );

    if (widget.onTap != null) {
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：只在外部传入 `onTap` 回调时才挂载点击识别，并设置 `HitTestBehavior.opaque`
      // 确保点到卡片内部空白留白处也能触发回调；相比带默认水波纹的 `InkWell`，它更符合这里的极简玻璃拟态视觉风格。
      cardBody = GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（包裹在点击热区里的完整玻璃卡片）：让整块卡片矩形范围内的任意位置都能响应点击并回调给外层。
        child: cardBody,
      );
    }

    // 【Widget】MouseRegion（Flutter 官方桌面端鼠标悬停与光标控制组件）：监听鼠标移入与移出以更新 `_hovered` 悬停状态，
    // 并在卡片可点击时把鼠标指针切成手型图标，补足 `GestureDetector` 无法感知悬停与切换系统光标的能力。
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
      // 【Widget】child（最外层悬停感知区包裹的完整玻璃卡片）：把前面组装好的样式、模糊、微放大和点击能力统统放进悬停热区里。
      child: cardBody,
    );
  }
}
