// =============================================================================
// 【文件定位】da_pkg_common 唯一对外导出入口（da_pkg_common/lib/da_pkg_common.dart）
// -----------------------------------------------------------------------------
// - 所属层级：纯 Dart 共享包对外公开 API 聚合入口（Dart 社区习惯称为 Barrel File）。
// - 【作用与原理】
//   Dart 语言规范约定 `lib/src/` 下全部源码属于包内部实现细节，外部包不应直接按深层路径导入。
//   本文件通过 `export` 集中转发需要公开的客户端、离线数据、模型、异常与三大仓储类，
//   让消费方只需写一行 `import 'package:da_pkg_common/da_pkg_common.dart';` 就能拿到全部公开符号，
//   后续即使重组 `lib/src/` 内部目录结构，也不会破坏下游 4 个前端包的导入路径。
// - 【规则级别】《工程规范》外部包一律只导入本文件，禁止直接写 `package:da_pkg_common/src/...`。
// - 【多对多关联文件】
//   * 下游消费方：
//     - fl_pkg_widget/lib/src/{components,views}/*.dart（仅使用模型 DTO 与 TwinChatEntry）
//     - fl_app_client_bloc/lib/**（经 DataDependencyModule 装配客户端与仓储）
//     - fl_app_client_cubit/lib/**（经 DataDependencyModule 装配客户端与仓储）
//     - fl_app_client_riverpod/lib/**（经 data_providers.dart 暴露客户端与仓储 Provider）
//     - da_pkg_common/test/da_pkg_common_test.dart（通过本总出口验证导出清单完整）
// =============================================================================

// Dart 3 推荐的无名库声明指令，用于明确当前文件作为整个包的顶层库定义并允许附带库级文档注释
library;

// 【分区】一、远程 HTTP 请求客户端（封装 Dio 5 对后端双单体 `/api/v1/{resume,visitor,twin}/**` 的调用与解包）
export 'src/client/flsp_api_client.dart';

// 【分区】二、本地离线演示数据源（后端未启动或断网时的只读编译期演示数据集，字段对齐后端 002-seed-dev-*.yaml）
export 'src/local/demo_resume_data.dart';

// 【分区】三、数据模型与统一异常（ApiException、泛型 ApiResponse<T> 与 11 个 Freezed 业务 DTO）
export 'src/model/api_exception.dart';
export 'src/model/api_response.dart';
export 'src/model/resume_models.dart';

// 【分区】四、三大业务域数据仓储（统筹 client/ 远程请求与 local/ 离线回退，屏蔽网络故障）
export 'src/repository/resume_repository.dart';
export 'src/repository/twin_repository.dart';
export 'src/repository/visitor_repository.dart';
