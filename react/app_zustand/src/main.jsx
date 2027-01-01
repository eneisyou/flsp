/**
 * 【文件定位】TanStack Query + Zustand 客户端浏览器启动入口（react/app_zustand/src/main.jsx）
 */

import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import '@eneisyou/jaxp-lib-ui/tokens.css';
import { App } from './App.jsx';

const rootEl = document.getElementById('root');
if (rootEl) {
  createRoot(rootEl).render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
}
