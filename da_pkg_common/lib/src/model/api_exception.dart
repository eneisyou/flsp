// =============================================================================
// 【文件定位】前端统一接口异常类（da_pkg_common/lib/src/model/api_exception.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型与异常（model/）。
// - 【作用与原理】
//   当后端模块化单体返回业务错误（400 参数校验失败、404 资源不存在、409 乐观锁冲突、429 限流、500 服务异常），
//   或浏览器本身出现断网、超时、JSON 结构不匹配时，都会由
//   da_pkg_common/lib/src/client/flsp_api_client.dart 统一转换并抛出本类 ApiException。
//   这样上层仓储、用例与状态管理层只需处理这一种强类型异常，不必直接依赖或分支判断底层 DioException。
// - 【数据流向】
//   后端 sp_lib_config/src/main/java/me/eneisyou/sp_lib_config/web/GlobalExceptionHandler.java
//   输出统一错误 JSON（code / message / trace_id）
//   -> da_pkg_common/lib/src/client/flsp_api_client.dart（_request / _mapDioException）解析并抛出 ApiException
//   -> 上层 ResumeRepository / VisitorRepository / TwinRepository 捕获后切换本地演示数据或向界面返回提示。
// - 【对比学习】
//   字段设计与后端 ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/BusinessException.java
//   及 ErrorCode.java 一一对齐；同时演示了 Dart 3 `final class` 封闭类修饰符与 `package:meta` 三类静态检查注解。
// =============================================================================

// 导入 Dart 官方元注解包，提供 @immutable、@useResult 与 @visibleForTesting 编译期检查能力
import 'package:meta/meta.dart';

/// 前端统一接口异常对象，封装后端业务错误码、用户可读中文提示、链路追踪号与 HTTP 状态码。
///
/// 【作用与原理】为什么实现 Dart 的 [Exception] 而不是继承 [Error]？
/// 在 Dart 官方规范中，[Error] 表示程序员编码失误（如索引越界、类型断言失败），不应被业务代码吞掉；
/// 而 [Exception] 表示运行期可预见的外部运行状况（如断网、超时、后端限流），
/// 上层仓储与用例应当捕获它并给出可读提示或自动切回本地演示模式。
/// 【规则级别】《工程规范》
// 【注解】@immutable（来自 package:meta）：
//   - 实际效果：让 Dart Analyzer 检查本类（及任意子类）的所有实例字段都必须为 final，否则报 must_be_immutable 告警。
//   - 等效写法：无语言内置关键字替代，可配合 @freezed 自动附带不可变检查，但本类不需要 copyWith/JSON 生成。
//   - 选择原因：手写轻量化不可变异常类，零代码生成成本且支持 const 编译期构造。
@immutable
// 【修饰符】final class（Dart 3 类修饰符）：
//   - 实际效果：禁止当前库外部的代码继承（extends）或实现（implements）ApiException。
//   - 等效写法：旧版 Dart 2 无直接语法，需靠私有构造器变通阻止外部继承。
//   - 选择原因：封闭异常继承体系，保证调用方捕获 on ApiException 时拿到的必定是标准字段结构。
final class ApiException implements Exception {
  /// 创建一个不可变的接口异常实例；由于全部字段均为 `final`，支持 `const` 编译期构造。
  ///
  /// 参数说明：
  /// - [code]：业务错误码（来自后端 `ApiResponse.code` 或本地断网约定值 `-1`）；
  /// - [message]：直接可展示的中文错误原因（来自后端 `ApiResponse.message` 或 `FlspApiClient._mapDioException`）；
  /// - [traceId]：可选的后端请求链路追踪号（来自后端响应 JSON 的 `trace_id` 字段）；
  /// - [statusCode]：可选的原始 HTTP 状态码（来自 `DioException.response?.statusCode`，断网时为 `null`）。
  const ApiException({
    // 形参 code：后端业务错误码（如 400/404/409/429/500），本地断网或反序列化失败传 -1
    required this.code,
    // 形参 message：可读中文错误提示，用于 SnackBar 或错误状态文案展示
    required this.message,
    // 形参 traceId：后端生成的请求追踪号（对应 JSON 键 trace_id），用于联调排查日志
    this.traceId,
    // 形参 statusCode：原始 HTTP 状态码（未收到服务器响应时为 null）
    this.statusCode,
  });

  /// 业务错误码，与后端 `ja_lib_common/src/main/java/me/eneisyou/ja_lib_common/exception/ErrorCode.java` 对齐：
  /// 400 参数校验失败、404 资源不存在、409 并发冲突、429 频率超限、500 内部错误；本地断网或解析异常固定为 `-1`。
  final int code;

  /// 可直接展示给前端访客或管理员的中文错误说明文案。
  final String message;

  /// 后端本次请求记录的链路追踪编号（对应响应 JSON 的 `trace_id`），用于前后端按同一请求号定位日志。
  final String? traceId;

  /// HTTP 协议层状态码（如 400、404、429、500）；浏览器断网或超时未收到服务端响应时为 `null`。
  final int? statusCode;

  /// 将错误码与提示文案拼装成 `"[错误码] 说明文字"` 的统一界面展示字符串。
  // 【注解】@useResult（来自 package:meta）：
  //   - 实际效果：静态分析器强制检查调用方必须使用本方法的返回值（赋给变量、传参或 return），若忽略则报 unused_result 告警。
  //   - 等效写法：无 Dart 语言内置替代；Java 生态对应 ErrorProne / CheckReturnValue 或 SpotBugs @CheckReturnValue。
  //   - 选择原因：本方法是纯计算函数无副作用，防止调用方误以为它会自动弹提示而丢弃返回值。
  @useResult
  String toUserFriendlyMessage() => '[$code] $message';

  /// 仅供单元测试使用的确定性 500 服务端错误构造工厂，避免在测试用例里反复手写相同字段。
  ///
  /// 参数说明：
  /// - [traceId]：测试自定义链路追踪号（来自测试代码传入），未传时默认使用 `'trace-mock-500'`。
  // 【注解】@visibleForTesting（来自 package:meta）：
  //   - 实际效果：限制本方法只能在本库内及 test/ 目录下被调用，若在 lib/ 生产源码中调用则由 dart analyze 发出告警。
  //   - 等效写法：无语言级可见性关键字对应（Dart 仅有库私有 `_` 与公开两种可见性）；Java 生态对应 Guava @VisibleForTesting。
  //   - 选择原因：安全暴露单测辅助方法的同时，通过静态门禁杜绝测试替身混入上线代码。
  @visibleForTesting
  static ApiException mockServerError({
    // 形参 traceId：单测可选传入的追踪号，未传时默认回退为 'trace-mock-500'
    String? traceId,
  }) => ApiException(
    code: 500,
    message: 'Mock internal server error',
    traceId: traceId ?? 'trace-mock-500',
    statusCode: 500,
  );

  // 【注解】@override（来自 dart:core 内置注解）：
  //   - 实际效果：声明本方法覆写顶层基类 Object 的 == 相等运算符，若签名写错分析器立即报错。
  //   - 等效写法：不写 @override 语法仍可编译，但失去编译器签名校对保护；也可借助 Equatable 或 @freezed 自动生成。
  //   - 选择原因：仅 4 个字段的轻量类手写按值比较零依赖且高效。
  // 形参 other：与当前异常实例进行比较的右侧任意 Object 对象（由 Dart `==` 运算符隐式传入）。
  @override
  bool operator ==(Object other) =>
      // 若两个引用指向同一内存对象直接短路返回 true，随后逐一比对类型与 4 个业务字段的值
      identical(this, other) ||
      other is ApiException &&
          runtimeType == other.runtimeType &&
          code == other.code &&
          message == other.message &&
          traceId == other.traceId &&
          statusCode == other.statusCode;

  // 【注解】@override（来自 dart:core）：覆写 Object.hashCode，与上方 == 保持严格一致。
  // 【规则级别】《框架强制》Dart 契约要求覆写 == 时必须同步覆写 hashCode，否则作为 Map 键或放入 Set 时行为异常。
  @override
  int get hashCode => Object.hash(code, message, traceId, statusCode);

  // 【注解】@override（来自 dart:core）：覆写 Object.toString，输出全部 4 个字段值便于日志打印与单测失败定位。
  @override
  String toString() =>
      'ApiException(code: $code, message: $message, traceId: $traceId, statusCode: $statusCode)';
}
