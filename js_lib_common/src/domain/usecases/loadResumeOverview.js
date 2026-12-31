/**
 * 【文件定位】首屏简历总览加载业务用例（js_lib_common/src/domain/usecases/loadResumeOverview.js）
 *
 * - 所属层级：前端第 2 层 Domain -> 业务用例层（`domain/usecases/`），纯 JS 实现，零 UI 框架依赖。
 * - 【作用与原理】
 *   数据仓储 `ResumeRepository` 只负责把原始简历包和统计报表从后端或离线演示源拉回来，不掺杂前端展示排序规则。
 *   本用例在收到仓储快照后统一执行 3 项确定性业务加工：
 *   1. 将技能列表副本按熟练度降序排列，熟练度相同时按技能名称忽略大小写升序排列；
 *   2. 将成长履历列表副本按 `displayOrder` 升序排列，确保 Stage 2 时间线顺序不依赖后端返回顺序；
 *   3. 从排好序的技能列表提取去重后的分类名，并在首位固定插入 `'全部'` 供筛选胶囊条渲染。
 * - 【对比学习】
 *   迁移前在 Flutter 中因为 `@injectable` / `@Riverpod` 注解耦合，5 个用例不得不在 3 个应用里各复制一份；
 *   在纯 JS 中零框架注解，全部下沉到 `js_lib_common`，两个 React 客户端 100% 共享同一份业务规则实现。
 */

/** @import { ResumeAnalyticsDto, ResumeBundleDto } from '../../data/model/resumeModels.js' */
/** @import { ResumeRepository } from '../../data/repository/resumeRepository.js' */

/**
 * 首屏简历总览加工结果对象（已排序且全部集合已冻结只读）。
 *
 * @typedef {Object} ResumeOverviewResult
 * @property {ResumeBundleDto} bundle - 技能与履历已按展示规则排序并冻结的简历主包。
 * @property {ResumeAnalyticsDto} analytics - 技能分类聚合与项目总数报表。
 * @property {readonly string[]} skillCategories - 以 `'全部'` 开头的去重技能分类名称只读数组。
 * @property {boolean} isDemoMode - 是否处于本地离线演示模式。
 * @property {string | null} notice - 切入离线演示模式时的中文提示语（在线时为 `null`）。
 */

/**
 * 加载并整理首屏简历总览数据的纯 JS 业务用例类。
 */
export class LoadResumeOverviewUseCase {
  /**
   * 通过构造器接收简历仓储，不自行在内部实例化，便于上层依赖注入和单元测试打桩。
   *
   * @param {ResumeRepository} resumeRepository - 简历与统计报表数据仓储实例。
   */
  constructor(resumeRepository) {
    /**
     * 简历与统计报表数据仓储引用。
     *
     * @type {ResumeRepository}
     */
    this._resumeRepository = resumeRepository;
  }

  /**
   * 执行首屏简历加载并输出排好序、带分类清单的 `ResumeOverviewResult`。
   *
   * @returns {Promise<ResumeOverviewResult>} 冻结不可变的首屏简历总览结果对象。
   */
  async execute() {
    // 委托仓储并发拉取远端简历主包与统计报表（断网时由仓储内部自动回退本地演示数据）。
    const loadResult = await this._resumeRepository.loadResumeSnapshot();

    // 必须先拷贝再排序，绝不能直接对仓储返回的冻结只读数组调用 .sort()，否则会抛出 TypeError。
    const sortedSkills = [...loadResult.bundle.skills].sort((a, b) => {
      const proficiencyDiff = b.proficiency - a.proficiency;
      if (proficiencyDiff !== 0) {
        return proficiencyDiff;
      }
      return a.name.toLowerCase().localeCompare(b.name.toLowerCase());
    });

    // 拷贝履历数组并按 displayOrder 从小到大排序，保证 Stage 2 时间线顺序确定。
    const sortedExperiences = [...loadResult.bundle.experiences].sort(
      (a, b) => a.displayOrder - b.displayOrder,
    );

    // 固定以 '全部' 为首项，按排好序的技能首次出现顺序收集不重复的分类名。
    /** @type {Set<string>} */
    const seenCategories = new Set();
    /** @type {string[]} */
    const skillCategories = ['全部'];
    for (const skill of sortedSkills) {
      if (!seenCategories.has(skill.category)) {
        seenCategories.add(skill.category);
        skillCategories.push(skill.category);
      }
    }

    return Object.freeze({
      bundle: Object.freeze({
        ...loadResult.bundle,
        skills: Object.freeze(sortedSkills),
        experiences: Object.freeze(sortedExperiences),
      }),
      analytics: loadResult.analytics,
      skillCategories: Object.freeze(skillCategories),
      isDemoMode: loadResult.isDemoMode,
      notice: loadResult.notice,
    });
  }
}
