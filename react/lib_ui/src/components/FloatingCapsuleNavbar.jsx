/**
 * 【文件定位】顶部常驻悬浮磨砂胶囊导航栏（react/lib_ui/src/components/FloatingCapsuleNavbar.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 导航组件（`components/`）。
 * - 【作用与原理】
 *   对齐 `doc/vision.md` 画板 1–4：居中悬浮于视口顶部 `16px`，带 `1px` 青橙渐变描边与毛玻璃模糊。
 *   左侧点击品牌名平滑倒放回开场；中间展示 5 个主章节链接并实时随滚轮正倒放高亮当前章节；
 *   右侧提供 GitHub 仓库链接复制按钮以及高饱和青橙主行动按钮「AI 分身」。
 */

import { NARRATIVE_CHAPTERS } from '../stage/narrativeScrollController.js';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './FloatingCapsuleNavbar.module.css';

/**
 * 顶部常驻悬浮毛玻璃胶囊导航栏组件。
 *
 * @param {Object} props - 组件属性。
 * @param {string} props.activeChapter - 当前高亮的章节键名（例如 `'intro'`、`'projects'`、`'twin'`）。
 * @param {string} props.brandName - 左侧品牌展示文字（通常为候选人姓名小写）。
 * @param {(chapterKey: string) => void} props.onChapterSelected - 用户点击任意章节按钮时的回调。
 * @param {() => void} props.onGithubTap - 用户点击 GitHub 图标时的回调。
 * @returns {import('react').JSX.Element} 悬浮胶囊导航栏 JSX 元素。
 */
export function FloatingCapsuleNavbar({
  activeChapter,
  brandName,
  onChapterSelected,
  onGithubTap,
}) {
  // 中央链接显示前 5 项（开场 / 经历 / 01 项目 / 02 技能 / 03 邀约），第 6 项 AI 分身放到右侧高亮 CTA 按钮。
  const centerChapters = NARRATIVE_CHAPTERS.filter((item) => item.key !== 'twin');

  return (
    <header className={styles.wrapper}>
      <nav className={styles.capsule} aria-label="主导航">
        <button
          type="button"
          className={styles.brand}
          data-testid={JAXP_TEST_IDS.navBrandButton}
          onClick={() => onChapterSelected('intro')}
        >
          <span className={styles.brandDot} aria-hidden="true" />
          <span>{brandName}</span>
        </button>

        <div className={styles.links}>
          {centerChapters.map((chapter) => {
            const isActive = activeChapter === chapter.key;
            return (
              <button
                key={chapter.key}
                type="button"
                className={`${styles.linkBtn} ${isActive ? styles.linkActive : ''}`}
                data-testid={JAXP_TEST_IDS.navChapter(chapter.key)}
                aria-current={isActive ? 'page' : undefined}
                onClick={() => onChapterSelected(chapter.key)}
              >
                {chapter.label}
              </button>
            );
          })}
        </div>

        <div className={styles.actions}>
          <span className={styles.divider} aria-hidden="true" />
          <button
            type="button"
            className={styles.iconBtn}
            onClick={onGithubTap}
            title="复制 GitHub 仓库地址"
            aria-label="复制 GitHub 仓库地址"
          >
            GitHub
          </button>
          <button
            type="button"
            className={styles.twinCta}
            data-testid={JAXP_TEST_IDS.navTwinCta}
            onClick={() => onChapterSelected('twin')}
          >
            AI 分身
          </button>
        </div>
      </nav>
    </header>
  );
}
