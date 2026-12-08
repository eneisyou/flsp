// =============================================================================
// 【文件定位】黑·青·橙电影配色主题与视觉变量定义（fl_pkg_widget/lib/src/theme/flsp_theme.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 视觉主题层（theme/）。
// - 【作用与原理】
//   本文件采用单一电影暗色模式（刻意不设突兀的明暗切换按钮），把全站统一的配色、渐变、字体工厂、
//   圆角与模糊半径收进 Material 3 的 `ThemeExtension<FlspThemeTokens>` 中：
//   主色板在黑曜石深暗（`#0A1115`）、深海松石青（`#113C46` 到 `#2DD4BF`）与暖日落橙（`#D97736` 到 `#FB923C`）
//   之间平滑过渡，避免大面积死黑块或普通白底卡片，让 3D 舞台、悬浮顶栏和右侧杂志面板彼此呼应。
// - 【依赖来源】
//   * 注册方：三个前端应用在 `MaterialApp.router(theme: buildFlspTheme())` 时调用本文件的 `buildFlspTheme()`，
//     把编译期常量 `FlspThemeTokens.cinematic` 放入 `ThemeData.extensions`；
//   * 读取方：`fl_pkg_widget` 全部组件与三套前端应用页面均通过 `context.flspTokens` 读取配色，
//     并通过 `FlspThemeContextX` 提供的断点属性判断移动端（`<768px`）、平板端（`768~1120px`）或桌面端（`>=1120px`）。
// - 【调用链路】
//   `MaterialApp(theme: buildFlspTheme())` ──▶ `Theme`（底层 `InheritedWidget`）──▶ 子树通过 `context.flspTokens` 就近读取。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

// 【分区】自定义 Material 3 主题扩展（配色、渐变、圆角与字体样式工厂）

/// 全站统一的黑·青·橙电影配色主题扩展类，挂载到 `ThemeData.extensions` 供整棵组件树共享。
///
/// 【作用与原理】为什么选择继承官方 `ThemeExtension<FlspThemeTokens>`，而不是写一个普通的全局静态颜色常量类？
/// 1. 它直接融入 Flutter 的 `Theme`（底层是 `InheritedWidget`）体系，子组件能就近读取，也支持在局部子树里单独覆盖主题；
/// 2. 实现 `lerp(other, t)` 后，如果将来用 `AnimatedTheme` 在两套配色之间切换，颜色、渐变、圆角和模糊半径都能自动按帧平滑过渡；
/// 3. 在 Widget 单元测试里可以直接通过 `MaterialApp(theme: ...)` 传入测试主题，不依赖全局可变状态。
// 【注解】@immutable（来自 `package:meta` / Flutter foundation）：要求静态分析器检查本类及子类的全部字段都是 `final` 只读，
//   保证 `FlspThemeTokens.cinematic` 可以作为编译期 `const` 单例被整棵组件树安全复用，不会中途被误改。
// 【规则级别】[框架强制] 所有 `ThemeExtension` 实现类都应保持完全不可变。
@immutable
class FlspThemeTokens extends ThemeExtension<FlspThemeTokens> {
  /// 创建一个不可变的配色主题配置实例，支持在编译期用 `const` 声明。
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

  // 【分区】五大基础电影色值（黑曜石深暗 -> 深海青 -> 流光青 -> 落日橙 -> 琥珀金）
  final Color obsidian;
  final Color deepTeal;
  final Color luminousCyan;
  final Color sunsetOrange;
  final Color amberGlow;

  // 【分区】核心复合背景与描边渐变
  /// Stage 1–3 全屏 3D 舞台背景渐变（左上黑曜石深暗 -> 中段深海青 -> 右下暖橙背光）。
  final LinearGradient stageGradient;

  /// Stage 2 右侧无卡片时间线的柔和暗青衬底遮罩，用来提高暖白文字在 3D 背景上的清晰度。
  final LinearGradient stageOverlayScrim;

  /// 顶部悬浮胶囊导航栏的半透明磨砂三色渐变压底，配合 `BackdropFilter` 透出背后流动色彩。
  final LinearGradient topBarSurface;

  /// 顶部悬浮胶囊导航栏的 `1px` 青到橙极细渐变外描边。
  final LinearGradient topBarBorder;

  /// 顶栏右侧主行动按钮（`AI 分身`）与导航激活圆点的高饱和青到橙渐变。
  final LinearGradient topBarCtaGradient;

  /// Stage 4 右侧 72% 杂志面板的主渐变背景，与左侧 28% 3D 舞台自然过渡而不生硬硬切。
  final LinearGradient panelSurface;

  // 【分区】局部玻璃卡片与极细分割线
  /// 半透明深青玻璃卡片底色，默认用于列表内卡片，免去大量卡片同时开启高斯模糊带来的性能开销。
  final Color panelCardSurface;

  /// 玻璃卡片默认的极细青色边框色。
  final Color panelCardBorder;

  /// 专栏之间 `1px` 竖向青到橙极细分割线渐变。
  final LinearGradient panelDivider;

  // 【分区】文字与语义强调色
  /// 暖米白主文字（`#F6F4EF`），比刺眼纯白 `#FFFFFF` 更贴合暖橙电影氛围，长时间阅读更舒适。
  final Color textPrimary;

  /// 雾青灰辅助文字（`#9BB5BC`），用于副标题、日期区间和次要说明信息。
  final Color textSecondary;

  /// 荧光青强调色（`#2DD4BF`），用于链接高亮、图标激活状态以及 3D 舞台左缘轮廓光。
  final Color accentCyan;

  /// 暖日落橙强调色（`#FB923C`），用于悬停边框、分类标签、时间线激活圆点以及 3D 舞台右缘轮廓光。
  final Color accentOrange;

  /// 深落日橙强调色（`#F97316`），用于高饱和按钮渐变的暖色终点。
  final Color accentOrangeDeep;

  // 【分区】形状与高斯模糊度量
  /// 全站标准卡片圆角半径（`16px`）。
  final double cardRadius;

  /// 磨砂玻璃高斯模糊半径（`sigmaX = sigmaY = 18.0`）。
  final double glassBlurSigma;

  /// 全站唯一的黑·青·橙电影配色编译期常量，整站直接共享同一块只读内存。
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

  /// 列表行间 `1px` 水平青到橙极细分割线渐变，直接复用 `panelDivider` 的颜色，只把方向改成从左到右。
  LinearGradient get horizontalDivider => LinearGradient(
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
    colors: panelDivider.colors,
  );

  /// 杂志风斜体衬线主标题样式工厂，用于 Stage 1 `About Eneisyou` 与 Stage 2 `Résumé` 标题。
  /// 内置多级字体回退列表（`Playfair Display -> Georgia -> Times New Roman -> serif`），离线环境下也能正常渲染衬线字形。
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

  /// 等宽数字与技术索引样式工厂，用于专栏编号 `01`–`04`、年份区间与技术栈胶囊标签。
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

  // 【注解】@override（Dart 内置注解）：覆写 `ThemeExtension.copyWith`，让局部页面可以通过 `tokens.copyWith(...)` 复制并微调部分主题参数。
  // 【规则级别】[框架强制] 继承 `ThemeExtension` 时必须实现 `copyWith` 方法。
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

  // 【注解】@override（Dart 内置注解）：覆写 `ThemeExtension.lerp`，在主题过渡动画进度 `t` 从 0.0 到 1.0 变化时，
  //   逐一计算每个颜色、渐变、圆角和模糊半径的中间插值结果。
  // 【规则级别】[框架强制] 继承 `ThemeExtension` 时必须实现 `lerp` 方法。
  @override
  FlspThemeTokens lerp(ThemeExtension<FlspThemeTokens>? other, double t) {
    if (other is! FlspThemeTokens) return this;
    return FlspThemeTokens(
      obsidian: Color.lerp(obsidian, other.obsidian, t)!,
      deepTeal: Color.lerp(deepTeal, other.deepTeal, t)!,
      luminousCyan: Color.lerp(luminousCyan, other.luminousCyan, t)!,
      sunsetOrange: Color.lerp(sunsetOrange, other.sunsetOrange, t)!,
      amberGlow: Color.lerp(amberGlow, other.amberGlow, t)!,
      stageGradient: LinearGradient.lerp(
        stageGradient,
        other.stageGradient,
        t,
      )!,
      stageOverlayScrim: LinearGradient.lerp(
        stageOverlayScrim,
        other.stageOverlayScrim,
        t,
      )!,
      topBarSurface: LinearGradient.lerp(
        topBarSurface,
        other.topBarSurface,
        t,
      )!,
      topBarBorder: LinearGradient.lerp(topBarBorder, other.topBarBorder, t)!,
      topBarCtaGradient: LinearGradient.lerp(
        topBarCtaGradient,
        other.topBarCtaGradient,
        t,
      )!,
      panelSurface: LinearGradient.lerp(panelSurface, other.panelSurface, t)!,
      panelCardSurface: Color.lerp(
        panelCardSurface,
        other.panelCardSurface,
        t,
      )!,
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

// 【分区】BuildContext 便捷扩展（主题令牌读取与三档屏幕宽度判断）

/// 为 `BuildContext` 增加快捷读取属性 `context.flspTokens` 以及移动端、平板、桌面端三档屏幕宽度判断。
extension FlspThemeContextX on BuildContext {
  /// 读取当前组件树上方最近的黑·青·橙配色主题；如果外层忘了注册，则安全回退到 `FlspThemeTokens.cinematic`。
  // 【Widget】Theme（Flutter 官方主题查找器）：沿组件树向上查找最近的 `Theme` 节点并取出 `FlspThemeTokens`，
  // 这样任意子组件都能直接写 `context.flspTokens` 拿到配色，而不需要把颜色参数一层层往下传。
  FlspThemeTokens get flspTokens =>
      Theme.of(this).extension<FlspThemeTokens>() ?? FlspThemeTokens.cinematic;

  /// 判断当前视口是否处于移动端宽度（`< 768px`），此时 Stage 4 改为「上方 30% 3D 舞台 + 下方 70% 内容区」的上下分栏。
  // 【Widget】MediaQuery.sizeOf（Flutter 官方细粒度视口尺寸读取）：只订阅屏幕宽高的变化。
  // 【避坑提醒】不要写成旧版的 `MediaQuery.of(this).size`，因为 `MediaQuery.of` 会同时监听软键盘高度、文字缩放和亮度变化，
  // 一旦手机弹出输入法键盘就会触发整个页面重绘；而 `sizeOf(this)` 依托 `InheritedModel` 只在窗口宽高变化时通知重建。
  // 【规则级别】[工程规范] 读取屏幕尺寸时统一使用 `MediaQuery.sizeOf(this)`。
  bool get isMobileViewport => MediaQuery.sizeOf(this).width < 768;

  /// 判断当前视口是否处于平板宽度（`768px <= width < 1120px`），此时顶部导航栏会开启横向滚动避免按钮挤出屏幕。
  bool get isTabletViewport {
    // 【Widget】MediaQuery.sizeOf（Flutter 官方细粒度视口尺寸读取）：只监听窗口宽高的变化来判断是否处于平板区间，避免软键盘弹出引起多余重绘。
    final width = MediaQuery.sizeOf(this).width;
    return width >= 768 && width < 1120;
  }

  /// 判断当前视口是否处于桌面宽屏（`>= 1120px`），完整展示左侧 28% 3D 舞台与右侧 72% 杂志画廊。
  bool get isDesktopViewport => MediaQuery.sizeOf(this).width >= 1120;
}

// 【分区】全站 Material 3 ThemeData 组装入口

/// 组装全站统一的黑·青·橙电影暗色 `ThemeData`，供三套前端应用的 `MaterialApp(theme: buildFlspTheme())` 使用。
ThemeData buildFlspTheme() {
  const tokens = FlspThemeTokens.cinematic;
  // 【作用与原理】以荧光青作为主色（primary）、落日橙作为副色（secondary）、琥珀金作为第三强调色（tertiary），
  // 让 Material 3 原生按钮、进度条和选中态自动契合全站电影视觉。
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
    // 跨平台中文字体回退列表（macOS 优先苹方 -> Linux/Web 思源黑体 -> Inter -> 系统默认无衬线字体）。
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
    // 统一全站输入框外观：所有 `TextField` 与 `TextFormField` 默认使用深青半透明底色，获得焦点时边框点亮为暖日落橙。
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
    // 把自定义主题扩展放进 `ThemeData.extensions`，整棵应用组件树就可以通过 `context.flspTokens` 读取。
    extensions: const <ThemeExtension<dynamic>>[tokens],
  );
}
