// =============================================================================
// 【L1 文件定位】黑·青·橙三色电影流光视觉 Design Tokens（`ThemeExtension` 实战，100% 内化 `vision.md`）
// -----------------------------------------------------------------------------
// - 视觉铁律（单一电影模式，刻意不设突兀的明暗主题切换开关）：
//   * 主色板：**黑曜石深暗（Obsidian `#0A1115`）↔ 深海松石青（Teal/Cyan `#113C46` → `#2DD4BF`）
//     ↔ 暖日落橙（Sunset Orange `#D97736` → `#FB923C`）**；
//   * 严禁大面积纯死黑块或普通白底 SaaS 卡片；全站 3D 舞台背景、悬浮胶囊顶栏、右侧 72% 杂志面板
//     均使用三色流光渐变彼此呼应，形成统一的电影级胶片氛围。
// - 上下游联动：
//   * 注册方：`buildFlspTheme()` 将 `FlspThemeTokens.cinematic` 挂载至 `ThemeData.extensions`；
//   * 消费方：`fl_pkg_widget` 全部组件与 `fl_app_client` 全部页面通过 `context.flspTokens` 读取；
//   * 断点联动：`FlspThemeContextX` 统一提供 `<768px` / `768~1120px` / `>=1120px` 三档视口判定。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

/// 【Widget】`ThemeExtension<FlspThemeTokens>`（自定义 Material 3 主题扩展基座）
///
/// - 为什么用官方 `ThemeExtension<T>` 而不是全局 `static const` 颜色常量类？
///   【原理 / Material 3 企业规范】[规范]
///   1) 深度融入 Flutter 的 `Theme`（底层 `InheritedWidget`）依赖树，子组件就近读取且支持局部子树覆写；
///   2) 强制实现 `lerp(other, t)` 后，配合 `AnimatedTheme` 切换两套视觉主题时，渐变色、圆角与模糊半径
///      可自动完成 60fps 逐帧平滑插值过渡；
///   3) Widget 单元测试可在 `MaterialApp(theme: ...)` 中独立注入自定义 Token，零全局静态状态污染。
// 【注解】@immutable（来自 `package:meta` / Flutter foundation）：
//   【原理】强制本 ThemeExtension 及其所有子类字段全部为 `final` 不可变；
//   【价值】保证 `FlspThemeTokens.cinematic` 可作为编译期 `const` 单例在整棵 Flutter Widget 树间零分配共享，
//          且避免意外修改主题色板导致 `Theme` 依赖树不同步重绘。
//   【性质】[Flutter ThemeExtension 强制规范]
@immutable
class FlspThemeTokens extends ThemeExtension<FlspThemeTokens> {
  /// 构造不可变视觉 Design Tokens 实例（支持 `const` 编译期常量化）。
  const FlspThemeTokens({
    required this.obsidian,
    required this.deepTeal,
    required this.luminousCyan,
    required this.sunsetOrange,
    required this.amberGlow,
    required this.stageGradient,
    required this.stageOverlayScrim,
    required this.topBarSurface,
    required this.topBarBorder,
    required this.topBarCtaGradient,
    required this.panelSurface,
    required this.panelCardSurface,
    required this.panelCardBorder,
    required this.panelDivider,
    required this.textPrimary,
    required this.textSecondary,
    required this.accentCyan,
    required this.accentOrange,
    required this.accentOrangeDeep,
    required this.cardRadius,
    required this.glassBlurSigma,
  });

  // --- 五大基础电影调色锚点（黑曜石 -> 深海青 -> 流光青 -> 落日橙 -> 琥珀金） ---
  final Color obsidian;
  final Color deepTeal;
  final Color luminousCyan;
  final Color sunsetOrange;
  final Color amberGlow;

  // --- 核心复合渐变 Token ---
  /// Stage 1–3 全屏 3D 舞台背景渐变（左上黑曜石 -> 中段深海青 -> 右下暖橙背光）。
  final LinearGradient stageGradient;

  /// Stage 2 右侧无卡片时间线背板柔和暗青遮罩，确保暖白文字在 3D 背景上具备 WCAG AA+ 对比度。
  final LinearGradient stageOverlayScrim;

  /// 顶部悬浮胶囊横 Bar 半透明磨砂三色渐变压底（配合 `BackdropFilter` 透出背后流动色彩）。
  final LinearGradient topBarSurface;

  /// 顶部悬浮胶囊横 Bar `1px` 极细青->橙流光外描边渐变。
  final LinearGradient topBarBorder;

  /// 顶栏右侧主 CTA 按钮（`AI 分身`）与导航激活光点的高饱和青->橙渐变。
  final LinearGradient topBarCtaGradient;

  /// Stage 4 右侧 72% 杂志面板主渐变背景（与左侧 28% 3D 舞台无缝光影衔接，绝非死黑硬切）。
  final LinearGradient panelSurface;

  // --- 局部玻璃卡片与极细分割线 ---
  /// 半透明深青玻璃卡片底色（默认用于列表内卡片，免去高频 `BackdropFilter` 卷积开销）。
  final Color panelCardSurface;

  /// 玻璃卡片默认极细青色描边色。
  final Color panelCardBorder;

  /// 专栏间 `1px` 竖向青->橙流光极细分割线渐变。
  final LinearGradient panelDivider;

  // --- 文字与语义强调色 ---
  /// 暖米白主文字（`#F6F4EF`），比刺眼纯白 `#FFFFFF` 更贴合暖橙电影胶片氛围且久看不累眼。
  final Color textPrimary;

  /// 雾青灰辅助文字（`#9BB5BC`），用于副标题、日期区间与次要元信息。
  final Color textSecondary;

  /// 主荧光青强调色（`#2DD4BF`），用于链接高亮、图标激活与左缘轮廓光。
  final Color accentCyan;

  /// 主暖日落橙强调色（`#FB923C`），用于悬停边框、分类标签、时间线激活光点与右缘轮廓光。
  final Color accentOrange;

  /// 深落日橙强调色（`#F97316`），用于高饱和按钮渐变端点。
  final Color accentOrangeDeep;

  // --- 形状与玻璃模糊度量 ---
  /// 全站标准卡片圆角半径（`16px`）。
  final double cardRadius;

  /// 磨砂玻璃高斯模糊标准差（`sigmaX = sigmaY = 18.0`）。
  final double glassBlurSigma;

  /// 全站唯一的电影感黑·青·橙三色流光预设常量（编译期 `const`，整站共享同一块只读内存）。
  static const FlspThemeTokens cinematic = FlspThemeTokens(
    obsidian: Color(0xFF0A1115),
    deepTeal: Color(0xFF113C46),
    luminousCyan: Color(0xFF1E7A82),
    sunsetOrange: Color(0xFFD97736),
    amberGlow: Color(0xFFF59E0B),
    stageGradient: LinearGradient(
      begin: Alignment.topLeft,
      end: Alignment.bottomRight,
      colors: <Color>[
        Color(0xFF0A1115),
        Color(0xFF113C46),
        Color(0xFF1E7A82),
        Color(0xFFD97736),
        Color(0xFFF59E0B),
      ],
      stops: <double>[0.0, 0.38, 0.65, 0.92, 1.0],
    ),
    stageOverlayScrim: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0x000A1115), Color(0x850A181E)],
      stops: <double>[0.32, 1.0],
    ),
    topBarSurface: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0xC70A1216), Color(0xB80F343C), Color(0xAD3E2214)],
      stops: <double>[0.0, 0.55, 1.0],
    ),
    topBarBorder: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0x592DD4BF), Color(0x73F97316)],
    ),
    topBarCtaGradient: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0xFF14B8A6), Color(0xFFF97316)],
    ),
    panelSurface: LinearGradient(
      begin: Alignment.topLeft,
      end: Alignment.bottomRight,
      colors: <Color>[
        Color(0xFF0C1317),
        Color(0xFF102B34),
        Color(0xFF17464F),
        Color(0xFF3D2418),
      ],
      stops: <double>[0.0, 0.48, 0.74, 1.0],
    ),
    panelCardSurface: Color(0x8F0E2229),
    panelCardBorder: Color(0x2E2DD4BF),
    panelDivider: LinearGradient(
      begin: Alignment.topCenter,
      end: Alignment.bottomCenter,
      colors: <Color>[Color(0x242DD4BF), Color(0x24F97316)],
    ),
    textPrimary: Color(0xFFF6F4EF),
    textSecondary: Color(0xFF9BB5BC),
    accentCyan: Color(0xFF2DD4BF),
    accentOrange: Color(0xFFFB923C),
    accentOrangeDeep: Color(0xFFF97316),
    cardRadius: 16,
    glassBlurSigma: 18,
  );

  /// 列表行间 `1px` 水平青->橙极细分割线派生渐变（复用 `panelDivider` 色标，仅旋转起止方向）。
  LinearGradient get horizontalDivider => LinearGradient(
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
    colors: panelDivider.colors,
  );

  /// 杂志感斜体衬线主标题样式工厂（用于 Stage 1 `About Eneisyou` 与 Stage 2 `Résumé` 标题）。
  /// 提供多级字体回退链（`Playfair Display -> Georgia -> Times New Roman -> serif`），确保离线无网络字体时优雅降级。
  TextStyle displaySerifStyle({
    double fontSize = 52,
    FontWeight fontWeight = FontWeight.w500,
    FontStyle fontStyle = FontStyle.italic,
    Color? color,
    double height = 1.12,
  }) => TextStyle(
    fontFamily: 'Playfair Display',
    fontFamilyFallback: const <String>['Georgia', 'Times New Roman', 'serif'],
    fontSize: fontSize,
    fontWeight: fontWeight,
    fontStyle: fontStyle,
    color: color ?? textPrimary,
    height: height,
    letterSpacing: -0.4,
  );

  /// 等宽数字与技术索引样式工厂（用于专栏编号 `01`–`04`、年份区间与技术栈胶囊标签）。
  TextStyle monoStyle({
    double fontSize = 12,
    FontWeight fontWeight = FontWeight.w500,
    Color? color,
    double letterSpacing = 0.8,
  }) => TextStyle(
    fontFamily: 'JetBrains Mono',
    fontFamilyFallback: const <String>['Menlo', 'SF Mono', 'monospace'],
    fontSize: fontSize,
    fontWeight: fontWeight,
    color: color ?? textSecondary,
    letterSpacing: letterSpacing,
  );

  // 【注解】@override（覆写 `ThemeExtension.copyWith`）：
  //   【原理】由 Dart 静态校验方法签名严格匹配基类契约，支持局部子树通过 `tokens.copyWith(...)` 派生微调主题。
  //   【性质】[ThemeExtension 强制实现]
  @override
  FlspThemeTokens copyWith({
    Color? obsidian,
    Color? deepTeal,
    Color? luminousCyan,
    Color? sunsetOrange,
    Color? amberGlow,
    LinearGradient? stageGradient,
    LinearGradient? stageOverlayScrim,
    LinearGradient? topBarSurface,
    LinearGradient? topBarBorder,
    LinearGradient? topBarCtaGradient,
    LinearGradient? panelSurface,
    Color? panelCardSurface,
    Color? panelCardBorder,
    LinearGradient? panelDivider,
    Color? textPrimary,
    Color? textSecondary,
    Color? accentCyan,
    Color? accentOrange,
    Color? accentOrangeDeep,
    double? cardRadius,
    double? glassBlurSigma,
  }) {
    return FlspThemeTokens(
      obsidian: obsidian ?? this.obsidian,
      deepTeal: deepTeal ?? this.deepTeal,
      luminousCyan: luminousCyan ?? this.luminousCyan,
      sunsetOrange: sunsetOrange ?? this.sunsetOrange,
      amberGlow: amberGlow ?? this.amberGlow,
      stageGradient: stageGradient ?? this.stageGradient,
      stageOverlayScrim: stageOverlayScrim ?? this.stageOverlayScrim,
      topBarSurface: topBarSurface ?? this.topBarSurface,
      topBarBorder: topBarBorder ?? this.topBarBorder,
      topBarCtaGradient: topBarCtaGradient ?? this.topBarCtaGradient,
      panelSurface: panelSurface ?? this.panelSurface,
      panelCardSurface: panelCardSurface ?? this.panelCardSurface,
      panelCardBorder: panelCardBorder ?? this.panelCardBorder,
      panelDivider: panelDivider ?? this.panelDivider,
      textPrimary: textPrimary ?? this.textPrimary,
      textSecondary: textSecondary ?? this.textSecondary,
      accentCyan: accentCyan ?? this.accentCyan,
      accentOrange: accentOrange ?? this.accentOrange,
      accentOrangeDeep: accentOrangeDeep ?? this.accentOrangeDeep,
      cardRadius: cardRadius ?? this.cardRadius,
      glassBlurSigma: glassBlurSigma ?? this.glassBlurSigma,
    );
  }

  // 【注解】@override：覆写 `ThemeExtension.lerp`，在主题切换动画的 `t ∈ [0.0, 1.0]` 区间内对每个颜色、渐变与度量做线性插值。
  @override
  FlspThemeTokens lerp(ThemeExtension<FlspThemeTokens>? other, double t) {
    if (other is! FlspThemeTokens) return this;
    return FlspThemeTokens(
      obsidian: Color.lerp(obsidian, other.obsidian, t)!,
      deepTeal: Color.lerp(deepTeal, other.deepTeal, t)!,
      luminousCyan: Color.lerp(luminousCyan, other.luminousCyan, t)!,
      sunsetOrange: Color.lerp(sunsetOrange, other.sunsetOrange, t)!,
      amberGlow: Color.lerp(amberGlow, other.amberGlow, t)!,
      stageGradient: LinearGradient.lerp(stageGradient, other.stageGradient, t)!,
      stageOverlayScrim: LinearGradient.lerp(
        stageOverlayScrim,
        other.stageOverlayScrim,
        t,
      )!,
      topBarSurface: LinearGradient.lerp(topBarSurface, other.topBarSurface, t)!,
      topBarBorder: LinearGradient.lerp(topBarBorder, other.topBarBorder, t)!,
      topBarCtaGradient: LinearGradient.lerp(
        topBarCtaGradient,
        other.topBarCtaGradient,
        t,
      )!,
      panelSurface: LinearGradient.lerp(panelSurface, other.panelSurface, t)!,
      panelCardSurface: Color.lerp(panelCardSurface, other.panelCardSurface, t)!,
      panelCardBorder: Color.lerp(panelCardBorder, other.panelCardBorder, t)!,
      panelDivider: LinearGradient.lerp(panelDivider, other.panelDivider, t)!,
      textPrimary: Color.lerp(textPrimary, other.textPrimary, t)!,
      textSecondary: Color.lerp(textSecondary, other.textSecondary, t)!,
      accentCyan: Color.lerp(accentCyan, other.accentCyan, t)!,
      accentOrange: Color.lerp(accentOrange, other.accentOrange, t)!,
      accentOrangeDeep: Color.lerp(
        accentOrangeDeep,
        other.accentOrangeDeep,
        t,
      )!,
      cardRadius: lerpDouble(cardRadius, other.cardRadius, t)!,
      glassBlurSigma: lerpDouble(glassBlurSigma, other.glassBlurSigma, t)!,
    );
  }
}

/// 【Dart 语法教学 · Extension Methods】为 `BuildContext` 扩展极简语法糖 `context.flspTokens` 与视口断点属性。
extension FlspThemeContextX on BuildContext {
  /// 读取当前子树最近的黑·青·橙电影视觉 Token，未注册时安全回退至 [FlspThemeTokens.cinematic]。
  // 【Widget】Theme（官方 `InheritedWidget` 主题查找器）：
  //   【原理】`Theme.of(this)` 沿 Element 树向上查找最近的 `Theme` 节点并建立依赖订阅；
  //          通过 `.extension<FlspThemeTokens>()` 强类型取出本包注册的自定义扩展，免除手动传递参数。
  //   【性质】[Flutter 主题消费标准写法]
  FlspThemeTokens get flspTokens =>
      Theme.of(this).extension<FlspThemeTokens>() ?? FlspThemeTokens.cinematic;

  /// 移动端断点（`< 768px`）：Stage 4 切换为「上 30% 3D 舞台 / 下 70% 内容抽屉」垂直双栏布局。
  // 【Widget】MediaQuery（官方 `InheritedModel` 视口与设备度量提供者）：
  //   【原理/性能铁律】[规范] 必须使用 `MediaQuery.sizeOf(this)` 而不是旧版 `MediaQuery.of(this).size`！
  //   原因：`MediaQuery.of(this)` 会订阅所有字段（含软键盘高度 `viewInsets`、文字缩放、亮度），
  //        移动端弹出输入框键盘时会误伤整页重绘；`sizeOf(this)` 依托 `InheritedModel` 仅订阅尺寸 aspect！
  bool get isMobileViewport => MediaQuery.sizeOf(this).width < 768;

  /// 平板端断点（`768px <= width < 1120px`）：顶栏启用横向平滑滚动以防止胶囊导航项溢出。
  bool get isTabletViewport {
    // 【Widget】MediaQuery.sizeOf：精准订阅视口宽度，判定平板区间。
    final width = MediaQuery.sizeOf(this).width;
    return width >= 768 && width < 1120;
  }

  /// 桌面宽屏断点（`>= 1120px`）：完整展示 28% 左 3D 舞台 + 72% 右多列杂志画廊。
  bool get isDesktopViewport => MediaQuery.sizeOf(this).width >= 1120;
}

/// 构造全站统一的黑·青·橙电影质感 Material 3 [ThemeData]，供 `MaterialApp(theme: buildFlspTheme())` 挂载。
ThemeData buildFlspTheme() {
  const tokens = FlspThemeTokens.cinematic;
  // 【Material 3 ColorScheme】以荧光青为主色（primary）、落日橙为副色（secondary）、琥珀金为第三强调色（tertiary）
  const colorScheme = ColorScheme.dark(
    primary: Color(0xFF2DD4BF),
    onPrimary: Color(0xFF091114),
    secondary: Color(0xFFFB923C),
    onSecondary: Color(0xFF091114),
    tertiary: Color(0xFFF59E0B),
    surface: Color(0xFF0C1317),
    onSurface: Color(0xFFF6F4EF),
    surfaceContainerHighest: Color(0xFF102B34),
    outline: Color(0x332DD4BF),
  );

  return ThemeData(
    useMaterial3: true,
    brightness: Brightness.dark,
    colorScheme: colorScheme,
    scaffoldBackgroundColor: tokens.obsidian,
    // 跨平台中文字体优雅回退链（macOS PingFang -> Linux/Web Noto Sans SC -> Inter -> 系统默认无衬线）
    fontFamily: 'PingFang SC',
    fontFamilyFallback: const <String>[
      'Noto Sans SC',
      'Inter',
      'Helvetica Neue',
      'sans-serif',
    ],
    textTheme: const TextTheme(
      displayLarge: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 52,
        fontWeight: FontWeight.w600,
        letterSpacing: -0.8,
      ),
      headlineLarge: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 34,
        fontWeight: FontWeight.w600,
        letterSpacing: -0.4,
      ),
      headlineMedium: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 26,
        fontWeight: FontWeight.w600,
      ),
      titleLarge: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 20,
        fontWeight: FontWeight.w600,
      ),
      titleMedium: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 16,
        fontWeight: FontWeight.w500,
      ),
      bodyLarge: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 15,
        height: 1.65,
      ),
      bodyMedium: TextStyle(
        color: Color(0xFF9BB5BC),
        fontSize: 14,
        height: 1.6,
      ),
      labelLarge: TextStyle(
        color: Color(0xFFF6F4EF),
        fontSize: 13,
        fontWeight: FontWeight.w600,
      ),
    ),
    // 【全局表单质感统一】所有 `TextField` / `TextFormField` 默认采用深青玻璃底色，聚焦时边框点亮为暖日落橙
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: tokens.panelCardSurface,
      hintStyle: TextStyle(color: tokens.textSecondary.withValues(alpha: 0.7)),
      labelStyle: TextStyle(color: tokens.textSecondary),
      contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
      enabledBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: BorderSide(color: tokens.panelCardBorder),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: BorderSide(color: tokens.accentOrange, width: 1.4),
      ),
      errorBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: const BorderSide(color: Color(0xFFF87171)),
      ),
      focusedErrorBorder: OutlineInputBorder(
        borderRadius: BorderRadius.circular(12),
        borderSide: const BorderSide(color: Color(0xFFF87171), width: 1.4),
      ),
    ),
    // 【核心挂载】将自定义 `ThemeExtension` 注入 `ThemeData.extensions`，使全站所有组件均可 `context.flspTokens` 读取
    extensions: const <ThemeExtension<dynamic>>[tokens],
  );
}
