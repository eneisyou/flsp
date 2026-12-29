// =============================================================================
// 【文件定位】Bloc 客户端官方跨端全栈端到端测试（fl_app_client_bloc/integration_test/app_e2e_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试层（SIT / E2E），与 `fl_app_client_riverpod`、`fl_app_client_cubit` 保持同一套跨端验收断言。
// - 【作用与原理】
//   在测试启动前调用 `configureDependencies` 读取 `--dart-define=API_BASE_URL` 装配真实 `get_it` 容器，
//   面向真实运行的模块化单体容器（在 `.github/workflows/sit.yaml` 中配对 `sp-app-flsp-mybatis`）验收三条全栈在线链路：
//   1. 通过顶栏 `FlspTestKeys` 跳转「01 精选项目」-> 进入 `flsp-monorepo` 局域详情 -> 真实后端点赞 -> 返回列表；
//   2. 跳转「03 访客留言与邀约」-> 提交留言 -> 严格断言出现真实后端确认语 `VisitorRepository.remoteSubmitFeedback`
//      且禁止出现离线演示降级文案 `VisitorRepository.demoSubmitFeedback`；
//   3. 点击顶栏「AI 分身」-> 发送架构提问 -> 严格断言回复气泡出现后端进程内直调工具标签 `@Tool resume_module_api.get_bundle`
//      （由 `sp_svc_twin_vt` / `sp_svc_twin_r4j` 返回）。
// - 【调用链路】
//   由 `.github/workflows/sit.yaml` 配合 `fl_app_client_bloc/test_driver/integration_test.dart` 在 Chrome 无头浏览器执行。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `FlspApiClient` 判重类型与访客提交确认/降级文案常量。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入本应用 `get_it` 容器与初始化入口 `configureDependencies`。
import 'package:fl_app_client_bloc/di/injection.dart';
// 引入 Bloc 客户端根组件 `FlspApp`。
import 'package:fl_app_client_bloc/main.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Flutter 测试断言与 `WidgetTester`。
import 'package:flutter_test/flutter_test.dart';
// 引入依赖注入环境名常量 `Environment.dev`。
import 'package:injectable/injectable.dart';
// 引入官方跨端集成测试绑定 `IntegrationTestWidgetsFlutterBinding`。
import 'package:integration_test/integration_test.dart';

/// 持续按固定帧间隔推进渲染，直到目标控件出现或超出设定的超时时间。
///
/// 【避坑提醒】由于 3D 舞台背景带有无限循环呼吸动画，绝不能使用 `pumpAndSettle()`，
/// 且 `NarrativeScrollController.stepFrame` 会把单帧间隔封顶在 `0.05s`（50ms），
/// 因此此处统一采用 `50ms` 步长推进，确保每一帧都能完整推进 3D 飞行与真实 HTTP 响应等待。
Future<void> _pumpUntilFound(
  // Flutter 集成测试驱动器，用于按步长推进渲染帧。
  WidgetTester tester,
  // 目标控件查找器（通常由 `find.byKey(FlspTestKeys.xxx)` 或 `find.text(...)` 构造）。
  Finder finder, {
  // 最长等待超时时间（默认 20 秒）。
  Duration timeout = const Duration(seconds: 20),
  // 每次推进的帧间隔步长（默认 50 毫秒，与 `NarrativeScrollController.stepFrame` 单帧上限一致）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final deadline = DateTime.now().add(timeout);
  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (finder.evaluate().isNotEmpty) {
      return;
    }
  }
  expect(finder, findsOneWidget);
}

/// 持续按 `50ms` 帧步长推进渲染，直到目标控件进入可视视口、可命中点击且中心坐标连续 3 帧保持静止。
///
/// 【作用与原理】`PortfolioShellView` 桌面端通过 `OverflowBox + Transform.translate` 同时挂载四个专栏，
/// 仅检查 `finder.evaluate().isNotEmpty` 会在 3D 滚轮飞行尚未到达目标专栏时提前命中位于视口外（如 `x > 1440`）的控件。
/// 本辅助函数使用 `finder.hitTestable()` 并结合中心坐标稳定性校验，确保点击或输入一定发生在面板完全到位之后。
Future<void> _pumpUntilSettledHitTestable(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标可交互控件的查找器。
  Finder finder, {
  // 最长等待超时时间（默认 20 秒，覆盖最长 2.2s 跨轴飞行及真实网络往返）。
  Duration timeout = const Duration(seconds: 20),
  // 单次帧推进步长（默认 50 毫秒，匹配 `NarrativeScrollController.stepFrame` 上限）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final hitFinder = finder.hitTestable();
  final deadline = DateTime.now().add(timeout);
  Offset? previousCenter;
  var stableFrames = 0;

  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (hitFinder.evaluate().isEmpty) {
      previousCenter = null;
      stableFrames = 0;
      continue;
    }
    final center = tester.getCenter(hitFinder.first);
    if (previousCenter != null && (center - previousCenter).distance < 0.5) {
      stableFrames++;
      if (stableFrames >= 3) {
        return;
      }
    } else {
      stableFrames = 0;
    }
    previousCenter = center;
  }
  expect(hitFinder, findsOneWidget);
}

/// 持续按 `50ms` 步长推进渲染，直到目标控件（例如退场中的项目详情覆盖层）完全从组件树卸载。
Future<void> _pumpUntilGone(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 待等待退场销毁的控件查找器。
  Finder finder, {
  // 最长等待超时时间（默认 10 秒）。
  Duration timeout = const Duration(seconds: 10),
  // 单次帧推进步长（默认 50 毫秒）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final deadline = DateTime.now().add(timeout);
  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (finder.evaluate().isEmpty) {
      return;
    }
  }
  expect(finder, findsNothing);
}

/// 等待目标组件进入视口可点击且动画位置完全静止后再执行点击。
Future<void> _tapWhenReady(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标可点击控件的查找器。
  Finder finder,
) async {
  await _pumpUntilSettledHitTestable(tester, finder);
  await tester.tap(finder.hitTestable().first);
  await tester.pump(const Duration(milliseconds: 50));
}

/// 等待目标输入框进入视口可命中且动画位置完全静止后再执行聚焦并键入文本。
Future<void> _enterTextWhenReady(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标输入框控件的查找器。
  Finder finder,
  // 要键入输入框的文本内容。
  String text,
) async {
  await _pumpUntilSettledHitTestable(tester, finder);
  await tester.enterText(finder.hitTestable().first, text);
  await tester.pump(const Duration(milliseconds: 50));
}

/// Bloc 客户端端到端测试主入口。
void main() {
  // 初始化官方集成测试绑定，将真浏览器断言结果回传给 `test_driver/integration_test.dart`。
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets(
    'Bloc client completes full-stack online journey (projects, real visitor submit, online AI twin)',
    (
      // Flutter 集成测试驱动器。
      WidgetTester tester,
    ) async {
      // 端到端测试绕过了 `lib/main.dart` 的 `main()`，因此需在此手动初始化真实 `get_it` 容器。
      const envName = String.fromEnvironment(
        'FLSP_ENV',
        defaultValue: Environment.dev,
      );
      if (!getIt.isRegistered<FlspApiClient>()) {
        configureDependencies(env: envName);
      }

      // 挂载连接真实 `getIt` 依赖树的生产根组件，等待顶栏「AI 分身」主按钮可点击确认首屏就绪。
      await tester.pumpWidget(const FlspApp());
      await _pumpUntilSettledHitTestable(
        tester,
        find.byKey(FlspTestKeys.navTwinCta),
      );

      // 1. 导航至「01 精选项目」-> 进入 `flsp-monorepo` 详情 -> 真实后端点赞 -> 返回四专栏列表。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.navChapter('projects')),
      );
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectRow('flsp-monorepo')),
      );
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectDetailLikeButton),
      );
      for (var i = 0; i < 6; i++) {
        await tester.pump(const Duration(milliseconds: 50));
      }

      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.projectDetailBackButton),
      );
      await _pumpUntilGone(
        tester,
        find.byKey(FlspTestKeys.projectDetailBackButton),
      );

      // 2. 导航至「03 访客留言与邀约」-> 等待专栏滑入到位后提交留言 -> 严格断言真实后端落库回执（禁止离线演示假绿）。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.navChapter('contact')),
      );
      final marker = 'E2E-Bloc-${DateTime.now().millisecondsSinceEpoch}';
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorNameField),
        'Bloc E2E 验收官',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorCompanyField),
        'Tokyo Cloud E2E',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorContentField),
        '来自 Bloc 官方 integration_test 的全栈真实提交验证：$marker',
      );
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.visitorSubmitButton));
      await _pumpUntilFound(
        tester,
        find.text(VisitorRepository.remoteSubmitFeedback),
      );
      expect(find.text(VisitorRepository.demoSubmitFeedback), findsNothing);

      // 3. 点击顶栏「AI 分身」-> 等待专栏滑入到位后真实调用后端数字分身模块 -> 严格断言进程内工具标识出现。
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.navTwinCta));
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.twinInputField),
        '请介绍一下 flsp 的双云模块化单体架构',
      );
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.twinSendButton));
      await _pumpUntilFound(
        tester,
        find.text('@Tool resume_module_api.get_bundle'),
      );
    },
  );
}
