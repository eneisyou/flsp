// =============================================================================
// 【文件定位】显式交错浮现入场动画包装组件（fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 动效组件（animation/）。
// - 【作用与原理】
//   本文件提供 `FadeSlideEntrance`，让任意子组件在首次出现到屏幕上之后，等待指定的延迟时长 `delay`，
//   再同时平滑地淡入（透明度 `0 -> 1`）并轻微上浮落位（纵轴位移 `8% -> 0`）。
//   它把 `FadeTransition` 和 `SlideTransition` 直接接到 `AnimationController` 上，动画播放期间直接由
//   底层渲染图层更新透明度和绘制矩阵，全程不会重复调用 `widget.child` 的 `build()` 方法，能稳定保持 60/120fps。
// - 【对比学习】
//   同包的 `GlassCard` 展示的是「隐式动画」（只改布尔状态 `_hovered`，由 `AnimatedContainer` 自动补间）；
//   本文件展示的是「显式动画」：为什么这里不用 `AnimatedOpacity` 或 `AnimatedSlide`？
//   因为隐式动画必须等到外部传入的新旧属性值发生变化才会启动，而“首次挂载后先等待延迟、再自动播完一次入场动画”
//   属于组件自己控制时间轴的场景，需要用 `AnimationController` 与 `CurvedAnimation` 显式驱动。
// - 【调用链路】
//   被 `SkillsSectionView` 与 `VisitorSectionView` 用来给卡片列表添加波浪式交错入场节奏。
// =============================================================================

import 'dart:async';

import 'package:material_ui/material_ui.dart';

// 【分区】显式入场淡入上浮包装组件

/// 为任意子组件附加「首次出现后延迟 `delay` 再平滑淡入并轻微上浮」的入场动画。
///
/// 【作用与原理】因为本组件需要自己创建并释放 `AnimationController` 与延迟计时器 `Timer`，
/// 所以必须采用 `StatefulWidget` 来管理完整生命周期。
class FadeSlideEntrance extends StatefulWidget {
  const FadeSlideEntrance({
    super.key,
    required this.child,
    this.delay = Duration.zero,
    this.duration = const Duration(milliseconds: 420),
    this.beginOffset = const Offset(0, 0.08),
    this.curve = Curves.easeOutCubic,
  });

  /// 需要附加入场动画的目标子组件，在动画播放期间不会重复构建。
  final Widget child;

  /// 入场前的等待延迟；列表第 `i` 项传入 `Duration(milliseconds: i * 60)` 即可实现逐个浮现的波浪节奏。
  final Duration delay;

  /// 单次入场动画的持续时间（默认 420 毫秒）。
  final Duration duration;

  /// 起始相对位移比例（`SlideTransition` 以自身宽高为 `1.0` 基准，`Offset(0, 0.08)` 表示先往下偏 8% 自身高度）。
  final Offset beginOffset;

  /// 动画缓动曲线（默认 `Curves.easeOutCubic`，初段轻快、末尾平稳刹住）。
  final Curve curve;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建负责管理动画控制器和延迟计时器的状态对象。
  @override
  State<FadeSlideEntrance> createState() => _FadeSlideEntranceState();
}

// 【作用与原理】混入 Flutter 官方的 `SingleTickerProviderStateMixin`，为单个 `AnimationController` 提供屏幕刷新节拍（vsync / `Ticker`）。
// 当页面切到后台或被其他路由完全盖住时，`Ticker` 会自动暂停回调，避免后台白白消耗 CPU 和电量。
// 【避坑提醒】如果同一个 `State` 里需要同时创建两个或更多 `AnimationController`，必须改用 `TickerProviderStateMixin`。
// 【规则级别】[框架强制] 在 `State` 中构造 `AnimationController(vsync: this)` 必须混入对应的 TickerProvider。
class _FadeSlideEntranceState extends State<FadeSlideEntrance>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  late final Animation<double> _opacity;
  late final Animation<Offset> _slide;
  Timer? _delayTimer;

  // 【注解】@override（Dart 内置注解）：覆写 `State.initState`，初始化动画控制器、缓动曲线，并按需立即启动或预约延迟播放。
  @override
  void initState() {
    super.initState();
    _controller = AnimationController(vsync: this, duration: widget.duration);

    // 用 `CurvedAnimation` 把线性时间进度 `0.0..1.0` 转换成先快后稳的缓出进度，再同时供给透明度和位移两个动画。
    final curved = CurvedAnimation(parent: _controller, curve: widget.curve);
    _opacity = curved;
    _slide = Tween<Offset>(
      begin: widget.beginOffset,
      end: Offset.zero,
    ).animate(curved);

    if (widget.delay == Duration.zero) {
      _controller.forward();
    } else {
      // 【避坑提醒】延迟计时器回调真正执行前必须先检查 `mounted`，防止用户在等待期间离开页面导致操作已释放的控制器而抛出异常。
      // 【规则级别】[框架强制] 异步回调里操作 `State` 或控制器前必须先判断 `mounted`。
      _delayTimer = Timer(widget.delay, () {
        if (mounted) {
          _controller.forward();
        }
      });
    }
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，按「取消计时器 -> 释放动画控制器 -> 调用父类 `dispose`」的顺序回收资源。
  @override
  void dispose() {
    // 【规则级别】[框架强制] 必须先取消未触发的 `Timer` 再释放 `AnimationController`，避免页面退出后触发泄漏或断言报错。
    _delayTimer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，把动画句柄直接交给底层过渡组件。
  @override
  Widget build(BuildContext context) {
    // 【Widget】FadeTransition（Flutter 官方显式透明度过渡组件）：直接把 `_opacity` 动画传给底层合成器图层完成淡入，
    // 跳过 `build()` 和布局重算；相比在 `AnimatedBuilder` 里反复套普通 `Opacity`，性能开销更低。
    return FadeTransition(
      opacity: _opacity,
      // 【Widget】SlideTransition（Flutter 官方显式相对位移过渡组件）：只在绘制阶段修改平移矩阵，让 `widget.child` 从下方轻盈上浮到位，
      // 不改变组件原本的布局占用空间，也不会导致父子重新布局或重建 `widget.child`。
      child: SlideTransition(
        position: _slide,
        child: widget.child,
      ),
    );
  }
}
