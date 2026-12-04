// =============================================================================
// 【文件定位】访客留言与面试邀约提交用例（fl_app_client_cubit/lib/domain/usecases/submit_visitor_inquiry_use_case.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 Domain 层 -> 业务用例（domain/usecases/），负责提交前的数据清理、必填校验与类型归一化。
// - 【作用与原理】
//   在真正把表单发给后端或本地离线仓储之前，本用例先执行三步业务规则校验：
//   1. 清理称呼 `visitorName`、正文 `content` 以及可选字段 `company`/`role`/`contact` 的首尾空白，
//      把纯空白的可选字段整理成 `null`；
//   2. 拦截空的称呼或空的留言正文，直接返回 `SubmitVisitorInquiryOutcome.invalid(...)`，不发无意义的网络请求；
//   3. 将 `messageType` 统一规范成 `'INTERVIEW_INVITE'` 或 `'GUESTBOOK'`，再交给 `VisitorRepository.submitMessageDetailed(...)`。
// - 【依赖来源】
//   * 构造器参数 `_visitorRepository`（类型 `VisitorRepository` 定义于 `da_pkg_common/lib/src/repository/visitor_repository.dart`）：
//     - 具体实例由 `lib/di/injection.dart` 中的 `DataDependencyModule.visitorRepository(FlspApiClient)` 创建并注册为 `@lazySingleton`；
//     - 运行 `dart run build_runner build` 后，由 `lib/di/injection.config.dart` 自动注入本类构造器。
// - 【调用链路】
//   * 上游调用方：`lib/features/visitor/cubit/visitor_cubit.dart` 中的 `VisitorCubit.submitMessage(...)`；
//   * 下游依赖方：`da_pkg_common` 中的 `VisitorRepository.submitMessageDetailed(...)`；
//   * 返回结果：`SubmitVisitorInquiryOutcome`，告知 `VisitorCubit` 校验是否通过以及要弹出的中文提示语。
// - 【数据流向】
//   原始 `SubmitVisitorMessageRequest` ──▶ 去除首尾空白并校验必填项
//   ──▶ 不通过：直接返回 `SubmitVisitorInquiryOutcome.invalid(提示语)`
//   ──▶ 通过：规范化 `messageType` ──▶ 调用 `VisitorRepository.submitMessageDetailed`
//   ──▶ 返回 `SubmitVisitorInquiryOutcome.submitted(result)`。
// - 【对比学习】
//   与 `fl_app_client_bloc/lib/domain/usecases/submit_visitor_inquiry_use_case.dart` 规则完全一致，
//   即使将来新增命令行或桌面端表单入口，也无需再把这套校验代码重写一遍。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:freezed_annotation/freezed_annotation.dart';
import 'package:injectable/injectable.dart';

// 【分区】访客留言提交用例返回结果

/// 访客留言或面试邀约提交用例的结果对象，清楚区分“前置校验未通过”与“已提交到仓储”两种情形。
// 【注解】@immutable（由 `package:freezed_annotation` 导出的只读检查注解）：
//   保证结果对象的所有字段均为 `final`，在状态层读取期间不会被意外篡改。
@immutable
final class SubmitVisitorInquiryOutcome {
  /// 校验未通过时使用的构造器：标记 `isValid = false`、`submission = null` 并带上具体中文错误提示。
  const SubmitVisitorInquiryOutcome.invalid(this.feedbackMessage)
    : isValid = false,
      submission = null;

  /// 校验通过且已完成仓储提交时使用的构造器：保留完整提交结果，并沿用仓储返回的中文确认文案。
  SubmitVisitorInquiryOutcome.submitted(VisitorSubmitResult result)
    : isValid = true,
      submission = result,
      feedbackMessage = result.feedbackMessage;

  /// 为 `true` 表示表单字段校验通过并已成功送交仓储；为 `false` 表示在本地就被拦下。
  final bool isValid;

  /// 仓储返回的完整提交结果（含最终留言记录与离线标志）；前置校验失败时为 `null`。
  final VisitorSubmitResult? submission;

  /// 要展示给用户的中文反馈文案，无论校验失败还是提交成功都保证非空。
  final String feedbackMessage;

  // 【注解】@override（Dart 内置注解）：覆写 `Object.==`，按三个字段的实际值判断两次提交结果是否一致。
  @override
  bool operator ==(Object other) =>
      identical(this, other) ||
      other is SubmitVisitorInquiryOutcome &&
          runtimeType == other.runtimeType &&
          isValid == other.isValid &&
          submission == other.submission &&
          feedbackMessage == other.feedbackMessage;

  // 【注解】@override（Dart 内置注解）：与 `==` 配套覆写 `Object.hashCode`。
  @override
  int get hashCode => Object.hash(isValid, submission, feedbackMessage);

  // 【注解】@override（Dart 内置注解）：覆写 `Object.toString`，便于日志排查和单元测试输出。
  @override
  String toString() =>
      'SubmitVisitorInquiryOutcome(isValid: $isValid, '
      'submission: $submission, feedbackMessage: $feedbackMessage)';
}

// 【分区】访客留言提交用例实现

/// 清理表单空白、校验必填内容并把访客留言或面试邀约提交给仓储的业务用例。
// 【注解】@injectable（来自 `package:injectable`）：交由 `injectable_generator` 自动注册到 `get_it`，
//   并在构造时自动注入已注册的 `VisitorRepository` 单例。
@injectable
class SubmitVisitorInquiryUseCase {
  /// 通过构造器注入访客数据仓储，方便依赖容器统一管理和单元测试传入模拟仓储。
  const SubmitVisitorInquiryUseCase(this._visitorRepository);

  /// 访客留言与点赞数据仓储，由 `get_it` 容器自动注入。
  final VisitorRepository _visitorRepository;

  /// 称呼为空时返回给用户的中文校验提示。
  static const String emptyVisitorNameFeedback = '请填写您的称呼后再提交留言。';

  /// 留言正文为空时返回给用户的中文校验提示。
  static const String emptyContentFeedback = '请填写留言或面试邀约内容后再提交。';

  /// 校验并提交一条访客留言或面试邀约。
  ///
  /// 【避坑提醒】不要把所有表单校验只写在 Flutter `Form` 组件里：在用例层再守一道关口后，
  /// 即便未来有快捷按钮或脚本直接调用 `VisitorCubit.submitMessage(...)`，也不会把空白脏数据发到后端。
  Future<SubmitVisitorInquiryOutcome> call(
    SubmitVisitorMessageRequest request,
  ) async {
    final trimmedName = request.visitorName.trim();
    if (trimmedName.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(
        emptyVisitorNameFeedback,
      );
    }

    final trimmedContent = request.content.trim();
    if (trimmedContent.isEmpty) {
      return const SubmitVisitorInquiryOutcome.invalid(emptyContentFeedback);
    }

    final normalizedType =
        request.messageType.trim().toUpperCase() == 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    final cleanedRequest = SubmitVisitorMessageRequest(
      visitorName: trimmedName,
      company: _trimToNull(request.company),
      role: _trimToNull(request.role),
      contact: _trimToNull(request.contact),
      messageType: normalizedType,
      content: trimmedContent,
    );

    final result = await _visitorRepository.submitMessageDetailed(
      cleanedRequest,
    );
    return SubmitVisitorInquiryOutcome.submitted(result);
  }

  /// 去掉可选文本的首尾空白；如果去除后为空字符串则返回 `null`，避免向数据库写入无意义的空格。
  String? _trimToNull(String? value) {
    final trimmed = value?.trim();
    if (trimmed == null || trimmed.isEmpty) return null;
    return trimmed;
  }
}
