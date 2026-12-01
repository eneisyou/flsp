# Flutter + Dart 3.14 现代全栈实战手册（中）：核心布局、Material 3 主题与高质感 Web 动画

> **阅读指南**：本篇对应 `flsp` 中的 **`fl_pkg_widget`**（共享 UI 设计系统与动效组件库）。重点拆解声明式布局引擎、Material 3 `ThemeExtension` 明暗双主题设计 Token、Web 响应式断点，以及面试作品集最出彩的**隐式动画、显式交错动画、玻璃拟态与微交互组件**。

---

## 第 4 章：Flutter 声明式布局核心组件与 Web 响应式引擎

记住 Flutter 布局的唯一铁律：**“Constraints go down. Sizes go up. Parent sets position.”（约束向下传递，尺寸向上汇报，父级决定位置。）**

### 4.1 响应式容器与多列栅格源码：`fl_pkg_widget/lib/src/layout/responsive_container.dart`

面试展示网站同时可能在面试官的 **27 寸桌面显示器、13 寸笔记本、iPad 或手机浏览器**上打开，必须通过统一断点实现自适应排版：

```dart
import 'package:flutter/material.dart';

/// 标准化 Web/多端响应式断点
enum ScreenBreakpoint { mobile, tablet, desktop }

extension BreakpointContextX on BuildContext {
  ScreenBreakpoint get breakpoint {
    final width = MediaQuery.sizeOf(this).width;
    if (width >= 1024) return ScreenBreakpoint.desktop;
    if (width >= 640) return ScreenBreakpoint.tablet;
    return ScreenBreakpoint.mobile;
  }

  bool get isDesktop => breakpoint == ScreenBreakpoint.desktop;
  bool get isMobile => breakpoint == ScreenBreakpoint.mobile;
}

/// 居中限宽内容容器（对齐主流个人网站 1200px 最大阅读宽度）
class ResponsiveSection extends StatelessWidget {
  const ResponsiveSection({
    super.key,
    required this.child,
    this.maxWidth = 1160,
    this.verticalPadding = 72,
  });

  final Widget child;
  final double maxWidth;
  final double verticalPadding;

  @override
  Widget build(BuildContext context) {
    final horizontalPadding = switch (context.breakpoint) {
      ScreenBreakpoint.desktop => 48.0,
      ScreenBreakpoint.tablet => 32.0,
      ScreenBreakpoint.mobile => 20.0,
    };

    return Center(
      child: ConstrainedBox(
        constraints: BoxConstraints(maxWidth: maxWidth),
        child: Padding(
          padding: EdgeInsets.symmetric(
            horizontal: horizontalPadding,
            vertical: verticalPadding,
          ),
          child: child,
        ),
      ),
    );
  }
}
```

#### 核心布局组件速查与最佳实践

| 组件 | 核心定位 | 常见避坑与最佳实践 |
| :--- | :--- | :--- |
| **`Row` / `Column` + `Expanded` / `Flexible`** | 一维线性弹性布局 | 切忌在无限宽/高容器（如未约束的 `ListView`）内嵌套 `Expanded`；多元素间距优先用 Flutter 3.27+ 原生 **`spacing: 16`** 属性替代满屏 `SizedBox`。 |
| **`Wrap`** | 自动换行流式布局 | 极其适合技能标签矩阵（如 `Java 25`、`Spring Boot 4`、`Flutter` Chips），屏幕变窄自动折行不溢出。 |
| **`Stack` + `Positioned`** | 层叠定位布局 | 适合 Hero 区的背景光晕渐变、玻璃卡片角标、以及全站右下角悬浮的**数字分身聊天气泡**。 |
| **`CustomScrollView` + `Sliver*`** | 高性能统一滚动引擎 | Web 个人网站长页面首选：`SliverAppBar(floating: true)` 做毛玻璃悬浮导航栏，`SliverToBoxAdapter` 承载各区块，`SliverGrid` 渲染项目卡片。 |
| **`LayoutBuilder` + `MediaQuery.sizeOf(context)`** | 响应式尺寸感知 | **性能铁律**：优先用 `MediaQuery.sizeOf(context)` 替代 `MediaQuery.of(context).size`，避免键盘弹起或边距变动引发整棵树无谓重建。 |

---

## 第 5 章：Material 3 主题体系与 `ThemeExtension` 双主题 Token

不要在组件代码里写死 `Colors.grey[900]`！最佳实践是用 **`ThemeExtension<T>`** 将 `doc/vision.md` 中定义的色彩、玻璃模糊度、发光边框等设计 Token 封装成强类型主题扩展，支持明暗主题丝滑插值过渡（`lerp`）。

### 5.1 自定义主题扩展源码：`fl_pkg_widget/lib/src/theme/flsp_theme_tokens.dart`

```dart
import 'dart:ui';
import 'package:flutter/material.dart';

@immutable
class FlspThemeTokens extends ThemeExtension<FlspThemeTokens> {
  const FlspThemeTokens({
    required this.glassFill,
    required this.glassBorder,
    required this.accentGradientStart,
    required this.accentGradientEnd,
    required this.cardRadius,
    required this.glassBlurSigma,
  });

  final Color glassFill;
  final Color glassBorder;
  final Color accentGradientStart;
  final Color accentGradientEnd;
  final double cardRadius;
  final double glassBlurSigma;

  static const light = FlspThemeTokens(
    glassFill: Color(0xB8FFFFFF),
    glassBorder: Color(0x330F172A),
    accentGradientStart: Color(0xFF2563EB),
    accentGradientEnd: Color(0xFF7C3AED),
    cardRadius: 20,
    glassBlurSigma: 16,
  );

  static const dark = FlspThemeTokens(
    glassFill: Color(0x1FFFFFFF),
    glassBorder: Color(0x2EFFFFFF),
    accentGradientStart: Color(0xFF60A5FA),
    accentGradientEnd: Color(0xFFA78BFA),
    cardRadius: 20,
    glassBlurSigma: 20,
  );

  @override
  FlspThemeTokens copyWith({
    Color? glassFill,
    Color? glassBorder,
    Color? accentGradientStart,
    Color? accentGradientEnd,
    double? cardRadius,
    double? glassBlurSigma,
  }) => FlspThemeTokens(
    glassFill: glassFill ?? this.glassFill,
    glassBorder: glassBorder ?? this.glassBorder,
    accentGradientStart: accentGradientStart ?? this.accentGradientStart,
    accentGradientEnd: accentGradientEnd ?? this.accentGradientEnd,
    cardRadius: cardRadius ?? this.cardRadius,
    glassBlurSigma: glassBlurSigma ?? this.glassBlurSigma,
  );

  /// 切换亮色/暗色主题时，Flutter 自动调用 lerp 做平滑色彩渐变过渡！
  @override
  FlspThemeTokens lerp(ThemeExtension<FlspThemeTokens>? other, double t) {
    if (other is! FlspThemeTokens) return this;
    return FlspThemeTokens(
      glassFill: Color.lerp(glassFill, other.glassFill, t)!,
      glassBorder: Color.lerp(glassBorder, other.glassBorder, t)!,
      accentGradientStart: Color.lerp(accentGradientStart, other.accentGradientStart, t)!,
      accentGradientEnd: Color.lerp(accentGradientEnd, other.accentGradientEnd, t)!,
      cardRadius: lerpDouble(cardRadius, other.cardRadius, t)!,
      glassBlurSigma: lerpDouble(glassBlurSigma, other.glassBlurSigma, t)!,
    );
  }
}
```

---

## 第 6 章：高质感 Web 动画实战（隐式动画、显式交错动画与玻璃拟态）

Flutter 动画分为两大流派，面试网站应该**组合使用**：
1. **隐式动画（Implicit Animations）**：只需改状态值，框架自动补间——适合鼠标 Hover 上浮、主题切换、数字/进度条过渡。
2. **显式动画（Explicit Animations）**：由 `AnimationController` 精确掌控时间轴与交错延迟（`Interval`）——适合 Hero 开场依次浮现、循环呼吸光晕、数字分身聊天气泡弹入。

### 6.1 玻璃拟态 + 悬停微交互卡片源码：`fl_pkg_widget/lib/src/components/glass_card.dart`

```dart
import 'dart:ui';
import 'package:flutter/material.dart';
import '../theme/flsp_theme_tokens.dart';

class GlassCard extends StatefulWidget {
  const GlassCard({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(24),
    this.onTap,
    this.enableHoverLift = true,
  });

  final Widget child;
  final EdgeInsetsGeometry padding;
  final VoidCallback? onTap;
  final bool enableHoverLift;

  @override
  State<GlassCard> createState() => _GlassCardState();
}

class _GlassCardState extends State<GlassCard> {
  bool _hovered = false;

  @override
  Widget build(BuildContext context) {
    final tokens = Theme.of(context).extension<FlspThemeTokens>() ?? FlspThemeTokens.light;
    final radius = BorderRadius.circular(tokens.cardRadius);
    final lift = widget.enableHoverLift && _hovered;

    return MouseRegion(
      cursor: widget.onTap != null ? SystemMouseCursors.click : MouseCursor.defer,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      child: RepaintBoundary(
        // RepaintBoundary 将毛玻璃与阴影隔离为独立绘制层，显著提升 Web 滚动帧率
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 220),
          curve: Curves.easeOutCubic,
          transform: Matrix4.translationValues(0, lift ? -6 : 0, 0),
          decoration: BoxDecoration(
            borderRadius: radius,
            boxShadow: [
              BoxShadow(
                color: tokens.accentGradientStart.withValues(alpha: lift ? 0.18 : 0.06),
                blurRadius: lift ? 32 : 16,
                offset: Offset(0, lift ? 14 : 6),
              ),
            ],
          ),
          child: ClipRRect(
            borderRadius: radius,
            child: BackdropFilter(
              filter: ImageFilter.blur(
                sigmaX: tokens.glassBlurSigma,
                sigmaY: tokens.glassBlurSigma,
              ),
              child: Material(
                color: tokens.glassFill,
                child: InkWell(
                  onTap: widget.onTap,
                  borderRadius: radius,
                  child: Container(
                    padding: widget.padding,
                    decoration: BoxDecoration(
                      borderRadius: radius,
                      border: Border.all(
                        color: lift
                            ? tokens.accentGradientStart.withValues(alpha: 0.45)
                            : tokens.glassBorder,
                        width: 1.2,
                      ),
                    ),
                    child: widget.child,
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
```

### 6.2 交错浮现入场动效源码：`fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart`

```dart
import 'package:flutter/material.dart';

/// 显式交错入场组件：支持为同组多个元素设置递增 delay，呈现电影字幕般丝滑浮现
class FadeSlideEntrance extends StatefulWidget {
  const FadeSlideEntrance({
    super.key,
    required this.child,
    this.delay = Duration.zero,
    this.duration = const Duration(milliseconds: 560),
    this.offsetY = 24,
  });

  final Widget child;
  final Duration delay;
  final Duration duration;
  final double offsetY;

  @override
  State<FadeSlideEntrance> createState() => _FadeSlideEntranceState();
}

class _FadeSlideEntranceState extends State<FadeSlideEntrance>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller;
  late final Animation<double> _opacity;
  late final Animation<Offset> _slide;

  @override
  void initState() {
    super.initState();
    _controller = AnimationController(vsync: this, duration: widget.duration);
    final curved = CurvedAnimation(parent: _controller, curve: Curves.easeOutCubic);
    _opacity = Tween<double>(begin: 0, end: 1).animate(curved);
    _slide = Tween<Offset>(
      begin: Offset(0, widget.offsetY),
      end: Offset.zero,
    ).animate(curved);

    Future<void>.delayed(widget.delay, () {
      if (mounted) _controller.forward();
    });
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    // 使用 AnimatedBuilder 仅局部重绘 transform/opacity，不重建 child 子树！
    return AnimatedBuilder(
      animation: _controller,
      builder: (context, child) => Opacity(
        opacity: _opacity.value,
        child: Transform.translate(offset: _slide.value, child: child),
      ),
      child: widget.child,
    );
  }
}
```

### 6.3 三幕式 3D 滚轮叙事舞台与双引擎解耦：`fl_pkg_widget/lib/src/stage/avatar_stage.dart`

为匹配 [vision.md](./vision.md) 中的电影胶片 3D 滚轮叙事体验，同时兼顾 Web 与未来 macOS/iOS/Android 四端拓展，最佳实践是**把「滚轮阻尼进度轴」与「3D/序列帧渲染引擎」彻底解耦**：

```dart
import 'dart:ui' as ui;
import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';

/// 3D 舞台统一状态快照：与底层引擎无关，随时可在 flutter_scene 与 WebP 序列帧之间零成本切换
@immutable
final class AvatarStageState {
  const AvatarStageState({
    required this.orbitProgress, // 0.0 (正面开场) -> 1.0 (环绕特写结束)
    required this.dockProgress,  // 0.0 (居中全屏) -> 1.0 (收束至左侧 25% 常驻)
    this.pointerOffset = Offset.zero,
    this.isSpeaking = false,
  });

  final double orbitProgress;
  final double dockProgress;
  final Offset pointerOffset;
  final bool isSpeaking;
}

/// 渲染引擎策略接口：
/// - 实现 1：FlutterSceneAvatarStage（基于官方 flutter_scene，Web 走内置 WebGL2，原生走 Flutter GPU/Impeller）
/// - 实现 2：FrameSequenceAvatarStage（Blender 导出的 90~120 张 .webp 序列帧，纯 Canvas 0 延迟正倒放）
abstract interface class AvatarStageRenderer {
  Widget buildStage(BuildContext context, AvatarStageState state);
}

/// 滚轮叙事监听壳：通过 PointerScrollEvent 统一驱动正放/倒放，并支持面板详情页开启 lockScroll 防冲突
class ScrollytellingViewport extends StatelessWidget {
  const ScrollytellingViewport({
    super.key,
    required this.onScrollDelta,
    required this.child,
    this.lockScroll = false,
  });

  final ValueChanged<double> onScrollDelta;
  final bool lockScroll;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Listener(
      onPointerSignal: (signal) {
        if (lockScroll) return; // 进入项目详情页或悬停于聊天区内部滚动时，锁定外层主时间轴
        if (signal is PointerScrollEvent) {
          onScrollDelta(signal.scrollDelta.dy);
        }
      },
      child: child,
    );
  }
}

/// 序列帧备选引擎核心绘制器（仅需十几行即可实现 Apple 官网级 60fps 零延迟正倒放）
class FrameSequencePainter extends CustomPainter {
  const FrameSequencePainter({required this.frame});

  final ui.Image? frame;

  @override
  void paint(Canvas canvas, Size size) {
    final image = frame;
    if (image == null) return;
    paintImage(canvas: canvas, rect: Offset.zero & size, image: image, fit: BoxFit.cover);
  }

  @override
  bool shouldRepaint(covariant FrameSequencePainter oldDelegate) =>
      oldDelegate.frame != frame;
}
```

> **为什么预渲染序列帧不用普通 `.mp4`？**  
> 普通 H.264/H.265 视频每隔 30–60 帧才有一个关键帧（I-frame），向上滚轮倒放时每退一帧都需重解码整段 GOP，必然卡顿；而 Blender 直接导出的 `.webp` 序列帧（约 3–5MB，首帧 + 抽样渐进预加载）结合 `CustomPainter` 可做到 **0 毫秒延迟任意帧正倒放**，且四端零兼容风险。一期我们先用 **`flutter_scene` 实时 `.glb`** 体验真 3D 相机环绕与微交互，若需更高皮克斯电影级毛发/柔焦质感，直接切到 `FrameSequenceAvatarStage` 即可！

#### Flutter 动画组件与 Web 性能避坑总表

| 组件 / 机制 | 适用场景 | Web 性能关键建议 |
| :--- | :--- | :--- |
| **`AnimatedContainer` / `AnimatedOpacity` / `AnimatedSwitcher`** | Hover 态切换、内容切页淡入淡出、封面 Cross-fade | 零 `Controller` 样板代码，能用隐式动画解决的就不要手写 `AnimationController`。 |
| **`TweenAnimationBuilder<double>`** | 技能进度条从 0 涨到目标百分比、数字滚动增长 | 无需转成 `StatefulWidget` 即可拥有一次性平滑补间动效。 |
| **`AnimationController` + `SingleTickerProviderStateMixin`** | 交错入场、滚轮 Lerp 阻尼插值、可打断手势动画 | **务必在 `dispose()` 中销毁**；优先配合 `AnimatedBuilder(child: ...)` 把静态子树提到 `child` 参数避免每帧重建。 |
| **`flutter_scene` / `CustomPainter` 序列帧** | 3D 肖像环绕与左移分屏舞台 | 全程留在 Flutter Canvas 内渲染，彻底规避 HTML `PlatformView` 叠层滚轮穿透问题；配合 `RepaintBoundary` 隔离重绘区。 |
| **`Listener(onPointerSignal)` + `lockScroll`** | 滚轮驱动正放/倒放与横向面板推进 | 面板内跳项目详情页或悬停于聊天区内部滚动时务必置 `lockScroll = true`，避免误触发外层主进度轴。 |
| **`Hero`** | 项目卡片点击丝滑过渡 | 两个页面使用相同 `tag: 'project-${project.slug}'` 即可自动实现共享元素转场。 |
