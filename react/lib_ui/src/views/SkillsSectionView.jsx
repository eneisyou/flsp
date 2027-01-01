/**
 * 【文件定位】02 技术栈与架构专栏纯展示视图（react/lib_ui/src/views/SkillsSectionView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 业务纯展示视图（`views/`）。
 * - 【作用与原理】
 *   顶部展示后端聚合统计摘要条（技能总数、项目总数、精选项目数），中间提供分类筛选胶囊
 *   （点击交由外层状态层通过 `FilterSkillsByCategoryUseCase` 重新计算），下方绘制带青橙渐变进度条的技能清单。
 */

/** @import { ResumeAnalyticsDto, SkillDto } from '@eneisyou/jaxp-lib-common' */
import { EditorialColumn } from '../components/EditorialColumn.jsx';
import { GlassCard } from '../components/GlassCard.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './Sections.module.css';

/**
 * 02 技术栈与架构专栏纯展示视图组件。
 *
 * @param {Object} props - 组件属性。
 * @param {readonly SkillDto[]} props.skills - 已筛选并排好序的技能列表。
 * @param {readonly string[]} props.categories - 以 `'全部'` 开头的去重分类列表。
 * @param {ResumeAnalyticsDto | null} [props.analytics=null] - 可选后端统计报表对象。
 * @param {string | null} [props.selectedCategory=null] - 当前选中的分类过滤值（`null` 或 `'全部'` 表示全选）。
 * @param {(category: string | null) => void} props.onCategorySelected - 点击分类筛选胶囊时的回调。
 * @param {boolean} [props.showRightDivider=true] - 桌面端是否绘制右侧分隔线。
 * @returns {import('react').JSX.Element} 02 技术栈与架构专栏 JSX 元素。
 */
export function SkillsSectionView({
  skills,
  categories,
  analytics = null,
  selectedCategory = null,
  onCategorySelected,
  showRightDivider = true,
}) {
  // 统一把空值或 '全部' 归一化为 '全部' 按钮高亮态，避免与后端空筛选条件语义混淆。
  const activeKey = selectedCategory && selectedCategory !== '全部' ? selectedCategory : '全部';

  return (
    <EditorialColumn
      indexLabel="02"
      title="技术栈与架构"
      subtitle="Java 25 / Spring Boot 4 · React 19 / Vite+ · Cloud & AI"
      showRightDivider={showRightDivider}
    >
      {analytics ? (
        <div className={styles.statsBar}>
          <GlassCard className={styles.statMini}>
            <span className={styles.statValue}>{analytics.totalSkills}</span>
            <span className={styles.statLabel}>技能条目</span>
          </GlassCard>
          <GlassCard className={styles.statMini}>
            <span className={styles.statValue}>{analytics.totalProjects}</span>
            <span className={styles.statLabel}>作品项目</span>
          </GlassCard>
          <GlassCard className={styles.statMini}>
            <span className={styles.statValue}>{analytics.highlightedProjects}</span>
            <span className={styles.statLabel}>首页精选</span>
          </GlassCard>
        </div>
      ) : null}

      <div className={styles.chipRow} role="group" aria-label="技能分类筛选">
        {categories.map((cat) => {
          const isAll = cat === '全部';
          const isActive = activeKey === cat;
          return (
            <button
              key={cat}
              type="button"
              className={`${styles.filterChip} ${isActive ? styles.filterChipActive : ''}`}
              data-testid={
                isAll ? JAXP_TEST_IDS.skillFilterAll : JAXP_TEST_IDS.skillFilterCategory(cat)
              }
              aria-pressed={isActive}
              onClick={() => onCategorySelected(isAll ? null : cat)}
            >
              {cat}
            </button>
          );
        })}
      </div>

      <div className={styles.stackList}>
        {skills.map((skill) => (
          <GlassCard key={skill.id} className={styles.skillCard}>
            <div data-testid={JAXP_TEST_IDS.skillItem(skill.name)}>
              <div className={styles.skillHeader}>
                <span className={styles.skillName}>{skill.name}</span>
                <span className={styles.skillPct}>{skill.proficiency}%</span>
              </div>
              <div className={styles.progressTrack}>
                <div
                  className={styles.progressFill}
                  style={{ width: `${Math.max(0, Math.min(100, skill.proficiency))}%` }}
                />
              </div>
              <p className={styles.skillSummary}>{skill.summary}</p>
            </div>
          </GlassCard>
        ))}
      </div>
    </EditorialColumn>
  );
}
