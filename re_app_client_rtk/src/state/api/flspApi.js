/**
 * 【文件定位】RTK Query 服务端状态与缓存 API 定义（re_app_client_rtk/src/state/api/flspApi.js）
 *
 * - 所属层级：前端第 4 层 Application -> RTK Query（`state/api/`）。
 * - 【作用与原理】
 *   与路线 A（TanStack Query）形成直接对照：使用 RTK Query 的 `createApi` + `fakeBaseQuery()`
 *   委托注入到 `extra`（`thunk.extraArgument`）中的 `js_lib_common` 仓储与领域用例，
 *   并在 `likeProject` 中通过 `onQueryStarted` + `updateQueryData` 展示标准的 RTK 乐观点赞缓存更新。
 */

/** @import { AppServices } from '../../config/appServices.jsx' */
import { createApi, fakeBaseQuery } from '@reduxjs/toolkit/query/react';
import { DEMO_INITIAL_PROJECT_STATS, DEMO_VISITOR_MESSAGES } from '@eneisyou/js-lib-common';
import { projectMarkedLiked, toastUpdated } from '../slices/uiSlice.js';
import {
  twinMessageAppended,
  twinSessionUpdated,
  twinThinkingChanged,
} from '../slices/twinSlice.js';

/**
 * 基于 `js_lib_common` 领域用例构建的 RTK Query API 切片。
 */
export const flspApi = createApi({
  reducerPath: 'flspApi',
  baseQuery: fakeBaseQuery(),
  endpoints: (builder) => ({
    /** 加载并排序首屏简历总览数据。 */
    getResumeOverview: builder.query({
      queryFn: async (_arg, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const data = await services.loadResumeOverviewUseCase.execute();
        return { data };
      },
    }),

    /** 加载公开访客留言墙与按 slug 索引的项目统计表。 */
    getVisitorInitial: builder.query({
      queryFn: async (_arg, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const data = await services.visitorRepository.loadInitialData();
        return { data };
      },
    }),

    /** 加载 AI 数字分身推荐快捷提问列表。 */
    getTwinSuggestions: builder.query({
      queryFn: async (_arg, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const data = await services.twinRepository.loadSuggestedQuestions();
        return { data };
      },
    }),

    /** 两阶段乐观点赞：先通过 `updateQueryData` 立刻加一并高亮，再同步后端真实计数。 */
    likeProject: builder.mutation({
      queryFn: async (slug, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const state = /** @type {any} */ (api.getState());
        const cached = flspApi.endpoints.getVisitorInitial.select(undefined)(state)?.data;
        const currentStats = cached?.projectStats ?? DEMO_INITIAL_PROJECT_STATS;
        const optimisticStats = services.toggleProjectLikeUseCase.buildOptimisticStats({
          slug,
          currentStats,
        });
        api.dispatch(projectMarkedLiked(slug));
        api.dispatch(
          flspApi.util.updateQueryData('getVisitorInitial', undefined, (draft) => {
            // 为兼容 TypeScript 7 对 Readonly<Record<...>> 的严格索引检查，使用对象展开生成新引用替代直接索引赋值。
            draft.projectStats = {
              ...(draft.projectStats ?? DEMO_INITIAL_PROJECT_STATS),
              [slug]: optimisticStats,
            };
          }),
        );
        const synced = await services.toggleProjectLikeUseCase.syncWithServer({
          slug,
          optimisticStats,
        });
        api.dispatch(
          flspApi.util.updateQueryData('getVisitorInitial', undefined, (draft) => {
            draft.projectStats = {
              ...(draft.projectStats ?? DEMO_INITIAL_PROJECT_STATS),
              [slug]: synced,
            };
          }),
        );
        return { data: synced };
      },
    }),

    /** 校验并提交访客留言/邀约，成功后更新缓存留言墙并弹出统一中文提示。 */
    submitVisitorInquiry: builder.mutation({
      queryFn: async (request, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const outcome = await services.submitVisitorInquiryUseCase.execute(request);
        api.dispatch(toastUpdated(outcome.feedbackMessage));
        if (outcome.isValid && outcome.submission) {
          const created = outcome.submission.message;
          api.dispatch(
            flspApi.util.updateQueryData('getVisitorInitial', undefined, (draft) => {
              const list = draft.messages ? [...draft.messages] : [...DEMO_VISITOR_MESSAGES];
              draft.messages = [created, ...list];
              draft.isDemoMode = outcome.submission?.isDemoMode ?? false;
            }),
          );
        }
        return { data: outcome };
      },
    }),

    /** 两阶段向 AI 数字分身发起提问并追加用户与 AI 双气泡。 */
    askDigitalTwin: builder.mutation({
      queryFn: async (rawQuestion, api) => {
        const services = /** @type {AppServices} */ (api.extra);
        const userEntry = services.askDigitalTwinUseCase.buildUserEntry(rawQuestion);
        if (!userEntry) {
          return { data: null };
        }
        api.dispatch(twinMessageAppended(userEntry));
        api.dispatch(twinThinkingChanged(true));
        try {
          const state = /** @type {any} */ (api.getState());
          const turn = await services.askDigitalTwinUseCase.fetchAssistantTurn({
            question: userEntry.content,
            sessionId: state.twin.sessionId,
          });
          api.dispatch(twinSessionUpdated(turn.sessionId));
          api.dispatch(twinMessageAppended(turn.assistantEntry));
          return { data: turn };
        } finally {
          api.dispatch(twinThinkingChanged(false));
        }
      },
    }),
  }),
});

export const {
  useAskDigitalTwinMutation,
  useGetResumeOverviewQuery,
  useGetTwinSuggestionsQuery,
  useGetVisitorInitialQuery,
  useLikeProjectMutation,
  useSubmitVisitorInquiryMutation,
} = flspApi;
