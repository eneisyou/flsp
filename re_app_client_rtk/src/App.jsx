/**
 * 【文件定位】Redux Toolkit 客户端根应用组件（re_app_client_rtk/src/App.jsx）
 */

import { useState } from 'react';
import { Provider } from 'react-redux';
import { RouterProvider } from 'react-router';
import { AppServicesProvider, createAppServices } from './config/appServices.jsx';
import { createAppRouter } from './router/appRouter.jsx';
import { createAppStore } from './state/store.js';

/**
 * 根应用组件：依次挂载 `AppServicesProvider`、Redux `Provider` 与 React Router v8 `RouterProvider`。
 *
 * @param {Object} [props={}] - 可选测试注入参数。
 * @param {import('./config/appServices.jsx').AppServices} [props.services] - 可选外部服务容器。
 * @param {ReturnType<typeof createAppStore>} [props.store] - 可选外部 Redux Store 实例。
 * @param {ReturnType<typeof createAppRouter>} [props.router] - 可选外部路由器实例。
 * @returns {import('react').JSX.Element} 完整 RTK 应用根组件树。
 */
export function App({ services, store, router } = {}) {
  const [resolvedServices] = useState(() => services ?? createAppServices());
  const [resolvedStore] = useState(() => store ?? createAppStore(resolvedServices));
  const [resolvedRouter] = useState(() => router ?? createAppRouter());

  return (
    <AppServicesProvider services={resolvedServices}>
      <Provider store={resolvedStore}>
        <RouterProvider router={resolvedRouter} />
      </Provider>
    </AppServicesProvider>
  );
}
