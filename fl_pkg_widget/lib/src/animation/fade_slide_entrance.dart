// =============================================================================
// 【文件定位】显式交错浮现入场动画包装组件（fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 动效组件（animation/）。
// - 【作用与原理】
//   本文件提供 `FadeSlideEntrance`，让任意子组件首次挂载到屏幕上后，先等待指定延迟时长 `delay`，
//   再同时平滑淡入（透明度 `0 -> 1`）并轻微上浮落位（纵轴相对位移 `8% -> 0`）。
//   它把 `FadeTransition` 和 `SlideTransition` 直接绑定到 `AnimationController` 驱动的 `Animation` 句柄上，
//   动画逐帧播放期间仅在底层渲染图层更新透明度与平移矩阵，全程不会重复调用 `widget.child` 的 `build()` 方法，稳定保持高帧率。
// - 【对比学习】
//   同包的 `GlassCard`（`fl_pkg_widget/lib/src/components/glass_card.dart`）演示的是「隐式动画」（只改布尔状态 `_hovered`，
//   由 `AnimatedContainer` 与 `AnimatedScale` 自动补间）；
//   本文件演示的是「显式动画」：为什么这里不用 `AnimatedOpacity` 或 `AnimatedSlide`？
//   因为隐式动画必须依赖新旧两次 `build` 之间某个目标属性值发生变化才会触发，而「首次挂载后先等待 `delay`、再自动播完一次入场动画」
//   需要组件主动掌控时间轴，因此必须使用 `AnimationController` + `CurvedAnimation` 显式驱动。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 消费方：
//     - `fl_pkg_widget/lib/src/views/skills_section_view.dart`（为技能列表逐项传入 `Duration(milliseconds: i * 55)` 实现交错入场）；
//     - `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`（为整张项目详情页附加 340ms 入场淡入上浮）；
//     - `fl_pkg_widget/test/fl_pkg_widget_test.dart`（验证延迟启动动画与 `dispose` 清理计时器无残留）。
// =============================================================================

// 引入 `dart:async` 异步基础库，仅用于创建并在组件销毁时取消入场前延迟计时器 `Timer`。
import 'dart:async';

// 引入 Material 3 组件库，提供 `StatefulWidget`、`SingleTickerProviderStateMixin`、`AnimationController`、`CurvedAnimation`、`Tween`、`FadeTransition` 与 `SlideTransition`。
import 'package:material_ui/material_ui.dart';

// 【分区】显式入场淡入上浮包装组件

/// 为任意子组件附加「首次挂载后等待 `delay`，再平滑淡入并轻微上浮」的显式入场动画。
///
/// 【作用与原理】由于本组件需要自行创建并释放 `AnimationController` 与延迟 `Timer`，
/// 因此必须继承 `StatefulWidget` 来管理完整生命周期。
class FadeSlideEntrance extends StatefulWidget {
  /// 创建显式入场淡入上浮包装组件。
  const FadeSlideEntrance({
    // 组件标识键，由调用方按需传入，用于跨帧准确识别同一动画节点。
    super.key,
    // 需要附加入场动画的业务子组件，动画播放期间仅平移和改透明度，不会重复构建。
    required this.child,
    // 首次挂载后启动动画前的等待延迟（默认 `Duration.zero` 立即播放；列表场景传入 `i * 55ms` 实现逐条交错入场）。
    this.delay = Duration.zero,
    // 单次入场动画的总播放时长（默认 420 毫秒；`ScopedProjectDetailView` 传入 340 毫秒让详情页更轻快）。
    this.duration = const Duration(milliseconds: 420),
    // 起始相对位移比例（`SlideTransition` 以组件自身宽高为 `1.0` 基准，`Offset(0, 0.08)` 表示先向下偏移自身高度的 8% 再上浮回原位）。
    this.beginOffset = const Offset(0, 0.08),
    // 动画缓动曲线（默认 `Curves.easeOutCubic`，初段迅速浮现、末段平稳停靠）。
    this.curve = Curves.easeOutCubic,
  });

  /// 需要附加入场动画的目标子组件，在动画播放期间不会重复构建。
  final Widget child;

  /// 入场前的等待延迟；列表第 `i` 项传入递增延迟即可实现逐个浮现的交错节奏。
  final Duration delay;

  /// 单次入场动画的持续时间（默认 420 毫秒）。
  final Duration duration;

  /// 起始相对位移比例（默认 `Offset(0, 0.08)`，即初始下偏 8% 自身高度）。
  final Offset beginOffset;

  /// 动画缓动曲线（默认 `Curves.easeOutCubic`）。
  final Curve curve;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建负责管理动画控制器和延迟计时器的状态对象；无等效替代注解。
  @override
  State<FadeSlideEntrance> createState() => _FadeSlideEntranceState();
}

// 【作用与原理】混入 Flutter 官方的 `SingleTickerProviderStateMixin`，为单个 `AnimationController` 提供屏幕垂直同步节拍（vsync / `Ticker`）。
// 当页面切到后台或被其他路由完全遮挡时，`Ticker` 会自动暂停回调，避免后台白耗 CPU 与电量。
// 【避坑提醒】若同一个 `State` 内需要创建两个或更多 `AnimationController`，必须改用 `TickerProviderStateMixin`，否则运行期会触发断言失败。
// 【规则级别】《框架强制》 在 `State` 中构造 `AnimationController(vsync: this)` 必须混入对应的 TickerProvider。
class _FadeSlideEntranceState extends State<FadeSlideEntrance>
    with SingleTickerProviderStateMixin {
  // 驱动本次入场动画的主时间轴控制器，进度从 `0.0` 单向推进到 `1.0`，在 `dispose()` 中必须释放。
  late final AnimationController _controller;
  // 经过缓动曲线映射后的透明度动画（`0.0 -> 1.0`），直接传给 `FadeTransition`。
  late final Animation<double> _opacity;
  // 经过缓动曲线与 `Tween` 映射后的相对位移动画（`widget.beginOffset -> Offset.zero`），直接传给 `SlideTransition`。
  late final Animation<Offset> _slide;
  // 当 `widget.delay > Duration.zero` 时持有的延迟定时器引用，以便在组件提前销毁时取消。
  Timer? _delayTimer;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.initState`，初始化动画控制器、缓动曲线并启动或预约入场播放；无等效替代注解。
  @override
  void initState() {
    super.initState();
    // 绑定当前 State 的 `vsync` 屏幕刷新节拍并设置动画总时长。
    _controller = AnimationController(vsync: this, duration: widget.duration);

    // 将控制器的线性进度 `0.0..1.0` 映射为非线性缓动进度，供透明度和位移动画共享，保证两者节奏完全同步。
    final curved = CurvedAnimation(parent: _controller, curve: widget.curve);
    // 透明度直接使用缓动后的 `0.0..1.0` 值。
    _opacity = curved;
    // 位移通过 `Tween<Offset>` 把 `0.0..1.0` 线性映射到「起始偏移 -> 原位 `Offset.zero`」。
    _slide = Tween<Offset>(
      begin: widget.beginOffset,
      end: Offset.zero,
    ).animate(curved);

    // 无延迟时立刻正向播完入场动画；存在延迟时通过 `Timer` 预约播放。
    if (widget.delay == Duration.zero) {
      _controller.forward();
    } else {
      // 【避坑提醒】延迟计时器回调触发前必须先检查 `mounted`，防止用户在等待期间离开页面后去调用已销毁的 `_controller.forward()` 抛出异常。
      // 【规则级别】《框架强制》 所有异步回调里访问 `State` 或动画控制器前都必须先判断 `mounted`。
      _delayTimer = Timer(widget.delay, () {
        if (mounted) {
          _controller.forward();
        }
      });
    }
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，按「取消计时器 -> 释放动画控制器 -> 调用父类 `dispose`」的顺序回收资源；无等效替代注解。
  @override
  void dispose() {
    // 【规则级别】《框架强制》 必须先取消尚未触发的 `Timer` 再释放 `AnimationController`，
    // 否则 `flutter test` 会报挂起计时器错误，线上也会引发内存泄漏或已释放控制器异常。
    _delayTimer?.cancel();
    _controller.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，将动画句柄直接挂载到底层过渡组件，避免逐帧重建业务子树；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架自动传入。
    BuildContext context,
  ) {
    // 【Widget】FadeTransition（Flutter 官方显式透明度过渡组件）：直接把 `_opacity` 动画传给底层合成器图层完成淡入，
    // 跳过每帧 `build()` 与布局重算，比在 `AnimatedBuilder` 里套普通 `Opacity` 性能更高。
    return FadeTransition(
      opacity: _opacity,
      // 【Widget】SlideTransition（Flutter 官方显式相对位移过渡组件）：只在绘制阶段修改平移矩阵让 `widget.child` 平滑上浮落位，
      // 不会改变布局占用空间，也不会导致父子重排或重复构建 `widget.child`。
      child: SlideTransition(position: _slide, child: widget.child),
    );
  }
}
