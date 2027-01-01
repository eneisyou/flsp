/**
 * 【文件定位】AI 数字分身两阶段提问业务用例（react/lib_common/src/domain/usecases/askDigitalTwin.js）
 *
 * - 所属层级：前端第 2 层 Domain -> 业务用例层（`domain/usecases/`），纯 JS 实现，零 UI 依赖。
 * - 【作用与原理】
 *   将一轮完整问答拆分为两个独立步骤，方便状态层先立刻把用户提问气泡渲染上屏并点亮 3D 人物思考光环，
 *   再异步等待后端 Spring AI（或本地离线关键词规则）返回 AI 回答气泡与下一轮推荐问题：
 *   1. `buildUserEntry(rawQuestion, options)`：去除空白并过滤纯空输入，产出用户侧 `TwinChatEntry`；
 *   2. `fetchAssistantTurn({ question, sessionId })`：调用 `TwinRepository.ask(...)` 并打包为 `TwinReplyTurn`。
 */

/** @import { TwinChatEntry, TwinRepository } from '../../data/repository/twinRepository.js' */
import { toAssistantChatEntry } from '../../data/repository/twinRepository.js';

/**
 * AI 数字分身单轮回答整理结果，包含可直接上屏的 AI 气泡、下一轮推荐追问、会话编号与演示标志。
 *
 * @typedef {Object} TwinReplyTurn
 * @property {TwinChatEntry} assistantEntry - 已转换好的 AI 侧聊天气泡对象（含正文与 `toolsUsed` 徽标）。
 * @property {readonly string[]} suggestedQuestions - 下一轮快捷追问列表。
 * @property {string} sessionId - 多轮对话持续携带的会话编号。
 * @property {boolean} isDemoMode - 为 `true` 表示走了后端降级或本地离线规则回复。
 */

/**
 * 负责构造用户气泡并请求 AI 数字分身回答的纯 JS 业务用例类。
 */
export class AskDigitalTwinUseCase {
  /**
   * 通过构造器注入数字分身仓储，便于状态层复用与单元测试替身注入。
   *
   * @param {TwinRepository} twinRepository - AI 数字分身数据仓储实例。
   */
  constructor(twinRepository) {
    /**
     * AI 数字分身数据仓储引用。
     *
     * @type {TwinRepository}
     */
    this._twinRepository = twinRepository;
  }

  /**
   * 第一阶段同步处理：清理输入首尾空白；若为空白返回 `null`，否则构造用户侧聊天气泡。
   *
   * @param {string} rawQuestion - 用户在输入框或推荐胶囊触发的原始提问文本。
   * @param {Object} [options={}] - 可选时间与 ID 参数（便于单元测试固定断言）。
   * @param {Date} [options.now] - 可选固定时间戳。
   * @returns {TwinChatEntry | null} 合法时返回用户侧 `TwinChatEntry`，空白输入返回 `null`。
   */
  buildUserEntry(rawQuestion, { now } = {}) {
    const trimmed = (rawQuestion ?? '').trim();
    if (trimmed.length === 0) {
      return null;
    }
    const ts = now ?? new Date();
    return Object.freeze({
      id: `u-${ts.getTime()}-${Math.floor(Math.random() * 1000)}`,
      isUser: true,
      content: trimmed,
      timestamp: ts.toISOString(),
      provider: null,
      toolsUsed: Object.freeze([]),
      isDegraded: false,
    });
  }

  /**
   * 第二阶段异步请求：向仓储发送清理后的提问与当前会话号，并将回复封装为 `TwinReplyTurn`。
   *
   * @param {Object} params - 请求参数。
   * @param {string} params.question - 第一阶段校验并去除首尾空白后的合法提问正文。
   * @param {string | null} [params.sessionId=null] - 当前多轮对话会话编号（首轮为 `null`）。
   * @returns {Promise<TwinReplyTurn>} 冻结后的 AI 单轮回答结果对象。
   */
  async fetchAssistantTurn({ question, sessionId = null }) {
    const replyResult = await this._twinRepository.ask({
      message: question,
      sessionId,
    });
    return Object.freeze({
      assistantEntry: toAssistantChatEntry(replyResult),
      suggestedQuestions: replyResult.suggestedQuestions,
      sessionId: replyResult.sessionId,
      isDemoMode: replyResult.isDemoMode,
    });
  }
}
