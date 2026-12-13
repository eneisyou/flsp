// =============================================================================
// 【文件定位】Cubit 客户端官方跨端全栈端到端测试（fl_app_client_cubit/integration_test/app_e2e_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统测试层（ST / E2E），与 `fl_app_client_riverpod`、`fl_app_client_bloc` 共享同一套跨端验收断言。
// - 【作用与原理】
//   通过 `configureDependencies` 读取 `--dart-define=API_BASE_URL` 装配真实 `get_it` 容器，
//   验证纯 Cubit 方法驱动路线在真实模块化单体后端下的项目详情点赞、远端访客留言持久化（拒绝离线假绿）与在线 AI 分身问答。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_app_client_cubit/di/injection.dart';
import 'package:fl_app_client_cubit/main.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:injectable/injectable.dart';
import 'package:integration_test/integration_test.dart';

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
    'Cubit client completes full-stack online journey (projects, real visitor submit, online AI twin)',
    (WidgetTester tester) async {
      const envName = String.fromEnvironment(
        'FLSP_ENV',
        defaultValue: Environment.dev,
      );
      if (!getIt.isRegistered<FlspApiClient>()) {
        configureDependencies(env: envName);
      }

      await tester.pumpWidget(const FlspApp());
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.navTwinCta));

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

      await tester.tap(find.byKey(FlspTestKeys.navChapter('contact')));
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.visitorNameField));
      final marker = 'E2E-Cubit-${DateTime.now().millisecondsSinceEpoch}';
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorNameField),
        'Cubit E2E 验收官',
      );
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorCompanyField),
        'Tokyo Cloud E2E',
      );
      await tester.enterText(
        find.byKey(FlspTestKeys.visitorContentField),
        '来自 Cubit 官方 integration_test 的全栈真实提交验证：$marker',
      );
      await tester.tap(find.byKey(FlspTestKeys.visitorSubmitButton));
      await _pumpUntilFound(
        tester,
        find.text(VisitorRepository.remoteSubmitFeedback),
      );
      expect(find.text(VisitorRepository.demoSubmitFeedback), findsNothing);

      await tester.tap(find.byKey(FlspTestKeys.navTwinCta));
      await _pumpUntilFound(tester, find.byKey(FlspTestKeys.twinInputField));
      await tester.enterText(
        find.byKey(FlspTestKeys.twinInputField),
        '请介绍一下 flsp 的双云模块化单体架构',
      );
      await tester.tap(find.byKey(FlspTestKeys.twinSendButton));
      await _pumpUntilFound(
        tester,
        find.text('@Tool resume_module_api.get_bundle'),
      );
    },
  );
}
