// =============================================================================
// 【文件定位】纯 Riverpod 对照应用界面冒烟测试（fl_app_client_riverpod/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 完整 Widget 渲染冒烟测试（test/）。
// - 【作用与原理】
//   在 `1440×900` 桌面逻辑视口下，使用 `ProviderScope(overrides: [...])` 包裹完整的 `FlspApp` 并启动渲染，
//   验证首屏能够正常打开而不报错，且顶部悬浮胶囊导航栏、开场标题以及左下角的 `STATE · Riverpod` 徽章
//   都能正确出现在界面上。
// - 【依赖来源】
//   通过 `ProviderScope.overrides` 直接替换 `lib/providers/data_providers.dart` 中的三个底层仓储 Provider；
//   五个业务用例和三个状态 Notifier 全部走生产真实代码，且 `FlspApp` 无需额外添加测试专有构造参数。
// - 【调用链路】
//   * 被测根入口：`lib/main.dart` 中的 `FlspApp`；
//   * 依赖替换点：`lib/providers/data_providers.dart` 中的 `resumeRepositoryProvider`、
//     `visitorRepositoryProvider` 与 `twinRepositoryProvider`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/main.dart';
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

// 【分区】仓储测试替身类

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】桌面端首屏渲染冒烟测试

void main() {
  testWidgets(
    'FlspApp (Riverpod) renders 3D portfolio shell, navbar, intro title, and Riverpod badge',
    (WidgetTester tester) async {
      // 指定桌面宽屏尺寸让顶部悬浮导航栏完整展开，并在测试结束后恢复默认测试视口配置。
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

      // 【Widget】ProviderScope（`flutter_riverpod` 根级状态容器）：通过 `overrides` 替换三个底层仓储，
      // `FlspApp` 与线上生产启动方式完全一致，不添加任何测试专用参数。
      await tester.pumpWidget(
        ProviderScope(
          overrides: [
            resumeRepositoryProvider.overrideWithValue(resumeRepo),
            visitorRepositoryProvider.overrideWithValue(visitorRepo),
            twinRepositoryProvider.overrideWithValue(twinRepo),
          ],
          child: const FlspApp(),
        ),
      );
      // 【避坑提醒】3D 舞台背景呼吸动画是无限循环播放的，这里显式推进 100 毫秒渲染帧，不能调用 `pumpAndSettle()`，否则会一直等到超时。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Riverpod'), findsOneWidget);
    },
  );

  testWidgets(
    'FlspApp (Riverpod) supports deep-link detail route, optimistic like, and back navigation',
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
        ProviderScope(
          overrides: [
            resumeRepositoryProvider.overrideWithValue(resumeRepo),
            visitorRepositoryProvider.overrideWithValue(visitorRepo),
            twinRepositoryProvider.overrideWithValue(twinRepo),
          ],
          child: const FlspApp(initialLocation: '/projects/flsp-monorepo'),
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
