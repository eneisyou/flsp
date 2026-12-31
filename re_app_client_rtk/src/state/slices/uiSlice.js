/**
 * 【文件定位】Redux Toolkit 客户端 UI 状态 Slice（re_app_client_rtk/src/state/slices/uiSlice.js）
 *
 * - 所属层级：前端第 4 层 Application -> Redux 状态切片（`state/slices/`）。
 * - 【作用与原理】
 *   展现日本大手 SIer 传统基幹系偏好的 Redux Toolkit 规范化状态流：
 *   用 `createSlice` 集中管理选中技能分类、当前会话已赞项目数组（保持 Redux State 完全可序列化）和底部轻提示文案。
 */

import { createSlice } from '@reduxjs/toolkit';

const initialState = {
  /** @type {string | null} */
  selectedCategory: null,
  /** @type {string[]} 使用数组而非 Set，遵循 Redux Toolkit 可序列化状态最佳实践。 */
  likedSlugs: [],
  /** @type {string | null} */
  toastNotice: null,
};

export const uiSlice = createSlice({
  name: 'ui',
  initialState,
  reducers: {
    /**
     * 更新当前选中的技能分类筛选条件。
     *
     * @param {typeof initialState} state - Immer 可变草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<string | null>} action - 目标分类名。
     */
    categorySelected(state, action) {
      // 直接给 Immer 草稿赋值，RTK 内部会自动产出不可变新状态快照。
      state.selectedCategory = action.payload;
    },
    /**
     * 将项目 slug 记录进已点赞列表（自动去重）。
     *
     * @param {typeof initialState} state - Immer 可变草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<string>} action - 被点赞项目 slug。
     */
    projectMarkedLiked(state, action) {
      // 仅在尚未点赞时追加，保证重复点击不会在数组里存入重复 slug。
      if (!state.likedSlugs.includes(action.payload)) {
        state.likedSlugs.push(action.payload);
      }
    },
    /**
     * 设置或清空底部悬浮轻提示条文案。
     *
     * @param {typeof initialState} state - Immer 可变草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<string | null>} action - 提示文案。
     */
    toastUpdated(state, action) {
      // 传入 null 时关闭页面底部悬浮提示条。
      state.toastNotice = action.payload;
    },
  },
});

export const { categorySelected, projectMarkedLiked, toastUpdated } = uiSlice.actions;
export const uiReducer = uiSlice.reducer;
