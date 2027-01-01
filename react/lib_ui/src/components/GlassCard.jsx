/**
 * 【文件定位】通用毛玻璃卡片容器（react/lib_ui/src/components/GlassCard.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 基础展示组件（`components/`）。
 */

import styles from './GlassCard.module.css';

/**
 * 半透明深海青毛玻璃圆角卡片组件。
 *
 * @param {Object} props - 组件属性。
 * @param {import('react').ReactNode} props.children - 卡片内部子内容。
 * @param {string} [props.className=''] - 可选追加 CSS 类名。
 * @returns {import('react').JSX.Element} 毛玻璃卡片容器元素。
 */
export function GlassCard({ children, className = '' }) {
  return <div className={`${styles.card} ${className}`}>{children}</div>;
}
