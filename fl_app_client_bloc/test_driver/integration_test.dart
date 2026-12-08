// =============================================================================
// 【文件定位】Flutter 官方集成测试 Web 驱动入口（fl_app_client_bloc/test_driver/integration_test.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端系统集成测试驱动层（test_driver/）。
// - 【作用与原理】与 Riverpod / Cubit 版保持完全一致，桥接 `flutter drive` 与真实 Chrome 浏览器执行跨端 E2E 用例。
// =============================================================================

import 'package:integration_test/integration_test_driver.dart';

/// 启动 Flutter 官方集成测试驱动。
Future<void> main() => integrationDriver();
