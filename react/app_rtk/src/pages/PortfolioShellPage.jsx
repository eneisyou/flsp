/**
 * 【文件定位】RTK 客户端薄连接主外壳与项目详情路由覆盖层（react/app_rtk/src/pages/PortfolioShellPage.jsx）
 *
 * - 所属层级：前端第 4 层 Application -> 路由页面薄连接层（`pages/`）。
 */

import { useMemo } from 'react';
import { useDispatch, useSelector } from 'react-redux';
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
  useAskDigitalTwinMutation,
  useGetResumeOverviewQuery,
  useGetTwinSuggestionsQuery,
  useGetVisitorInitialQuery,
  useLikeProjectMutation,
  useSubmitVisitorInquiryMutation,
} from '../state/api/jaxpApi.js';
import { twinConversationReset } from '../state/slices/twinSlice.js';
import { categorySelected, toastUpdated } from '../state/slices/uiSlice.js';

/**
 * 嵌套保活主外壳页面（与 Zustand 路线共享完全相同的 `PortfolioShellView`）。
 *
 * @returns {import('react').JSX.Element} 接好 Redux Toolkit + RTK Query + 路由的主外壳元素。
 */
export function PortfolioShellPage() {
  const navigate = useNavigate();
  const outlet = useOutlet();
  const { slug } = useParams();
  const dispatch = useDispatch();
  const { filterSkillsByCategoryUseCase } = useAppServices();

  const resumeQuery = useGetResumeOverviewQuery(undefined);
  const visitorQuery = useGetVisitorInitialQuery(undefined);
  const suggestionsQuery = useGetTwinSuggestionsQuery(undefined);
  const [likeProject] = useLikeProjectMutation();
  const [submitVisitorInquiry, submitState] = useSubmitVisitorInquiryMutation();
  const [askDigitalTwin] = useAskDigitalTwinMutation();

  const selectedCategory = useSelector((/** @type {any} */ s) => s.ui.selectedCategory);
  const likedSlugList = useSelector((/** @type {any} */ s) => s.ui.likedSlugs);
  const toastNotice = useSelector((/** @type {any} */ s) => s.ui.toastNotice);
  const twinMessages = useSelector((/** @type {any} */ s) => s.twin.messages);
  const isTwinThinking = useSelector((/** @type {any} */ s) => s.twin.isThinking);

  const likedSlugs = useMemo(() => new Set(likedSlugList), [likedSlugList]);
  const bundle = resumeQuery.data?.bundle ?? DEMO_BUNDLE;
  const analytics = resumeQuery.data?.analytics ?? DEMO_ANALYTICS;
  const skillCategories = resumeQuery.data?.skillCategories ?? [
    '全部',
    'Java / Spring',
    'React / Vite+',
    'Cloud & AI',
  ];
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
      onCategorySelected={(cat) => dispatch(categorySelected(cat))}
      visitorMessages={visitorQuery.data?.messages ?? DEMO_VISITOR_MESSAGES}
      projectStats={visitorQuery.data?.projectStats ?? DEMO_INITIAL_PROJECT_STATS}
      likedSlugs={likedSlugs}
      isSubmittingVisitor={submitState.isLoading}
      onSubmitVisitorMessage={(request) => submitVisitorInquiry(request)}
      onLikeProject={(projectSlug) => likeProject(projectSlug)}
      twinMessages={twinMessages}
      isTwinThinking={isTwinThinking}
      suggestedQuestions={suggestionsQuery.data ?? TwinRepository.DEFAULT_SUGGESTED_QUESTIONS}
      onAskTwin={(question) => askDigitalTwin(question)}
      onResetTwin={() => dispatch(twinConversationReset())}
      activeProjectSlug={slug ?? null}
      // React Router v8 在 index 子路由下 useOutlet() 仍可能返回空包装元素，因此仅在存在 :slug 时传入详情覆盖层。
      detailOverlay={slug ? outlet : null}
      onOpenProjectDetail={(project) => navigate(`/projects/${encodeURIComponent(project.slug)}`)}
      onCloseProjectDetail={() => navigate('/')}
      stateBadgeLabel="Redux Toolkit"
      toastNotice={toastNotice}
      onDismissToast={() => dispatch(toastUpdated(null))}
    />
  );
}

/**
 * 右侧局域项目详情子路由覆盖层（RTK 路线）。
 *
 * @returns {import('react').JSX.Element} 局域项目详情元素。
 */
export function ProjectDetailRouteOverlay() {
  const { slug = '' } = useParams();
  const navigate = useNavigate();
  const resumeQuery = useGetResumeOverviewQuery(undefined);
  const visitorQuery = useGetVisitorInitialQuery(undefined);
  const [likeProject] = useLikeProjectMutation();
  const [askDigitalTwin] = useAskDigitalTwinMutation();
  const likedSlugList = useSelector((/** @type {any} */ s) => s.ui.likedSlugs);

  const projects = resumeQuery.data?.bundle.projects ?? DEMO_BUNDLE.projects;
  const project = resolveProjectBySlug(slug, projects);
  const stats =
    (visitorQuery.data?.projectStats ?? DEMO_INITIAL_PROJECT_STATS)[project.slug] ?? null;

  return (
    <ScopedProjectDetailView
      project={project}
      stats={stats}
      isLiked={likedSlugList.includes(project.slug)}
      onBack={() => navigate('/')}
      onLikeProject={() => likeProject(project.slug)}
      onAskTwinAboutProject={() => {
        navigate('/');
        askDigitalTwin(`请详细介绍项目《${project.title}》的核心架构与工程亮点？`);
      }}
    />
  );
}
