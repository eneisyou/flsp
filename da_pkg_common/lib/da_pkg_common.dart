/// 【L1 文件定位】`da_pkg_common` 对外公共桶文件（Barrel File）
///
/// - 职责：作为纯 Dart 共享包的唯一公开导出入口，集中暴露 API 客户端、不可变 DTO 契约、
///   统一响应信封、业务异常模型、离线演示兜底数据与官方推荐的 Data 仓储层（Repository），
///   同时彻底封装 `lib/src/` 内部目录结构，避免下游包越级穿透引用私有实现细节。
/// - 上下游联动：
///   * 上游契约源：1:1 镜像后端 Java 公共库 `ja_lib_common`（`ApiResponse`、`ErrorCode`、
///     `BusinessException`、`ResumeContracts`）；
///   * 下游消费方：`fl_pkg_widget`（消费 `ExperienceDto`、`TwinChatEntry` 等纯数据模型）与
///     多套前端状态管理应用（Bloc / Cubit / Riverpod 共同消费三大 Repository 与全量 DTO）。
/// - 架构红线：[Dart 官方包规范 / 强制] 外部包只能 `import 'package:da_pkg_common/da_pkg_common.dart';`，
///   严禁直接穿透 import `package:da_pkg_common/src/...`；且本包必须保持零 `package:flutter` 依赖，
///   确保单元测试可在纯 Dart VM 下毫秒级执行（与后端 `ja_lib_common` 零 Spring 依赖完全对称）。
library;

// 【导出分组 1 · 网络通信层】统一 REST 客户端（基于纯 Dart Dio 5，对接 8081/8082/8083 三大微服务）
export 'src/client/flsp_api_client.dart';

// 【导出分组 2 · 高可用降级层】离线演示兜底常量集（对齐后端 Liquibase dev 种子数据）
export 'src/data/demo_resume_data.dart';

// 【导出分组 3 · 契约与错误层】强类型异常、泛型 JSON 信封与 Freezed 3 全量不可变 DTO
export 'src/model/api_exception.dart';
export 'src/model/api_response.dart';
export 'src/model/resume_models.dart';

// 【导出分组 4 · Data 仓储层】遵循 Flutter 官方架构指南的单一事实来源（封装并发编排与断网平滑降级）
export 'src/repository/resume_repository.dart';
export 'src/repository/twin_repository.dart';
export 'src/repository/visitor_repository.dart';
