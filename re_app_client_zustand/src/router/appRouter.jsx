/**
 * 【文件定位】React Router v8 嵌套保活路由装配（re_app_client_zustand/src/router/appRouter.jsx）
 *
 * - 所属层级：前端第 4 层 Application -> UI 路由层（`router/`）。
 * - 【作用与原理】
 *   React Router v8 已移除旧 `react-router-dom` 兼容层，直接从 `react-router` 导入路由工厂函数。
 *   父级路由挂载 `PortfolioShellPage` 作为常驻外壳，子路由 `/` 为空、`projects/:slug` 渲染右侧详情覆盖层，
 *   实现在项目列表与详情页间切换时左侧 28% 3D 舞台原地保活不闪烁。
 */

import { createBrowserRouter, createMemoryRouter } from 'react-router';
import { PortfolioShellPage, ProjectDetailRouteOverlay } from '../pages/PortfolioShellPage.jsx';

/**
 * 共享路由定义表（同时供生产 `createBrowserRouter` 与单测 `createMemoryRouter` 复用）。
 */
export const appRoutes = [
  {
    // 顶层常驻布局路由：保证跳转子路由时不会卸载 3D 舞台。
    path: '/',
    element: <PortfolioShellPage />,
    children: [
      {
        // 索引路由 `/`：无详情覆盖层，直接显示四专栏主界面。
        index: true,
        element: null,
      },
      {
        // 局域项目详情子路由：通过 `<Outlet />` 仅替换右侧 72% 面板。
        path: 'projects/:slug',
        element: <ProjectDetailRouteOverlay />,
      },
    ],
  },
];

/**
 * 创建生产浏览器 History API 路由器实例。
 *
 * @returns {ReturnType<typeof createBrowserRouter>} React Router v8 浏览器路由对象。
 */
export function createAppRouter() {
  return createBrowserRouter(appRoutes);
}

/**
 * 创建供单元测试使用的内存路由器实例，支持直接指定初始深链路径。
 *
 * @param {string} [initialEntry='/'] - 测试起始路由路径。
 * @returns {ReturnType<typeof createMemoryRouter>} React Router v8 内存路由对象。
 */
export function createTestRouter(initialEntry = '/') {
  return createMemoryRouter(appRoutes, {
    initialEntries: [initialEntry],
  });
}
