/**
 * 【文件定位】全屏滚轮捕获与归一化鼠标视线追踪容器（react/lib_ui/src/stage/ScrollytellingViewport.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 3D 舞台交互容器（`stage/`）。
 * - 【作用与原理】
 *   通过原生非被动 `wheel` 监听器（`{ passive: false }`）在主轴未锁定时拦截浏览器默认滚动并把纵向增量
 *   `event.deltaY` 喂给 `NarrativeScrollController`；当 `lockScroll` 为 `true`（如项目详情展开或鼠标悬停在留言墙/AI 对话流内）时
 *   立即放行滚轮事件给内部可滚动容器。同时在鼠标移动时把坐标归一化到 `[-1, 1]` 驱动 3D 人物瞳孔与头部微动。
 */

import { useEffect, useRef } from 'react';
import styles from './ScrollytellingViewport.module.css';

/**
 * 全屏滚轮与归一化指针坐标捕获容器组件。
 *
 * @param {Object} props - 组件属性。
 * @param {boolean} props.lockScroll - 为 `true` 时锁定外层 3D 主轴并把滚轮让给内层滚动列表。
 * @param {(deltaY: number) => void} props.onScrollDelta - 原始滚轮纵向像素增量回调。
 * @param {(offset: { x: number, y: number }) => void} [props.onPointerNormalized] - 归一化鼠标偏移向量回调（范围 `[-1, 1]`）。
 * @param {import('react').ReactNode} props.children - 被包裹的全屏 5 层页面内容。
 * @returns {import('react').JSX.Element} 铺满视口的滚轮与指针追踪容器元素。
 */
export function ScrollytellingViewport({
  lockScroll,
  onScrollDelta,
  onPointerNormalized,
  children,
}) {
  const containerRef = useRef(/** @type {HTMLDivElement | null} */ (null));
  // 使用 ref 保存最新 lockScroll 与回调引用，并通过 useEffect 在提交阶段同步，避免每次渲染反复重建 wheel 事件监听。
  const lockRef = useRef(lockScroll);
  const deltaRef = useRef(onScrollDelta);
  useEffect(() => {
    lockRef.current = lockScroll;
    deltaRef.current = onScrollDelta;
  }, [lockScroll, onScrollDelta]);

  useEffect(() => {
    const node = containerRef.current;
    if (!node) return undefined;
    /**
     * 非被动滚轮事件监听回调：解锁态接管 3D 主轴进度并阻止浏览器弹性回弹。
     *
     * @param {WheelEvent} event - 浏览器派发的滚轮或触控板双指滚动事件。
     */
    const handleWheel = (event) => {
      if (lockRef.current) return;
      if (event.deltaY === 0) return;
      event.preventDefault();
      deltaRef.current(event.deltaY);
    };
    // 必须显式设置 passive: false，否则现代浏览器会忽略 preventDefault() 产生控制台警告。
    node.addEventListener('wheel', handleWheel, { passive: false });
    return () => {
      node.removeEventListener('wheel', handleWheel);
    };
  }, []);

  /**
   * 将浏览器屏幕鼠标坐标线性映射到以中心为原点的 `[-1, 1]` 归一化区间。
   *
   * @param {import('react').MouseEvent<HTMLDivElement>} event - React 鼠标移动事件。
   */
  const handleMouseMove = (event) => {
    if (!onPointerNormalized) return;
    const width = window.innerWidth;
    const height = window.innerHeight;
    if (width <= 0 || height <= 0) return;
    const nx = Math.max(-1, Math.min(1, (event.clientX / width) * 2 - 1));
    const ny = Math.max(-1, Math.min(1, (event.clientY / height) * 2 - 1));
    onPointerNormalized({ x: nx, y: ny });
  };

  return (
    <div ref={containerRef} className={styles.viewport} onMouseMove={handleMouseMove}>
      {children}
    </div>
  );
}
