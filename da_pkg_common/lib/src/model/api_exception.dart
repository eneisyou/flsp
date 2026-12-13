// =============================================================================
// 【文件定位】前端统一接口异常类（da_pkg_common/lib/src/model/api_exception.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Data 层 -> 数据模型（model/）。
// - 【作用与原理】
//   后端模块化单体发生参数校验失败（400）、找不到资源（404）、触发限流（429）或服务器内部错误（500）时，
//   或者前端浏览器本身断网、请求超时时，都会先由 `FlspApiClient` 统一转换成当前这个 `ApiException` 对象再往外抛。
//   这样上层的仓储层、用例层和界面只需要认识这一种异常类型，不用到处写一堆代码去判断底层 Dio 错误。
// - 【数据流向】
//   后端 `sp_lib_config/.../GlobalExceptionHandler` 返回统一错误 JSON（含 code / message / trace_id）
//   ──▶ `FlspApiClient._request` 或 `_mapDioException` 解析并抛出本类 `ApiException`
//   ──▶ 上层 `ResumeRepository` / `VisitorRepository` / `TwinRepository` 捕获后切换到本地演示数据，或交由界面弹出提示。
// - 【对比学习】
//   本类的字段设计与后端 `ja_lib_common/.../BusinessException.java` 及 `ErrorCode.java` 一一对应，
//   并且集中演示了 Dart 3 的 `final class` 修饰符和 `package:meta` 三个编译期防错注解。
// =============================================================================

import 'package:meta/meta.dart';

/// 前端统一接口异常对象，用来携带后端业务错误码、可读中文提示、链路追踪号和 HTTP 状态码。
///
/// 【作用与原理】为什么实现 Dart 的 [Exception] 而不是继承 `Error`？
/// 在 Dart 官方规范里，`Error` 代表写代码造成的程序缺陷（比如数组越界、空指针崩溃），不应该被业务代码吞掉；
/// 而 `Exception` 代表运行期间可预料到的外部异常（比如网络断开、服务器超时、提交频率超限），
/// 业务代码应当明确捕获它并给出友好的页面提示或切换到本地演示数据。
/// 【规则级别】《工程规范》
// 【注解】@immutable（来自 `package:meta`）：要求 Dart 静态分析器检查本类及所有子类的实例字段都必须是 `final` 不可变。
//   之所以给异常类加上不可变保护，是为了防止异常抛出后在中途被意外修改内容，同时也允许用 `const ApiException(...)` 创建编译期常量。
@immutable
// 【作用与原理】`final class` 是 Dart 3 新增的类修饰符，意思是彻底禁止其他文件继承（extends）或实现（implements）本类。
//   把异常类型封死之后，调用方写 `on ApiException` 捕获到的就一定是标准格式，不会被随意派生出奇怪子类破坏判断逻辑。
// 【规则级别】《工程规范》
final class ApiException implements Exception {
  /// 创建一个不可变的接口异常实例；所有字段都是只读的，因此支持 `const` 常量构造。
  const ApiException({
    required this.code,
    required this.message,
    this.traceId,
    this.statusCode,
  });

  /// 业务错误码。数值含义与后端 `ja_lib_common/.../ErrorCode.java` 保持一致：
  /// 400 表示参数填写有误，404 表示目标数据不存在，409 表示并发修改冲突，429 表示请求太频繁，500 表示服务器异常；
  /// 如果是浏览器本地断网或 JSON 格式解析失败（根本没拿到后端错误码），统一记为 `-1`。
  final int code;

  /// 可以直接展示给用户的中文错误说明（例如弹出在页面底部的 SnackBar 提示条或表单报错文字里）。
  final String message;

  /// 本次请求的链路追踪编号，对应后端 JSON 里的 `trace_id` 字段。
  /// 当用户截图反馈报错时，开发者拿这个编号去查后端日志就能立刻定位到具体是哪一次请求出了问题。
  final String? traceId;

  /// HTTP 协议本身返回的状态码（如 400、404、429、500）；如果因为断网或超时根本没收到服务器回复，这里为 `null`。
  final int? statusCode;

  /// 把错误码和中文提示拼成 `"[错误码] 说明文字"` 的统一格式，方便界面提示组件直接展示。
  // 【注解】@useResult（来自 `package:meta`）：提醒静态分析器检查调用方必须接住本方法的返回值。
  //   因为这个方法不会修改任何数据，只是拼出一个新字符串；如果调用方忘了把返回值交给界面或日志，静态分析器会立刻标黄提醒。
  @useResult
  String toUserFriendlyMessage() => '[$code] $message';

  /// 专门给单元测试准备的模拟 500 异常构造方法，省去每个测试用例都手写一遍固定字段。
  // 【注解】@visibleForTesting（来自 `package:meta`）：限制这个模拟方法只能在当前库内部和 `test/` 测试目录里调用。
  //   如果有人不小心在正式业务代码里调用了它，`dart analyze` 会立刻发出告警，防止测试代码混进上线版本。
  @visibleForTesting
  static ApiException mockServerError({String? traceId}) => ApiException(
    code: 500,
    message: 'Mock internal server error',
    traceId: traceId ?? 'trace-mock-500',
    statusCode: 500,
  );

  // 【注解】@override（Dart 内置注解）：告诉编译器这个方法正在覆写基类 `Object` 的 `==` 相等判断运算符。
  //   默认情况下 Dart 只比较两个变量是不是内存里的同一个对象；覆写后只要四个字段的值全部相同就判定相等，
  //   这样状态管理层对比新旧状态以及单元测试写 `expect(a, equals(b))` 时才能准确判断。
  @override
  bool operator ==(Object other) =>
      // 先判断两个引用是否指向同一块内存，如果是同一对象就直接返回 true，省去逐字段比较的开销。
      identical(this, other) ||
      other is ApiException &&
          runtimeType == other.runtimeType &&
          code == other.code &&
          message == other.message &&
          traceId == other.traceId &&
          statusCode == other.statusCode;

  // 【注解】@override（Dart 内置注解）：同步覆写基类 `Object.hashCode`，用 Dart 3 内置的 `Object.hash`
  //   把上面参与相等判断的四个字段混合算出一个稳定的哈希值。
  // 【避坑提醒】Dart 语言要求：只要覆写了 `==`，就必须同时覆写 `hashCode`，否则把对象放进 Set 或 Map 键里时会找不到。
  @override
  int get hashCode => Object.hash(code, message, traceId, statusCode);

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，让打印日志或测试报错时直接输出所有关键字段，
  //   而不是只显示毫无帮助的 `Instance of 'ApiException'`。
  @override
  String toString() =>
      'ApiException(code: $code, message: $message, traceId: $traceId, statusCode: $statusCode)';
}
