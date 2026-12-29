// =============================================================================
// 【文件定位】访客留言与面试邀约提交用例（fl_app_client_bloc/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（`domain/usecases/`），纯 Dart 实现，负责留言提交前的数据清理、
//   必填项校验、消息类型规范化及调用访客仓储执行提交。
// - 【作用与原理】
//   不把输入校验完全寄托在界面 `TextFormField` 上：即使测试或其他入口直接向 `VisitorBloc` 派发
//   `VisitorEvent.messageSubmitted`，本用例也会先裁剪首尾空格、拦下空称呼与空正文、把空可选字段规整为 `null`、
//   把 `messageType` 规范为 `'INTERVIEW_INVITE'` 或 `'GUESTBOOK'`，全部通过后再委托 `VisitorRepository.submitMessageDetailed(...)`。
// - 【依赖来源与调用链路】
//   * 构造器依赖：`VisitorRepository`（定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`），
//     由 `fl_app_client_bloc/lib/di/injection.dart` 注册为 `@lazySingleton` 并经 `injection.config.dart` 自动注入本类；
//   * 上游调用方：`fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart` 中的 `VisitorBloc._onMessageSubmitted`；
//   * 单测覆盖：`fl_app_client_bloc/test/usecases_test.dart` 与 `fl_app_client_bloc/test/bloc_suite_test.dart`。
// - 【数据流向】
//   `VisitorBloc` 收到 `VisitorEvent.messageSubmitted(request)` ──▶ 调用本用例 `call(request)`
//   ──▶ 校验失败返回 `SubmitVisitorInquiryOutcome.invalid(...)`（零网络调用）
//   ──▶ 校验通过规范化字段并提交仓储，返回 `SubmitVisitorInquiryOutcome.submitted(result)`。
// =============================================================================

// 引入纯 Dart 共享数据层，获取 `VisitorRepository`、`SubmitVisitorMessageRequest` 与 `VisitorSubmitResult`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Freezed 注解库以使用其转发的 `@immutable` 注解。
import 'package:freezed_annotation/freezed_annotation.dart';
// 引入依赖注入注解库，使用 `@injectable` 注册用例工厂。
import 'package:injectable/injectable.dart';

// 【分区】留言提交用例结果不可变数据类

/// 访客留言提交用例的返回结果，明确区分「本地校验未通过」与「已交由仓储提交完成」两种情况。
// 【注解】@immutable（由 `package:freezed_annotation` 转发自 `package:meta`）：强制静态分析器检查全部字段为 `final` 只读；
// Dart 中无替代注解，配合 `final class` 防止结果快照被修改。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 构造一个校验未通过的返回结果：`isValid` 固定为 `false`，`submission` 为 `null`，仅携带中文提示语。
  const SubmitVisitorInquiryOutcome.invalid(
    // 展示给访客的中文校验失败提示（来自 `missingVisitorNameMessage` 或 `missingContentMessage`）。
    this.feedbackMessage,
  ) : isValid = false,
      submission = null;

  /// 构造一个已交由仓储提交完成的返回结果：`isValid` 固定为 `true`，直接沿用仓储返回的中文回执文案。
  SubmitVisitorInquiryOutcome.submitted(
    // 仓储 `VisitorRepository.submitMessageDetailed(...)` 返回的提交结果快照。
    VisitorSubmitResult result,
  ) : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示输入通过业务校验并已完成提交；为 `false` 表示被用例层拦下，未发起网络请求。
  final bool isValid;

  /// 校验通过且提交成功后的仓储结果快照；校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 要通过底部提示条展示给访客的中文说明文字（包含校验失败提醒和提交成功回执）。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.==`，按三个字段的值判断两个结果对象是否相等；无等效替代注解。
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

  // 【注解】@override（Dart 内置常量注解）：与 `==` 配套覆写 `Object.hashCode`；无等效替代注解。
  @override
  int get hashCode => Object.hash(isValid, submission, feedbackMessage);

  // 【注解】@override（Dart 内置常量注解）：覆写 `Object.toString`，方便排查测试断言失败原因；无等效替代注解。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言提交用例实现类

/// 负责校验、整理并提交访客留言或面试邀约的纯 Dart 业务用例。
// 【注解】@injectable（来自 `package:injectable`）：注册为工厂依赖（等效于 `@Injectable()`），
// 由 `lib/di/injection.config.dart` 自动取出 `VisitorRepository` 单例构造本类并注入 `VisitorBloc`。
@injectable
class SubmitVisitorInquiryUseCase {
  /// 创建留言提交用例实例，通过构造器接收 `VisitorRepository`。
  const SubmitVisitorInquiryUseCase(
    // 访客互动数据仓储实例，生产环境由 `get_it` 注入 `DataDependencyModule.visitorRepository`，测试环境由 Mock 传入。
    this._visitorRepository,
  );

  /// 访客留言与项目点赞数据仓储，负责调用后端写入接口或在断网时本地收录展示。
  final VisitorRepository _visitorRepository;

  /// 称呼为空时返回的统一校验提示文案。
  static const String missingVisitorNameMessage = '请填写您的称呼后再提交留言。';

  /// 留言正文为空时返回的统一校验提示文案。
  static const String missingContentMessage = '请填写留言或面试邀约内容后再提交。';

  /// 清理输入字段并校验必填项，全部通过后调用仓储提交并返回结构化结果。
  Future<SubmitVisitorInquiryOutcome> call(
    // 由 `VisitorBloc._onMessageSubmitted` 传入的原始提交请求对象。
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

    // 统一把消息类型规整为后端访客表识别的两个标准枚举值之一（`'INTERVIEW_INVITE'` 或 `'GUESTBOOK'`）。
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

  /// 清理可选文本字段：去掉首尾空格，若结果为空字符串则统一转为 `null`，避免向后端传无意义空白。
  String? _normalizeOptionalText(
    // 原始可选文本字段值（来自 `request.company`、`request.role` 或 `request.contact`）。
    String? raw,
  ) {
    if (raw == null) return null;
    final trimmed = raw.trim();
    return trimmed.isEmpty ? null : trimmed;
  }
}
