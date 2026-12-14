// =============================================================================
// 【文件定位】3D 叙事舞台抽象接口、全屏滚轮容器与内置双渲染引擎（fl_pkg_widget/lib/src/stage/avatar_stage.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 3D 舞台层（stage/）。
// - 【作用与原理】
//   本文件通过「不可变状态快照 `AvatarStageState` + 纯渲染接口 `AvatarStageRenderer`」把页面布局逻辑与
//   底层图形绘制引擎彻底隔离。宿主页面只需要每帧传入引擎无关的状态快照，就可以在不改动页面代码与滚轮逻辑的前提下，
//   随时在多套图形引擎之间切换：
//   1. `InteractiveStylizedAvatarStage`（当前内置默认方案）：7 层 Canvas 2.5D 视差舞台，包含黑·青·橙
//      渐变底板、双散景氛围光、鼠标眼神追踪、Stage 2 多机位环绕特写、Stage 3 拉远停靠到左侧 28%
//      （移动端顶部 30%）、AI 发言脉冲光环以及确定性胶片细颗粒；
//   2. `FrameSequenceAvatarStage`（已内置）：按进度下标直接绘制预加载到内存的 Blender `.webp` 序列帧
//      （离线资产由 `py_model_blend/src/py_model_blend/avatar/pipeline.py` 渲染产出），彻底避开 `<video>` 倒放掉帧问题；
//   3. 未来可扩展的实时 3D 引擎（例如 `flutter_scene` 加载 `.glb` 模型），只需实现 `AvatarStageRenderer` 接口即可替换。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 宿主页面：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart` 在主 `Stack` 外层包裹本文件的 `ScrollytellingViewport`
//     监听滚轮与鼠标归一化坐标，并在主 `Stack` 第 1 层组装 `AvatarStageState` 调用 `renderer.buildStage(context, stageState)`；
//   * 进度来源：`fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart` 提供 `orbitProgress`、`dockProgress`、`activeCameraPreset`；
//   * 主题来源：`fl_pkg_widget/lib/src/theme/flsp_theme.dart` 提供黑·青·橙配色令牌 `FlspThemeTokens`；
//   * 说话态来源：`PortfolioShellView.isTwinThinking`（来自三套客户端应用 AI 数字分身状态层）。
// =============================================================================

// 引入数学库 `dart:math`，用于计算呼吸正弦波、椭圆参数方程与视口短边基准半径。
import 'dart:math' as math;
// 引入底层图形库 `dart:ui`，用于创建径向/线性着色器 `ui.Gradient`、插值函数 `ui.lerpDouble` 以及内存位图 `ui.Image`。
import 'dart:ui' as ui;

// 引入手势与原始指针事件定义，本文件用其中的 `PointerScrollEvent` 判断并提取桌面鼠标滚轮增量。
import 'package:flutter/gestures.dart';
// 引入 Material 3 组件库，提供 `CustomPaint`、`CustomPainter`、`Listener`、`MouseRegion`、`RepaintBoundary`、`AnimatedBuilder` 与 `@immutable`。
import 'package:material_ui/material_ui.dart';

// 引入同包黑·青·橙配色主题扩展，供画布读取舞台底板渐变、荧光青与暖日落橙强调色。
import '../theme/flsp_theme.dart';

// 【分区】引擎无关的 3D 舞台状态快照与渲染接口

/// 引擎无关的不可变 3D 舞台单帧状态快照，用来把业务/交互状态与具体图形绘制实现隔离开。
///
/// 【作用与原理】之所以单独抽成不可变值对象并覆写 `==` 与 `hashCode`，是为了让 `_StylizedAvatarStagePainter.shouldRepaint`
/// 直接用 `oldDelegate.state != state` 精准判断舞台画面是否真正有变化，避免外层无关组件刷新时重复重绘整张高复杂度 Canvas。
// 【注解】@immutable（由 `material_ui` 转发自 `package:meta`）：
// - 实际效果：让 Dart 静态分析器启用 `must_be_immutable` 检查，强制本类所有字段均为 `final` 只读；
// - 等效写法：Dart 中没有与 `@immutable` 语义完全一致的替代注解；手写 `const` 构造器配合 `final class` 能在编译期锁死字段只读，
//   `@immutable` 则把“不可变值对象”这一契约显式告知静态分析器与阅读者；
// - 选用理由：确保传给 `CustomPainter` 的单帧快照在绘制期间绝对不会被中途修改。
// 【规则级别】《工程规范》 传给 `CustomPainter` 的状态快照应当完全不可变并实现值相等比较。
@immutable
// 使用 Dart 3 `final class` 修饰符禁止外部继承本快照类，避免子类新增字段后破坏 `==` 的对称性。
final class AvatarStageState {
  /// 创建一个不可变的单帧舞台状态快照，支持编译期 `const` 构造（由 `PortfolioShellView.build` 逐帧构造传入渲染器）。
  const AvatarStageState({
    // Stage 2 环绕特写归一化进度（`0.0..1.0`），来自 `NarrativeScrollController.orbitProgress`。
    required this.orbitProgress,
    // Stage 3 拉远停靠归一化进度（`0.0..1.0`），来自 `NarrativeScrollController.dockProgress`。
    required this.dockProgress,
    // 当前激活的 3D 机位预设名（默认 `'intro_front'`），来自 `NarrativeScrollController.activeCameraPreset(...)`。
    this.cameraPreset = 'intro_front',
    // 归一化鼠标指针偏移向量（默认 `Offset.zero`），来自 `ScrollytellingViewport.onPointerNormalized`，`dx` 与 `dy` 均在 `[-1.0, 1.0]`。
    this.pointerOffset = Offset.zero,
    // AI 数字分身是否正在思考或回答（默认 `false`），来自 `PortfolioShellView.isTwinThinking`，用于唤醒说话口型与光环脉冲。
    this.isSpeaking = false,
  });

  /// Stage 2 环绕特写归一化进度：`0.0` 为正脸开场，`1.0` 为完成全部侧颜环绕。
  final double orbitProgress;

  /// Stage 3 拉远停靠归一化进度：`0.0` 为全屏居中舞台，`1.0` 为拉远回中景并停靠至左 28%（移动端顶 30%）。
  final double dockProgress;

  /// 当前激活的 3D 机位预设名称（如 `'intro_front'`、`'closeup_left'`、`'closeup_right'`、`'docked_left'`），供真 3D 相机切换视角使用。
  final String cameraPreset;

  /// 归一化屏幕指针偏移向量（`dx`、`dy` 均在 `[-1.0, 1.0]` 之间，屏幕中心为原点），驱动人物眼神与头部微动。
  final Offset pointerOffset;

  /// 当 `04 AI 数字分身` 正在思考或生成回答时为 `true`，唤醒人物嘴部律动与青橙声波光环。
  final bool isSpeaking;

  /// 返回一份只替换部分字段的新快照，保持单向不可变数据更新方式。
  AvatarStageState copyWith({
    // 可选替换的环绕进度；为 `null` 时保留当前 `orbitProgress`。
    double? orbitProgress,
    // 可选替换的停靠进度；为 `null` 时保留当前 `dockProgress`。
    double? dockProgress,
    // 可选替换的机位预设名；为 `null` 时保留当前 `cameraPreset`。
    String? cameraPreset,
    // 可选替换的归一化鼠标指针偏移；为 `null` 时保留当前 `pointerOffset`。
    Offset? pointerOffset,
    // 可选替换的 AI 发言状态标志；为 `null` 时保留当前 `isSpeaking`。
    bool? isSpeaking,
  }) {
    return AvatarStageState(
      orbitProgress: orbitProgress ?? this.orbitProgress,
      dockProgress: dockProgress ?? this.dockProgress,
      cameraPreset: cameraPreset ?? this.cameraPreset,
      pointerOffset: pointerOffset ?? this.pointerOffset,
      isSpeaking: isSpeaking ?? this.isSpeaking,
    );
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.==`，按五个字段的实际值判断是否相等，协助 `CustomPainter.shouldRepaint` 跳过无变化帧；无等效替代注解。
  @override
  bool operator ==(
    // 待与当前快照比较的另一个对象，由 Dart 运行时或 `shouldRepaint` 中的 `!=` 运算符传入。
    Object other,
  ) =>
      identical(this, other) ||
      other is AvatarStageState &&
          runtimeType == other.runtimeType &&
          orbitProgress == other.orbitProgress &&
          dockProgress == other.dockProgress &&
          cameraPreset == other.cameraPreset &&
          pointerOffset == other.pointerOffset &&
          isSpeaking == other.isSpeaking;

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写 `Object.hashCode`，用 `Object.hash` 计算 5 个字段的一致哈希值；无等效替代注解。
  @override
  int get hashCode => Object.hash(
    orbitProgress,
    dockProgress,
    cameraPreset,
    pointerOffset,
    isSpeaking,
  );
}

/// 3D 舞台渲染引擎策略接口，用于隔离舞台外观渲染与外层页面布局。
///
/// 【对比学习】Dart 3 的 `abstract interface class` 等价于 Java 的 `interface`：
/// 外部渲染引擎只能使用 `implements AvatarStageRenderer` 实现方法，不允许用 `extends` 继承，防止混入隐藏的基类状态。
/// 以后接入真 3D 渲染器时，只需新增实现类并覆写 `buildStage`，通过 `PortfolioShellView.stageRenderer` 参数注入即可无缝切换。
abstract interface class AvatarStageRenderer {
  /// 把当前帧只读状态快照 `state` 渲染为对应的舞台 Widget 子树。
  Widget buildStage(
    // Flutter 当前构建上下文，供具体渲染器读取 `context.flspTokens` 等主题信息。
    BuildContext context,
    // 当前帧的引擎无关状态快照，由 `PortfolioShellView.build` 组装传入。
    AvatarStageState state,
  );
}

// 【分区】全屏滚轮捕获与归一化指针追踪容器

/// 全屏滚轮事件捕获与归一化指针坐标追踪容器（由 `PortfolioShellView` 包裹整个主 `Stack`）。
///
/// 【作用与原理】为什么桌面端捕获鼠标滚轮必须用底层的 `Listener` 而不是 `GestureDetector`？
/// 因为 `GestureDetector` 只处理点击、拖拽和缩放等手势，不暴露浏览器/桌面端派发的鼠标滚轮信号；
/// 只有 `Listener.onPointerSignal` 能收到 `PointerScrollEvent` 并读取纵向滚轮像素增量 `scrollDelta.dy`。
/// 内层再叠加 `MouseRegion(opaque: false)`，在不拦截子按钮悬停与点击的前提下，把鼠标位置换算到 `[-1.0, 1.0]` 区间以驱动人物眼神跟随。
/// 【规则级别】《框架强制》 在 Flutter Web / 桌面端监听鼠标滚轮增量必须使用 `Listener.onPointerSignal`。
class ScrollytellingViewport extends StatelessWidget {
  /// 创建全屏滚轮与归一化指针追踪容器。
  const ScrollytellingViewport({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 原始滚轮或触控板纵向增量回调（正值向下正放、负值向上倒放），由 `PortfolioShellView` 接到 `_scrollController.handleScrollDelta`。
    required this.onScrollDelta,
    // 被全屏事件容器包裹的完整页面子树（即 `PortfolioShellView` 的 5 层 `Stack`）。
    required this.child,
    // 可选的归一化鼠标指针坐标回调（范围 `[-1.0, 1.0]`），由 `PortfolioShellView` 接收并更新 `_pointerOffset`。
    this.onPointerNormalized,
    // 外层 3D 主轴滚动锁（默认 `false`），来自 `PortfolioShellView` 的 `_scrollController.lockScroll`；为 `true` 时放行滚轮给内部列表。
    this.lockScroll = false,
  });

  /// 原始滚轮或触控板纵向增量回调（正值向下正放，负值向上倒放）。
  final ValueChanged<double> onScrollDelta;

  /// 归一化视口坐标回调（范围 `[-1.0, 1.0]`），用于驱动 3D 人物眼神追踪。
  final ValueChanged<Offset>? onPointerNormalized;

  /// 外层滚动锁：当用户正在滚动项目详情页、留言墙或 AI 聊天区时设为 `true`，主动忽略滚轮以免争抢内层列表滚动。
  final bool lockScroll;

  /// 被全屏事件容器包裹的完整页面子树。
  final Widget child;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，组装 `Listener` 滚轮监听与 `MouseRegion` 视线追踪两层容器；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于通过 `MediaQuery.sizeOf(context)` 获取视口宽高以做鼠标坐标归一化。
    BuildContext context,
  ) {
    // 【Widget】Listener（Flutter 官方底层原始指针监听器）：直接捕获浏览器派发的鼠标滚轮 `PointerScrollEvent`，
    // 同时把命中策略设为 `HitTestBehavior.translucent`，确保监听滚轮时不会挡住内层按钮和输入框的正常点击。
    return Listener(
      behavior: HitTestBehavior.translucent,
      onPointerSignal:
          (
            // Flutter 分发的原始指针信号事件（包含滚轮 `PointerScrollEvent` 等），由引擎在指针动作发生时传入。
            signal,
          ) {
            // 当外层滚轮被锁定时直接返回，让事件留给内层 `ListView` 或 `SingleChildScrollView`。
            if (lockScroll) return;
            // 仅处理鼠标滚轮 / 触控板双指滚动信号，取出纵向像素增量 `scrollDelta.dy` 交给控制器。
            if (signal is PointerScrollEvent) {
              onScrollDelta(signal.scrollDelta.dy);
            }
          },
      // 【Widget】MouseRegion（Flutter 官方桌面鼠标感知组件）：把 `opaque` 设为 `false` 让悬停事件继续穿透给子按钮自己的 `MouseRegion`，
      // 同时在鼠标滑动时把屏幕坐标归一化到 `[-1.0, 1.0]` 区间回调给 `onPointerNormalized`，驱动 3D 人物视线追踪。
      child: MouseRegion(
        opaque: false,
        onHover: onPointerNormalized == null
            ? null
            : (
                // 桌面端鼠标悬停移动事件，从中读取相对于全局视口左上角的逻辑坐标 `event.position`。
                event,
              ) {
                // 【Widget】MediaQuery.sizeOf（Flutter 官方细粒度视口尺寸读取）：仅订阅窗口宽高变化用于坐标归一化，不订阅键盘高度等无关字段。
                final size = MediaQuery.sizeOf(context);
                // 防止极端首帧布局尚未完成时宽或高为 0 导致除以零产生 `NaN`。
                if (size.width <= 0 || size.height <= 0) return;
                // 把 `[0, width]` 与 `[0, height]` 线性换算到 `[-1.0, +1.0]`，使屏幕正中心精确对应 `(0, 0)`。
                final nx = ((event.position.dx / size.width) * 2.0 - 1.0).clamp(
                  -1.0,
                  1.0,
                );
                final ny = ((event.position.dy / size.height) * 2.0 - 1.0)
                    .clamp(-1.0, 1.0);
                onPointerNormalized!(Offset(nx, ny));
              },
        child: child,
      ),
    );
  }
}

// 【分区】内置渲染方案 A：7 层 Canvas 电影感 2.5D 视差舞台

/// 开箱即用的 7 层 Canvas 矢量 2.5D 视差人物舞台引擎，支持黑·青·橙渐变背景、双散景氛围光、
/// 实时鼠标瞳孔追踪、Stage 2 多机位环绕特写、Stage 3 拉远停靠、AI 发言脉冲光环与确定性胶片细颗粒。
class InteractiveStylizedAvatarStage implements AvatarStageRenderer {
  /// 创建默认 7 层 Canvas 2.5D 人物舞台渲染器（由 `PortfolioShellView.build` 在未注入外部 `stageRenderer` 时默认构造）。
  const InteractiveStylizedAvatarStage({
    // 是否启用移动端顶部紧凑停靠模式（默认 `false`；`PortfolioShellView` 在 `< 768px` 窄屏时传入 `true`，把人物停靠在顶部居中 30% 区域）。
    this.compactMobileDock = false,
  });

  /// 为 `true`（移动端 `<768px` 的 Stage 4）时，把人物停靠到顶部居中 30% 视窗，而不是桌面端左侧 28%。
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置常量注解）：实现策略接口 `AvatarStageRenderer.buildStage`，委托内部有状态画布宿主驱动持续呼吸动画；无等效替代注解。
  @override
  Widget buildStage(
    // Flutter 当前构建上下文，由 `PortfolioShellView.build` 传入。
    BuildContext context,
    // 当前帧只读舞台状态快照，由 `PortfolioShellView.build` 传入。
    AvatarStageState state,
  ) {
    // 【Widget】_InteractiveStylizedAvatarCanvas（本文件私有舞台画布宿主）：持有 8 秒循环的环境呼吸动画控制器。
    return _InteractiveStylizedAvatarCanvas(
      state: state,
      compactMobileDock: compactMobileDock,
    );
  }
}

/// 3D 舞台的环境呼吸动画宿主组件：即使访客停止滚动，也通过 8 秒循环的 `_ambientController` 维持光影微动、人物轻浮与卫星公转。
class _InteractiveStylizedAvatarCanvas extends StatefulWidget {
  /// 创建带环境呼吸循环的舞台画布宿主。
  const _InteractiveStylizedAvatarCanvas({
    // 当前帧只读舞台状态快照，来自 `InteractiveStylizedAvatarStage.buildStage`。
    required this.state,
    // 是否处于移动端顶部 30% 紧凑停靠模式，来自 `InteractiveStylizedAvatarStage.compactMobileDock`。
    required this.compactMobileDock,
  });

  /// 当前帧只读舞台状态快照。
  final AvatarStageState state;

  /// 是否处于移动端顶部紧凑停靠模式。
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建持有环境呼吸 `AnimationController` 的私有 State；无等效替代注解。
  @override
  State<_InteractiveStylizedAvatarCanvas> createState() =>
      _InteractiveStylizedAvatarCanvasState();
}

// 混入 `SingleTickerProviderStateMixin` 为 8 秒循环的 `_ambientController` 提供屏幕刷新节拍；
// 浏览器标签页切到后台时自动暂停回调以节省电量。
class _InteractiveStylizedAvatarCanvasState
    extends State<_InteractiveStylizedAvatarCanvas>
    with SingleTickerProviderStateMixin {
  // 8 秒周期无限循环动画控制器，输出 `0.0 -> 1.0` 连续相位驱动呼吸浮动、卫星轨道旋转与 AI 发言声波脉冲。
  late final AnimationController _ambientController;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.initState`，创建并启动 8 秒无限循环环境动画；无等效替代注解。
  @override
  void initState() {
    super.initState();
    _ambientController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 8),
    )..repeat();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，及时释放环境动画控制器避免页面卸载后 Ticker 泄漏；无等效替代注解。
  @override
  void dispose() {
    _ambientController.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，用独立绘制边界隔离 7 层 `CustomPaint` 的高频重绘；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取黑·青·橙配色令牌。
    BuildContext context,
  ) {
    // 读取全站配色令牌，传给底层画布绘制器使用。
    final tokens = context.flspTokens;
    // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把每秒 60~120 帧持续重绘的 3D 舞台隔离到独立渲染图层中，
    // 防止背景动画刷新连累上方的悬浮导航栏、履历时间线和右侧杂志面板一起重绘。
    return RepaintBoundary(
      // 【Widget】AnimatedBuilder（Flutter 官方动画局部重建器）：监听 8 秒循环的 `_ambientController` 相位变化，
      // 每帧仅重建内部轻量的 `CustomPaint`，不打扰外层业务页面树。
      child: AnimatedBuilder(
        animation: _ambientController,
        builder:
            (
              // 动画局部重建上下文，由 `AnimatedBuilder` 传入。
              context,
              // 缓存的静态子组件引用（本处未使用，以 `_` 忽略）。
              _,
            ) {
              // 【Widget】CustomPaint（Flutter 官方底层画布直绘组件）：把绘制任务交给 `_StylizedAvatarStagePainter`，
              // 直接用路径与着色器画出 7 层光影与 2.5D 视差人物，比堆叠大量 Widget 性能更高。
              return CustomPaint(
                painter: _StylizedAvatarStagePainter(
                  tokens: tokens,
                  state: widget.state,
                  ambientPhase: _ambientController.value,
                  compactMobileDock: widget.compactMobileDock,
                ),
                // 【Widget】SizedBox.expand（Flutter 官方撑满父容器尺寸盒）：强制撑满父级最大宽高，防止无子组件时 `CustomPaint` 尺寸退化为 0。
                child: const SizedBox.expand(),
              );
            },
      ),
    );
  }
}

/// 7 层黑·青·橙 2.5D 视差舞台绘制器，按从远到近的画家算法依次绘制：
/// - 第 1 层：黑曜石 -> 深海青 -> 暖日落橙五色渐变底板；
/// - 第 2 层：双动态径向散景光斑（左中荧光青光 + 右下暖橙背光）；
/// - 第 3 层：四阶段摄影机位置、景别缩放与多关键帧偏航/俯仰角计算；
/// - 第 4 层：人物背后的双层倾斜全息轨道环与公转暖橙卫星光点；
/// - 第 5 层：2.5D 球面视差人物半身像（光晕、夹克、颈部、双耳、冷暖双面光头部、发型、追焦双眼、眼镜、鼻梁与口型）；
/// - 第 6 层：Stage 2 右侧暗青渐晕护眼遮罩，保证无卡片暖白文字清晰易读；
/// - 第 7 层：基于线性同余伪随机数的确定性胶片细颗粒纹理。
class _StylizedAvatarStagePainter extends CustomPainter {
  /// 创建 7 层 2.5D 舞台绘制器实例。
  const _StylizedAvatarStagePainter({
    // 全站黑·青·橙配色令牌，来自 `_InteractiveStylizedAvatarCanvasState.build` 读取的 `context.flspTokens`。
    required this.tokens,
    // 当前帧只读舞台状态快照，来自 `widget.state`。
    required this.state,
    // 8 秒周期环境动画归一化相位（`0.0..1.0`），来自 `_ambientController.value`。
    required this.ambientPhase,
    // 是否处于移动端顶部 30% 停靠模式，来自 `widget.compactMobileDock`。
    required this.compactMobileDock,
  });

  /// 全站配色令牌，提供背景渐变与冷暖双色。
  final FlspThemeTokens tokens;

  /// 当前帧只读舞台状态快照。
  final AvatarStageState state;

  /// 8 秒周期环境动画归一化相位（`0.0..1.0`）。
  final double ambientPhase;

  /// 是否处于移动端顶部 30% 停靠模式。
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置常量注解）：覆写 `CustomPainter.paint`，由远及近依次执行 7 层 Canvas 绘制指令；无等效替代注解。
  @override
  void paint(
    // Flutter 底层 2D 矢量画布对象，由渲染管线在每一帧传入。
    Canvas canvas,
    // 当前画布可用宽高（等于全屏视口逻辑尺寸），由 `CustomPaint` 结合子组件 `SizedBox.expand()` 传入。
    Size size,
  ) {
    // 构造覆盖整个画布的矩形区域，供背景渐变与遮罩着色器使用。
    final rect = Offset.zero & size;
    // 将 Stage 2 环绕进度安全钳位在 `[0.0, 1.0]`。
    final orbit = state.orbitProgress.clamp(0.0, 1.0);
    // 对 Stage 3 停靠进度应用 `easeInOutCubic` 缓动曲线，让镜头拉远和平移的起止段过渡更平滑。
    final dock = Curves.easeInOutCubic.transform(
      state.dockProgress.clamp(0.0, 1.0),
    );
    // 每 8 秒一周期的柔和正弦呼吸波（值域 `[-1.0, +1.0]`），用于驱动人物轻微上下浮动与光斑微移。
    final breathe = math.sin(ambientPhase * math.pi * 2.0);
    // AI 发言时以 8 倍频（即每秒 1 周期）输出 `0.10..1.0` 声波脉冲，静默时固定为 `0.0`。
    final speakingPulse = state.isSpeaking
        ? (0.55 + 0.45 * math.sin(ambientPhase * math.pi * 16.0))
        : 0.0;

    // =========================================================================
    // 第 1 层：黑曜石 -> 深海松石青 -> 暖日落橙五色渐变底板
    // =========================================================================
    final bgPaint = Paint()..shader = tokens.stageGradient.createShader(rect);
    canvas.drawRect(rect, bgPaint);

    // =========================================================================
    // 第 2 层：双动态径向散景氛围光（光心随 `dock` 左移紧跟人物，并在 AI 发言时增强亮度）
    // =========================================================================
    // 左中冷荧光青光心：随停靠左移 10% 并叠加微小呼吸漂移。
    final cyanLightCenter = Offset(
      size.width * (0.28 - dock * 0.10 + breathe * 0.015),
      size.height * (0.34 + orbit * 0.08),
    );
    final cyanBokeh = Paint()
      ..shader = ui.Gradient.radial(
        cyanLightCenter,
        size.longestSide * 0.52,
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.24 + speakingPulse * 0.12),
          tokens.deepTeal.withValues(alpha: 0.08),
          Colors.transparent,
        ],
        const <double>[0.0, 0.55, 1.0],
      );
    canvas.drawRect(rect, cyanBokeh);

    // 右下暖日落橙光心：随停靠大幅左移 42% 跟随人物进入左侧 28% 视窗，保持双色轮廓对比。
    final orangeLightCenter = Offset(
      size.width * (0.78 - dock * 0.42),
      size.height * (0.64 - orbit * 0.14 + breathe * 0.015),
    );
    final orangeBokeh = Paint()
      ..shader = ui.Gradient.radial(
        orangeLightCenter,
        size.longestSide * 0.48,
        <Color>[
          tokens.accentOrange.withValues(alpha: 0.30 + speakingPulse * 0.10),
          tokens.sunsetOrange.withValues(alpha: 0.10),
          Colors.transparent,
        ],
        const <double>[0.0, 0.52, 1.0],
      );
    canvas.drawRect(rect, orangeBokeh);

    // =========================================================================
    // 第 3 层：四阶段摄影机中心位置、景别缩放与偏航/俯仰角计算
    // =========================================================================
    // 水平中心轨迹：
    // - 桌面端：Stage 1 居中（50%）-> Stage 2 让出右侧时间线移向偏左（33%）-> Stage 3/4 停靠左侧 28% 视窗中心（14.5%）；
    // - 移动端：始终保持水平居中（50%）。
    final anchorX = compactMobileDock
        ? ui.lerpDouble(size.width * 0.50, size.width * 0.50, dock)!
        : ui.lerpDouble(
            ui.lerpDouble(size.width * 0.50, size.width * 0.33, orbit)!,
            size.width * 0.145,
            dock,
          )!;
    // 垂直中心轨迹：
    // - 桌面端：小幅微调后停在竖向 52% 位置避开顶部悬浮导航栏；
    // - 移动端：Stage 3/4 上移到顶部 30% 视窗中心（18%），为下方 70% 内容面板留出空间。
    final anchorY = compactMobileDock
        ? ui.lerpDouble(
            ui.lerpDouble(size.height * 0.48, size.height * 0.44, orbit)!,
            size.height * 0.18,
            dock,
          )!
        : ui.lerpDouble(
            ui.lerpDouble(size.height * 0.47, size.height * 0.45, orbit)!,
            size.height * 0.52,
            dock,
          )!;

    // 基准头部半径取视口短边的 20%，保证横屏、竖屏和超宽屏下人物占比都合理。
    final baseRadius = math.min(size.width, size.height) * 0.20;
    // 景别缩放：Stage 1 中景（1.0）-> Stage 2 推进至特写峰值（约 1.44）-> Stage 3/4 拉远为停靠中景（桌面 0.84 / 移动 0.52）。
    final closeupScale = 1.0 + math.sin(orbit * math.pi * 0.85) * 0.44;
    final scale = ui.lerpDouble(
      closeupScale,
      compactMobileDock ? 0.52 : 0.84,
      dock,
    )!;

    // 多关键帧水平偏航角（负值朝左、正值朝右）：Stage 2 降低鼠标权重以保持环绕镜头轨迹稳定；
    // Stage 4 停靠在左侧时默认朝右偏 `+0.26`，让人物面向右侧内容面板。
    final orbitYaw = _evaluateOrbitYaw(orbit);
    final pointerInfluence = 1.0 - orbit * 0.45;
    final yaw = ui.lerpDouble(
      orbitYaw + state.pointerOffset.dx * 0.28 * pointerInfluence,
      0.26 + state.pointerOffset.dx * 0.14,
      dock,
    )!;
    // 垂直俯仰角（正值低头、负值抬头）：融合环绕轻点头、鼠标垂直追踪以及 AI 发言时的轻微点头律动。
    final pitch = ui.lerpDouble(
      math.sin(orbit * math.pi * 1.5) * 0.12 +
          state.pointerOffset.dy * 0.18 * pointerInfluence,
      state.pointerOffset.dy * 0.10 + (state.isSpeaking ? breathe * 0.04 : 0.0),
      dock,
    )!;

    // 最终头像中心叠加 `±4px` 慢速呼吸浮动，并算出当前帧实际头部半径。
    final center = Offset(anchorX, anchorY + breathe * 4.0);
    final headRadius = baseRadius * scale;

    // =========================================================================
    // 第 4 层：人物背后双层倾斜全息轨道环（强化空间纵深与旋转参照物）
    // =========================================================================
    _drawOrbitalRings(
      canvas: canvas,
      center: center,
      radius: headRadius,
      yaw: yaw,
      orbit: orbit,
      speakingPulse: speakingPulse,
    );

    // =========================================================================
    // 第 5 层：2.5D 视差人物半身像（肩颈、冷暖双面光头部、发型、追焦双眼、眼镜与口型）
    // =========================================================================
    _drawStylizedCharacterBust(
      canvas: canvas,
      center: center,
      r: headRadius,
      yaw: yaw,
      pitch: pitch,
      speakingPulse: speakingPulse,
      breathe: breathe,
    );

    // =========================================================================
    // 第 6 层：Stage 2 右侧暗青渐晕遮罩（压暗右侧高光背景，保证无卡片暖白文字清晰可读）
    // =========================================================================
    // 仅在进入 Stage 2 且尚未进入 Stage 3 停靠时启用右侧暗青衬底遮罩。
    final scrimStrength = (orbit * (1.0 - dock)).clamp(0.0, 1.0);
    if (scrimStrength > 0.01) {
      final scrimPaint = Paint()
        ..shader = ui.Gradient.linear(
          Offset(size.width * 0.30, 0),
          Offset(size.width, 0),
          <Color>[
            Colors.transparent,
            const Color(0xFF0A181E).withValues(alpha: 0.56 * scrimStrength),
          ],
        );
      canvas.drawRect(rect, scrimPaint);
    }

    // =========================================================================
    // 第 7 层：轻量确定性胶片细颗粒纹理
    // =========================================================================
    _drawFineFilmGrain(canvas, size);
  }

  /// 分段正弦缓动多关键帧偏航角解算函数（驱动 Stage 2 三段式环绕机位）：
  /// - `0.00 -> 0.35`：正脸（`0.00`）平滑转至左侧颜特写（`-0.56`），对应机位 `closeup_left`；
  /// - `0.35 -> 0.72`：左侧颜（`-0.56`）扫过正脸转至右侧颜特写（`+0.54`），对应机位 `closeup_right`；
  /// - `0.72 -> 1.00`：右侧颜（`+0.54`）收敛回微侧正视（`+0.18`），平滑衔接 Stage 3 停靠朝向。
  double _evaluateOrbitYaw(
    // 经过钳位的 Stage 2 归一化环绕进度（`0.0..1.0`），由 `paint()` 传入。
    double orbit,
  ) {
    if (orbit <= 0.0) return 0.0;
    if (orbit < 0.35) {
      final t = Curves.easeInOutSine.transform(orbit / 0.35);
      return ui.lerpDouble(0.0, -0.56, t)!;
    }
    if (orbit < 0.72) {
      final t = Curves.easeInOutSine.transform((orbit - 0.35) / 0.37);
      return ui.lerpDouble(-0.56, 0.54, t)!;
    }
    final t = Curves.easeInOutSine.transform((orbit - 0.72) / 0.28);
    return ui.lerpDouble(0.54, 0.18, t)!;
  }

  /// 绘制第 4 层人物背后的双层倾斜全息轨道环与公转发光卫星节点。
  /// 使用 `canvas.save()` / `canvas.restore()` 隔离局部坐标系平移与旋转矩阵，防止影响后续绘制层。
  void _drawOrbitalRings({
    // 底层 2D 画布，来自 `paint()`。
    required Canvas canvas,
    // 当前帧人物头部中心坐标（已包含呼吸浮动），来自 `paint()`。
    required Offset center,
    // 当前帧头部半径（已乘以景别缩放），来自 `paint()`。
    required double radius,
    // 当前帧水平偏航角，用于驱动轨道环随转头联动倾斜。
    required double yaw,
    // 当前帧 Stage 2 环绕进度，用于驱动内环额外偏转与卫星公转角速度叠加。
    required double orbit,
    // AI 发言声波脉冲强度（`0.0..1.0`），用于在回答时加粗轨道线并放大卫星光晕。
    required double speakingPulse,
  }) {
    // 保存当前画布变换矩阵，以便绘制结束后干净还原。
    canvas.save();
    // 将局部原点移至人物头部稍上方，使双椭圆轨道环居中环绕人物后方。
    canvas.translate(center.dx, center.dy - radius * 0.05);
    // 外环倾角同时联动人物偏航角 `yaw` 与慢速环境自转，形成三维空间参照感。
    canvas.rotate(-0.22 + yaw * 0.35 + ambientPhase * 0.12);

    // 外层主椭圆环：荧光青到暖日落橙双色描边，AI 发言时线宽与透明度同步增强。
    final outerRect = Rect.fromCenter(
      center: Offset.zero,
      width: radius * 3.15,
      height: radius * 1.12,
    );
    final outerPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 1.2 + speakingPulse * 1.2
      ..shader = ui.Gradient.linear(
        outerRect.centerLeft,
        outerRect.centerRight,
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.42 + speakingPulse * 0.32),
          tokens.accentOrange.withValues(alpha: 0.46 + speakingPulse * 0.28),
        ],
      );
    canvas.drawOval(outerRect, outerPaint);

    // 内层交叉辅椭圆环：叠加旋转 `0.62 + orbit * 0.45` 弧度，与外环形成立体交错角度。
    canvas.rotate(0.62 + orbit * 0.45);
    final innerRect = Rect.fromCenter(
      center: Offset.zero,
      width: radius * 2.55,
      height: radius * 0.86,
    );
    final innerPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 0.9
      ..color = tokens.accentCyan.withValues(
        alpha: 0.24 + speakingPulse * 0.25,
      );
    canvas.drawOval(innerRect, innerPaint);

    // 沿内环椭圆参数方程 `(a·cos θ, b·sin θ)` 匀速公转的暖橙卫星光点（实心内核 + 外层柔和光晕）。
    final angle = ambientPhase * math.pi * 2.0 + orbit * math.pi;
    final nodePos = Offset(
      math.cos(angle) * innerRect.width * 0.5,
      math.sin(angle) * innerRect.height * 0.5,
    );
    canvas.drawCircle(
      nodePos,
      3.5 + speakingPulse * 2.5,
      Paint()..color = tokens.accentOrange,
    );
    canvas.drawCircle(
      nodePos,
      10 + speakingPulse * 6,
      Paint()..color = tokens.accentOrange.withValues(alpha: 0.22),
    );

    // 还原变换矩阵，避免旋转影响第 5 层人物半身像绘制。
    canvas.restore();
  }

  /// 绘制第 5 层 2.5D 球面视差人物半身像（按深度顺序从后方光晕依次画到前景五官）。
  ///
  /// 【作用与原理】把人脸近似为半径 `r` 的球面，让不同前后深度的五官乘上不同的水平位移系数 `featureShiftX = yaw * r * 0.42`：
  /// 靠后的颈部与双耳系数较小（`0.12~0.15`，背侧耳朵还会透视收窄）；正面的双眼为 `1.0`；突出的鼻尖为 `1.08~1.24`。
  /// 这样在纯 2D Canvas 上也能呈现自然的转头立体透视效果。
  void _drawStylizedCharacterBust({
    // 底层 2D 画布，来自 `paint()`。
    required Canvas canvas,
    // 当前帧人物头部中心坐标，来自 `paint()`。
    required Offset center,
    // 当前帧头部基准半径，来自 `paint()` 的 `headRadius`。
    required double r,
    // 当前帧水平偏航角（负左正右），决定五官水平视差位移与双耳/双眼透视压扁。
    required double yaw,
    // 当前帧垂直俯仰角（正低负抬），决定五官垂直视差位移。
    required double pitch,
    // AI 发言声波脉冲（`0.0..1.0`），控制背景光晕扩张与嘴部开合幅度。
    required double speakingPulse,
    // 8 秒周期呼吸正弦波（`-1.0..+1.0`），用于微调静默微笑弧度。
    required double breathe,
  }) {
    // 计算正面五官基准水平与垂直视差位移像素。
    final featureShiftX = yaw * r * 0.42;
    final featureShiftY = pitch * r * 0.28;

    // 5.1 头部背后柔和环境/发言脉冲光晕，把人物轮廓与深色背景明确分离。
    final haloPaint = Paint()
      ..shader = ui.Gradient.radial(
        center.translate(0, -r * 0.08),
        r * (1.85 + speakingPulse * 0.35),
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.16 + speakingPulse * 0.18),
          tokens.accentOrange.withValues(alpha: 0.12 + speakingPulse * 0.12),
          Colors.transparent,
        ],
        const <double>[0.0, 0.58, 1.0],
      );
    canvas.drawCircle(center.translate(0, -r * 0.08), r * 2.1, haloPaint);

    // 5.2 双肩与立领夹克轮廓：用对称二次贝塞尔曲线画出自然肩线。
    final shoulderPath = Path()
      ..moveTo(center.dx - r * 1.42, center.dy + r * 1.85)
      ..quadraticBezierTo(
        center.dx - r * 1.18,
        center.dy + r * 0.92,
        center.dx - r * 0.34,
        center.dy + r * 0.78,
      )
      ..lineTo(center.dx + r * 0.34, center.dy + r * 0.78)
      ..quadraticBezierTo(
        center.dx + r * 1.18,
        center.dy + r * 0.92,
        center.dx + r * 1.42,
        center.dy + r * 1.85,
      )
      ..close();

    // 夹克主体从左深青过渡到右暗暖棕，呼应全站左冷右暖布光方向。
    final jacketPaint = Paint()
      ..shader = ui.Gradient.linear(
        Offset(center.dx - r * 1.3, center.dy + r * 0.8),
        Offset(center.dx + r * 1.3, center.dy + r * 1.8),
        const <Color>[Color(0xFF0E2A33), Color(0xFF143C47), Color(0xFF28211C)],
        const <double>[0.0, 0.56, 1.0],
      );
    canvas.drawPath(shoulderPath, jacketPaint);

    // 夹克外缘左青右橙双色轮廓光描边（Rim Light）。
    final collarRim = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.0
      ..shader = ui.Gradient.linear(
        Offset(center.dx - r, center.dy + r),
        Offset(center.dx + r, center.dy + r),
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.75),
          tokens.accentOrange.withValues(alpha: 0.82),
        ],
      );
    canvas.drawPath(shoulderPath, collarRim);

    // 5.3 颈部圆角柱体与左冷右暖环境光照渐变（水平位移权重 `0.15`，位于面部后方）。
    final neckRect = RRect.fromRectAndRadius(
      Rect.fromCenter(
        center: Offset(center.dx + featureShiftX * 0.15, center.dy + r * 0.64),
        width: r * 0.44,
        height: r * 0.48,
      ),
      Radius.circular(r * 0.18),
    );
    canvas.drawRRect(
      neckRect,
      Paint()
        ..shader = ui.Gradient.linear(
          neckRect.outerRect.centerLeft,
          neckRect.outerRect.centerRight,
          const <Color>[
            Color(0xFF5D7A84),
            Color(0xFFBE9682),
            Color(0xFFDE9B6F),
          ],
          const <double>[0.0, 0.50, 1.0],
        ),
    );

    // 5.4 双耳：背向镜头的耳朵随 `1 ± yaw` 透视压窄收进头部后方，模拟真实侧颜遮挡。
    final leftEarVisible = (1.0 + yaw).clamp(0.15, 1.0);
    final rightEarVisible = (1.0 - yaw).clamp(0.15, 1.0);
    canvas.drawOval(
      Rect.fromCenter(
        center: Offset(
          center.dx - r * 0.78 + featureShiftX * 0.12,
          center.dy + r * 0.04 + featureShiftY * 0.3,
        ),
        width: r * 0.22 * leftEarVisible,
        height: r * 0.34,
      ),
      Paint()..color = const Color(0xFF6B8992),
    );
    canvas.drawOval(
      Rect.fromCenter(
        center: Offset(
          center.dx + r * 0.78 + featureShiftX * 0.12,
          center.dy + r * 0.04 + featureShiftY * 0.3,
        ),
        width: r * 0.22 * rightEarVisible,
        height: r * 0.34,
      ),
      Paint()..color = const Color(0xFFE09D6C),
    );

    // 5.5 圆角头部轮廓：上方圆润、下方下颌略收，配合右上方暖橙主光 -> 左下方深青阴影的四段径向光照。
    final headCenter = Offset(center.dx, center.dy - r * 0.04);
    final headRect = Rect.fromCenter(
      center: headCenter,
      width: r * 1.56,
      height: r * 1.74,
    );
    final headRRect = RRect.fromRectAndCorners(
      headRect,
      topLeft: Radius.circular(r * 0.76),
      topRight: Radius.circular(r * 0.76),
      bottomLeft: Radius.circular(r * 0.66),
      bottomRight: Radius.circular(r * 0.66),
    );

    final skinPaint = Paint()
      ..shader = ui.Gradient.radial(
        headCenter.translate(r * 0.22 + featureShiftX * 0.3, -r * 0.18),
        r * 1.25,
        const <Color>[
          // 暖日落主光受光高光区。
          Color(0xFFF6D4B8),
          // 自然肤色中间过渡调。
          Color(0xFFDAA98C),
          // 深海青冷调背光阴影面。
          Color(0xFF476974),
          // 边缘环境光遮蔽暗部。
          Color(0xFF16323C),
        ],
        const <double>[0.0, 0.44, 0.80, 1.0],
      );
    canvas.drawRRect(headRRect, skinPaint);

    // 头部外沿左荧光青 / 中透明 / 右暖日落橙双边逆光轮廓线，强化立体边沿分离度。
    final rimPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.6
      ..shader = ui.Gradient.linear(
        headRect.centerLeft,
        headRect.centerRight,
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.88),
          Colors.transparent,
          tokens.accentOrange.withValues(alpha: 0.92),
        ],
        const <double>[0.0, 0.50, 1.0],
      );
    canvas.drawRRect(headRRect, rimPaint);

    // 5.6 层次发型与前额刘海：前额刘海控制点采用更高水平视差系数 `0.35~0.45`，突出前额立体层次。
    final hairPath = Path()
      ..moveTo(headRect.left - r * 0.04, headCenter.dy - r * 0.08)
      ..quadraticBezierTo(
        headRect.left - r * 0.06,
        headRect.top - r * 0.22,
        headCenter.dx + featureShiftX * 0.25,
        headRect.top - r * 0.18,
      )
      ..quadraticBezierTo(
        headRect.right + r * 0.08,
        headRect.top - r * 0.16,
        headRect.right + r * 0.04,
        headCenter.dy - r * 0.06,
      )
      ..quadraticBezierTo(
        headCenter.dx + r * 0.34 + featureShiftX * 0.35,
        headRect.top + r * 0.22,
        headCenter.dx - r * 0.14 + featureShiftX * 0.45,
        headRect.top + r * 0.32,
      )
      ..quadraticBezierTo(
        headRect.left + r * 0.18,
        headRect.top + r * 0.26,
        headRect.left - r * 0.04,
        headCenter.dy - r * 0.08,
      )
      ..close();

    // 头发主体渐变：左深青黑向右侧暖棕高光过渡。
    final hairPaint = Paint()
      ..shader = ui.Gradient.linear(
        Offset(headRect.left, headRect.top),
        Offset(headRect.right, headCenter.dy),
        const <Color>[Color(0xFF0E232B), Color(0xFF1A3A44), Color(0xFF4A3122)],
        const <double>[0.0, 0.62, 1.0],
      );
    canvas.drawPath(hairPath, hairPaint);

    // 发顶青到橙线性渐变高光弧（Specular Strand），表现顶部主光反射。
    final hairHighlight = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2.0
      ..strokeCap = StrokeCap.round
      ..shader = ui.Gradient.linear(
        Offset(headRect.left + r * 0.2, headRect.top),
        Offset(headRect.right - r * 0.1, headRect.top + r * 0.25),
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.65),
          tokens.accentOrange.withValues(alpha: 0.75),
        ],
      );
    canvas.drawArc(
      Rect.fromCenter(
        center: Offset(
          headCenter.dx + featureShiftX * 0.18,
          headRect.top + r * 0.16,
        ),
        width: r * 1.15,
        height: r * 0.48,
      ),
      math.pi * 1.12,
      math.pi * 0.72,
      false,
      hairHighlight,
    );

    // 5.7 双眼与实时鼠标瞳孔追踪：侧脸时两眼间距随 `1 - |yaw| * 0.22` 透视收窄，远侧眼水平压扁。
    final eyeY = headCenter.dy + r * 0.02 + featureShiftY;
    final eyeSpacing = r * 0.34 * (1.0 - yaw.abs() * 0.22);
    final leftEyeCenter = Offset(
      headCenter.dx - eyeSpacing + featureShiftX,
      eyeY,
    );
    final rightEyeCenter = Offset(
      headCenter.dx + eyeSpacing + featureShiftX,
      eyeY,
    );

    // 计算瞳孔相对眼眶中心的偏移量：融合实时鼠标坐标与转头偏航角。
    final pupilOffset = Offset(
      state.pointerOffset.dx * r * 0.055 + yaw * r * 0.03,
      state.pointerOffset.dy * r * 0.045,
    );

    // 分别绘制左眼和右眼；远离镜头的眼睛沿 X 轴透视收窄，贴近球面投影规律。
    _drawEye(
      canvas: canvas,
      center: leftEyeCenter,
      radius: r * 0.135,
      pupilOffset: pupilOffset,
      perspectiveScaleX: (1.0 - yaw * 0.28).clamp(0.45, 1.1),
    );
    _drawEye(
      canvas: canvas,
      center: rightEyeCenter,
      radius: r * 0.135,
      pupilOffset: pupilOffset,
      perspectiveScaleX: (1.0 + yaw * 0.28).clamp(0.45, 1.1),
    );

    // 5.8 金属细框眼镜：左镜框荧光青 -> 中梁暖白 -> 右镜框暖日落橙线性渐变描边。
    final glassesPaint = Paint()
      ..style = PaintingStyle.stroke
      ..strokeWidth = math.max(1.5, r * 0.022)
      ..shader = ui.Gradient.linear(
        leftEyeCenter.translate(-r * 0.25, 0),
        rightEyeCenter.translate(r * 0.25, 0),
        <Color>[
          tokens.accentCyan.withValues(alpha: 0.85),
          tokens.textPrimary.withValues(alpha: 0.70),
          tokens.accentOrange.withValues(alpha: 0.90),
        ],
        const <double>[0.0, 0.50, 1.0],
      );
    // 左圆角镜框。
    canvas.drawRRect(
      RRect.fromRectAndRadius(
        Rect.fromCenter(
          center: leftEyeCenter,
          width: r * 0.46,
          height: r * 0.34,
        ),
        Radius.circular(r * 0.11),
      ),
      glassesPaint,
    );
    // 右圆角镜框。
    canvas.drawRRect(
      RRect.fromRectAndRadius(
        Rect.fromCenter(
          center: rightEyeCenter,
          width: r * 0.46,
          height: r * 0.34,
        ),
        Radius.circular(r * 0.11),
      ),
      glassesPaint,
    );
    // 连接左右镜框的鼻梁金属中横杆。
    canvas.drawLine(
      leftEyeCenter.translate(r * 0.23, -r * 0.02),
      rightEyeCenter.translate(-r * 0.23, -r * 0.02),
      glassesPaint,
    );

    // 5.9 鼻梁与鼻尖曲线：使用 `1.08~1.24` 倍超前视差系数，表现鼻部相对面颊向外突出的 Z 轴深度。
    final nosePath = Path()
      ..moveTo(headCenter.dx + featureShiftX * 1.08, eyeY + r * 0.05)
      ..quadraticBezierTo(
        headCenter.dx + featureShiftX * 1.24 + yaw * r * 0.08,
        eyeY + r * 0.26,
        headCenter.dx + featureShiftX * 1.05,
        eyeY + r * 0.29,
      );
    canvas.drawPath(
      nosePath,
      Paint()
        ..style = PaintingStyle.stroke
        ..strokeWidth = math.max(1.6, r * 0.025)
        ..strokeCap = StrokeCap.round
        ..color = const Color(0xFF9E6E58).withValues(alpha: 0.72),
    );

    // 5.10 嘴部表情与 AI 发言口型：AI 回答时切换为随 `speakingPulse` 开合的圆角口型并附加青色声波弧，静默时绘制平滑微笑弧线。
    final mouthCenter = Offset(
      headCenter.dx + featureShiftX * 0.96,
      eyeY + r * 0.48,
    );
    if (state.isSpeaking) {
      // 随声波脉冲动态计算口型开合高度。
      final mouthHeight = r * (0.06 + speakingPulse * 0.09);
      canvas.drawRRect(
        RRect.fromRectAndRadius(
          Rect.fromCenter(
            center: mouthCenter,
            width: r * 0.26,
            height: mouthHeight,
          ),
          Radius.circular(r * 0.06),
        ),
        Paint()..color = const Color(0xFF3A1F1B),
      );
      // 口部下方柔和荧光青声波反馈弧，直观提示 AI 数字分身正在回答。
      canvas.drawArc(
        Rect.fromCenter(center: mouthCenter, width: r * 0.42, height: r * 0.22),
        0.15,
        math.pi - 0.3,
        false,
        Paint()
          ..style = PaintingStyle.stroke
          ..strokeWidth = 1.6
          ..color = tokens.accentCyan.withValues(alpha: 0.55 * speakingPulse),
      );
    } else {
      // 静默状态下绘制随呼吸微动的二次贝塞尔微笑弧线。
      final smilePath = Path()
        ..moveTo(mouthCenter.dx - r * 0.16, mouthCenter.dy - r * 0.02)
        ..quadraticBezierTo(
          mouthCenter.dx,
          mouthCenter.dy + r * (0.09 + breathe * 0.01),
          mouthCenter.dx + r * 0.18,
          mouthCenter.dy - r * 0.03,
        );
      canvas.drawPath(
        smilePath,
        Paint()
          ..style = PaintingStyle.stroke
          ..strokeWidth = math.max(2.0, r * 0.028)
          ..strokeCap = StrokeCap.round
          ..color = const Color(0xFF6B3E31),
      );
    }
  }

  /// 绘制单只带球面透视压扁与鼠标眼神追踪的眼睛（依次绘制暖白巩膜 -> 深青虹膜 -> 瞳孔 -> 冷暖双高光点）。
  void _drawEye({
    // 底层 2D 画布，来自 `_drawStylizedCharacterBust`。
    required Canvas canvas,
    // 当前眼睛在画布中的中心坐标（`leftEyeCenter` 或 `rightEyeCenter`）。
    required Offset center,
    // 眼眶基准半径（等于 `headRadius * 0.135`）。
    required double radius,
    // 随鼠标和偏航角算出的瞳孔偏移像素，本函数内会钳位防止瞳孔超出眼眶。
    required Offset pupilOffset,
    // 水平 X 轴透视缩放比例（`0.45..1.1`），让侧脸时远离镜头的一只眼自然收窄。
    required double perspectiveScaleX,
  }) {
    // 隔离单只眼的平移与横向缩放矩阵。
    canvas.save();
    canvas.translate(center.dx, center.dy);
    // 沿 X 轴应用 `perspectiveScaleX` 透视缩放，使偏转远离镜头一侧的眼睛自然变窄。
    canvas.scale(perspectiveScaleX, 1.0);

    // 暖白巩膜（避开刺眼纯白 `#FFFFFF`，贴合暖暗色界面）。
    canvas.drawOval(
      Rect.fromCenter(
        center: Offset.zero,
        width: radius * 2.1,
        height: radius * 1.75,
      ),
      Paint()..color = const Color(0xFFF4F1EA),
    );

    // 深曜石-松石青虹膜：严格钳位 `pupilOffset` 活动边界，防止鼠标移到屏幕极角时瞳孔超出眼眶范围。
    final clampedPupil = Offset(
      pupilOffset.dx.clamp(-radius * 0.36, radius * 0.36),
      pupilOffset.dy.clamp(-radius * 0.28, radius * 0.28),
    );
    canvas.drawCircle(
      clampedPupil,
      radius * 0.62,
      Paint()
        ..shader = ui.Gradient.radial(
          clampedPupil,
          radius * 0.64,
          const <Color>[
            Color(0xFF0A1418),
            Color(0xFF144B57),
            Color(0xFF0B1C22),
          ],
          const <double>[0.0, 0.65, 1.0],
        ),
    );

    // 深色黑曜石瞳孔核心。
    canvas.drawCircle(
      clampedPupil,
      radius * 0.30,
      Paint()..color = const Color(0xFF060B0E),
    );

    // 双眼神高光点（右上暖白主光反射点 + 左下青色环境反光点），呼应画面冷暖双色光源。
    canvas.drawCircle(
      clampedPupil.translate(radius * 0.22, -radius * 0.22),
      radius * 0.16,
      Paint()..color = const Color(0xFFFFF4E6),
    );
    canvas.drawCircle(
      clampedPupil.translate(-radius * 0.18, radius * 0.18),
      radius * 0.09,
      Paint()..color = tokens.accentCyan.withValues(alpha: 0.72),
    );

    canvas.restore();
  }

  /// 绘制第 7 层确定性胶片细颗粒纹理。
  ///
  /// 【作用与原理】使用固定初始种子 `1337` 的线性同余伪随机数计算稀疏颗粒位置，不额外分配 `math.Random` 对象，
  /// 循环外仅复用一亮一暗两支画笔，以 `46px` 步距绘制，既保证颗粒空间位置每帧稳定不闪烁，也把绘制耗时控制在毫秒以内。
  void _drawFineFilmGrain(
    // 底层 2D 画布，来自 `paint()`。
    Canvas canvas,
    // 当前画布宽高，用于限定双层循环遍历边界。
    Size size,
  ) {
    final lightDot = Paint()..color = const Color(0x09FFFFFF);
    final darkDot = Paint()..color = const Color(0x0B000000);
    const step = 46.0;
    var seed = 1337;
    for (var y = 8.0; y < size.height; y += step) {
      for (var x = 8.0; x < size.width; x += step) {
        // 标准线性同余递推（glibc 常量 `1103515245 * seed + 12345`），产出 `[0, 33]` 确定性水平抖动。
        seed = (seed * 1103515245 + 12345) & 0x7fffffff;
        final dx = (seed % 34).toDouble();
        // 再次递推产出 `[0, 33]` 确定性垂直抖动。
        seed = (seed * 1103515245 + 12345) & 0x7fffffff;
        final dy = (seed % 34).toDouble();
        // 按当前伪随机数的最低位奇偶性交替绘制微弱亮颗粒或暗颗粒。
        canvas.drawRect(
          Rect.fromLTWH(x + dx, y + dy, 1.4, 1.4),
          (seed & 1) == 0 ? lightDot : darkDot,
        );
      }
    }
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `CustomPainter.shouldRepaint`，仅当舞台状态快照、呼吸相位或停靠模式发生变化时才重绘；无等效替代注解。
  @override
  bool shouldRepaint(
    // 上一帧使用的同类型绘制器实例（`covariant` 允许把父类参数 `CustomPainter` 精确收窄为 `_StylizedAvatarStagePainter`）。
    covariant _StylizedAvatarStagePainter oldDelegate,
  ) {
    return oldDelegate.state != state ||
        oldDelegate.ambientPhase != ambientPhase ||
        oldDelegate.compactMobileDock != compactMobileDock;
  }
}

// 【分区】内置渲染方案 B：预加载 Blender 序列帧渲染引擎

/// 基于预加载内存图像帧的 Blender `.webp` 序列帧渲染引擎（离线序列帧由 `py_model_blend/src/py_model_blend/avatar/pipeline.py` 生成）。
///
/// 【对比学习】为什么许多 3D 滚轮展示页在离线渲染路线下采用「序列帧」而不是 `<video>` 视频标签？
/// 因为 MP4/WebM 视频依赖帧间压缩（关键帧与预测帧），向下正放可以顺序解码，但一旦向上滚轮倒放或快速跳转，
/// 解码器必须反复跳回前一个关键帧重新解码整段画面，容易产生掉帧和黑屏闪烁；
/// 将离线渲染出的 `.webp` 图片提前解码为内存 `List<ui.Image>` 后，直接按进度下标索引绘制，正放和倒放都能稳定保持 60fps。
/// 【规则级别】《架构取舍》 当资产目录尚未放入序列帧（`frames.isEmpty`）时，自动回退到 `fallback` 矢量引擎保证画面永不空白。
class FrameSequenceAvatarStage implements AvatarStageRenderer {
  /// 创建预加载序列帧 3D 舞台渲染器。
  const FrameSequenceAvatarStage({
    // 按时间轴从第 0 帧到末帧预解码驻留在内存中的 `ui.Image` 列表（为空时自动走 `fallback`）。
    required this.frames,
    // 当 `frames` 为空时的兜底渲染引擎，默认使用 `InteractiveStylizedAvatarStage`。
    this.fallback = const InteractiveStylizedAvatarStage(),
  });

  /// 按时间轴从第 0 帧到末帧预解码驻留在内存中的 `ui.Image` 列表。
  final List<ui.Image> frames;

  /// 当 `frames` 为空时的回退渲染引擎，默认使用 `InteractiveStylizedAvatarStage`。
  final AvatarStageRenderer fallback;

  // 【注解】@override（Dart 内置常量注解）：实现策略接口 `AvatarStageRenderer.buildStage`，把进度直接换算为对应图像帧下标；无等效替代注解。
  @override
  Widget buildStage(
    // Flutter 当前构建上下文，来自 `PortfolioShellView.build`。
    BuildContext context,
    // 当前帧只读舞台状态快照，来自 `PortfolioShellView.build`。
    AvatarStageState state,
  ) {
    // 序列帧尚未加载或资产为空时无缝退回到矢量 2.5D 渲染引擎，保证页面正常可用。
    if (frames.isEmpty) {
      return fallback.buildStage(context, state);
    }
    // 组合 Stage 2 环绕权重（78%）与 Stage 3 停靠权重（22%）算出 `0.0..1.0` 的归一化帧比例。
    final normalized = (state.orbitProgress * 0.78 + state.dockProgress * 0.22)
        .clamp(0.0, 1.0);
    // 将归一化比例四舍五入映射到合法帧下标 `[0, frames.length - 1]`。
    final frameIndex = (normalized * (frames.length - 1)).round();
    // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把全屏位图帧绘制隔离在独立图层内，避免连累上层文字和按钮重绘。
    return RepaintBoundary(
      // 【Widget】CustomPaint（Flutter 官方底层画布直绘组件）：挂载 `FrameSequencePainter` 将命中的单帧以 `BoxFit.cover` 铺满视口。
      child: CustomPaint(
        painter: FrameSequencePainter(frame: frames[frameIndex]),
        // 【Widget】SizedBox.expand（Flutter 官方撑满父容器尺寸盒）：把父容器全部宽高传给画布铺满全屏。
        child: const SizedBox.expand(),
      ),
    );
  }
}

/// `FrameSequenceAvatarStage` 专用的单帧 `ui.Image` 直绘 `CustomPainter`。
class FrameSequencePainter extends CustomPainter {
  /// 创建单帧位图绘制器。
  const FrameSequencePainter({
    // 当前滚轮进度命中的已解码内存图像帧，来自 `FrameSequenceAvatarStage.buildStage`；允许为 `null` 以防异步加载未就绪。
    required this.frame,
  });

  /// 当前滚轮进度命中的已解码内存图像帧，允许为 `null` 以防异步未就绪。
  final ui.Image? frame;

  // 【注解】@override（Dart 内置常量注解）：覆写 `CustomPainter.paint`，调用 `paintImage` 以 `BoxFit.cover` 等比铺满画布；无等效替代注解。
  @override
  void paint(
    // Flutter 底层 2D 画布对象，由框架传入。
    Canvas canvas,
    // 当前画布逻辑宽高，由框架传入。
    Size size,
  ) {
    final image = frame;
    if (image == null) return;
    // 以等比裁切铺满（`BoxFit.cover`）方式把内存图像直接绘制到全屏矩形区域。
    paintImage(
      canvas: canvas,
      rect: Offset.zero & size,
      image: image,
      fit: BoxFit.cover,
    );
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `CustomPainter.shouldRepaint`，只在命中的图像帧变成另一张时才重绘；无等效替代注解。
  @override
  bool shouldRepaint(
    // 上一帧使用的同类型位图绘制器实例（`covariant` 收窄类型便于直接读取 `oldDelegate.frame`）。
    covariant FrameSequencePainter oldDelegate,
  ) => oldDelegate.frame != frame;
}
