/**
 * 【文件定位】TanStack Query + Zustand 客户端 Vite+ 构建与测试配置（re_app_client_zustand/vite.config.js）
 *
 * - 所属层级：前端第 4 层 Application（路线 A，配对 GCP / `sp_app_flsp_mybatis`）。
 * - 【作用与原理】
 *   开发端口固定为 `5173`、生产预览端口固定为 `4173`，避免与对照应用 `re_app_client_rtk`（`5174` / `4174`）冲突；
 *   Vitest 独立启用 `jsdom` 与 C0（lines >= 80%）/ C1（branches >= 70%）覆盖率双门禁。
 */

import { defineConfig } from 'vite-plus';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
  },
  preview: {
    port: 4173,
    strictPort: true,
  },
  test: {
    name: 're_app_client_zustand',
    // 使用 jsdom 并加载根 vmodel/d_put/vitest/setup.js 浏览器 API 替身，保障零浏览器单测稳定执行。
    environment: 'jsdom',
    setupFiles: ['../vmodel/d_put/vitest/setup.js'],
    // 仅匹配本模块 vmodel/d_put/ 目录下的应用单元测试文件（vmodel/e_sit 与 vmodel/f_uat 由 Playwright 独立驱动）。
    include: ['vmodel/d_put/**/*.test.{js,jsx}'],
    coverage: {
      provider: 'v8',
      reporter: ['text', 'lcov', 'json-summary'],
      // 将机器自动生成的覆盖率报告收敛到本模块 vmodel/d_put/coverage/（由 .gitignore 忽略，与 vmodel/d_put/doc/ 人工静态文档隔离）。
      reportsDirectory: './vmodel/d_put/coverage',
      include: ['src/**/*.{js,jsx}'],
      exclude: ['src/main.jsx'],
      thresholds: {
        lines: 80,
        branches: 70,
      },
    },
  },
});
