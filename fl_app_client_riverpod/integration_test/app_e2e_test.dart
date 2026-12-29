// =============================================================================
// 【文件定位】Riverpod 客户端官方跨端全栈端到端测试（fl_app_client_riverpod/integration_test/app_e2e_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试层（SIT / E2E），基于 Flutter 官方 `integration_test` 框架（兼容 Web、iOS、Android）。
// - 【作用与原理】
//   面向真实运行的模块化单体容器（GCP 路线 `sp-app-flsp-mybatis` 或阿里云路线 `sp-app-flsp-jpa`，
//   均监听 `http://localhost:8080`）验收全栈前后端真实联通主链路：
//   1. 通过顶栏跨端 `FlspTestKeys` 导航到「01 精选项目」，点击进入 `flsp-monorepo` 局域详情、触发真实后端点赞并返回；
//   2. 导航到「03 访客留言与邀约」，填写并提交真实留言，严格断言底部出现远端确认语
//      `VisitorRepository.remoteSubmitFeedback` 且绝不出现离线演示降级文案，杜绝「断网走演示却假绿通过」；
//   3. 点击顶栏「AI 分身」按钮，发送架构提问，严格断言 AI 回复气泡出现后端进程内直调工具标识
//      `@Tool resume_module_api.get_bundle`（由 `sp_svc_twin_vt` 或 `sp_svc_twin_r4j` 返回）。
// - 【调用链路】
//   * CI/CD 真容器验收：由 `.github/workflows/sit.yaml` 在双并行 Runner 上配合 `test_driver/integration_test.dart` 自动执行；
//   * 本地 Web Chrome 验收：
//     `chromedriver --port=4444 &`
//     `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart -d web-server --browser-name=chrome --headless --dart-define=API_BASE_URL=http://localhost:8080`
//   * 移动端真机/模拟器验收：
//     `flutter test integration_test/app_e2e_test.dart -d <ios_or_android_device_id>`
// =============================================================================

// 引入纯 Dart 共享数据层，读取 `VisitorRepository.remoteSubmitFeedback` 与 `demoSubmitFeedback` 用于严格线上校验。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Riverpod 客户端根组件 `FlspApp`。
import 'package:fl_app_client_riverpod/main.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，以稳定 `ValueKey<String>` 驱动真实浏览器点击与输入。
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
// 引入 Riverpod 根容器 `ProviderScope` 启动完整真实应用（不做任何 Mock 覆写）。
import 'package:flutter_riverpod/flutter_riverpod.dart';
// 引入 Flutter 测试断言与 `WidgetTester`。
import 'package:flutter_test/flutter_test.dart';
// 引入官方跨端集成测试绑定 `IntegrationTestWidgetsFlutterBinding`。
import 'package:integration_test/integration_test.dart';

/// 持续按固定帧步长推进渲染，直到目标控件出现在组件树中或超过设定的最长等待超时。
///
/// 【避坑提醒】由于 3D 舞台背景存在无限循环呼吸动画，这里绝不能调用 `pumpAndSettle()`，
/// 且 `NarrativeScrollController.stepFrame` 会把单帧间隔封顶在 `0.05s`（50ms），
/// 因此此处统一采用 `50ms` 步长推进，确保每一帧都能完整推进 3D 飞行与真实后端 HTTP 等待。
Future<void> _pumpUntilFound(
  // Flutter 集成测试驱动器，用于按步长推进渲染帧。
  WidgetTester tester,
  // 目标控件查找器（通常由 `find.byKey(FlspTestKeys.xxx)` 或 `find.text(...)` 构造）。
  Finder finder, {
  // 最长等待超时时间（默认 20 秒，覆盖真实后端查库、AI 工具调用与 3D 飞行过渡时长）。
  Duration timeout = const Duration(seconds: 20),
  // 每次推进的渲染帧间隔步长（默认 50 毫秒，与 `NarrativeScrollController.stepFrame` 单帧上限一致）。
  Duration step = const Duration(milliseconds: 50),
}) async {
  final deadline = DateTime.now().add(timeout);
  while (DateTime.now().isBefore(deadline)) {
    await tester.pump(step);
    if (finder.evaluate().isNotEmpty) {
      return;
    }
  }
  // 超时仍未找到时主动触发标准断言，输出清晰的失败位置与未匹配控件信息。
  expect(finder, findsOneWidget);
}

/// 持续按 `50ms` 帧步长推进渲染，直到目标控件进入可视视口、可命中点击且中心坐标连续 3 帧保持静止。
///
/// 【作用与原理】`PortfolioShellView` 桌面端通过 `OverflowBox + Transform.translate` 同时挂载四个专栏，
/// 仅检查 `finder.evaluate().isNotEmpty` 会在 3D 滚轮飞行尚未到达目标专栏时提前命中位于视口外的控件。
/// 本辅助函数结合 `finder.hitTestable()` 与中心坐标稳定性校验，确保点击与输入一定发生在面板完全到位之后。
Future<void> _pumpUntilSettledHitTestable(
  // Flutter 集成测试驱动器。
  WidgetTester tester,
  // 目标可交互控件的查找器。
  Finder finder, {
  // 最长等待超时时间（默认 20 秒）。
  Duration timeout = const Duration(seconds: 20),
  // 单次帧推进步长（默认 50 毫秒）。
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

/// 等待目标组件进入可视区域、可命中点击且转场动画位置稳定后再执行点击。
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

/// 等待目标输入框进入可视区域、可命中聚焦且转场动画位置稳定后再键入文本。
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

/// Riverpod 客户端端到端测试主入口。
void main() {
  // 初始化官方集成测试框架绑定，负责把真浏览器中的断言结果回传给 `test_driver/integration_test.dart`。
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets(
    'Riverpod client completes full-stack online journey (projects, real visitor submit, online AI twin)',
    (
      // Flutter 集成测试驱动器。
      WidgetTester tester,
    ) async {
      // 直接挂载无 Mock 覆写的真实生产根组件树，等待顶栏「AI 分身」按钮可点击确认首屏就绪。
      await tester.pumpWidget(const ProviderScope(child: FlspApp()));
      await _pumpUntilSettledHitTestable(
        tester,
        find.byKey(FlspTestKeys.navTwinCta),
      );

      // 1. 导航至「01 精选项目」-> 打开 `flsp-monorepo` 局域详情 -> 真实后端点赞 -> 返回四专栏列表。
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

      // 2. 导航至「03 访客留言与邀约」-> 等待专栏滑入到位后提交真实访客留言 -> 严格断言走通真实后端（严禁离线演示降级假绿）。
      await _tapWhenReady(
        tester,
        find.byKey(FlspTestKeys.navChapter('contact')),
      );
      final marker = 'E2E-Riverpod-${DateTime.now().millisecondsSinceEpoch}';
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorNameField),
        'Riverpod E2E 验收官',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorCompanyField),
        'Tokyo Cloud E2E',
      );
      await _enterTextWhenReady(
        tester,
        find.byKey(FlspTestKeys.visitorContentField),
        '来自官方 integration_test 的全栈真实提交验证：$marker',
      );
      await _tapWhenReady(tester, find.byKey(FlspTestKeys.visitorSubmitButton));
      await _pumpUntilFound(
        tester,
        find.text(VisitorRepository.remoteSubmitFeedback),
      );
      expect(find.text(VisitorRepository.demoSubmitFeedback), findsNothing);

      // 3. 点击顶部「AI 分身」-> 等待专栏滑入到位后真实调用后端 `sp_svc_twin_vt` / `sp_svc_twin_r4j` -> 严格断言远端工具调用标识出现。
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
