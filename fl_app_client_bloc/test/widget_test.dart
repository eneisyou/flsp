// =============================================================================
// 【文件定位】纯 Bloc 对照应用界面冒烟与路由交互测试（fl_app_client_bloc/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端测试层 -> 组件冒烟测试（`test/`）。
// - 【作用与原理】
//   在 `1440x900` 桌面逻辑视口下完整挂载 `FlspApp`（包含 `MultiBlocProvider`、5 个真实用例、3 个 Bloc、
//   `GoRouter`、`PortfolioShellPage` 以及共享 `PortfolioShellView`）验证两条链路：
//   1. 首页 `/` 正常渲染顶部导航栏、开场标题与左下角 `STATE · Bloc` 架构徽章；
//   2. 以深链 `/projects/flsp-monorepo` 启动时右侧直接展开 `ScopedProjectDetailView`，点击点赞触发真实仓储对齐，
//      再点击返回按钮由 `GoRouter` 切回 `/` 并退场销毁详情覆盖层。
// - 【依赖来源与调用链路】
//   * 通过 `FlspApp` 构造参数直接传入三个 Mock 仓储，绕开全局 `get_it` 单例容器与真实网络；
//   * 被测根入口：`fl_app_client_bloc/lib/main.dart` 的 `FlspApp`，由本地 `flutter test` 与 `.github/workflows/put.yaml` 执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取仓储接口、DTO 模型与本地演示常量 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入被测应用根组件 `FlspApp`。
import 'package:fl_app_client_bloc/main.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，以稳定 `ValueKey<String>` 查找详情点赞与返回按钮。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Flutter 无头组件测试框架。
import 'package:flutter_test/flutter_test.dart';
// 引入 Material 3 组件库以使用 `Size`。
import 'package:material_ui/material_ui.dart';
// 引入 Mock 工具 `mocktail`。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身定义

/// 简历数据仓储模拟替身。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客互动数据仓储模拟替身。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】桌面首屏与深链详情组件冒烟测试

/// Widget 冒烟测试入口。
void main() {
  testWidgets(
    'FlspApp (Bloc) renders 3D portfolio shell, navbar, intro title, and Bloc badge',
    (
      // Flutter 无头组件测试驱动器，用于设置视口、挂载组件并推进帧时间。
      WidgetTester tester,
    ) async {
      // 指定桌面端宽屏逻辑尺寸 `1440x900` 让顶部悬浮胶囊导航栏完整展开，并在 tearDown 恢复默认视口。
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

      // 【Widget】FlspApp（纯 Bloc 对照应用根组件）：通过构造参数传入三个模拟仓储，跳过 `getIt` 单例容器完成离线首屏挂载。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 【避坑提醒】底层 3D 舞台背景呼吸动画无限循环，此处必须用固定时长 `pump(100ms)`，绝不能调用 `pumpAndSettle()` 否则超时。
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
    (
      // Flutter 无头组件测试驱动器。
      WidgetTester tester,
    ) async {
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      // 为 `mocktail` 命名参数 `fallback: any(named: 'fallback')` 注册自定义 DTO 回退值。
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

      // 直接以深链 `/projects/flsp-monorepo` 启动应用，验证 `ShellRoute` 立即展开右侧项目详情覆盖层。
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

      // 点击详情页点赞按钮，验证乐观计数升至 129 并准确调用一次仓储接口。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
      await tester.pump(const Duration(milliseconds: 120));
      expect(find.text('129'), findsOneWidget);
      verify(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).called(1);

      // 点击返回按钮，先 `pump()` 触发 `GoRouter` 切回 `'/'` 与右侧 `AnimatedSwitcher` 退场，再推进 400ms 确认详情销毁。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      expect(find.byKey(FlspTestKeys.projectDetailBackButton), findsNothing);
    },
  );
}
