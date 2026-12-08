// =============================================================================
// 【文件定位】全站顶部常驻悬浮胶囊导航栏（fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 导航组件（navbar/）。
// - 【作用与原理】
//   本组件始终通过 `SafeArea` 悬停在屏幕正上方，不会随内容滚动消失：
//   外层用 `1px` 内边距加青橙渐变底色拼出极细渐变边框，内层套 `ClipRRect` 与 `BackdropFilter` 实现
//   全站唯一常驻的高斯磨砂玻璃效果；内容包含左侧品牌标识、中央 5 个章节按钮、可选 GitHub 图标与右侧
//   高饱和青橙主按钮「`AI 分身`」；移动端（`<768px`）自动把中间章节折叠为当前章节徽标，保持单行清爽。
//   点击任意项时不会生硬跳转，而是通过 `onChapterSelected` 通知外层调用 `NarrativeScrollController.animateToChapter`
//   完整快进或倒放沿途的 3D 环绕、停靠与横滑过渡画面。
// - 【依赖来源】
//   * `activeChapter`：由 `PortfolioShellView` 监听 `NarrativeScrollController.activeChapter` 实时传入；
//   * `onChapterSelected`、`onGithubTap`：由 `PortfolioShellView` 与三套前端应用的顶层页面传入回调函数。
// - 【数据流向】
//   `NarrativeScrollController.activeChapter` ──▶ `FloatingCapsuleNavbar` 点亮对应激活圆点；
//   用户点击章节或品牌 ──▶ `onChapterSelected(chapter)` ──▶ `PortfolioShellView` 触发平滑快进/倒放并同步浏览器路由。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

import '../stage/narrative_scroll_controller.dart';
import '../testing/flsp_test_keys.dart';
import '../theme/flsp_theme.dart';

// 【分区】顶部悬浮磨砂胶囊导航栏

/// 全站常驻悬浮胶囊导航栏，跨越 4 个叙事阶段提供平滑快进跳转入口，并自动适配桌面、平板与移动端三档宽度。
///
/// 【作用与原理】顶栏本身不保存可变状态（`activeChapter` 由父组件实时传入），因此写成纯 `StatelessWidget`；
/// 仅把需要独立鼠标悬停动效的章节按钮与主行动按钮拆成私有 `StatefulWidget`，这样悬停单个按钮时只重绘那个按钮，不会牵连整条导航栏。
class FloatingCapsuleNavbar extends StatelessWidget {
  const FloatingCapsuleNavbar({
    super.key,
    required this.activeChapter,
    required this.onChapterSelected,
    this.brandName = 'eneisyou',
    this.onGithubTap,
  });

  /// 当前激活的叙事章节，用来高亮对应的导航项和圆点。
  final NarrativeChapter activeChapter;

  /// 点击品牌名、章节按钮或右侧 `AI 分身` 按钮时触发的回调。
  final ValueChanged<NarrativeChapter> onChapterSelected;

  /// 左侧品牌主名称（默认 `'eneisyou'`，后面会自动拼上暖橙色 `.me` 后缀）。
  final String brandName;

  /// 可选 GitHub 外链点击回调；传 `null` 时自动隐藏该图标按钮。
  final VoidCallback? onGithubTap;

  /// 桌面端居中排列的 5 个标准章节快捷项（第 6 项 `twin` 升级为最右侧的高饱和主按钮）。
  static const List<NarrativeChapter> _centerChapters = <NarrativeChapter>[
    NarrativeChapter.intro,
    NarrativeChapter.resume,
    NarrativeChapter.projects,
    NarrativeChapter.skills,
    NarrativeChapter.contact,
  ];

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，构建带流光描边和毛玻璃模糊的悬浮胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】SafeArea（Flutter 官方安全区避让组件）：自动留出顶部状态栏和刘海屏高度；因为顶栏只停在上方，把 `bottom` 设为 `false` 不占用底部空间。
    return SafeArea(
      bottom: false,
      // 【Widget】Padding（Flutter 官方留白组件）：给悬浮胶囊四周加上距顶 16 像素以及随屏幕宽度调整的左右安全边距。
      child: Padding(
        padding: EdgeInsets.only(
          top: 16,
          left: isMobile ? 14 : 24,
          right: isMobile ? 14 : 24,
        ),
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：用 `Alignment.topCenter` 把胶囊停在顶部正中，并把外层紧约束放松，让内部限宽容器按自然宽度收缩。
        child: Align(
          alignment: Alignment.topCenter,
          // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把胶囊最大宽度封顶在桌面 880 像素、移动 540 像素，防止超宽屏上被拉长失衡。
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: isMobile ? 540 : 880),
            // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把顶栏的毛玻璃和悬停动画隔离到独立渲染层，不与底层每帧运动的 3D 舞台互相拖累重绘。
            child: RepaintBoundary(
              // 【Widget】Container（Flutter 官方装饰容器）：因为原生边框不支持渐变，这里用 1 像素内边距配青橙渐变底色，
              // 再把圆角毛玻璃主体严密叠在里面，刚好露出 1 像素渐变外描边，同时挂上三向电影投影。
              child: Container(
                height: 54,
                padding: const EdgeInsets.all(1),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(999),
                  gradient: tokens.topBarBorder,
                  boxShadow: <BoxShadow>[
                    // 底部深黑主阴影：拉开顶栏离地悬浮层次
                    BoxShadow(
                      color: tokens.obsidian.withValues(alpha: 0.48),
                      blurRadius: 28,
                      offset: const Offset(0, 10),
                    ),
                    // 左下荧光青环境反光
                    BoxShadow(
                      color: tokens.accentCyan.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(-6, 4),
                    ),
                    // 右下暖日落橙环境反光
                    BoxShadow(
                      color: tokens.accentOrange.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(6, 4),
                    ),
                  ],
                ),
                // 【Widget】ClipRRect（Flutter 官方圆角裁剪组件）：必须紧贴包在 `BackdropFilter` 外层把模糊范围裁在胶囊轮廓内，防止高斯模糊漏出边界糊掉整屏。
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(999),
                  // 【Widget】BackdropFilter（Flutter 官方实时背景滤镜组件）：全站唯一常驻的高斯磨砂玻璃实例，实时柔化背后流动的 3D 舞台光影。
                  child: BackdropFilter(
                    filter: ImageFilter.blur(
                      sigmaX: tokens.glassBlurSigma,
                      sigmaY: tokens.glassBlurSigma,
                    ),
                    // 【Widget】Container（Flutter 官方装饰容器）：铺设半透明 `topBarSurface` 三色渐变压底，并按屏幕宽度调整左右内边距。
                    child: Container(
                      padding: EdgeInsets.symmetric(
                        horizontal: isMobile ? 12 : 16,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarSurface,
                      ),
                      // 【Widget】Row（Flutter 官方水平线性布局）：设置 `MainAxisSize.min` 让胶囊按内容紧凑收拢，从左到右依次摆放品牌、章节项、细竖线、源码图标与主按钮。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】_BrandButton（本文件私有左侧品牌标识按钮）：点击后通过 `onChapterSelected` 平滑倒放回到开场第一幕。
                          _BrandButton(
                            key: FlspTestKeys.navBrandButton,
                            brandName: brandName,
                            onTap: () =>
                                onChapterSelected(NarrativeChapter.intro),
                          ),
                          if (!isMobile) ...<Widget>[
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在品牌标识与中央章节栏之间留出 14 像素间距。
                            const SizedBox(width: 14),
                            // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：宽屏下按内容自然紧凑展示，平板窄屏空间不足时主动收窄宽度把多余项交给内部横向滚动处理。
                            Flexible(
                              // 【Widget】SingleChildScrollView（Flutter 官方单子滚动视口）：只放五个轻量按钮，在平板窄屏下支持左右平滑滚动且不占额外高度。
                              child: SingleChildScrollView(
                                scrollDirection: Axis.horizontal,
                                // 【Widget】Row（Flutter 官方水平线性布局）：把开场、经历、项目、技能、邀约五个快捷跳转按钮横向紧贴排开。
                                child: Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: <Widget>[
                                    for (final chapter in _centerChapters)
                                      // 【Widget】_NavChapterItem（本文件私有单个章节按钮）：自带独立悬停底光和激活圆点伸缩动画。
                                      _NavChapterItem(
                                        key: FlspTestKeys.navChapter(
                                          chapter.name,
                                        ),
                                        chapter: chapter,
                                        isActive: activeChapter == chapter,
                                        onTap: () => onChapterSelected(chapter),
                                      ),
                                  ],
                                ),
                              ),
                            ),
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在中央章节栏与细竖线之间隔出 12 像素水平间距。
                            const SizedBox(width: 12),
                            // 【Widget】Container（Flutter 官方装饰盒组件）：画出 1 像素宽、20 像素高的青橙渐变竖线，分隔章节区与右侧操作区。
                            Container(
                              width: 1,
                              height: 20,
                              decoration: BoxDecoration(
                                gradient: tokens.panelDivider,
                              ),
                            ),
                            if (onGithubTap != null) ...<Widget>[
                              // 【Widget】SizedBox（Flutter 官方固定留白盒）：在竖线与 GitHub 源码图标之间隔出 6 像素间距。
                              const SizedBox(width: 6),
                              // 【Widget】Tooltip（Flutter 官方悬停文字提示组件）：鼠标停在代码图标上时弹出 `'GitHub'` 提示并兼顾无障碍读屏。
                              Tooltip(
                                message: 'GitHub',
                                // 【Widget】InkWell（Flutter 官方 Material 水波纹点击组件）：为纯图标按钮提供圆形按压水波纹反馈并触发 `onGithubTap`。
                                child: InkWell(
                                  onTap: onGithubTap,
                                  borderRadius: BorderRadius.circular(999),
                                  // 【Widget】Padding（Flutter 官方留白组件）：在 18 像素图标四周各扩展 8 像素点击热区，便于鼠标和手指精准点中。
                                  child: Padding(
                                    padding: const EdgeInsets.all(8),
                                    // 【Widget】Icon（Flutter 官方矢量图标组件）：绘制代码尖括号图标代表 GitHub 源码入口。
                                    child: Icon(
                                      Icons.code_rounded,
                                      size: 18,
                                      color: tokens.textSecondary,
                                    ),
                                  ),
                                ),
                              ),
                            ],
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在右侧主行动按钮前面空出 8 像素间距。
                            const SizedBox(width: 8),
                          ] else ...<Widget>[
                            // 移动端 `<768px` 精简布局：仅保留品牌、当前章节徽标与右侧 AI 分身按钮。
                            // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：吃满中间空隙，把当前章节徽标和主按钮稳稳推向右侧。
                            const Spacer(),
                            // 【Widget】Text（Flutter 官方文本组件）：在移动端以荧光青等宽字体简洁显示当前所在章节名称。
                            Text(
                              activeChapter.label,
                              style: tokens.monoStyle(
                                fontSize: 11,
                                color: tokens.accentCyan,
                              ),
                            ),
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在移动端章节徽标与右侧主按钮之间隔出 10 像素间距。
                            const SizedBox(width: 10),
                          ],
                          // 【Widget】_AiTwinCtaButton（本文件私有右侧高饱和主按钮）：点击后平滑快进跳转到 `04 AI 分身` 专栏。
                          _AiTwinCtaButton(
                            key: FlspTestKeys.navTwinCta,
                            isActive: activeChapter == NarrativeChapter.twin,
                            onTap: () =>
                                onChapterSelected(NarrativeChapter.twin),
                          ),
                        ],
                      ),
                    ),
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

// 【分区】左侧品牌标识按钮

/// 顶栏左侧品牌按钮，组合青橙星芒圆章与双色域名文字，点击后平滑倒放回到开场第一幕。
class _BrandButton extends StatelessWidget {
  const _BrandButton({super.key, required this.brandName, required this.onTap});

  final String brandName;
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，组装手型光标、点击热区与品牌图文行。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：指针滑入品牌区域时切换成手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应品牌点击并设为 `HitTestBehavior.opaque`，让图标和文字间的空隙也能响应。
      child: GestureDetector(
        onTap: onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】Row（Flutter 官方水平线性布局）：按内容自然宽度紧凑排列圆形星芒徽章与双色品牌域名。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Container（Flutter 官方装饰盒组件）：画出 `26x26` 的圆形青橙渐变徽章底盘并带淡荧光青光晕。
            Container(
              width: 26,
              height: 26,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                gradient: tokens.topBarCtaGradient,
                boxShadow: <BoxShadow>[
                  BoxShadow(
                    color: tokens.accentCyan.withValues(alpha: 0.35),
                    blurRadius: 10,
                  ),
                ],
              ),
              // 【Widget】Center（Flutter 官方居中容器）：把 14 像素星芒图标稳稳居中放在圆形徽章里。
              child: const Center(
                // 【Widget】Icon（Flutter 官方矢量图标组件）：用编译期常量渲染深曜石色星芒图标。
                child: Icon(
                  Icons.auto_awesome_rounded,
                  size: 14,
                  color: Color(0xFF091114),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在星芒圆章与品牌名称之间留出 9 像素水平间距。
            const SizedBox(width: 9),
            // 【Widget】Text（Flutter 官方文本组件）：渲染 15 像素粗体暖米白色品牌主名称。
            Text(
              brandName,
              style: TextStyle(
                color: tokens.textPrimary,
                fontSize: 15,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.2,
              ),
            ),
            // 【Widget】Text（Flutter 官方文本组件）：紧贴主名称后渲染暖日落橙等宽域名后缀 `.me`。
            Text(
              '.me',
              style: tokens.monoStyle(
                fontSize: 12,
                color: tokens.accentOrange,
                fontWeight: FontWeight.w600,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

// 【分区】中央章节快捷按钮

/// 单个导航章节胶囊按钮，独立维护 `_hovered` 状态并组合胶囊底色与激活光点两层隐式动画，避免悬停时重绘整条顶栏。
class _NavChapterItem extends StatefulWidget {
  const _NavChapterItem({
    super.key,
    required this.chapter,
    required this.isActive,
    required this.onTap,
  });

  final NarrativeChapter chapter;
  final bool isActive;
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建独立管理悬停状态的私有 State。
  @override
  State<_NavChapterItem> createState() => _NavChapterItemState();
}

class _NavChapterItemState extends State<_NavChapterItem> {
  bool _hovered = false;

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，渲染带隐式底光与伸缩发光圆点的章节胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final highlighted = widget.isActive || _hovered;

    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：单独追踪这一个按钮的移入与移出，只刷新自身状态不连累其他按钮。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应整个胶囊区域的点击并回调外部 `onTap` 跳转对应章节。
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200 毫秒内平滑切换透明、6% 暖白悬停底色和 14% 荧光青激活底色。
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          curve: Curves.easeOutCubic,
          margin: const EdgeInsets.symmetric(horizontal: 2),
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 7),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            color: widget.isActive
                ? tokens.accentCyan.withValues(alpha: 0.14)
                : _hovered
                ? tokens.textPrimary.withValues(alpha: 0.06)
                : Colors.transparent,
          ),
          // 【Widget】Row（Flutter 官方水平线性布局）：把左侧会滑出收拢的发光圆点与右侧章节中文标签紧贴排成一行。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器）：激活时在 220 毫秒内把圆点宽度与右边距从 0 撑开到 6 像素并点亮暖橙光晕，失活时平滑收拢归零。
              AnimatedContainer(
                duration: const Duration(milliseconds: 220),
                width: widget.isActive ? 6 : 0,
                height: 6,
                margin: EdgeInsets.only(right: widget.isActive ? 6 : 0),
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: tokens.topBarCtaGradient,
                  boxShadow: widget.isActive
                      ? <BoxShadow>[
                          BoxShadow(
                            color: tokens.accentOrange.withValues(alpha: 0.65),
                            blurRadius: 8,
                          ),
                        ]
                      : null,
                ),
              ),
              // 【Widget】Text（Flutter 官方文本组件）：渲染章节中文名称，激活或悬停时提亮为暖米白色，激活时额外加粗。
              Text(
                widget.chapter.label,
                style: TextStyle(
                  color: highlighted
                      ? tokens.textPrimary
                      : tokens.textSecondary,
                  fontSize: 13,
                  fontWeight: widget.isActive
                      ? FontWeight.w600
                      : FontWeight.w400,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// 【分区】右侧 AI 分身主行动按钮

/// 顶栏最右侧高饱和青橙主行动按钮，用于一键快进跳往 `04 AI 分身` 对话专栏，悬停或激活时自动增强暖橙外发光。
class _AiTwinCtaButton extends StatefulWidget {
  const _AiTwinCtaButton({
    super.key,
    required this.isActive,
    required this.onTap,
  });

  final bool isActive;
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建独立管理悬停状态的私有 State。
  @override
  State<_AiTwinCtaButton> createState() => _AiTwinCtaButtonState();
}

class _AiTwinCtaButtonState extends State<_AiTwinCtaButton> {
  bool _hovered = false;

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，渲染带隐式外发光过渡的高对比度胶囊按钮。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：指针滑入时切为手型光标并点亮更强的暖橙外发光。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并调用外部 `onTap` 跳往 AI 分身专栏。
      child: GestureDetector(
        onTap: widget.onTap,
        // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200 毫秒内平滑调整暖橙投影的透明度与模糊半径，给出精致的悬停反馈。
        child: AnimatedContainer(
          duration: const Duration(milliseconds: 200),
          curve: Curves.easeOutCubic,
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(999),
            gradient: tokens.topBarCtaGradient,
            boxShadow: <BoxShadow>[
              BoxShadow(
                color: tokens.accentOrange.withValues(
                  alpha: _hovered || widget.isActive ? 0.45 : 0.24,
                ),
                blurRadius: _hovered || widget.isActive ? 16 : 10,
                offset: const Offset(0, 2),
              ),
            ],
          ),
          // 【Widget】Row（Flutter 官方水平线性布局）：声明为编译期常量，横向紧贴排列声波图标与 `'AI 分身'` 文案，避免外发光动画重绘时反复重建内部图文。
          child: const Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon（Flutter 官方矢量图标组件）：渲染深曜石色声波律动图标，直观象征实时对话分身。
              Icon(
                Icons.graphic_eq_rounded,
                size: 15,
                color: Color(0xFF091114),
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：在声波图标与按钮文字之间隔出 6 像素紧凑距离。
              SizedBox(width: 6),
              // 【Widget】Text（Flutter 官方文本组件）：渲染深曜石黑 `'AI 分身'` 主文案，与高饱和青橙底色形成清晰对比。
              Text(
                'AI 分身',
                style: TextStyle(
                  color: Color(0xFF091114),
                  fontSize: 13,
                  fontWeight: FontWeight.w700,
                  letterSpacing: 0.2,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
