/**
 * 【文件定位】Stage 2 无卡片悬浮 Résumé 纵向时间线叠层（react/lib_ui/src/components/ResumeTimelineOverlay.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> Stage 2 叠层组件（`components/`）。
 * - 【作用与原理】
 *   对齐 `doc/vision.md` 画板 2：在 3D 侧颜特写右侧 40% 区域无卡片盒体直接悬浮绘制斜体衬线标题「Résumé」
 *   与 `1px` 细纵向时间轴，并根据 `orbitProgress` 高亮当前正在浏览的履历里程碑圆点（暖日落橙 `#FB923C`）。
 */

/** @import { ExperienceDto } from '@eneisyou/jaxp-lib-common' */
import styles from './ResumeTimelineOverlay.module.css';

/**
 * Stage 2 无卡片悬浮履历时间线组件。
 *
 * @param {Object} props - 组件属性。
 * @param {readonly ExperienceDto[]} props.experiences - 已按 `displayOrder` 升序排列的履历数组。
 * @param {number} props.orbitProgress - Stage 2 归一化环绕进度（`0..1`）。
 * @param {number} props.visibility - 叠层整体透明度（`0..1`，小于等于 `0.01` 时直接跳过渲染节省开销）。
 * @returns {import('react').JSX.Element | null} 时间线叠层元素或 `null`。
 */
export function ResumeTimelineOverlay({ experiences, orbitProgress, visibility }) {
  if (visibility <= 0.01 || experiences.length === 0) {
    return null;
  }
  const activeIndex = Math.min(
    experiences.length - 1,
    Math.max(0, Math.floor(orbitProgress * experiences.length)),
  );

  return (
    <section className={styles.overlay} style={{ opacity: visibility }} aria-label="成长履历时间线">
      <div className={styles.inner}>
        <h2 className={styles.heading}>Résumé</h2>
        <div className={styles.timeline}>
          {experiences.map((item, idx) => {
            const isActive = idx === activeIndex;
            return (
              <article
                key={item.id}
                className={`${styles.milestone} ${isActive ? styles.active : styles.dimmed}`}
              >
                <span
                  className={`${styles.dot} ${isActive ? styles.dotActive : ''}`}
                  aria-hidden="true"
                />
                <div className={styles.period}>{item.period}</div>
                <h3 className={styles.org}>{item.organization}</h3>
                <div className={styles.role}>{item.role}</div>
                <ul className={styles.highlights}>
                  {item.highlights.map((line) => (
                    <li key={line}>{line}</li>
                  ))}
                </ul>
              </article>
            );
          })}
        </div>
      </div>
    </section>
  );
}
