// =============================================================================
// 【L1 文件定位】显式交错浮现入场动效组件（**显式动画教学标杆**）
// -----------------------------------------------------------------------------
// - 动画双范式体系对照（与同库 `GlassCard` 的隐式动画形成核心教材对比）：
//   * 为什么这里不用 `AnimatedOpacity` / `AnimatedSlide` 隐式动画，而手写 `AnimationController` 显式动画？
//     【原理】[取舍] 隐式动画依赖外部 `build` 传入的新旧属性值差（二次状态变化）才会触发过渡；
//     而“组件首次挂载后延迟 `delay` 毫秒，随即同步执行淡入（Opacity 0->1）+ 上浮（Slide Y 0.08->0）”，
//     属于自驱动时间轴编排，必须用 `AnimationController` + `CurvedAnimation` + `FadeTransition` / `SlideTransition` 显式掌控！
// - 渲染性能亮点：`FadeTransition` 与 `SlideTransition` 直接操作 RenderObject / GPU 合成层矩阵，
//   整段入场动画期间**零次触发 `widget.child` 的 `build()` 重建**，稳锁 60/120fps！
// - 上下游联动：被 `fl_app_client` 的杂志专栏标题与精选作品/技能卡片用于瀑布流交错浮现节奏。
// =============================================================================

import 'dart:async';

import 'package:material_ui/material_ui.dart';

/// 【Widget】`FadeSlideEntrance`（自定义显式入场淡入上浮包装器）
///
/// - 职责：将任意子组件包装为“首次挂载即延迟 `delay` 后平滑淡入并轻盈上浮落定”的入场动效节点。
/// - 选型：需要持有生命周期受控的 `AnimationController` 与 `Timer`，故采用 `StatefulWidget`。
class FadeSlideEntrance extends StatefulWidget {
  const FadeSlideEntrance({
    super.key,
    required this.child,
    this.delay = Duration.zero,
    this.duration = const Duration(milliseconds: 420),
    this.beginOffset = const Offset(0, 0.08),
    this.curve = Curves.easeOutCubic,
  });

  /// 被施加入场动效的目标子树（动画过程中不会反复重建）。
  final Widget child;

  /// 交错延迟时长（例如列表第 `i` 项传入 `Duration(milliseconds: i * 60)` 即可呈现波浪式逐个浮现）。
  final Duration delay;

  /// 单次入场动画持续时长（默认 420ms，兼顾沉稳电影节奏与响应速度）。
  final Duration duration;

  /// 初始相对偏移比例（`SlideTransition` 以自身宽高为 1.0 基准，`Offset(0, 0.08)` 即向下偏移自身高度的 8%）。
  final Offset beginOffset;

  /// 缓动曲线（默认 `Curves.easeOutCubic`，初速轻快、末段柔和刹车落定）。
  final Curve curve;

  // 【注解】@override（覆写 `StatefulWidget.createState`）：绑定持有 `AnimationController` 的私有状态对象。
  @override
  State<FadeSlideEntrance> createState() => _FadeSlideEntranceState();
}

// 【官方 Mixin 解析 · SingleTickerProviderStateMixin】
// 【作用】为单个 `AnimationController` 提供屏幕垂直同步信号（vsync / `Ticker`）。
// 【原理】当页面被路由遮挡或浏览器标签页切到后台时，`Ticker` 自动暂停派发帧回调，杜绝后台空转白耗 CPU/电量；
//         若同一个 `State` 内需要创建 2 个及以上 `AnimationController`，则必须改用 `TickerProviderStateMixin`。
// 【性质】[Flutter 显式动画强制规范]
class _FadeSlideEntranceState extends State<FadeSlideEntrance>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  late final Animation<double> _opacity;
  late final Animation<Offset> _slide;
  Timer? _delayTimer;

  // 【注解】@override：覆写 `State.initState`，初始化动画控制器、缓动曲线并启动或预约延迟入场。
  @override
  void initState() {
    super.initState();
    _controller = AnimationController(vsync: this, duration: widget.duration);

    // 【原理】`CurvedAnimation` 将线性进度 `0.0..1.0` 非线性映射为缓出曲线，赋予电影级“先快后稳”物理惯性
    final curved = CurvedAnimation(parent: _controller, curve: widget.curve);
    _opacity = curved;
    _slide = Tween<Offset>(
      begin: widget.beginOffset,
      end: Offset.zero,
    ).animate(curved);

    if (widget.delay == Duration.zero) {
      _controller.forward();
    } else {
      // 【生命周期健壮性红线】[强制] 异步 Timer 回调触发前必须校验 `mounted`，
      // 防止用户在 delay 等待期间切走页面导致操作已 `dispose` 的 Controller 抛出 `FlutterError`！
      _delayTimer = Timer(widget.delay, () {
        if (mounted) {
          _controller.forward();
        }
      });
    }
  }

  // 【注解】@override：覆写 `State.dispose`，严格按“取消定时 -> 释放控制器 -> `super.dispose()`”顺序清理资源。
  @override
  void dispose() {
    // 【性质】[Flutter 强制防内存泄漏] 必须先取消挂起的 Timer、再释放 Ticker 驱动的 Controller！
    _delayTimer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  // 【注解】@override：覆写 `State.build`，将只读动画句柄直连到底层过渡组件。
  @override
  Widget build(BuildContext context) {
    // 【Widget】FadeTransition（官方显式透明度过渡组件，继承自 `AnimatedWidget`）：
    //   【作用/原理】直接把 `Animation<double>` 驱动的透明度同步给底层 `RenderAnimatedOpacity` 合成器图层，
    //               跳过 Widget 重建与 Layout，实现零重建成本 60fps 淡入。
    //   【对比取舍】相比 `Opacity`（配合 `AnimatedBuilder` 每帧 rebuild）与 `AnimatedOpacity`（隐式），
    //               `FadeTransition` 在显式控制器场景下性能最优。[规范]
    return FadeTransition(
      opacity: _opacity,
      // 【Widget】child（受显式透明度图层包裹的子树）：直接承接位移变换层。
      // 【Widget】SlideTransition（官方显式相对位移过渡组件，继承自 `AnimatedWidget`）：
      //   【作用/原理】底层通过 `FractionalTranslation` 修改 GPU 绘制矩阵，完全不触发父子重新布局（Relayout）；
      //               `position` 为相对自身宽高的比例偏移，天然适配任意尺寸卡片。
      //   【对比取舍】相比修改 `Padding` / `Margin`（每帧触发昂贵 Layout），纯矩阵平移零布局抖动。[规范]
      child: SlideTransition(
        position: _slide,
        // 【Widget】child（业务目标组件）：直接复用外部传入的 `widget.child` 实例，动画全程零次 rebuild。
        child: widget.child,
      ),
    );
  }
}
