/**
 * 【文件定位】Zustand 客户端薄连接主外壳与项目详情路由覆盖层（react/app_zustand/src/pages/PortfolioShellPage.jsx）
 *
 * - 所属层级：前端第 4 层 Application -> 路由页面薄连接层（`pages/`）。
 * - 【作用与原理】
 *   仅负责把 TanStack Query 查询结果、Zustand UI 状态和 React Router v8 导航方法接给纯展示组件 `PortfolioShellView`，
 *   自身不包含任何复杂视觉布局或业务规则计算。
 */

import { useMemo } from 'react';
import { useNavigate, useOutlet, useParams } from 'react-router';
import {
  DEMO_ANALYTICS,
  DEMO_BUNDLE,
  DEMO_INITIAL_PROJECT_STATS,
  DEMO_VISITOR_MESSAGES,
  TwinRepository,
} from '@eneisyou/jaxp-lib-common';
import {
  PortfolioShellView,
  ScopedProjectDetailView,
  resolveProjectBySlug,
} from '@eneisyou/jaxp-lib-ui';
import { useAppServices } from '../config/appServices.jsx';
import {
  useAskTwinMutation,
  useLikeProjectMutation,
  useResumeOverviewQuery,
  useSubmitVisitorMutation,
  useTwinSuggestionsQuery,
  useVisitorInitialQuery,
} from '../state/queries/portfolioQueries.js';
import { useUiStore } from '../state/stores/uiStore.js';

/**
 * 嵌套保活主外壳页面：在 `/` 与 `/projects/:slug` 间跳转时始终常驻不卸载，保护左侧 28% 3D 舞台状态。
 *
 * @returns {import('react').JSX.Element} 接好状态与路由的主外壳页面元素。
 */
export function PortfolioShellPage() {
  const navigate = useNavigate();
  const outlet = useOutlet();
  const { slug } = useParams();
  const { filterSkillsByCategoryUseCase } = useAppServices();

  const resumeQuery = useResumeOverviewQuery();
  const visitorQuery = useVisitorInitialQuery();
  const suggestionsQuery = useTwinSuggestionsQuery();
  const likeMutation = useLikeProjectMutation();
  const submitMutation = useSubmitVisitorMutation();
  const askTwinMutation = useAskTwinMutation();

  const selectedCategory = useUiStore((s) => s.selectedCategory);
  const likedSlugs = useUiStore((s) => s.likedSlugs);
  const twinMessages = useUiStore((s) => s.twinMessages);
  const isTwinThinking = useUiStore((s) => s.isTwinThinking);
  const toastNotice = useUiStore((s) => s.toastNotice);
  const selectCategory = useUiStore((s) => s.selectCategory);
  const resetTwin = useUiStore((s) => s.resetTwin);
  const setToastNotice = useUiStore((s) => s.setToastNotice);

  const bundle = resumeQuery.data?.bundle ?? DEMO_BUNDLE;
  const analytics = resumeQuery.data?.analytics ?? DEMO_ANALYTICS;
  const skillCategories = resumeQuery.data?.skillCategories ?? [
    '全部',
    'Java / Spring',
    'React / Vite+',
    'Cloud & AI',
  ];

  // 使用纯领域用例派生筛选并排序后的技能数组。
  const filteredSkills = useMemo(
    () =>
      filterSkillsByCategoryUseCase.execute({
        allSkills: bundle.skills,
        selectedCategory,
      }),
    [bundle.skills, filterSkillsByCategoryUseCase, selectedCategory],
  );

  return (
    <PortfolioShellView
      bundle={bundle}
      analytics={analytics}
      skillCategories={skillCategories}
      filteredSkills={filteredSkills}
      isLoading={resumeQuery.isFetching || visitorQuery.isFetching}
      selectedCategory={selectedCategory}
      onCategorySelected={selectCategory}
      visitorMessages={visitorQuery.data?.messages ?? DEMO_VISITOR_MESSAGES}
      projectStats={visitorQuery.data?.projectStats ?? DEMO_INITIAL_PROJECT_STATS}
      likedSlugs={likedSlugs}
      isSubmittingVisitor={submitMutation.isPending}
      onSubmitVisitorMessage={(request) => submitMutation.mutateAsync(request)}
      onLikeProject={(projectSlug) => likeMutation.mutate(projectSlug)}
      twinMessages={twinMessages}
      isTwinThinking={isTwinThinking}
      suggestedQuestions={suggestionsQuery.data ?? TwinRepository.DEFAULT_SUGGESTED_QUESTIONS}
      onAskTwin={(question) => askTwinMutation.mutate(question)}
      onResetTwin={resetTwin}
      activeProjectSlug={slug ?? null}
      // React Router v8 在 index 子路由下 useOutlet() 仍可能返回空包装元素，因此仅在存在 :slug 时传入详情覆盖层。
      detailOverlay={slug ? outlet : null}
      onOpenProjectDetail={(project) => navigate(`/projects/${encodeURIComponent(project.slug)}`)}
      onCloseProjectDetail={() => navigate('/')}
      stateBadgeLabel="TanStack Query + Zustand"
      toastNotice={toastNotice}
      onDismissToast={() => setToastNotice(null)}
    />
  );
}

/**
 * 右侧局域项目详情子路由覆盖层（由 React Router v8 `<Outlet />` 原地渲染在右侧 72% 面板内）。
 *
 * @returns {import('react').JSX.Element} 局域项目详情视图元素。
 */
export function ProjectDetailRouteOverlay() {
  const { slug = '' } = useParams();
  const navigate = useNavigate();
  const resumeQuery = useResumeOverviewQuery();
  const visitorQuery = useVisitorInitialQuery();
  const likeMutation = useLikeProjectMutation();
  const askTwinMutation = useAskTwinMutation();
  const likedSlugs = useUiStore((s) => s.likedSlugs);

  const projects = resumeQuery.data?.bundle.projects ?? DEMO_BUNDLE.projects;
  const project = resolveProjectBySlug(slug, projects);
  const stats =
    (visitorQuery.data?.projectStats ?? DEMO_INITIAL_PROJECT_STATS)[project.slug] ?? null;

  return (
    <ScopedProjectDetailView
      project={project}
      stats={stats}
      isLiked={likedSlugs.has(project.slug)}
      onBack={() => navigate('/')}
      onLikeProject={() => likeMutation.mutate(project.slug)}
      onAskTwinAboutProject={() => {
        navigate('/');
        askTwinMutation.mutate(`请详细介绍项目《${project.title}》的核心架构与工程亮点？`);
      }}
    />
  );
}
