/**
 * 【文件定位】React Router v8 嵌套保活路由装配（re_app_client_rtk/src/router/appRouter.jsx）
 *
 * - 所属层级：前端第 4 层 Application -> UI 路由层（`router/`）。
 * - 【作用与原理】
 *   与 Zustand 路线（`re_app_client_zustand/src/router/appRouter.jsx`）保持 100% 对称：
 *   父级路由始终挂载 `PortfolioShellPage` 作为常驻外壳，子路由 `/` 为空、`projects/:slug` 在右侧面板原地渲染详情，
 *   确保切换详情页时左侧 28% 3D 舞台状态完整保留、不触发销毁重建。
 */

import { createBrowserRouter, createMemoryRouter } from 'react-router';
import { PortfolioShellPage, ProjectDetailRouteOverlay } from '../pages/PortfolioShellPage.jsx';

/**
 * 共享路由定义表（同时供生产 `createBrowserRouter` 与单测 `createMemoryRouter` 复用）。
 */
export const appRoutes = [
  {
    // 顶层常驻布局路由：包裹所有子路由页面。
    path: '/',
    element: <PortfolioShellPage />,
    children: [
      {
        // 索引路由 `/`：不渲染额外详情覆盖层，直接展示四专栏横滑主视图。
        index: true,
        element: null,
      },
      {
        // 项目深度详情子路由：仅通过 `<Outlet />` 注入到右侧 72% 面板内部。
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
 * 创建供单元测试使用的内存路由器实例。
 *
 * @param {string} [initialEntry='/'] - 测试起始路由路径。
 * @returns {ReturnType<typeof createMemoryRouter>} React Router v8 内存路由对象。
 */
export function createTestRouter(initialEntry = '/') {
  return createMemoryRouter(appRoutes, {
    initialEntries: [initialEntry],
  });
}
