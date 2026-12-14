// =============================================================================
// 【文件定位】访客留言与面试邀约提交用例（fl_app_client_cubit/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（lib/domain/usecases/），位于 `VisitorCubit` 与
//   `VisitorRepository` 之间，集中承接提交前的表单清洗、必填校验与类型归一化逻辑。
// - 【作用与原理】
//   在把访客表单真正发给后端（或离线演示仓储）前，本用例严格执行三步业务规则：
//   1. 对称呼 `visitorName`、正文 `content` 做 `trim()` 去空白，对可选字段 `company`、`role`、`contact`
//      执行 `_trimToNull(...)`（纯空白统一归为 `null`，避免写入无意义的空格）；
//   2. 若称呼或正文去空白后为空，直接返回 `SubmitVisitorInquiryOutcome.invalid(...)` 并附中文提醒，
//      绝不发起无意义的 HTTP 请求；
//   3. 将 `messageType` 统一归一化为 `'INTERVIEW_INVITE'`（忽略大小写与首尾空格）或其他情况下的
//      `'GUESTBOOK'`，然后调用 `VisitorRepository.submitMessageDetailed(cleanedRequest)` 完成提交。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于
//     `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 运行期由 `fl_app_client_cubit/lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository`
//       注册为 `@lazySingleton`，再由 `fl_app_client_cubit/lib/di/injection.config.dart` 自动注入本类；
//     - 单元测试（`fl_app_client_cubit/test/usecases_test.dart`、`test/cubit_suite_test.dart`、
//       `test/widget_test.dart`）直接向构造器传入 `mocktail` 模拟仓储。
// - 【调用链路】
//   * 上游调用方：`fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart` 中的
//     `VisitorCubit.submitMessage(...)`；
//   * 下游依赖方：`da_pkg_common/lib/src/repository/visitor_repository.dart` 中的
//     `VisitorRepository.submitMessageDetailed(...)`；
//   * 返回产物：`SubmitVisitorInquiryOutcome`，告知 `VisitorCubit` 本次校验是否通过以及要展示的反馈文案。
// - 【数据流向】
//   原始 `SubmitVisitorMessageRequest` ──▶ `SubmitVisitorInquiryUseCase.call(request)`
//   ──▶ 必填校验不通过：直接返回 `SubmitVisitorInquiryOutcome.invalid(中文提醒)`
//   ──▶ 必填校验通过：清洗可选字段并规范 `messageType` ──▶ `VisitorRepository.submitMessageDetailed`
//   ──▶ 返回 `SubmitVisitorInquiryOutcome.submitted(result)`。
// - 【对比学习】
//   本文件与 `fl_app_client_bloc/lib/domain/usecases/submit_visitor_inquiry_use_case.dart` 业务规则
//   完全一致（常量命名分别独立维护），确保提交校验不耦合任何具体状态管理库或 Flutter `Form` 组件。
// =============================================================================

// 引入纯 Dart 共享数据层包（`da_pkg_common/lib/da_pkg_common.dart`），提供 `VisitorRepository`、
// `SubmitVisitorMessageRequest` 与 `VisitorSubmitResult`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 `freezed_annotation` 包，仅复用其导出的 `@immutable` 只读类静态校验注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入 `injectable` 包，提供 `@injectable` 注解把本用例纳入 `get_it` 编译期注册表。
import 'package:injectable/injectable.dart';

// 【分区】访客留言提交用例返回结果

/// 访客留言或面试邀约提交用例的结果对象，显式区分「本地前置校验拦截」与「已送交仓储提交」两种结果。
// 【注解】@immutable（来自 `package:meta`，经由 `package:freezed_annotation` 导出）：
//   1. 实际效果：让静态分析器强制校验所有实例字段均为 `final` 不可变，避免状态层意外修改返回值；
//   2. 等效写法：直接导入 `package:meta/meta.dart` 并使用 `@immutable`（两者为同一常量对象）；
//   3. 选择原因：复用当前应用已声明依赖的 `freezed_annotation`，无需在 `pubspec.yaml` 中额外声明 `meta`。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 前置校验未通过时使用的命名构造器：固定设置 `isValid = false`、`submission = null` 并携带中文错误提示。
  const SubmitVisitorInquiryOutcome.invalid(
    // 展示给用户的具体中文错误提示（通常为 `emptyVisitorNameFeedback` 或 `emptyContentFeedback`）。
    this.feedbackMessage,
  ) : isValid = false,
      submission = null;

  /// 校验通过且已完成仓储提交时使用的命名构造器：保存完整提交结果，并沿用仓储返回的中文确认文案。
  SubmitVisitorInquiryOutcome.submitted(
    // 来自 `VisitorRepository.submitMessageDetailed(...)` 返回的提交结果，内含落库留言与离线标志。
    VisitorSubmitResult result,
  ) : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示表单校验通过且已完成仓储提交；为 `false` 表示在本地用例层即被拦截，未调用仓储。
  final bool isValid;

  /// 仓储返回的完整提交结果（含最终 `VisitorMessageDto` 与 `isDemoMode`）；校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 要通过底部 `SnackBar` 展示给用户的中文反馈文案；无论校验失败还是提交成功均保证非空。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.==`，按 `isValid`、`submission`、`feedbackMessage` 三个字段的值判断相等；
  //   2. 等效写法：不写注解语法等效但会触发 `annotate_overrides` 告警；或改用 `@freezed` 自动生成；
  //   3. 选择原因：简单三字段值对象手写 `==` 足够清晰，避免额外生成 `.freezed.dart` 文件。
  @override
  bool operator ==(
    // 待与当前 `SubmitVisitorInquiryOutcome` 比较的目标对象，由 `==` 表达式或测试断言传入。
    Object other,
  ) =>
      identical(this, other) ||
      other is SubmitVisitorInquiryOutcome &&
          runtimeType == other.runtimeType &&
          isValid == other.isValid &&
          submission == other.submission &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：与 `operator ==` 成对覆写 `Object.hashCode`，满足相等对象哈希一致的契约；
  //   2. 等效写法：省略注解会触发分析告警；不覆写会导致 `Set`/`Map` 查找失效；
  //   3. 选择原因：直接使用 `Object.hash` 组合全部参与相等性判断的三个字段。
  @override
  int get hashCode => Object.hash(isValid, submission, feedbackMessage);

  // 【注解】@override（Dart 内置元数据注解）：
  //   1. 实际效果：覆写 `Object.toString`，返回包含三个字段值的可读摘要；
  //   2. 等效写法：继承默认 `Object.toString()` 仅输出类名，无法直接查看字段内容；
  //   3. 选择原因：方便单元测试失败报告与调试日志直接定位具体状态。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言提交用例实现

/// 清理表单首尾空白、校验必填内容并把访客留言或面试邀约提交给仓储的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：
//   1. 实际效果：由 `injectable_generator` 在 `fl_app_client_cubit/lib/di/injection.config.dart` 中
//      自动注册为工厂依赖，构造时自动注入 `VisitorRepository` 单例，再供 `VisitorCubit` 注入使用；
//   2. 等效写法：`@Injectable()` 或手写 `getIt.registerFactory(() => SubmitVisitorInquiryUseCase(getIt()))`；
//   3. 选择原因：保持五个领域用例注册方式统一，新增或调整依赖时由生成器自动校验连线。
@injectable
class SubmitVisitorInquiryUseCase {
  /// 通过构造器注入访客数据仓储，方便 `get_it` 自动装配以及单元测试替换模拟仓储。
  const SubmitVisitorInquiryUseCase(
    // 访客留言与点赞数据仓储；运行期由 `getIt` 注入单例，测试期由测试代码传入模拟对象。
    this._visitorRepository,
  );

  /// 访客留言与点赞数据仓储实例（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）。
  final VisitorRepository _visitorRepository;

  /// 访客称呼为空或纯空白时返回给用户的中文校验提示文案（测试断言直接引用本常量）。
  static const String emptyVisitorNameFeedback = '请填写您的称呼后再提交留言。';

  /// 留言正文为空或纯空白时返回给用户的中文校验提示文案（测试断言直接引用本常量）。
  static const String emptyContentFeedback = '请填写留言或面试邀约内容后再提交。';

  /// 校验、清洗并提交一条访客留言或面试邀约。
  ///
  /// 【避坑提醒】不能只依赖 Flutter `Form` 组件做界面校验：在领域用例层再执行一遍非空与格式校验，
  /// 可以保证即使外部代码或自动化测试直接调用 `VisitorCubit.submitMessage(...)`，也不会把空白脏数据发往后端。
  Future<SubmitVisitorInquiryOutcome> call(
    // 原始访客表单提交请求对象；由 `PortfolioShellView` 表单收集并经 `VisitorCubit.submitMessage(...)` 传入。
    SubmitVisitorMessageRequest request,
  ) async {
    // 去掉访客称呼首尾空白，作为后续非空校验与实际落库的值。
    final trimmedName = request.visitorName.trim();
    // 若称呼为空，直接返回无效结果并附中文提示，跳过仓储网络调用。
    if (trimmedName.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(
        emptyVisitorNameFeedback,
      );
    }

    // 去掉留言正文首尾空白，检查用户是否填写了实际内容。
    final trimmedContent = request.content.trim();
    // 若正文为空，直接返回无效结果并附中文提示，不调用仓储。
    if (trimmedContent.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(emptyContentFeedback);
    }

    // 规范化留言类型枚举值：去空白并转大写后，只有 `'INTERVIEW_INVITE'` 保留为面试邀约，
    // 其他未知或空值统一安全回退为普通公开留言 `'GUESTBOOK'`（与后端校验枚举对齐）。
    final normalizedType =
        request.messageType.trim().toUpperCase() == 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    // 构造字段已清洗、类型已归一化的新请求对象，避免把首尾空格或纯空白可选字段传给后端。
    final cleanedRequest = SubmitVisitorMessageRequest(
      visitorName: trimmedName,
      company: _trimToNull(request.company),
      role: _trimToNull(request.role),
      contact: _trimToNull(request.contact),
      messageType: normalizedType,
      content: trimmedContent,
    );

    // 委托 `VisitorRepository` 发往后端 `POST /api/v1/visitor/messages`（后端离线时由仓储返回演示提交结果）。
    final result = await _visitorRepository.submitMessageDetailed(
      cleanedRequest,
    );
    // 用仓储提交结果组装成功结果对象返回给 `VisitorCubit`。
    return SubmitVisitorInquiryOutcome.submitted(result);
  }

  /// 去掉可选文本字段的首尾空白；若原值为 `null` 或去空白后为空字符串则统一返回 `null`。
  String? _trimToNull(
    // 来自 `SubmitVisitorMessageRequest` 的可选文本字段（`company`、`role` 或 `contact`）。
    String? value,
  ) {
    // 若 `value` 非空则去除首尾空白；若本身为 `null` 则保持 `null`。
    final trimmed = value?.trim();
    // 空引用或纯空白文本均规范为 `null`，防止数据库保存无意义的空串。
    if (trimmed == null || trimmed.isEmpty) return null;
    // 返回清洗后的有效非空文本。
    return trimmed;
  }
}
