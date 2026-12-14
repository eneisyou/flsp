// =============================================================================
// 【文件定位】Flutter 官方集成测试 Web 驱动入口（fl_app_client_cubit/test_driver/integration_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试驱动层（SIT / test_driver/），作为宿主侧命令行进程与 Chrome
//   浏览器内执行的 `integration_test` 用例之间的官方桥接入口。
// - 【作用与原理】
//   调用 Flutter SDK 提供的 `integrationDriver()` 后，驱动进程会通过 WebDriver / ChromeDriver
//   自动拉起 Chrome、等待 `fl_app_client_cubit/integration_test/app_e2e_test.dart` 中的所有
//   `testWidgets` 断言执行完毕、收集通过/失败报告并返回相应的进程退出码给 CI 流水线。
// - 【调用链路】
//   * 上游调用方：`.github/workflows/sit.yaml` 中的 Runner 2 通过命令
//     `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart -d chrome`
//     启动本文件；
//   * 下游执行目标：`fl_app_client_cubit/integration_test/app_e2e_test.dart`；
//   * 对照说明：与 `fl_app_client_riverpod/test_driver/integration_test.dart` 及
//     `fl_app_client_bloc/test_driver/integration_test.dart` 保持完全一致的标准官方入口写法。
// =============================================================================

// 引入 Flutter 官方集成测试宿主驱动库，提供与浏览器测试绑定通信的 `integrationDriver()` 函数。
import 'package:integration_test/integration_test_driver.dart';

/// 启动 Flutter 官方 Web 集成测试驱动进程，等待浏览器端 E2E 用例全部执行完毕并回传退出码。
Future<void> main() => integrationDriver();
