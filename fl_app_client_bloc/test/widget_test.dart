// =============================================================================
// 【文件定位】纯 Bloc 对照应用端到端冒烟测试（fl_app_client_bloc/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 组件冒烟测试（test/）。
// - 【作用与原理】
//   在 `1440×900` 桌面逻辑窗口尺寸下完整挂载 `FlspApp`（包含 `MultiBlocProvider`、五个领域用例、
//   三大 Bloc、`GoRouter`、`PortfolioShellPage` 以及共享的 `PortfolioShellView`），验证首屏能够顺利
//   渲染出顶部导航栏、开场标题以及左下角的 `STATE · Bloc` 状态管理版本标识。
// - 【依赖来源】
//   使用 `mocktail` 创建三个仓储模拟对象并直接传给 `FlspApp`，跳过全局 `get_it` 容器与真实网络请求。
// - 【调用链路】
//   被测入口为 `lib/main.dart` 的 `FlspApp`，由 `flutter test` 自动执行。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_bloc/main.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身定义

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】桌面首屏组件冒烟测试

void main() {
  testWidgets(
    'FlspApp (Bloc) renders 3D portfolio shell, navbar, intro title, and Bloc badge',
    (WidgetTester tester) async {
      // 指定桌面端宽屏逻辑尺寸，让顶部悬浮胶囊导航栏完整展开，并在测试结束时恢复默认视口。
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

      // 【Widget】FlspApp（纯 Bloc 对照应用根组件）：通过构造参数传入三个模拟仓储完成离线首屏挂载。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 【避坑提醒】3D 舞台背景呼吸动画会无限循环播放，这里显式推进 100 毫秒帧，不能用会一直等待直到超时的 `pumpAndSettle()`。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Bloc'), findsOneWidget);
    },
  );

  testWidgets(
    'FlspApp (Bloc) supports deep-link detail route, optimistic like, and back navigation',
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
