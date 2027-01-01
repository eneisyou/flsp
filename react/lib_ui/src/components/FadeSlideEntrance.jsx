/**
 * 【文件定位】轻量级淡入上滑入场动效包装组件（react/lib_ui/src/components/FadeSlideEntrance.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 动效组件（`components/`）。
 */

import styles from './FadeSlideEntrance.module.css';

/**
 * 轻量交错淡入上滑入场容器组件。
 *
 * @param {Object} props - 组件属性。
 * @param {import('react').ReactNode} props.children - 待包裹展示内容。
 * @param {number} [props.delayMs=0] - 动画延迟毫秒数。
 * @returns {import('react').JSX.Element} 带入场动效的容器元素。
 */
export function FadeSlideEntrance({ children, delayMs = 0 }) {
  return (
    <div className={styles.entrance} style={{ animationDelay: `${delayMs}ms` }}>
      {children}
    </div>
  );
}
