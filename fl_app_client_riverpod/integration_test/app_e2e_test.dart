// =============================================================================
// 【文件定位】Riverpod 客户端官方跨端全栈端到端测试（fl_app_client_riverpod/integration_test/app_e2e_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统测试层（ST / E2E），基于 Flutter 官方 `integration_test` 包（兼容 Web、iOS、Android）。
// - 【作用与原理】
//   针对真实运行的后端容器栈（`sp_svc_resume`、`sp_svc_visitor`、`sp_svc_twin`）执行核心全栈用户主链路验收：
//   1. 通过顶栏跨端 `FlspTestKeys` 导航到「01 精选项目」，打开 `flsp-monorepo` 局域详情页、点击点赞并返回；
//   2. 导航到「03 访客留言与邀约」，填写并提交留言，严格断言底部出现真实后端确认语
//      `VisitorRepository.remoteSubmitFeedback`，同时禁止出现离线演示降级文案，杜绝“后端没连上却假绿通过”；
//   3. 点击顶栏「AI 分身」按钮，输入架构问题并发送，严格断言回复气泡包含真实远端工具标识
//      `@Tool resume_http_client.get_bundle`。
// - 【调用链路】
//   * CD Stage 3 与本地 Web Chrome 验收：
//     `chromedriver --port=4444 &`
//     `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart -d web-server --browser-name=chrome --headless --dart-define=RESUME_API_BASE_URL=http://localhost:8081 --dart-define=VISITOR_API_BASE_URL=http://localhost:8082 --dart-define=TWIN_API_BASE_URL=http://localhost:8083`
//   * 未来移动端真机/模拟器验收：
//     `flutter test integration_test/app_e2e_test.dart -d <ios_or_android_device_id>`
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_riverpod/main.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';

/// 持续按固定帧间隔推进渲染，直到目标控件出现或超过设定超时时间。
///
/// 【避坑提醒】由于 3D 舞台背景带有无限循环呼吸动画，这里绝不能使用 `pumpAndSettle()`，
/// 必须使用有限步长循环等待目标控件完成滚动动画与真实网络响应。
Future<void> _pumpUntilFound(
  WidgetTester tester,
  Finder finder, {
  Duration timeout = const Duration(seconds: 15),
  Duration step = const Duration(milliseconds: 100),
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

void main() {
  IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  testWidgets(
    'Riverpod client completes full-stack online journey (projects, real visitor submit, online AI twin)',
    (WidgetTester tester) async {
      await tester.pumpWidget(const ProviderScope(child: FlspApp()));
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.navTwinCta));

      // 1. 导航至「01 精选项目」-> 打开 flsp-monorepo 详情 -> 真实后端点赞 -> 返回列表
      await tester.tap(find.byKey(FlspTestKeys.navChapter('projects')));
      await _pumpUntilFound(
        tester,
        find.byKey(FlspTestKeys.projectRow('flsp-monorepo')),
      );
      await tester.tap(find.byKey(FlspTestKeys.projectRow('flsp-monorepo')));
      await _pumpUntilFound(
        tester,
        find.byKey(FlspTestKeys.projectDetailLikeButton),
      );
      await tester.tap(find.byKey(FlspTestKeys.projectDetailLikeButton));
      await tester.pump(const Duration(milliseconds: 500));

      await tester.tap(find.byKey(FlspTestKeys.projectDetailBackButton));
      await tester.pump(const Duration(milliseconds: 500));

      // 2. 导航至「03 访客留言与邀约」-> 提交真实访客留言 -> 严格断言走通后端（禁止离线降级假绿）
      await tester.tap(find.byKey(FlspTestKeys.navChapter('contact')));
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.visitorNameField));
      final marker = 'E2E-Riverpod-${DateTime.now().millisecondsSinceEpoch}';
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorNameField),
        'Riverpod E2E 验收官',
      );
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorCompanyField),
        'Tokyo Cloud E2E',
      );
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorContentField),
        '来自官方 integration_test 的全栈真实提交验证：$marker',
      );
      await tester.tap(find.byKey(FlspTestKeys.visitorSubmitButton));
      await _pumpUntilFound(
        tester,
        find.text(VisitorRepository.remoteSubmitFeedback),
      );
      expect(find.text(VisitorRepository.demoSubmitFeedback), findsNothing);

      // 3. 点击顶部「AI 分身」-> 真实调用 sp_svc_twin -> 严格断言远端工具标识出现
      await tester.tap(find.byKey(FlspTestKeys.navTwinCta));
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.twinInputField));
      await tester.enterText(
        find.byKey(FlspTestKeys.twinInputField),
        '请介绍一下 flsp 的双云微服务架构',
      );
      await tester.tap(find.byKey(FlspTestKeys.twinSendButton));
      await _pumpUntilFound(
        tester,
        find.text('@Tool resume_http_client.get_bundle'),
      );
    },
  );
}
