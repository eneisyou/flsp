/**
 * 【文件定位】按分类筛选技能业务用例（react/lib_common/src/domain/usecases/filterSkillsByCategory.js）
 *
 * - 所属层级：前端第 2 层 Domain -> 业务用例层（`domain/usecases/`），纯计算规则，零外部依赖。
 * - 【作用与原理】
 *   统一封装「02 技术栈与架构」专栏的分类过滤与排序规则：
 *   当选中分类为 `null`、空字符串、纯空白或 `'全部'` 时保留全部技能；
 *   否则仅保留 `category` 与去空白后选中名精确相等的技能；
 *   最终一律在拷贝副本上按熟练度降序、名称忽略大小写升序排序并冻结返回。
 */

/** @import { SkillDto } from '../../data/model/resumeModels.js' */

/**
 * 根据选中分类筛选并排序技能列表的纯 JS 业务用例类。
 */
export class FilterSkillsByCategoryUseCase {
  /**
   * 过滤并确定性排序传入的技能列表（绝不修改原数组）。
   *
   * @param {Object} params - 筛选参数对象。
   * @param {readonly SkillDto[]} params.allSkills - 待筛选的全量技能数组。
   * @param {string | null} [params.selectedCategory=null] - 当前选中的技能分类名（为 `null`、空白或 `'全部'` 时不过滤）。
   * @returns {readonly SkillDto[]} 冻结后的筛选与排序结果数组。
   */
  execute({ allSkills, selectedCategory = null }) {
    // 清理分类名首尾可能夹带的空格，避免界面展示与匹配失配。
    const normalizedCategory = selectedCategory ? selectedCategory.trim() : '';
    const showAll = normalizedCategory.length === 0 || normalizedCategory === '全部';

    // 先过滤得到新数组，确保后续排序不会改动调用方持有的原始列表。
    const filtered = showAll
      ? [...allSkills]
      : allSkills.filter((skill) => skill.category === normalizedCategory);

    // 统一按熟练度降序排列；熟练度相同时按技能名忽略大小写升序排列。
    filtered.sort((a, b) => {
      const proficiencyDiff = b.proficiency - a.proficiency;
      if (proficiencyDiff !== 0) {
        return proficiencyDiff;
      }
      return a.name.toLowerCase().localeCompare(b.name.toLowerCase());
    });

    return Object.freeze(filtered);
  }
}
