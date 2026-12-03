// =============================================================================
// 【L1 文件定位】统一前端 API 业务异常模型（镜像后端 `ja_lib_common/.../BusinessException`）
// -----------------------------------------------------------------------------
// - 职责：承载经 `FlspApiClient` 统一翻译后的后端业务错误码、用户友好中文提示与全链路 `traceId`，
//   让上层 Bloc / Cubit / UI 只需捕获单一强类型异常，彻底屏蔽底层断网、超时、HTTP 4xx/5xx 细节。
// - 上下游联动：
//   * 后端源头：`sp_lib_config/.../GlobalExceptionHandler` 返回的 `ApiResponse.error(...)`；
//   * 前端抛出方：`FlspApiClient._request` 与 `FlspApiClient._mapDioException`；
//   * 前端消费方：`fl_app_client` 中的 `ResumeBloc`、`VisitorCubit`、`TwinChatBloc`；
//   * 单元测试：`da_pkg_common/test/da_pkg_common_test.dart`。
// - 教学重点：集中示范 Dart 3.x `final class` 封闭类修饰符，以及 `package:meta` 三大静态契约注解
//   （`@immutable`、`@useResult`、`@visibleForTesting`）如何在编译期消灭整类低级 Bug。
// =============================================================================

import 'package:meta/meta.dart';

/// 统一前端 API 业务异常模型（不可变值对象，实现 Dart 标准 [Exception] 契约）。
///
/// - 为什么实现 `Exception` 而不是 `Error`？
///   [Dart 官方规范] `Error` 代表程序逻辑缺陷（如越界、空断言崩溃），不应被业务捕获恢复；
///   `Exception` 代表可预期的外部运行时失败（网络波动、业务校验不通过、限流 429），必须由业务层优雅降级处理！
// 【注解】@immutable（来自 `package:meta`）：要求静态分析器检查本类及其子类的所有字段都声明为 `final` 不可变，
// 避免异常抛出后中途被调用方篡改内容，同时支持 `const ApiException(...)` 编译期零分配构造以及 Bloc/Cubit 状态比对。
@immutable
// 【Dart 3 现代类修饰符 · `final class`】
// 【作用】彻底禁止外部库 `extends` 继承或 `implements` 实现本异常类（同库内亦受限）。
// 【原理】封闭异常类型层次，保证全栈 `on ApiException` 捕获逻辑具备绝对确定性，不被随意派生破坏契约。
// 【性质】[Dart 3 架构规范]
final class ApiException implements Exception {
  /// 构造不可变业务异常实例（支持 `const` 编译期常量构造）。
  const ApiException({
    required this.code,
    required this.message,
    this.traceId,
    this.statusCode,
  });

  /// 后端业务错误码（严格对齐后端 `ErrorCode`：400 参数错误 / 404 不存在 / 429 限流 / 500 内部异常；
  /// 纯客户端本地断网或 JSON 反序列化失败统一约定为 `-1`）。
  final int code;

  /// 面向终端用户的友好中文提示文案（可直接展示在 SnackBar 或表单错误区）。
  final String message;

  /// 后端透传的全链路追踪 ID（对应 JSON `trace_id`），用于前后端联合排查线上日志。
  final String? traceId;

  /// HTTP 协议原始状态码（如 400、404、429、500；未收到服务端响应的断网/超时场景为 `null`）。
  final int? statusCode;

  /// 拼装带 `[code]` 错误码前缀的标准展示文案，供 UI 提示组件直接渲染。
  // 【注解】@useResult（来自 `package:meta`）：提醒静态分析器检查调用方必须使用本方法拼出来的提示字符串，
  // 因为它只是纯格式化函数不会改变任何状态，若误写成单独语句忘了交给提示组件，分析期就会立刻告警拦截。
  @useResult
  String toUserFriendlyMessage() => '[$code] $message';

  /// 仅供单元测试使用的确定性 500 模拟异常工厂，免去测试代码重复手写样板字段。
  // 【注解】@visibleForTesting（来自 `package:meta`）：限定这个 500 模拟异常工厂只能在同库内部和 `test/` 测试代码里调用，
  // 一旦生产业务代码误用了它，静态分析器会直接拦截，避免测试辅助代码混入正式上线版本。
  @visibleForTesting
  static ApiException mockServerError({String? traceId}) => ApiException(
    code: 500,
    message: 'Mock internal server error',
    traceId: traceId ?? 'trace-mock-500',
    statusCode: 500,
  );

  // 【注解】@override（Dart 核心内置注解）：明确覆写 `Object.==` 并交由编译器校验签名一致，
  // 让 Bloc/Cubit 状态比对与单元测试能够按四个字段的值是否完全相同来判断两个异常相等，同时配合下方 `hashCode` 保持一致。
  @override
  bool operator ==(Object other) =>
      // 【性能快路径】先用 `identical` 比较内存指针地址，同一实例直接 O(1) 返回 true
      identical(this, other) ||
      other is ApiException &&
          runtimeType == other.runtimeType &&
          code == other.code &&
          message == other.message &&
          traceId == other.traceId &&
          statusCode == other.statusCode;

  // 【注解】@override：覆写 `Object.hashCode`，使用 Dart 3 内置 `Object.hash` 将全部字段混合为稳定哈希值，保证与 `==` 一致。
  @override
  int get hashCode => Object.hash(code, message, traceId, statusCode);

  // 【注解】@override：覆写 `Object.toString`，输出完整结构化诊断信息（含 `traceId` 与 `statusCode`），便于日志排查。
  @override
  String toString() =>
      'ApiException(code: $code, message: $message, traceId: $traceId, statusCode: $statusCode)';
}
