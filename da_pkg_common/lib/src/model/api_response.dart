// =============================================================================
// 【文件定位】后端接口统一外层响应封装模型（da_pkg_common/lib/src/model/api_response.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型（model/）。
// - 【作用与原理】
//   后端模块化单体返回的所有 REST JSON 都包在统一外层信封格式中：
//   `{ "code": 200, "message": "OK", "data": ..., "trace_id": "...", "timestamp": "..." }`。
//   本泛型类 `ApiResponse<T>` 用于强类型接收外层元数据与内层具体业务数据 `T`。
// - 【数据流向】
//   后端 ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java 输出 JSON
//   -> da_pkg_common/lib/src/client/flsp_api_client.dart（_request）调用 ApiResponse<T>.fromJson(...)
//   -> 核对 isSuccess（code == 200）且 data != null
//   -> 成功则解包返回 data 给仓储层，失败则抛出 ApiException。
// - 【调用链路】
//   * 对应后端契约：ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java；
//   * 前端消费方：da_pkg_common/lib/src/client/flsp_api_client.dart；
//   * 代码生成产物：同目录自动生成的 da_pkg_common/lib/src/model/api_response.g.dart（严禁手工编辑）。
// =============================================================================

// 导入 json_serializable 注解定义（@JsonSerializable / @JsonKey）
import 'package:json_annotation/json_annotation.dart';
// 导入 Dart 官方不可变检查注解（@immutable）
import 'package:meta/meta.dart';

// 【分区】编译期代码生成产物声明
// 【作用与原理】Flutter 面向移动与 Web/Wasm 构建时禁用 dart:mirrors 反射以压缩包体积，
// 因此由 build_runner 运行 json_serializable 在编译前生成静态解析函数 _$ApiResponseFromJson /
// _$ApiResponseToJson 到 api_response.g.dart，再通过 part 指令合并为同一编译单元。
// 【规则级别】《框架强制》使用 json_serializable 必须写对应 part 指令，且禁止手改 api_response.g.dart。
part 'api_response.g.dart';

/// 后端接口统一外层响应模型（泛型参数 `T` 代表单次接口返回的实际业务数据类型）。
// 【注解】@immutable（来自 package:meta）：
//   - 实际效果：静态检查本类全部实例字段均为 final，防止反序列化结果在中途被意外篡改。
//   - 等效写法：可结合 @freezed 自动附带不可变检查，但本泛型信封类无需 copyWith，使用 @immutable + @JsonSerializable 更轻量。
//   - 选择原因：只做 JSON 拆包，减少不必要的生成代码量。
@immutable
// 【注解】@JsonSerializable(genericArgumentFactories: true)（来自 package:json_annotation）：
//   - 实际效果：触发 json_serializable 在 api_response.g.dart 生成零反射的 _$ApiResponseFromJson 与 _$ApiResponseToJson；
//     genericArgumentFactories: true 使生成函数多接收一个泛型解析回调（fromJsonT / toJsonT），
//     解决 Dart 无法在运行期直接调用泛型类型参数 `T.fromJson` 的限制。
//   - 等效写法：手写 factory ApiResponse.fromJson(...) 逐个从 Map 读取字段并调用 DateTime.tryParse。
//   - 选择原因：由代码生成器统一处理空安全强转和 ISO-8601 时间解析，避免手写映射键名拼错。
@JsonSerializable(genericArgumentFactories: true)
class ApiResponse<T> {
  /// 创建一个不可变的统一接口响应实例。
  ///
  /// 参数说明：
  /// - [code]：业务状态码（`200` 为成功，其余对应后端 `ErrorCode`）；
  /// - [message]：状态说明文字（成功为 `"OK"`，失败为中文错误原因）；
  /// - [data]：可选的内层业务载荷，由泛型 `T` 决定具体类型；
  /// - [traceId]：可选的链路追踪号（映射自 JSON `trace_id`）；
  /// - [timestamp]：可选的后端 UTC 响应时间戳（自动解析自 ISO-8601 字符串）。
  const ApiResponse({
    // 形参 code：后端响应信封中的业务状态码
    required this.code,
    // 形参 message：后端响应信封中的结果说明文本
    required this.message,
    // 形参 data：泛型业务载荷对象（报错或删除接口可能为 null）
    this.data,
    // 形参 traceId：后端生成的请求追踪号
    this.traceId,
    // 形参 timestamp：后端生成响应的 UTC 时间点
    this.timestamp,
  });

  /// 业务状态码：`200` 表示本次处理成功，其余数值对齐后端 `ErrorCode`（400/404/409/429/500）。
  final int code;

  /// 结果说明文字：成功一般返回 `"OK"`，失败返回可直接展示给用户的中文错误原因。
  final String message;

  /// 真正的业务数据内容（类型由泛型 `T` 决定）；当接口报错或删除操作无载荷返回时为 `null`。
  final T? data;

  /// 后端本次请求记录的链路追踪号，用于前后端按同一标识检索服务端日志。
  // 【注解】@JsonKey(name: 'trace_id')（来自 package:json_annotation）：
  //   - 实际效果：指定 JSON 键名为蛇形 'trace_id'，反序列化和序列化时自动与 Dart 驼峰字段 traceId 双向映射。
  //   - 等效写法：在类级设置 @JsonSerializable(fieldRename: FieldRename.snake) 批量转换全部字段。
  //   - 选择原因：本类仅 traceId 一个多词字段，显式贴在字段上更直观，一眼看清与后端 @JsonProperty("trace_id") 的对应关系。
  @JsonKey(name: 'trace_id')
  final String? traceId;

  /// 后端生成该响应时的 UTC 时间；`json_serializable` 会自动解析后端 Jackson 输出的 ISO-8601 字符串。
  final DateTime? timestamp;

  /// 语义化成功判断 getter：判断 `code == 200`，避免调用方散落魔法数字 `200`。
  bool get isSuccess => code == 200;

  /// 将原始 JSON Map 反序列化为强类型 `ApiResponse<T>`，实际执行由 `api_response.g.dart` 中生成的 `_$ApiResponseFromJson` 完成。
  ///
  /// 参数说明：
  /// - [json]：由 Dio 解析出的响应体 JSON Map（来自 `FlspApiClient._request`）；
  /// - [fromJsonT]：调用方传入的内层载荷解析回调，负责把 `json['data']` 转为具体类型 `T`（如 `ProjectDto.fromJson`）。
  factory ApiResponse.fromJson(
    // 形参 json：HTTP 响应体的 JSON 键值映射表
    Map<String, dynamic> json,
    // 形参 fromJsonT：把内层 data 原始对象转换为强类型 T 的转换函数
    T Function(Object? json) fromJsonT,
  ) => _$ApiResponseFromJson(json, fromJsonT);

  /// 将当前 `ApiResponse<T>` 序列化回 JSON Map，实际执行由 `api_response.g.dart` 中生成的 `_$ApiResponseToJson` 完成。
  ///
  /// 参数说明：
  /// - [toJsonT]：调用方传入的内层载荷序列化回调，负责把 `T` 转为可 JSON 编码的对象。
  Map<String, dynamic> toJson(
    // 形参 toJsonT：把强类型载荷 value 转为 JSON 兼容 Map/List/基础类型的函数
    Object? Function(T value) toJsonT,
  ) => _$ApiResponseToJson(this, toJsonT);
}
