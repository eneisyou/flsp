// =============================================================================
// 【L1 文件定位】纯 Cubit 对照应用端到端冒烟测试（fl_app_client_cubit/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 职责：在 `1440×900` 桌面逻辑视口下挂载完整 `FlspApp`（包含 `MultiBlocProvider`、
//   `GoRouter`、`PortfolioShellPage` 与共享 `PortfolioShellView`），通过注入 Mock 仓储
//   验证首屏渲染、悬浮顶栏导航以及左下角 `STATE · Cubit` 状态管理路线徽章。
// - 上下游联动：
//   * 被测根入口：`lib/main.dart` 中的 `FlspApp`；
//   * 替身依赖：`da_pkg_common` 的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/main.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  testWidgets(
    'FlspApp (Cubit) renders 3D portfolio shell, navbar, intro title, and Cubit badge',
    (WidgetTester tester) async {
      // 显式指定宽屏桌面视口尺寸以完整展示顶部胶囊导航栏，并在测试结束后自动恢复默认值。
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

      // 【Widget】FlspApp（纯 Cubit 对照应用根组件）：通过构造参数注入三个替身仓储完成离线挂载。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 3D 舞台背景呼吸动画循环播放，使用固定时长 `pump` 推进动画帧以避免 `pumpAndSettle()` 超时。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Cubit'), findsOneWidget);
    },
  );
}
