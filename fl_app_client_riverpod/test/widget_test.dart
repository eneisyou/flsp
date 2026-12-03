// =============================================================================
// 【L1 文件定位】纯 Riverpod 对照应用端到端冒烟测试（fl_app_client_riverpod/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 职责：在 `1440×900` 桌面逻辑视口下使用 `ProviderScope(overrides: [...])` 包裹完整
//   `FlspApp`，无需在 `FlspApp` 构造函数添加任何测试专有参数，直接覆写三个仓储 Provider，
//   验证首屏零崩溃渲染、悬浮胶囊导航栏以及左下角 `STATE · Riverpod` 状态管理路线角标。
// - 上下游联动：
//   * 被测根入口：`lib/main.dart` 中的 `FlspApp`；
//   * 依赖覆写点：`lib/providers/data_providers.dart` 中的三个仓储 Provider。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/main.dart';
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

class _MockResumeRepository extends Mock implements ResumeRepository {}

class _MockVisitorRepository extends Mock implements VisitorRepository {}

class _MockTwinRepository extends Mock implements TwinRepository {}

void main() {
  testWidgets(
    'FlspApp (Riverpod) renders 3D portfolio shell, navbar, intro title, and Riverpod badge',
    (WidgetTester tester) async {
      // 显式指定桌面宽屏逻辑尺寸以确保顶部胶囊导航完整展开，并在用例结束时还原默认窗口配置。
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

      // 【Widget】ProviderScope（flutter_riverpod 根级依赖作用域容器）：直接通过 `overrides` 注入三个
      // Mock 仓储，`FlspApp` 保持与生产启动 100% 相同的零参数调用方式。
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
      // 3D 舞台背景呼吸动画是无限循环播放的，这里显式推进固定 100 毫秒帧而不是调用会超时的 `pumpAndSettle()`。
      await tester.pump(const Duration(milliseconds: 100));

      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Riverpod'), findsOneWidget);
    },
  );
}
