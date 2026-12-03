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

/// 【Widget】`FloatingCapsuleNavbar`（本包自定义全站常驻悬浮磨砂胶囊导航栏）：在所有叙事阶段顶部居中悬停，提供章节快进跳转与三端自适应布局。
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

    // 【Widget】SafeArea（Flutter 官方设备安全区避让组件）：自动读取系统状态栏与刘海屏高度把导航栏往下让开，
    // 因为本组件只悬停在屏幕最上方，所以把 `bottom` 设为 `false` 避免白白占用底部安全区空间。
    return SafeArea(
      bottom: false,
      // 【Widget】child（避开系统状态栏后包裹整条顶栏的外边距容器）：顶部留出 16 像素，左右随屏幕宽度自动调整。
      // 【Widget】Padding（Flutter 官方留白容器）：让悬浮胶囊与浏览器顶边和左右边框之间留出舒适的呼吸距离。
      child: Padding(
        padding: EdgeInsets.only(
          top: 16,
          left: isMobile ? 14 : 24,
          right: isMobile ? 14 : 24,
        ),
        // 【Widget】child（扣完外部留白后的居中定位节点）：确保整条胶囊导航栏稳稳悬停在屏幕顶部水平正中。
        // 【Widget】Align（Flutter 官方单子对齐定位组件）：用 `Alignment.topCenter` 同时实现顶部居中并放宽外层紧约束，让内部限宽盒能按自然宽度收缩。
        child: Align(
          alignment: Alignment.topCenter,
          // 【Widget】child（放宽约束后的最大宽度封顶容器）：桌面端最宽限制在 880 像素，移动端限制在 540 像素。
          // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：给胶囊设置合理的最大宽度上限，避免在超宽带鱼屏上被拉得过长失衡。
          child: ConstrainedBox(
            constraints: BoxConstraints(maxWidth: isMobile ? 540 : 880),
            // 【Widget】child（放进独立绘制边界里的导航栏主体）：把毛玻璃模糊重算和按钮悬停重绘与底层 3D 舞台隔离开。
            // 【Widget】RepaintBoundary（Flutter 官方独立绘制缓存边界）：由于底层 3D 舞台每帧都在持续运动，把悬浮顶栏隔离到独立图层里，
            // 既能避免按钮悬停动画牵连整屏重绘，也能稳定复用毛玻璃滤镜的离屏缓存。
            child: RepaintBoundary(
              // 【Widget】child（利用 1 像素渐变底框拼出流光外描边的胶囊外壳）：因为原生 `BoxDecoration.border` 不支持渐变色，
              // 这里在外层铺 1 像素内边距配青橙渐变背景，再把圆角毛玻璃主体严密盖在里面，就能露出精准的 1 像素流光描边。
              // 【Widget】Container（Flutter 官方组合式盒模型容器）：同时承担 54 像素固定高度、1 像素渐变描边留缝、青橙渐变底色以及三向电影投影。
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
                // 【Widget】child（紧贴 1 像素流光描边内侧的圆角毛玻璃胶囊本体）：严格按 999 胶囊圆角裁齐边缘。
                // 【Widget】ClipRRect（Flutter 官方圆角裁剪组件）：必须紧贴包在 `BackdropFilter` 外面把高斯模糊裁在胶囊轮廓内，
                // 否则模糊滤镜会直接漏出边界把整张页面一起糊掉。
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(999),
                  // 【Widget】child（受胶囊圆角轮廓严格裁切的实时背景模糊层）：只对胶囊背后流动的 3D 舞台画面施加高斯模糊。
                  // 【Widget】BackdropFilter（Flutter 官方实时背景高斯模糊滤镜）：全站唯一常驻开启的实时磨砂玻璃实例，
                  // 只保留这一个既能稳锁 60fps，又能让底层黑青橙光影在导航栏背后柔滑透光。
                  child: BackdropFilter(
                    filter: ImageFilter.blur(
                      sigmaX: tokens.glassBlurSigma,
                      sigmaY: tokens.glassBlurSigma,
                    ),
                    // 【Widget】child（叠在模糊背景之上的半透明三色胶囊底面）：用来承载品牌、章节导航和右侧主按钮。
                    // 【Widget】Container（Flutter 官方装饰盒组件）：铺设半透明 `topBarSurface` 三色渐变压底，并按桌面端和移动端设置左右内边距。
                    child: Container(
                      padding: EdgeInsets.symmetric(
                        horizontal: isMobile ? 12 : 16,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(999),
                        gradient: tokens.topBarSurface,
                      ),
                      // 【Widget】child（顶栏单行水平排列的主骨架）：使用 `MainAxisSize.min` 让整条胶囊在桌面端精致贴合自身内容宽度。
                      // 【Widget】Row（Flutter 官方水平线性布局）：从左到右依次排布品牌标识、中央章节栏或移动徽标、竖分割线、源码图标与右侧主按钮。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        // 【Widget】children（桌面端完整导航项与移动端精简项集合）：按当前屏幕断点自动切换展示内容。
                        children: <Widget>[
                          // 【Widget】_BrandButton（本文件私有左侧品牌标识按钮）：点击后通过 `onChapterSelected` 平滑倒放回到开场第一幕。
                          _BrandButton(
                            brandName: brandName,
                            onTap: () =>
                                onChapterSelected(NarrativeChapter.intro),
                          ),
                          if (!isMobile) ...<Widget>[
                            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在左侧品牌标识和中央章节导航区之间留出 14 像素水平间距。
                            const SizedBox(width: 14),
                            // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：相比会强行撑满的 `Expanded`，它让导航条在宽屏下保持紧凑贴合，
                            // 而在平板窄屏空间不够时又能主动收窄宽度，把多余项交给内部的横向滚动条处理，彻底避免溢出。
                            Flexible(
                              // 【Widget】child（平板窄屏下支持手指或滚轮左右滑动的章节导航条）：在窄屏宽度受限时绝不产生溢出报错。
                              // 【Widget】SingleChildScrollView（Flutter 官方单子滚动视口）：由于这里只有五个固定的轻量章节按钮，
                              // 用横向 `SingleChildScrollView` 比 `ListView` 更轻，还能配合外层 `Flexible` 保持主轴自然紧凑。
                              child: SingleChildScrollView(
                                scrollDirection: Axis.horizontal,
                                // 【Widget】child（五个核心章节胶囊按钮组成的水平行）：按叙事先后顺序整齐排开。
                                // 【Widget】Row（Flutter 官方水平线性布局）：紧凑串联开场、经历、精选项目、技能和邀约五个快捷跳转按钮。
                                child: Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: <Widget>[
                                    for (final chapter in _centerChapters)
                                      // 【Widget】_NavChapterItem（本文件私有单个章节胶囊项）：点击后把目标章节传给 `onChapterSelected`，并自带悬停底光与激活光点动画。
                                      _NavChapterItem(
                                        chapter: chapter,
                                        isActive: activeChapter == chapter,
                                        onTap: () => onChapterSelected(chapter),
                                      ),
                                  ],
                                ),
                              ),
                            ),
                            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在中央章节导航区和竖向分割线之间留出 12 像素水平间隔。
                            const SizedBox(width: 12),
                            // 【Widget】Container（Flutter 官方装饰盒组件）：绘制一条 1 像素宽、20 像素高的青橙极细竖线，把章节跳转区与右侧操作区清楚分开。
                            Container(
                              width: 1,
                              height: 20,
                              decoration: BoxDecoration(
                                gradient: tokens.panelDivider,
                              ),
                            ),
                            if (onGithubTap != null) ...<Widget>[
                              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在极细竖分割线与 GitHub 源码图标按钮之间隔出 6 像素紧凑距离。
                              const SizedBox(width: 6),
                              // 【Widget】Tooltip（Flutter 官方悬停提示组件）：鼠标停在代码图标上时自动弹出 `'GitHub'` 说明文字，同时照顾读屏无障碍体验。
                              Tooltip(
                                message: 'GitHub',
                                // 【Widget】child（带圆形水波纹反馈的图标点击热区）：点击后调用外部传入的 `onGithubTap` 打开项目源码仓库。
                                // 【Widget】InkWell（Flutter 官方 Material 水波纹点击组件）：纯图标按钮需要明确的圆形按压水波纹反馈，
                                // 因此这里选它并配 `borderRadius: 999` 让波纹保持干净的圆形轮廓。
                                child: InkWell(
                                  onTap: onGithubTap,
                                  borderRadius: BorderRadius.circular(999),
                                  // 【Widget】child（向外扩展出 34x34 易点热区的图标内边距）：让鼠标和手指更容易准确点中代码图标。
                                  // 【Widget】Padding（Flutter 官方留白容器）：在 18 像素图标的四周各加 8 像素内边距，扩大实际可点击范围。
                                  child: Padding(
                                    padding: const EdgeInsets.all(8),
                                    // 【Widget】Icon（Flutter 官方矢量图标组件）：渲染代码尖括号图标 `Icons.code_rounded`，直观代表 GitHub 源码仓库入口。
                                    child: Icon(
                                      Icons.code_rounded,
                                      size: 18,
                                      color: tokens.textSecondary,
                                    ),
                                  ),
                                ),
                              ),
                            ],
                            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在右侧主行动按钮前面空出 8 像素间距，让主按钮独立醒目。
                            const SizedBox(width: 8),
                          ] else ...<Widget>[
                            // 移动端 `<768px` 极简折叠布局：保留品牌 + 当前章节等宽徽标 + 右侧 AI 分身按钮
                            // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：吃掉中间剩余空间，把当前章节徽标和主按钮稳稳推到胶囊右侧。
                            const Spacer(),
                            // 【Widget】Text（Flutter 官方文本渲染组件）：在移动端省去完整章节条，只用荧光青等宽字体简洁显示当前所在章节名称。
                            Text(
                              activeChapter.label,
                              style: tokens.monoStyle(
                                fontSize: 11,
                                color: tokens.accentCyan,
                              ),
                            ),
                            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在移动端当前章节小徽标和右侧 AI 分身按钮之间隔出 10 像素间距。
                            const SizedBox(width: 10),
                          ],
                          // 【Widget】_AiTwinCtaButton（本文件私有右侧主行动按钮）：高饱和青橙渐变胶囊，点击后一键快进飞往 `04 AI 分身` 对话专栏。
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

/// 【Widget】`_BrandButton`（本文件私有顶栏左侧品牌标识按钮）：组合星芒徽章与双色域名文字，点击后平滑倒放回开场第一幕。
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
    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：在桌面端鼠标滑到品牌标识区域时立刻切换成手型点击光标，提示可点击返回开场。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      // 【Widget】child（覆盖整块品牌区域的点击热区）：确保点在徽章、文字或中间空隙上都能顺利触发回调。
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应品牌区点击并触发外部传入的 `onTap` 回调，`HitTestBehavior.opaque` 让整块透明空白也同样可点。
      child: GestureDetector(
        onTap: onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（圆形徽章、品牌名与 `.me` 后缀组成的水平图文行）：按内容自然宽度紧凑收拢。
        // 【Widget】Row（Flutter 官方水平线性布局）：把左侧发光星芒圆章和右侧双色品牌域名并排摆放在同一行里。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】Container（Flutter 官方装饰盒组件）：画出 26x26 的圆形青橙流光渐变徽章底盘并叠加一层荧光青外发光投影。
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
              // 【Widget】child（居中嵌在圆形徽章正中的暗黑星芒图标）：深黑轮廓与亮青橙底色形成利落对比。
              // 【Widget】Center（Flutter 官方居中容器）：把 14 像素的星芒图标稳稳摆在 26x26 圆形渐变徽章的正中心。
              child: const Center(
                // 【Widget】Icon（Flutter 官方矢量图标组件）：用编译期常量渲染星芒图标 `Icons.auto_awesome_rounded`，省去重复构建开销。
                child: Icon(
                  Icons.auto_awesome_rounded,
                  size: 14,
                  color: Color(0xFF091114),
                ),
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在圆形星芒徽章和品牌主名称之间留出 9 像素水平间距。
            const SizedBox(width: 9),
            // 【Widget】Text（Flutter 官方文本渲染组件）：用 15 像素粗体暖米白色清晰展示外部传入的品牌主名称。
            Text(
              brandName,
              style: TextStyle(
                color: tokens.textPrimary,
                fontSize: 15,
                fontWeight: FontWeight.w700,
                letterSpacing: -0.2,
              ),
            ),
            // 【Widget】Text（Flutter 官方文本渲染组件）：用暖日落橙等宽字体紧贴渲染域名后缀 `.me`，强化个人数字名片的辨识度。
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

/// 【Widget】`_NavChapterItem`（本文件私有单个导航章节胶囊按钮）：独立管理悬停底光与激活青橙圆点伸缩动画，避免悬停时重绘整条顶栏。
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

    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知器）：单独监听这一个章节按钮的移入和移出，只刷新本按钮自己而不会连累旁边其他章节按钮。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】child（覆盖整个章节胶囊的点击热区）：确保胶囊内任意位置都能顺利响应点击并跳转章节。
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并调用外部 `onTap` 回调，触发平滑快进或倒放到对应叙事章节。
      child: GestureDetector(
        onTap: widget.onTap,
        behavior: HitTestBehavior.opaque,
        // 【Widget】child（自带底色缓出过渡的章节胶囊外壳）：在 200 毫秒内平滑切换激活青光与悬停柔白底色。
        // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器）：自动托管胶囊底色在激活淡青光、悬停柔白光和默认透明三种状态之间的丝滑过渡。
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
          // 【Widget】child（左侧伸缩指示圆点与右侧章节名称组成的水平行）：宽度紧贴当前内容自然伸展。
          // 【Widget】Row（Flutter 官方水平线性布局）：把左侧会滑出收拢的激活发光圆点与右侧章节中文标签紧贴排在一行里。
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】AnimatedContainer（Flutter 官方隐式滑块光点动画容器）：当前章节被激活时在 220 毫秒内把宽度和右边距同步从 0 撑开到 6 像素，
              // 顺势轻轻推开右侧文字并亮起带暖橙光晕的青橙圆点，失活时则平滑缩回消失。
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
              // 【Widget】Text（Flutter 官方文本渲染组件）：渲染章节中文标签，激活或悬停时提亮为暖米白色，激活时额外加粗为 `FontWeight.w600`。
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

/// 【Widget】`_AiTwinCtaButton`（本文件私有顶栏右侧高饱和主行动按钮）：用高对比度青橙渐变胶囊引导访客一键跳转并体验 AI 数字分身。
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
    // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知器）：在桌面端滑到按钮上时切换成手型光标并局部刷新 `_hovered`，点亮更强的暖橙外发光。
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      onEnter: (_) => setState(() => _hovered = true),
      onExit: (_) => setState(() => _hovered = false),
      // 【Widget】child（主行动按钮的整块点击热区）：点击后直接通知外层平滑飞往 `NarrativeChapter.twin`。
      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并调用外部传入的 `onTap`，触发一键快进到 AI 分身专栏的平滑动画。
      child: GestureDetector(
        onTap: widget.onTap,
        // 【Widget】child（高饱和青橙渐变且带外发光过渡的胶囊按钮本体）：悬停或处于对话章节时暖橙光晕柔滑扩散。
        // 【Widget】AnimatedContainer（Flutter 官方隐式动画容器）：在 200 毫秒内平滑增强或收拢按钮外圈的暖橙投影半径，给予清晰精致的按压引导。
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
          // 【Widget】child（声明为编译期常量的静态图标与文字行）：内部图文永不变化，用 `const` 避免悬停光晕动画重绘时反复分配新对象。
          // 【Widget】Row（Flutter 官方水平线性布局）：把左侧声波律动图标与右侧深黑高对比度 `'AI 分身'` 文案紧凑排在同一行里。
          child: const Row(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              // 【Widget】Icon（Flutter 官方矢量图标组件）：用编译期常量渲染声波律动图标 `Icons.graphic_eq_rounded`，形象表达实时语音与对话分身。
              Icon(
                Icons.graphic_eq_rounded,
                size: 15,
                color: Color(0xFF091114),
              ),
              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：在声波图标和 `'AI 分身'` 按钮文案之间隔出 6 像素紧凑水平间距。
              SizedBox(width: 6),
              // 【Widget】Text（Flutter 官方文本渲染组件）：用编译期常量渲染深曜石黑主文案 `'AI 分身'`，搭配亮青橙渐变底色保证极高可读对比度。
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
