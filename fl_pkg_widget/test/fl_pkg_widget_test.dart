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
        // 【Widget】MaterialApp：挂载全站电影三色主题。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】Scaffold：承载响应式设计系统组合测试树。
          home: Scaffold(
            // 【Widget】ResponsiveContainer：测试最大宽度约束与自适应边距。
            body: ResponsiveContainer(
              // 【Widget】child（响应式容器内的多列流式栅格）：接收受限可用宽度。
              // 【Widget】ResponsiveGrid：测试基于 `LayoutBuilder + Wrap` 的列宽计算。
              child: ResponsiveGrid(
                minItemWidth: 200,
                // 【Widget】children（单张带显式交错入场动画的磨砂玻璃卡片）：端到端联调三组件。
                children: <Widget>[
                  // 【Widget】FadeSlideEntrance：测试 40ms 延迟后的显式 `AnimationController` 淡入上浮生命周期。
                  FadeSlideEntrance(
                    delay: const Duration(milliseconds: 40),
                    // 【Widget】child（受入场动效驱动的磨砂卡片）：验证点击回调无遮挡透传。
                    // 【Widget】GlassCard：测试半透明深青玻璃渲染与 `onTap` 手势触发。
                    child: GlassCard(
                      onTap: () => tapped = true,
                      // 【Widget】child（卡片内测试文本）：作为查找锚点与点击目标。
                      // 【Widget】Text：`const` 卡片内容文本。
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
}
