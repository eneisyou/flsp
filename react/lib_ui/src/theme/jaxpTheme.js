/**
 * 【文件定位】jaxp 视觉配色令牌与响应式断点 JS 常量（react/lib_ui/src/theme/jaxpTheme.js）
 *
 * - 所属层级：前端第 3 层 UI -> 视觉主题令牌（`theme/`），供 HTML5 `<canvas>` 2.5D 绘制器直接读取精确色值。
 * - 【作用与原理】
 *   CSS 变量适合 DOM 与样式表，但 `<canvas>` 2D API 需要直接传递 `#RRGGBB` 十六进制色值构造渐变着色器。
 *   本文件与同目录 `tokens.css` 及 `doc/vision.md` 保持 100% 数值一致，并集中定义移动端/平板/桌面断点常量。
 */

/**
 * 全站黑·青·橙电影配色令牌冻结对象。
 */
export const JAXP_THEME_TOKENS = Object.freeze({
  obsidian: '#0A1115',
  deepTeal: '#113C46',
  luminousCyan: '#1E7A82',
  sunsetOrange: '#D97736',
  amberGlow: '#F59E0B',
  textPrimary: '#F6F4EF',
  textSecondary: '#9BB5BC',
  accentCyan: '#2DD4BF',
  accentOrange: '#FB923C',
  accentOrangeDeep: '#F97316',
  cardRadius: 16,
  glassBlurSigma: 18,
});

/**
 * 响应式三档视口宽度断点（单位：像素）。
 */
export const JAXP_BREAKPOINTS = Object.freeze({
  /** 小于 768px 判定为移动端竖屏（上 30% 3D 舞台 + 下 70% 标签面板）。 */
  mobileMax: 767,
  /** 大于等于 1200px 判定为桌面宽屏（左 28% 3D 舞台 + 右 72% 横向四专栏）。 */
  desktopMin: 1200,
});

/**
 * 根据当前视口宽度判断是否为移动端窄屏布局。
 *
 * @param {number} viewportWidth - 当前浏览器窗口宽度（像素）。
 * @returns {boolean} 小于 768px 时返回 `true`，否则返回 `false`。
 */
export function isMobileViewportWidth(viewportWidth) {
  return viewportWidth < JAXP_BREAKPOINTS.mobileMax + 1;
}
