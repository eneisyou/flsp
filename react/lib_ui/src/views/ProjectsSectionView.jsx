/**
 * 【文件定位】01 精选项目专栏纯展示视图（react/lib_ui/src/views/ProjectsSectionView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 业务纯展示视图（`views/`）。
 * - 【作用与原理】
 *   对齐 `doc/vision.md` 画板 3：顶部渲染当前悬停或首个精选项目的预览横幅，下方渲染带 `1px` 细线的交互项目行列表，
 *   每行末尾提供独立的乐观点赞胶囊按钮（点击调用 `stopPropagation` 防止误触发打开项目详情）。
 */

/** @import { ProjectDto, ProjectLikeStatsDto } from '@eneisyou/jaxp-lib-common' */
import { useState } from 'react';
import { EditorialColumn } from '../components/EditorialColumn.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './Sections.module.css';

/**
 * 01 精选项目专栏纯展示视图组件。
 *
 * @param {Object} props - 组件属性。
 * @param {readonly ProjectDto[]} props.projects - 待展示的项目作品数组。
 * @param {Readonly<Record<string, ProjectLikeStatsDto>>} props.projectStats - 按项目 `slug` 索引的点赞与浏览统计字典。
 * @param {ReadonlySet<string>} props.likedSlugs - 当前会话已点过赞的项目 `slug` 集合。
 * @param {(project: ProjectDto) => void} props.onProjectSelected - 点击项目行或封面横幅时的回调（交由外层路由进入详情）。
 * @param {(slug: string) => void} props.onLikeProject - 点击行尾点赞胶囊时的回调。
 * @param {boolean} [props.showRightDivider=true] - 桌面端是否绘制右侧分隔线。
 * @returns {import('react').JSX.Element} 01 精选项目专栏 JSX 元素。
 */
export function ProjectsSectionView({
  projects,
  projectStats,
  likedSlugs,
  onProjectSelected,
  onLikeProject,
  showRightDivider = true,
}) {
  // 记录当前鼠标悬停的项目短标识，用于动态切换顶部预览横幅内容。
  const [hoveredSlug, setHoveredSlug] = useState(/** @type {string | null} */ (null));
  // 预览优先级：当前悬停项目 -> 标记为 highlight 的首个精选项目 -> 列表第一项。
  const previewProject =
    projects.find((item) => item.slug === hoveredSlug) ??
    projects.find((item) => item.highlight) ??
    projects[0] ??
    null;

  return (
    <EditorialColumn
      indexLabel="01"
      title="精选项目"
      subtitle="双静态模块化单体 · AI 数字分身 · Serverless 双云交付"
      showRightDivider={showRightDivider}
    >
      {previewProject ? (
        <button
          type="button"
          className={styles.previewBanner}
          data-testid={JAXP_TEST_IDS.projectPreviewBanner}
          onClick={() => onProjectSelected(previewProject)}
        >
          <span className={styles.previewTag}>{previewProject.category}</span>
          <span className={styles.previewTitle}>{previewProject.title}</span>
          <span className={styles.previewSub}>{previewProject.subtitle}</span>
        </button>
      ) : null}

      <div className={styles.hairlineList}>
        {projects.map((project) => {
          const stats = projectStats[project.slug];
          const isLiked = likedSlugs.has(project.slug);
          return (
            <div
              key={project.slug}
              className={styles.projectRow}
              onMouseEnter={() => setHoveredSlug(project.slug)}
            >
              <button
                type="button"
                className={styles.projectMainBtn}
                data-testid={JAXP_TEST_IDS.projectRow(project.slug)}
                onClick={() => onProjectSelected(project)}
              >
                <span className={styles.projectMeta}>
                  <span className={styles.categoryTag}>{project.category}</span>
                  <span className={styles.projectRowTitle}>{project.title}</span>
                </span>
                <span className={styles.projectSummary}>{project.summary}</span>
              </button>

              <button
                type="button"
                className={`${styles.likePill} ${isLiked ? styles.likePillActive : ''}`}
                data-testid={JAXP_TEST_IDS.projectLikePill(project.slug)}
                onClick={(event) => {
                  // 阻止事件冒泡到父级行区域，保证点点赞时不会同时跳转打开项目详情页。
                  event.stopPropagation();
                  onLikeProject(project.slug);
                }}
              >
                <span>♥</span>
                <span>{stats ? stats.likeCount : 0}</span>
              </button>
            </div>
          );
        })}
      </div>
    </EditorialColumn>
  );
}
