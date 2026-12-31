/**
 * 【文件定位】Redux Toolkit Store 工厂（re_app_client_rtk/src/state/store.js）
 *
 * - 所属层级：前端第 4 层 Application -> Redux 全局 Store 装配。
 */

/** @import { AppServices } from '../config/appServices.jsx' */
import { configureStore } from '@reduxjs/toolkit';
import { flspApi } from './api/flspApi.js';
import { twinReducer } from './slices/twinSlice.js';
import { uiReducer } from './slices/uiSlice.js';

/**
 * 创建全新的 Redux Store 实例，并将 `js_lib_common` 服务容器注入 `thunk.extraArgument`。
 * 这里故意省略宽泛的 `{EnhancedStore}` 类型标注，以便 TypeScript 7 精确推导包含 `thunk` 与 RTK Query 中间件的 `dispatch` 类型。
 *
 * @param {AppServices} services - 当前运行或测试注入的服务依赖容器。
 * @returns 配置完成的 Redux Store 实例（保留完整 thunk 与 RTK Query 中间件类型推导）。
 */
export function createAppStore(services) {
  return configureStore({
    reducer: {
      ui: uiReducer,
      twin: twinReducer,
      [flspApi.reducerPath]: flspApi.reducer,
    },
    middleware: (getDefaultMiddleware) =>
      getDefaultMiddleware({
        thunk: {
          extraArgument: services,
        },
        // 关闭对冻结 DTO 对象引用检查的额外警告开销（DTO 已全部由 js_lib_common 冻结）。
        serializableCheck: false,
      }).concat(flspApi.middleware),
  });
}
