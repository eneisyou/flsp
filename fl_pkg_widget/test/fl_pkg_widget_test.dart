// =============================================================================
// 【文件定位】共享界面组件库与物理阻尼控制器的测试套件（fl_pkg_widget/test/fl_pkg_widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 组件与单元测试（test/）。
// - 【作用与原理】
//   本测试文件在无头 `flutter_test` 环境中验证 `fl_pkg_widget` 的五大核心模块：
//   1. `FlspThemeTokens`：自定义 `ThemeExtension` 注册、黑·青·橙色值与 `lerp` 渐变插值；
//   2. `NarrativeScrollController`：向下正放与等量向上精确原路倒放、顶栏快进跳转经过中间帧并允许人手打断、以及 `lockScroll` 滚动锁；
//   3. `FloatingCapsuleNavbar`：桌面宽屏（`1440x900`）章节渲染和点击回调触发；
//   4. 布局与动效组合组件：`ResponsiveContainer`、`ResponsiveGrid`、`FadeSlideEntrance` 和 `GlassCard` 协同渲染与定时器回收；
//   5. `PortfolioShellView` 与 `ScopedProjectDetailView`：不依赖状态管理库的主视图与局域项目详情覆盖层冒烟测试。
// - 【调用链路】
//   在 `fl_pkg_widget/` 目录下运行 `flutter test` 即可执行全部用例。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

/// 组件与滚轮物理引擎测试总入口。
void main() {
  // 【分区】测试组 1：电影三色主题扩展（ThemeExtension）
  group('FlspThemeTokens', () {
    test(
      'buildFlspTheme registers unified Black-Cyan-Orange cinematic tokens',
      () {
        final theme = buildFlspTheme();
        // 验证自定义 `FlspThemeTokens` 已挂载到 `ThemeData.extensions`
        final tokens = theme.extension<FlspThemeTokens>();

        expect(tokens, isNotNull);
        expect(tokens!.textPrimary, const Color(0xFFF6F4EF));
        expect(tokens.accentCyan, const Color(0xFF2DD4BF));
        expect(tokens.accentOrange, const Color(0xFFFB923C));
        expect(tokens.stageGradient.colors.length, 5);
        expect(tokens.panelSurface.colors.length, 4);

        // 验证 `lerp` 线性插值无空指针异常，且同色板中点插值结果不变
        final lerped = tokens.lerp(FlspThemeTokens.cinematic, 0.5);
        expect(lerped.accentCyan, tokens.accentCyan);
      },
    );
  });

  // 【分区】测试组 2：四阶段 3D 叙事单轴物理阻尼控制器
  group('NarrativeScrollController', () {
    test(
      'supports forward and exact reverse wheel scrolling with Lerp damping',
      () {
        final controller = NarrativeScrollController();
        // 【规则级别】[工程规范] 用 `addTearDown` 确保测试无论通过还是失败都会释放控制器，避免句柄泄漏。
        addTearDown(controller.dispose);

        expect(controller.masterProgress, 0.0);
        expect(controller.currentStage, NarrativeStage.stage1Intro);

        // 向下滚动正放：按 60fps（16ms/帧）推进 60 帧，验证平滑进入 Stage 2
        controller.handleScrollDelta(200);
        for (var i = 0; i < 60; i++) {
          controller.stepFrame(const Duration(milliseconds: 16));
        }
        final forwardProgress = controller.masterProgress;
        expect(forwardProgress, greaterThan(0.25));
        expect(controller.currentStage, NarrativeStage.stage2Resume);

        // 向上等量滚回：推进 80 帧，验证精确倒放回到 Stage 1 起点（0.00）
        controller.handleScrollDelta(-200);
        for (var i = 0; i < 80; i++) {
          controller.stepFrame(const Duration(milliseconds: 16));
        }
        expect(controller.masterProgress, closeTo(0.0, 0.01));
        expect(controller.currentStage, NarrativeStage.stage1Intro);
      },
    );

    test('animated scrub jump smoothly traverses intermediate frames and yields to wheel input', () {
      final controller = NarrativeScrollController();
      addTearDown(controller.dispose);

      // 点击顶栏跳转到末栏 `AI 分身`，验证进入自动飞行模式
      controller.animateToChapter(NarrativeChapter.twin);
      expect(controller.isScrubJumping, isTrue);

      // 推进到飞行中段（约 1.04s / 2.2s），验证确实在经过中间动画帧而不是直接跳到终点
      for (var i = 0; i < 65; i++) {
        controller.stepFrame(const Duration(milliseconds: 16));
      }
      final midProgress = controller.masterProgress;
      expect(midProgress, greaterThan(0.5));
      expect(midProgress, lessThan(NarrativeChapter.twin.targetProgress));
      expect(controller.isScrubJumping, isTrue);

      // 飞行中途用户反向转动滚轮，验证立即打断自动飞行并把控制权交回给用户
      controller.handleScrollDelta(-120);
      expect(controller.isScrubJumping, isFalse);
      expect(controller.targetProgress, lessThan(midProgress));
    });

    test('lockScroll blocks wheel scroll deltas until unlocked', () {
      final controller = NarrativeScrollController(initialProgress: 1.90);
      addTearDown(controller.dispose);

      // 模拟打开项目详情页或鼠标停在聊天列表上：加锁后滚轮输入必须被屏蔽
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

  // 【分区】测试组 3：顶部悬浮磨砂胶囊导航栏 Widget 测试
  group('FloatingCapsuleNavbar', () {
    testWidgets('renders chapters and dispatches callbacks on tap', (
      WidgetTester tester,
    ) async {
      // 把无头测试视口设为桌面宽屏 `1440x900`（DPR = 1.0），确保展开全部桌面章节按钮
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      NarrativeChapter? selected;
      await tester.pumpWidget(
        // 【Widget】MaterialApp（Flutter 测试根应用）：提供主题、视口尺寸和文字方向上下文。
        MaterialApp(
          theme: buildFlspTheme(),
          // 【Widget】Scaffold（Flutter 页面基础框架）：为内部的 `InkWell` 提供必需的 `Material` 祖先。
          home: Scaffold(
            // 【Widget】FloatingCapsuleNavbar（被测悬浮胶囊导航栏）：传入初始章节与回调验证点击事件。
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

      // 模拟点击章节按钮与右侧主行动按钮，验证回调收到正确的 `NarrativeChapter`
      await tester.tap(find.text('01 项目'));
      await tester.pump();
      expect(selected, NarrativeChapter.projects);

      await tester.tap(find.text('AI 分身'));
      await tester.pump();
      expect(selected, NarrativeChapter.twin);
    });
  });

  // 【分区】测试组 4：布局容器、显式入场与玻璃卡片组合测试
  group(
    'Design System Components (ResponsiveGrid, GlassCard, FadeSlideEntrance)',
    () {
      testWidgets(
        'renders ResponsiveContainer + GlassCard + FadeSlideEntrance cleanly',
        (WidgetTester tester) async {
          var tapped = false;
          await tester.pumpWidget(
            // 【Widget】MaterialApp（Flutter 测试根应用）：挂载黑青橙配色主题供被测组件读取。
            MaterialApp(
              theme: buildFlspTheme(),
              // 【Widget】Scaffold（Flutter 页面基础框架）：提供测试画布承载组合组件。
              home: Scaffold(
                // 【Widget】ResponsiveContainer（本包自定义最大阅读宽度容器）：验证按可用宽度居中限宽和留白。
                body: ResponsiveContainer(
                  // 【Widget】ResponsiveGrid（本包自定义自适应多列栅格）：验证按父容器宽度算好列宽并排布子卡片。
                  child: ResponsiveGrid(
                    minItemWidth: 200,
                    children: <Widget>[
                      // 【Widget】FadeSlideEntrance（本包自定义显式淡入上浮组件）：验证延迟 40ms 启动动画并在结束后不留挂起定时器。
                      FadeSlideEntrance(
                        delay: const Duration(milliseconds: 40),
                        // 【Widget】GlassCard（本包自定义磨砂玻璃交互卡片）：验证卡片正常绘制并在点击时触发 `onTap` 回调。
                        child: GlassCard(
                          onTap: () => tapped = true,
                          // 【Widget】Text（Flutter 官方文本组件）：渲染测试文案供查找和点击断言。
                          child: const Text('Java 25 + MyBatis'),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          );

          // 【避坑提醒】用 `pumpAndSettle` 推进 40ms 延迟计时器与 420ms 入场动画直至彻底静止，
          // 如果组件忘了取消挂起的 `Timer`，`flutter_test` 会在这里直接报错。
          await tester.pumpAndSettle(const Duration(milliseconds: 600));
          expect(find.text('Java 25 + MyBatis'), findsOneWidget);

          await tester.tap(find.text('Java 25 + MyBatis'));
          await tester.pump();
          expect(tapped, isTrue);
        },
      );
    },
  );

  // 【分区】测试组 5：共享主视图 PortfolioShellView 与项目详情冒烟测试
  group('PortfolioShellView', () {
    testWidgets(
      'renders Stage 1 intro, floating navbar, and optional state architecture badge',
      (WidgetTester tester) async {
        // 将测试视口设为桌面宽屏 `1440x900`，展开全部顶栏章节并检查左下角版本角标
        tester.view.physicalSize = const Size(1440, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        await tester.pumpWidget(
          // 【Widget】MaterialApp（Flutter 测试根应用）：提供电影主题与基础上下文。
          MaterialApp(
            theme: buildFlspTheme(),
            // 【Widget】PortfolioShellView（被测全视口 3D 叙事主视图）：直接传入本地演示数据快照与空回调验证渲染。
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

        // 【避坑提醒】此处必须用固定时长 `pump(...)` 而不能调用 `pumpAndSettle()`，
        // 因为底层 3D 舞台有一个无限循环的 8 秒呼吸动画，调用 `pumpAndSettle()` 会一直等到超时失败。
        await tester.pump(const Duration(milliseconds: 120));

        expect(find.text('About Eneisyou'), findsOneWidget);
        expect(find.text('eneisyou'), findsOneWidget);
        expect(find.text('01 项目'), findsOneWidget);
        expect(find.text('AI 分身'), findsOneWidget);
        expect(find.text('STATE · Riverpod'), findsOneWidget);
      },
    );

    testWidgets(
      'renders ScopedProjectDetailView overlay and dispatches back/like callbacks',
      (WidgetTester tester) async {
        tester.view.physicalSize = const Size(1440, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        String? likedSlug;
        var closed = false;

        await tester.pumpWidget(
          // 【Widget】MaterialApp（Flutter 测试根应用）：提供主题和轻提示宿主环境。
          MaterialApp(
            theme: buildFlspTheme(),
            // 【Widget】PortfolioShellView（被测全视口 3D 叙事主视图）：传入 `activeProjectSlug` 模拟直接打开右侧项目详情页。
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

        // 推进足够帧数以播完 `ScopedProjectDetailView` 内 340ms 的 `FadeSlideEntrance` 入场动画
        await tester.pump(const Duration(milliseconds: 420));

        expect(find.text('返回 01 精选项目'), findsOneWidget);
        expect(find.text('flsp 全栈 3D 叙事作品集平台'), findsOneWidget);
        expect(find.text('128'), findsOneWidget);
        expect(find.text('问问 AI 分身'), findsOneWidget);

        await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
        await tester.pump(const Duration(milliseconds: 50));
        expect(likedSlug, 'flsp-monorepo');

        await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
        await tester.pump(const Duration(milliseconds: 50));
        expect(closed, isTrue);
      },
    );
  });

  // 【分区】测试组 6：强交互业务专栏 Widget 测试（基于跨端 FlspTestKeys 契约）
  group('Interactive Section Views (FlspTestKeys Contract)', () {
    testWidgets(
      'VisitorSectionView validates empty fields, switches type chip, and submits trimmed payload',
      (WidgetTester tester) async {
        tester.view.physicalSize = const Size(1280, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        SubmitVisitorMessageRequest? submitted;
        await tester.pumpWidget(
          MaterialApp(
            theme: buildFlspTheme(),
            home: Scaffold(
              body: VisitorSectionView(
                messages: DemoResumeData.visitorMessages,
                isSubmitting: false,
                onSubmitMessage: (req) => submitted = req,
                onToggleScrollLock: (_) {},
              ),
            ),
          ),
        );

        // 1. 直接点击提交按钮应触发必填校验，且不会调用 onSubmitMessage
        await tester.tap(find.byKey(FlspTestKeys.visitorSubmitButton));
        await tester.pump();
        expect(find.text('请输入你的称呼'), findsOneWidget);
        expect(find.text('请填写至少 4 个字的内容'), findsOneWidget);
        expect(submitted, isNull);

        // 2. 切换为「公开留言」并填写合法字段，验证回调收到清理空白后的请求且正文框被清空
        await tester.tap(find.byKey(FlspTestKeys.visitorTypeGuestbook));
        await tester.pump();
        await tester.enterText(
          find.byKey(FlspTestKeys.visitorNameField),
          '  测试架构师  ',
        );
        await tester.enterText(
          find.byKey(FlspTestKeys.visitorCompanyField),
          'Tokyo Cloud Inc.',
        );
        await tester.enterText(
          find.byKey(FlspTestKeys.visitorContentField),
          '这套前后端对称测试体系非常清晰！',
        );
        await tester.tap(find.byKey(FlspTestKeys.visitorSubmitButton));
        await tester.pump();

        expect(submitted, isNotNull);
        expect(submitted!.visitorName, '测试架构师');
        expect(submitted!.company, 'Tokyo Cloud Inc.');
        expect(submitted!.messageType, 'GUESTBOOK');
        expect(submitted!.content, '这套前后端对称测试体系非常清晰！');
      },
    );

    testWidgets(
      'SkillsSectionView filters skills by category chip and resets via All chip',
      (WidgetTester tester) async {
        tester.view.physicalSize = const Size(1280, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        final firstCategory = DemoResumeData.skills.first.category;
        String? selectedCategory;

        await tester.pumpWidget(
          StatefulBuilder(
            builder: (context, setState) {
              return MaterialApp(
                theme: buildFlspTheme(),
                home: Scaffold(
                  body: SkillsSectionView(
                    skills: DemoResumeData.skills,
                    analytics: DemoResumeData.analytics,
                    selectedCategory: selectedCategory,
                    onCategorySelected: (cat) =>
                        setState(() => selectedCategory = cat),
                  ),
                ),
              );
            },
          ),
        );
        await tester.pumpAndSettle(const Duration(milliseconds: 900));

        await tester.tap(
          find.byKey(FlspTestKeys.skillFilterCategory(firstCategory)),
        );
        await tester.pumpAndSettle(const Duration(milliseconds: 900));
        expect(selectedCategory, firstCategory);

        // 只保留选中分类的技能条目
        for (final skill in DemoResumeData.skills) {
          final matcher = skill.category == firstCategory
              ? findsOneWidget
              : findsNothing;
          expect(find.byKey(FlspTestKeys.skillItem(skill.name)), matcher);
        }

        // 点击「全部」胶囊恢复全量展示
        await tester.tap(find.byKey(FlspTestKeys.skillFilterAll));
        await tester.pumpAndSettle(const Duration(milliseconds: 900));
        expect(selectedCategory, isNull);
      },
    );

    testWidgets(
      'ProjectsSectionView separates like pill taps from opening project detail',
      (WidgetTester tester) async {
        tester.view.physicalSize = const Size(1280, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        ProjectDto? opened;
        String? liked;
        final target = DemoResumeData.projects.first;

        await tester.pumpWidget(
          MaterialApp(
            theme: buildFlspTheme(),
            home: Scaffold(
              body: ProjectsSectionView(
                projects: DemoResumeData.projects,
                projectStats: DemoResumeData.initialProjectStats,
                likedSlugs: const <String>{},
                onProjectSelected: (p) => opened = p,
                onLikeProject: (slug) => liked = slug,
              ),
            ),
          ),
        );
        await tester.pump(const Duration(milliseconds: 200));

        // 点赞胶囊应只触发 onLikeProject，不误触打开详情
        await tester.tap(find.byKey(FlspTestKeys.projectLikePill(target.slug)));
        await tester.pump();
        expect(liked, target.slug);
        expect(opened, isNull);

        // 点击顶部预览横幅应打开详情
        await tester.tap(find.byKey(FlspTestKeys.projectPreviewBanner));
        await tester.pump();
        expect(opened?.slug, target.slug);
      },
    );

    testWidgets(
      'TwinChatSectionView dispatches manual prompt, suggestion chip, and reset callbacks',
      (WidgetTester tester) async {
        tester.view.physicalSize = const Size(1280, 900);
        tester.view.devicePixelRatio = 1.0;
        addTearDown(tester.view.resetPhysicalSize);
        addTearDown(tester.view.resetDevicePixelRatio);

        final sentQuestions = <String>[];
        var resetCount = 0;

        await tester.pumpWidget(
          MaterialApp(
            theme: buildFlspTheme(),
            home: Scaffold(
              body: TwinChatSectionView(
                messages: const <TwinChatEntry>[TwinRepository.welcomeEntry],
                isThinking: false,
                suggestedQuestions: TwinRepository.defaultSuggestedQuestions,
                onSendQuestion: sentQuestions.add,
                onResetConversation: () => resetCount++,
                onToggleScrollLock: (_) {},
              ),
            ),
          ),
        );

        await tester.tap(find.byKey(FlspTestKeys.twinSuggestionChip(0)));
        await tester.pump(const Duration(milliseconds: 100));
        expect(
          sentQuestions.last,
          TwinRepository.defaultSuggestedQuestions.first,
        );

        await tester.enterText(
          find.byKey(FlspTestKeys.twinInputField),
          '介绍一下双云 Serverless 事件机制',
        );
        await tester.tap(find.byKey(FlspTestKeys.twinSendButton));
        await tester.pump(const Duration(milliseconds: 100));
        expect(sentQuestions.last, '介绍一下双云 Serverless 事件机制');

        await tester.tap(find.byKey(FlspTestKeys.twinResetButton));
        await tester.pump();
        expect(resetCount, 1);
      },
    );
  });
}
