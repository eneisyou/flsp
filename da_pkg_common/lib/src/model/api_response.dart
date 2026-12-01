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
// 【注解】@immutable（来自 `package:meta`）：
//   【原理】强制所有信封字段为 `final`，支持 `const` 构造，确保反序列化后的响应快照不可被下游篡改。
//   【性质】[package:meta 最佳实践]
@immutable
// 【注解】@JsonSerializable(genericArgumentFactories: true)（来自 `package:json_annotation`）：
//   【原理】指示 `json_serializable` 在编译期生成零反射的 `_$ApiResponseFromJson` / `_$ApiResponseToJson` 函数。
//   【为什么必须开启 `genericArgumentFactories: true`？】
//     Dart 在运行期无法对泛型类型参数 `T` 直接调用静态工厂 `T.fromJson(...)`（既无反射也不支持静态接口方法）；
//     开启此开关后，生成器会为 `fromJson` / `toJson` 额外注入高阶回调参数 `fromJsonT` / `toJsonT`，
//     由外层调用方（如 `FlspApiClient`）显式传入具体 DTO 的反序列化闭包！
//   【性质】[json_serializable 泛型信封强制规范]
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
  // 【注解】@JsonKey(name: 'trace_id')（来自 `package:json_annotation`）：
  //   【原理】显式建立 JSON 线协议蛇形命名（`snake_case`）与 Dart 规范驼峰属性（`camelCase`）的双向映射。
  //   【联动】1:1 严格对应 Java 后端 `ApiResponse` Record 上的 `@JsonProperty("trace_id")`。
  //   【性质】[跨语言契约强制对齐]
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
