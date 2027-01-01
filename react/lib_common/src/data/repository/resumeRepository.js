/**
 * 【文件定位】简历与统计报表数据仓储（react/lib_common/src/data/repository/resumeRepository.js）
 *
 * - 所属层级：前端第 1 层 Data -> 仓储层（`data/repository/`），统筹远程 `client/` 与本地 `local/`。
 * - 【作用与原理】
 *   状态管理层和领域用例不直接写 `try/catch` 判断网络状态，而是统一调用本仓储并发拉取首屏简历包与统计报表；
 *   只要远端未启动、超时或任一接口异常，立即无缝切换到 `demoResumeData.js` 返回完整本地演示快照并附带中文提示语。
 * - 【调用链路】
 *   `LoadResumeOverviewUseCase.execute()` -> `ResumeRepository.loadResumeSnapshot()`
 *   -> 并发调用 `JaxpApiClient.fetchResumeBundle()` 与 `fetchResumeAnalytics()`（失败时回退 `DEMO_BUNDLE` / `DEMO_ANALYTICS`）。
 */

/** @import { JaxpApiClient } from '../client/jaxpApiClient.js' */
/** @import { ResumeAnalyticsDto, ResumeBundleDto } from '../model/resumeModels.js' */
import { DEMO_ANALYTICS, DEMO_BUNDLE } from '../local/demoResumeData.js';

/**
 * 首屏简历仓储加载结果快照，打包主简历数据、统计报表、演示模式标识与可选提示语。
 *
 * @typedef {Object} ResumeLoadResult
 * @property {ResumeBundleDto} bundle - 首屏名片、履历、技能与项目集合。
 * @property {ResumeAnalyticsDto} analytics - 技能分类统计与项目计数报表。
 * @property {boolean} isDemoMode - 为 `true` 表示后端不可达，当前返回的是本地离线演示数据。
 * @property {string | null} notice - 离线回退时附带的中文提示条文案（在线模式为 `null`）。
 */

/**
 * 简历与统计报表数据仓储实现类。
 */
export class ResumeRepository {
  /**
   * 后端不可达时向访客展示的统一中文提示文案（两个 React 客户端保持完全一致口径）。
   *
   * @type {string}
   */
  static DEMO_FALLBACK_NOTICE = '后端服务未连接，已自动切换至本地离线演示数据集';

  /**
   * 通过构造器注入远程 HTTP 客户端（不自行在内部 new），便于全局复用连接配置及单测打桩。
   *
   * @param {JaxpApiClient} apiClient - 统一远程请求客户端实例。
   */
  constructor(apiClient) {
    /**
     * 远程 HTTP 客户端，用于请求 `/api/v1/resume/**` 公开接口。
     *
     * @type {JaxpApiClient}
     */
    this._apiClient = apiClient;
  }

  /**
   * 并发拉取首屏简历主包与统计报表；任意远程请求失败时自动切回本地冻结演示快照。
   *
   * @returns {Promise<ResumeLoadResult>} 包含主包、报表、是否演示模式与提示文案的不可变结果对象。
   */
  async loadResumeSnapshot() {
    try {
      // 两个接口彼此独立，使用 Promise.all 并发请求可将首屏等待耗时缩短接近一半。
      const [bundle, analytics] = await Promise.all([
        this._apiClient.fetchResumeBundle(),
        this._apiClient.fetchResumeAnalytics(),
      ]);
      return Object.freeze({
        bundle,
        analytics,
        isDemoMode: false,
        notice: null,
      });
    } catch {
      // 捕获网络超时、连接拒绝或任意格式异常，零白屏回退到本地离线演示快照。
      return Object.freeze({
        bundle: DEMO_BUNDLE,
        analytics: DEMO_ANALYTICS,
        isDemoMode: true,
        notice: ResumeRepository.DEMO_FALLBACK_NOTICE,
      });
    }
  }
}
