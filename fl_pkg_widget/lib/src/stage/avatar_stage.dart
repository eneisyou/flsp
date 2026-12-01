// =============================================================================
// 【L1 文件定位】双引擎解耦 3D 叙事舞台核心抽象与内置渲染实现（完整内化 `vision.md` 五节架构）
// -----------------------------------------------------------------------------
// - 架构解耦核心（策略模式 `AvatarStageRenderer` + 不可变状态快照 `AvatarStageState`）：
//   外层宿主页面（`fl_app_client/.../PortfolioShellPage`）只向舞台传递引擎无关的只读快照
//   `AvatarStageState`，从而可在以下 3 套底层渲染引擎间一行代码热插拔，页面布局与滚轮逻辑零改动：
//   1) `InteractiveStylizedAvatarStage`（当前默认内置）：7 层电影级 Canvas 矢量 3D 视差引擎，
//      支持黑·青·橙流光背景、双散景氛围光、实时鼠标眼神/头部微动追踪、Stage 2 多机位特写环绕、
//      Stage 3 拉远停靠左 28%（或移动端顶 30%）、AI 说话声波光环与零分配电影胶片颗粒；
//   2) 未来 `FlutterSceneAvatarStage`：接入官方 `flutter_scene`（WebGL2 / Impeller）实时渲染 `.glb` 3D 模型；
//   3) `FrameSequenceAvatarStage`（已内置适配器）：预加载 Blender 离线 `.webp` 序列帧引擎，
//      彻底规避 `<video>` 帧间压缩（GOP/I-Frame）倒放卡顿，60fps O(1) 正倒放零闪烁！
// - 上下游联动：
//   * 进度源：`NarrativeScrollController` 输出的 `orbitProgress` / `dockProgress` / `cameraPreset`；
//   * 交互源：`ScrollytellingViewport` 通过底层 `Listener` 捕获桌面滚轮信号，通过 `MouseRegion` 归一化指针向量；
//   * AI 联动：`TwinChatBloc` 生成回答时传入 `isSpeaking = true`，即时唤醒人物口型律动与青橙声波光环。
// =============================================================================

import 'dart:math' as math;
import 'dart:ui' as ui;

import 'package:flutter/gestures.dart';
import 'package:material_ui/material_ui.dart';

import '../theme/flsp_theme.dart';

/// 引擎无关的不可变 3D 舞台单帧状态快照（用于隔离业务逻辑与具体图形渲染引擎）。
///
/// - 为什么单独抽成不可变值对象并覆写 `==` / `hashCode`？
///   [性能关键] `_StylizedAvatarStagePainter.shouldRepaint` 可通过 `oldDelegate.state != state`
///   做精准脏检查，避免外层无关 Widget 重建时白白重绘整张高复杂度 3D Canvas！
// 【注解】@immutable（来自 Flutter foundation / `package:meta`）：
//   【原理】在静态分析期强制本快照类全部字段为 `final` 不可变；
//   【价值】1) 保障多线程/异步帧渲染期间状态快照不会被中途篡改；2) 支持 `const AvatarStageState(...)`
//          编译期常量构造，与 Flutter `const` Widget 树及 `shouldRepaint` 值比较完美契合。
//   【性质】[Flutter 状态快照最佳实践]
@immutable
// 【Dart 3 修饰符 · `final class`】封闭值对象继承链，防止下游派生破坏 `==` 对称性与快照契约。
final class AvatarStageState {
  /// 构造单帧 3D 舞台状态快照（支持 `const` 构造）。
  const AvatarStageState({
    required this.orbitProgress,
    required this.dockProgress,
    this.cameraPreset = 'intro_front',
    this.pointerOffset = Offset.zero,
    this.isSpeaking = false,
  });

  /// Stage 2 环绕特写归一化进度：`0.0`（正脸开场）-> `1.0`（完成多关键帧侧颜环绕）。
  final double orbitProgress;

  /// Stage 3 拉远停靠归一化进度：`0.0`（全屏居中舞台）-> `1.0`（拉远回中景并停靠至左 28% / 移动顶 30%）。
  final double dockProgress;

  /// 当前激活的 3D 机位预设提示名（如 `intro_front` / `closeup_left` / `closeup_right` / `closeup_upward` / `docked_left`），
  /// 供未来 `.glb` 3D 相机动画器直接读取切换关键帧。
  final String cameraPreset;

  /// 归一化屏幕指针偏移向量 `dx, dy ∈ [-1.0, 1.0]`（原点位于视口正中），驱动实时眼神与头部微动追踪。
  final Offset pointerOffset;

  /// 当 `04 AI 数字分身` 正在思考或流式输出回复时为 `true`，唤醒嘴部声波律动与全息脉冲光环。
  final bool isSpeaking;

  /// 不可变局部拷贝工厂：仅替换需要更新的字段，保持单向不可变数据流。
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

  // 【注解】@override（Dart 核心内置注解）：
  //   【原理】编译期校验签名严格覆写 `Object.==`，避免拼写失误静默失效；
  //   【作用】提供按字段值相等判断，支撑 `CustomPainter.shouldRepaint` 精准跳过无变化帧。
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

  // 【注解】@override：覆写 `Object.hashCode`，与 `==` 保持哈希契约一致（使用 Dart 3 `Object.hash`）。
  @override
  int get hashCode => Object.hash(
    orbitProgress,
    dockProgress,
    cameraPreset,
    pointerOffset,
    isSpeaking,
  );
}

/// 【双引擎解耦适配器接口 · Dart 3 `abstract interface class`】
///
/// - 语法原理：`abstract interface class` 是 Dart 3.0 新增的纯粹接口修饰符（1:1 对标 Java `interface`）：
///   允许任意渲染引擎通过 `implements AvatarStageRenderer` 实现契约，但禁止外部 `extends` 继承，
///   确保策略模式抽象边界绝对干净，无隐藏基类状态泄漏！
/// - 扩展方式：接入 `flutter_scene` 时只需新建 `class FlutterSceneAvatarStage implements AvatarStageRenderer`
///   并实现 [buildStage]，在 `PortfolioShellPage` 替换一行实例化代码即可无缝升级真 3D `.glb` 渲染。
abstract interface class AvatarStageRenderer {
  /// 将当前帧只读状态快照 [state] 渲染为对应的舞台 Widget 子树。
  Widget buildStage(BuildContext context, AvatarStageState state);
}

/// 【Widget】`ScrollytellingViewport`（自定义全屏滚轮捕获与归一化指针追踪外壳）
///
/// - 为什么桌面端滚轮捕获必须用底层 `Listener` 而不是 `GestureDetector`？
///   【原理 / Flutter Web 必知要点】[强制]
///   `GestureDetector` 只参与点击/拖拽/缩放等手势竞技场（Gesture Arena），**完全不暴露鼠标滚轮信号**！
///   只有底层原始指针监听器 `Listener.onPointerSignal` 才能拦截浏览器派发的 `PointerScrollEvent`
///   并读取纵向滚轮像素增量 `scrollDelta.dy`！
/// - 协同设计：内层叠加 `MouseRegion(opaque: false)`，在完全不阻断按钮点击的前提下把屏幕指针坐标
///   实时归一化为 `[-1.0, 1.0]` 向量，驱动 3D 人物瞳孔与头部微动跟随访客视线。
class ScrollytellingViewport extends StatelessWidget {
  const ScrollytellingViewport({
    super.key,
    required this.onScrollDelta,
    required this.child,
    this.onPointerNormalized,
    this.lockScroll = false,
  });

  /// 原始滚轮/触控板纵向增量回调（正值向下正放，负值向上倒放）。
  final ValueChanged<double> onScrollDelta;

  /// 归一化视口坐标 `Offset(nx, ny) ∈ [-1.0, 1.0]²` 悬停回调（用于驱动眼神追踪）。
  final ValueChanged<Offset>? onPointerNormalized;

  /// 防冲突滚动锁：当用户正在滚动项目详情页、留言列表或 AI 聊天区时设为 `true`，主动放行不劫持主轴。
  final bool lockScroll;

  /// 被全屏事件壳包裹的完整页面内容树。
  final Widget child;

  // 【注解】@override：覆写 `StatelessWidget.build`，组装 `Listener` 滚轮拦截与 `MouseRegion` 视线追踪双外壳。
  @override
  Widget build(BuildContext context) {
    // 【Widget】Listener（官方底层原始指针事件监听器）：
    //   【作用/原理】绕过高级手势竞技场直接监听底层硬件指针信号（`onPointerSignal`），
    //               设置 `HitTestBehavior.translucent` 确保在监听滚轮的同时，所有点击事件照常穿透给子按钮！
    //   【对比取舍】唯一能捕获 Web/桌面 `PointerScrollEvent` 的官方 Widget，`GestureDetector` 无法替代。[强制]
    return Listener(
      behavior: HitTestBehavior.translucent,
      onPointerSignal: (signal) {
        if (lockScroll) return;
        if (signal is PointerScrollEvent) {
          onScrollDelta(signal.scrollDelta.dy);
        }
      },
      // 【Widget】child（滚轮监听壳内部的全局鼠标追踪层）：不拦截点击，仅旁路采样指针坐标。
      // 【Widget】MouseRegion（官方桌面指针悬停感知器）：
      //   【原理】`opaque: false` 允许悬停事件继续向下透传给子按钮自己的 `MouseRegion`（否则顶栏和卡片悬停会失效！）。[强制]
      child: MouseRegion(
        opaque: false,
        onHover: onPointerNormalized == null
            ? null
            : (event) {
                // 【Widget】MediaQuery.sizeOf：精准读取视口宽高用于坐标归一化（零多余重建订阅）。
                final size = MediaQuery.sizeOf(context);
                if (size.width <= 0 || size.height <= 0) return;
                // 【坐标归一化公式】将 `[0, width]` 线性映射至 `[-1.0, +1.0]`，使屏幕中心严格对应 `(0, 0)`
                final nx = ((event.position.dx / size.width) * 2.0 - 1.0)
                    .clamp(-1.0, 1.0);
                final ny = ((event.position.dy / size.height) * 2.0 - 1.0)
                    .clamp(-1.0, 1.0);
                onPointerNormalized!(Offset(nx, ny));
              },
        // 【Widget】child（受滚轮与指针追踪壳包裹的完整叙事页面）：原样透传布局约束。
        child: child,
      ),
    );
  }
}

/// 【双引擎内置方案 A】开箱即用的电影感矢量 3D 视差人物与全息轨道舞台引擎。
///
/// - 完整视觉特性（1:1 对齐 `vision.md` 规范）：
///   * 黑曜石 ↔ 深海松石青 ↔ 暖日落橙流动电影背景 + 双动态散景光斑；
///   * 实时鼠标瞳孔追踪与头部微动（`pointerOffset`）；
///   * Stage 2 多关键帧近景放大（`1.0 -> 1.44`）与左右侧颜环绕偏航（`orbitProgress`）；
///   * Stage 3 拉远回中景并平滑停靠至左 28%（或移动端顶 30%）（`dockProgress`）；
///   * AI 分身发言时的青->橙高频脉冲光环与口型律动（`isSpeaking`）；
///   * 零内存分配确定性电影胶片细颗粒叠层。
class InteractiveStylizedAvatarStage implements AvatarStageRenderer {
  const InteractiveStylizedAvatarStage({
    this.compactMobileDock = false,
  });

  /// 当为 `true`（移动端 `<768px` Stage 4）时，将人物停靠至顶部居中 30% 视窗，而非桌面端左侧 28%。
  final bool compactMobileDock;

  // 【注解】@override：实现策略接口 `AvatarStageRenderer.buildStage`，委托私有有状态画布驱动持续环境呼吸动画。
  @override
  Widget buildStage(BuildContext context, AvatarStageState state) {
    // 【Widget】_InteractiveStylizedAvatarCanvas（私有内置 Canvas 舞台宿主）：托管 8 秒循环呼吸动画控制器。
    return _InteractiveStylizedAvatarCanvas(
      state: state,
      compactMobileDock: compactMobileDock,
    );
  }
}

/// 【Widget】`_InteractiveStylizedAvatarCanvas`（私有 3D 舞台呼吸动画宿主）
///
/// - 职责：即使访客不滚动鼠标，也通过 8 秒周期无限循环的 `_ambientController` 维持背景散景呼吸、
///   人物自然微浮、全息卫星公转与 AI 说话脉冲律动，让整个舞台始终“活着”。
class _InteractiveStylizedAvatarCanvas extends StatefulWidget {
  const _InteractiveStylizedAvatarCanvas({
    required this.state,
    required this.compactMobileDock,
  });

  final AvatarStageState state;
  final bool compactMobileDock;

  // 【注解】@override：覆写 `StatefulWidget.createState`，创建持有环境呼吸 Ticker 的私有 State。
  @override
  State<_InteractiveStylizedAvatarCanvas> createState() =>
      _InteractiveStylizedAvatarCanvasState();
}

// 【Mixin 说明】混入 `SingleTickerProviderStateMixin` 为 `_ambientController` 提供垂直同步信号，
// 切走浏览器标签页时自动休眠暂停渲染，节省电量与 GPU 资源。
class _InteractiveStylizedAvatarCanvasState
    extends State<_InteractiveStylizedAvatarCanvas>
    with SingleTickerProviderStateMixin {
  late final AnimationController _ambientController;

  // 【注解】@override：覆写 `State.initState`，启动 8 秒周期无限循环的环境呼吸相位（`0.0 -> 1.0`）。
  @override
  void initState() {
    super.initState();
    _ambientController = AnimationController(
      vsync: this,
      duration: const Duration(seconds: 8),
    )..repeat();
  }

  // 【注解】@override：覆写 `State.dispose`，释放环境动画控制器防止 Ticker 泄漏。
  @override
  void dispose() {
    _ambientController.dispose();
    super.dispose();
  }

  // 【注解】@override：覆写 `State.build`，隔离独立光栅层并每帧驱动 7 层 `CustomPaint` 渲染。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】RepaintBoundary（官方独立 GPU 合成层边界）：
    //   【作用/原理】本舞台每秒以 60/120Hz 持续呼吸重绘；用 `RepaintBoundary` 将其彻底隔离到独立图层，
    //               防止舞台每帧重绘波及上层的悬浮胶囊顶栏、时间线文字与右侧杂志画廊！[强制]
    return RepaintBoundary(
      // 【Widget】child（受光栅边界隔离的高频动画画布）：仅在独立图层内刷新。
      // 【Widget】AnimatedBuilder（官方动画监听局部重建器，等价于 `ListenableBuilder`）：
      //   【作用/原理】监听 `_ambientController` 的每帧相位推进，只局部重建内部轻量 `CustomPaint` 描述对象，
      //               不触发外层页面或兄弟组件 rebuild。[规范]
      child: AnimatedBuilder(
        animation: _ambientController,
        builder: (context, _) {
          // 【Widget】CustomPaint（官方底层 Skia/Impeller Canvas 直绘组件）：
          //   【作用/原理】直接把绘制控制权交给 `_StylizedAvatarStagePainter.paint(canvas, size)`，
          //               用极低开销的一次性路径与着色器命令画出 7 层电影级光影与 3D 视差人物！
          //   【对比取舍】相比拼装几十个 `Stack + Positioned + Container` 模拟几何图形，单画布 `CustomPaint`
          //               彻底免除多节点 Layout 与图层合成开销，在 Flutter Web 上稳锁 60fps。[取舍]
          return CustomPaint(
            painter: _StylizedAvatarStagePainter(
              tokens: tokens,
              state: widget.state,
              ambientPhase: _ambientController.value,
              compactMobileDock: widget.compactMobileDock,
            ),
            // 【Widget】child（撑满父级可用视口的零绘空占位）：
            // 【Widget】SizedBox.expand（官方撑满约束盒）：强制让 `CustomPaint` 获得父级最大宽高作为 `size`，
            //   否则无子节点时 `CustomPaint` 默认尺寸为 `Size.zero` 什么都画不出来！[强制]
            child: const SizedBox.expand(),
          );
        },
      ),
    );
  }
}

/// 7 层电影级黑·青·橙 3D 视差舞台核心 `CustomPainter` 绘制引擎。
///
/// 【逐层渲染管线（Painter's Algorithm 画家算法，由远及近叠绘）】
/// - Layer 1：全屏黑曜石 -> 深海青 -> 暖日落橙五色流动线性渐变背板；
/// - Layer 2：双动态大气径向散景光斑（左中荧光青呼吸光 + 右下暖橙背光，随 `dock` 与 `isSpeaking` 漂移增强）；
/// - Layer 3：4 阶段摄影机数学解算（桌面左 28% / 移动顶 30% 锚点、近景正弦放大、多关键帧偏航/俯仰角）；
/// - Layer 4：人物背后的倾斜双层全息轨道环 + 公转发光卫星节点（强化 3D 纵深与旋转空间感）；
/// - Layer 5：2.5D 球面视差风格化半身像（呼吸光晕 -> 科技夹克与双色轮廓光 -> 颈部 -> 反向视差双耳
///           -> 电影冷暖双面光头部与轮廓光 -> 贝塞尔发型与流光高光 -> 透视压扁双眼与鼠标瞳孔追踪
///           -> 开发者极简眼镜 -> 鼻梁 -> 说话声波口型/呼吸微笑）；
/// - Layer 6：Stage 2 右侧暗青渐晕护眼遮罩（确保无卡片 `Résumé` 暖白文字始终保持 AA+ 高可读性）；
/// - Layer 7：基于 LCG 伪随机数的零分配确定性电影胶片细颗粒纹理。
class _StylizedAvatarStagePainter extends CustomPainter {
  const _StylizedAvatarStagePainter({
    required this.tokens,
    required this.state,
    required this.ambientPhase,
    required this.compactMobileDock,
  });

  final FlspThemeTokens tokens;
  final AvatarStageState state;

  /// 8 秒周期环境动画归一化相位 `∈ [0.0, 1.0)`。
  final double ambientPhase;
  final bool compactMobileDock;

  // 【注解】@override：覆写 `CustomPainter.paint`，按画家算法由背景至前景依次执行 7 层 Canvas 绘制指令。
  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    final orbit = state.orbitProgress.clamp(0.0, 1.0);
    // 对 Stage 3 停靠进度施加 `easeInOutCubic` 缓动，使镜头拉远与平移动作如电影滑轨般起止柔和
    final dock = Curves.easeInOutCubic.transform(
      state.dockProgress.clamp(0.0, 1.0),
    );
    // 1 周期/8秒 柔和正弦呼吸波 ∈ [-1.0, +1.0]
    final breathe = math.sin(ambientPhase * math.pi * 2.0);
    // AI 发言时触发 8 周期/8秒（1Hz）高频声波脉冲 ∈ [0.10, 1.0]，静默时严格为 0.0
    final speakingPulse = state.isSpeaking
        ? (0.55 + 0.45 * math.sin(ambientPhase * math.pi * 16.0))
        : 0.0;

    // =========================================================================
    // Layer 1：电影感 黑曜石 -> 深海松石青 -> 暖日落橙 五色流动底板
    // =========================================================================
    final bgPaint = Paint()..shader = tokens.stageGradient.createShader(rect);
    canvas.drawRect(rect, bgPaint);

    // =========================================================================
    // Layer 2：双动态大气径向散景氛围光（左中青光 + 右下暖橙背光）
    // 【原理】光心随 `dock` 左移保持紧跟停靠后的人物，随 `breathe` 微漂，并在 AI 发言时提升透明度脉冲！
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
    // Layer 3：四阶段 3D 摄影机锚点、景别缩放与多关键帧偏航/俯仰（Yaw/Pitch）解算
    // =========================================================================
    // 水平锚点轨迹：
    // - 桌面端：Stage 1 正中 (50%) -> Stage 2 让出右侧时间线移至偏左 (33%) -> Stage 3/4 精准停靠左 28% 视窗中心 (14.5%)
    // - 移动端：始终保持水平居中 (50%)
    final anchorX = compactMobileDock
        ? ui.lerpDouble(size.width * 0.50, size.width * 0.50, dock)!
        : ui.lerpDouble(
            ui.lerpDouble(size.width * 0.50, size.width * 0.33, orbit)!,
            size.width * 0.145,
            dock,
          )!;
    // 垂直锚点轨迹：
    // - 桌面端：微幅上下调整，最终稳居中偏下 (52%) 避开顶部悬浮栏
    // - 移动端：Stage 3/4 上提至顶 30% 视窗中心 (18%)，为下方 70% 内容抽屉让路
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

    // 基准头部半径取视口短边的 20%，天然适配横屏、竖屏与超宽屏比例
    final baseRadius = math.min(size.width, size.height) * 0.20;
    // 景别缩放曲线：Stage 1 中景 (1.0) -> Stage 2 正弦拱形推进至特写峰值 (~1.44) -> Stage 3/4 拉远为停靠中景 (0.84 / 移动 0.52)
    final closeupScale = 1.0 + math.sin(orbit * math.pi * 0.85) * 0.44;
    final scale = ui.lerpDouble(
      closeupScale,
      compactMobileDock ? 0.52 : 0.84,
      dock,
    )!;

    // 多关键帧偏航角（Yaw，负值朝左、正值朝右）：
    // Stage 2 环绕期间适当衰减鼠标干扰权重（`pointerInfluence` 降至 0.55），让主镜头环绕保持电影稳定感；
    // Stage 4 停靠左 28% 时默认偏向右侧 `+0.26` 望向右侧 72% 杂志面板，产生“数字分身注视内容”的巧妙构图！
    final orbitYaw = _evaluateOrbitYaw(orbit);
    final pointerInfluence = 1.0 - orbit * 0.45;
    final yaw = ui.lerpDouble(
      orbitYaw + state.pointerOffset.dx * 0.28 * pointerInfluence,
      0.26 + state.pointerOffset.dx * 0.14,
      dock,
    )!;
    // 俯仰角（Pitch，正值低头、负值抬头）：融合环绕轻点头、鼠标垂直追踪与 AI 说话微点头律动
    final pitch = ui.lerpDouble(
      math.sin(orbit * math.pi * 1.5) * 0.12 +
          state.pointerOffset.dy * 0.18 * pointerInfluence,
      state.pointerOffset.dy * 0.10 + (state.isSpeaking ? breathe * 0.04 : 0.0),
      dock,
    )!;

    // 将 ±4px 轻缓呼吸浮动叠加到最终头像中心坐标
    final center = Offset(anchorX, anchorY + breathe * 4.0);
    final headRadius = baseRadius * scale;

    // =========================================================================
    // Layer 4：人物背后双层倾斜全息轨道环（强化 3D 空间深度与旋转参照物）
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
    // Layer 5：2.5D 视差风格化人物半身像（肩颈、冷暖电影光头部、发型、追焦双眼、眼镜与口型）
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
    // Layer 6：Stage 2 右侧暗青渐晕护眼遮罩（仅在 orbit>0 且尚未停靠时线性显现）
    // 【作用】为无卡片悬浮 `Résumé` 暖白文字压暗局部高光背景，确保任何屏宽下均满足 WCAG AA+ 对比度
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
    // Layer 7：轻量级确定性电影胶片细颗粒纹理（赋予纯矢量画布胶片呼吸质感）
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
      ..color = tokens.accentCyan.withValues(alpha: 0.24 + speakingPulse * 0.25);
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

  /// 绘制 Layer 5 2.5D 球面视差风格化人物半身像（从背景光晕到前景五官按深度顺序叠绘）。
  ///
  /// 【2.5D 伪三维视差数学原理】
  /// 将人脸近似为半径 `r` 的球面：不同深度（Z 轴）的部位乘以不同的水平视差系数 `featureShiftX = yaw * r * 0.42`：
  /// - 位于后方的颈部/双耳乘以较小或反向系数（`0.12~0.15`，且背侧耳朵水平宽度按 `1 ± yaw` 透视收窄）；
  /// - 位于正面的双眼乘以 `1.0`；
  /// - 凸出于面部的鼻尖乘以更大系数 `1.08~1.24`；
  /// 由此在纯 2D Canvas 上呈现出极其逼真的立体转头透视深度！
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
        const <Color>[
          Color(0xFF0E2A33),
          Color(0xFF143C47),
          Color(0xFF28211C),
        ],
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
        const <Color>[
          Color(0xFF0E232B),
          Color(0xFF1A3A44),
          Color(0xFF4A3122),
        ],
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
        center: Offset(headCenter.dx + featureShiftX * 0.18, headRect.top + r * 0.16),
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
    final leftEyeCenter = Offset(headCenter.dx - eyeSpacing + featureShiftX, eyeY);
    final rightEyeCenter = Offset(headCenter.dx + eyeSpacing + featureShiftX, eyeY);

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
        Rect.fromCenter(center: leftEyeCenter, width: r * 0.46, height: r * 0.34),
        Radius.circular(r * 0.11),
      ),
      glassesPaint,
    );
    canvas.drawRRect(
      RRect.fromRectAndRadius(
        Rect.fromCenter(center: rightEyeCenter, width: r * 0.46, height: r * 0.34),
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
      ..moveTo(
        headCenter.dx + featureShiftX * 1.08,
        eyeY + r * 0.05,
      )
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
        Rect.fromCenter(
          center: mouthCenter,
          width: r * 0.42,
          height: r * 0.22,
        ),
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
      Rect.fromCenter(center: Offset.zero, width: radius * 2.1, height: radius * 1.75),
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

  /// 绘制 Layer 7 零额外堆分配的确定性电影胶片细颗粒纹理。
  ///
  /// 【算法与性能亮点】
  /// 1) 使用固定初始种子 `1337` 的线性同余伪随机数生成器（LCG：`seed = (seed * 1103515245 + 12345) & 0x7fffffff`），
  ///    确保每帧颗粒分布空间稳定不闪烁，且完全不依赖 `math.Random()` 分配对象；
  /// 2) 循环外仅创建两个复用 `Paint`（极淡亮粒 + 极淡暗粒），以 `46px` 步距铺设稀疏颗粒，渲染耗时 < 0.2ms！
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

  // 【注解】@override：覆写 `CustomPainter.shouldRepaint`，仅当舞台快照、环境呼吸相位或移动端停靠模式变化时才重绘。
  @override
  bool shouldRepaint(covariant _StylizedAvatarStagePainter oldDelegate) {
    return oldDelegate.state != state ||
        oldDelegate.ambientPhase != ambientPhase ||
        oldDelegate.compactMobileDock != compactMobileDock;
  }
}

/// 【双引擎对照方案 B】零解码延迟的 Blender `.webp` 预加载序列帧渲染引擎。
///
/// - 为什么 Apple 官网等顶级 3D 滚轮叙事页面在离线渲染路径下采用「序列帧」而非 `<video>` 标签？
///   【原理 / 音视频编解码底层真相】[取舍]
///   MP4/WebM 视频依赖帧间预测压缩（GOP / I-Frame + P/B-Frame），用户向下正放尚可顺序解码，
///   但一旦**向上倒放滚轮**或顶栏快速回退，解码器必须频繁跳回前一个关键帧（I-Frame）重解整段 GOP，
///   极易引发严重掉帧与黑屏闪烁！而把 Blender 导出的 120~180 张轻量 `.webp` 预解码为内存 `List<ui.Image>` 后，
///   经 `CustomPaint` 按进度做 `O(1)` 数组下标直绘，正放、倒放与 Animated Scrub Jump 均稳锁 60fps 零闪烁！
/// - 优雅降级设计：当资产目录尚未放入序列帧（`frames.isEmpty`）时，自动无缝回退至 [fallback] 矢量引擎。
class FrameSequenceAvatarStage implements AvatarStageRenderer {
  const FrameSequenceAvatarStage({
    required this.frames,
    this.fallback = const InteractiveStylizedAvatarStage(),
  });

  /// 预解码驻留内存的 `ui.Image` 序列帧列表（按时间轴由第 0 帧至末帧排序）。
  final List<ui.Image> frames;

  /// 当 `frames` 为空时的自动降级渲染引擎（默认无缝回退到 [InteractiveStylizedAvatarStage]）。
  final AvatarStageRenderer fallback;

  // 【注解】@override：实现策略接口 `AvatarStageRenderer.buildStage`，将进度轴 `O(1)` 映射到对应 `ui.Image` 帧。
  @override
  Widget buildStage(BuildContext context, AvatarStageState state) {
    if (frames.isEmpty) {
      return fallback.buildStage(context, state);
    }
    // 组合 Stage 2 环绕权重（78%）与 Stage 3 停靠权重（22%）为连续归一化序列帧索引
    final normalized =
        (state.orbitProgress * 0.78 + state.dockProgress * 0.22).clamp(0.0, 1.0);
    final frameIndex = (normalized * (frames.length - 1)).round();
    // 【Widget】RepaintBoundary：隔离全屏位图序列帧绘制层，避免触发上层 UI 叠层重绘。
    return RepaintBoundary(
      // 【Widget】child（受合成边界隔离的单帧位图直绘画布）：每帧仅做单次 GPU 纹理贴图。
      // 【Widget】CustomPaint：挂载 [FrameSequencePainter] 将命中帧以 `BoxFit.cover` 铺满视口。
      child: CustomPaint(
        painter: FrameSequencePainter(frame: frames[frameIndex]),
        // 【Widget】child（强制撑满父级视口约束）：确保 `FrameSequencePainter.paint` 拿到完整屏幕尺寸。
        // 【Widget】SizedBox.expand：零绘制开销撑满约束盒。
        child: const SizedBox.expand(),
      ),
    );
  }
}

/// [FrameSequenceAvatarStage] 底层专用的极简高性能单帧 `ui.Image` 直绘 `CustomPainter`。
class FrameSequencePainter extends CustomPainter {
  const FrameSequencePainter({required this.frame});

  /// 当前滚轮进度命中的已解码内存纹理帧（可空以防御极端异步未就绪场景）。
  final ui.Image? frame;

  // 【注解】@override：覆写 `CustomPainter.paint`，调用 Flutter 官方 `paintImage` 以 `BoxFit.cover` 零变形满屏铺绘当前帧。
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

  // 【注解】@override：覆写 `CustomPainter.shouldRepaint`，仅当帧指针切换为另一张 `ui.Image` 时才触发重绘，同帧零重复提交 GPU！
  @override
  bool shouldRepaint(covariant FrameSequencePainter oldDelegate) =>
      oldDelegate.frame != frame;
}
