// =============================================================================
// 【L1 文件定位】全端统一 REST JSON 响应信封（1:1 镜像后端 `ja_lib_common/.../ApiResponse<T>`）
// -----------------------------------------------------------------------------
// - 职责：定义所有微服务 REST 接口通用的外层信封结构（`code` / `message` / `data` / `trace_id` / `timestamp`），
//   并通过泛型参数 `T` 安全承载任意内层业务 DTO 或列表。
// - 上下游联动：
//   * 后端生产方：Java 25 Record `ApiResponse<T>`（Jackson 序列化输出蛇形字段 `trace_id` 与 UTC `Instant`）；
//   * 前端消费方：`FlspApiClient._request` 统一反序列化外层信封、校验 `isSuccess` 并提取 `data`；
//   * 代码生成产物：同目录自动生成的 `api_response.g.dart`（由 `build_runner` + `json_serializable` 产出）。
// =============================================================================

import 'package:json_annotation/json_annotation.dart';
import 'package:meta/meta.dart';

// =============================================================================
// 【L4 代码生成产物边界说明 · 为什么 Web/Wasm 下绝不用反射而用 `part '*.g.dart'`？】
// - 原理：Dart 在 Flutter AOT（移动端）与 Web/Wasm 环境中全面禁用了 `dart:mirrors` 运行期反射，
//   因为反射会阻断编译器的 Tree-Shaking（摇树优化），导致包体积暴涨数十 MB；
// - 机制：`part 'api_response.g.dart';` 将 `dart run build_runner build` 生成的同源源码纳入当前编译单元，
//   共享私有函数 `_$ApiResponseFromJson` 与 `_$ApiResponseToJson`，实现编译期静态类型检查 + 零反射开销！
// - 维护红线：[json_serializable 强制] 严禁手动编辑 `api_response.g.dart`；增删字段后重跑 build_runner 即可。
// =============================================================================
part 'api_response.g.dart';

/// 全端统一 REST JSON 响应信封模型（泛型容器 `ApiResponse<T>`）。
// 【注解】@immutable（来自 `package:meta`）：要求所有响应信封字段都为只读 `final` 并支持 `const` 构造，
// 确保反序列化出来的接口响应快照在向下游传递的过程中不会被随意改写。
@immutable
// 【注解】@JsonSerializable(genericArgumentFactories: true)（来自 `package:json_annotation`）：让代码生成器在编译期产出零反射的 JSON 编解码函数，
// 因为 Dart 运行期无法直接调用泛型参数 `T` 的静态构造方法，开启此开关后会额外生成 `fromJsonT` 和 `toJsonT` 回调，
// 让外层的 `FlspApiClient` 可以把具体 DTO 的解析函数传进来完成强类型解码。
@JsonSerializable(genericArgumentFactories: true)
class ApiResponse<T> {
  /// 构造不可变响应信封实例。
  const ApiResponse({
    required this.code,
    required this.message,
    this.data,
    this.traceId,
    this.timestamp,
  });

  /// 业务状态码（约定 `200` 代表成功，其余对齐后端 `ErrorCode` 如 `400`/`404`/`429`/`500`）。
  final int code;

  /// 业务结果描述（成功通常为 `"OK"`，失败为后端给出的可读中文错误原因）。
  final String message;

  /// 泛型业务载荷（业务失败或无返回值接口可能为 `null`）。
  final T? data;

  /// 后端透传的全链路追踪 ID，用于关联分布式微服务日志。
  // 【注解】@JsonKey(name: 'trace_id')（来自 `package:json_annotation`）：把后端 JSON 里的蛇形键名 `trace_id`
  // 精确对应到 Dart 的驼峰字段 `traceId`，与 Java 后端 `ApiResponse` 的 `@JsonProperty("trace_id")` 保持完全一致。
  @JsonKey(name: 'trace_id')
  final String? traceId;

  /// 服务端响应生成时间戳（`json_serializable` 内置支持 `DateTime.parse`，自动解析后端
  /// Java `@JsonFormat(shape = STRING) Instant` 输出的标准 ISO-8601 UTC 字符串）。
  final DateTime? timestamp;

  /// 语义化判断本次业务调用是否成功（收敛 `code == 200` 魔术数字，避免调用方四处硬编码）。
  bool get isSuccess => code == 200;

  /// 委托给编译期生成的 `_$ApiResponseFromJson` 完成零反射泛型反序列化。
  ///
  /// 参数 [fromJsonT] 负责将 `json['data']` 原始动态节点解码为具体的强类型 `T`。
  factory ApiResponse.fromJson(
    Map<String, dynamic> json,
    T Function(Object? json) fromJsonT,
  ) => _$ApiResponseFromJson(json, fromJsonT);

  /// 委托给编译期生成的 `_$ApiResponseToJson` 将信封与内层载荷序列化为 JSON Map。
  Map<String, dynamic> toJson(Object? Function(T value) toJsonT) =>
      _$ApiResponseToJson(this, toJsonT);
}
