/**
 * 【文件定位】TanStack Query 简历/访客/AI 查询与变更 Hooks（react/app_zustand/src/state/queries/portfolioQueries.js）
 *
 * - 所属层级：前端第 4 层 Application -> 服务端状态层（TanStack Query v5）。
 * - 【作用与原理】
 *   将 `lib_common` 提供的 5 个纯业务用例封装为声明式 Hooks，
 *   并在项目点赞变更中利用 `queryClient.setQueryData` 完成零闪烁乐观更新。
 */

/** @import { SubmitVisitorMessageRequest, VisitorInitialResult } from '@eneisyou/jaxp-lib-common' */
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  DEMO_ANALYTICS,
  DEMO_BUNDLE,
  DEMO_INITIAL_PROJECT_STATS,
  DEMO_VISITOR_MESSAGES,
  TwinRepository,
} from '@eneisyou/jaxp-lib-common';
import { useAppServices } from '../../config/appServices.jsx';
import { useUiStore } from '../stores/uiStore.js';

export const PORTFOLIO_QUERY_KEYS = Object.freeze({
  resumeOverview: Object.freeze(['resume', 'overview']),
  visitorInitial: Object.freeze(['visitor', 'initial']),
  twinSuggestions: Object.freeze(['twin', 'suggestions']),
});

/**
 * 查询并缓存首屏简历总览数据（已由 `LoadResumeOverviewUseCase` 排序并提取分类清单）。
 *
 * @returns {import('@tanstack/react-query').UseQueryResult<import('@eneisyou/jaxp-lib-common').ResumeOverviewResult>} TanStack 查询结果对象。
 */
export function useResumeOverviewQuery() {
  const { loadResumeOverviewUseCase } = useAppServices();
  return useQuery({
    queryKey: PORTFOLIO_QUERY_KEYS.resumeOverview,
    queryFn: () => loadResumeOverviewUseCase.execute(),
    // 使用离线演示常量作为 placeholderData，首屏零白屏立即展示完整 3D 页面骨架。
    placeholderData: {
      bundle: DEMO_BUNDLE,
      analytics: DEMO_ANALYTICS,
      skillCategories: ['全部', 'Java / Spring', 'React / Vite+', 'Cloud & AI'],
      isDemoMode: true,
      notice: null,
    },
  });
}

/**
 * 查询并缓存公开访客留言墙与按 `slug` 索引的项目点赞统计表。
 *
 * @returns {import('@tanstack/react-query').UseQueryResult<import('@eneisyou/jaxp-lib-common').VisitorInitialResult>} TanStack 查询结果对象。
 */
export function useVisitorInitialQuery() {
  const { visitorRepository } = useAppServices();
  return useQuery({
    queryKey: PORTFOLIO_QUERY_KEYS.visitorInitial,
    queryFn: () => visitorRepository.loadInitialData(),
    placeholderData: {
      messages: DEMO_VISITOR_MESSAGES,
      projectStats: DEMO_INITIAL_PROJECT_STATS,
      isDemoMode: true,
    },
  });
}

/**
 * 查询并缓存 AI 数字分身快捷推荐提问列表。
 *
 * @returns {import('@tanstack/react-query').UseQueryResult<readonly string[]>} TanStack 查询结果对象。
 */
export function useTwinSuggestionsQuery() {
  const { twinRepository } = useAppServices();
  return useQuery({
    queryKey: PORTFOLIO_QUERY_KEYS.twinSuggestions,
    queryFn: () => twinRepository.loadSuggestedQuestions(),
    placeholderData: TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
  });
}

/**
 * 两阶段项目乐观点赞 Mutation Hook：先立刻在缓存里把计数 +1 并高亮按钮，再异步请求后端原子接口对齐真实数字。
 *
 * @returns {import('@tanstack/react-query').UseMutationResult<import('@eneisyou/jaxp-lib-common').ProjectLikeStatsDto, Error, string>} 点赞 Mutation 对象。
 */
export function useLikeProjectMutation() {
  const { toggleProjectLikeUseCase } = useAppServices();
  const queryClient = useQueryClient();
  const markLiked = useUiStore((s) => s.markLiked);

  return useMutation({
    mutationFn: async (slug) => {
      const current = /** @type {VisitorInitialResult | undefined} */ (
        queryClient.getQueryData(PORTFOLIO_QUERY_KEYS.visitorInitial)
      );
      const currentStats = current?.projectStats ?? DEMO_INITIAL_PROJECT_STATS;
      const optimisticStats = toggleProjectLikeUseCase.buildOptimisticStats({
        slug,
        currentStats,
      });
      // 第一阶段：同步更新本地缓存与已赞高亮集合，界面即时响应无延迟。
      markLiked(slug);
      queryClient.setQueryData(
        PORTFOLIO_QUERY_KEYS.visitorInitial,
        (/** @type {VisitorInitialResult | undefined} */ old) => ({
          messages: old?.messages ?? DEMO_VISITOR_MESSAGES,
          projectStats: {
            ...(old?.projectStats ?? DEMO_INITIAL_PROJECT_STATS),
            [slug]: optimisticStats,
          },
          isDemoMode: old?.isDemoMode ?? false,
        }),
      );
      // 第二阶段：异步同步后端原子点赞计数（断网时由仓储原样返回乐观快照）。
      const synced = await toggleProjectLikeUseCase.syncWithServer({ slug, optimisticStats });
      queryClient.setQueryData(
        PORTFOLIO_QUERY_KEYS.visitorInitial,
        (/** @type {VisitorInitialResult | undefined} */ old) => ({
          messages: old?.messages ?? DEMO_VISITOR_MESSAGES,
          projectStats: {
            ...(old?.projectStats ?? DEMO_INITIAL_PROJECT_STATS),
            [slug]: synced,
          },
          isDemoMode: old?.isDemoMode ?? false,
        }),
      );
      return synced;
    },
  });
}

/**
 * 提交访客留言或面试邀约 Mutation Hook：校验通过后追加进缓存留言墙并弹出统一中文反馈提示条。
 *
 * @returns {import('@tanstack/react-query').UseMutationResult<import('@eneisyou/jaxp-lib-common').SubmitVisitorInquiryOutcome, Error, SubmitVisitorMessageRequest>} 提交留言 Mutation 对象。
 */
export function useSubmitVisitorMutation() {
  const { submitVisitorInquiryUseCase } = useAppServices();
  const queryClient = useQueryClient();
  const setToastNotice = useUiStore((s) => s.setToastNotice);

  return useMutation({
    mutationFn: (request) => submitVisitorInquiryUseCase.execute(request),
    onSuccess: (outcome) => {
      setToastNotice(outcome.feedbackMessage);
      if (outcome.isValid && outcome.submission) {
        const created = outcome.submission.message;
        queryClient.setQueryData(
          PORTFOLIO_QUERY_KEYS.visitorInitial,
          (/** @type {VisitorInitialResult | undefined} */ old) => ({
            messages: [created, ...(old?.messages ?? DEMO_VISITOR_MESSAGES)],
            projectStats: old?.projectStats ?? DEMO_INITIAL_PROJECT_STATS,
            isDemoMode: outcome.submission?.isDemoMode ?? false,
          }),
        );
      }
    },
  });
}

/**
 * 向 AI 数字分身发起两阶段提问 Mutation Hook：先上屏用户气泡并点亮思考光环，再追加 AI 回复气泡。
 *
 * @returns {import('@tanstack/react-query').UseMutationResult<void, Error, string>} 提问 Mutation 对象。
 */
export function useAskTwinMutation() {
  const { askDigitalTwinUseCase } = useAppServices();
  const appendTwinEntry = useUiStore((s) => s.appendTwinEntry);
  const setTwinSessionId = useUiStore((s) => s.setTwinSessionId);
  const setTwinThinking = useUiStore((s) => s.setTwinThinking);

  return useMutation({
    mutationFn: async (rawQuestion) => {
      const userEntry = askDigitalTwinUseCase.buildUserEntry(rawQuestion);
      if (!userEntry) return;
      appendTwinEntry(userEntry);
      setTwinThinking(true);
      try {
        const currentSessionId = useUiStore.getState().twinSessionId;
        const turn = await askDigitalTwinUseCase.fetchAssistantTurn({
          question: userEntry.content,
          sessionId: currentSessionId,
        });
        setTwinSessionId(turn.sessionId);
        appendTwinEntry(turn.assistantEntry);
      } finally {
        setTwinThinking(false);
      }
    },
  });
}
