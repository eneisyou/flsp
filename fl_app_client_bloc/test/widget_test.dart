// =============================================================================
// 【L1 文件定位】纯 Bloc 对照应用端到端冒烟测试（fl_app_client_bloc/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 职责：在 `1440×900` 桌面逻辑视口下挂载完整的 `FlspApp`（包含 `MultiBlocProvider`、
//   `GoRouter`、`PortfolioShellPage` 与共享 `PortfolioShellView`），通过注入 Mock 仓储
//   验证首屏零崩溃渲染、悬浮顶栏导航以及左下角 `STATE · Bloc` 状态管理路线角标。
// - 上下游联动：
//   * 被测根入口：`lib/main.dart` 中的 `FlspApp`；
//   * 替身依赖：`da_pkg_common` 的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_bloc/main.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  testWidgets(
    'FlspApp (Bloc) renders 3D portfolio shell, navbar, intro title, and Bloc badge',
    (WidgetTester tester) async {
      // 显式指定桌面端宽屏逻辑尺寸，确保顶部悬浮胶囊导航栏完整展开，并在用例结束时自动还原。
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

      // 【Widget】FlspApp（纯 Bloc 对照应用根组件）：通过构造参数注入三个替身仓储完成离线冒烟挂载。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 3D 舞台背景呼吸动画是无限循环播放的，这里显式推进 100 毫秒帧而不是调用会超时的 `pumpAndSettle()`。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Bloc'), findsOneWidget);
    },
  );
}
