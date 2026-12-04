// =============================================================================
// 【文件定位】提交访客留言与面试邀约业务用例（fl_app_client_riverpod/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），纯 Dart 实现，不依赖界面组件。
// - 【作用与原理】
//   在真正调用仓储发网络请求之前，先统一执行表单输入清理与业务校验：
//   1. 去掉访客称呼 `visitorName`、留言正文 `content` 以及可选字段 `company`、`role`、`contact` 的首尾空白，
//      如果可选字段去掉空白后为空，则规整成 `null`；
//   2. 校验必填项：称呼为空或正文为空时，不发网络请求，直接返回带有明确中文提示的失败结果对象；
//   3. 规范化消息类型 `messageType`：仅识别 `'INTERVIEW_INVITE'`，其他任意值统一归类为 `'GUESTBOOK'`；
//   4. 校验通过后，把清理干净的请求对象交给 `VisitorRepository.submitMessageDetailed(...)` 完成提交。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     在 `fl_app_client_riverpod/lib/providers/data_providers.dart` 中，由 `@Riverpod(keepAlive: true)` 函数
//     `submitVisitorInquiryUseCase(Ref ref)` 通过 `ref.watch(visitorRepositoryProvider)` 取出常驻仓储单例并注入，
//     对外暴露为 `submitVisitorInquiryUseCaseProvider`。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/provider/visitor_provider.dart` 中的 `VisitorNotifier.submitMessage(...)`，
//     通过 `ref.read(submitVisitorInquiryUseCaseProvider)(request)` 触发；
//   * 下游依赖方：`VisitorRepository.submitMessageDetailed(...)`；
//   * 结果去向：返回的 `SubmitVisitorInquiryOutcome` 被 `VisitorNotifier` 写入状态，再由 `PortfolioShellPage`
//     中的 `ref.listen(visitorProvider, ...)` 弹出底部悬浮提示条。
// - 【数据流向】
//   页面表单提交原始 `SubmitVisitorMessageRequest`
//   ──▶ 本用例裁剪空白并校验称呼与正文是否为空
//   ──▶ 校验失败：直接返回 `SubmitVisitorInquiryOutcome.invalid(...)`（不触达网络层）
//   ──▶ 校验通过：规范化 `messageType` 并调用仓储提交，返回 `SubmitVisitorInquiryOutcome.submitted(...)`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart' show immutable;

// 【分区】访客留言提交结果不可变对象

/// 访客留言或面试邀约的用例执行结果，统一表达“表单校验未通过”与“已提交成功”两种情况。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：确保所有结果字段只读不可变。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 构造一个表示“输入校验未通过”的结果，不附带仓储提交记录，直接提供给页面展示中文错误提示。
  const SubmitVisitorInquiryOutcome.invalid(this.feedbackMessage)
    : isValid = false,
      submission = null;

  /// 构造一个表示“已提交给仓储处理完成”的结果，同时保存仓储返回的完整记录与提示文案。
  SubmitVisitorInquiryOutcome.submitted(VisitorSubmitResult result)
    : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示表单校验通过并已完成仓储提交；为 `false` 表示缺少必填字段已被本地拦下。
  final bool isValid;

  /// 校验通过后由 `VisitorRepository.submitMessageDetailed` 返回的完整结果；校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 无论成功还是失败，都可直接展示在底部 `SnackBar` 里的中文反馈文案。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，按三个字段的值判断结果是否相等，方便单测断言。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is SubmitVisitorInquiryOutcome &&
          runtimeType == other.runtimeType &&
          isValid == other.isValid &&
          submission == other.submission &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写基类 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(isValid, submission, feedbackMessage);

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，便于排查日志与测试断言失败原因。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言与邀约提交用例实现

/// 校验、清理并提交访客留言或面试邀约的纯 Dart 业务用例。
class SubmitVisitorInquiryUseCase {
  /// 通过构造器接收 `VisitorRepository`，由 Riverpod 依赖图或单元测试负责提供具体实例。
  const SubmitVisitorInquiryUseCase(this._visitorRepository);

  /// 访客互动数据仓储，负责把合法留言发往后端或在后端未连接时生成本地演示记录。
  final VisitorRepository _visitorRepository;

  /// 访客未填写称呼时返回的统一中文提示文案。
  static const String missingNameFeedback = '请填写您的称呼后再提交留言。';

  /// 访客未填写留言或邀约正文时返回的统一中文提示文案。
  static const String missingContentFeedback = '请填写留言或面试邀约内容后再提交。';

  /// 清理输入空白、校验必填字段并规范化消息类型，全部合格后再调用仓储提交。
  Future<SubmitVisitorInquiryOutcome> call(
    SubmitVisitorMessageRequest request,
  ) async {
    final trimmedName = request.visitorName.trim();
    if (trimmedName.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(missingNameFeedback);
    }

    final trimmedContent = request.content.trim();
    if (trimmedContent.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(missingContentFeedback);
    }

    // 仅识别面试邀约标识（忽略前后空白与大小写），其余情况统一归为普通公开留言。
    final normalizedMessageType =
        request.messageType.trim().toUpperCase() == 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    final cleanedRequest = SubmitVisitorMessageRequest(
      visitorName: trimmedName,
      company: _normalizeOptionalText(request.company),
      role: _normalizeOptionalText(request.role),
      contact: _normalizeOptionalText(request.contact),
      messageType: normalizedMessageType,
      content: trimmedContent,
    );

    final result = await _visitorRepository.submitMessageDetailed(
      cleanedRequest,
    );
    return SubmitVisitorInquiryOutcome.submitted(result);
  }

  /// 清理可选文本字段的首尾空白；如果原本为 `null` 或清理后变成空字符串，统一返回 `null`。
  String? _normalizeOptionalText(String? raw) {
    final trimmed = raw?.trim();
    if (trimmed == null || trimmed.isEmpty) {
      return null;
    }
    return trimmed;
  }
}
