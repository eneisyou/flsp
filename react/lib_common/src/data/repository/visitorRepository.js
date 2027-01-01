/**
 * 【文件定位】访客留言与项目点赞统计数据仓储（react/lib_common/src/data/repository/visitorRepository.js）
 *
 * - 所属层级：前端第 1 层 Data -> 仓储层（`data/repository/`），统筹远程 `client/` 与本地 `local/`。
 * - 【作用与原理】
 *   统一管理访客互动域（`/api/v1/visitor/**`）的全部读写与断网回退：
 *   1. `loadInitialData()`：浅拷贝本地统计基线后并发拉取留言墙与项目点赞统计并合并覆盖；
 *   2. `likeProject(slug, fallback)`：调用后端原子点赞接口，断网时保留用例层预计算的乐观计数；
 *   3. `submitMessageDetailed(request)`：提交访客留言/邀约至真实后端，断网时生成本地演示记录并明确提示未持久化。
 */

/** @import { JaxpApiClient } from '../client/jaxpApiClient.js' */
/** @import { ProjectLikeStatsDto, SubmitVisitorMessageRequest, VisitorMessageDto } from '../model/resumeModels.js' */
import { DEMO_INITIAL_PROJECT_STATS, DEMO_VISITOR_MESSAGES } from '../local/demoResumeData.js';

/**
 * 访客模块首屏初始化结果快照。
 *
 * @typedef {Object} VisitorInitialResult
 * @property {readonly VisitorMessageDto[]} messages - 已审核通过、可展示在留言墙上的只读留言列表。
 * @property {Readonly<Record<string, ProjectLikeStatsDto>>} projectStats - 以项目 `slug` 为键的点赞与浏览统计冻结字典。
 * @property {boolean} isDemoMode - 为 `true` 表示当前使用本地离线演示数据。
 */

/**
 * 访客提交留言或面试邀约的详细结果对象。
 *
 * @typedef {Object} VisitorSubmitResult
 * @property {VisitorMessageDto} message - 后端落库返回或本地演示构造的新留言记录。
 * @property {boolean} isDemoMode - `false` 表示已写入后端 PostgreSQL，`true` 表示仅在浏览器内存演示收录。
 * @property {string} feedbackMessage - 可直接展示给访客的中文确认反馈文案。
 */

/**
 * 访客留言墙与项目点赞统计数据仓储实现类。
 */
export class VisitorRepository {
  /**
   * 提交至真实后端成功后的统一中文反馈文案（E2E 测试通过该常量严格确认未误走离线降级）。
   *
   * @type {string}
   */
  static REMOTE_SUBMIT_FEEDBACK = '已成功提交至 svc_visitor，感谢你的留言与邀约！';

  /**
   * 后端离线时本地临时收录留言的中文反馈文案，明确告知用户数据未写入真实数据库。
   *
   * @type {string}
   */
  static DEMO_SUBMIT_FEEDBACK = '演示模式已收录你的留言（连接后端后将持久化至 PostgreSQL）';

  /**
   * 通过构造器注入远程 HTTP 客户端，方便双应用全局复用与单测替换。
   *
   * @param {JaxpApiClient} apiClient - 统一远程请求客户端实例。
   */
  constructor(apiClient) {
    /**
     * 远程 HTTP 客户端，用于调用 `/api/v1/visitor/**` 接口。
     *
     * @type {JaxpApiClient}
     */
    this._apiClient = apiClient;
  }

  /**
   * 并发拉取公开访客留言墙与项目点赞统计；断网时自动切回本地演示快照。
   *
   * @returns {Promise<VisitorInitialResult>} 包含留言列表、按 slug 索引的统计字典及演示状态标识。
   */
  async loadInitialData() {
    // 先浅拷贝本地基线对象，确保合并远端统计时不修改静态常量 DEMO_INITIAL_PROJECT_STATS。
    /** @type {Record<string, ProjectLikeStatsDto>} */
    const statsMap = { ...DEMO_INITIAL_PROJECT_STATS };
    try {
      const [messages, statsList] = await Promise.all([
        this._apiClient.fetchVisitorMessages(),
        this._apiClient.fetchProjectStats(),
      ]);
      // 用后端真实统计覆盖对应 slug，后端尚未建统计行的演示项目继续保留本地基数。
      for (const stat of statsList) {
        statsMap[stat.projectSlug] = stat;
      }
      return Object.freeze({
        messages: Object.freeze([...messages]),
        projectStats: Object.freeze(statsMap),
        isDemoMode: false,
      });
    } catch {
      return Object.freeze({
        messages: DEMO_VISITOR_MESSAGES,
        projectStats: Object.freeze(statsMap),
        isDemoMode: true,
      });
    }
  }

  /**
   * 向后端发送项目点赞加一请求；后端不可达时原样保留本地乐观计数，防止界面数字回弹闪烁。
   *
   * @param {string} slug - 被点赞项目的 URL 唯一标识。
   * @param {ProjectLikeStatsDto} fallback - 由 `ToggleProjectLikeUseCase` 预计算的本地乐观加一快照。
   * @returns {Promise<ProjectLikeStatsDto>} 后端最新统计对象，或离线兜底的乐观快照。
   */
  async likeProject(slug, fallback) {
    try {
      return await this._apiClient.likeProject(slug);
    } catch {
      return fallback;
    }
  }

  /**
   * 提交访客留言或面试邀约的简版入口，仅返回最终生成的 `VisitorMessageDto`。
   *
   * @param {SubmitVisitorMessageRequest} request - 经过校验清理的留言提交载荷。
   * @returns {Promise<VisitorMessageDto>} 新建的访客留言对象。
   */
  async submitMessage(request) {
    const result = await this.submitMessageDetailed(request);
    return result.message;
  }

  /**
   * 提交访客留言或面试邀约的完整入口，返回新留言记录、是否演示模式以及中文反馈文案。
   *
   * @param {SubmitVisitorMessageRequest} request - 由 `SubmitVisitorInquiryUseCase` 清理校验后的提交载荷。
   * @returns {Promise<VisitorSubmitResult>} 包含留言记录、演示标识与底部反馈提示语的结果对象。
   */
  async submitMessageDetailed(request) {
    try {
      // 优先请求后端 POST /api/v1/visitor/messages 真实持久化至 PostgreSQL 并触发异步 CloudEvent。
      const created = await this._apiClient.submitVisitorMessage(request);
      return Object.freeze({
        message: created,
        isDemoMode: false,
        feedbackMessage: VisitorRepository.REMOTE_SUBMIT_FEEDBACK,
      });
    } catch {
      // 后端离线时在浏览器内存构造带时间戳 ID 的展示记录，保持纯静态演示体验连贯。
      const now = new Date();
      /** @type {VisitorMessageDto} */
      const localMessage = Object.freeze({
        id: now.getTime(),
        visitorName: request.visitorName,
        company: request.company ?? null,
        role: request.role ?? null,
        contact: request.contact ?? null,
        messageType: request.messageType ?? 'GUESTBOOK',
        content: request.content,
        approved: true,
        createdAt: now.toISOString(),
      });
      return Object.freeze({
        message: localMessage,
        isDemoMode: true,
        feedbackMessage: VisitorRepository.DEMO_SUBMIT_FEEDBACK,
      });
    }
  }
}
