// =============================================================================
// 【文件定位】Flutter 官方集成测试 Web 驱动入口（fl_app_client_riverpod/test_driver/integration_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试驱动层（test_driver/）。
// - 【作用与原理】
//   当使用 `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart -d chrome`
//   在真实 Chrome / Chromedriver 上运行跨端端到端测试时，本文件充当宿主机与浏览器之间的官方桥接器，
//   收集浏览器内 `integration_test/app_e2e_test.dart` 的断言结果并返回正确的进程退出码。
// - 【对比学习】
//   在未来扩展到 iOS / Android 真机或模拟器时，直接运行 `flutter test integration_test/app_e2e_test.dart` 即可，
//   无需改动 `integration_test/` 下的任何测试代码。
// =============================================================================

import 'package:integration_test/integration_test_driver.dart';

/// 启动 Flutter 官方集成测试驱动，把浏览器中的测试结果回传给 CLI 与 CI/CD 流水线。
Future<void> main() => integrationDriver();
