/**
 * 【文件定位】Vitest 5 前端 jsdom 测试环境全局初始化桩（react/vmodel/d_put/vitest/setup.js）
 *
 * - 所属层级：仓库根目录 `react/vmodel/d_put/vitest/` -> 前端 UI 与客户端组件单元测试的统一前置引导脚本（原根目录 `vitest.setup.js`）。
 * - 【作用与原理】
 *   `jsdom` 只模拟了 HTML DOM 节点树，没有真正实现浏览器的 Canvas 2D 绘图引擎、`ResizeObserver`、
 *   `window.matchMedia` 和剪贴板写入接口。如果在组件测试里直接渲染 7 层 `<canvas>` 2.5D 舞台或响应式布局，
 *   会因为缺少浏览器原生 API 而抛出异常。本文件在每个测试文件运行前统一挂载最小确定性替身（stub），
 *   使 PUT 阶段无需启动 Chromium 即可稳定跑完全部组件交互测试与覆盖率统计。
 * - 【调用链路】
 *   被 `react/lib_ui/vite.config.js`、`react/app_zustand/vite.config.js`、
 *   `react/app_rtk/vite.config.js` 的 `test.setupFiles`（`'../vmodel/d_put/vitest/setup.js'`）引用执行；
 *   同时纳入根 `tsconfig.json` 的 `include` 清单接受 TypeScript 7 JSDoc 严格检查。
 */

// 导入 `@testing-library/jest-dom` 提供的 Vitest 扩展断言（如 toBeInTheDocument、toHaveTextContent 等）。
import '@testing-library/jest-dom/vitest';
// 从 Vite+ 内置测试入口导入清理函数与生命周期钩子（严禁直接从裸 `vitest` 导入，保持单实例一致）。
import { afterEach, vi } from 'vite-plus/test';
// 导入 React Testing Library 的 DOM 卸载工具，保证每条用例结束后不残留上一条用例的节点。
import { cleanup } from '@testing-library/react';

// 每条单元测试执行结束后自动清理 jsdom 中挂载的 React 组件树，杜绝用例间 DOM 状态串扰。
afterEach(() => {
  cleanup();
});

// ============================================================================
// 【分区】一、HTMLCanvasElement 2D 绘图上下文最小可用替身
// ============================================================================

/**
 * 构造可安全吞下全部 2D 绘图指令的轻量渐变对象替身（供 createLinearGradient / createRadialGradient 返回）。
 *
 * @returns {{ addColorStop: (offset: number, color: string) => void }} 带有空 `addColorStop` 方法的渐变替身对象。
 */
function createGradientStub() {
  return {
    addColorStop: () => {},
  };
}

/**
 * 构造 `CanvasRenderingContext2D` 的轻量替身对象，覆盖 `AvatarStage` 7 层 2.5D 绘制所需全部方法与属性。
 *
 * @returns {Record<string, any>} 包含空绘图方法的模拟 2D 上下文对象。
 */
function createCanvas2dContextStub() {
  return {
    fillStyle: '',
    strokeStyle: '',
    lineWidth: 1,
    globalAlpha: 1,
    lineCap: 'butt',
    lineJoin: 'miter',
    filter: 'none',
    createLinearGradient: createGradientStub,
    createRadialGradient: createGradientStub,
    clearRect: () => {},
    fillRect: () => {},
    strokeRect: () => {},
    beginPath: () => {},
    closePath: () => {},
    moveTo: () => {},
    lineTo: () => {},
    quadraticCurveTo: () => {},
    bezierCurveTo: () => {},
    arc: () => {},
    ellipse: () => {},
    roundRect: () => {},
    rect: () => {},
    fill: () => {},
    stroke: () => {},
    clip: () => {},
    save: () => {},
    restore: () => {},
    translate: () => {},
    rotate: () => {},
    scale: () => {},
    setTransform: () => {},
    drawImage: () => {},
  };
}

// 仅在浏览器 DOM 对象存在的 jsdom 环境下挂载 Canvas 替身，避免污染 Node 环境的纯逻辑单测。
if (typeof HTMLCanvasElement !== 'undefined') {
  Object.defineProperty(HTMLCanvasElement.prototype, 'getContext', {
    configurable: true,
    value: () => createCanvas2dContextStub(),
  });
}

// ============================================================================
// 【分区】二、ResizeObserver、matchMedia 与剪贴板 API 最小可用替身
// ============================================================================

if (typeof window !== 'undefined') {
  // jsdom 默认未实现 ResizeObserver，挂载无副作用占位类供容器响应式监听使用。
  if (typeof window.ResizeObserver === 'undefined') {
    class ResizeObserverStub {
      observe() {}
      unobserve() {}
      disconnect() {}
    }
    window.ResizeObserver = ResizeObserverStub;
  }

  // jsdom 默认未实现 window.matchMedia，按桌面宽屏默认值（1440px）返回合法 MediaQueryList 对象。
  if (typeof window.matchMedia === 'undefined') {
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      /**
       * 模拟媒体查询匹配结果，默认返回桌面宽屏不匹配窄屏断点。
       *
       * @param {string} query - CSS 媒体查询条件字符串。
       * @returns {MediaQueryList} 兼容浏览器 API 的模拟媒体查询对象。
       */
      value: (query) => ({
        matches: false,
        media: query,
        onchange: null,
        addListener: () => {},
        removeListener: () => {},
        addEventListener: () => {},
        removeEventListener: () => {},
        dispatchEvent: () => false,
      }),
    });
  }

  // 为顶栏点击 GitHub 图标复制仓库链接提供安全的内存剪贴板替身。
  if (!navigator.clipboard) {
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: {
        writeText: vi.fn(() => Promise.resolve()),
      },
    });
  }

  // 为 jsdom 提供基于 16ms 定时器的 scrollTo 占位实现，避免调用滚动接口时打印未实现警告。
  if (typeof window.scrollTo !== 'function') {
    window.scrollTo = () => {};
  }
}
