// =============================================================================
// 【文件定位】纯 Cubit 对照应用端到端组件冒烟测试（fl_app_client_cubit/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Widget 测试层（test/），在无真实网络环境下挂载完整根应用检验首屏渲染。
// - 【作用与原理】
//   将测试视口设置为 `1440×900` 桌面尺寸，通过 `FlspApp` 构造参数传入三个模拟数据仓储，
//   驱动真实的 5 个业务用例、3 个 Cubit、`GoRouter`、`PortfolioShellPage` 以及共享的 `PortfolioShellView`，
//   验证品牌标题、开场文案、顶部悬浮导航项以及左下角 `STATE · Cubit` 徽章均可正常渲染。
// - 【调用链路】
//   * 被测根入口：`lib/main.dart` 中的 `FlspApp`；
//   * 模拟依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/main.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身声明

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】完整应用首屏渲染冒烟测试

void main() {
  testWidgets(
    'FlspApp (Cubit) renders 3D portfolio shell, navbar, intro title, and Cubit badge',
    (WidgetTester tester) async {
      // 显式指定桌面宽屏视口尺寸以展开完整顶部导航栏，并在测试结束后自动恢复测试框架默认值。
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      final resumeRepo = _MockResumeRepository();
      final visitorRepo = _MockVisitorRepository();
      final twinRepo = _MockTwinRepository();

      when(() => resumeRepo.loadResumeSnapshot()).thenAnswer(
        (_) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (_) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );

      // 【Widget】FlspApp（纯 Cubit 对照应用根组件）：传入三个模拟仓储并在内部自动组装真实业务用例与 Cubit。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 【避坑提醒】3D 舞台背景带有无限循环呼吸动画，这里必须用固定时长 `pump` 推进动画帧，
      // 否则调用 `pumpAndSettle()` 会因为动画永不停止而等待超时。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Cubit'), findsOneWidget);
    },
  );

  testWidgets(
    'FlspApp (Cubit) supports deep-link detail route, optimistic like, and back navigation',
    (WidgetTester tester) async {
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      registerFallbackValue(
        const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 512,
        ),
      );

      final resumeRepo = _MockResumeRepository();
      final visitorRepo = _MockVisitorRepository();
      final twinRepo = _MockTwinRepository();

      when(() => resumeRepo.loadResumeSnapshot()).thenAnswer(
        (_) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (_) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );
      when(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).thenAnswer(
        (_) async => const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 512,
        ),
      );

      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
          initialLocation: '/projects/flsp-monorepo',
        ),
      );
      await tester.pump(const Duration(milliseconds: 500));

      expect(find.byKey(FlspTestKeys.projectDetailLikeButton), findsOneWidget);
      expect(find.text('128'), findsOneWidget);

      await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
      await tester.pump(const Duration(milliseconds: 120));
      expect(find.text('129'), findsOneWidget);
      verify(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).called(1);

      await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
      // 先泵一帧触发 GoRouter 切回 '/' 并启动右侧 AnimatedSwitcher 退场动画，再推进 400ms 完成退场销毁
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      expect(find.byKey(FlspTestKeys.projectDetailBackButton), findsNothing);
    },
  );
}
