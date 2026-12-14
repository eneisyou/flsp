// =============================================================================
// 【文件定位】提交访客留言与面试邀约业务用例（fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，零界面组件依赖。
// - 【作用与原理】
//   在真正调用仓储发网络请求之前，统一执行输入清理与业务规则校验：
//   1. 裁剪访客称呼 `visitorName`、留言正文 `content` 及可选字段 `company`、`role`、`contact` 的前后空白，
//      可选字段裁剪后为空时统一转为 `null`；
//   2. 校验必填项：称呼为空或正文为空时直接拦截，返回带明确中文提示语的 `SubmitVisitorInquiryOutcome.invalid`，绝不触达网络层；
//   3. 规范化消息类型 `messageType`：忽略大小写与空白后仅识别 `'INTERVIEW_INVITE'`，其他任意值一律归为 `'GUESTBOOK'`；
//   4. 全部合格后把清理干净的请求对象委托给 `VisitorRepository.submitMessageDetailed(...)` 完成提交。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`），
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中由 `submitVisitorInquiryUseCase(Ref ref)` 注入并缓存；
//   * 上游调用方：`fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart` 中的 `VisitorNotifier.submitMessage(...)`；
//   * 单测覆盖：`fl_app_client_riverpod/test/usecases_test.dart` 与 `fl_app_client_riverpod/test/riverpod_suite_test.dart`。
// - 【数据流向】
//   原始 `SubmitVisitorMessageRequest` ──▶ 清理空白与必填校验
//   ──▶ 失败则返回 `SubmitVisitorInquiryOutcome.invalid(...)`（不发网络请求）
//   ──▶ 通过则规范化 `messageType` ──▶ `VisitorRepository.submitMessageDetailed(...)` ──▶ `SubmitVisitorInquiryOutcome.submitted(...)`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorRepository`、`SubmitVisitorMessageRequest` 与 `VisitorSubmitResult`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 仅按需导入 `@immutable` 元数据注解（由 `package:freezed_annotation` 转发自 `package:meta`）。
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】访客留言提交结果不可变对象

/// 访客留言或面试邀约的用例执行结果，统一表达「表单校验未通过」与「已交由仓储提交完成」两种结果。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：要求静态分析器校验全部实例字段为 `final` 只读；
// Dart 中无替代注解，配合 `final class` 防止结果对象在传递过程中被修改。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 构造一个「输入校验未通过」的结果，不附带仓储提交记录，仅携带展示给用户的中文错误提示。
  const SubmitVisitorInquiryOutcome.invalid(
    // 展示给访客的中文校验失败原因（来自 `missingNameFeedback` 或 `missingContentFeedback`）。
    this.feedbackMessage,
  ) : isValid = false,
      submission = null;

  /// 构造一个「已通过校验并由仓储提交完成」的结果，保留完整提交记录并直接复用仓储产出的提示文案。
  SubmitVisitorInquiryOutcome.submitted(
    // 仓储层 `VisitorRepository.submitMessageDetailed(...)` 返回的提交结果对象（含新留言记录与是否离线演示标志）。
    VisitorSubmitResult result,
  ) : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示表单校验通过并已完成仓储提交；为 `false` 表示缺少必填字段已被本地拦下。
  final bool isValid;

  /// 校验通过后由 `VisitorRepository.submitMessageDetailed` 返回的完整结果；校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 无论成功还是失败，都可直接展示在底部 `SnackBar` 里的中文反馈文案。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置常量注解）：覆写基类 `Object.==`，按三个字段的值判断结果是否相等，方便单测断言；无等效替代注解。
  @override
  bool operator ==(
    // 待比较的另一个对象，由运行期或测试 `expect` 传入。
    Object other,
  ) =>
      identical(this, other) ||
      other is SubmitVisitorInquiryOutcome &&
          runtimeType == other.runtimeType &&
          isValid == other.isValid &&
          submission == other.submission &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写基类 `Object.hashCode`；无等效替代注解。
  @override
  int get hashCode => Object.hash(isValid, submission, feedbackMessage);

  // 【注解】@override（Dart 内置常量注解）：覆写基类 `Object.toString`，便于排查日志与测试断言失败原因；无等效替代注解。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言与邀约提交用例实现

/// 校验、清理并提交访客留言或面试邀约的纯 Dart 业务用例。
class SubmitVisitorInquiryUseCase {
  /// 通过构造器接收 `VisitorRepository`，由 `data_providers.dart` 或单元测试提供具体实现。
  const SubmitVisitorInquiryUseCase(
    // 访客互动数据仓储实例，来自 `data_providers.dart` 的 `ref.watch(visitorRepositoryProvider)` 或单测 Mock。
    this._visitorRepository,
  );

  /// 访客互动数据仓储，负责把合法留言发往后端或在断网时生成本地演示记录。
  final VisitorRepository _visitorRepository;

  /// 访客未填写称呼时返回的统一中文提示文案。
  static const String missingNameFeedback = '请填写您的称呼后再提交留言。';

  /// 访客未填写留言或邀约正文时返回的统一中文提示文案。
  static const String missingContentFeedback = '请填写留言或面试邀约内容后再提交。';

  /// 清理输入空白、校验必填字段并规范化消息类型，全部合格后再调用仓储提交。
  Future<SubmitVisitorInquiryOutcome> call(
    // 表单或外部调用传入的原始访客留言请求对象（可能包含前后空白或大小写不统一的消息类型）。
    SubmitVisitorMessageRequest request,
  ) async {
    // 校验访客称呼非空：空白输入直接返回失败结果，绝不触发网络请求。
    final trimmedName = request.visitorName.trim();
    if (trimmedName.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(missingNameFeedback);
    }

    // 校验留言正文非空：空白输入直接返回失败结果。
    final trimmedContent = request.content.trim();
    if (trimmedContent.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(missingContentFeedback);
    }

    // 仅识别面试邀约标识（忽略前后空白与大小写），其余所有取值统一规范为公开留言 `'GUESTBOOK'`。
    final normalizedMessageType =
        request.messageType.trim().toUpperCase() == 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    // 组装所有字段都已清理干净的请求对象，把空可选文本统一规整为 `null`。
    final cleanedRequest = SubmitVisitorMessageRequest(
      visitorName: trimmedName,
      company: _normalizeOptionalText(request.company),
      role: _normalizeOptionalText(request.role),
      contact: _normalizeOptionalText(request.contact),
      messageType: normalizedMessageType,
      content: trimmedContent,
    );

    // 交由访客仓储向后端提交（断网时由仓储自动转为演示收录），包装为成功结果对象返回。
    final result = await _visitorRepository.submitMessageDetailed(
      cleanedRequest,
    );
    return SubmitVisitorInquiryOutcome.submitted(result);
  }

  /// 清理可选文本字段的首尾空白；若原本为 `null` 或清理后为空字符串，统一返回 `null`。
  String? _normalizeOptionalText(
    // 原始可选文本（来自 `request.company`、`request.role` 或 `request.contact`）。
    String? raw,
  ) {
    final trimmed = raw?.trim();
    if (trimmed == null || trimmed.isEmpty) {
      return null;
    }
    return trimmed;
  }
}
