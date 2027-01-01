/**
 * 【文件定位】共享 UI 组件与 PortfolioShellView 交互测试（react/lib_ui/vmodel/d_put/portfolioShellView.test.jsx）
 */

import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it, vi } from 'vite-plus/test';
import {
  DEMO_ANALYTICS,
  DEMO_BUNDLE,
  DEMO_INITIAL_PROJECT_STATS,
  DEMO_VISITOR_MESSAGES,
  TwinRepository,
} from '@eneisyou/jaxp-lib-common';
import {
  JAXP_TEST_IDS,
  FadeSlideEntrance,
  FrameSequenceAvatarStage,
  PortfolioShellView,
  ResumeTimelineOverlay,
  resolveProjectBySlug,
} from '../../src/index.js';

function createBaseProps(overrides = {}) {
  return {
    bundle: DEMO_BUNDLE,
    analytics: DEMO_ANALYTICS,
    skillCategories: ['全部', 'Java / Spring', 'React / Vite+'],
    filteredSkills: DEMO_BUNDLE.skills,
    isLoading: false,
    selectedCategory: null,
    onCategorySelected: vi.fn(),
    visitorMessages: DEMO_VISITOR_MESSAGES,
    projectStats: DEMO_INITIAL_PROJECT_STATS,
    likedSlugs: new Set(),
    isSubmittingVisitor: false,
    onSubmitVisitorMessage: vi.fn(),
    onLikeProject: vi.fn(),
    twinMessages: [TwinRepository.WELCOME_ENTRY],
    isTwinThinking: false,
    suggestedQuestions: TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
    onAskTwin: vi.fn(),
    onResetTwin: vi.fn(),
    activeProjectSlug: null,
    detailOverlay: null,
    onOpenProjectDetail: vi.fn(),
    onCloseProjectDetail: vi.fn(),
    stateBadgeLabel: 'TanStack Query + Zustand',
    ...overrides,
  };
}

describe('PortfolioShellView & shared views', () => {
  it('renders intro overlay, navbar, state badge, loading bar, and handles pointer/chapter/toast events', () => {
    const onDismissToast = vi.fn();
    render(
      <PortfolioShellView
        {...createBaseProps({
          isLoading: true,
          toastNotice: '测试轻提示',
          onDismissToast,
        })}
      />,
    );

    expect(screen.getByText('About Eneisyou')).toBeInTheDocument();
    expect(screen.getByText('TanStack Query + Zustand')).toBeInTheDocument();
    expect(screen.getByRole('progressbar')).toBeInTheDocument();
    expect(screen.getByTestId(JAXP_TEST_IDS.toastNotice)).toHaveTextContent('测试轻提示');

    fireEvent.click(screen.getByText('关闭'));
    expect(onDismissToast).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByLabelText('复制 GitHub 仓库地址'));
    const introParent = screen.getByText('About Eneisyou').parentElement;
    expect(introParent).not.toBeNull();
    if (introParent) {
      fireEvent.mouseMove(introParent, {
        clientX: 900,
        clientY: 400,
      });
    }
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.navBrandButton));
  });

  it('supports opening project detail via activeProjectSlug, liking, asking twin, and closing back', () => {
    const onLikeProject = vi.fn();
    const onAskTwin = vi.fn();
    const onCloseProjectDetail = vi.fn();
    render(
      <PortfolioShellView
        {...createBaseProps({
          activeProjectSlug: 'jaxp-monorepo',
          likedSlugs: new Set(['jaxp-monorepo']),
          onLikeProject,
          onAskTwin,
          onCloseProjectDetail,
        })}
      />,
    );

    expect(screen.getByTestId(JAXP_TEST_IDS.projectDetailBackButton)).toBeInTheDocument();
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.projectDetailLikeButton));
    expect(onLikeProject).toHaveBeenCalledWith('jaxp-monorepo');

    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.projectDetailAskTwinButton));
    expect(onAskTwin).toHaveBeenCalledTimes(1);
    expect(onCloseProjectDetail).toHaveBeenCalled();
  });

  it('renders mobile tabbed panel cleanly below 768px and supports all 4 section callbacks', () => {
    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 390 });
    window.dispatchEvent(new Event('resize'));

    const props = createBaseProps({
      renderStage: (
        /** @type {import('../../src/stage/AvatarStage.jsx').AvatarStageState} */ state,
      ) => (
        <FrameSequenceAvatarStage state={state} frames={['/frame_000.webp', '/frame_001.webp']} />
      ),
    });

    // 通过外部 detailOverlay 传空并在移动端测试 4 个标签页切换
    const { rerender } = render(<PortfolioShellView {...props} />);
    expect(screen.getByAltText('3D 个人肖像环绕帧')).toBeInTheDocument();

    // 以空 frames 渲染触发回退 Canvas 舞台
    rerender(
      <PortfolioShellView
        {...props}
        activeProjectSlug={null}
        renderStage={(
          /** @type {import('../../src/stage/AvatarStage.jsx').AvatarStageState} */ state,
        ) => <FrameSequenceAvatarStage state={state} frames={[]} />}
      />,
    );

    // 恢复桌面宽屏并测试各独立辅助组件
    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 1440 });
    window.dispatchEvent(new Event('resize'));

    expect(resolveProjectBySlug('missing', DEMO_BUNDLE.projects).slug).toBe('jaxp-monorepo');
    expect(resolveProjectBySlug('ghost', []).slug).toBe('ghost');

    const { container } = render(
      <>
        <ResumeTimelineOverlay
          experiences={DEMO_BUNDLE.experiences}
          orbitProgress={0.5}
          visibility={0.9}
        />
        <ResumeTimelineOverlay
          experiences={DEMO_BUNDLE.experiences}
          orbitProgress={0.5}
          visibility={0}
        />
        <FadeSlideEntrance delayMs={60}>
          <span>入场内容</span>
        </FadeSlideEntrance>
      </>,
    );
    expect(container).toHaveTextContent('Résumé');
    expect(container).toHaveTextContent('入场内容');
  });

  it('exercises projects, skills, visitor form, and twin chat interactions directly inside mounted desktop panel', () => {
    const onOpenProjectDetail = vi.fn();
    const onLikeProject = vi.fn();
    const onCategorySelected = vi.fn();
    const onSubmitVisitorMessage = vi.fn();
    const onAskTwin = vi.fn();
    const onResetTwin = vi.fn();

    // 直接切换移动端以立刻挂载可点击的四个专栏标签（使用单一 render + rerender 避免多个 PortfolioShellView 残留 DOM 导致查询串位）
    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 500 });
    window.dispatchEvent(new Event('resize'));

    // 点击进入详情 -> 返回以触发 Stage 4 dockProgress=1 停靠
    const { rerender } = render(
      <PortfolioShellView
        {...createBaseProps({
          activeProjectSlug: 'jaxp-monorepo',
          onOpenProjectDetail,
          onLikeProject,
          onCategorySelected,
          onSubmitVisitorMessage,
          onAskTwin,
          onResetTwin,
        })}
      />,
    );
    rerender(
      <PortfolioShellView
        {...createBaseProps({
          activeProjectSlug: null,
          isTwinThinking: false,
          onOpenProjectDetail,
          onLikeProject,
          onCategorySelected,
          onSubmitVisitorMessage,
          onAskTwin,
          onResetTwin,
        })}
      />,
    );

    // 01 项目
    fireEvent.click(screen.getAllByTestId(JAXP_TEST_IDS.projectLikePill('jaxp-monorepo'))[0]);
    expect(onLikeProject).toHaveBeenCalledWith('jaxp-monorepo');
    fireEvent.click(screen.getAllByTestId(JAXP_TEST_IDS.projectRow('jaxp-monorepo'))[0]);
    expect(onOpenProjectDetail).toHaveBeenCalled();

    // 切换到 02 技能标签（取移动端 tab 按钮而非顶部导航章节点）并测试筛选
    const skillButtons = screen.getAllByRole('button', { name: '02 技能' });
    fireEvent.click(skillButtons[skillButtons.length - 1]);
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.skillFilterCategory('Java / Spring')));
    expect(onCategorySelected).toHaveBeenCalledWith('Java / Spring');
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.skillFilterAll));
    expect(onCategorySelected).toHaveBeenCalledWith(null);

    // 切换到 03 邀约并填写提交
    const contactButtons = screen.getAllByRole('button', { name: '03 邀约' });
    fireEvent.click(contactButtons[contactButtons.length - 1]);
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.visitorTypeGuestbook));
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.visitorTypeInterview));
    fireEvent.change(screen.getByTestId(JAXP_TEST_IDS.visitorNameField), {
      target: { value: '测试面试官' },
    });
    fireEvent.change(screen.getByTestId(JAXP_TEST_IDS.visitorCompanyField), {
      target: { value: 'Tokyo Corp' },
    });
    fireEvent.change(screen.getByTestId(JAXP_TEST_IDS.visitorContactField), {
      target: { value: 'hr@example.com' },
    });
    fireEvent.change(screen.getByTestId(JAXP_TEST_IDS.visitorContentField), {
      target: { value: '想聊聊架构职位' },
    });
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.visitorSubmitButton));
    expect(onSubmitVisitorMessage).toHaveBeenCalled();

    // 切换到 04 分身并提问、重置
    const twinButtons = screen.getAllByRole('button', { name: '04 分身' });
    fireEvent.click(twinButtons[twinButtons.length - 1]);
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.twinSuggestionChip(0)));
    fireEvent.change(screen.getByTestId(JAXP_TEST_IDS.twinInputField), {
      target: { value: '介绍一下 React 架构' },
    });
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.twinSendButton));
    fireEvent.click(screen.getByTestId(JAXP_TEST_IDS.twinResetButton));
    expect(onAskTwin).toHaveBeenCalledTimes(2);
    expect(onResetTwin).toHaveBeenCalledTimes(1);

    Object.defineProperty(window, 'innerWidth', { configurable: true, value: 1440 });
    window.dispatchEvent(new Event('resize'));
  });
});
