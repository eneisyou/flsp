/**
 * 【文件定位】Stage 4 杂志专栏容器组件（react/lib_ui/src/components/EditorialColumn.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 布局骨架组件（`components/`）。
 * - 【作用与原理】
 *   为右侧 72% 面板中的「01 精选项目」「02 技术栈与架构」「03 访客留言与邀约」「04 AI 数字分身」
 *   提供完全统一的顶部等宽编号、暖白粗体标题、可选右上角操作区以及右侧 `1px` 细分割线。
 */

import styles from './EditorialColumn.module.css';

/**
 * 杂志分栏统一容器组件。
 *
 * @param {Object} props - 组件属性。
 * @param {string} props.indexLabel - 栏位等宽编号（如 `'01'`、`'02'`、`'03'`、`'04'`）。
 * @param {string} props.title - 栏位主标题文案。
 * @param {string} [props.subtitle] - 可选栏位副标题说明。
 * @param {import('react').ReactNode} [props.headerAction] - 可选标题行右侧操作按钮（例如 AI 栏「重置」）。
 * @param {boolean} [props.showRightDivider=true] - 桌面端是否绘制右侧 `1px` 细分隔线。
 * @param {import('react').ReactNode} props.children - 专栏主体内容。
 * @returns {import('react').JSX.Element} 杂志专栏容器元素。
 */
export function EditorialColumn({
  indexLabel,
  title,
  subtitle,
  headerAction,
  showRightDivider = true,
  children,
}) {
  return (
    <section
      className={`${styles.column} ${showRightDivider ? styles.withDivider : ''}`}
      aria-label={`${indexLabel} ${title}`}
    >
      <header className={styles.header}>
        <div>
          <div className={styles.index}>{indexLabel}</div>
          <h2 className={styles.title}>{title}</h2>
          {subtitle ? <p className={styles.subtitle}>{subtitle}</p> : null}
        </div>
        {headerAction ? <div>{headerAction}</div> : null}
      </header>
      <div className={styles.body}>{children}</div>
    </section>
  );
}
