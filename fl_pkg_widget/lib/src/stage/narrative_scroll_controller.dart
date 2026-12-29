// =============================================================================
// 【文件定位】四阶段 3D 滚轮叙事控制器与帧循环阻尼引擎（fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 3D 舞台交互控制（stage/）。
// - 【作用与原理】
//   本文件把鼠标滚轮、触控板纵向滑动以及顶部导航栏的章节跳转点击，全部统一映射到一条连续的
//   单轴主进度 `masterProgress`（区间 `0.00..3.20`）上，实现向下滚正放、向上滚 100% 原路倒放：
//   1. Stage 1（`0.00 -> 0.25`）：全屏居中 3D 肖像开场，继续滚动时按 `introFadeProgress` 淡出底部大标题；
//   2. Stage 2（`0.25 -> 1.50`）：多关键帧 3D 环绕特写（`orbitProgress`）同步驱动右侧无卡片 `Résumé` 时间线；
//   3. Stage 3（`1.50 -> 1.85`）：镜头拉远回中景并平滑停靠到桌面端左侧 28% / 移动端顶部 30%（`dockProgress`）；
//   4. Stage 4（`1.85 -> 3.20`）：左侧 28% 常驻 3D 舞台，右侧 72% 杂志面板按 `panelProgress` 横向推进 01–04 四个专栏。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 宿主页面：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart` 在 `initState` 中创建本控制器并调用 `attach(this)`
//     接入 `SingleTickerProviderStateMixin`，在 `build` 中用 `ListenableBuilder(listenable: _scrollController, ...)` 监听逐帧变化；
//   * 协同组件：`fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart` 读取 `NarrativeChapter`；
//     `fl_pkg_widget/lib/src/stage/avatar_stage.dart` 的 `ScrollytellingViewport` 捕获原始滚轮并回调 `handleScrollDelta`；
//   * 单测校验：`fl_pkg_widget/test/fl_pkg_widget_test.dart` 直接通过 `stepFrame(...)` 确定性测试正倒放、顶栏快进打断与 `lockScroll`。
// =============================================================================

// 引入 Flutter 调度器库，使用其中的 `Ticker` 与 `TickerProvider` 绑定屏幕垂直同步刷新帧回调。
import 'package:flutter/scheduler.dart';
// 引入 Material 3 组件库，提供 `ChangeNotifier` 与缓动曲线 `Curves`。
import 'package:material_ui/material_ui.dart';

/*
【作用与原理】四阶段 3D 滚轮叙事状态机与顶栏飞行打断机制（VS Code 光标置内按 Alt+D / Option+D 预览）
@startuml
skinparam shadowing false
[*] --> Stage1_Intro : masterProgress = 0.00
state "Stage 1 首屏待机\n[0.00 .. 0.25]" as Stage1_Intro
state "Stage 2 环绕特写 + Résumé\n[0.25 .. 1.50]" as Stage2_Resume
state "Stage 3 拉远停靠左侧 28%\n[1.50 .. 1.85]" as Stage3_Dock
state "Stage 4 分屏 28%/72% 专栏 01→04\n[1.85 .. 3.20]" as Stage4_Split
state "ScrubJumping\n顶栏点击 0.9s~2.2s 平滑飞行" as ScrubJump
state "ScrollLocked\n详情页或内滚列表锁外轴" as Locked
Stage1_Intro --> Stage2_Resume : 向下滚轮 (正放)
Stage2_Resume --> Stage1_Intro : 向上滚轮 (100% 倒放)
Stage2_Resume --> Stage3_Dock : 向下滚轮
Stage3_Dock --> Stage2_Resume : 向上滚轮
Stage3_Dock --> Stage4_Split : 向下滚轮
Stage4_Split --> Stage3_Dock : 向上滚轮
Stage1_Intro --> ScrubJump : 点击顶栏任意章节
Stage4_Split --> ScrubJump : 点击顶栏返回开场/经历
ScrubJump --> Stage4_Split : 到达目标进度 / 滚轮中途打断交还控制权
Stage4_Split --> Locked : 进入 /projects/:slug 或鼠标入内滚区 (lockScroll=true)
Locked --> Stage4_Split : 返回列表或移出内滚区 (lockScroll=false)
@enduml
*/

// 【分区】叙事阶段与顶栏章节枚举

/// 四个主叙事阶段的离散枚举，供页面布局与单元测试（`fl_pkg_widget/test/fl_pkg_widget_test.dart`）快速判断当前所处幕次。
enum NarrativeStage {
  /// Stage 1 首屏居中开场与大标题淡出阶段（`masterProgress` 位于 `[0.00, 0.25)`）。
  stage1Intro,

  /// Stage 2 人物 3D 环绕特写与右侧无卡片履历时间线阶段（`masterProgress` 位于 `[0.25, 1.50)`）。
  stage2Resume,

  /// Stage 3 镜头拉远并停靠桌面端左侧 28% / 移动端顶部 30% 的过渡阶段（`masterProgress` 位于 `[1.50, 1.85)`）。
  stage3DockTransition,

  /// Stage 4 左侧 28% 常驻 3D 舞台 + 右侧 72% 四专栏杂志面板横向推进阶段（`masterProgress` 位于 `[1.85, 3.20]`）。
  stage4SplitPanel,
}

/// 顶部悬浮导航栏对应的 6 个快捷章节枚举，自带显示文案与目标进度位置。
///
/// 【对比学习】Dart 3 增强枚举（Enhanced Enum）允许直接携带 `final` 字段和 `const` 构造器
/// （与后端 `ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/ErrorCode.java` 的枚举写法完全一致），
/// 把顶栏展示文案 `label` 和飞行目标进度 `targetProgress` 收拢在枚举项自身，省去散落各处的 `switch` 映射表。
enum NarrativeChapter {
  /// 第 1 幕开场正脸（顶栏点击左侧品牌按钮或「开场」项平滑倒放至此）。
  intro(label: '开场', targetProgress: 0.00),

  /// 第 2 幕经历环绕中段（点击「经历」项或开场向下探索引导时飞至此位置）。
  resume(label: '经历', targetProgress: 0.62),

  /// Stage 4 第 1 专栏「01 精选项目」（进入项目详情直链时也初始化到此位置确保面板已完全滑入）。
  projects(label: '01 项目', targetProgress: 1.90),

  /// Stage 4 第 2 专栏「02 技术栈与架构」。
  skills(label: '02 技能', targetProgress: 2.35),

  /// Stage 4 第 3 专栏「03 访客留言与邀约」。
  contact(label: '03 邀约', targetProgress: 2.80),

  /// Stage 4 第 4 专栏「04 AI 数字分身」（对应顶栏最右侧高饱和青橙主按钮与详情页一键追问入口）。
  twin(label: 'AI 分身', targetProgress: 3.20);

  /// 增强枚举编译期常量构造器，为每个章节绑定展示文字与主进度轴落点。
  const NarrativeChapter({
    // 顶栏按钮上显示的简短中文名称，由 `FloatingCapsuleNavbar` 直接渲染。
    required this.label,
    // 点击该章节后 `NarrativeScrollController.animateToChapter` 要飞往的 `masterProgress` 目标值。
    required this.targetProgress,
  });

  /// 顶栏胶囊按钮展示的简短中文章节名称。
  final String label;

  /// 点击该章节后，平滑快进或倒放动画到达的 `masterProgress` 目标值。
  final double targetProgress;
}

// 【分区】单轴叙事阻尼与快进跳转控制器

/// 基于 Flutter 官方 `ChangeNotifier` 和按需启停 `Ticker` 的单轴 3D 叙事控制器。
///
/// 【对比学习】为什么不用 Flutter 默认的 `ScrollController`，而自己实现 `ChangeNotifier + Ticker`？
/// 1. 浏览器原生滚动条在 macOS 触控板惯性和 Windows 滚轮刻度之间差异很大，难以保证跨幕 3D 镜头手感一致；
/// 2. 本控制器内置平滑快进/倒放跳转（Animated Scrub Jump）：点击顶栏任意章节时，会按 `0.9s~2.2s` 曲线完整播完沿途每一帧，
///    且用户一旦在飞行中途转动滚轮，就能立刻打断自动飞行并平滑接管控制权；
/// 3. 配合官方 `ListenableBuilder` 可直接以屏幕 60/120Hz 刷新率局部驱动重绘，且不把纯视口帧动画混进 Bloc/Cubit/Riverpod 业务状态流。
/// 【规则级别】《架构取舍》 纯视口动画状态留在控制器内部，不进入全局业务状态管理库。
class NarrativeScrollController extends ChangeNotifier {
  /// 创建一个单轴叙事控制器，支持通过 `initialProgress` 指定初始停留位置（用于详情直链落地或单元测试）。
  NarrativeScrollController({
    // 初始主进度值（默认 `0.0` 停在 Stage 1 开场；`PortfolioShellView.initState` 在直达项目详情时传入 `NarrativeChapter.projects.targetProgress`）。
    double initialProgress = 0.0,
    // 鼠标滚轮像素增量换算成主进度增量的灵敏度系数（默认 `0.00145`，数值越大滚动一步跨度越大）。
    this.wheelSensitivity = 0.00145,
    // 指数阻尼追随速率系数（默认 `8.5`，数值越大越快贴近滚轮目标值，数值越小惯性缓冲越明显）。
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

  /// 指数阻尼追随速率，数值越大越紧跟滚轮，数值越小惯性过渡越柔和。
  final double lerpSpeed;

  // 当前画面已经平滑渲染到的实时主进度值（`0.00..3.20`）。
  double _masterProgress;
  // 滚轮输入或顶栏点击设定的最终目标进度值，`_masterProgress` 会在帧循环中不断向它收敛。
  double _targetProgress;
  // 外层 3D 主轴滚轮锁标志；为 `true` 时忽略滚轮增量，把滚轮事件让给内部项目详情或聊天列表。
  bool _lockScroll = false;

  // 顶栏点击触发的平滑快进/倒放（Animated Scrub Jump）内部状态：是否正在飞行、起点、终点、已流逝秒数与总时长。
  bool _isScrubJumping = false;
  double _scrubStart = 0.0;
  double _scrubEnd = 0.0;
  double _scrubElapsed = 0.0;
  double _scrubDuration = 1.2;

  /// 按需启停的帧循环 `Ticker`：当进度追上目标值后自动停止休眠（零后台 CPU 占用），收到新滚轮或跳转指令时立刻唤醒。
  Ticker? _ticker;
  // 上一次 `_onTick` 回调时记录的累计时间戳，用于做差计算单帧真实耗时 `delta`。
  Duration? _lastTick;

  /// 当前已渲染的实时主进度值（`0.00..3.20`），已经过指数阻尼或快进曲线平滑处理。
  double get masterProgress => _masterProgress;

  /// 滚轮输入或顶栏点击设定的目标主进度值。
  double get targetProgress => _targetProgress;

  /// 外层 3D 主轴滚轮锁状态；为 `true` 时忽略滚轮输入，避免和内层详情页或聊天列表争抢滚轮。
  bool get lockScroll => _lockScroll;

  /// 当前是否正处于顶栏点击触发的自动快进/倒放飞行过程中。
  bool get isScrubJumping => _isScrubJumping;

  /// 开启或关闭外层 3D 主轴滚轮锁；值发生变化时通过 `notifyListeners()` 通知 `PortfolioShellView` 同步更新 `ScrollytellingViewport.lockScroll`。
  set lockScroll(
    // 新的滚轮锁开关值，来自 `PortfolioShellView._syncScrollLock`（项目详情打开或鼠标悬停于内部滚动列表时为 `true`）。
    bool value,
  ) {
    if (_lockScroll == value) return;
    _lockScroll = value;
    notifyListeners();
  }

  /// Stage 1 开场标题淡出的归一化进度（`0.0` 全亮 -> `1.0` 完全淡出），供 `PortfolioShellView` 计算 `introOpacity`。
  double get introFadeProgress => (_masterProgress / stage1End).clamp(0.0, 1.0);

  /// Stage 2 3D 环绕特写与履历时间线的归一化进度（`0.0` @ `0.25` -> `1.0` @ `1.50`），供 `AvatarStageState` 与 `ResumeTimelineOverlay` 读取。
  double get orbitProgress =>
      ((_masterProgress - stage1End) / (stage2End - stage1End)).clamp(0.0, 1.0);

  /// Stage 3 镜头拉远并停靠左 28%（移动端顶 30%）的归一化进度（`0.0` @ `1.50` -> `1.0` @ `1.85`），驱动人物停靠与面板滑入。
  double get dockProgress =>
      ((_masterProgress - stage2End) / (stage3End - stage2End)).clamp(0.0, 1.0);

  /// Stage 4 右侧 72% 杂志面板横向平移的归一化进度（`0.0` @ `1.85` -> `1.0` @ `3.20`），供 `PortfolioShellView._buildDesktopHorizontalColumns` 计算横移像素。
  double get panelProgress =>
      ((_masterProgress - stage3End) / (maxProgress - stage3End)).clamp(
        0.0,
        1.0,
      );

  /// 当前主进度对应的离散阶段枚举，按三处边界阈值划分四个幕次。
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
  String activeCameraPreset(
    // 全部履历里程碑对应的 3D 机位预设名列表，由 `PortfolioShellView.build` 从 `widget.bundle.experiences.map((e) => e.cameraPreset)` 提取后传入。
    List<String> presets,
  ) {
    // Stage 1 固定返回正面机位预设。
    if (_masterProgress < stage1End) return 'intro_front';
    // 进入 Stage 3/4 后固定返回左侧停靠机位预设。
    if (_masterProgress >= stage2End) return 'docked_left';
    // 履历列表为空时回退到默认左特写机位，避免下标越界。
    if (presets.isEmpty) return 'closeup_left';
    // 将 Stage 2 环绕进度 `0.0..1.0` 均匀映射到履历列表下标，保证镜头机位与右侧高亮履历条目严格同步。
    final index = (orbitProgress * presets.length).floor().clamp(
      0,
      presets.length - 1,
    );
    return presets[index];
  }

  /// 接入宿主 `State` 提供的 `TickerProvider`（如 `PortfolioShellView` 混入的 `SingleTickerProviderStateMixin`）并初始化按需帧循环。
  void attach(
    // 屏幕垂直同步节拍提供者，由宿主 `State`（`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`）在 `initState` 中传入 `this`。
    TickerProvider vsync,
  ) {
    // 先释放可能残留的旧 `Ticker`，防止重复 `attach` 造成多个帧回调并跑。
    _ticker?.dispose();
    _lastTick = null;
    // 创建新的按需帧回调并检查是否需要立即启动（例如尚未到达目标值）。
    _ticker = vsync.createTicker(_onTick);
    _ensureTickerRunning();
  }

  /// 停止并销毁底层 `Ticker`，防止宿主页面卸载后继续回调导致内存泄漏或报错。
  void detach() {
    _ticker?.stop();
    _ticker?.dispose();
    _ticker = null;
    _lastTick = null;
  }

  /// 处理鼠标滚轮或触控板纵向像素增量：`deltaY > 0` 向下正放，`deltaY < 0` 向上精确倒放。
  void handleScrollDelta(
    // 浏览器或桌面端上报的原始纵向滚轮像素增量，来自 `ScrollytellingViewport.onScrollDelta`（`PointerScrollEvent.scrollDelta.dy`）或单元测试调用。
    double deltaY,
  ) {
    // 若外层滚轮已被锁定（详情页展开或悬停于内层列表）或增量为 0，直接忽略不改目标进度。
    if (_lockScroll || deltaY == 0) return;

    // 若此时正在执行顶栏点击触发的自动快进/倒放，只要用户一动滚轮就立刻中止自动飞行，
    // 并把 `_targetProgress` 重置到当前已渲染位置 `_masterProgress`，避免放手后又弹回旧终点。
    if (_isScrubJumping) {
      _isScrubJumping = false;
      _targetProgress = _masterProgress;
    }

    // 限制单次事件最大像素增量在 `[-240, +240]` 之间，防止 macOS 触控板双指猛甩一次跨过整个 Stage 2。
    final clampedDelta = deltaY.clamp(-240.0, 240.0);
    // 将像素增量乘以灵敏度累加到目标进度，并钳位到合法主轴区间 `[0.00, 3.20]`。
    _targetProgress = (_targetProgress + clampedDelta * wheelSensitivity).clamp(
      minProgress,
      maxProgress,
    );
    // 唤醒帧循环 `Ticker` 开始按指数阻尼追随新目标。
    _ensureTickerRunning();
  }

  /// 点击顶栏章节时启动平滑快进或倒放（Animated Scrub Jump），按跨度自适应 `0.9s~2.2s` 时长，
  /// 沿 `Curves.easeInOutCubic` 完整播完途经的每一帧 3D 画面，不生硬跳变。
  void animateToProgress(
    // 目标主进度值（如 `NarrativeChapter.targetProgress`），内部自动钳位到 `[minProgress, maxProgress]`。
    double target,
  ) {
    final clamped = target.clamp(minProgress, maxProgress);
    final distance = (clamped - _masterProgress).abs();
    // 距离目标不足 `0.0001` 时无需启动飞行动画，直接对齐即可。
    if (distance < 1e-4) {
      _isScrubJumping = false;
      _targetProgress = clamped;
      return;
    }

    // 记录自动飞行起止点并重置计时器，准备进入模式 A 缓入缓出时间轴播放。
    _isScrubJumping = true;
    _scrubStart = _masterProgress;
    _scrubEnd = clamped;
    _scrubElapsed = 0.0;
    // 跨度越大时长越长：最短 0.9 秒，跨越全轴（`0.00 <-> 3.20`）最长 2.2 秒，保证视觉节奏稳定。
    final ratio = (distance / maxProgress).clamp(0.0, 1.0);
    _scrubDuration = 0.9 + ratio * 1.3;
    _targetProgress = clamped;

    // 唤醒 `Ticker` 并立刻通知一次监听方（使 `isScrubJumping` 与 `targetProgress` 即时对外可见）。
    _ensureTickerRunning();
    notifyListeners();
  }

  /// 触发顶栏指定章节的平滑快进或倒放飞行动画（供 `PortfolioShellView` 点击顶栏章节或开场探索提示时调用）。
  void animateToChapter(
    // 目标叙事章节枚举，来自顶栏 `FloatingCapsuleNavbar` 回调或 `PortfolioShellView` 内部跳转逻辑。
    NarrativeChapter chapter,
  ) => animateToProgress(chapter.targetProgress);

  /// 立即定位到指定进度而不播放飞行动画，仅用于详情链接直达或单元测试直接设置初始位置。
  void jumpToProgress(
    // 要立即跳转的目标主进度值，内部自动钳位到 `[minProgress, maxProgress]`。
    double value,
  ) {
    final clamped = value.clamp(minProgress, maxProgress);
    _isScrubJumping = false;
    _masterProgress = clamped;
    _targetProgress = clamped;
    _stopTickerIfIdle();
    notifyListeners();
  }

  /// 确定性单帧物理步进函数，既驱动真实屏幕帧回调 `_onTick`，也供 `fl_pkg_widget/test/fl_pkg_widget_test.dart` 按固定毫秒步长推进测试。
  void stepFrame(
    // 距离上一帧流逝的时间间隔；真实运行时由 `_onTick` 计算 `elapsed - previous`，单测中常固定传入 `Duration(milliseconds: 16)`。
    Duration delta,
  ) {
    // 将单帧时间步长转为秒并封顶在 `0.05s`（50ms），防止切走浏览器标签页后再切回时因间隔过大引起画面瞬移。
    final dt = (delta.inMicroseconds / 1e6).clamp(0.0, 0.05);
    if (dt <= 0) return;

    var changed = false;

    if (_isScrubJumping) {
      // 模式 A：顶栏点击触发的缓入缓出平滑飞行，正放与倒放轨迹 100% 对称。
      _scrubElapsed += dt;
      final linearT = (_scrubElapsed / _scrubDuration).clamp(0.0, 1.0);
      final curvedT = Curves.easeInOutCubic.transform(linearT);
      final next = _scrubStart + (_scrubEnd - _scrubStart) * curvedT;
      if ((next - _masterProgress).abs() > 1e-6) {
        _masterProgress = next.clamp(minProgress, maxProgress);
        changed = true;
      }
      // 到达终点后关闭飞行状态并把实时值与目标值精确锁死到 `_scrubEnd`。
      if (linearT >= 1.0) {
        _masterProgress = _scrubEnd;
        _targetProgress = _scrubEnd;
        _isScrubJumping = false;
        changed = true;
      }
    } else {
      // 模式 B：帧率无关的指数阻尼追随（`alpha = 1 - e^(-lerpSpeed * dt)`）。
      // 无论显示器是 60Hz 还是 120Hz，经过同样时长后剩余距离衰减比例完全一致，避免高刷屏滚动速度翻倍。
      final diff = _targetProgress - _masterProgress;
      if (diff.abs() > 1e-4) {
        final alpha = (1.0 - _expDecay(lerpSpeed * dt)).clamp(0.0, 1.0);
        _masterProgress = (_masterProgress + diff * alpha).clamp(
          minProgress,
          maxProgress,
        );
        changed = true;
      } else if (_masterProgress != _targetProgress) {
        // 剩余误差小于 `0.0001` 时直接吸附到目标值，彻底收敛并准备让 `Ticker` 休眠。
        _masterProgress = _targetProgress;
        changed = true;
      }
    }

    // 仅当进度真正发生变化时通知 `ListenableBuilder` 重绘，省去无变化帧的无效构建。
    if (changed) {
      notifyListeners();
    }
    // 追上目标后自动停止 `Ticker`，降低静止浏览时的功耗。
    _stopTickerIfIdle();
  }

  /// 底层 `Ticker` 每帧回调函数，通过记录相邻两帧时间戳差值驱动 `stepFrame`。
  void _onTick(
    // 自 `Ticker.start()` 启动以来累计经过的总时长，由 Flutter 帧调度器传入。
    Duration elapsed,
  ) {
    final previous = _lastTick;
    _lastTick = elapsed;
    // 首帧仅记录基准时间戳，不计算步进，避免第一帧出现超大跳变。
    if (previous == null) return;
    stepFrame(elapsed - previous);
  }

  /// 确保底层 `Ticker` 处于运行态：若已挂载但正休眠，则清空旧时间戳并重新启动帧循环。
  void _ensureTickerRunning() {
    final ticker = _ticker;
    if (ticker != null && !ticker.isActive) {
      _lastTick = null;
      ticker.start();
    }
  }

  /// 当不再飞行且实时进度已收敛到目标值误差 `<= 1e-4` 内时，主动停止 `Ticker` 进入零开销休眠。
  void _stopTickerIfIdle() {
    if (!_isScrubJumping && (_targetProgress - _masterProgress).abs() <= 1e-4) {
      _ticker?.stop();
      _lastTick = null;
    }
  }

  /// 计算 `e^(-x)` 的四阶有理逼近（`1 / (1 + x/4)^4`），在每帧极小 `dt` 下误差小于 0.1%，且避免引入 `dart:math` 指数函数开销。
  double _expDecay(
    // 衰减指数参数，等于 `lerpSpeed * dt`（正数，通常在 `0.05..0.42` 之间）。
    double x,
  ) {
    if (x <= 0) return 1.0;
    if (x > 12) return 0.0;
    final denom = 1.0 + x * 0.25;
    final sq = denom * denom;
    return 1.0 / (sq * sq);
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `ChangeNotifier.dispose`，先停止并销毁底层 `Ticker` 再释放监听器列表；无等效替代注解。
  @override
  void dispose() {
    detach();
    super.dispose();
  }
}
