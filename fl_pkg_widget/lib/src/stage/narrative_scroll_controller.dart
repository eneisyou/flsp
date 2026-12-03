// =============================================================================
// 【L1 文件定位】四阶段 3D 滚轮叙事核心状态机与帧循环阻尼引擎（内化 `vision.md` 三、四节核心规范）
// -----------------------------------------------------------------------------
// - 职责：将鼠标滚轮/触控板纵向输入以及顶部悬浮胶囊栏的快捷跳转指令，全部统一收敛到同一条连续的
//   主进度轴 `masterProgress ∈ [0.00, 3.20]` 上，实现**向下滚正放、向上滚 100% 精确原路倒放**！
// - 四阶段进度曲线映射（1:1 对齐参考 3D 简历演示视频节奏）：
//   1) **Stage 1 (`0.00 -> 0.25`)**：全屏居中 3D 肖像开场 + 鼠标视线微动，继续滚动淡出主标题（`introFadeProgress`）；
//   2) **Stage 2 (`0.25 -> 1.50`)**：多关键帧 3D 镜头环绕特写（`orbitProgress`）+ 右侧无卡片 `Résumé` 纵滑时间线；
//   3) **Stage 3 (`1.50 -> 1.85`)**：镜头拉远回中景并平滑停靠至左侧 28%（`dockProgress`）；
//   4) **Stage 4 (`1.85 -> 3.20`)**：左 28% 常驻 3D 视窗 + 右 72% 杂志面板横滑推进（`panelProgress`：
//      `01 项目 -> 02 技能 -> 03 邀约 -> 04 AI 分身`）。
// - 上下游联动：
//   * 宿主挂载：`fl_app_client/.../PortfolioShellPage` 在 `initState` 中调用 `attach(this)` 接入页面的 `TickerProvider` 帧同步源；
//   * 监听驱动：外层用官方 `ListenableBuilder(listenable: _scrollController, ...)` 精准局部重绘 3D 舞台与横滑面板；
//   * 防冲突锁：打开 `/projects/:slug` 详情页或鼠标悬停于内层可滚动列表时设置 `lockScroll = true` 屏蔽外层主轴。
// =============================================================================

import 'package:flutter/scheduler.dart';
import 'package:material_ui/material_ui.dart';

/// 四阶段离散枚举，供页面与测试快速判断当前所处的主叙事幕次。
enum NarrativeStage {
  stage1Intro,
  stage2Resume,
  stage3DockTransition,
  stage4SplitPanel,
}

/// 【Dart 3 增强枚举（Enhanced Enum）】顶部悬浮胶囊导航栏的 6 个快捷章节与目标进度锚点。
///
/// 【语法原理】Dart 3 允许枚举携带 `final` 字段与 `const` 构造器（完全对称于后端 Java `enum ErrorCode`），
/// 把章节展示文案 `label` 与主轴目标锚点 `targetProgress` 内聚于单一枚举值中，消除散落各处的 `switch` 映射样板！
enum NarrativeChapter {
  intro(label: '开场', targetProgress: 0.00),
  resume(label: '经历', targetProgress: 0.62),
  projects(label: '01 项目', targetProgress: 1.90),
  skills(label: '02 技能', targetProgress: 2.35),
  contact(label: '03 邀约', targetProgress: 2.80),
  twin(label: 'AI 分身', targetProgress: 3.20);

  const NarrativeChapter({
    required this.label,
    required this.targetProgress,
  });

  /// 顶栏胶囊按钮展示的中文章节短标签。
  final String label;

  /// 点击该章节时 Animated Scrub Jump 飞行到达的 `masterProgress` 目标坐标。
  final double targetProgress;
}

/// 统一单轴叙事控制器（基于 Flutter 官方 `ChangeNotifier` + 按需启停 `Ticker` 帧循环引擎）。
///
/// 【架构选型：为什么用 `ChangeNotifier + Ticker` 而非普通 `ScrollController`？】[取舍]
/// 1) 浏览器原生 `ScrollController` 在 macOS 触控板惯性与 Windows 滚轮刻度间物理手感差异极大，难以精确控制跨幕 3D 阻尼；
/// 2) 本控制器内置 **Animated Scrub Jump**：点击顶栏任意章节时，以 `0.9s~2.2s` `Curves.easeInOutCubic`
///    完整快进/倒放途经的每一帧 3D 环绕、停靠与横滑过渡（绝不生硬闪切），且飞行中途一旦用户手滑滚轮即零延迟接管控制权！
/// 3) 与 Flutter 官方 `ListenableBuilder` 天然契合，无需额外引入重型状态流即可实现 60/120Hz 零延迟驱动。
class NarrativeScrollController extends ChangeNotifier {
  /// 构造单轴叙事控制器，可将初始进度直接定位至任意锚点（用于深链落地或单元测试）。
  NarrativeScrollController({
    double initialProgress = 0.0,
    this.wheelSensitivity = 0.00145,
    this.lerpSpeed = 8.5,
  }) : _masterProgress = initialProgress.clamp(minProgress, maxProgress),
       _targetProgress = initialProgress.clamp(minProgress, maxProgress);

  /// 主轴起点（Stage 1 开场正脸）。
  static const double minProgress = 0.00;

  /// Stage 1 结束 / Stage 2 起点边界。
  static const double stage1End = 0.25;

  /// Stage 2 结束 / Stage 3 停靠起点边界。
  static const double stage2End = 1.50;

  /// Stage 3 停靠完成 / Stage 4 杂志横滑起点边界。
  static const double stage3End = 1.85;

  /// 主轴终点（Stage 4 末栏 `04 AI 数字分身`）。
  static const double maxProgress = 3.20;

  /// 鼠标滚轮像素增量到进度值的灵敏度系数（越大滚动越快，越小越细腻）。
  final double wheelSensitivity;

  /// 指数阻尼追随速率（值越大越紧跟手势，越小越有沉稳的电影摄影机摇臂惯性感）。
  final double lerpSpeed;

  double _masterProgress;
  double _targetProgress;
  bool _lockScroll = false;

  // --- Animated Scrub Jump（顶栏快捷跳转平滑快进/倒放）内部时间轴状态 ---
  bool _isScrubJumping = false;
  double _scrubStart = 0.0;
  double _scrubEnd = 0.0;
  double _scrubElapsed = 0.0;
  double _scrubDuration = 1.2;

  /// 【性能核心】按需启停的帧循环 `Ticker`：当进度稳定到达目标值时自动 `stop()` 彻底休眠（0% CPU 占用），
  /// 一旦有滚轮或顶栏点击输入立即唤醒至屏幕原生刷新率（60Hz / 120Hz ProMotion）！
  Ticker? _ticker;
  Duration? _lastTick;

  /// 当前已渲染的实时主进度值 `∈ [0.00, 3.20]`（经指数阻尼或 Scrub 曲线平滑后的值）。
  double get masterProgress => _masterProgress;

  /// 用户滚轮或顶栏跳转设定的目标主进度值。
  double get targetProgress => _targetProgress;

  /// 外层 3D 主轴滚动锁状态（为 `true` 时忽略滚轮输入，防止与内层详情页/聊天列表抢夺滚轮）。
  bool get lockScroll => _lockScroll;

  /// 当前是否正处于顶栏点击触发的 Animated Scrub Jump 自动飞行过程中。
  bool get isScrubJumping => _isScrubJumping;

  /// 锁定或解锁外层 3D 主轴滚动；状态变更时通知监听者同步更新 `ScrollytellingViewport.lockScroll`。
  set lockScroll(bool value) {
    if (_lockScroll == value) return;
    _lockScroll = value;
    notifyListeners();
  }

  /// Stage 1 开场标题淡出归一化进度（`0.0` 全亮 -> `1.0` 完全淡出）。
  double get introFadeProgress =>
      (_masterProgress / stage1End).clamp(0.0, 1.0);

  /// Stage 2 3D 环绕特写与履历时间线归一化进度（`0.0` @ 0.25 -> `1.0` @ 1.50）。
  double get orbitProgress =>
      ((_masterProgress - stage1End) / (stage2End - stage1End)).clamp(0.0, 1.0);

  /// Stage 3 镜头拉远并停靠左 28%（移动端顶 30%）的归一化进度（`0.0` @ 1.50 -> `1.0` @ 1.85）。
  double get dockProgress =>
      ((_masterProgress - stage2End) / (stage3End - stage2End)).clamp(0.0, 1.0);

  /// Stage 4 右侧 72% 杂志画廊横向平移归一化进度（`0.0` @ 1.85 -> `1.0` @ 3.20）。
  double get panelProgress =>
      ((_masterProgress - stage3End) / (maxProgress - stage3End)).clamp(0.0, 1.0);

  /// 当前所处的四阶段离散幕次。
  NarrativeStage get currentStage {
    if (_masterProgress < stage1End) return NarrativeStage.stage1Intro;
    if (_masterProgress < stage2End) return NarrativeStage.stage2Resume;
    if (_masterProgress < stage3End) return NarrativeStage.stage3DockTransition;
    return NarrativeStage.stage4SplitPanel;
  }

  /// 当前应高亮的顶部悬浮胶囊栏章节（随向下正放与向上倒放实时双向同步）。
  NarrativeChapter get activeChapter {
    if (_masterProgress < stage1End) return NarrativeChapter.intro;
    if (_masterProgress < stage3End) return NarrativeChapter.resume;
    if (_masterProgress < 2.18) return NarrativeChapter.projects;
    if (_masterProgress < 2.62) return NarrativeChapter.skills;
    if (_masterProgress < 3.02) return NarrativeChapter.contact;
    return NarrativeChapter.twin;
  }

  /// 根据当前 `orbitProgress` 自动推算激活的 3D 机位预设名（无缝联动后端 `ExperienceDto.cameraPreset`）。
  String activeCameraPreset(List<String> presets) {
    if (_masterProgress < stage1End) return 'intro_front';
    if (_masterProgress >= stage2End) return 'docked_left';
    if (presets.isEmpty) return 'closeup_left';
    final index = (orbitProgress * presets.length)
        .floor()
        .clamp(0, presets.length - 1);
    return presets[index];
  }

  /// 接入宿主 `State` 提供的 `TickerProvider`（如 `SingleTickerProviderStateMixin`）并初始化按需帧循环。
  void attach(TickerProvider vsync) {
    _ticker?.dispose();
    _lastTick = null;
    _ticker = vsync.createTicker(_onTick);
    _ensureTickerRunning();
  }

  /// 解绑并销毁底层 `Ticker`，防止宿主页面销毁后发生内存泄漏。
  void detach() {
    _ticker?.stop();
    _ticker?.dispose();
    _ticker = null;
    _lastTick = null;
  }

  /// 处理原始滚轮/触控板纵向像素增量：`deltaY > 0` 向下正放，`deltaY < 0` 向上精确倒放。
  void handleScrollDelta(double deltaY) {
    if (_lockScroll || deltaY == 0) return;

    // 【核心交互手感】[规范] 若正处于顶栏 Animated Scrub Jump 自动飞行途中，
    // 用户只要一动滚轮立刻打断自动动画并将 `_targetProgress` 对齐当前帧，实现零延迟人手接管！
    if (_isScrubJumping) {
      _isScrubJumping = false;
      _targetProgress = _masterProgress;
    }

    // 【触控板防尖峰钳位】截断单帧超大增量（如 macOS 双指猛甩），防止镜头瞬间越过整个 Stage 2
    final clampedDelta = deltaY.clamp(-240.0, 240.0);
    _targetProgress = (_targetProgress + clampedDelta * wheelSensitivity)
        .clamp(minProgress, maxProgress);
    _ensureTickerRunning();
  }

  /// **Animated Scrub Jump**：点击顶栏快捷章节时，按跨度自适应 `0.9s~2.2s` 时长，
  /// 沿 `Curves.easeInOutCubic` 完整快进或倒放途经的全部 3D 动画帧，绝不生硬跳变！
  void animateToProgress(double target) {
    final clamped = target.clamp(minProgress, maxProgress);
    final distance = (clamped - _masterProgress).abs();
    if (distance < 1e-4) {
      _isScrubJumping = false;
      _targetProgress = clamped;
      return;
    }

    _isScrubJumping = true;
    _scrubStart = _masterProgress;
    _scrubEnd = clamped;
    _scrubElapsed = 0.0;
    // 【电影时长曲线】距离越长越舒展：最短 0.9s，跨越全轴（0.00 <-> 3.20）最长 2.2s
    final ratio = (distance / maxProgress).clamp(0.0, 1.0);
    _scrubDuration = 0.9 + ratio * 1.3;
    _targetProgress = clamped;

    _ensureTickerRunning();
    notifyListeners();
  }

  /// 触发顶栏指定章节的 Animated Scrub Jump 平滑飞行。
  void animateToChapter(NarrativeChapter chapter) =>
      animateToProgress(chapter.targetProgress);

  /// 瞬间定位到指定进度（仅用于浏览器深链直达如 `/projects/flsp-monorepo` 或测试初始化，不播放飞行动画）。
  void jumpToProgress(double value) {
    final clamped = value.clamp(minProgress, maxProgress);
    _isScrubJumping = false;
    _masterProgress = clamped;
    _targetProgress = clamped;
    _stopTickerIfIdle();
    notifyListeners();
  }

  /// 确定性单帧物理步进函数（同时驱动真实屏幕帧回调 `_onTick` 与单元测试毫秒级精准推进）。
  void stepFrame(Duration delta) {
    // 钳位最大单帧步长 `50ms`，防止用户切走浏览器标签页后再切回时产生巨大 `dt` 导致画面瞬移
    final dt = (delta.inMicroseconds / 1e6).clamp(0.0, 0.05);
    if (dt <= 0) return;

    var changed = false;

    if (_isScrubJumping) {
      // 模式 A：Animated Scrub Jump 缓入缓出时间轴曲线推进（快进/倒放对称）
      _scrubElapsed += dt;
      final linearT = (_scrubElapsed / _scrubDuration).clamp(0.0, 1.0);
      final curvedT = Curves.easeInOutCubic.transform(linearT);
      final next = _scrubStart + (_scrubEnd - _scrubStart) * curvedT;
      if ((next - _masterProgress).abs() > 1e-6) {
        _masterProgress = next.clamp(minProgress, maxProgress);
        changed = true;
      }
      if (linearT >= 1.0) {
        _masterProgress = _scrubEnd;
        _targetProgress = _scrubEnd;
        _isScrubJumping = false;
        changed = true;
      }
    } else {
      // 模式 B：帧率无关指数阻尼（Framerate-Independent Exponential Damping）
      // 【物理公式】`alpha = 1 - e^(-lerpSpeed * dt)`：无论在 60Hz 普通屏还是 120Hz ProMotion 高刷屏，
      // 任意时间间隔后的剩余距离衰减比例完全等价，彻底消除传统固定 `lerp(a, b, 0.1)` 的帧率依赖 Bug！
      final diff = _targetProgress - _masterProgress;
      if (diff.abs() > 1e-4) {
        final alpha = (1.0 - _expDecay(lerpSpeed * dt)).clamp(0.0, 1.0);
        _masterProgress = (_masterProgress + diff * alpha).clamp(
          minProgress,
          maxProgress,
        );
        changed = true;
      } else if (_masterProgress != _targetProgress) {
        _masterProgress = _targetProgress;
        changed = true;
      }
    }

    if (changed) {
      notifyListeners();
    }
    _stopTickerIfIdle();
  }

  void _onTick(Duration elapsed) {
    final previous = _lastTick;
    _lastTick = elapsed;
    if (previous == null) return;
    stepFrame(elapsed - previous);
  }

  void _ensureTickerRunning() {
    final ticker = _ticker;
    if (ticker != null && !ticker.isActive) {
      _lastTick = null;
      ticker.start();
    }
  }

  void _stopTickerIfIdle() {
    if (!_isScrubJumping && (_targetProgress - _masterProgress).abs() <= 1e-4) {
      _ticker?.stop();
      _lastTick = null;
    }
  }

  /// 快速零分配 `e^(-x)` 有理逼近（`1 / (1 + x/4)^4`），在每帧极小 `dt` 下误差小于 0.1% 且免除 `dart:math` exp 开销。
  double _expDecay(double x) {
    if (x <= 0) return 1.0;
    if (x > 12) return 0.0;
    final denom = 1.0 + x * 0.25;
    final sq = denom * denom;
    return 1.0 / (sq * sq);
  }

  // 【注解】@override：覆写 `ChangeNotifier.dispose`，先销毁底层 `Ticker` 再释放观察者链表，杜绝内存泄漏。
  @override
  void dispose() {
    detach();
    super.dispose();
  }
}
