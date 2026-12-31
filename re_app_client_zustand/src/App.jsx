/**
 * 【文件定位】TanStack Query + Zustand 客户端根应用组件（re_app_client_zustand/src/App.jsx）
 */

import { QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { RouterProvider } from 'react-router';
import { AppServicesProvider, createAppServices } from './config/appServices.jsx';
import { createAppQueryClient } from './state/queryClient.js';
import { createAppRouter } from './router/appRouter.jsx';

/**
 * 根应用组件：依次挂载 `AppServicesProvider`、`QueryClientProvider` 与 React Router v8 `RouterProvider`。
 *
 * @param {Object} [props={}] - 可选测试注入参数。
 * @param {import('./config/appServices.jsx').AppServices} [props.services] - 可选外部注入服务容器。
 * @param {import('@tanstack/react-query').QueryClient} [props.queryClient] - 可选外部注入查询客户端。
 * @param {ReturnType<typeof createAppRouter>} [props.router] - 可选外部注入路由器实例。
 * @returns {import('react').JSX.Element} 完整应用根组件树。
 */
export function App({ services, queryClient, router } = {}) {
  const [resolvedServices] = useState(() => services ?? createAppServices());
  const [resolvedQueryClient] = useState(() => queryClient ?? createAppQueryClient());
  const [resolvedRouter] = useState(() => router ?? createAppRouter());

  return (
    <AppServicesProvider services={resolvedServices}>
      <QueryClientProvider client={resolvedQueryClient}>
        <RouterProvider router={resolvedRouter} />
      </QueryClientProvider>
    </AppServicesProvider>
  );
}
