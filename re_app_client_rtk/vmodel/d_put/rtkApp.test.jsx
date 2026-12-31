/**
 * 【文件定位】Redux Toolkit + RTK Query 应用单元测试（re_app_client_rtk/vmodel/d_put/rtkApp.test.jsx）
 *
 * - 所属层级：前端第 4 层 Application（路线 B）-> V 字模型第 4 阶段（PUT 单元测试）。
 * - 【作用与原理】
 *   在零浏览器（`jsdom` + 模拟 `fetch`）环境下完整验证：
 *   1. `App`、`PortfolioShellPage`、`ProjectDetailRouteOverlay` 的路由导航、深链详情与徽标渲染；
 *   2. `flspApi` 的 `likeProject`、`submitVisitorInquiry`（合法与校验失败两分支）、`askDigitalTwin`（空白早退与正常提问）；
 *   3. `uiSlice` 的分类更新、重复点赞去重与提示清空，`twinSlice` 的重置对话；
 *   4. `createAppServices` 默认无参构造、`createBrowserAppRouter` 路由工厂与 `useAppServices` 脱离 Provider 抛错保护。
 * - 【规则级别】《工程规范》 本模块需独立通过 C0（行覆盖率 >= 80%）与 C1（分支覆盖率 >= 70%）门禁。
 */

import { act, fireEvent, render, renderHook, screen, waitFor } from '@testing-library/react';
import { describe, expect, it, vi } from 'vite-plus/test';
import { VisitorRepository } from '@eneisyou/js-lib-common';
import { App } from '../../src/App.jsx';
import { createAppServices, useAppServices } from '../../src/config/appServices.jsx';
import { createAppRouter, createTestRouter } from '../../src/router/appRouter.jsx';
import { flspApi } from '../../src/state/api/flspApi.js';
import { createAppStore } from '../../src/state/store.js';
import {
  categorySelected,
  projectMarkedLiked,
  toastUpdated,
} from '../../src/state/slices/uiSlice.js';
import { twinConversationReset } from '../../src/state/slices/twinSlice.js';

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

describe('re_app_client_rtk', () => {
  it('renders RTK shell, deep-link detail, optimistic like, ask twin, and slice reducers', async () => {
    const services = createOfflineServices();
    const store = createAppStore(services);
    const router = createTestRouter('/projects/flsp-monorepo');
    render(<App services={services} store={store} router={router} />);

    // 确认路线 B 专属徽标与详情页返回按钮正常渲染。
    expect(await screen.findByText('Redux Toolkit')).toBeInTheDocument();
    expect(screen.getByTestId('flsp.project.detail.back')).toBeInTheDocument();

    // 点赞后确认 Redux ui.likedSlugs 记录目标 slug，再次派发相同 slug 覆盖去重假分支。
    fireEvent.click(screen.getByTestId('flsp.project.detail.like'));
    await waitFor(() => {
      expect(store.getState().ui.likedSlugs).toContain('flsp-monorepo');
    });
    store.dispatch(projectMarkedLiked('flsp-monorepo'));
    expect(store.getState().ui.likedSlugs.filter((s) => s === 'flsp-monorepo')).toHaveLength(1);

    // 在详情页点击「问 AI 分身」，确认自动回到首页并产生用户与助手双气泡。
    fireEvent.click(screen.getByTestId('flsp.project.detail.ask_twin'));
    await waitFor(() => {
      expect(store.getState().twin.messages.length).toBeGreaterThanOrEqual(2);
    });

    // 验证空白提问早退分支不会额外添加消息气泡。
    const beforeBlank = store.getState().twin.messages.length;
    await store.dispatch(flspApi.endpoints.askDigitalTwin.initiate('   '));
    expect(store.getState().twin.messages).toHaveLength(beforeBlank);

    // 验证 RTK Query 访客提交校验失败分支（不写留言墙，只弹校验提示）。
    const invalidOutcome = await store
      .dispatch(
        flspApi.endpoints.submitVisitorInquiry.initiate({
          visitorName: ' ',
          company: '',
          messageType: 'INTERVIEW_INVITE',
          content: '',
        }),
      )
      .unwrap();
    expect(invalidOutcome?.isValid).toBe(false);

    // 验证 RTK Query 合法表单提交（回退演示提示并更新底部提示条）。
    await store.dispatch(
      flspApi.endpoints.submitVisitorInquiry.initiate({
        visitorName: 'RTK Tester',
        company: 'Tokyo Lab',
        messageType: 'INTERVIEW_INVITE',
        content: '想聊聊架构职位',
      }),
    );
    expect(store.getState().ui.toastNotice).toBe(VisitorRepository.DEMO_SUBMIT_FEEDBACK);
    expect(await screen.findByTestId('flsp.toast.notice')).toHaveTextContent(
      VisitorRepository.DEMO_SUBMIT_FEEDBACK,
    );

    // 验证 uiSlice 分类切换、提示关闭与 twinSlice 对话重置。
    store.dispatch(categorySelected('React / Vite+'));
    expect(store.getState().ui.selectedCategory).toBe('React / Vite+');
    store.dispatch(toastUpdated(null));
    store.dispatch(twinConversationReset());
    expect(store.getState().twin.messages).toHaveLength(1);
  });

  it('covers homepage navigation callbacks, default factories, and missing provider guard', async () => {
    // 验证无参 `createAppServices()` 与浏览器路由工厂函数 `createAppRouter()` 可正常工作。
    expect(createAppServices().apiClient).toBeTruthy();
    expect(createAppRouter().routes.length).toBeGreaterThan(0);

    // 验证在 AppServicesProvider 外部调用 useAppServices 会明确抛错提醒开发者。
    expect(() => renderHook(() => useAppServices())).toThrow(
      'useAppServices 必须在 AppServicesProvider 内部调用',
    );

    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 500 });
    window.dispatchEvent(new Event('resize'));
    try {
      const services = createOfflineServices();
      const store = createAppStore(services);
      const router = createTestRouter('/projects/flsp-monorepo');
      render(<App services={services} store={store} router={router} />);

      expect(await screen.findByText('Redux Toolkit')).toBeInTheDocument();
      // 先从详情页返回首页，触发 PortfolioShellView 直接停靠 Stage 4 面板（避免等待滚轮动画）。
      fireEvent.click(screen.getByTestId('flsp.project.detail.back'));
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/');
      });

      // 首页项目行点赞与打开详情子路由，覆盖 PortfolioShellPage 的全部回调。
      fireEvent.click(screen.getAllByTestId('flsp.project.like.flsp-monorepo')[0]);
      await waitFor(() => {
        expect(store.getState().ui.likedSlugs).toContain('flsp-monorepo');
      });
      fireEvent.click(screen.getAllByTestId('flsp.project.row.flsp-monorepo')[0]);
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/projects/flsp-monorepo');
      });
      fireEvent.click(screen.getByTestId('flsp.project.detail.back'));
      await waitFor(() => {
        expect(router.state.location.pathname).toBe('/');
      });

      // 切换到 04 分身标签提问后点击重置，并验证底部轻提示关闭回调。
      const twinTabs = screen.getAllByRole('button', { name: '04 分身' });
      fireEvent.click(twinTabs[twinTabs.length - 1]);
      fireEvent.change(screen.getByTestId('flsp.twin.input'), {
        target: { value: '请介绍一下 JPA 路线' },
      });
      fireEvent.click(screen.getByTestId('flsp.twin.send'));
      await waitFor(() => {
        expect(store.getState().twin.messages.length).toBeGreaterThanOrEqual(2);
      });
      fireEvent.click(screen.getByTestId('flsp.twin.reset'));
      expect(store.getState().twin.messages).toHaveLength(1);

      act(() => {
        store.dispatch(toastUpdated(VisitorRepository.DEMO_SUBMIT_FEEDBACK));
      });
      fireEvent.click(await screen.findByText('关闭'));
      expect(store.getState().ui.toastNotice).toBeNull();
    } finally {
      Object.defineProperty(window, 'innerWidth', { configurable: true, value: 1440 });
      window.dispatchEvent(new Event('resize'));
    }
  });
});
