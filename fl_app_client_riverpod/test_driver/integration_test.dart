// =============================================================================
// 【文件定位】Flutter 官方集成测试 Web 驱动入口（fl_app_client_riverpod/test_driver/integration_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试驱动层（`test_driver/`）。
// - 【作用与原理】
//   当通过 `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart`
//   在真实 Chrome / Chromedriver 上执行跨端端到端测试时，本文件作为宿主机进程与浏览器进程之间的官方驱动桥接入口，
//   负责把浏览器里 `fl_app_client_riverpod/integration_test/app_e2e_test.dart` 跑出的测试结果回传给终端并返回退出码。
// - 【调用链路】
//   由 `.github/workflows/sit.yaml` 的双并行 E2E 任务或本地 `flutter drive` 命令直接指定为 `--driver` 入口。
// - 【对比学习】
//   后续扩展到 iOS / Android 真机或模拟器时，直接运行 `flutter test integration_test/app_e2e_test.dart` 即可，
//   无需经过本 Web 驱动文件，也无需修改 `integration_test/` 下的测试源码。
// =============================================================================

// 引入 Flutter 官方集成测试驱动适配器，提供 `integrationDriver()` 启动函数。
import 'package:integration_test/integration_test_driver.dart';

/// 启动 Flutter 官方 Web 集成测试驱动进程，收集浏览器内断言结果并向 CI/CD 流水线返回对应退出码。
Future<void> main() => integrationDriver();
