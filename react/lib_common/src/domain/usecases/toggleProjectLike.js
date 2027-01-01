/**
 * 【文件定位】项目两阶段乐观点赞业务用例（react/lib_common/src/domain/usecases/toggleProjectLike.js）
 *
 * - 所属层级：前端第 2 层 Domain -> 业务用例层（`domain/usecases/`），纯 JS 实现，零 UI 依赖。
 * - 【作用与原理】
 *   将「用户点下点赞后立刻让计数加一」和「后台异步请求后端原子加一接口对齐真实数字」拆成两步：
 *   1. `buildOptimisticStats({ slug, currentStats })`：同步生成点赞数 +1 的冻结新快照（尚无记录时从 0 起步）；
 *   2. `syncWithServer({ slug, optimisticStats })`：委托 `VisitorRepository.likeProject(...)` 发往后端，
 *      若后端离线则由仓储原样返回 `optimisticStats`，确保界面数字不会回退闪烁。
 */

/** @import { ProjectLikeStatsDto } from '../../data/model/resumeModels.js' */
/** @import { VisitorRepository } from '../../data/repository/visitorRepository.js' */

/**
 * 负责两阶段乐观点赞计算与后端同步的纯 JS 业务用例类。
 */
export class ToggleProjectLikeUseCase {
  /**
   * 通过构造器注入访客仓储，便于两个 React 客户端共享及单测替换。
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
   * 第一阶段同步计算：取出目标项目当前统计（不存在则默认 0 赞 0 浏览），返回点赞数加一的不可变新快照。
   *
   * @param {Object} params - 乐观点赞计算参数。
   * @param {string} params.slug - 目标项目路由标识（例如 `'jaxp-monorepo'`）。
   * @param {Readonly<Record<string, ProjectLikeStatsDto>>} params.currentStats - 当前状态层持有的项目统计映射表。
   * @returns {ProjectLikeStatsDto} 点赞数加一后的冻结新统计对象。
   */
  buildOptimisticStats({ slug, currentStats }) {
    const baseStats = currentStats[slug] ?? {
      projectSlug: slug,
      likeCount: 0,
      viewCount: 0,
    };
    return Object.freeze({
      projectSlug: baseStats.projectSlug,
      likeCount: baseStats.likeCount + 1,
      viewCount: baseStats.viewCount,
    });
  }

  /**
   * 第二阶段异步同步：向后端发送原子点赞请求，网络失败时保留第一阶段算出的乐观快照。
   *
   * @param {Object} params - 后端同步参数。
   * @param {string} params.slug - 目标项目路由标识。
   * @param {ProjectLikeStatsDto} params.optimisticStats - 第一阶段预计算的本地乐观快照，兼作离线兜底值。
   * @returns {Promise<ProjectLikeStatsDto>} 后端最新统计对象，或离线兜底的乐观快照。
   */
  async syncWithServer({ slug, optimisticStats }) {
    return this._visitorRepository.likeProject(slug, optimisticStats);
  }
}
