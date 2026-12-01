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

/// 【Widget】`GlassCard`（自定义磨砂玻璃拟态交互卡片）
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

    // 【Widget】AnimatedContainer（官方隐式装饰过渡容器）：
    //   【作用/原理】内部自带隐式 `AnimationController`，只要 `decoration`（背景色、边框色宽、投影）
    //               或 `padding` 发生变化，即在 220ms 内沿 `Curves.easeOutCubic` 自动补间插值，免写 Ticker 样板。
    //   【对比取舍】相比普通 `Container`（生硬瞬切）或手写显式动画（代码冗长），最适合悬停态样式过渡。[规范]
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
      // 【Widget】child（受卡片内边距与装饰边界约束的业务内容）：原样透传外部传入的 `widget.child`。
      child: widget.child,
    );

    if (widget.enableBlur) {
      // 【Widget】RepaintBoundary（官方独立光栅合成层边界）：
      //   【作用/原理】为昂贵的毛玻璃卡片建立独立的 GPU 纹理缓存层（Composited Layer），
      //               避免页面其他区域动画重绘时无辜连带本卡片反复重算高斯模糊！
      //   【对比取舍】配合 `BackdropFilter` 使用可显著降低帧耗时，但切忌滥用于极轻量纯文本节点。[规范]
      cardBody = RepaintBoundary(
        // 【Widget】child（隔离后的毛玻璃子树）：先圆角裁剪，再施加滤镜。
        // 【Widget】ClipRRect（官方圆角矩形裁剪组件）：
        //   【作用/原理】将子树的绘制与滤镜采样区域严格裁剪在 `BorderRadius.circular(radius)` 范围内。
        //   【高频避坑】[强制] `BackdropFilter` 默认会模糊它所在整个父级画布！必须紧贴外层包裹 `ClipRRect`，
        //               否则模糊效果会溢出卡片铺满全屏！
        child: ClipRRect(
          borderRadius: BorderRadius.circular(radius),
          // 【Widget】child（受圆角边界裁切的高斯模糊层）：防止背景模糊泄漏出圆角外。
          // 【Widget】BackdropFilter（官方实时背景像素滤镜组件）：
          //   【作用/原理】对屏幕中位于本组件“正后方”的已渲染像素施加 `ImageFilter.blur` 高斯卷积，
          //               再将半透明的 `cardBody` 叠加其上，形成真实苹果/电影级毛玻璃拟态质感。
          //   【对比取舍】仅在 `enableBlur == true` 时挂载，兼顾视觉美学与长列表 60fps 性能。[取舍]
          child: BackdropFilter(
            filter: ImageFilter.blur(
              sigmaX: tokens.glassBlurSigma,
              sigmaY: tokens.glassBlurSigma,
            ),
            // 【Widget】child（叠加在模糊背板上的半透明玻璃卡片主体）：透出柔和模糊底光。
            child: cardBody,
          ),
        ),
      );
    }

    // 【Widget】AnimatedScale（官方隐式缩放过渡组件）：
    //   【作用/原理】在悬停时将卡片平滑缩放至 `1.012` 倍；因仅作用于合成阶段 Transform 矩阵，
    //               不会改变自身布局占位尺寸，故完全不挤压相邻卡片，也不触发昂贵的子树 Relayout！
    //   【对比取舍】相比修改 `width`/`height`（触发布局抖动），`AnimatedScale` 零布局重排。[规范]
    cardBody = AnimatedScale(
      scale: active ? 1.012 : 1.0,
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
      // 【Widget】child（执行 GPU 矩阵缩放的完整卡片体）：含装饰框与可选模糊层。
      child: cardBody,
    );

    if (widget.onTap != null) {
      // 【Widget】GestureDetector（官方高级手势识别组件）：
      //   【作用/原理】仅当 `onTap != null` 时才挂载点击手势竞技场（Gesture Arena），避免无交互卡片多余参与命中测试；
      //               设置 `HitTestBehavior.opaque` 确保卡片内部空白边距区域也能稳定响应点击！
      //   【对比取舍】相比 `InkWell`（强依赖祖先 `Material` 并带默认水波纹），`GestureDetector` 更贴合极简玻璃拟态风。[取舍]
      cardBody = GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（可点击卡片主体）：整块卡片矩形区域均可命中。
        child: cardBody,
      );
    }

    // 【Widget】MouseRegion（官方桌面端/Web 指针悬停与光标控制组件）：
    //   【作用/原理】监听鼠标移入（`onEnter`）/移出（`onExit`）事件驱动 `_hovered` 状态切换，
    //               并在可点击时自动将系统鼠标指针切换为手型（`SystemMouseCursors.click`）。
    //   【对比取舍】`GestureDetector` 无法感知鼠标 Hover 与修改系统光标，Web/桌面端交互必须配合 `MouseRegion`。[强制]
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
      // 【Widget】child（最内层已组合动效与点击的玻璃卡片）：整体处于悬停热区内。
      child: cardBody,
    );
  }
}
