// =============================================================================
// 【文件定位】da_pkg_common 唯一对外导出入口（da_pkg_common/lib/da_pkg_common.dart）
// -----------------------------------------------------------------------------
// - 所属层级：纯 Dart 共享包对外的“总出口文件”（Dart 社区常称为 Barrel File）。
// - 【作用与原理】
//   Dart 规定 `lib/src/` 目录下的文件默认属于包内部细节，不鼓励外部包直接按深层路径导入。
//   我们在本文件里统一使用 `export` 把需要公开的类重新暴露出去，这样其他包只需要写一行
//   `import 'package:da_pkg_common/da_pkg_common.dart';` 就能拿到全部公开模型、客户端和仓储类，
//   以后就算调整 `lib/src/` 里的内部目录结构，也不会把外部包的 import 路径全部弄坏。
// - 【规则级别】《工程规范》 外部包只应导入本文件，不要直接写 `package:da_pkg_common/src/...`。
// - 【调用链路】
//   * 下游消费方：共享界面包 `fl_pkg_widget`（只用其中的数据模型）、以及
//     `fl_app_client_bloc`、`fl_app_client_cubit`、`fl_app_client_riverpod`（使用模型、客户端和三大仓储）。
// =============================================================================
library;

// 【分区】1. 远程请求层（负责通过 Dio 向后端模块化单体 `sp_app_flsp_{mybatis,jpa}` 统一入口发送 HTTP 请求）
export 'src/client/flsp_api_client.dart';

// 【分区】2. 本地数据源（与远程 client/ 相对，存放后端未启动时用于离线演示的本地静态数据）
export 'src/local/demo_resume_data.dart';

// 【分区】3. 数据模型与统一异常（字段名和类型与后端 Java 接口返回的 JSON 一一对应）
export 'src/model/api_exception.dart';
export 'src/model/api_response.dart';
export 'src/model/resume_models.dart';

// 【分区】4. 数据仓储层（统筹远程 client/ 与本地 local/，向前端业务用例和状态管理层提供稳定数据）
export 'src/repository/resume_repository.dart';
export 'src/repository/twin_repository.dart';
export 'src/repository/visitor_repository.dart';
