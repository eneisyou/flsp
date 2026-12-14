// =============================================================================
// 【文件定位】Flutter 官方集成测试 Web 驱动入口（fl_app_client_bloc/test_driver/integration_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试驱动层（`test_driver/`）。
// - 【作用与原理】
//   当通过 `flutter drive --driver=test_driver/integration_test.dart --target=integration_test/app_e2e_test.dart`
//   在真实 Chrome / Chromedriver 上运行 Bloc 客户端端到端测试时，本文件作为宿主机与浏览器进程之间的官方驱动桥接器，
//   收集浏览器内 `fl_app_client_bloc/integration_test/app_e2e_test.dart` 的断言结果并返回进程退出码。
// - 【调用链路】
//   由 `.github/workflows/sit.yaml` 的 MyBatis 路线 E2E 任务或本地 `flutter drive` 命令直接指定为 `--driver` 入口。
// =============================================================================

// 引入 Flutter 官方集成测试驱动适配器，提供 `integrationDriver()` 启动函数。
import 'package:integration_test/integration_test_driver.dart';

/// 启动 Flutter 官方 Web 集成测试驱动进程，收集浏览器内断言结果并向 CI/CD 流水线返回退出码。
Future<void> main() => integrationDriver();
