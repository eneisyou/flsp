// =============================================================================
// 【L1 文件定位】`fl_pkg_widget` 设计系统组件与物理阻尼单元测试套件（前端测试金字塔第二层）
// -----------------------------------------------------------------------------
// - 职责：在无头 Flutter Test 渲染环境中快速验证 `fl_pkg_widget` 的四大核心模块：
//   1) `FlspThemeTokens`：`ThemeExtension` 注册完整性、黑·青·橙色值与 `lerp` 渐变插值；
//   2) `NarrativeScrollController`：滚轮向下正放 + 等量向上 100% 原路精确倒放、Animated Scrub Jump
//      途经中间帧验证与人手打断接管、以及 `lockScroll` 滚动防冲突锁；
//   3) `FloatingCapsuleNavbar`：桌面宽屏（1440x900）章节渲染与点击回调派发；
//   4) 设计系统组合组件：`ResponsiveContainer` + `ResponsiveGrid` + `FadeSlideEntrance`（显式入场）
//      + `GlassCard`（隐式悬停与点击回调）端到端协同渲染。
// - 执行命令：在 `fl_pkg_widget/` 目录下运行 `flutter test`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

/// 组件与引擎测试总入口。
void main() {
  // ---------------------------------------------------------------------------
  // 测试组 1：电影三色流光主题扩展（ThemeExtension）
  // ---------------------------------------------------------------------------
  group('FlspThemeTokens', () {
    test('buildFlspTheme registers unified Black-Cyan-Orange cinematic tokens', () {
      final theme = buildFlspTheme();
      // 验证自定义 `ThemeExtension<FlspThemeTokens>` 已正确挂载到 `ThemeData.extensions`
      final tokens = theme.extension<FlspThemeTokens>();

      expect(tokens, isNotNull);
      expect(tokens!.textPrimary, const Color(0xFFF6F4EF));
      expect(tokens.accentCyan, const Color(0xFF2DD4BF));
      expect(tokens.accentOrange, const Color(0xFFFB923C));
      expect(tokens.stageGradient.colors.length, 5);
      expect(tokens.panelSurface.colors.length, 4);

      // 验证 `lerp` 线性插值方法无空指针异常且同色板中点插值保持不变
      final lerped = tokens.lerp(FlspThemeTokens.cinematic, 0.5);
      expect(lerped.accentCyan, tokens.accentCyan);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 2：四阶段 3D 叙事单轴物理阻尼状态机（确定性虚拟帧推进）
  // ---------------------------------------------------------------------------
  group('NarrativeScrollController', () {
    test('supports forward and exact reverse wheel scrolling with Lerp damping', () {
      final controller = NarrativeScrollController();
      // 【测试规范】注册 `addTearDown` 确保无论断言成功与否都自动释放 ChangeNotifier，防止测试间句柄泄漏
      addTearDown(controller.dispose);

      expect(controller.masterProgress, 0.0);
      expect(controller.currentStage, NarrativeStage.stage1Intro);

      // 向下滚动正放：以 60fps（16ms/帧）确定性推进 60 帧，验证平滑穿越边界进入 Stage 2
      controller.handleScrollDelta(200);
      for (var i = 0; i < 60; i++) {
        controller.stepFrame(const Duration(milliseconds: 16));
      }
      final forwardProgress = controller.masterProgress;
      expect(forwardProgress, greaterThan(0.25));
      expect(controller.currentStage, NarrativeStage.stage2Resume);

      // 向上等量滚回：推进 80 帧，验证 100% 原路精确倒放回 Stage 1 开场（0.00）
      controller.handleScrollDelta(-200);
      for (var i = 0; i < 80; i++) {
        controller.stepFrame(const Duration(milliseconds: 16));
      }
      expect(controller.masterProgress, closeTo(0.0, 0.01));
      expect(controller.currentStage, NarrativeStage.stage1Intro);
    });

    test('animated scrub jump smoothly traverses intermediate frames and yields to wheel input', () {
      final controller = NarrativeScrollController();
      addTearDown(controller.dispose);

      // 触发顶栏点击直达末栏 `AI 分身`，验证进入自动飞行状态
      controller.animateToChapter(NarrativeChapter.twin);
      expect(controller.isScrubJumping, isTrue);

      // 推进至飞行中段（~1.04s / 2.2s），验证正在途经中间动画帧而非生硬瞬移
      for (var i = 0; i < 65; i++) {
        controller.stepFrame(const Duration(milliseconds: 16));
      }
      final midProgress = controller.masterProgress;
      expect(midProgress, greaterThan(0.5));
      expect(midProgress, lessThan(NarrativeChapter.twin.targetProgress));
      expect(controller.isScrubJumping, isTrue);

      // 飞行中途用户反向滚动滚轮 -> 断言立即打断自动飞行并无缝交还手动控制权
      controller.handleScrollDelta(-120);
      expect(controller.isScrubJumping, isFalse);
      expect(controller.targetProgress, lessThan(midProgress));
    });

    test('lockScroll blocks wheel scroll deltas until unlocked', () {
      final controller = NarrativeScrollController(initialProgress: 1.90);
      addTearDown(controller.dispose);

      // 模拟进入 `/projects/:slug` 详情页或悬停于聊天列表：加锁后滚轮输入必须被彻底屏蔽
      controller.lockScroll = true;
      controller.handleScrollDelta(200);
      controller.stepFrame(const Duration(milliseconds: 32));
      expect(controller.masterProgress, closeTo(1.90, 1e-6));

      // 解锁后恢复正常滚轮推进
      controller.lockScroll = false;
      controller.handleScrollDelta(150);
      for (var i = 0; i < 30; i++) {
        controller.stepFrame(const Duration(milliseconds: 16));
      }
      expect(controller.masterProgress, greaterThan(1.95));
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 3：悬浮磨砂胶囊导航栏 Widget 集成测试
  // ---------------------------------------------------------------------------
  group('FloatingCapsuleNavbar', () {
    testWidgets('renders chapters and dispatches callbacks on tap', (
      WidgetTester tester,
    ) async {
      // 显式将无头测试视口设为桌面宽屏 `1440x900`（DPR=1.0），触发桌面端全章节展开态
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      NarrativeChapter? selected;
      await tester.pumpWidget(
        // 【Widget】MaterialApp（测试宿主应用根容器）：提供 `Theme`、`MediaQuery` 与 `Directionality` 上下文。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】Scaffold（Material 页面骨架）：为 `InkWell` 等组件提供必需的 `Material` 祖先画布。
          home: Scaffold(
            // 【Widget】FloatingCapsuleNavbar（被测悬浮胶囊导航栏）：注入初始激活章节与选择监听器。
            body: FloatingCapsuleNavbar(
              activeChapter: NarrativeChapter.intro,
              onChapterSelected: (chapter) => selected = chapter,
            ),
          ),
        ),
      );

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);

      // 模拟点击中央章节按钮与右侧主 CTA 按钮，验证准确派发对应 `NarrativeChapter` 枚举值
      await tester.tap(find.text('01 项目'));
      await tester.pump();
      expect(selected, NarrativeChapter.projects);

      await tester.tap(find.text('AI 分身'));
      await tester.pump();
      expect(selected, NarrativeChapter.twin);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 4：设计系统核心组合组件（布局 + 显式入场 + 隐式玻璃卡片）Widget 测试
  // ---------------------------------------------------------------------------
  group('Design System Components (ResponsiveGrid, GlassCard, FadeSlideEntrance)', () {
    testWidgets('renders ResponsiveContainer + GlassCard + FadeSlideEntrance cleanly', (
      WidgetTester tester,
    ) async {
      var tapped = false;
      await tester.pumpWidget(
        // 【Widget】MaterialApp（Flutter 测试根应用容器）：把全站的黑青橙电影主题挂到测试环境里，让子组件可以正常读取主题色。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】Scaffold（Flutter 官方页面基础脚手架）：提供测试画布和 Material 交互环境，用来装载下方的设计系统组合组件。
          home: Scaffold(
            // 【Widget】ResponsiveContainer（本包自定义响应式限宽容器）：验证外层容器能按屏幕宽度收窄内容并给出合理的左右留白。
            body: ResponsiveContainer(
              // 【Widget】child（放入响应式容器里的内容子项）：把经过最大宽度限制后的可用空间直接交给里面的流式栅格去排版。
              // 【Widget】ResponsiveGrid（本包自定义自适应多列栅格）：验证栅格可以根据父容器给出的可用宽度自动算好列宽并换行。
              child: ResponsiveGrid(
                minItemWidth: 200,
                // 【Widget】children（栅格里摆放的卡片列表）：放入一张包着入场动效的磨砂卡片，一次性验证三个设计系统组件联动正常。
                children: <Widget>[
                  // 【Widget】FadeSlideEntrance（本包自定义显式淡入上浮组件）：验证延迟 40 毫秒后启动动画、结束后正常释放定时器不泄漏。
                  FadeSlideEntrance(
                    delay: const Duration(milliseconds: 40),
                    // 【Widget】child（接受入场动画驱动的子卡片）：把磨砂玻璃卡片包在动画层里，验证动画结束后点击事件能顺利传到卡片回调。
                    // 【Widget】GlassCard（本包自定义磨砂玻璃卡片）：验证半透明深青背景能正常渲染，并且点击后会触发传入的 `onTap` 回调把 `tapped` 置为真。
                    child: GlassCard(
                      onTap: () => tapped = true,
                      // 【Widget】child（卡片内部放置的示例内容）：用一段清晰的文字作为测试里的查找标记和模拟点击的目标位置。
                      // 【Widget】Text（Flutter 官方文本组件）：渲染编译期常量测试文案，供下方 `find.text` 查找并触发点击验证。
                      child: const Text('Java 25 + MyBatis'),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      );

      // 【WidgetTester 关键技巧】使用 `pumpAndSettle` 推进 40ms Timer 与 420ms 显式动画直至完全落定，
      // 既验证动画自然结束无挂起 Timer 泄漏（若忘记 `cancel` 定时器测试会在此报错），又确保元素可点击！
      await tester.pumpAndSettle(const Duration(milliseconds: 600));
      expect(find.text('Java 25 + MyBatis'), findsOneWidget);

      await tester.tap(find.text('Java 25 + MyBatis'));
      await tester.pump();
      expect(tapped, isTrue);
    });
  });

  // ---------------------------------------------------------------------------
  // 测试组 5：共享业务视图壳层 PortfolioShellView 组件冒烟测试（零状态管理依赖）
  // ---------------------------------------------------------------------------
  group('PortfolioShellView', () {
    testWidgets('renders Stage 1 intro, floating navbar, and optional state architecture badge', (
      WidgetTester tester,
    ) async {
      // 显式将无头测试视口设置为桌面宽屏 1440x900，确保完整展开顶栏章节并检验左下角架构徽章。
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      await tester.pumpWidget(
        // 【Widget】MaterialApp（Flutter 测试根应用容器）：为共享壳层注入黑青橙电影主题与方向上下文。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】PortfolioShellView（被测零状态依赖全视口 3D 叙事外壳组件）：直接通过纯参数注入离线演示快照。
          home: PortfolioShellView(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            selectedCategory: null,
            onCategorySelected: (_) {},
            visitorMessages: DemoResumeData.visitorMessages,
            projectStats: DemoResumeData.initialProjectStats,
            likedSlugs: const <String>{},
            onSubmitVisitorMessage: (_) {},
            onLikeProject: (_) {},
            twinMessages: const <TwinChatEntry>[TwinRepository.welcomeEntry],
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            onAskTwin: (_) {},
            onResetTwin: () {},
            onOpenProjectDetail: (_) {},
            onCloseProjectDetail: () {},
            stateBadgeLabel: 'Riverpod',
          ),
        ),
      );

      // 显式推进固定时长帧而非调用 pumpAndSettle，避免 3D 舞台无限循环呼吸动画导致测试超时。
      await tester.pump(const Duration(milliseconds: 120));

      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Riverpod'), findsOneWidget);
    });

    testWidgets('renders ScopedProjectDetailView overlay and dispatches back/like callbacks', (
      WidgetTester tester,
    ) async {
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      String? likedSlug;
      var closed = false;

      await tester.pumpWidget(
        // 【Widget】MaterialApp（Flutter 测试根应用容器）：提供电影主题与轻提示宿主环境。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】PortfolioShellView（被测共享叙事外壳）：传入 `activeProjectSlug` 模拟直链打开右侧局域详情。
          home: PortfolioShellView(
            bundle: DemoResumeData.bundle,
            analytics: DemoResumeData.analytics,
            selectedCategory: null,
            onCategorySelected: (_) {},
            visitorMessages: DemoResumeData.visitorMessages,
            projectStats: DemoResumeData.initialProjectStats,
            likedSlugs: const <String>{},
            onSubmitVisitorMessage: (_) {},
            onLikeProject: (slug) => likedSlug = slug,
            twinMessages: const <TwinChatEntry>[TwinRepository.welcomeEntry],
            suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
            onAskTwin: (_) {},
            onResetTwin: () {},
            activeProjectSlug: 'flsp-monorepo',
            onOpenProjectDetail: (_) {},
            onCloseProjectDetail: () => closed = true,
            stateBadgeLabel: 'Bloc',
          ),
        ),
      );

      // 推进足够帧数以完成 ScopedProjectDetailView 内部的 340ms FadeSlideEntrance 入场过渡。
      await tester.pump(const Duration(milliseconds: 420));

      expect(find.text('返回 01 精选项目'), findsOneWidget);
      expect(find.text('flsp 全栈 3D 叙事作品集平台'), findsOneWidget);
      expect(find.text('128'), findsOneWidget);
      expect(find.text('问问 AI 分身'), findsOneWidget);

      await tester.tap(find.text('128'));
      await tester.pump(const Duration(milliseconds: 50));
      expect(likedSlug, 'flsp-monorepo');

      await tester.tap(find.text('返回 01 精选项目'));
      await tester.pump(const Duration(milliseconds: 50));
      expect(closed, isTrue);
    });
  });
}
