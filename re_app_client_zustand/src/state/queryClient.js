/**
 * 【文件定位】TanStack Query v5 查询客户端工厂（re_app_client_zustand/src/state/queryClient.js）
 *
 * - 所属层级：前端第 4 层 Application -> 服务端状态管理（Server State）。
 * - 【作用与原理】
 *   遵循日本现代 React 最佳实践：把 API 请求缓存、自动加载状态和乐观更新全部交给 `TanStack Query`，
 *   关闭默认失败重试（`retry: false`），因为底层 `js_lib_common` 仓储已经实现了确定性断网降级回本地演示数据。
 */

import { QueryClient } from '@tanstack/react-query';

/**
 * 创建全新的 `QueryClient` 实例（每个应用实例与每条单元测试各自持有独立缓存，防止用例间串扰）。
 *
 * @returns {QueryClient} 配置好的 TanStack Query 客户端实例。
 */
export function createAppQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
        refetchOnWindowFocus: false,
        staleTime: 60_000,
      },
      mutations: {
        retry: false,
      },
    },
  });
}
