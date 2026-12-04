// =============================================================================
// 【文件定位】访客留言与面试邀约提交用例（fl_app_client_bloc/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责留言提交前的输入清理、
//   必填项校验、消息类型规范化，以及调用访客数据仓储完成发送。
// - 【作用与原理】
//   不能只靠界面输入框的提示来拦住空提交：当测试或快捷入口直接向 `VisitorBloc` 发送表单请求时，
//   依然需要有一层稳定的业务规则兜底。本用例会先去掉称呼、正文和可选字段的首尾空格，检查称呼和正文
//   是否为空，把 `messageType` 统一整理成 `'INTERVIEW_INVITE'` 或 `'GUESTBOOK'`，只有校验通过才真正
//   调用 `VisitorRepository.submitMessageDetailed(...)`。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 在正式运行应用时，由 `lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository(FlspApiClient apiClient)`
//       创建并注册为 `get_it` 懒加载单例；
//     - 因为本类标注了 `@injectable`，运行 `dart run build_runner build` 后，`lib/di/injection.config.dart`
//       会自动把容器里的 `VisitorRepository` 注入本类，再把本类注入 `VisitorBloc`。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/bloc/visitor_bloc.dart` 中的 `VisitorBloc._onMessageSubmitted`；
//   * 下游依赖方：`da_pkg_common` 中的 `VisitorRepository.submitMessageDetailed(...)`。
// - 【数据流向】
//   `VisitorBloc` 收到 `VisitorEvent.messageSubmitted(request)`
//   ──▶ 调用 `SubmitVisitorInquiryUseCase(request)`
//   ──▶ 清理空白并校验称呼与正文：
//       * 校验失败：直接返回 `SubmitVisitorInquiryOutcome.invalid(提示语)`，不发网络请求；
//       * 校验通过：规范化消息类型后交给 `VisitorRepository.submitMessageDetailed(...)`，
//         并把仓储结果包装成 `SubmitVisitorInquiryOutcome.submitted(result)` 返回给 `VisitorBloc`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】留言提交用例结果不可变数据类

/// 访客留言提交用例的返回结果，清晰区分“前端校验未通过”与“已提交到仓储”两种情况。
// 【注解】@immutable（来自 `package:freezed_annotation` 导出的 `meta` 注解）：要求静态分析器
//   保证全部字段为只读 `final`，防止状态层在读取反馈文案或新留言时意外改动内容。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 创建一个校验未通过的返回结果：`isValid` 为 `false`，`submission` 为 `null`，并附带中文提示文案。
  const SubmitVisitorInquiryOutcome.invalid(this.feedbackMessage)
    : isValid = false,
      submission = null;

  /// 创建一个已经交给仓储处理完成的返回结果：`isValid` 为 `true`，并直接沿用仓储返回的中文回执文案。
  SubmitVisitorInquiryOutcome.submitted(VisitorSubmitResult result)
    : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示输入通过业务校验并已完成提交；为 `false` 表示被用例层拦下，没有发起提交。
  final bool isValid;

  /// 校验通过且提交成功后的仓储结果快照；校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 要通过底部提示条展示给访客的中文说明文字（包括校验错误提示和提交成功回执）。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.==`，按三个字段的值判断两个结果对象是否相等。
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

  // 【注解】@override（Dart 内置注解）：覆写基类 `Object.toString`，方便排查测试断言失败原因。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言提交用例实现类

/// 负责校验、整理并提交访客留言或面试邀约的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：告诉代码生成器把本类注册进 `get_it`，
//   由 `lib/di/injection.config.dart` 自动装配并注入给 `VisitorBloc`。
@injectable
class SubmitVisitorInquiryUseCase {
  /// 创建留言提交用例实例，通过构造器接收 `VisitorRepository`。
  const SubmitVisitorInquiryUseCase(this._visitorRepository);

  /// 访客留言与项目点赞数据仓储，负责调用后端写入接口或在断网时本地收录展示。
  final VisitorRepository _visitorRepository;

  /// 称呼为空时返回的统一校验提示文案。
  static const String missingVisitorNameMessage = '请填写您的称呼后再提交留言。';

  /// 留言正文为空时返回的统一校验提示文案。
  static const String missingContentMessage = '请填写留言或面试邀约内容后再提交。';

  /// 清理输入字段并校验必填项，校验通过后调用仓储提交并返回结构化结果。
  Future<SubmitVisitorInquiryOutcome> call(
    SubmitVisitorMessageRequest request,
  ) async {
    final trimmedVisitorName = request.visitorName.trim();
    if (trimmedVisitorName.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(
        missingVisitorNameMessage,
      );
    }

    final trimmedContent = request.content.trim();
    if (trimmedContent.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(missingContentMessage);
    }

    // 统一把消息类型整理为后端识别的两个标准枚举值之一，防止大小写不一致或意外空白。
    final normalizedType =
        request.messageType.trim().toUpperCase() == 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    final cleanedRequest = SubmitVisitorMessageRequest(
      visitorName: trimmedVisitorName,
      company: _normalizeOptionalText(request.company),
      role: _normalizeOptionalText(request.role),
      contact: _normalizeOptionalText(request.contact),
      messageType: normalizedType,
      content: trimmedContent,
    );

    final result = await _visitorRepository.submitMessageDetailed(
      cleanedRequest,
    );
    return SubmitVisitorInquiryOutcome.submitted(result);
  }

  /// 清理可选文本字段：去掉首尾空格，若结果为空字符串则统一转为 `null`，避免往后端传无意义的空白。
  String? _normalizeOptionalText(String? raw) {
    if (raw == null) return null;
    final trimmed = raw.trim();
    return trimmed.isEmpty ? null : trimmed;
  }
}
