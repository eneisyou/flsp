// =============================================================================
// 【文件定位】纯 Riverpod 对照应用界面冒烟与路由交互测试（fl_app_client_riverpod/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 完整 Widget 渲染冒烟测试（`test/`）。
// - 【作用与原理】
//   在 `1440x900` 桌面逻辑视口下，使用 `ProviderScope(overrides: [...])` 包裹完整的生产根组件 `FlspApp` 验证两条链路：
//   1. 首页 `/` 正常渲染顶部悬浮胶囊导航栏、Stage 1 开场标题与左下角 `STATE · Riverpod` 架构徽章；
//   2. 以深链 `/projects/flsp-monorepo` 启动时右侧直接展开 `ScopedProjectDetailView`，点击点赞触发真实用例与仓储对齐，
//      再点击返回按钮由 `GoRouter` 切回 `/` 并平稳退场销毁详情页。
// - 【依赖来源与调用链路】
//   * 依赖替换点：`fl_app_client_riverpod/lib/providers/data_providers.dart` 中的三个底层仓储 Provider；
//   * 被测根入口：`fl_app_client_riverpod/lib/main.dart` 中的 `FlspApp`（零测试专用构造参数，与线上启动路径完全一致）；
//   * 质量门禁：本地 `flutter test` 与 `.github/workflows/put.yaml` 自动执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取仓储类型、DTO 与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入被测应用根组件 `FlspApp`。
import 'package:fl_app_client_riverpod/main.dart';
// 引入底层仓储 Provider 定义，供 `ProviderScope.overrides` 替换为 Mock 仓储。
import 'package:fl_app_client_riverpod/providers/data_providers.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，以稳定 `ValueKey<String>` 定位点赞与返回按钮。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Riverpod 3 根状态容器 `ProviderScope`。
import 'package:flutter_riverpod/flutter_riverpod.dart';
// 引入 Flutter 无头组件测试框架。
import 'package:flutter_test/flutter_test.dart';
// 引入 Material 3 组件库以使用 `Size`。
import 'package:material_ui/material_ui.dart';
// 引入 Mock 库 `mocktail`。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储测试替身类

/// 简历数据仓储模拟替身。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】桌面端首屏与深链详情渲染冒烟测试

/// Widget 冒烟测试入口。
void main() {
  testWidgets(
    'FlspApp (Riverpod) renders 3D portfolio shell, navbar, intro title, and Riverpod badge',
    (
      // Flutter 无头组件测试驱动器，用于设置测试视口尺寸、挂载根应用并推进帧时间。
      WidgetTester tester,
    ) async {
      // 指定桌面宽屏尺寸 `1440x900` 让顶部悬浮导航栏完整展开，并在 tearDown 恢复测试视口。
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      final resumeRepo = _MockResumeRepository();
      final visitorRepo = _MockVisitorRepository();
      final twinRepo = _MockTwinRepository();

      when(() => resumeRepo.loadResumeSnapshot()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );

      // 【Widget】ProviderScope（`flutter_riverpod` 根级状态容器）：只覆写三个底层仓储 Provider，
      // 上层 5 个用例、3 个 Notifier 与 `GoRouter` 全走真实代码。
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
      // 【避坑提醒】底层 3D 舞台有 8 秒无限循环呼吸动画，此处必须用固定时长 `pump(100ms)`，绝不能调用 `pumpAndSettle()` 否则超时。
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
    (
      // Flutter 无头组件测试驱动器。
      WidgetTester tester,
    ) async {
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      // 为 `mocktail` 的命名参数 `fallback: any(named: 'fallback')` 注册回退样本对象。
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
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (
          // Mock 调用上下文对象。
          _,
        ) async => VisitorInitialResult(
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
        (
          // Mock 调用上下文对象。
          _,
        ) async => const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 512,
        ),
      );

      // 直接以深链 `/projects/flsp-monorepo` 启动应用，验证 `ShellRoute` 自动展开右侧项目详情覆盖层。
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

      // 点击详情页点赞按钮，验证乐观计数升至 129 且精准调用后端仓储一次。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
      await tester.pump(const Duration(milliseconds: 120));
      expect(find.text('129'), findsOneWidget);
      verify(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).called(1);

      // 点击顶部返回链接，验证 `GoRouter` 切回 `'/'` 且右侧 `AnimatedSwitcher` 完成 280ms 退场销毁详情页。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      expect(find.byKey(FlspTestKeys.projectDetailBackButton), findsNothing);
    },
  );
}
