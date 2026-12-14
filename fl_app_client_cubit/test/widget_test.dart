// =============================================================================
// 【文件定位】纯 Cubit 对照应用端到端组件冒烟测试（fl_app_client_cubit/test/widget_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Widget 测试层（PUT / test/），在无真实 HTTP 网络的测试渲染环境中挂载完整
//   `FlspApp` 根组件树，检验首屏渲染、深链直达、乐观点赞与路由回退的端到端组件联动。
// - 【作用与原理】
//   将虚拟测试视口固定为 `1440×900` 桌面宽屏，通过 `FlspApp` 的三个可选仓储参数注入 `mocktail`
//   模拟仓储，在组件树内部驱动全部真实代码（5 个业务用例、3 个 Cubit、`GoRouter`、
//   `PortfolioShellPage`、`ProjectDetailRouteOverlay` 以及共享展示组件 `PortfolioShellView` 与
//   `ScopedProjectDetailView`），验证两条核心交互链路：
//   1. 首屏渲染：验证品牌标题 `eneisyou`、开场标题 `About Eneisyou`、导航项 `01 项目` / `AI 分身`
//      以及左下角控制变量标识 `STATE · Cubit` 全部正确出现；
//   2. 深链详情 + 乐观点赞 + 返回首页：以 `initialLocation: '/projects/flsp-monorepo'` 直接挂载详情层，
//      断言初始点赞数 `128`，点击点赞按钮后界面更新为 `129` 且调用仓储一次，再点击返回按钮确认覆盖层销毁。
// - 【调用链路】
//   * 触发方式：`cd fl_app_client_cubit && flutter test test/widget_test.dart`
//     以及 `.github/workflows/put.yaml` 前端 PUT 作业；
//   * 被测根入口：`fl_app_client_cubit/lib/main.dart` 中的 `FlspApp`；
//   * 模拟依赖：`da_pkg_common` 中的 `ResumeRepository`、`VisitorRepository` 与 `TwinRepository`；
//   * 组件查找键：`fl_pkg_widget/lib/src/testing/flsp_test_keys.dart` 中的 `FlspTestKeys`。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供仓储接口、DTO 与 `DemoResumeData`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入本应用根入口组件 `FlspApp`（`fl_app_client_cubit/lib/main.dart`）。
import 'package:fl_app_client_cubit/main.dart';
// 引入共享展示组件包（`fl_pkg_widget/lib/fl_pkg_widget.dart`），提供稳定组件定位键 `FlspTestKeys`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Flutter 组件测试框架，提供 `testWidgets`、`WidgetTester`、`find`、`expect` 等工具。
import 'package:flutter_test/flutter_test.dart';
// 引入 Material 3 组件库，此处用于构造桌面测试视口尺寸常量 `const Size(1440, 900)`。
import 'package:material_ui/material_ui.dart';
// 引入 `mocktail` 模拟库，提供 `Mock`、`when`、`verify`、`any` 与 `registerFallbackValue`。
import 'package:mocktail/mocktail.dart';

// 【分区】仓储模拟替身声明

/// 简历数据仓储模拟替身，用于在 Widget 测试中离线提供首屏简历数据。
class _MockResumeRepository extends Mock implements ResumeRepository {}

/// 访客数据仓储模拟替身，用于在 Widget 测试中离线提供留言墙、点赞统计及点赞接口桩。
class _MockVisitorRepository extends Mock implements VisitorRepository {}

/// AI 数字分身数据仓储模拟替身，满足 `FlspApp` 测试模式下的三仓储注入签名。
class _MockTwinRepository extends Mock implements TwinRepository {}

// 【分区】完整应用组件冒烟测试主入口

/// 注册并运行 `fl_app_client_cubit` 的两条完整 `FlspApp` 组件测试。
void main() {
  // 测试 1：校验首页 `/` 在桌面宽屏视口下的完整首屏渲染与 `STATE · Cubit` 标识徽章。
  testWidgets(
    'FlspApp (Cubit) renders 3D portfolio shell, navbar, intro title, and Cubit badge',
    (
      // Flutter 测试驱动器，负责挂载组件树、推进动画帧、查找组件并执行交互断言。
      WidgetTester tester,
    ) async {
      // 显式指定 1440×900 桌面逻辑视口以展开顶部完整导航栏，并在测试结束后恢复默认测试视口避免污染后续用例。
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      // 实例化三个模拟仓储替身，拦截全部真实 HTTP 请求。
      final resumeRepo = _MockResumeRepository();
      final visitorRepo = _MockVisitorRepository();
      final twinRepo = _MockTwinRepository();

      // 打桩：模拟首屏简历在线加载成功，返回内置演示数据集。
      when(() => resumeRepo.loadResumeSnapshot()).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      // 打桩：模拟首屏访客留言与项目点赞统计在线加载成功。
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );

      // 【Widget】FlspApp（定义于 `fl_app_client_cubit/lib/main.dart`）：
      //   传入三个模拟仓储并在内部自动组装 5 个真实领域用例、3 个 Cubit 与 `GoRouter`。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
        ),
      );
      // 【避坑提醒】左侧 3D 舞台背景包含永不停止的循环呼吸动画，必须用固定时长 `pump` 推进动画帧；
      // 如果调用 `pumpAndSettle()` 会一直等待所有动画结束而导致测试超时失败。
      await tester.pump(const Duration(milliseconds: 100));

      // 断言品牌名、Hero 开场标题、顶部导航项以及代表本应用状态引擎的 `STATE · Cubit` 徽章均唯一可见。
      expect(find.text('eneisyou'), findsOneWidget);
      expect(find.text('About Eneisyou'), findsOneWidget);
      expect(find.text('01 项目'), findsOneWidget);
      expect(find.text('AI 分身'), findsOneWidget);
      expect(find.text('STATE · Cubit'), findsOneWidget);
    },
  );

  // 测试 2：校验深链 `/projects/flsp-monorepo` 直达详情覆盖层、两阶段乐观点赞与点击返回关闭覆盖层。
  testWidgets(
    'FlspApp (Cubit) supports deep-link detail route, optimistic like, and back navigation',
    (
      // Flutter 测试驱动器，负责挂载深链、点击点赞与返回按钮并断言状态与路由变化。
      WidgetTester tester,
    ) async {
      // 设置桌面宽屏视口并注册测试收尾恢复回调。
      tester.view.physicalSize = const Size(1440, 900);
      tester.view.devicePixelRatio = 1.0;
      addTearDown(tester.view.resetPhysicalSize);
      addTearDown(tester.view.resetDevicePixelRatio);

      // 为下方 `visitorRepo.likeProject(..., fallback: any(named: 'fallback'))` 注册参数回退值。
      registerFallbackValue(
        const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 512,
        ),
      );

      // 实例化三个模拟仓储替身。
      final resumeRepo = _MockResumeRepository();
      final visitorRepo = _MockVisitorRepository();
      final twinRepo = _MockTwinRepository();

      // 打桩：首屏简历数据加载成功。
      when(() => resumeRepo.loadResumeSnapshot()).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => const ResumeLoadResult(
          bundle: DemoResumeData.bundle,
          analytics: DemoResumeData.analytics,
          isDemoMode: false,
        ),
      );
      // 打桩：首屏访客数据加载成功（其中 `flsp-monorepo` 初始点赞数为 128）。
      when(() => visitorRepo.loadInitialData()).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => VisitorInitialResult(
          messages: DemoResumeData.visitorMessages,
          projectStats: DemoResumeData.initialProjectStats,
          isDemoMode: false,
        ),
      );
      // 打桩：点赞请求返回服务端对齐后的新点赞数 129。
      when(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).thenAnswer(
        (
          // `mocktail` 调用上下文，此处忽略。
          _,
        ) async => const ProjectLikeStatsDto(
          projectSlug: 'flsp-monorepo',
          likeCount: 129,
          viewCount: 512,
        ),
      );

      // 直接以项目详情路径 `/projects/flsp-monorepo` 启动应用，检验 `ShellRoute` 深链解析能力。
      await tester.pumpWidget(
        FlspApp(
          resumeRepository: resumeRepo,
          visitorRepository: visitorRepo,
          twinRepository: twinRepo,
          initialLocation: '/projects/flsp-monorepo',
        ),
      );
      // 推进 500ms 等待首屏异步加载与右侧 `AnimatedSwitcher` 详情入场淡入完成。
      await tester.pump(const Duration(milliseconds: 500));

      // 断言详情页点赞按钮已挂载，且展示 `DemoResumeData.initialProjectStats` 中的初始点赞数 `128`。
      expect(find.byKey(FlspTestKeys.projectDetailLikeButton), findsOneWidget);
      expect(find.text('128'), findsOneWidget);

      // 点击详情页点赞按钮并推进帧，验证界面点赞数更新为 `129` 且仓储点赞方法恰好被调用 1 次。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
      await tester.pump(const Duration(milliseconds: 120));
      expect(find.text('129'), findsOneWidget);
      verify(
        () => visitorRepo.likeProject(
          'flsp-monorepo',
          fallback: any(named: 'fallback'),
        ),
      ).called(1);

      // 点击详情页返回按钮触发 `context.go('/')` 回到首页四专栏。
      await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
      // 先推进 1 帧让 `GoRouter` 切换路由并启动右侧 `AnimatedSwitcher` 退场动画，再推进 400ms 等待旧子组件卸载完毕。
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      // 断言项目详情覆盖层的返回按钮已经从组件树彻底消失。
      expect(find.byKey(FlspTestKeys.projectDetailBackButton), findsNothing);
    },
  );
}
