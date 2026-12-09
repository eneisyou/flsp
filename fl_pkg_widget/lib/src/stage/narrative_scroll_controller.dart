// =============================================================================
// 【文件定位】四阶段 3D 滚轮叙事控制器与帧循环阻尼引擎（fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 3D 舞台交互控制（stage/）。
// - 【作用与原理】
//   本文件把鼠标滚轮、触控板纵向滑动以及顶部导航栏的章节跳转点击，全部统一换算到一条连续的
//   主进度轴 `masterProgress`（范围 `0.00..3.20`）上，实现向下滚正放、向上滚精确原路倒放：
//   1. Stage 1（`0.00 -> 0.25`）：全屏居中 3D 肖像开场，继续滚动时淡出底部大标题（`introFadeProgress`）；
//   2. Stage 2（`0.25 -> 1.50`）：多关键帧 3D 环绕特写（`orbitProgress`）配合右侧无卡片 `Résumé` 时间线；
//   3. Stage 3（`1.50 -> 1.85`）：镜头拉远回中景并平滑停靠到左侧 28%（`dockProgress`）；
//   4. Stage 4（`1.85 -> 3.20`）：左侧 28% 常驻 3D 舞台，右侧 72% 杂志面板横向推进（`panelProgress`，依次展示 01–04 专栏）。
// - 【调用链路】
//   * 宿主页面 `PortfolioShellView` 在 `initState` 中调用 `attach(this)` 接入 `SingleTickerProviderStateMixin`；
//   * `PortfolioShellView.build` 用 `ListenableBuilder(listenable: _scrollController, ...)` 监听帧变化并局部重绘；
//   * 当打开项目详情或鼠标停在内部可滚动列表上时，把 `lockScroll` 设为 `true`，防止外层主轴和内层列表争抢滚轮。
// =============================================================================

import 'package:flutter/scheduler.dart';
import 'package:material_ui/material_ui.dart';

// =============================================================================
// 【作用与原理】四阶段 3D 滚轮叙事状态机与顶栏飞行打断机制（VS Code 光标置内按 Option+D 预览）
// @startuml
// skinparam shadowing false
// [*] --> Stage1_Intro : masterProgress = 0.00
// state "Stage 1 首屏待机\n[0.00 .. 0.25]" as Stage1_Intro
// state "Stage 2 环绕特写 + Résumé\n[0.25 .. 1.50]" as Stage2_Resume
// state "Stage 3 拉远停靠左侧 28%\n[1.50 .. 1.85]" as Stage3_Dock
// state "Stage 4 分屏 28%/72% 专栏 01→04\n[1.85 .. 3.20]" as Stage4_Split
// state "ScrubJumping\n顶栏点击 0.9s~2.2s 平滑飞行" as ScrubJump
// state "ScrollLocked\n详情页或内滚列表锁外轴" as Locked
// Stage1_Intro --> Stage2_Resume : 向下滚轮 (正放)
// Stage2_Resume --> Stage1_Intro : 向上滚轮 (100% 倒放)
// Stage2_Resume --> Stage3_Dock : 向下滚轮
// Stage3_Dock --> Stage2_Resume : 向上滚轮
// Stage3_Dock --> Stage4_Split : 向下滚轮
// Stage4_Split --> Stage3_Dock : 向上滚轮
// Stage1_Intro --> ScrubJump : 点击顶栏任意章节
// Stage4_Split --> ScrubJump : 点击顶栏返回开场/经历
// ScrubJump --> Stage4_Split : 到达目标进度 / 滚轮中途打断交还控制权
// Stage4_Split --> Locked : 进入 /projects/:slug 或鼠标入内滚区 (lockScroll=true)
// Locked --> Stage4_Split : 返回列表或移出内滚区 (lockScroll=false)
// @enduml
// =============================================================================

// 【分区】叙事阶段与顶栏章节枚举

/// 四个主叙事阶段的离散枚举，方便页面布局和单元测试快速判断当前所处幕次。
enum NarrativeStage {
  stage1Intro,
  stage2Resume,
  stage3DockTransition,
  stage4SplitPanel,
}

/// 顶部悬浮导航栏对应的 6 个快捷章节枚举，自带显示文案与目标进度位置。
///
/// 【对比学习】Dart 3 的增强枚举允许直接携带 `final` 字段和 `const` 构造器（与后端 Java 的 `enum ErrorCode` 写法一致），
/// 把按钮文案 `label` 和目标进度 `targetProgress` 一起收在枚举项里，免去了散落各处的 `switch` 对照表。
enum NarrativeChapter {
  intro(label: '开场', targetProgress: 0.00),
  resume(label: '经历', targetProgress: 0.62),
  projects(label: '01 项目', targetProgress: 1.90),
  skills(label: '02 技能', targetProgress: 2.35),
  contact(label: '03 邀约', targetProgress: 2.80),
  twin(label: 'AI 分身', targetProgress: 3.20);

  const NarrativeChapter({required this.label, required this.targetProgress});

  /// 顶栏胶囊按钮展示的简短中文章节名称。
  final String label;

  /// 点击该章节后，快进/倒放飞行动画到达的 `masterProgress` 目标值。
  final double targetProgress;
}

// 【分区】单轴叙事阻尼与快进跳转控制器

/// 基于 Flutter 官方 `ChangeNotifier` 和按需启停 `Ticker` 的单轴 3D 叙事控制器。
///
/// 【对比学习】为什么不用 Flutter 默认的 `ScrollController`，而自己写 `ChangeNotifier + Ticker`？
/// 1. 浏览器原生滚动条在 macOS 触控板惯性和 Windows 滚轮刻度之间手感差异很大，很难精确控制跨幕 3D 镜头阻尼；
/// 2. 本控制器内置平滑快进/倒放跳转（Animated Scrub Jump）：点击顶栏任意章节时，会按 `0.9s~2.2s` 曲线完整播完沿途每一帧，
///    而且用户一旦在飞行中途转动滚轮，就能立刻打断自动飞行并平滑接管控制权；
/// 3. 配合官方 `ListenableBuilder` 能直接以屏幕 60/120Hz 刷新率局部驱动重绘，不用引入额外的状态流。
/// 【规则级别】[架构取舍] 纯视口动画状态留在控制器内，不混入业务状态管理库。
class NarrativeScrollController extends ChangeNotifier {
  /// 创建一个单轴叙事控制器，支持通过 `initialProgress` 指定初始停留位置（用于详情直链落地或单元测试）。
  NarrativeScrollController({
    double initialProgress = 0.0,
    this.wheelSensitivity = 0.00145,
    this.lerpSpeed = 8.5,
  }) : _masterProgress = initialProgress.clamp(minProgress, maxProgress),
       _targetProgress = initialProgress.clamp(minProgress, maxProgress);

  /// 主进度轴起点（Stage 1 正脸开场）。
  static const double minProgress = 0.00;

  /// Stage 1 结束 / Stage 2 开始的进度边界。
  static const double stage1End = 0.25;

  /// Stage 2 结束 / Stage 3 停靠开始的进度边界。
  static const double stage2End = 1.50;

  /// Stage 3 停靠完成 / Stage 4 杂志横滑开始的进度边界。
  static const double stage3End = 1.85;

  /// 主进度轴终点（Stage 4 末栏 `04 AI 数字分身`）。
  static const double maxProgress = 3.20;

  /// 鼠标滚轮像素增量换算成进度增量的灵敏度系数，数值越大滚动越快。
  final double wheelSensitivity;

  /// 指数阻尼追随速率，数值越大越紧跟滚轮，数值越小越有柔和的摄影机惯性感。
  final double lerpSpeed;

  double _masterProgress;
  double _targetProgress;
  bool _lockScroll = false;

  // 顶栏点击触发的平滑快进/倒放（Animated Scrub Jump）内部时间轴状态
  bool _isScrubJumping = false;
  double _scrubStart = 0.0;
  double _scrubEnd = 0.0;
  double _scrubElapsed = 0.0;
  double _scrubDuration = 1.2;

  /// 按需启停的帧循环 `Ticker`：进度追上目标值后自动停止休眠（不占 CPU），收到滚轮或跳转指令时立刻唤醒。
  Ticker? _ticker;
  Duration? _lastTick;

  /// 当前已渲染的实时主进度值（`0.00..3.20`），已经过指数阻尼或快进曲线平滑处理。
  double get masterProgress => _masterProgress;

  /// 滚轮输入或顶栏点击设定的目标主进度值。
  double get targetProgress => _targetProgress;

  /// 外层 3D 主轴滚轮锁状态；为 `true` 时忽略滚轮输入，避免和内层详情页或聊天列表抢滚轮。
  bool get lockScroll => _lockScroll;

  /// 当前是否正处于顶栏点击触发的自动快进/倒放飞行过程中。
  bool get isScrubJumping => _isScrubJumping;

  /// 开启或关闭外层 3D 主轴滚轮锁，值改变时通知监听方同步更新 `ScrollytellingViewport.lockScroll`。
  set lockScroll(bool value) {
    if (_lockScroll == value) return;
    _lockScroll = value;
    notifyListeners();
  }

  /// Stage 1 开场标题淡出的归一化进度（`0.0` 全亮 -> `1.0` 完全淡出）。
  double get introFadeProgress => (_masterProgress / stage1End).clamp(0.0, 1.0);

  /// Stage 2 3D 环绕特写与履历时间线的归一化进度（`0.0` @ 0.25 -> `1.0` @ 1.50）。
  double get orbitProgress =>
      ((_masterProgress - stage1End) / (stage2End - stage1End)).clamp(0.0, 1.0);

  /// Stage 3 镜头拉远并停靠左 28%（移动端顶 30%）的归一化进度（`0.0` @ 1.50 -> `1.0` @ 1.85）。
  double get dockProgress =>
      ((_masterProgress - stage2End) / (stage3End - stage2End)).clamp(0.0, 1.0);

  /// Stage 4 右侧 72% 杂志面板横向平移的归一化进度（`0.0` @ 1.85 -> `1.0` @ 3.20）。
  double get panelProgress =>
      ((_masterProgress - stage3End) / (maxProgress - stage3End)).clamp(
        0.0,
        1.0,
      );

  /// 当前主进度对应的离散阶段枚举。
  NarrativeStage get currentStage {
    if (_masterProgress < stage1End) return NarrativeStage.stage1Intro;
    if (_masterProgress < stage2End) return NarrativeStage.stage2Resume;
    if (_masterProgress < stage3End) return NarrativeStage.stage3DockTransition;
    return NarrativeStage.stage4SplitPanel;
  }

  /// 当前顶部悬浮导航栏应该高亮的章节，随正放和倒放实时双向同步。
  NarrativeChapter get activeChapter {
    if (_masterProgress < stage1End) return NarrativeChapter.intro;
    if (_masterProgress < stage3End) return NarrativeChapter.resume;
    if (_masterProgress < 2.18) return NarrativeChapter.projects;
    if (_masterProgress < 2.62) return NarrativeChapter.skills;
    if (_masterProgress < 3.02) return NarrativeChapter.contact;
    return NarrativeChapter.twin;
  }

  /// 根据当前 `orbitProgress` 算出当前激活的 3D 机位预设名，与后端 `ExperienceDto.cameraPreset` 保持一致。
  String activeCameraPreset(List<String> presets) {
    if (_masterProgress < stage1End) return 'intro_front';
    if (_masterProgress >= stage2End) return 'docked_left';
    if (presets.isEmpty) return 'closeup_left';
    final index = (orbitProgress * presets.length).floor().clamp(
      0,
      presets.length - 1,
    );
    return presets[index];
  }

  /// 接入宿主 `State` 提供的 `TickerProvider`（如 `SingleTickerProviderStateMixin`）并初始化按需帧循环。
  void attach(TickerProvider vsync) {
    _ticker?.dispose();
    _lastTick = null;
    _ticker = vsync.createTicker(_onTick);
    _ensureTickerRunning();
  }

  /// 停止并销毁底层 `Ticker`，防止宿主页面销毁后继续回调导致内存泄漏。
  void detach() {
    _ticker?.stop();
    _ticker?.dispose();
    _ticker = null;
    _lastTick = null;
  }

  /// 处理鼠标滚轮或触控板纵向像素增量：`deltaY > 0` 向下正放，`deltaY < 0` 向上精确倒放。
  void handleScrollDelta(double deltaY) {
    if (_lockScroll || deltaY == 0) return;

    // 如果此时正在执行顶栏点击触发的自动快进/倒放，只要用户一动滚轮就立刻打断自动飞行，
    // 把目标位置对齐到当前画面进度，让手感第一时间回到用户手中。
    if (_isScrubJumping) {
      _isScrubJumping = false;
      _targetProgress = _masterProgress;
    }

    // 限制单帧最大滚轮增量（防止 macOS 触控板双指猛甩一次跳过整个 Stage 2）。
    final clampedDelta = deltaY.clamp(-240.0, 240.0);
    _targetProgress = (_targetProgress + clampedDelta * wheelSensitivity).clamp(
      minProgress,
      maxProgress,
    );
    _ensureTickerRunning();
  }

  /// 点击顶栏章节时启动平滑快进或倒放（Animated Scrub Jump），按跨度自适应 `0.9s~2.2s` 时长，
  /// 沿 `Curves.easeInOutCubic` 完整播完途经的每一帧 3D 画面，不生硬跳变。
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
    // 跨度越大时长越舒展：最短 0.9 秒，跨越全轴（0.00 <-> 3.20）最长 2.2 秒。
    final ratio = (distance / maxProgress).clamp(0.0, 1.0);
    _scrubDuration = 0.9 + ratio * 1.3;
    _targetProgress = clamped;

    _ensureTickerRunning();
    notifyListeners();
  }

  /// 触发顶栏指定章节的平滑快进或倒放飞行动画。
  void animateToChapter(NarrativeChapter chapter) =>
      animateToProgress(chapter.targetProgress);

  /// 立即定位到指定进度而不播放飞行动画，仅用于详情链接直达或单元测试初始化。
  void jumpToProgress(double value) {
    final clamped = value.clamp(minProgress, maxProgress);
    _isScrubJumping = false;
    _masterProgress = clamped;
    _targetProgress = clamped;
    _stopTickerIfIdle();
    notifyListeners();
  }

  /// 确定性单帧物理步进函数，既驱动真实屏幕帧回调 `_onTick`，也供单元测试按固定毫秒步长精确推进。
  void stepFrame(Duration delta) {
    // 把单帧最大时间步长限制在 `50ms`，避免切走浏览器标签页后再切回时因间隔过大导致画面瞬移。
    final dt = (delta.inMicroseconds / 1e6).clamp(0.0, 0.05);
    if (dt <= 0) return;

    var changed = false;

    if (_isScrubJumping) {
      // 模式 A：Animated Scrub Jump 缓入缓出时间轴曲线推进（快进与倒放完全对称）。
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
      // 模式 B：帧率无关的指数阻尼追随（`alpha = 1 - e^(-lerpSpeed * dt)`）。
      // 无论屏幕是 60Hz 还是 120Hz，经过同样的时间后剩余距离的衰减比例完全一致，不会因为高刷屏变快一倍。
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

  /// `e^(-x)` 的有理逼近（`1 / (1 + x/4)^4`），在每帧极小 `dt` 下误差小于 0.1%，且免去调用 `dart:math` 的指数函数。
  double _expDecay(double x) {
    if (x <= 0) return 1.0;
    if (x > 12) return 0.0;
    final denom = 1.0 + x * 0.25;
    final sq = denom * denom;
    return 1.0 / (sq * sq);
  }

  // 【注解】@override（Dart 内置注解）：覆写 `ChangeNotifier.dispose`，先停止并销毁底层 `Ticker` 再释放监听器列表。
  @override
  void dispose() {
    detach();
    super.dispose();
  }
}
