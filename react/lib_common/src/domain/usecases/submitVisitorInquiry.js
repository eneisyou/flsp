/**
 * 【文件定位】提交访客留言与面试邀约业务用例（react/lib_common/src/domain/usecases/submitVisitorInquiry.js）
 *
 * - 所属层级：前端第 2 层 Domain -> 业务用例层（`domain/usecases/`），纯 JS 实现，零 UI 依赖。
 * - 【作用与原理】
 *   在真正发出网络请求之前统一完成输入清理与业务校验：
 *   1. 裁剪称呼、正文及可选字段前后空白，可选字段裁剪后为空时规整为 `null`；
 *   2. 必填项校验：称呼为空或正文为空时直接拦截并返回明确中文提示，绝不触达后端接口；
 *   3. 规范化消息类型：忽略大小写后仅识别 `'INTERVIEW_INVITE'`，其他取值一律归为 `'GUESTBOOK'`；
 *   4. 全部通过后再委托 `VisitorRepository.submitMessageDetailed(...)` 提交并透传结果与提示文案。
 */

/** @import { SubmitVisitorMessageRequest } from '../../data/model/resumeModels.js' */
/** @import { VisitorRepository, VisitorSubmitResult } from '../../data/repository/visitorRepository.js' */

/**
 * 访客留言或面试邀约用例执行结果对象，统一表达本地校验失败与已提交完成两种状态。
 *
 * @typedef {Object} SubmitVisitorInquiryOutcome
 * @property {boolean} isValid - 为 `true` 表示已通过校验并完成仓储提交；为 `false` 表示缺少必填项被本地拦下。
 * @property {VisitorSubmitResult | null} submission - 校验通过后由仓储返回的提交结果；失败时为 `null`。
 * @property {string} feedbackMessage - 无论成功或失败均可直接展示给访客的中文反馈文案。
 */

/**
 * 将可选文本裁剪首尾空白，若为空或未提供则统一规范化为 `null`。
 *
 * @param {string | null | undefined} raw - 原始可选文本字段。
 * @returns {string | null} 清理后的非空字符串或 `null`。
 */
function normalizeOptionalText(raw) {
  if (typeof raw !== 'string') {
    return null;
  }
  const trimmed = raw.trim();
  return trimmed.length > 0 ? trimmed : null;
}

/**
 * 校验、清理并提交访客留言或面试邀约的纯 JS 业务用例类。
 */
export class SubmitVisitorInquiryUseCase {
  /**
   * 访客未填写称呼时返回的统一中文校验提示文案。
   *
   * @type {string}
   */
  static MISSING_NAME_FEEDBACK = '请填写您的称呼后再提交留言。';

  /**
   * 访客未填写留言正文时返回的统一中文校验提示文案。
   *
   * @type {string}
   */
  static MISSING_CONTENT_FEEDBACK = '请填写留言或面试邀约内容后再提交。';

  /**
   * 通过构造器注入访客仓储，便于共享复用及单元测试替身注入。
   *
   * @param {VisitorRepository} visitorRepository - 访客互动数据仓储实例。
   */
  constructor(visitorRepository) {
    /**
     * 访客互动数据仓储引用。
     *
     * @type {VisitorRepository}
     */
    this._visitorRepository = visitorRepository;
  }

  /**
   * 清理并校验访客提交请求，全部合法后调用仓储持久化或离线演示收录。
   *
   * @param {SubmitVisitorMessageRequest} request - 表单或调用方传入的原始留言请求对象。
   * @returns {Promise<SubmitVisitorInquiryOutcome>} 冻结后的用例执行结果对象。
   */
  async execute(request) {
    const trimmedName = (request.visitorName ?? '').trim();
    if (trimmedName.length === 0) {
      return Object.freeze({
        isValid: false,
        submission: null,
        feedbackMessage: SubmitVisitorInquiryUseCase.MISSING_NAME_FEEDBACK,
      });
    }

    const trimmedContent = (request.content ?? '').trim();
    if (trimmedContent.length === 0) {
      return Object.freeze({
        isValid: false,
        submission: null,
        feedbackMessage: SubmitVisitorInquiryUseCase.MISSING_CONTENT_FEEDBACK,
      });
    }

    // 仅识别面试邀约标识（忽略大小写与前后空白），其余取值一律规整为公开留言 'GUESTBOOK'。
    const normalizedType =
      (request.messageType ?? '').trim().toUpperCase() === 'INTERVIEW_INVITE'
        ? 'INTERVIEW_INVITE'
        : 'GUESTBOOK';

    /** @type {SubmitVisitorMessageRequest} */
    const cleanedRequest = Object.freeze({
      visitorName: trimmedName,
      company: normalizeOptionalText(request.company),
      role: normalizeOptionalText(request.role),
      contact: normalizeOptionalText(request.contact),
      messageType: normalizedType,
      content: trimmedContent,
    });

    const submission = await this._visitorRepository.submitMessageDetailed(cleanedRequest);
    return Object.freeze({
      isValid: true,
      submission,
      feedbackMessage: submission.feedbackMessage,
    });
  }
}
