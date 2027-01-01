/**
 * 【文件定位】Redux Toolkit AI 数字分身对话 Slice（react/app_rtk/src/state/slices/twinSlice.js）
 *
 * - 所属层级：前端第 4 层 Application -> Redux 状态切片（`state/slices/`）。
 * - 【作用与原理】
 *   与 Zustand 路线中的 `twinMessages` / `twinSessionId` / `isTwinThinking` 字段完全对称，
 *   使用 RTK `createSlice` 独立拆分 AI 对话状态，确保每次发送或收到消息时只更新对话子树。
 */

import { TwinRepository } from '@eneisyou/jaxp-lib-common';
import { createSlice } from '@reduxjs/toolkit';

const initialState = {
  /** @type {import('@eneisyou/jaxp-lib-common').TwinChatEntry[]} */
  messages: [TwinRepository.WELCOME_ENTRY],
  /** @type {string | null} */
  sessionId: null,
  /** @type {boolean} */
  isThinking: false,
};

export const twinSlice = createSlice({
  name: 'twin',
  initialState,
  reducers: {
    /**
     * 追加一条用户提问或 AI 回答气泡。
     *
     * @param {typeof initialState} state - Immer 草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<import('@eneisyou/jaxp-lib-common').TwinChatEntry>} action - 聊天气泡对象。
     */
    twinMessageAppended(state, action) {
      // 借助 Immer 安全追加最新用户气泡或 AI 回复气泡。
      state.messages.push(action.payload);
    },
    /**
     * 更新多轮对话关联的会话编号。
     *
     * @param {typeof initialState} state - Immer 草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<string | null>} action - 新会话 ID。
     */
    twinSessionUpdated(state, action) {
      // 保存后端或本地仓储返回的会话 ID，供下一轮追问延续上下文。
      state.sessionId = action.payload;
    },
    /**
     * 切换 AI 思考加载态（同时驱动左侧 3D 舞台说话脉冲光环）。
     *
     * @param {typeof initialState} state - Immer 草稿状态。
     * @param {import('@reduxjs/toolkit').PayloadAction<boolean>} action - 思考开关。
     */
    twinThinkingChanged(state, action) {
      // 同步控制输入发送按钮禁用态与左侧 3D 人物说话光环动画。
      state.isThinking = action.payload;
    },
    /**
     * 重置对话记录并恢复欢迎气泡。
     *
     * @param {typeof initialState} state - Immer 草稿状态。
     */
    twinConversationReset(state) {
      // 恢复到初始单条欢迎语并清空旧会话编号与等待态。
      state.messages = [TwinRepository.WELCOME_ENTRY];
      state.sessionId = null;
      state.isThinking = false;
    },
  },
});

export const {
  twinMessageAppended,
  twinSessionUpdated,
  twinThinkingChanged,
  twinConversationReset,
} = twinSlice.actions;
export const twinReducer = twinSlice.reducer;
