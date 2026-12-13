// =============================================================================
// 【文件定位】后端接口统一外层返回格式模型（da_pkg_common/lib/src/model/api_response.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型（model/）。
// - 【作用与原理】
//   本项目的后端模块化单体返回的所有 REST JSON，最外层都不是直接裸露业务数据，而是统一包了一层固定格式：
//   `{ "code": 200, "message": "OK", "data": ..., "trace_id": "...", "timestamp": "..." }`。
//   本类 `ApiResponse<T>` 就是用来在前端接收这层统一包装的，泛型参数 `T` 代表里面真正的业务数据（比如单个项目或列表）。
// - 【数据流向】
//   后端 `ja_lib_common/.../ApiResponse.java` 经 Jackson 序列化输出 JSON
//   ──▶ 前端 `FlspApiClient._request` 收到 HTTP 响应体后调用 `ApiResponse<T>.fromJson(...)`
//   ──▶ 检查 `isSuccess` 是否为 `true`（即 `code == 200`）
//   ──▶ 成功则把里面的 `data` 取出来交给调用方，失败则拿出 `code`/`message`/`traceId` 抛成 `ApiException`。
// - 【调用链路】
//   * 对应后端类：`ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/model/ApiResponse.java`；
//   * 前端调用方：`da_pkg_common/lib/src/client/flsp_api_client.dart` 中的 `_request<T>` 方法；
//   * 同源生成文件：同目录自动生成的 `api_response.g.dart`（由 `build_runner` 运行 `json_serializable` 生成）。
// =============================================================================

import 'package:json_annotation/json_annotation.dart';
import 'package:meta/meta.dart';

// 【分区】编译期代码生成产物声明
// 【作用与原理】为什么 Flutter / Dart 不像 Java 那样在运行期用反射自动把 JSON 转对象，而是要多写一句 `part '*.g.dart'`？
//   因为 Flutter 在打包手机 App 或 Web/Wasm 时为了把体积压到最小，全面禁用了 `dart:mirrors` 运行期反射；
//   改由 `dart run build_runner build` 在编译前自动生成纯手写风格的 `_$ApiResponseFromJson` 函数并拼进当前文件，
//   既能在编译期就检查出类型错误，又不会拖慢运行速度或撑大打包体积。
// 【规则级别】《框架强制》 使用 `json_serializable` 必须写这行 `part` 指令，且严禁手动修改生成的 `api_response.g.dart`。
part 'api_response.g.dart';

/// 后端接口统一外层返回格式模型（泛型 `T` 表示具体接口的业务数据类型）。
// 【注解】@immutable（来自 `package:meta`）：确保本类的所有字段全部为只读 `final`，
//   保证刚从 JSON 解析出来的接口返回快照在后续传递过程中不会被意外改动。
@immutable
// 【注解】@JsonSerializable(genericArgumentFactories: true)（来自 `package:json_annotation`）：
//   告诉代码生成器为本类生成零反射的 JSON 解析函数和序列化函数。
//   为什么必须额外打开 `genericArgumentFactories: true`？因为 Dart 在运行期拿不到泛型参数 `T` 的真实构造器，
//   打开这个开关后，生成的 `_$ApiResponseFromJson` 会多接收一个 `fromJsonT` 函数参数，
//   由外部调用方（`FlspApiClient`）把具体业务模型的解析函数传进来，从而安全解析任意类型的 `data`。
@JsonSerializable(genericArgumentFactories: true)
class ApiResponse<T> {
  /// 创建一个不可变的接口返回结果实例。
  const ApiResponse({
    required this.code,
    required this.message,
    this.data,
    this.traceId,
    this.timestamp,
  });

  /// 业务状态码：`200` 表示本次业务处理成功，其他数值对应后端 `ErrorCode`（如 `400`、`404`、`409`、`429`、`500`）。
  final int code;

  /// 结果说明文字：成功时后端一般返回 `"OK"`，失败时会给出可以直接展示给用户的中文错误原因。
  final String message;

  /// 真正的业务数据内容（由泛型 `T` 决定具体类型）；当接口报错或删除操作无返回内容时，这个字段可能为 `null`。
  final T? data;

  /// 后端在本次请求里记录的链路追踪编号，前后端排查线上问题时靠它把同一条请求日志串起来。
  // 【注解】@JsonKey(name: 'trace_id')（来自 `package:json_annotation`）：
  //   后端 Java 的 `ApiResponse` 用 `@JsonProperty("trace_id")` 输出了蛇形命名字段 `trace_id`，
  //   这里告诉代码生成器把 JSON 里的 `trace_id` 读取到 Dart 驼峰命名的 `traceId` 属性里。
  @JsonKey(name: 'trace_id')
  final String? traceId;

  /// 后端生成这条响应时的 UTC 时间；`json_serializable` 会自动调用 `DateTime.parse` 解析后端输出的 ISO-8601 时间字符串。
  final DateTime? timestamp;

  /// 用一个好读的布尔属性判断本次请求是否成功，避免调用方到处散落 `response.code == 200` 这种硬编码数字。
  bool get isSuccess => code == 200;

  /// 把原始 JSON Map 转换成强类型的 `ApiResponse<T>` 对象，实际解析工作交给编译期生成的 `_$ApiResponseFromJson`。
  ///
  /// 参数 [fromJsonT] 由调用方传入，负责把 `json['data']` 转换成具体的业务类型 `T`（例如 `ProjectDto.fromJson`）。
  factory ApiResponse.fromJson(
    Map<String, dynamic> json,
    T Function(Object? json) fromJsonT,
  ) => _$ApiResponseFromJson(json, fromJsonT);

  /// 把当前 `ApiResponse<T>` 对象重新转成 JSON Map，实际转换工作交给编译期生成的 `_$ApiResponseToJson`。
  Map<String, dynamic> toJson(Object? Function(T value) toJsonT) =>
      _$ApiResponseToJson(this, toJsonT);
}
