// =============================================================================
// 【文件定位】3D 叙事舞台抽象接口与内置双渲染引擎（fl_pkg_widget/lib/src/stage/avatar_stage.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 3D 舞台层（stage/）。
// - 【作用与原理】
//   本文件通过「不可变状态快照 `AvatarStageState` + 纯渲染接口 `AvatarStageRenderer`」把页面逻辑与
//   底层图形引擎彻底隔开。宿主页面只传递引擎无关的帧快照，就可以在不改页面布局和滚轮逻辑的前提下，
//   在三套图形方案之间随时切换：
//   1. `InteractiveStylizedAvatarStage`（当前内置默认方案）：7 层 Canvas 2.5D 视差舞台，包含黑·青·橙
//      渐变背景、双散景氛围光、鼠标视线追踪、Stage 2 多机位特写环绕、Stage 3 拉远停靠到左侧 28%
//      （移动端顶部 30%）、AI 说话脉冲光环以及电影胶片细颗粒；
//   2. 未来可扩展的 `FlutterSceneAvatarStage`：接入 `flutter_scene` 实时渲染 `.glb` 3D 模型；
//   3. `FrameSequenceAvatarStage`（已内置）：按进度下标直接绘制预加载到内存的 Blender `.webp` 序列帧，
//      避开 `<video>` 倒放卡顿问题。
// - 【依赖来源】
//   * 舞台进度来自 `NarrativeScrollController` 的 `orbitProgress`、`dockProgress` 与 `cameraPreset`；
//   * 滚轮增量与归一化指针坐标由本文件的 `ScrollytellingViewport` 捕获并回调给 `PortfolioShellView`；
//   * `isSpeaking` 来自 `PortfolioShellView.isTwinThinking`（由 Bloc、Cubit 或 Riverpod 的 AI 状态提供）。
// - 【调用链路】
//   `PortfolioShellView` ──▶ `ScrollytellingViewport`（捕获滚轮和鼠标）──▶ `AvatarStageRenderer.buildStage(...)` ──▶ 底层 `CustomPaint`。
// =============================================================================

import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/gestures.dart';
import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

// 【分区】引擎无关的 3D 舞台状态快照与渲染接口

/// 引擎无关的不可变 3D 舞台单帧状态快照，用来把业务状态和具体图形渲染实现分开。
///
/// 【作用与原理】之所以单独抽成不可变值对象并覆写 `==` 和 `hashCode`，是为了让 `_StylizedAvatarStagePainter.shouldRepaint`
/// 直接通过 `oldDelegate.state != state` 精准判断画面有没有变化，防止外层无关组件刷新时重复重绘整张高复杂度 Canvas。
// 【注解】@immutable（来自 Flutter foundation / `package:meta`）：要求静态分析器检查本类全部字段均为 `final` 只读，
//   确保帧渲染期间状态不会被中途修改，同时支持在编译期用 `const AvatarStageState(...)` 创建常量快照。
// 【规则级别】[工程规范] 传给 `CustomPainter` 的状态快照应当完全不可变并实现值相等比较。
@immutable
// 用 Dart 3 的 `final class` 禁止外部继承本快照类，避免子类破坏 `==` 的对称性。
final class AvatarStageState {
  /// 创建一个不可变的单帧舞台状态快照，支持编译期 `const` 构造。
  const AvatarStageState({
    required this.orbitProgress,
    required this.dockProgress,
    this.cameraPreset = 'intro_front',
    this.pointerOffset = Offset.zero,
    this.isSpeaking = false,
  });

  /// Stage 2 环绕特写归一化进度：`0.0` 为正脸开场，`1.0` 为完成全部侧颜环绕。
  final double orbitProgress;

  /// Stage 3 拉远停靠归一化进度：`0.0` 为全屏居中舞台，`1.0` 为拉远回中景并停靠至左 28%（移动端顶 30%）。
  final double dockProgress;

  /// 当前激活的 3D 机位预设名称（如 `intro_front`、`closeup_left`、`closeup_right`、`docked_left`），供真 3D 相机切换视角使用。
  final String cameraPreset;

  /// 归一化屏幕指针偏移向量（`dx`、`dy` 均在 `[-1.0, 1.0]` 之间，屏幕中心为原点），驱动人物眼神与头部微动。
  final Offset pointerOffset;

  /// 当 `04 AI 数字分身` 正在思考或生成回答时为 `true`，唤醒人物嘴部律动与青橙声波光环。
  final bool isSpeaking;

  /// 返回一份只替换部分字段的新快照，保持单向不可变数据更新方式。
  AvatarStageState copyWith({
    double? orbitProgress,
    double? dockProgress,
    String? cameraPreset,
    Offset? pointerOffset,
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

  // 【注解】@override（Dart 内置注解）：覆写 `Object.==`，按五个字段的实际值判断是否相等，协助 `CustomPainter.shouldRepaint` 跳过无变化帧。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is AvatarStageState &&
          runtimeType == other.runtimeType &&
          orbitProgress == other.orbitProgress &&
          dockProgress == other.dockProgress &&
          cameraPreset == other.cameraPreset &&
          pointerOffset == other.pointerOffset &&
          isSpeaking == other.isSpeaking;

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写 `Object.hashCode`，用 `Object.hash` 计算一致的哈希值。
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
/// 【对比学习】Dart 3 的 `abstract interface class` 相当于 Java 的 `interface`：
/// 外部渲染引擎只能用 `implements AvatarStageRenderer` 实现方法，不能用 `extends` 继承，避免混入隐藏的基类状态。
/// 以后接入 `flutter_scene` 时，只需新增一个实现类并覆写 `buildStage`，在宿主页面替换一行实例化代码即可切到真 3D 模型。
abstract interface class AvatarStageRenderer {
  /// 把当前帧只读状态快照 `state` 渲染为对应的舞台 Widget 子树。
  Widget buildStage(BuildContext context, AvatarStageState state);
}

// 【分区】全屏滚轮捕获与归一化指针追踪容器

/// 全屏滚轮事件捕获与归一化指针坐标追踪容器。
///
/// 【作用与原理】为什么桌面端捕获鼠标滚轮必须用底层的 `Listener` 而不是 `GestureDetector`？
/// 因为 `GestureDetector` 只处理点击、拖拽和缩放等手势，根本不暴露鼠标滚轮信号；
/// 只有 `Listener.onPointerSignal` 能接收到浏览器发来的 `PointerScrollEvent` 并读取纵向滚轮增量 `scrollDelta.dy`。
/// 内层再叠加 `MouseRegion(opaque: false)`，在不挡住按钮点击的前提下把鼠标位置换算到 `[-1.0, 1.0]`，驱动 3D 人物眼神跟随。
/// 【规则级别】[框架强制] 在 Flutter Web / 桌面端监听鼠标滚轮增量必须使用 `Listener.onPointerSignal`。
class ScrollytellingViewport extends StatelessWidget {
  const ScrollytellingViewport({
    super.key,
    required this.onScrollDelta,
    required this.child,
    this.onPointerNormalized,
    this.lockScroll = false,
  });

  /// 原始滚轮或触控板纵向增量回调（正值向下正放，负值向上倒放）。
  final ValueChanged<double> onScrollDelta;

  /// 归一化视口坐标回调（范围 `[-1.0, 1.0]`），用于驱动 3D 人物眼神追踪。
  final ValueChanged<Offset>? onPointerNormalized;

  /// 外层滚动锁：当用户正在滚动项目详情页、留言墙或 AI 聊天区时设为 `true`，主动放行滚轮不干扰内层列表。
  final bool lockScroll;

  /// 被全屏事件容器包裹的完整页面子树。
  final Widget child;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组装 `Listener` 滚轮监听与 `MouseRegion` 视线追踪两层容器。
  @override
  Widget build(BuildContext context) {
    // 【Widget】Listener（Flutter 官方底层原始指针监听器）：直接捕获浏览器派发的鼠标滚轮 `PointerScrollEvent`，
    // 同时把命中策略设为 `HitTestBehavior.translucent`，确保监听滚轮时不会挡住里面按钮的正常点击。
    return Listener(
      behavior: HitTestBehavior.translucent,
      onPointerSignal: (signal) {
        if (lockScroll) return;
        if (signal is PointerScrollEvent) {
          onScrollDelta(signal.scrollDelta.dy);
        }
      },
      // 【Widget】MouseRegion（Flutter 官方桌面鼠标感知组件）：把 `opaque` 设为 `false` 让悬停事件继续传给子按钮自己的 `MouseRegion`，
      // 同时在鼠标滑动时把屏幕坐标换算到 `[-1.0, 1.0]` 区间并回调给 `onPointerNormalized`，驱动 3D 人物视线追踪。
      child: MouseRegion(
        opaque: false,
        onHover: onPointerNormalized == null
            ? null
            : (event) {
                // 【Widget】MediaQuery.sizeOf（Flutter 官方细粒度视口尺寸读取）：只读取窗口宽高用来做坐标归一化，不订阅无关字段。
                final size = MediaQuery.sizeOf(context);
                if (size.width <= 0 || size.height <= 0) return;
                // 把 `[0, width]` 与 `[0, height]` 线性换算到 `[-1.0, +1.0]`，使屏幕正中心对应 `(0, 0)`。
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
/// 实时鼠标瞳孔追踪、Stage 2 多机位环绕特写、Stage 3 拉远停靠、AI 发言脉冲光环与电影胶片细颗粒。
class InteractiveStylizedAvatarStage implements AvatarStageRenderer {
  const InteractiveStylizedAvatarStage({this.compactMobileDock = false});

  /// 为 `true`（移动端 `<768px` 的 Stage 4）时，把人物停靠到顶部居中 30% 视窗，而不是桌面端左侧 28%。
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置注解）：实现策略接口 `AvatarStageRenderer.buildStage`，交给内部有状态画布维持持续呼吸动画。
  @override
  Widget buildStage(BuildContext context, AvatarStageState state) {
    // 【Widget】_InteractiveStylizedAvatarCanvas（本文件私有舞台画布宿主）：持有 8 秒循环的环境呼吸动画控制器。
    return _InteractiveStylizedAvatarCanvas(
      state: state,
      compactMobileDock: compactMobileDock,
    );
  }
}

/// 3D 舞台的环境呼吸动画宿主组件，即使访客停住滚轮，也通过 8 秒循环的 `_ambientController` 维持光影呼吸、人物微浮与卫星公转。
class _InteractiveStylizedAvatarCanvas extends StatefulWidget {
  const _InteractiveStylizedAvatarCanvas({
    required this.state,
    required this.compactMobileDock,
  });

  final AvatarStageState state;
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建持有环境呼吸 Ticker 的私有 State。
  @override
  State<_InteractiveStylizedAvatarCanvas> createState() =>
      _InteractiveStylizedAvatarCanvasState();
}

// 混入 `SingleTickerProviderStateMixin` 为 `_ambientController` 提供屏幕刷新节拍，浏览器标签页切到后台时自动暂停渲染。
class _InteractiveStylizedAvatarCanvasState
    extends State<_InteractiveStylizedAvatarCanvas>
    with SingleTickerProviderStateMixin {
  late final AnimationController _ambientController;

  // 【注解】@override（Dart 内置注解）：覆写 `State.initState`，启动 8 秒周期循环的环境呼吸相位（`0.0 -> 1.0`）。
  @override
  void initState() {
    super.initState();
    _ambientController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 8),
    )..repeat();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，释放环境动画控制器避免 Ticker 泄漏。
  @override
  void dispose() {
    _ambientController.dispose();
    super.dispose();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，用独立绘制边界隔离 7 层 `CustomPaint` 的高频重绘。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把这个每秒 60 到 120 帧持续呼吸重绘的 3D 舞台隔离到独立图层里，
    // 防止背景动画刷新时连累上方的悬浮导航栏、履历时间线和右侧杂志画廊一起重绘。
    return RepaintBoundary(
      // 【Widget】AnimatedBuilder（Flutter 官方动画局部重建器）：监听 8 秒循环的 `_ambientController` 相位变化，
      // 每次只重建内部的轻量 `CustomPaint`，不打扰外层页面树。
      child: AnimatedBuilder(
        animation: _ambientController,
        builder: (context, _) {
          // 【Widget】CustomPaint（Flutter 官方底层画布直绘组件）：把绘制工作交给 `_StylizedAvatarStagePainter`，
          // 用路径和着色器直接画出 7 层电影光影与 2.5D 视差人物，比堆叠大量容器更流畅。
          return CustomPaint(
            painter: _StylizedAvatarStagePainter(
              tokens: tokens,
              state: widget.state,
              ambientPhase: _ambientController.value,
              compactMobileDock: widget.compactMobileDock,
            ),
            // 【Widget】SizedBox.expand（Flutter 官方撑满父容器尺寸盒）：强制占满父容器最大宽高，避免 `CustomPaint` 没有子组件时宽高退化为零。
            child: const SizedBox.expand(),
          );
        },
      ),
    );
  }
}

/// 7 层黑·青·橙 2.5D 视差舞台绘制器，按从远到近的画家算法依次绘制：
/// - 第 1 层：黑曜石 -> 深海青 -> 暖日落橙五色流动渐变底板；
/// - 第 2 层：双动态径向散景光斑（左中荧光青光 + 右下暖橙背光）；
/// - 第 3 层：四阶段摄影机位置、景别缩放与多关键帧偏航/俯仰角计算；
/// - 第 4 层：人物背后的双层倾斜全息轨道环与公转暖橙卫星光点；
/// - 第 5 层：2.5D 球面视差人物半身像（光晕、夹克、颈部、双耳、冷暖双面光头部、发型、追焦双眼、眼镜、鼻梁与口型）；
/// - 第 6 层：Stage 2 右侧暗青渐晕护眼遮罩，保证无卡片暖白文字清晰易读；
/// - 第 7 层：基于线性同余伪随机数的确定性电影胶片细颗粒纹理。
class _StylizedAvatarStagePainter extends CustomPainter {
  const _StylizedAvatarStagePainter({
    required this.tokens,
    required this.state,
    required this.ambientPhase,
    required this.compactMobileDock,
  });

  final FlspThemeTokens tokens;
  final AvatarStageState state;

  /// 8 秒周期环境动画归一化相位（`0.0..1.0`）。
  final double ambientPhase;
  final bool compactMobileDock;

  // 【注解】@override（Dart 内置注解）：覆写 `CustomPainter.paint`，由远及近依次执行 7 层 Canvas 绘制指令。
  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    final orbit = state.orbitProgress.clamp(0.0, 1.0);
    // 对 Stage 3 停靠进度应用 `easeInOutCubic` 缓动，让镜头拉远和平移起止更柔和。
    final dock = Curves.easeInOutCubic.transform(
      state.dockProgress.clamp(0.0, 1.0),
    );
    // 每 8 秒一周期的柔和正弦呼吸波（`-1.0..+1.0`）。
    final breathe = math.sin(ambientPhase * math.pi * 2.0);
    // AI 发言时触发每秒 1 次的声波脉冲（`0.10..1.0`），静默时为 `0.0`。
    final speakingPulse = state.isSpeaking
        ? (0.55 + 0.45 * math.sin(ambientPhase * math.pi * 16.0))
        : 0.0;

    // =========================================================================
    // 第 1 层：黑曜石 -> 深海松石青 -> 暖日落橙五色流动底板
    // =========================================================================
    final bgPaint = Paint()..shader = tokens.stageGradient.createShader(rect);
    canvas.drawRect(rect, bgPaint);

    // =========================================================================
    // 第 2 层：双动态大气径向散景氛围光（光心随 `dock` 左移紧跟人物，并在 AI 发言时增强脉冲）
    // =========================================================================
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
    // 水平位置轨迹：
    // - 桌面端：Stage 1 居中 (50%) -> Stage 2 让出右侧时间线移向偏左 (33%) -> Stage 3/4 停靠左侧 28% 视窗中心 (14.5%)；
    // - 移动端：始终保持水平居中 (50%)。
    final anchorX = compactMobileDock
        ? ui.lerpDouble(size.width * 0.50, size.width * 0.50, dock)!
        : ui.lerpDouble(
            ui.lerpDouble(size.width * 0.50, size.width * 0.33, orbit)!,
            size.width * 0.145,
            dock,
          )!;
    // 垂直位置轨迹：
    // - 桌面端：小幅调整后停在中偏下 (52%) 避开顶部悬浮栏；
    // - 移动端：Stage 3/4 上移到顶部 30% 视窗中心 (18%)，为下方 70% 内容面板让位。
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

    // 基准头部半径取视口短边的 20%，自然适配横屏、竖屏和超宽屏。
    final baseRadius = math.min(size.width, size.height) * 0.20;
    // 景别缩放：Stage 1 中景 (1.0) -> Stage 2 推进至特写峰值 (~1.44) -> Stage 3/4 拉远为停靠中景 (0.84 / 移动 0.52)。
    final closeupScale = 1.0 + math.sin(orbit * math.pi * 0.85) * 0.44;
    final scale = ui.lerpDouble(
      closeupScale,
      compactMobileDock ? 0.52 : 0.84,
      dock,
    )!;

    // 多关键帧偏航角（负值朝左、正值朝右）：Stage 2 适当降低鼠标权重以保持环绕镜头稳定；
    // Stage 4 停靠在左侧时默认朝右偏 `+0.26`，形成数字分身注视右侧内容面板的构图。
    final orbitYaw = _evaluateOrbitYaw(orbit);
    final pointerInfluence = 1.0 - orbit * 0.45;
    final yaw = ui.lerpDouble(
      orbitYaw + state.pointerOffset.dx * 0.28 * pointerInfluence,
      0.26 + state.pointerOffset.dx * 0.14,
      dock,
    )!;
    // 俯仰角（正值低头、负值抬头）：融合环绕轻点头、鼠标垂直追踪以及 AI 发言时的轻微点头律动。
    final pitch = ui.lerpDouble(
      math.sin(orbit * math.pi * 1.5) * 0.12 +
          state.pointerOffset.dy * 0.18 * pointerInfluence,
      state.pointerOffset.dy * 0.10 + (state.isSpeaking ? breathe * 0.04 : 0.0),
      dock,
    )!;

    // 给最终头像中心叠加 `±4px` 的轻缓呼吸浮动。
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
    // 第 7 层：轻量确定性电影胶片细颗粒纹理
    // =========================================================================
    _drawFineFilmGrain(canvas, size);
  }

  /// 分段正弦缓动多关键帧偏航角解算函数（驱动 Stage 2 电影感三段式环绕机位）：
  /// - `0.00 -> 0.35`：正脸 (`0.00`) 平滑转至左侧颜特写 (`-0.56`)，对应经历节点 1 (`closeup_left`)；
  /// - `0.35 -> 0.72`：左侧颜 (`-0.56`) 扫过正脸转至右侧颜特写 (`+0.54`)，对应经历节点 2 (`closeup_right`)；
  /// - `0.72 -> 1.00`：右侧颜 (`+0.54`) 收敛回微侧正视 (`+0.18`)，自然衔接 Stage 3 停靠姿势！
  double _evaluateOrbitYaw(double orbit) {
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

  /// 绘制 Layer 4 人物背后的双层倾斜全息轨道环与公转发光卫星节点。
  /// 使用 `canvas.save()` / `canvas.restore()` 严格隔离局部坐标系平移与旋转矩阵，不污染后续绘制。
  void _drawOrbitalRings({
    required Canvas canvas,
    required Offset center,
    required double radius,
    required double yaw,
    required double orbit,
    required double speakingPulse,
  }) {
    canvas.save();
    canvas.translate(center.dx, center.dy - radius * 0.05);
    // 外环倾角同时联动人物偏航角 `yaw` 与慢速环境自转，营造三维空间陀螺仪视差
    canvas.rotate(-0.22 + yaw * 0.35 + ambientPhase * 0.12);

    // 外层主椭圆全息环：青->橙双色描边，AI 发言时线宽与透明度同步脉动加粗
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

    // 内层交叉辅椭圆环：再叠转 `0.62 + orbit * 0.45` 弧度形成双环立体交错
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

    // 沿内环椭圆参数方程 `(a·cos θ, b·sin θ)` 匀速公转的暖橙发光卫星光点（内核实点 + 外层光晕）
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

    canvas.restore();
  }

  /// 绘制第 5 层 2.5D 球面视差人物半身像（按深度顺序从后方光晕画到前景五官）。
  ///
  /// 【作用与原理】把人脸近似成半径 `r` 的球面，让不同前后的五官乘上不同的水平位移系数 `featureShiftX = yaw * r * 0.42`：
  /// 靠后的颈部与双耳系数较小（`0.12~0.15`，背侧耳朵还会透视收窄）；正面的双眼为 `1.0`；突出的鼻尖为 `1.08~1.24`。
  /// 这样在纯 2D Canvas 上也能呈现自然立体的转头透视效果。
  void _drawStylizedCharacterBust({
    required Canvas canvas,
    required Offset center,
    required double r,
    required double yaw,
    required double pitch,
    required double speakingPulse,
    required double breathe,
  }) {
    final featureShiftX = yaw * r * 0.42;
    final featureShiftY = pitch * r * 0.28;

    // 5.1 头部背后柔和环境/发言脉冲光晕（将人物轮廓从深色背景中轻盈托出）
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

    // 5.2 双肩与科技感立领夹克轮廓（对称二次贝塞尔曲线构建自然溜肩弧度）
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

    final jacketPaint = Paint()
      ..shader = ui.Gradient.linear(
        Offset(center.dx - r * 1.3, center.dy + r * 0.8),
        Offset(center.dx + r * 1.3, center.dy + r * 1.8),
        const <Color>[Color(0xFF0E2A33), Color(0xFF143C47), Color(0xFF28211C)],
        const <double>[0.0, 0.56, 1.0],
      );
    canvas.drawPath(shoulderPath, jacketPaint);

    // 夹克左青右橙电影轮廓高光描边（Rim Light）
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

    // 5.3 颈部柱体与左冷右暖环境光渐变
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

    // 5.4 双耳（背向镜头的耳朵随 `1 ± yaw` 透视压窄收进头部后方，模拟真实侧颜遮挡）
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

    // 5.5 雕塑感圆角头部（上圆润下微收下颌，配合右上方暖橙主光 -> 左下方深青阴影的四段电影径向光照）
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
          Color(0xFFF6D4B8), // 暖日落主光受光高光区
          Color(0xFFDAA98C), // 自然肤色中间调
          Color(0xFF476974), // 电影感深海青冷调阴影面
          Color(0xFF16323C), // 边缘环境光遮蔽（Ambient Occlusion）
        ],
        const <double>[0.0, 0.44, 0.80, 1.0],
      );
    canvas.drawRRect(headRRect, skinPaint);

    // 头部轮廓左荧光青 / 右暖日落橙双边逆光轮廓线（Teal & Orange Cinema Rim Lighting）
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

    // 5.6 风格化层次发型与刘海（刘海控制点叠加更大视差权重 `0.35~0.45`，强化发冠立体层次）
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

    final hairPaint = Paint()
      ..shader = ui.Gradient.linear(
        Offset(headRect.left, headRect.top),
        Offset(headRect.right, headCenter.dy),
        const <Color>[Color(0xFF0E232B), Color(0xFF1A3A44), Color(0xFF4A3122)],
        const <double>[0.0, 0.62, 1.0],
      );
    canvas.drawPath(hairPath, hairPaint);

    // 发丝顶部青->橙流光天使环反光弧（Specular Strand）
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

    // 5.7 灵动双眼 + 实时鼠标瞳孔追踪（侧脸时两眼间距随 `1 - |yaw| * 0.22` 自然透视收近，远侧眼水平压扁）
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

    final pupilOffset = Offset(
      state.pointerOffset.dx * r * 0.055 + yaw * r * 0.03,
      state.pointerOffset.dy * r * 0.045,
    );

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

    // 5.8 极简流光金属细框眼镜（全栈工程师标志性视觉符号：左镜框青光 -> 中梁暖白 -> 右镜框暖橙）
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
    canvas.drawLine(
      leftEyeCenter.translate(r * 0.23, -r * 0.02),
      rightEyeCenter.translate(-r * 0.23, -r * 0.02),
      glassesPaint,
    );

    // 5.9 立体鼻梁与鼻尖曲线（采用 1.08~1.24 倍超前视差位移，突出面部中轴 Z 轴立体感）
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

    // 5.10 表情与口型系统：AI 发言时切换为随 `speakingPulse` 开合的圆角口型 + 青色声波弧；静默时呈自信呼吸微笑
    final mouthCenter = Offset(
      headCenter.dx + featureShiftX * 0.96,
      eyeY + r * 0.48,
    );
    if (state.isSpeaking) {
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
      // 口部下方柔和荧光青声波反馈弧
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

  /// 绘制单只带球面透视压扁与鼠标眼神追焦的精细眼睛（巩膜 -> 深青虹膜 -> 瞳孔 -> 冷暖双眼神光）。
  void _drawEye({
    required Canvas canvas,
    required Offset center,
    required double radius,
    required Offset pupilOffset,
    required double perspectiveScaleX,
  }) {
    canvas.save();
    canvas.translate(center.dx, center.dy);
    // 沿 X 轴应用 `perspectiveScaleX` 透视缩放，使偏转远离镜头一侧的眼睛自然变窄
    canvas.scale(perspectiveScaleX, 1.0);

    // 暖白巩膜（避开刺眼纯白，贴合整体电影暖调）
    canvas.drawOval(
      Rect.fromCenter(
        center: Offset.zero,
        width: radius * 2.1,
        height: radius * 1.75,
      ),
      Paint()..color = const Color(0xFFF4F1EA),
    );

    // 深曜石-松石青虹膜：严格钳位 `pupilOffset` 活动边界，防止鼠标拖至屏幕极角时瞳孔飞出眼眶！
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

    // 深邃黑曜石瞳孔核心
    canvas.drawCircle(
      clampedPupil,
      radius * 0.30,
      Paint()..color = const Color(0xFF060B0E),
    );

    // 电影双眼神高光（Catchlights：右上暖橙主光反射 + 左下微弱青色环境反光，赋予人物生命灵气）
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

  /// 绘制第 7 层确定性电影胶片细颗粒纹理。
  ///
  /// 【作用与原理】使用固定种子 `1337` 的线性同余伪随机数计算稀疏颗粒位置，不额外创建 `math.Random` 对象，
  /// 循环外只复用一亮一暗两支画笔，以 `46px` 步距绘制，既保持画面颗粒空间稳定不闪烁，也把每帧耗时控制在毫秒以内。
  void _drawFineFilmGrain(Canvas canvas, Size size) {
    final lightDot = Paint()..color = const Color(0x09FFFFFF);
    final darkDot = Paint()..color = const Color(0x0B000000);
    const step = 46.0;
    var seed = 1337;
    for (var y = 8.0; y < size.height; y += step) {
      for (var x = 8.0; x < size.width; x += step) {
        seed = (seed * 1103515245 + 12345) & 0x7fffffff;
        final dx = (seed % 34).toDouble();
        seed = (seed * 1103515245 + 12345) & 0x7fffffff;
        final dy = (seed % 34).toDouble();
        canvas.drawRect(
          Rect.fromLTWH(x + dx, y + dy, 1.4, 1.4),
          (seed & 1) == 0 ? lightDot : darkDot,
        );
      }
    }
  }

  // 【注解】@override（Dart 内置注解）：覆写 `CustomPainter.shouldRepaint`，仅当舞台状态快照、呼吸相位或停靠模式发生变化时才重绘。
  @override
  bool shouldRepaint(covariant _StylizedAvatarStagePainter oldDelegate) {
    return oldDelegate.state != state ||
        oldDelegate.ambientPhase != ambientPhase ||
        oldDelegate.compactMobileDock != compactMobileDock;
  }
}

// 【分区】内置渲染方案 B：预加载 Blender 序列帧渲染引擎

/// 基于预加载内存图像帧的 Blender `.webp` 序列帧渲染引擎。
///
/// 【对比学习】为什么许多 3D 滚轮展示页在离线渲染路线下用「序列帧」而不是 `<video>` 视频标签？
/// 因为 MP4/WebM 视频依赖帧间压缩（关键帧与预测帧），向下正放能顺序解码，但一旦向上滚轮倒放或快速跳转，
/// 解码器必须反复跳回前一个关键帧重新解码整段画面，容易出现明显掉帧和黑屏闪烁；
/// 把导出的 `.webp` 图片提前解码为内存 `List<ui.Image>` 后，按进度直接按数组下标绘制，正放和倒放都能稳定保持 60fps。
/// 【规则级别】[架构取舍] 当资产目录还没放入序列帧（`frames.isEmpty`）时，自动回退到 `fallback` 矢量引擎。
class FrameSequenceAvatarStage implements AvatarStageRenderer {
  const FrameSequenceAvatarStage({
    required this.frames,
    this.fallback = const InteractiveStylizedAvatarStage(),
  });

  /// 按时间轴从第 0 帧到末帧预解码驻留在内存中的 `ui.Image` 列表。
  final List<ui.Image> frames;

  /// 当 `frames` 为空时的回退渲染引擎，默认使用 `InteractiveStylizedAvatarStage`。
  final AvatarStageRenderer fallback;

  // 【注解】@override（Dart 内置注解）：实现策略接口 `AvatarStageRenderer.buildStage`，把进度直接换算为对应图像帧下标。
  @override
  Widget buildStage(BuildContext context, AvatarStageState state) {
    if (frames.isEmpty) {
      return fallback.buildStage(context, state);
    }
    // 组合 Stage 2 环绕权重（78%）与 Stage 3 停靠权重（22%）得到 `0.0..1.0` 的归一化帧索引。
    final normalized = (state.orbitProgress * 0.78 + state.dockProgress * 0.22)
        .clamp(0.0, 1.0);
    final frameIndex = (normalized * (frames.length - 1)).round();
    // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把全屏位图帧绘制隔离在独立图层内，避免连累上层文字和按钮重绘。
    return RepaintBoundary(
      // 【Widget】CustomPaint（Flutter 官方底层画布直绘组件）：挂载 `FrameSequencePainter` 将命中的那一帧以 `BoxFit.cover` 铺满视口。
      child: CustomPaint(
        painter: FrameSequencePainter(frame: frames[frameIndex]),
        // 【Widget】SizedBox.expand（Flutter 官方撑满父容器尺寸盒）：把父容器的全部宽高传给画布铺满全屏。
        child: const SizedBox.expand(),
      ),
    );
  }
}

/// `FrameSequenceAvatarStage` 专用的单帧 `ui.Image` 直绘 `CustomPainter`。
class FrameSequencePainter extends CustomPainter {
  const FrameSequencePainter({required this.frame});

  /// 当前滚轮进度命中的已解码内存图像帧，允许为 `null` 以防异步未就绪。
  final ui.Image? frame;

  // 【注解】@override（Dart 内置注解）：覆写 `CustomPainter.paint`，调用 `paintImage` 以 `BoxFit.cover` 等比铺满画布。
  @override
  void paint(Canvas canvas, Size size) {
    final image = frame;
    if (image == null) return;
    paintImage(
      canvas: canvas,
      rect: Offset.zero & size,
      image: image,
      fit: BoxFit.cover,
    );
  }

  // 【注解】@override（Dart 内置注解）：覆写 `CustomPainter.shouldRepaint`，只在命中的图像帧变成另一张时才重绘。
  @override
  bool shouldRepaint(covariant FrameSequencePainter oldDelegate) =>
      oldDelegate.frame != frame;
}
