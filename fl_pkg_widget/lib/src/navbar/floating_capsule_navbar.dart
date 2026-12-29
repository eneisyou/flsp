// =============================================================================
// 【文件定位】全站顶部常驻悬浮胶囊导航栏（fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 导航组件（navbar/）。
// - 【作用与原理】
//   本组件通过 `SafeArea` 始终悬浮在屏幕顶部中央，不随下方内容滚动消失：
//   外层利用 `1px` 内边距与青橙渐变背景拼出 1px 渐变外描边，内层套 `ClipRRect` + `BackdropFilter` 实现
//   全站唯一常驻的实时高斯磨砂玻璃效果；内容依次包含左侧品牌标识、中央 5 个章节按钮、可选 GitHub 图标与右侧
//   高饱和青橙主按钮「`AI 分身`」；移动端（`< 768px`）自动把中间 5 个按钮折叠成当前章节名称文本，保证单行不拥挤。
//   点击任意章节按钮时通过 `onChapterSelected` 回调外层，由 `NarrativeScrollController.animateToChapter`
//   完整播完沿途的 3D 环绕、停靠与横移画面，而不是生硬瞬移。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（主 `Stack` 第 5 层最顶层）；
//   * 依赖模块：
//     - `fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart`（`NarrativeChapter` 章节枚举）；
//     - `fl_pkg_widget/lib/src/testing/flsp_test_keys.dart`（`FlspTestKeys.navBrandButton` / `navChapter` / `navTwinCta`）；
//     - `fl_pkg_widget/lib/src/theme/flsp_theme.dart`（配色与视口断点）；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart`（组件测试）与三套应用 `integration_test/app_e2e_test.dart`（端到端点击跳转）。
// - 【数据流向】
//   `NarrativeScrollController.activeChapter` ──▶ `FloatingCapsuleNavbar` 点亮对应激活圆点；
//   用户点击品牌/章节/AI 分身按钮 ──▶ `onChapterSelected(chapter)` ──▶ `PortfolioShellView._handleChapterSelected` 触发平滑快进或倒放。
// =============================================================================

// 引入 `dart:ui` 底层图形库，仅用于构造 `BackdropFilter` 所需的 `ImageFilter.blur` 高斯模糊滤镜。
import 'dart:ui';

// 引入 Material 3 组件库，提供 `SafeArea`、`RepaintBoundary`、`ClipRRect`、`BackdropFilter`、`InkWell`、`Tooltip` 与 `AnimatedContainer`。
import 'package:material_ui/material_ui.dart';

// 引入叙事章节枚举 `NarrativeChapter`，供顶栏列出 5 个居中章节与右侧 `twin` 按钮并读取 `.label` 与 `.name`。
import '../stage/narrative_scroll_controller.dart';
// 引入跨端测试锚点契约，为品牌按钮、各章节按钮与 AI 分身按钮挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，通过 `context.flspTokens` 与 `context.isMobileViewport` 读取样式和屏幕断点。
import '../theme/flsp_theme.dart';

// 【分区】顶部悬浮磨砂胶囊导航栏

/// 全站常驻悬浮胶囊导航栏，跨越 4 个叙事阶段提供平滑快进跳转入口，并自动适配桌面、平板与移动端三档宽度。
///
/// 【作用与原理】顶栏本身不保存可变状态（`activeChapter` 由父组件实时传入），因此写成纯 `StatelessWidget`；
/// 仅把需要独立鼠标悬停状态的单个章节按钮（`_NavChapterItem`）与主行动按钮（`_AiTwinCtaButton`）拆成私有 `StatefulWidget`，
/// 这样鼠标悬停单个按钮时只重绘该按钮自身，不会牵连整条导航栏和昂贵的 `BackdropFilter` 重算。
class FloatingCapsuleNavbar extends StatelessWidget {
  /// 创建顶部常驻悬浮磨砂胶囊导航栏。
  const FloatingCapsuleNavbar({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 当前激活的叙事章节，来自 `PortfolioShellView`（处于项目详情页时锁定为 `NarrativeChapter.projects`，其余时刻取 `_scrollController.activeChapter`）。
    required this.activeChapter,
    // 用户点击品牌、中央章节或右侧 `AI 分身` 按钮时的回调，传入目标 `NarrativeChapter`，由 `PortfolioShellView._handleChapterSelected` 处理。
    required this.onChapterSelected,
    // 左侧品牌主名称（默认 `'eneisyou'`，`PortfolioShellView` 传入 `widget.bundle.profile.fullName.toLowerCase()`，界面后自动拼接暖橙 `.me` 后缀）。
    this.brandName = 'eneisyou',
    // 可选 GitHub 源码图标点击回调；由 `PortfolioShellView._handleGithubTap` 传入以复制仓库链接并弹提示，传 `null` 时自动隐藏该图标。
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

  /// 桌面端居中排列的 5 个标准章节快捷项（第 6 项 `NarrativeChapter.twin` 单独升级为最右侧的高饱和主按钮）。
  static const List<NarrativeChapter> _centerChapters = <NarrativeChapter>[
    NarrativeChapter.intro,
    NarrativeChapter.resume,
    NarrativeChapter.projects,
    NarrativeChapter.skills,
    NarrativeChapter.contact,
  ];

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，构建带青橙渐变描边和实时高斯模糊的悬浮胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色与移动端断点。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 判断是否为移动端窄屏（`< 768px`），以决定是否折叠中间 5 个章节按钮。
    final isMobile = context.isMobileViewport;

    // 【Widget】SafeArea（Flutter 官方安全区避让组件）：自动留出顶部状态栏和刘海屏高度；因顶栏只停在上方，设 `bottom: false` 不浪费底部空间。
    return SafeArea(
      bottom: false,
      // 【Widget】Padding（Flutter 官方留白组件）：给悬浮胶囊四周加上距顶 16px 以及随屏幕宽度调整的左右安全边距。
      child: Padding(
        padding: EdgeInsets.only(
          top: 16,
          left: isMobile ? 14 : 24,
          right: isMobile ? 14 : 24,
        ),
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：用 `Alignment.topCenter` 把胶囊停在顶部正中，并放松父级紧约束让内部按自然宽度收缩。
        child: Align(
          alignment: Alignment.topCenter,
          // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把胶囊最大宽度封顶在桌面 880px、移动 540px，防止超宽屏被拉长失衡。
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: isMobile ? 540 : 880),
            // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：把顶栏的毛玻璃和悬停动画隔离到独立渲染层，不与底层每帧重绘的 3D 舞台互相拖累。
            child: RepaintBoundary(
              // 【Widget】Container（Flutter 官方装饰容器）：因为 `Border.all` 不支持渐变色，这里用 `1px` 内边距加青橙渐变底色，
              // 再把圆角毛玻璃主体严密嵌套在里面，刚好露出 `1px` 渐变外描边，同时挂上三向深浅阴影。
              child: Container(
                height: 54,
                padding: const EdgeInsets.all(1),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(999),
                  gradient: tokens.topBarBorder,
                  boxShadow: <BoxShadow>[
                    // 底部深黑主阴影：拉开顶栏与背景舞台的悬浮层次。
                    BoxShadow(
                      color: tokens.obsidian.withValues(alpha: 0.48),
                      blurRadius: 28,
                      offset: const Offset(0, 10),
                    ),
                    // 左下荧光青微弱反光：呼应左半边青色主调。
                    BoxShadow(
                      color: tokens.accentCyan.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(-6, 4),
                    ),
                    // 右下暖日落橙微弱反光：呼应右半边暖橙主调。
                    BoxShadow(
                      color: tokens.accentOrange.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(6, 4),
                    ),
                  ],
                ),
                // 【Widget】ClipRRect（Flutter 官方圆角裁剪组件）：必须紧包在 `BackdropFilter` 外层把模糊区域裁剪在胶囊轮廓内，防止高斯模糊漏出边界糊掉整屏。
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(999),
                  // 【Widget】BackdropFilter（Flutter 官方实时背景滤镜组件）：全站唯一常驻的高斯磨砂玻璃实例，实时柔化背后流动的 3D 舞台画面。
                  child: BackdropFilter(
                    filter: ImageFilter.blur(
                      sigmaX: tokens.glassBlurSigma,
                      sigmaY: tokens.glassBlurSigma,
                    ),
                    // 【Widget】Container（Flutter 官方装饰容器）：铺设半透明 `topBarSurface` 三色渐变底面，并按屏幕宽度调整左右内边距。
                    child: Container(
                      padding: EdgeInsets.symmetric(
                        horizontal: isMobile ? 12 : 16,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarSurface,
                      ),
                      // 【Widget】Row（Flutter 官方水平线性布局）：设为 `MainAxisSize.min` 让胶囊按内容紧凑收拢，依次排布品牌、章节项、细竖线、源码图标与主按钮。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】_BrandButton（本文件私有左侧品牌标识按钮）：挂载 `FlspTestKeys.navBrandButton`，点击平滑倒放回开场第一幕。
                          _BrandButton(
                            key: FlspTestKeys.navBrandButton,
                            brandName: brandName,
                            onTap: () =>
                                onChapterSelected(NarrativeChapter.intro),
                          ),
                          // 桌面端与平板端（`>= 768px`）展开完整 5 章节列表、细竖线和可选 GitHub 图标；移动端切至 `else` 分支精简展示。
                          if (!isMobile) ...<Widget>[
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在品牌标识与中央章节栏之间留出 14 像素间距。
                            const SizedBox(width: 14),
                            // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：宽屏下按内容自然紧凑展示，平板窄屏空间不足时主动收窄宽度把多余项交给内部横向滚动。
                            Flexible(
                              // 【Widget】SingleChildScrollView（Flutter 官方单子滚动视口）：只放五个轻量按钮，在平板窄屏下支持左右平滑滚动且不增加垂直高度。
                              child: SingleChildScrollView(
                                scrollDirection: Axis.horizontal,
                                // 【Widget】Row（Flutter 官方水平线性布局）：把开场、经历、项目、技能、邀约五个快捷跳转按钮横向紧贴排开。
                                child: Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: <Widget>[
                                    for (final chapter in _centerChapters)
                                      // 【Widget】_NavChapterItem（本文件私有单个章节按钮）：自带独立悬停底光和激活圆点伸缩动画，并挂载 `FlspTestKeys.navChapter`。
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
                            // 【Widget】Container（Flutter 官方装饰盒组件）：画出 1px 宽、20px 高的青橙渐变细竖线，分隔章节区与右侧操作区。
                            Container(
                              width: 1,
                              height: 20,
                              decoration: BoxDecoration(
                                gradient: tokens.panelDivider,
                              ),
                            ),
                            // 仅当外层传入 `onGithubTap` 回调时渲染 GitHub 代码图标入口。
                            if (onGithubTap != null) ...<Widget>[
                              // 【Widget】SizedBox（Flutter 官方固定留白盒）：在竖线与 GitHub 源码图标之间隔出 6 像素间距。
                              const SizedBox(width: 6),
                              // 【Widget】Tooltip（Flutter 官方悬停文字提示组件）：鼠标停在代码图标上时弹出 `'GitHub'` 提示并兼顾无障碍读屏。
                              Tooltip(
                                message: 'GitHub',
                                // 【Widget】InkWell（Flutter 官方 Material 水波纹点击组件）：为纯图标按钮提供圆形按压反馈并触发 `onGithubTap`。
                                child: InkWell(
                                  onTap: onGithubTap,
                                  borderRadius: BorderRadius.circular(999),
                                  // 【Widget】Padding（Flutter 官方留白组件）：在 18px 图标四周各扩展 8px 点击热区，便于鼠标和手指精准点中。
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
                            // 移动端 `< 768px` 精简布局：仅保留品牌、当前章节名称与右侧 AI 分身主按钮，保证单行不换行不溢出。
                            // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：吃满中间空隙，把当前章节徽标和主按钮推向右侧。
                            const Spacer(),
                            // 【Widget】Text（Flutter 官方文本组件）：在移动端以荧光青等宽字体显示当前所在章节名称。
                            Text(
                              activeChapter.label,
                              style: tokens.monoStyle(
                                fontSize: 11,
                                color: tokens.accentCyan,
                              ),
                            ),
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在移动端章节名称与右侧主按钮之间隔出 10 像素间距。
                            const SizedBox(width: 10),
                          ],
                          // 【Widget】_AiTwinCtaButton（本文件私有右侧高饱和主按钮）：挂载 `FlspTestKeys.navTwinCta`，点击平滑快进跳往 `04 AI 分身`。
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
  /// 创建顶栏左侧品牌标识按钮。
  const _BrandButton({
    // 组件标识键，由 `FloatingCapsuleNavbar` 传入 `FlspTestKeys.navBrandButton`。
    super.key,
    // 品牌主名称，来自 `FloatingCapsuleNavbar.brandName`。
    required this.brandName,
    // 点击品牌按钮时的回调，固定触发 `onChapterSelected(NarrativeChapter.intro)` 回到开场。
    required this.onTap,
  });

  /// 左侧品牌主名称（例如 `'eneisyou'`）。
  final String brandName;

  /// 点击品牌按钮时执行的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，组装手型光标、点击热区与品牌图文行；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：指针滑入品牌区域时切换成手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应品牌点击并设为 `HitTestBehavior.opaque`，让图标和文字间的空隙也能点中。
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
              // 【Widget】Center（Flutter 官方居中容器）：把 14px 星芒图标居中摆放在圆形徽章里。
              child: const Center(
                // 【Widget】Icon（Flutter 官方矢量图标组件）：编译期常量深曜石色星芒图标。
                child: Icon(
                  Icons.auto_awesome_rounded,
                  size: 14,
                  color: Color(0xFF091114),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：在星芒圆章与品牌名称之间留出 9 像素水平间距。
            const SizedBox(width: 9),
            // 【Widget】Text（Flutter 官方文本组件）：渲染 15px 粗体暖米白色品牌主名称。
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
  /// 创建单个导航章节胶囊按钮。
  const _NavChapterItem({
    // 组件标识键，由 `FloatingCapsuleNavbar` 传入 `FlspTestKeys.navChapter(chapter.name)`。
    super.key,
    // 本按钮绑定的叙事章节枚举，来自 `FloatingCapsuleNavbar._centerChapters`。
    required this.chapter,
    // 当前按钮是否处于激活高亮状态（`activeChapter == chapter`）。
    required this.isActive,
    // 点击本按钮时触发的回调，由 `FloatingCapsuleNavbar` 传入以跳转到对应章节。
    required this.onTap,
  });

  /// 本按钮代表的叙事章节，用于读取 `.label` 展示文案。
  final NarrativeChapter chapter;

  /// 当前章节是否正在激活态，控制背景高亮、圆点展开与文字加粗。
  final bool isActive;

  /// 点击章节按钮时的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建独立管理悬停状态的私有 State；无等效替代注解。
  @override
  State<_NavChapterItem> createState() => _NavChapterItemState();
}

/// `_NavChapterItem` 的私有状态类，仅保存鼠标是否悬停在本按钮上的布尔值 `_hovered`。
class _NavChapterItemState extends State<_NavChapterItem> {
  // 当前鼠标是否正停在当前单个章节按钮上。
  bool _hovered = false;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，渲染带隐式底光与伸缩发光圆点的章节胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 激活态或鼠标悬停任意其一满足时，文字提亮为暖米白色。
    final highlighted = widget.isActive || _hovered;

    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：单独追踪当前按钮的移入与移出，只刷新自身状态不连累其他按钮。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (
        // 指针移入事件对象，本处只需点亮悬停状态。
        _,
      ) => setState(() => _hovered = true),
      onExit: (
        // 指针移出事件对象，本处只需清除悬停状态。
        _,
      ) => setState(() => _hovered = false),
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
          // 【Widget】Row（Flutter 官方水平线性布局）：把左侧会伸缩显隐的发光圆点与右侧章节中文标签紧贴排成一行。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器）：激活时在 220 毫秒内把圆点宽度与右边距从 0 展开到 6px 并叠加暖橙光晕，失活时平滑收拢归零。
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
              // 【Widget】Text（Flutter 官方文本组件）：渲染章节中文名称，激活或悬停时提亮为暖米白色，激活时额外加粗为 w600。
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
  /// 创建顶栏右侧 `AI 分身` 高饱和主行动按钮。
  const _AiTwinCtaButton({
    // 组件标识键，由 `FloatingCapsuleNavbar` 传入 `FlspTestKeys.navTwinCta`。
    super.key,
    // 当前是否正处于 `NarrativeChapter.twin` 专栏（为 `true` 时持续保持高强度暖橙外发光）。
    required this.isActive,
    // 点击主按钮时的回调，固定触发 `onChapterSelected(NarrativeChapter.twin)`。
    required this.onTap,
  });

  /// 当前是否正处于 `04 AI 分身` 专栏激活状态。
  final bool isActive;

  /// 点击主按钮时执行的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建独立管理悬停状态的私有 State；无等效替代注解。
  @override
  State<_AiTwinCtaButton> createState() => _AiTwinCtaButtonState();
}

/// `_AiTwinCtaButton` 的私有状态类，仅保存鼠标是否悬停在主按钮上的布尔值 `_hovered`。
class _AiTwinCtaButtonState extends State<_AiTwinCtaButton> {
  // 当前鼠标指针是否正停在右侧 `AI 分身` 按钮上。
  bool _hovered = false;

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，渲染带隐式外发光过渡的高对比度胶囊按钮；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：指针滑入时切为手型光标并增强暖橙外发光。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (
        // 指针移入事件对象，本处只需点亮悬停状态。
        _,
      ) => setState(() => _hovered = true),
      onExit: (
        // 指针移出事件对象，本处只需清除悬停状态。
        _,
      ) => setState(() => _hovered = false),
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并调用外部 `onTap` 跳往 AI 分身专栏。
      child: GestureDetector(
        onTap: widget.onTap,
        // 【Widget】AnimatedContainer（Flutter 官方隐式装饰过渡容器）：在 200 毫秒内平滑调整暖橙投影透明度（`0.24 <-> 0.45`）与模糊半径（`10 <-> 16`）。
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
          // 【Widget】Row（Flutter 官方水平线性布局）：声明为编译期常量，横向紧贴排列声波图标与 `'AI 分身'` 文案，外发光过渡时无需重建内部图文。
          child: const Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon（Flutter 官方矢量图标组件）：渲染深曜石色声波图标，表达实时对话分身语义。
              Icon(
                Icons.graphic_eq_rounded,
                size: 15,
                color: Color(0xFF091114),
              ),
              // 【Widget】SizedBox（Flutter 官方固定留白盒）：在声波图标与按钮文字之间隔出 6 像素紧凑距离。
              SizedBox(width: 6),
              // 【Widget】Text（Flutter 官方文本组件）：渲染深曜石黑加粗 `'AI 分身'` 主文案，与高饱和青橙底色形成高对比度。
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
