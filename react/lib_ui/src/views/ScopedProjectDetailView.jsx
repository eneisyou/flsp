/**
 * 【文件定位】右侧面板局域项目深度详情纯展示视图（react/lib_ui/src/views/ScopedProjectDetailView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 业务纯展示视图（`views/`）。
 * - 【作用与原理】
 *   对齐 `doc/vision.md` 画板 4：仅在右侧 72%（移动端底部 70%）面板内展示项目详情，左侧 28% 3D 舞台完全不动。
 *   同时导出纯函数 `resolveProjectBySlug(slug, projects)` 供两个应用路由层在列表命中或未命中时统一回退。
 */

/** @import { ProjectDto, ProjectLikeStatsDto } from '@eneisyou/jaxp-lib-common' */
import { GlassCard } from '../components/GlassCard.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './Sections.module.css';

/**
 * 按 URL `slug` 从项目数组中解析目标项目；未命中时安全退回首项或兜底占位对象，防止直接访问未知深链白屏。
 *
 * @param {string} slug - 路由路径参数 `/projects/:slug`。
 * @param {readonly ProjectDto[]} projects - 当前已加载的作品集项目数组。
 * @returns {ProjectDto} 命中的项目对象或安全占位项目。
 */
export function resolveProjectBySlug(slug, projects) {
  // 优先按精确 slug 匹配目标项目。
  const matched = projects.find((item) => item.slug === slug);
  if (matched) return matched;
  // 若深链 slug 不在当前列表中但列表非空，则安全展示首个项目避免报错。
  if (projects.length > 0) return projects[0];
  // 极端空列表情况下返回冻结的最小占位 DTO，保证详情视图仍可正常渲染并允许返回首页。
  return Object.freeze({
    id: 0,
    slug,
    title: slug,
    subtitle: '项目详情',
    category: '全栈架构',
    summary: '正在同步项目详情信息。',
    content: '',
    coverUrl: null,
    techStack: Object.freeze([]),
    repoUrl: null,
    demoUrl: null,
    highlight: false,
    displayOrder: 0,
  });
}

/**
 * 右侧局域项目深度详情纯展示视图组件。
 *
 * @param {Object} props - 组件属性。
 * @param {ProjectDto} props.project - 当前展示的项目详情 DTO。
 * @param {ProjectLikeStatsDto | null} [props.stats=null] - 项目实时点赞与浏览统计对象。
 * @param {boolean} [props.isLiked=false] - 当前会话是否已经点过赞。
 * @param {() => void} props.onBack - 点击「返回 01 精选项目」时的回调。
 * @param {() => void} props.onLikeProject - 点击详情页点赞按钮时的回调。
 * @param {() => void} props.onAskTwinAboutProject - 点击「问问 AI 分身」一键追问按钮时的回调。
 * @returns {import('react').JSX.Element} 局域项目详情 JSX 元素。
 */
export function ScopedProjectDetailView({
  project,
  stats = null,
  isLiked = false,
  onBack,
  onLikeProject,
  onAskTwinAboutProject,
}) {
  return (
    <article className={styles.detailPanel} aria-label={project.title}>
      <div className={styles.detailTopBar}>
        <button
          type="button"
          className={styles.backLink}
          data-testid={JAXP_TEST_IDS.projectDetailBackButton}
          onClick={onBack}
        >
          ← 返回 01 精选项目
        </button>

        <button
          type="button"
          className={`${styles.likePill} ${isLiked ? styles.likePillActive : ''}`}
          data-testid={JAXP_TEST_IDS.projectDetailLikeButton}
          onClick={onLikeProject}
        >
          <span>♥</span>
          <span>{stats ? stats.likeCount : 0}</span>
        </button>
      </div>

      <span className={styles.categoryTag}>{project.category}</span>
      <h1 className={styles.detailTitle}>{project.title}</h1>
      <p className={styles.detailSubtitle}>{project.subtitle}</p>

      <div className={styles.chipRow}>
        {project.techStack.map((tech) => (
          <span key={tech} className={styles.techBadge}>
            {tech}
          </span>
        ))}
      </div>

      <GlassCard className={styles.detailBodyCard}>
        <p className={styles.detailLead}>{project.summary}</p>
        {project.content ? <p className={styles.detailBody}>{project.content}</p> : null}
      </GlassCard>

      <div className={styles.detailActions}>
        <button
          type="button"
          className={styles.primaryBtn}
          data-testid={JAXP_TEST_IDS.projectDetailAskTwinButton}
          onClick={onAskTwinAboutProject}
        >
          问问 AI 分身
        </button>
        {project.demoUrl ? (
          <a href={project.demoUrl} target="_blank" rel="noreferrer" className={styles.outlineBtn}>
            在线演示
          </a>
        ) : null}
        {project.repoUrl ? (
          <a href={project.repoUrl} target="_blank" rel="noreferrer" className={styles.outlineBtn}>
            GitHub 源码
          </a>
        ) : null}
      </div>
    </article>
  );
}
