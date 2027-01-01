/**
 * 【文件定位】纯 React 19 UI 组件与 3D 舞台共享库测试配置（react/lib_ui/vite.config.js）
 *
 * - 所属层级：前端第 3 层 UI -> 独立组件测试与覆盖率门禁配置。
 * - 【作用与原理】
 *   使用 `@vitejs/plugin-react` 处理 JSX 转换，在 `jsdom` + 根 `react/vmodel/d_put/vitest/setup.js`（Canvas 2D 与浏览器 API 桩）
 *   中运行零浏览器依赖的组件与控制器单元测试，并强制执行日本 SIer C0（lines >= 80%）/ C1（branches >= 70%）双门禁。
 */

import { defineConfig } from 'vite-plus';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  test: {
    name: 'lib_ui',
    // 组件与 3D 控制器涉及 React DOM 与 Canvas，使用 jsdom 配合根 react/vmodel/d_put/vitest/setup.js 替身执行。
    environment: 'jsdom',
    setupFiles: ['../vmodel/d_put/vitest/setup.js'],
    // 仅匹配本模块 vmodel/d_put/ 目录下的组件与控制器单元测试文件（与全仓递归同构 vmodel 布局对齐）。
    include: ['vmodel/d_put/**/*.test.{js,jsx}'],
    coverage: {
      provider: 'v8',
      reporter: ['text', 'lcov', 'json-summary'],
      // 将机器自动生成的覆盖率报告收敛到本模块 vmodel/d_put/coverage/（由 .gitignore 忽略，与 vmodel/d_put/doc/ 人工静态文档隔离）。
      reportsDirectory: './vmodel/d_put/coverage',
      include: ['src/**/*.{js,jsx}'],
      exclude: ['src/index.js'],
      thresholds: {
        lines: 80,
        branches: 70,
      },
    },
  },
});
