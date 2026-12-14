// =============================================================================
// 【文件定位】黑·青·橙电影配色主题与视觉变量定义（fl_pkg_widget/lib/src/theme/flsp_theme.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 视觉主题层（theme/）。
// - 【作用与原理】
//   本文件统一定义全站单一暗色视觉方案（不设明暗切换按钮），把基础色值、背景渐变、描边渐变、
//   圆角、高斯模糊半径与两套字体样式工厂收进 Material 3 官方扩展类 `ThemeExtension<FlspThemeTokens>` 中：
//   色板在黑曜石深暗（`#0A1115`）、深海松石青（`#113C46` 到 `#2DD4BF`）与暖日落橙（`#D97736` 到 `#FB923C`）
//   之间过渡，避免大面积纯黑块或白底卡片，让 3D 舞台、悬浮顶栏和右侧杂志面板保持一致的视觉基调。
// - 【依赖来源与调用链路】
//   * 注册方：三套客户端应用在各自根入口调用 `buildFlspTheme()` 并赋给 `MaterialApp.router(theme: ...)`：
//     - `fl_app_client_bloc/lib/main.dart`
//     - `fl_app_client_cubit/lib/main.dart`
//     - `fl_app_client_riverpod/lib/main.dart`
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 读取方：`fl_pkg_widget/lib/src/` 下几乎所有组件和视图均通过 `FlspThemeContextX` 提供的
//     `context.flspTokens` 读取配色，并通过 `isMobileViewport` / `isTabletViewport` / `isDesktopViewport` 判断三档屏幕宽度；
//   * 单测校验：`fl_pkg_widget/test/fl_pkg_widget_test.dart` 验证 `FlspThemeTokens` 注册、色值与 `lerp` 插值。
// - 【数据流向】
//   `buildFlspTheme()` 将 `FlspThemeTokens.cinematic` 挂载进 `ThemeData.extensions`
//   ──▶ `MaterialApp` 内部的 `Theme`（底层是 `InheritedWidget`）向下广播
//   ──▶ 任意子组件调用 `context.flspTokens` 就近读取。
// =============================================================================

// 引入 Dart 底层图形库 `dart:ui`，本文件使用其中的 `lerpDouble` 函数对 `double` 类型的圆角和模糊半径做线性插值。
import 'dart:ui';

// 引入拆分后的 Material 3 组件库 `material_ui`，提供 `ThemeExtension`、`ThemeData`、`ColorScheme`、`Color`、`LinearGradient`、`TextStyle`、`MediaQuery` 与 `@immutable`。
import 'package:material_ui/material_ui.dart';

// 【分区】自定义 Material 3 主题扩展（配色、渐变、圆角与字体样式工厂）

/// 全站统一的黑·青·橙电影配色主题扩展类，挂载到 `ThemeData.extensions` 供整棵组件树共享。
///
/// 【作用与原理】为什么继承官方 `ThemeExtension<FlspThemeTokens>`，而不是写一个普通的全局静态颜色常量类？
/// 1. 融入 Flutter 的 `Theme`（底层是 `InheritedWidget`）查找机制，子组件直接通过 `context.flspTokens` 读取，并支持在局部子树内单独覆写主题；
/// 2. 实现 `lerp(other, t)` 后，如果将来通过 `AnimatedTheme` 切换两套视觉主题，所有颜色、渐变、圆角和模糊半径都能自动逐帧平滑插值；
/// 3. 在组件测试中可通过 `MaterialApp(theme: ...)` 直接注入测试主题，不依赖全局可变状态。
// 【注解】@immutable（由 `material_ui` 转发自 `package:meta`）：
// - 实际效果：让 Dart 静态分析器启用 `must_be_immutable` 检查，要求本类及所有子类的全部实例字段都必须声明为 `final` 只读；
// - 等效写法：Dart 中没有与 `@immutable` 语义完全相同的替代注解；手动编写 `const` 构造器只能在编译期强制当前类字段为 `final`，
//   而无法把「不可变」约束继续传递到未来的子类；
// - 选用理由：配合 `const` 构造器既让 `FlspThemeTokens.cinematic` 成为编译期零分配单例，又保证任何子类都不会偷偷塞入可变字段。
// 【规则级别】《框架强制》 Material 3 要求所有 `ThemeExtension` 实现类保持完全不可变。
@immutable
class FlspThemeTokens extends ThemeExtension<FlspThemeTokens> {
  /// 创建一个不可变的配色主题令牌实例，支持在编译期用 `const` 声明（由下方 `FlspThemeTokens.cinematic` 与 `copyWith` / `lerp` 调用）。
  const FlspThemeTokens({
    // 黑曜石深暗底色，用于 `Scaffold` 背景和渐变最暗端，来自 `cinematic` 常量或 `copyWith` / `lerp`。
    required this.obsidian,
    // 深海松石青主暗调，用于 3D 舞台中段过渡和卡片悬停底色，来自 `cinematic` 常量或 `copyWith` / `lerp`。
    required this.deepTeal,
    // 流光青中间过渡色，用于 3D 舞台渐变高光段，来自 `cinematic` 常量或 `copyWith` / `lerp`。
    required this.luminousCyan,
    // 落日橙暖调，用于 3D 舞台右下背光段，来自 `cinematic` 常量或 `copyWith` / `lerp`。
    required this.sunsetOrange,
    // 琥珀金最亮暖调，用于 3D 舞台右下边缘最亮背光与高光点，来自 `cinematic` 常量或 `copyWith` / `lerp`。
    required this.amberGlow,
    // Stage 1–3 全屏 3D 舞台主背景线性渐变，被 `avatar_stage.dart` 绘制在第 1 层画布背景上。
    required this.stageGradient,
    // Stage 2 右侧无卡片履历时间线的暗青衬底遮罩渐变，被 `resume_timeline_overlay.dart` 用于提升文字可读性。
    required this.stageOverlayScrim,
    // 顶部悬浮胶囊导航栏半透明磨砂底色渐变，被 `floating_capsule_navbar.dart` 配合 `BackdropFilter` 使用。
    required this.topBarSurface,
    // 顶部悬浮胶囊导航栏 `1px` 青橙渐变外描边，被 `floating_capsule_navbar.dart` 与 `projects_section_view.dart` 横幅外框复用。
    required this.topBarBorder,
    // 高饱和青到橙行动按钮渐变，被顶栏「AI 分身」按钮、移动端选中标签、发送按钮和进度条填充条复用。
    required this.topBarCtaGradient,
    // Stage 4 右侧 72%（移动端底部 70%）杂志面板背景渐变，被 `portfolio_shell_view.dart` 的 `_EditorialPanelBackdrop` 读取。
    required this.panelSurface,
    // 面板内部卡片和输入框默认半透明深青底色，被 `glass_card.dart`、`editorial_column.dart` 与 `buildFlspTheme()` 的 `inputDecorationTheme` 读取。
    required this.panelCardSurface,
    // 面板内部卡片和输入框默认极细青色边框色，被 `glass_card.dart`、`editorial_column.dart` 与 `buildFlspTheme()` 读取。
    required this.panelCardBorder,
    // 桌面端专栏之间 `1px` 竖向青橙渐变分割线，被 `editorial_column.dart` 的 `EditorialColumn` 读取，并由 `horizontalDivider` 派生水平版。
    required this.panelDivider,
    // 全站暖米白主文字色（`#F6F4EF`），用于所有主标题与正文文本。
    required this.textPrimary,
    // 全站雾青灰辅助文字色（`#9BB5BC`），用于副标题、日期区间与次要标签。
    required this.textSecondary,
    // 全站荧光青强调色（`#2DD4BF`），用于链接高亮、激活图标、加载条与 3D 舞台左侧冷光。
    required this.accentCyan,
    // 全站暖日落橙强调色（`#FB923C`），用于悬停高亮边框、分类标签、时间线激活点与 3D 舞台右侧暖光。
    required this.accentOrange,
    // 全站深落日橙强调色（`#F97316`），用于高饱和渐变的暖色终点。
    required this.accentOrangeDeep,
    // 全站默认卡片圆角半径（像素，默认 `16.0`），被 `glass_card.dart` 与 `editorial_column.dart` 的 `FlspGlassSurface` 读取。
    required this.cardRadius,
    // 磨砂玻璃高斯模糊标准差（默认 `18.0`），被 `glass_card.dart` 与 `floating_capsule_navbar.dart` 传入 `ImageFilter.blur`。
    required this.glassBlurSigma,
  });

  // 【分区】五大基础电影色值（黑曜石深暗 -> 深海青 -> 流光青 -> 落日橙 -> 琥珀金）
  /// 黑曜石深暗底色（`#0A1115`），用于全局底层画布与最深阴影。
  final Color obsidian;

  /// 深海松石青（`#113C46`），用于舞台中段过渡与玻璃卡片悬停底色。
  final Color deepTeal;

  /// 流光青（`#1E7A82`），用于 3D 舞台背景中后段冷色提亮。
  final Color luminousCyan;

  /// 落日橙（`#D97736`），用于 3D 舞台背景右下暖色过渡。
  final Color sunsetOrange;

  /// 琥珀金（`#F59E0B`），用于 3D 舞台背景右下边缘强暖光。
  final Color amberGlow;

  // 【分区】核心复合背景与描边渐变
  /// Stage 1–3 全屏 3D 舞台背景渐变（左上黑曜石深暗 -> 中段深海青 -> 右下暖橙背光）。
  final LinearGradient stageGradient;

  /// Stage 2 右侧无卡片时间线的柔和暗青衬底遮罩，用来提高暖白文字在 3D 背景上的清晰度。
  final LinearGradient stageOverlayScrim;

  /// 顶部悬浮胶囊导航栏的半透明磨砂三色渐变底色，配合 `BackdropFilter` 透出背后色彩。
  final LinearGradient topBarSurface;

  /// 顶部悬浮胶囊导航栏与项目预览横幅共用的 `1px` 青到橙渐变外描边。
  final LinearGradient topBarBorder;

  /// 顶栏右侧「AI 分身」按钮、选中筛选胶囊、发送按钮与技能进度条共用的高饱和青橙渐变。
  final LinearGradient topBarCtaGradient;

  /// Stage 4 右侧 72% 杂志面板的主渐变背景，与左侧 28% 3D 舞台平滑衔接。
  final LinearGradient panelSurface;

  // 【分区】局部玻璃卡片与极细分割线
  /// 半透明深青玻璃卡片底色，默认用于列表卡片和输入框底面，免去大量卡片开启实时模糊的性能开销。
  final Color panelCardSurface;

  /// 玻璃卡片和输入框默认的极细淡青边框色。
  final Color panelCardBorder;

  /// 桌面端相邻专栏之间的 `1px` 竖向青橙渐变分割线。
  final LinearGradient panelDivider;

  // 【分区】文字与语义强调色
  /// 暖米白主文字（`#F6F4EF`），相比纯白 `#FFFFFF` 对比柔和，更贴合暖橙暗色界面。
  final Color textPrimary;

  /// 雾青灰辅助文字（`#9BB5BC`），用于副标题、日期区间和次要说明信息。
  final Color textSecondary;

  /// 荧光青强调色（`#2DD4BF`），用于链接高亮、图标激活状态以及 3D 舞台左缘冷光。
  final Color accentCyan;

  /// 暖日落橙强调色（`#FB923C`），用于悬停边框、分类标签、时间线激活圆点以及 3D 舞台右缘暖光。
  final Color accentOrange;

  /// 深落日橙强调色（`#F97316`），用于高饱和渐变的暖色终点。
  final Color accentOrangeDeep;

  // 【分区】形状与高斯模糊度量
  /// 全站标准卡片圆角半径（`16px`）。
  final double cardRadius;

  /// 磨砂玻璃高斯模糊半径（`sigmaX = sigmaY = 18.0`）。
  final double glassBlurSigma;

  /// 全站唯一的黑·青·橙配色编译期常量单例，整站直接共享同一块只读内存，零运行时重复分配。
  static const FlspThemeTokens cinematic = FlspThemeTokens(
    // 深暗黑曜石主底色，带轻微青色调，避免纯黑 `#000000` 的生硬感。
    obsidian: Color(0xFF0A1115),
    // 深海松石青，用于衔接黑曜石底色和流光青。
    deepTeal: Color(0xFF113C46),
    // 流光青中段提亮色。
    luminousCyan: Color(0xFF1E7A82),
    // 暖落日橙，为画面注入暖色对比。
    sunsetOrange: Color(0xFFD97736),
    // 琥珀金，用于背景右下角最亮暖光尾端。
    amberGlow: Color(0xFFF59E0B),
    // 从左上角到右下角的 5 色全屏舞台对角渐变，停靠点与 `fl_app_client_*/web/index.html` 预铺首屏背景保持一致。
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
    // 从左侧 32% 处完全透明渐变到右侧 52% 不透明度暗青，只压暗 Stage 2 右侧文字背景，不遮挡左侧人物。
    stageOverlayScrim: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0x000A1115), Color(0x850A181E)],
      stops: <double>[0.32, 1.0],
    ),
    // 顶栏从左到右由半透明黑曜石过渡到深海青再到暗棕橙，兼顾文字对比度与磨砂通透感。
    topBarSurface: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0xC70A1216), Color(0xB80F343C), Color(0xAD3E2214)],
      stops: <double>[0.0, 0.55, 1.0],
    ),
    // 顶栏与横幅外描边：左侧 35% 荧光青过渡到右侧 45% 深落日橙。
    topBarBorder: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0x592DD4BF), Color(0x73F97316)],
    ),
    // 高饱和主行动按钮渐变：青绿 `#14B8A6` 到深落日橙 `#F97316`，搭配深黑文字确保可读性。
    topBarCtaGradient: LinearGradient(
      begin: Alignment.centerLeft,
      end: Alignment.centerRight,
      colors: <Color>[Color(0xFF14B8A6), Color(0xFFF97316)],
    ),
    // Stage 4 右侧杂志面板 4 色斜向暗渐变：左上深黑暗青保证文字高对比，右下微暖呼应整体色板。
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
    // 卡片默认 56% 不透明度深青底色。
    panelCardSurface: Color(0x8F0E2229),
    // 卡片默认 18% 不透明度荧光青边框色。
    panelCardBorder: Color(0x2E2DD4BF),
    // 桌面端专栏间 14% 不透明度青橙竖向细线渐变。
    panelDivider: LinearGradient(
      begin: Alignment.topCenter,
      end: Alignment.bottomCenter,
      colors: <Color>[Color(0x242DD4BF), Color(0x24F97316)],
    ),
    // 暖米白主文字色。
    textPrimary: Color(0xFFF6F4EF),
    // 雾青灰辅助文字色。
    textSecondary: Color(0xFF9BB5BC),
    // 荧光青主强调色。
    accentCyan: Color(0xFF2DD4BF),
    // 暖日落橙次强调色。
    accentOrange: Color(0xFFFB923C),
    // 深落日橙渐变尾色。
    accentOrangeDeep: Color(0xFFF97316),
    // 标准卡片圆角 16px。
    cardRadius: 16,
    // 磨砂模糊标准差 18px。
    glassBlurSigma: 18,
  );

  /// 列表行间 `1px` 水平青到橙极细分割线渐变，直接复用 `panelDivider` 的双端色值，仅将方向改为从左到右
  ///（被 `fl_pkg_widget/lib/src/components/editorial_column.dart` 和 `projects_section_view.dart` 使用）。
  LinearGradient get horizontalDivider => LinearGradient(
    begin: Alignment.centerLeft,
    end: Alignment.centerRight,
    colors: panelDivider.colors,
  );

  /// 杂志风斜体衬线主标题样式工厂，用于 Stage 1 `About <Name>`（`portfolio_shell_view.dart`）与 Stage 2 `Résumé`（`resume_timeline_overlay.dart`）标题。
  /// 内置多级字体回退列表（`Playfair Display -> Georgia -> Times New Roman -> serif`），离线环境下无网络字体也能渲染衬线字形。
  TextStyle displaySerifStyle({
    // 目标字号（逻辑像素，默认 `52`，调用方常按移动端和桌面端传入不同字号）。
    double fontSize = 52,
    // 字重（默认 `FontWeight.w500` 中等粗细）。
    FontWeight fontWeight = FontWeight.w500,
    // 字体倾斜样式（默认 `FontStyle.italic` 斜体，呈现杂志封面主标题风格）。
    FontStyle fontStyle = FontStyle.italic,
    // 文字颜色；未传入时默认回退为当前主题的 `textPrimary` 暖米白。
    Color? color,
    // 行高倍数（默认 `1.12`，适合大号展示标题紧凑排版）。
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

  /// 等宽数字与技术索引样式工厂，用于专栏编号 `01`–`04`、履历年份区间、计数徽标、技术栈标签与状态角标。
  TextStyle monoStyle({
    // 目标字号（逻辑像素，默认 `12`）。
    double fontSize = 12,
    // 字重（默认 `FontWeight.w500`，强调数字或激活态时调用方可传 `FontWeight.w700`）。
    FontWeight fontWeight = FontWeight.w500,
    // 文字颜色；未传入时默认回退为 `textSecondary` 雾青灰。
    Color? color,
    // 字符间距（默认 `0.8`，增强全大写等宽眉标与编号的辨识度）。
    double letterSpacing = 0.8,
  }) => TextStyle(
    fontFamily: 'JetBrains Mono',
    fontFamilyFallback: const <String>['Menlo', 'SF Mono', 'monospace'],
    fontSize: fontSize,
    fontWeight: fontWeight,
    color: color ?? textSecondary,
    letterSpacing: letterSpacing,
  );

  // 【注解】@override（Dart 内置常量注解，来自 `dart:core`）：
  // - 实际效果：校验当前方法签名与父类 `ThemeExtension.copyWith` 一致，避免拼错方法名导致父类抽象方法未实现；
  // - 等效写法：无替代注解；省略 `@override` 语法上合法，但会触发 `flutter_lints` 的 `annotate_overrides` 静态警告；
  // - 选用理由：遵循 Dart 官方规范，让父类接口变更时第一时间暴露编译错误。
  // 【规则级别】《框架强制》 继承 `ThemeExtension` 时必须实现 `copyWith` 方法以支持不可变对象的局部覆写。
  @override
  FlspThemeTokens copyWith({
    // 可选替换的黑曜石深暗色；为 `null` 时保留当前实例的 `obsidian`。
    Color? obsidian,
    // 可选替换的深海松石青；为 `null` 时保留当前实例的 `deepTeal`。
    Color? deepTeal,
    // 可选替换的流光青；为 `null` 时保留当前实例的 `luminousCyan`。
    Color? luminousCyan,
    // 可选替换的落日橙；为 `null` 时保留当前实例的 `sunsetOrange`。
    Color? sunsetOrange,
    // 可选替换的琥珀金；为 `null` 时保留当前实例的 `amberGlow`。
    Color? amberGlow,
    // 可选替换的 3D 舞台背景渐变；为 `null` 时保留 `stageGradient`。
    LinearGradient? stageGradient,
    // 可选替换的 Stage 2 时间线衬底遮罩；为 `null` 时保留 `stageOverlayScrim`。
    LinearGradient? stageOverlayScrim,
    // 可选替换的顶部导航栏磨砂底色渐变；为 `null` 时保留 `topBarSurface`。
    LinearGradient? topBarSurface,
    // 可选替换的顶部导航栏外描边渐变；为 `null` 时保留 `topBarBorder`。
    LinearGradient? topBarBorder,
    // 可选替换的高饱和行动按钮渐变；为 `null` 时保留 `topBarCtaGradient`。
    LinearGradient? topBarCtaGradient,
    // 可选替换的 Stage 4 杂志面板背景渐变；为 `null` 时保留 `panelSurface`。
    LinearGradient? panelSurface,
    // 可选替换的玻璃卡片底色；为 `null` 时保留 `panelCardSurface`。
    Color? panelCardSurface,
    // 可选替换的玻璃卡片边框色；为 `null` 时保留 `panelCardBorder`。
    Color? panelCardBorder,
    // 可选替换的桌面端专栏竖向分割线渐变；为 `null` 时保留 `panelDivider`。
    LinearGradient? panelDivider,
    // 可选替换的主文字颜色；为 `null` 时保留 `textPrimary`。
    Color? textPrimary,
    // 可选替换的辅助文字颜色；为 `null` 时保留 `textSecondary`。
    Color? textSecondary,
    // 可选替换的荧光青强调色；为 `null` 时保留 `accentCyan`。
    Color? accentCyan,
    // 可选替换的暖日落橙强调色；为 `null` 时保留 `accentOrange`。
    Color? accentOrange,
    // 可选替换的深落日橙强调色；为 `null` 时保留 `accentOrangeDeep`。
    Color? accentOrangeDeep,
    // 可选替换的标准卡片圆角半径；为 `null` 时保留 `cardRadius`。
    double? cardRadius,
    // 可选替换的磨砂玻璃模糊标准差；为 `null` 时保留 `glassBlurSigma`。
    double? glassBlurSigma,
  }) {
    // 构造全新的 `FlspThemeTokens` 实例，仅覆盖调用方明确传入的非空属性，其余字段沿用原值。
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

  // 【注解】@override（Dart 内置常量注解）：覆写 `ThemeExtension.lerp`，供 Flutter `AnimatedTheme`
  // 以及 `fl_pkg_widget/test/fl_pkg_widget_test.dart` 计算两套主题在过渡进度 `t` 处的中间状态；无等效替代注解。
  // 【规则级别】《框架强制》 继承 `ThemeExtension` 时必须实现 `lerp` 方法。
  @override
  FlspThemeTokens lerp(
    // 目标主题扩展实例（由 Flutter `ThemeData.lerp` 传入，可能为 `null` 或其他类型，因此先用 `is!` 防御）。
    ThemeExtension<FlspThemeTokens>? other,
    // 线性插值进度，由动画驱动在 `0.0`（完全等于 `this`）到 `1.0`（完全等于 `other`）之间变化。
    double t,
  ) {
    // 若目标扩展不是 `FlspThemeTokens`（例如目标主题未注册本扩展），直接原样返回当前实例，避免强转崩溃。
    if (other is! FlspThemeTokens) return this;
    // 逐字段调用 `Color.lerp`、`LinearGradient.lerp` 与 `lerpDouble` 计算中间过渡值；
    // 因两侧字段均为非空，所以对返回值使用 `!` 断言非空是安全的。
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

/// 为 `BuildContext` 增加快捷读取属性 `context.flspTokens` 以及移动端、平板、桌面端三档屏幕宽度断点判断。
extension FlspThemeContextX on BuildContext {
  /// 读取当前组件树上方最近注册的 `FlspThemeTokens`；若某测试忘记给 `MaterialApp` 挂载 `buildFlspTheme()`，
  /// 则自动回退到编译期默认常量 `FlspThemeTokens.cinematic`，确保永不报空指针。
  // 【Widget】Theme（Flutter 官方主题查询接口）：沿 Element 树向上查找最近的 `Theme` 节点，
  // 让任意深度的子组件直接用 `context.flspTokens` 读取配色，免去把主题参数逐层透传。
  FlspThemeTokens get flspTokens =>
      Theme.of(this).extension<FlspThemeTokens>() ?? FlspThemeTokens.cinematic;

  /// 判断当前视口是否处于移动端宽度（`< 768px`），用于让 `PortfolioShellView` 切换为「上方 30% 3D 舞台 + 下方 70% 标签面板」，
  /// 以及让 `FloatingCapsuleNavbar` 折叠为紧凑菜单按钮。
  // 【Widget】MediaQuery.sizeOf（Flutter 官方细粒度视口尺寸读取）：依托 `InheritedModel` 仅订阅窗口宽高变化。
  // 【避坑提醒】切勿写成旧版 `MediaQuery.of(this).size`，否则弹出软键盘或改变文字缩放都会触发整棵页面树重建。
  // 【规则级别】《工程规范》 读取窗口宽高时统一使用 `MediaQuery.sizeOf(this)`。
  bool get isMobileViewport => MediaQuery.sizeOf(this).width < 768;

  /// 判断当前视口是否处于平板宽度（`768px <= width < 1120px`），被 `FloatingCapsuleNavbar` 用于开启章节导航横向滚动避免拥挤。
  bool get isTabletViewport {
    // 仅订阅窗口宽度变化，不订阅 `viewInsets`（键盘高度）等其他字段。
    final width = MediaQuery.sizeOf(this).width;
    // 宽度落在 `[768, 1120)` 左闭右开区间时判定为平板端。
    return width >= 768 && width < 1120;
  }

  /// 判断当前视口是否处于桌面宽屏（`>= 1120px`），此时完整展示左侧 28% 3D 舞台与右侧 72% 四专栏横向画廊。
  bool get isDesktopViewport => MediaQuery.sizeOf(this).width >= 1120;
}

// 【分区】全站 Material 3 ThemeData 组装入口

/// 组装全站统一的黑·青·橙暗色 `ThemeData`，被以下入口挂载到 `MaterialApp` / `MaterialApp.router`：
/// - `fl_app_client_bloc/lib/main.dart`
/// - `fl_app_client_cubit/lib/main.dart`
/// - `fl_app_client_riverpod/lib/main.dart`
/// - `fl_pkg_widget/test/fl_pkg_widget_test.dart`
ThemeData buildFlspTheme() {
  // 直接引用编译期常量 `FlspThemeTokens.cinematic`，零额外对象分配。
  const tokens = FlspThemeTokens.cinematic;
  // 【作用与原理】把荧光青设为 Material 3 主色（`primary`）、暖日落橙设为副色（`secondary`）、琥珀金设为第三色（`tertiary`），
  // 这样原生输入框光标、进度条、`SnackBar` 与按钮高亮状态会自动匹配全站三色视觉规范。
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

  // 返回完整 Material 3 暗色主题，并把 `tokens` 注册进 `extensions` 列表供 `context.flspTokens` 读取。
  return ThemeData(
    // 强制开启 Material 3 设计体系，以完整支持 `ThemeExtension`、新版 `ColorScheme` 与组件圆角规范。
    useMaterial3: true,
    // 固定使用暗色亮度模式，确保系统级控件（如滚动条与选择高亮）均采用暗底浅字。
    brightness: Brightness.dark,
    // 挂载上方定制的黑·青·橙三色 `ColorScheme`。
    colorScheme: colorScheme,
    // 把所有 `Scaffold` 的默认页面底色设为曜石黑 `#0A1115`，防止路由切换间隙闪白。
    scaffoldBackgroundColor: tokens.obsidian,
    // 跨平台中文字体回退链：macOS 优先苹方，Linux / Web 依次回退思源黑体、Inter、Helvetica Neue 与系统默认无衬线字体。
    fontFamily: 'PingFang SC',
    fontFamilyFallback: const <String>[
      'Noto Sans SC',
      'Inter',
      'Helvetica Neue',
      'sans-serif',
    ],
    // 统一 Material 3 标准文字层级（大标题到正文与标签），默认使用暖米白主字色与雾青灰副字色。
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
    // 统一全站表单输入框默认外观（供 `visitor_section_view.dart` 的 `TextFormField` 自动继承）：
    // 常态深青半透明底色配淡青细框，获得焦点时点亮暖日落橙边框，校验失败时切换为柔和珊瑚红边框。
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
    // 注册自定义主题扩展实例 `tokens`，整棵组件树从此可以通过 `context.flspTokens` 读取全部电影视觉令牌。
    extensions: const <ThemeExtension<dynamic>>[tokens],
  );
}
