// =============================================================================
// 【L1 文件定位】全站顶部常驻悬浮胶囊横 Bar（内化 `vision.md` 二节 —— `intro3d.com` 形态 + Animated Scrub Jump）
// -----------------------------------------------------------------------------
// - 视觉与交互设计核心：
//   * 无论用户滚轮停留在 Stage 1–4 哪一幕，始终以 `SafeArea` 悬停于顶部居中，绝不随内容滚走；
//   * 双层嵌套实现 `1px` 青->橙流光渐变描边 + `ClipRRect` + `BackdropFilter` 实时高斯磨砂玻璃
//     + 三色半透明底面 + 三向电影氛围投影（深黑主影 + 左青光晕 + 右橙光晕）；
//   * 左侧品牌标识（点击平滑倒放回 Stage 1 开场）+ 中央 5 个章节快捷链接（含激活青橙光点隐式伸缩）
//     + 可选 GitHub 图标 + 右侧高对比度青->橙渐变主按钮「`AI 分身`」；
//   * 移动端 `<768px` 自动折叠中间章节为“当前章节等宽徽标”，保持单行清爽永不拥挤；
//   * 点击任意项不直接硬切，而是经 `onChapterSelected` 驱动 `NarrativeScrollController.animateToChapter`
//     完整快进/倒放途经的每一帧 3D 环绕、停靠与横滑过渡！
// - 上下游联动：
//   * 挂载方：`fl_app_client/.../PortfolioShellPage` 位于最顶层 `Positioned` 叠层；
//   * 状态源：`NarrativeScrollController.activeChapter` 实时双向驱动激活光点切换。
// =============================================================================

import 'dart:ui';

import 'package:material_ui/material_ui.dart';

import '../stage/narrative_scroll_controller.dart';
import '../theme/flsp_theme.dart';

/// 【Widget】`FloatingCapsuleNavbar`（自定义全站常驻悬浮磨砂胶囊导航栏）
///
/// - 职责：提供跨越 4 个叙事阶段的统一全局导航锚点，并在桌面/平板/移动三档视口下平滑自适应。
/// - 选型：自身不维护可变激活态（由父级 `ListenableBuilder` 注入 `activeChapter`），故采用纯 `StatelessWidget`，
///   仅将需要独立 Hover 动画的子按钮拆为轻量私有 `StatefulWidget`（局部 `setState` 避免悬停一个按钮触发整栏重建）。
class FloatingCapsuleNavbar extends StatelessWidget {
  const FloatingCapsuleNavbar({
    super.key,
    required this.activeChapter,
    required this.onChapterSelected,
    this.brandName = 'eneisyou',
    this.onGithubTap,
  });

  /// 当前激活的叙事章节（由 `NarrativeScrollController.activeChapter` 实时同步）。
  final NarrativeChapter activeChapter;

  /// 点击品牌名、章节项或右侧 `AI 分身` 按钮时触发的跳转回调（驱动 Animated Scrub Jump）。
  final ValueChanged<NarrativeChapter> onChapterSelected;

  /// 左侧品牌主标识名（默认 `'eneisyou'`，后自动拼接暖橙等宽 `.me` 后缀）。
  final String brandName;

  /// 可选 GitHub 外链图标点击回调；为 `null` 时自动隐藏该图标。
  final VoidCallback? onGithubTap;

  /// 桌面端居中排布的 5 个标准章节快捷项（第 6 项 `twin` 独立升级为右侧高饱和主 CTA 按钮）。
  static const List<NarrativeChapter> _centerChapters = <NarrativeChapter>[
    NarrativeChapter.intro,
    NarrativeChapter.resume,
    NarrativeChapter.projects,
    NarrativeChapter.skills,
    NarrativeChapter.contact,
  ];

  // 【注解】@override：覆写 `StatelessWidget.build`，构建多层嵌套的流光描边毛玻璃悬浮胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final isMobile = context.isMobileViewport;

    // 【Widget】SafeArea（官方设备安全区避让组件）：
    //   【作用/原理】自动读取 `MediaQuery.padding` 避开 iOS 刘海屏/灵动岛与顶部状态栏；
    //               设置 `bottom: false` 因为本顶栏贴顶悬浮，绝不能浪费底部空间。[强制]
    return SafeArea(
      bottom: false,
      // 【Widget】child（避开状态栏后的顶栏外边距容器）：距顶 16px，左右随端型自适应。
      // 【Widget】Padding（官方留白容器）：为悬浮胶囊与浏览器顶边、左右边缘留出呼吸间距。
      child: Padding(
        padding: EdgeInsets.only(
          top: 16,
          left: isMobile ? 14 : 24,
          right: isMobile ? 14 : 24,
        ),
        // 【Widget】child（扣除外部留白后的居中定位锚点）：确保胶囊水平居中悬停。
        // 【Widget】Align（官方单子定位组件）：`Alignment.topCenter` 同时实现顶部居中并向内部松弛宽度紧约束。[规范]
        child: Align(
          alignment: Alignment.topCenter,
          // 【Widget】child（松弛约束下的最大宽度封顶容器）：桌面端最宽 880px、移动端最宽 540px。
          // 【Widget】ConstrainedBox（官方尺寸上限约束器）：避免超宽带鱼屏把胶囊拉得过长失衡。[规范]
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: isMobile ? 540 : 880),
            // 【Widget】child（独立光栅合成层边界）：隔离内部昂贵的实时毛玻璃模糊重算。
            // 【Widget】RepaintBoundary（官方独立 GPU 合成层边界）：
            //   【作用/原理】底层 3D 舞台每帧都在呼吸或随滚轮运动；用 `RepaintBoundary` 将悬浮顶栏独立成层，
            //               避免顶栏自身按钮局部动画触发外部整屏重绘，同时稳定毛玻璃离屏纹理缓存。[规范]
            child: RepaintBoundary(
              // 【Widget】child（1px 流光渐变外描边外壳）：
              // 【Flutter 渐变描边经典技巧】官方 `BoxDecoration.border` 仅支持纯色不支持 `Gradient`；
              // 外层 `Container` 铺设 `padding: EdgeInsets.all(1)` + `gradient: tokens.topBarBorder`，
              // 内层紧贴放置圆角毛玻璃主体，露出精准的 `1px` 青->橙流光渐变描边！
              // 【Widget】Container（官方组合式盒模型容器）：同时承载固定高度 54px、1px 描边内边距、渐变与三向电影投影。
              child: Container(
                height: 54,
                padding: const EdgeInsets.all(1),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(999),
                  gradient: tokens.topBarBorder,
                  boxShadow: <BoxShadow>[
                    // 底部深黑主投影：拉出悬浮离地空间感
                    BoxShadow(
                      color: tokens.obsidian.withValues(alpha: 0.48),
                      blurRadius: 28,
                      offset: const Offset(0, 10),
                    ),
                    // 左下荧光青环境反射微光
                    BoxShadow(
                      color: tokens.accentCyan.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(-6, 4),
                    ),
                    // 右下暖日落橙环境反射微光
                    BoxShadow(
                      color: tokens.accentOrange.withValues(alpha: 0.08),
                      blurRadius: 18,
                      offset: const Offset(6, 4),
                    ),
                  ],
                ),
                // 【Widget】child（圆角裁剪后的实时毛玻璃胶囊本体）：紧扣 1px 描边内沿。
                // 【Widget】ClipRRect（官方圆角裁剪组件）：
                //   【高频避坑】[强制] 必须紧包在 `BackdropFilter` 正外层，将高斯模糊严格裁切在 `999` 胶囊轮廓内，
                //               否则模糊滤镜会穿透边界覆盖整张屏幕！
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(999),
                  // 【Widget】child（受 999 胶囊轮廓裁切的背景滤镜层）：对背后流动的 3D 舞台做实时模糊。
                  // 【Widget】BackdropFilter（官方实时背景高斯模糊滤镜）：
                  //   【作用/原理】全站唯一常驻开启的实时磨砂玻璃（仅 1 个实例，60fps 零压力），
                  //               让底层黑·青·橙舞台色块在顶栏下方如电影玻璃般流动透光。[取舍]
                  child: BackdropFilter(
                    filter: ImageFilter.blur(
                      sigmaX: tokens.glassBlurSigma,
                      sigmaY: tokens.glassBlurSigma,
                    ),
                    // 【Widget】child（叠加在模糊层之上的半透明三色胶囊底面）：承载品牌、导航项与 CTA。
                    // 【Widget】Container：铺设半透明 `topBarSurface` 三色渐变压底与左右胶囊内边距。
                    child: Container(
                      padding: EdgeInsets.symmetric(
                        horizontal: isMobile ? 12 : 16,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarSurface,
                      ),
                      // 【Widget】child（顶栏水平单行主骨架）：采用 `MainAxisSize.min` 让胶囊宽度在桌面端精致贴合内容。
                      // 【Widget】Row（官方水平线性布局）：依次排布「左品牌 -> 中章节/移动徽标 -> 右分割线/GitHub/AI CTA」。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        // 【Widget】children（桌面态 6 组元素 / 移动态 4 组精简元素）：按视口断点动态切换。
                        children: <Widget>[
                          // 【Widget】_BrandButton（自定义私有品牌按钮）：点击平滑倒放回 Stage 1 开场。
                          _BrandButton(
                            brandName: brandName,
                            onTap: () =>
                                onChapterSelected(NarrativeChapter.intro),
                          ),
                          if (!isMobile) ...<Widget>[
                            // 【Widget】SizedBox：`const` 14px 品牌与中央导航区间距。
                            const SizedBox(width: 14),
                            // 【Widget】Flexible（官方弹性收缩包装器，默认 `FlexFit.loose`）：
                            //   【作用/原理】相比 `Expanded`（强行撑满），`Flexible` 允许导航条在宽屏下保持自然紧凑，
                            //               但在平板窄屏（768~900px）空间不足时主动收缩宽度交给内部横滑，彻底消除溢出！[规范]
                            Flexible(
                              // 【Widget】child（平板窄屏可横向滑动的章节导航条）：无溢出风险。
                              // 【Widget】SingleChildScrollView（官方单子滚动视口，`Axis.horizontal`）：
                              //   【对比取舍】仅包含 5 个轻量固定章节项，用 `SingleChildScrollView` 比 `ListView` 更轻且支持主轴紧凑收缩。[取舍]
                              child: SingleChildScrollView(
                                scrollDirection: Axis.horizontal,
                                // 【Widget】child（5 个章节胶囊按钮水平行）：按序排布。
                                // 【Widget】Row：紧凑串联 `intro` / `resume` / `projects` / `skills` / `contact` 五大章节项。
                                child: Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: <Widget>[
                                    for (final chapter in _centerChapters)
                                      // 【Widget】_NavChapterItem（自定义私有章节胶囊项）：内置悬停态与激活光点隐式伸缩动画。
                                      _NavChapterItem(
                                        chapter: chapter,
                                        isActive: activeChapter == chapter,
                                        onTap: () => onChapterSelected(chapter),
                                      ),
                                  ],
                                ),
                              ),
                            ),
                            // 【Widget】SizedBox：`const` 12px 导航区与竖向微分割线间距。
                            const SizedBox(width: 12),
                            // 【Widget】Container：绘制 `1x20` 青->橙极细竖线，视觉区隔章节导航与外部动作区。
                            Container(
                              width: 1,
                              height: 20,
                              decoration: BoxDecoration(
                                gradient: tokens.panelDivider,
                              ),
                            ),
                            if (onGithubTap != null) ...<Widget>[
                              // 【Widget】SizedBox：`const` 6px 紧贴间隔。
                              const SizedBox(width: 6),
                              // 【Widget】Tooltip（官方桌面悬停文案提示组件）：鼠标停驻时弹出 `'GitHub'` 语义说明，兼顾无障碍访问。[规范]
                              Tooltip(
                                message: 'GitHub',
                                // 【Widget】child（圆形水波纹交互热区）：承载 GitHub 代码图标点击。
                                // 【Widget】InkWell（官方 Material 水波纹点击组件）：
                                //   【对比取舍】相比 `GestureDetector`，此处纯图标按钮需要明显的圆形水波纹按压反馈，
                                //               故选用 `InkWell` 并设 `borderRadius: 999` 保持圆形波纹边界。[取舍]
                                child: InkWell(
                                  onTap: onGithubTap,
                                  borderRadius: BorderRadius.circular(999),
                                  // 【Widget】child（扩大至 34x34 可点热区的图标内边距）：符合触控/鼠标易点规范。
                                  // 【Widget】Padding：为 18px 图标四周扩展 8px 点击热区。
                                  child: Padding(
                                    padding: const EdgeInsets.all(8),
                                    // 【Widget】Icon：渲染代码符号图标 `Icons.code_rounded` 代表 GitHub 源码仓库。
                                    child: Icon(
                                      Icons.code_rounded,
                                      size: 18,
                                      color: tokens.textSecondary,
                                    ),
                                  ),
                                ),
                              ),
                            ],
                            // 【Widget】SizedBox：`const` 8px 右侧主 CTA 按钮前置间距。
                            const SizedBox(width: 8),
                          ] else ...<Widget>[
                            // 移动端 `<768px` 极简折叠布局：保留品牌 + 当前章节等宽徽标 + 右侧 AI 分身按钮
                            // 【Widget】Spacer（官方弹性空白占位，等价于 `Expanded(child: SizedBox.shrink())`）：将徽标与 CTA 推向胶囊右端。
                            const Spacer(),
                            // 【Widget】Text：以荧光青等宽体简洁展示当前所处叙事章节标签。
                            Text(
                              activeChapter.label,
                              style: tokens.monoStyle(
                                fontSize: 11,
                                color: tokens.accentCyan,
                              ),
                            ),
                            // 【Widget】SizedBox：`const` 10px 徽标与 AI 分身按钮间距。
                            const SizedBox(width: 10),
                          ],
                          // 【Widget】_AiTwinCtaButton（自定义私有主 CTA 按钮）：高饱和青->橙渐变胶囊，一键飞往 `04 AI 分身`。
                          _AiTwinCtaButton(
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

/// 【Widget】`_BrandButton`（私有顶栏左侧品牌标识按钮）
///
/// - 职责：展示青->橙发光星芒徽章 + `eneisyou` + 暖橙等宽 `.me`，点击后触发 Animated Scrub Jump 倒放回开场。
class _BrandButton extends StatelessWidget {
  const _BrandButton({required this.brandName, required this.onTap});

  final String brandName;
  final VoidCallback onTap;

  // 【注解】@override：覆写 `StatelessWidget.build`，组装手型光标、整块点击热区与品牌图文组合。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion：桌面端悬停在品牌标识上即切换为手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】child（整块不透传空白隙的品牌点击区）：确保点击图标与文字缝隙同样生效。
      // 【Widget】GestureDetector：绑定点击回调，`HitTestBehavior.opaque` 保证整个包围盒均响应命中测试。[规范]
      child: GestureDetector(
        onTap: onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（圆徽章 + 品牌名 + `.me` 后缀水平组合）：紧凑贴合内容宽度。
        // 【Widget】Row：横向紧凑排布发光星芒圆章与双色域名文字。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Container：绘制 `26x26` 圆形青->橙流光渐变徽章底盘与荧光青外发光投影。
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
              // 【Widget】child（绝对居中的暗黑星芒矢量图标）：与亮青橙渐变形成高对比度。
              // 【Widget】Center：将 14px 图标精准居中于 26x26 圆形徽章内。
              child: const Center(
                // 【Widget】Icon：`const` 矢量星芒图标 `Icons.auto_awesome_rounded`，零重复构建分配。
                child: Icon(
                  Icons.auto_awesome_rounded,
                  size: 14,
                  color: Color(0xFF091114),
                ),
              ),
            ),
            // 【Widget】SizedBox：`const` 9px 徽章与品牌名间距。
            const SizedBox(width: 9),
            // 【Widget】Text：渲染暖米白粗体品牌主名称。
            Text(
              brandName,
              style: TextStyle(
                color: tokens.textPrimary,
                fontSize: 15,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.2,
              ),
            ),
            // 【Widget】Text：渲染暖日落橙等宽域名后缀 `.me`，强化个人数字名片辨识度。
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

/// 【Widget】`_NavChapterItem`（私有单个导航章节胶囊按钮）
///
/// - 职责：独立封装单个章节项的 `_hovered` 悬停态，并组合两层 `AnimatedContainer` 隐式动画：
///   1) 外层胶囊底色在透明 / 6% 暖白（悬停）/ 14% 荧光青（激活）间 200ms 丝滑过渡；
///   2) 内层指示光点在激活时从 `width: 0` 展开为 `6x6` 青橙发光圆点，失活时平滑收拢归零！
class _NavChapterItem extends StatefulWidget {
  const _NavChapterItem({
    required this.chapter,
    required this.isActive,
    required this.onTap,
  });

  final NarrativeChapter chapter;
  final bool isActive;
  final VoidCallback onTap;

  // 【注解】@override：覆写 `StatefulWidget.createState`，创建局部悬停态 State 隔离重绘边界。
  @override
  State<_NavChapterItem> createState() => _NavChapterItemState();
}

class _NavChapterItemState extends State<_NavChapterItem> {
  bool _hovered = false;

  // 【注解】@override：覆写 `State.build`，渲染带隐式胶囊底光与滑出式发光圆点的导航按钮。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    final highlighted = widget.isActive || _hovered;

    // 【Widget】MouseRegion：局部监听单个章节项的鼠标移入/移出，仅触发本项 `setState` 不波及兄弟项。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】child（章节点击热区）：全胶囊区域均可点击触发跳转。
      // 【Widget】GestureDetector：响应点击触发对应章节的 Animated Scrub Jump。
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（隐式底色过渡胶囊体）：200ms 缓出过渡选中与悬停底光。
        // 【Widget】AnimatedContainer（官方隐式动画容器）：托管胶囊底色三态过渡（激活青光 / 悬停柔白 / 默认透明）。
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
          // 【Widget】child（发光指示圆点 + 章节文案水平组合）：紧凑贴合。
          // 【Widget】Row：横向紧贴排布可伸缩激活光点与章节文字。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】AnimatedContainer（隐式滑块光点动画）：
              //   【作用/原理】激活时 220ms 内将 `width` 与 `margin.right` 同步由 `0 -> 6`，
              //               自然推开右侧文字并亮起一颗带暖橙光晕的青橙圆点，失活时丝滑收缩消失！[规范]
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
              // 【Widget】Text：渲染章节中文标签，激活/悬停态提亮为暖米白，激活时加粗为 `FontWeight.w600`。
              Text(
                widget.chapter.label,
                style: TextStyle(
                  color: highlighted ? tokens.textPrimary : tokens.textSecondary,
                  fontSize: 13,
                  fontWeight:
                      widget.isActive ? FontWeight.w600 : FontWeight.w400,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// 【Widget】`_AiTwinCtaButton`（私有顶栏右侧高饱和主 CTA 按钮）
///
/// - 职责：全站最强视觉行动号召（Call-To-Action），采用青->橙高饱和渐变胶囊 + 深黑高对比度文字，
///   悬停或位于 `04 AI 分身` 章节时动态增强暖橙外发光（`alpha: 0.24 -> 0.45`, `blurRadius: 10 -> 16`）。
class _AiTwinCtaButton extends StatefulWidget {
  const _AiTwinCtaButton({required this.isActive, required this.onTap});

  final bool isActive;
  final VoidCallback onTap;

  // 【注解】@override：覆写 `StatefulWidget.createState`，创建独立管理按钮悬停态的 State。
  @override
  State<_AiTwinCtaButton> createState() => _AiTwinCtaButtonState();
}

class _AiTwinCtaButtonState extends State<_AiTwinCtaButton> {
  bool _hovered = false;

  // 【注解】@override：覆写 `State.build`，渲染带隐式外发光呼吸的青橙主 CTA 胶囊按钮。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】MouseRegion：驱动 CTA 按钮桌面悬停增亮与手型点击光标。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】child（主 CTA 点击热区）：点击直达 `NarrativeChapter.twin`。
      // 【Widget】GestureDetector：派发点击事件启动平滑快进动画。
      child: GestureDetector(
        onTap: widget.onTap,
        // 【Widget】child（高饱和青->橙渐变隐式投影胶囊）：悬停/激活时暖橙光晕柔滑扩张。
        // 【Widget】AnimatedContainer：200ms 缓出过渡投影强度与扩散半径，给予精致按压引导。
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
          // 【Widget】child（编译期 `const` 静态图文行）：图标与文案永不变化，声明为 `const` 避免悬停重绘时重复分配！[规范]
          // 【Widget】Row：紧凑并排声波图标与 `'AI 分身'` 深黑高对比度文案。
          child: const Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon：`const` 声波律动图标 `Icons.graphic_eq_rounded`，象征实时对话数字分身。
              Icon(
                Icons.graphic_eq_rounded,
                size: 15,
                color: Color(0xFF091114),
              ),
              // 【Widget】SizedBox：`const` 6px 图标与按钮文案间隔。
              SizedBox(width: 6),
              // 【Widget】Text：`const` 按钮主文案 `'AI 分身'`，深曜石黑字体配高饱和青橙背景满足 WCAG AAA 对比度。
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
