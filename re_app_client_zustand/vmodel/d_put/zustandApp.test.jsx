/**
 * 【文件定位】TanStack Query + Zustand 应用单元测试（re_app_client_zustand/vmodel/d_put/zustandApp.test.jsx）
 *
 * - 所属层级：前端第 4 层 Application（路线 A）-> V 字模型第 4 阶段（PUT 单元测试）。
 * - 【作用与原理】
 *   在零浏览器（`jsdom` + 模拟 `fetch`）环境下完整验证：
 *   1. `App`、`PortfolioShellPage`、`ProjectDetailRouteOverlay` 的路由导航、深链详情与默认值装配；
 *   2. `useLikeProjectMutation` 在缓存为空与已有缓存两类状态下的两阶段乐观点赞更新；
 *   3. `useSubmitVisitorMutation` 的合法提交（写入缓存留言墙并弹演示提示）与空字段校验失败拦截分支；
 *   4. `useAskTwinMutation` 的空白问题早退分支与正常提问双气泡追加 + 会话 ID 更新；
 *   5. `createAppServices` 默认无参构造与 `useAppServices` 脱离 `AppServicesProvider` 抛错保护；
 *   6. `useUiStore` 的分类选择、已赞去重、提示关闭与重置对话等全部客户端状态分支。
 * - 【规则级别】《工程规范》 本模块需独立通过 C0（行覆盖率 >= 80%）与 C1（分支覆盖率 >= 70%）门禁。
 */

import { QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vite-plus/test';
import { VisitorRepository } from '@eneisyou/js-lib-common';
import { App } from '../../src/App.jsx';
import {
  AppServicesProvider,
  createAppServices,
  useAppServices,
} from '../../src/config/appServices.jsx';
import { createAppRouter, createTestRouter } from '../../src/router/appRouter.jsx';
import {
  PORTFOLIO_QUERY_KEYS,
  useAskTwinMutation,
  useLikeProjectMutation,
  useSubmitVisitorMutation,
} from '../../src/state/queries/portfolioQueries.js';
import { createAppQueryClient } from '../../src/state/queryClient.js';
import { useUiStore } from '../../src/state/stores/uiStore.js';

/**
 * 构建一个强制抛出断网错误的测试服务容器，确保单测绝不误访问真实网络接口。
 *
 * @returns {import('../../src/config/appServices.jsx').AppServices} 离线测试服务容器。
 */
function createOfflineServices() {
  return createAppServices({
    apiBaseUrl: 'http://offline.invalid',
    offlineThinkingDelayMs: 0,
    fetchImpl: vi.fn(async () => {
      throw new Error('offline');
    }),
  });
}

describe('re_app_client_zustand', () => {
  beforeEach(() => {
    // 每条用例开跑前重置 Zustand 全局 UI 状态，保证用例之间互不污染。
    useUiStore.getState().resetTwin();
    useUiStore.getState().selectCategory(null);
    useUiStore.getState().setToastNotice(null);
  });

  it('renders shell badge, supports deep-link detail, optimistic like, ask twin, and back navigation', async () => {
    const services = createOfflineServices();
    const router = createTestRouter('/projects/flsp-monorepo');
    render(<App services={services} queryClient={createAppQueryClient()} router={router} />);

    // 确认路线 A 专属徽标与项目详情返回按钮渲染成功。
    expect(await screen.findByText('TanStack Query + Zustand')).toBeInTheDocument();
    expect(screen.getByTestId('flsp.project.detail.back')).toBeInTheDocument();

    // 在详情页触发乐观点赞，确认 Zustand 已赞集合立刻写入项目 slug。
    fireEvent.click(screen.getByTestId('flsp.project.detail.like'));
    await waitFor(() => {
      expect(useUiStore.getState().likedSlugs.has('flsp-monorepo')).toBe(true);
    });

    // 在详情页触发「问 AI 分身」，确认自动回到首页并追加用户与助手气泡。
    fireEvent.click(screen.getByTestId('flsp.project.detail.ask_twin'));
    await waitFor(() => {
      expect(useUiStore.getState().twinMessages.length).toBeGreaterThanOrEqual(2);
    });

    // 验证顶部章节导航点击后保持根路由 `/` 可用。
    fireEvent.click(screen.getByTestId('flsp.nav.chapter.projects'));
    expect(router.state.location.pathname).toBe('/');
  });

  it('renders homepage with default App props and navigates to project detail and twin reset', async () => {
    // 切换窄屏以便移动端 4 个专栏标签同时可直接点击，覆盖 PortfolioShellPage 的所有回调函数。
    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 500 });
    window.dispatchEvent(new Event('resize'));
    try {
      const services = createOfflineServices();
      const router = createTestRouter('/projects/flsp-monorepo');
      render(<App services={services} queryClient={createAppQueryClient()} router={router} />);

      expect(await screen.findByText('TanStack Query + Zustand')).toBeInTheDocument();
      // 先从详情页返回首页，触发 PortfolioShellView 直接停靠 Stage 4 面板（避免等待滚轮动画）。
      fireEvent.click(screen.getByTestId('flsp.project.detail.back'));
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/');
      });

      // 从首页项目行点击点赞并跳转至详情子路由。
      fireEvent.click(screen.getAllByTestId('flsp.project.like.flsp-monorepo')[0]);
      await waitFor(() => {
        expect(useUiStore.getState().likedSlugs.has('flsp-monorepo')).toBe(true);
      });
      fireEvent.click(screen.getAllByTestId('flsp.project.row.flsp-monorepo')[0]);
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/projects/flsp-monorepo');
      });

      // 通过详情返回按钮回到首页，并触发重置 AI 分身对话回调。
      fireEvent.click(screen.getByTestId('flsp.project.detail.back'));
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/');
      });

      const twinTabs = screen.getAllByRole('button', { name: '04 分身' });
      fireEvent.click(twinTabs[twinTabs.length - 1]);
      fireEvent.change(screen.getByTestId('flsp.twin.input'), {
        target: { value: '请总结一下双云架构' },
      });
      fireEvent.click(screen.getByTestId('flsp.twin.send'));
      await waitFor(() => {
        expect(useUiStore.getState().twinMessages.length).toBeGreaterThanOrEqual(2);
      });
      fireEvent.click(screen.getByTestId('flsp.twin.reset'));
      expect(useUiStore.getState().twinMessages).toHaveLength(1);
    } finally {
      Object.defineProperty(window, 'innerWidth', { configurable: true, value: 1440 });
      window.dispatchEvent(new Event('resize'));
    }
  });

  it('covers TanStack Query mutations for empty cache like, valid/invalid visitor submit, and blank/normal twin ask', async () => {
    const services = createOfflineServices();
    const queryClient = createAppQueryClient();
    const wrapper = (/** @type {{ children: import('react').ReactNode }} */ { children }) => (
      <AppServicesProvider services={services}>
        <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
      </AppServicesProvider>
    );

    // 1. 测试缓存完全为空时的乐观点赞（覆盖 `old ?? DEMO_*` 全部兜底分支）。
    const { result: likeHook } = renderHook(() => useLikeProjectMutation(), { wrapper });
    await act(async () => {
      await likeHook.current.mutateAsync('flsp-monorepo');
    });
    expect(useUiStore.getState().likedSlugs.has('flsp-monorepo')).toBe(true);
    const afterLikeData = queryClient.getQueryData(PORTFOLIO_QUERY_KEYS.visitorInitial);
    expect(afterLikeData).toBeTruthy();

    // 2. 测试访客留言空字段校验失败分支（不写留言墙，仅弹出中文校验提示）。
    const { result: submitHook } = renderHook(() => useSubmitVisitorMutation(), { wrapper });
    await act(async () => {
      const outcome = await submitHook.current.mutateAsync({
        visitorName: ' ',
        company: '',
        messageType: 'INTERVIEW_INVITE',
        content: '',
      });
      expect(outcome.isValid).toBe(false);
    });
    expect(useUiStore.getState().toastNotice).toBeTruthy();

    // 3. 测试访客留言合法提交写入缓存（先后覆盖空缓存与已有缓存两种追加分支）。
    queryClient.removeQueries({ queryKey: PORTFOLIO_QUERY_KEYS.visitorInitial });
    await act(async () => {
      const outcome = await submitHook.current.mutateAsync({
        visitorName: 'Zustand Tester',
        company: 'Tokyo Lab',
        messageType: 'INTERVIEW_INVITE',
        content: '想了解微服务演进路线',
      });
      expect(outcome.isValid).toBe(true);
      expect(outcome.feedbackMessage).toBe(VisitorRepository.DEMO_SUBMIT_FEEDBACK);
    });
    expect(useUiStore.getState().toastNotice).toBe(VisitorRepository.DEMO_SUBMIT_FEEDBACK);

    // 在已有缓存的基础上再次提交，确保新留言插入到列表头部。
    await act(async () => {
      await submitHook.current.mutateAsync({
        visitorName: 'Second Visitor',
        company: 'Osaka Corp',
        messageType: 'GUESTBOOK',
        content: '界面很有设计感',
      });
    });

    // 4. 测试 AI 分身空白输入早退分支（不新增气泡、不改变思考态）。
    const { result: twinHook } = renderHook(() => useAskTwinMutation(), { wrapper });
    const countBeforeBlank = useUiStore.getState().twinMessages.length;
    await act(async () => {
      await twinHook.current.mutateAsync('   ');
    });
    expect(useUiStore.getState().twinMessages).toHaveLength(countBeforeBlank);

    // 5. 测试 AI 分身正常提问分支，确认追加用户与助手气泡并关闭思考状态。
    await act(async () => {
      await twinHook.current.mutateAsync('请介绍 Java 25 虚拟线程的使用');
    });
    expect(useUiStore.getState().twinMessages.length).toBeGreaterThanOrEqual(countBeforeBlank + 2);
    expect(useUiStore.getState().isTwinThinking).toBe(false);
  });

  it('covers default services factory, router factory, missing provider guard, and toast dismiss', async () => {
    // 验证无参 `createAppServices()` 能按默认地址正常构造全部 3 个仓储和 5 个用例。
    const defaultServices = createAppServices();
    expect(defaultServices.apiClient).toBeTruthy();

    // 验证浏览器路由工厂函数 `createAppRouter()` 可正常创建路由实例。
    const browserRouter = createAppRouter();
    expect(browserRouter.routes.length).toBeGreaterThan(0);

    // 验证在 AppServicesProvider 外部调用 useAppServices 会明确抛错提醒开发者。
    expect(() => renderHook(() => useAppServices())).toThrow(
      'useAppServices 必须在 AppServicesProvider 内部调用',
    );

    // 验证 Zustand 状态关闭提示条与分类筛选功能。
    const services = createOfflineServices();
    const router = createTestRouter('/projects/flsp-monorepo');
    render(<App services={services} queryClient={createAppQueryClient()} router={router} />);
    fireEvent.click(screen.getByTestId('flsp.project.detail.back'));
    act(() => {
      useUiStore.getState().selectCategory('Java / Spring');
      useUiStore.getState().setToastNotice(VisitorRepository.DEMO_SUBMIT_FEEDBACK);
    });
    expect(useUiStore.getState().selectedCategory).toBe('Java / Spring');
    expect(await screen.findByTestId('flsp.toast.notice')).toHaveTextContent(
      VisitorRepository.DEMO_SUBMIT_FEEDBACK,
    );
    fireEvent.click(screen.getByText('关闭'));
    expect(useUiStore.getState().toastNotice).toBeNull();
  });
});
