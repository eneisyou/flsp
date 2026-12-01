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
// 【注解】@immutable（来自 `package:meta`）：
//   【原理】指示 Dart 静态分析器检查本类及其所有子类的实例字段必须全部为 `final`（不可变）。
//   【价值】1) 异常对象一旦抛出就不应在中途被调用方篡改字段；2) 允许使用 `const ApiException(...)`
//          在编译期创建零堆内存分配的常量实例；3) 与 Flutter `const` Widget 树及 Bloc 状态比对完美协同。
//   【性质】[package:meta 最佳实践]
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
  // 【注解】@useResult（来自 `package:meta`）：
  //   【原理】强制静态分析器校验调用方必须消费本方法的返回值（赋值给变量、作为参数传递或 return）。
  //   【价值】本方法是无副作用的纯格式化函数；若误写成独立语句 `e.toUserFriendlyMessage();` 忘记交给 UI，
  //          `dart analyze` 会立刻给出编译期警告，防止静默失效 Bug！
  //   【性质】[package:meta 静态契约]
  @useResult
  String toUserFriendlyMessage() => '[$code] $message';

  /// 仅供单元测试使用的确定性 500 模拟异常工厂，免去测试代码重复手写样板字段。
  // 【注解】@visibleForTesting（来自 `package:meta`）：
  //   【原理】声明该成员仅允许同库内部及 `test/` 目录下的测试代码调用。
  //   【价值】若在 `lib/` 生产业务代码中误调用了测试工厂方法，`dart analyze` 会直接报错拦截，
  //          守住测试辅助代码绝不泄漏到线上产物的架构红线！
  //   【性质】[package:meta 静态契约]
  @visibleForTesting
  static ApiException mockServerError({String? traceId}) => ApiException(
    code: 500,
    message: 'Mock internal server error',
    traceId: traceId ?? 'trace-mock-500',
    statusCode: 500,
  );

  // 【注解】@override（Dart 核心内置注解）：
  //   【原理】告知编译器本成员意在覆写父类（`Object`）的同名运算符或方法；若父类签名变更或拼写错误，
  //          编译器会立刻报错，避免静默退化为定义一个全新方法导致多态失效。
  //   【作用】重写值相等（`==`），使 Bloc/Cubit 状态比对与单元测试 `expect(err, equals(...))` 按字段值判定。
  //   【性质】[Dart 语言规范 · 覆写 `==` 必须同步覆写 `hashCode`]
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
