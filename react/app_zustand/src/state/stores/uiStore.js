/**
 * 【文件定位】Zustand v5 客户端纯 UI 状态仓库（react/app_zustand/src/state/stores/uiStore.js）
 *
 * - 所属层级：前端第 4 层 Application -> 客户端 UI 状态管理（Client State）。
 * - 【作用与原理】
 *   只存放「不适合丢给 TanStack Query 缓存」的客户端交互态：
 *   当前选中的技能分类过滤值、当前会话已点过赞的项目集合、AI 多轮对话气泡列表、会话 ID、思考态与轻提示条文案。
 */

import { TwinRepository } from '@eneisyou/jaxp-lib-common';
import { create } from 'zustand';

/**
 * 客户端 UI 状态对象与操作方法完整契约。
 *
 * @typedef {Object} UiStoreState
 * @property {string | null} selectedCategory - 当前选中的技能分类过滤值（`null` 表示全选）。
 * @property {ReadonlySet<string>} likedSlugs - 当前浏览器会话已点过赞的项目 `slug` 集合。
 * @property {readonly import('@eneisyou/jaxp-lib-common').TwinChatEntry[]} twinMessages - AI 数字分身对话历史数组。
 * @property {string | null} twinSessionId - 当前多轮 AI 对话会话编号。
 * @property {boolean} isTwinThinking - AI 是否正在生成回答。
 * @property {string | null} toastNotice - 当前显示的底部悬浮轻提示条文案。
 * @property {(category: string | null) => void} selectCategory - 更新技能分类筛选条件。
 * @property {(slug: string) => void} markLiked - 把项目 `slug` 加入已点赞集合。
 * @property {(entry: import('@eneisyou/jaxp-lib-common').TwinChatEntry) => void} appendTwinEntry - 追加一条聊天气泡。
 * @property {(sessionId: string | null) => void} setTwinSessionId - 更新多轮 AI 会话编号。
 * @property {(thinking: boolean) => void} setTwinThinking - 切换 AI 思考加载态。
 * @property {() => void} resetTwin - 重置 AI 对话回默认欢迎气泡。
 * @property {(notice: string | null) => void} setToastNotice - 设置或清空底部轻提示文案。
 */

/**
 * 创建隔离的 Zustand UI Store 实例工厂（生产单例运行，单元测试可按用例创建全新 Store）。
 *
 * @returns {import('zustand').UseBoundStore<import('zustand').StoreApi<UiStoreState>>} Zustand Hook 函数。
 */
export function createUiStore() {
  return create((set) => ({
    // 技能筛选选中分类，初始为 null 表示显示全部技能。
    selectedCategory: null,
    // 当前浏览器会话内已点过赞的项目 slug 集合（使用新 Set 触发订阅组件重新渲染）。
    likedSlugs: new Set(),
    // AI 数字分身多轮对话历史，初始化默认携带一条欢迎气泡。
    twinMessages: [TwinRepository.WELCOME_ENTRY],
    // 后端或本地生成的 AI 对话会话编号，首轮提问前为 null。
    twinSessionId: null,
    // AI 是否正在生成回复（同时驱动左侧 3D 人物说话光环与按钮禁用态）。
    isTwinThinking: false,
    // 底部悬浮轻提示文案，为 null 时隐藏提示条。
    toastNotice: null,

    // 更新当前选中的技能分类过滤条件。
    selectCategory: (category) => set({ selectedCategory: category }),

    // 将目标项目 slug 加入已赞集合（必须拷贝新 Set 引用，否则 Zustand 浅比较不会通知订阅者更新）。
    markLiked: (slug) =>
      set((state) => {
        const next = new Set(state.likedSlugs);
        next.add(slug);
        return { likedSlugs: next };
      }),

    // 追加一条新聊天气泡（不可变数组展开保证引用变化）。
    appendTwinEntry: (entry) =>
      set((state) => ({
        twinMessages: [...state.twinMessages, entry],
      })),

    // 保存最新 AI 多轮对话会话编号。
    setTwinSessionId: (sessionId) => set({ twinSessionId: sessionId }),

    // 切换 AI 思考加载态开关。
    setTwinThinking: (thinking) => set({ isTwinThinking: thinking }),

    // 清空当前对话历史与会话编号，恢复默认欢迎气泡并取消思考态。
    resetTwin: () =>
      set({
        twinMessages: [TwinRepository.WELCOME_ENTRY],
        twinSessionId: null,
        isTwinThinking: false,
      }),

    // 更新或关闭底部悬浮轻提示条文案。
    setToastNotice: (notice) => set({ toastNotice: notice }),
  }));
}

/**
 * 生产应用全局共享的 Zustand UI Store Hook。
 */
export const useUiStore = createUiStore();
