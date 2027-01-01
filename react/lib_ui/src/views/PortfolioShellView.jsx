/**
 * 【文件定位】全视口四阶段 3D 滚轮叙事共享总外壳视图（react/lib_ui/src/views/PortfolioShellView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 顶层共享外壳（`views/`）。
 * - 【作用与原理】
 *   零状态管理库、零路由库依赖，组合 5 层前后叠加视口：
 *   1. 第 1 层（最底层）：始终常驻不销毁的 3D 舞台（`InteractiveStylizedAvatarStage` 或外部传入自定义渲染器）；
 *   2. 第 2 层：Stage 1 底部无卡片开场文案叠层（随 `introFadeProgress` 淡出）；
 *   3. 第 3 层：Stage 2 无卡片悬浮 `Résumé` 纵向时间线；
 *   4. 第 4 层：Stage 4 滑动杂志面板（桌面右 72% 横滑四专栏 / 移动底 70% 四标签切换），
 *      展开项目详情时在面板内部原地替换显示 `detailOverlay`（左侧 28% 3D 舞台零重建）；
 *   5. 第 5 层（最顶层）：顶部常驻悬浮胶囊导航栏、2px 非阻塞加载细条与悬浮反馈轻提示条。
 */

/** @import { ProjectDto, ProjectLikeStatsDto, ResumeAnalyticsDto, ResumeBundleDto, SubmitVisitorMessageRequest, TwinChatEntry, VisitorMessageDto } from '@eneisyou/jaxp-lib-common' */
import { useEffect, useMemo, useState, useSyncExternalStore } from 'react';
import { FloatingCapsuleNavbar } from '../components/FloatingCapsuleNavbar.jsx';
import { ResumeTimelineOverlay } from '../components/ResumeTimelineOverlay.jsx';
import { InteractiveStylizedAvatarStage } from '../stage/AvatarStage.jsx';
import { NarrativeScrollController } from '../stage/narrativeScrollController.js';
import { ScrollytellingViewport } from '../stage/ScrollytellingViewport.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import { isMobileViewportWidth } from '../theme/jaxpTheme.js';
import { ProjectsSectionView } from './ProjectsSectionView.jsx';
import { ScopedProjectDetailView, resolveProjectBySlug } from './ScopedProjectDetailView.jsx';
import { SkillsSectionView } from './SkillsSectionView.jsx';
import { TwinChatSectionView } from './TwinChatSectionView.jsx';
import { VisitorSectionView } from './VisitorSectionView.jsx';
import styles from './PortfolioShellView.module.css';

const MOBILE_TABS = Object.freeze([
  { key: 'projects', label: '01 项目' },
  { key: 'skills', label: '02 技能' },
  { key: 'contact', label: '03 邀约' },
  { key: 'twin', label: '04 分身' },
]);

/**
 * 全视口四阶段 3D 滚轮叙事共享主视图组件。
 *
 * @param {Object} props - 全部只读数据快照与上行事件回调。
 * @param {ResumeBundleDto} props.bundle - 首屏主简历聚合数据。
 * @param {ResumeAnalyticsDto | null} [props.analytics=null] - 简历统计报表对象。
 * @param {readonly string[]} props.skillCategories - 去重技能分类列表（首项为 `'全部'`）。
 * @param {readonly import('@eneisyou/jaxp-lib-common').SkillDto[]} props.filteredSkills - 经筛选排序后的技能展示数组。
 * @param {boolean} [props.isLoading=false] - 首次拉取数据时在顶部展示 2px 非阻塞加载细条。
 * @param {string | null} [props.selectedCategory=null] - 当前选中的技能分类过滤值。
 * @param {(category: string | null) => void} props.onCategorySelected - 切换技能分类筛选回调。
 * @param {readonly VisitorMessageDto[]} props.visitorMessages - 公开访客留言列表。
 * @param {Readonly<Record<string, ProjectLikeStatsDto>>} props.projectStats - 按 `slug` 索引的项目统计表。
 * @param {ReadonlySet<string>} props.likedSlugs - 当前会话已点过赞的项目集合。
 * @param {boolean} [props.isSubmittingVisitor=false] - 访客表单是否提交中。
 * @param {(req: SubmitVisitorMessageRequest) => void | Promise<unknown>} props.onSubmitVisitorMessage - 提交访客留言回调。
 * @param {(slug: string) => void} props.onLikeProject - 项目点赞回调。
 * @param {readonly TwinChatEntry[]} props.twinMessages - AI 多轮对话记录数组。
 * @param {boolean} [props.isTwinThinking=false] - AI 是否思考中（同时点亮 3D 说话光环）。
 * @param {readonly string[]} props.suggestedQuestions - 推荐快捷提问数组。
 * @param {(question: string) => void} props.onAskTwin - 向 AI 数字分身提问回调。
 * @param {() => void} props.onResetTwin - 重置 AI 对话回调。
 * @param {string | null} [props.activeProjectSlug=null] - 当前打开的局域项目详情 `slug`。
 * @param {import('react').ReactNode} [props.detailOverlay=null] - 外部路由层传入的项目详情覆盖元素。
 * @param {(project: ProjectDto) => void} props.onOpenProjectDetail - 打开项目详情回调。
 * @param {() => void} props.onCloseProjectDetail - 关闭项目详情并返回列表回调。
 * @param {((state: import('../stage/AvatarStage.jsx').AvatarStageState) => import('react').JSX.Element) | null} [props.renderStage=null] - 可选自定义 3D 舞台渲染函数。
 * @param {string | null} [props.stateBadgeLabel=null] - 左下角展示的状态管理方案标识角标。
 * @param {string | null} [props.toastNotice=null] - 可选底部悬浮轻提示文案。
 * @param {() => void} [props.onDismissToast] - 关闭轻提示文案回调。
 * @returns {import('react').JSX.Element} 共享 5 层 3D 叙事主外壳元素。
 */
export function PortfolioShellView({
  bundle,
  analytics = null,
  skillCategories,
  filteredSkills,
  isLoading = false,
  selectedCategory = null,
  onCategorySelected,
  visitorMessages,
  projectStats,
  likedSlugs,
  isSubmittingVisitor = false,
  onSubmitVisitorMessage,
  onLikeProject,
  twinMessages,
  isTwinThinking = false,
  suggestedQuestions,
  onAskTwin,
  onResetTwin,
  activeProjectSlug = null,
  detailOverlay = null,
  onOpenProjectDetail,
  onCloseProjectDetail,
  renderStage = null,
  stateBadgeLabel = null,
  toastNotice = null,
  onDismissToast,
}) {
  const hasActiveDetail = Boolean(detailOverlay) || Boolean(activeProjectSlug);
  // 通过惰性 useState 构造并固定唯一 NarrativeScrollController 实例，避免在渲染期间读写 ref 触发 React Compiler / Oxlint 告警。
  const [controller] = useState(
    () =>
      new NarrativeScrollController({
        // 如果用户直接从 `/projects/:slug` 深链打开站点，初始即停靠在 `projects`（1.90）确保详情面板完整展示。
        initialProgress: hasActiveDetail ? 1.9 : 0.0,
      }),
  );

  const snapshot = useSyncExternalStore(
    (listener) => controller.subscribe(listener),
    () => controller.getSnapshot(),
    () => controller.getSnapshot(),
  );

  const [pointerOffset, setPointerOffset] = useState({ x: 0, y: 0 });
  const [innerScrollHovered, setInnerScrollHovered] = useState(false);
  const [mobileTab, setMobileTab] = useState(0);
  const [viewportWidth, setViewportWidth] = useState(() =>
    typeof window !== 'undefined' ? window.innerWidth : 1440,
  );
  const [localToast, setLocalToast] = useState(/** @type {string | null} */ (null));

  useEffect(() => {
    const handleResize = () => setViewportWidth(window.innerWidth);
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      controller.dispose();
    };
  }, [controller]);

  // 项目详情展开或鼠标悬停于内部滚动列表时锁定外层 3D 滚轮。
  useEffect(() => {
    controller.setLockScroll(hasActiveDetail || innerScrollHovered);
    if (hasActiveDetail && controller.dockProgress < 0.98) {
      controller.animateToChapter('projects');
    }
  }, [controller, hasActiveDetail, innerScrollHovered]);

  const isMobile = isMobileViewportWidth(viewportWidth);
  const cameraPresets = useMemo(
    () => bundle.experiences.map((exp) => exp.cameraPreset),
    [bundle.experiences],
  );
  const activeToast = toastNotice ?? localToast;

  const introOpacity = Math.max(0, Math.min(1, 1 - snapshot.introFadeProgress));
  const timelineIn = Math.max(0, Math.min(1, (snapshot.masterProgress - 0.22) / 0.16));
  const timelineOut = Math.max(0, Math.min(1, 1 - snapshot.dockProgress / 0.55));
  const timelineVisibility = timelineIn * timelineOut;
  const dockEase = 1 - (1 - snapshot.dockProgress) ** 3;

  const stageState = {
    orbitProgress: snapshot.orbitProgress,
    dockProgress: snapshot.dockProgress,
    cameraPreset: controller.activeCameraPreset(cameraPresets),
    pointerOffset,
    isSpeaking: isTwinThinking,
    compactMobileDock: isMobile,
  };

  /**
   * 过滤微小鼠标抖动，避免高刷屏下无谓触发 React 重渲染。
   *
   * @param {{ x: number, y: number }} next - 最新归一化指针向量。
   */
  const handlePointerNormalized = (next) => {
    setPointerOffset((prev) => {
      const dx = next.x - prev.x;
      const dy = next.y - prev.y;
      if (dx * dx + dy * dy <= 0.0004) return prev;
      return next;
    });
  };

  /**
   * 处理顶栏章节点击：关闭详情页、解除内滚锁、同步移动标签并平滑快进/倒放至目标章节。
   *
   * @param {string} chapterKey - 用户点击的目标章节键名。
   */
  const handleChapterSelected = (chapterKey) => {
    if (hasActiveDetail) {
      onCloseProjectDetail();
    }
    setInnerScrollHovered(false);
    controller.setLockScroll(false);

    const tabIndex = MOBILE_TABS.findIndex((t) => t.key === chapterKey);
    if (tabIndex >= 0) {
      setMobileTab(tabIndex);
    }
    controller.animateToChapter(chapterKey);
  };

  /**
   * 处理顶栏 GitHub 按钮点击：复制仓库链接并展示轻提示条。
   */
  const handleGithubTap = () => {
    const url = bundle.profile.githubUrl ?? 'https://github.com/eneisyou/jaxp';
    navigator.clipboard?.writeText(url).catch(() => {});
    setLocalToast(`已复制 GitHub 仓库地址：${url}`);
  };

  const resolvedDetail = (() => {
    if (detailOverlay) return detailOverlay;
    if (!activeProjectSlug) return null;
    const project = resolveProjectBySlug(activeProjectSlug, bundle.projects);
    return (
      <ScopedProjectDetailView
        project={project}
        stats={projectStats[project.slug] ?? null}
        isLiked={likedSlugs.has(project.slug)}
        onBack={onCloseProjectDetail}
        onLikeProject={() => onLikeProject(project.slug)}
        onAskTwinAboutProject={() => {
          handleChapterSelected('twin');
          onAskTwin(`请详细介绍项目《${project.title}》的核心架构与工程亮点？`);
        }}
      />
    );
  })();

  // 桌面端右侧 72% 面板横滑长卷位移计算（单栏宽度取可视面板 78%，露出下一栏边缘提示可横滑）。
  const panelWidth = viewportWidth * 0.72;
  const columnWidth =
    panelWidth < 520 ? panelWidth : Math.max(460, Math.min(680, panelWidth * 0.78));
  const totalWidth = columnWidth * 4;
  const maxHorizontalOffset = Math.max(0, totalWidth - panelWidth);
  const horizontalOffset = snapshot.panelProgress * maxHorizontalOffset;

  return (
    <ScrollytellingViewport
      lockScroll={snapshot.lockScroll}
      onScrollDelta={(deltaY) => controller.handleScrollDelta(deltaY)}
      onPointerNormalized={handlePointerNormalized}
    >
      {/* 第 1 层：始终常驻不销毁的 3D 舞台 */}
      {renderStage ? (
        renderStage(stageState)
      ) : (
        <InteractiveStylizedAvatarStage state={stageState} />
      )}

      {/* 第 2 层：Stage 1 底部无卡片开场文案叠层 */}
      {introOpacity > 0.01 ? (
        <section
          className={styles.introOverlay}
          style={{ opacity: introOpacity }}
          aria-label="开场简介"
        >
          <h1 className={styles.introTitle}>{`About ${bundle.profile.fullName}`}</h1>
          <p className={styles.introHeadline}>{bundle.profile.headline}</p>
          <p className={styles.introBio}>{bundle.profile.bio}</p>
          <button
            type="button"
            className={styles.scrollHintBtn}
            onClick={() => controller.animateToChapter('resume')}
          >
            ↓ 向下滚动探索经历与作品
          </button>
        </section>
      ) : null}

      {/* 第 3 层：Stage 2 无卡片悬浮 Résumé 纵向时间线 */}
      <ResumeTimelineOverlay
        experiences={bundle.experiences}
        orbitProgress={snapshot.orbitProgress}
        visibility={timelineVisibility}
      />

      {/* 第 4 层：Stage 4 滑动杂志面板（桌面右 72% / 移动底 70%） */}
      {snapshot.dockProgress > 0.01 ? (
        <aside
          className={isMobile ? styles.panelMobile : styles.panelDesktop}
          style={{
            transform: isMobile
              ? `translateY(${(1 - dockEase) * 100}%)`
              : `translateX(${(1 - dockEase) * 100}%)`,
          }}
        >
          {resolvedDetail ? (
            resolvedDetail
          ) : isMobile ? (
            <div className={styles.mobileTabsWrap}>
              <div className={styles.mobileTabBar}>
                {MOBILE_TABS.map((tab, idx) => (
                  <button
                    key={tab.key}
                    type="button"
                    className={`${styles.mobileTabBtn} ${mobileTab === idx ? styles.mobileTabActive : ''}`}
                    onClick={() => setMobileTab(idx)}
                  >
                    {tab.label}
                  </button>
                ))}
              </div>
              <div className={styles.mobileTabBody}>
                {mobileTab === 0 ? (
                  <ProjectsSectionView
                    projects={bundle.projects}
                    projectStats={projectStats}
                    likedSlugs={likedSlugs}
                    onProjectSelected={onOpenProjectDetail}
                    onLikeProject={onLikeProject}
                    showRightDivider={false}
                  />
                ) : null}
                {mobileTab === 1 ? (
                  <SkillsSectionView
                    skills={filteredSkills}
                    categories={skillCategories}
                    analytics={analytics}
                    selectedCategory={selectedCategory}
                    onCategorySelected={onCategorySelected}
                    showRightDivider={false}
                  />
                ) : null}
                {mobileTab === 2 ? (
                  <VisitorSectionView
                    messages={visitorMessages}
                    isSubmitting={isSubmittingVisitor}
                    onSubmitMessage={onSubmitVisitorMessage}
                    onToggleScrollLock={setInnerScrollHovered}
                    showRightDivider={false}
                  />
                ) : null}
                {mobileTab === 3 ? (
                  <TwinChatSectionView
                    messages={twinMessages}
                    isThinking={isTwinThinking}
                    suggestedQuestions={suggestedQuestions}
                    onSendQuestion={onAskTwin}
                    onResetConversation={onResetTwin}
                    onToggleScrollLock={setInnerScrollHovered}
                    showRightDivider={false}
                  />
                ) : null}
              </div>
            </div>
          ) : (
            <div className={styles.desktopStripClip}>
              <div
                className={styles.desktopStripRow}
                style={{
                  width: `${totalWidth}px`,
                  transform: `translateX(${-horizontalOffset}px)`,
                }}
              >
                <div className={styles.desktopColumnSlot} style={{ width: `${columnWidth}px` }}>
                  <ProjectsSectionView
                    projects={bundle.projects}
                    projectStats={projectStats}
                    likedSlugs={likedSlugs}
                    onProjectSelected={onOpenProjectDetail}
                    onLikeProject={onLikeProject}
                  />
                </div>
                <div className={styles.desktopColumnSlot} style={{ width: `${columnWidth}px` }}>
                  <SkillsSectionView
                    skills={filteredSkills}
                    categories={skillCategories}
                    analytics={analytics}
                    selectedCategory={selectedCategory}
                    onCategorySelected={onCategorySelected}
                  />
                </div>
                <div className={styles.desktopColumnSlot} style={{ width: `${columnWidth}px` }}>
                  <VisitorSectionView
                    messages={visitorMessages}
                    isSubmitting={isSubmittingVisitor}
                    onSubmitMessage={onSubmitVisitorMessage}
                    onToggleScrollLock={setInnerScrollHovered}
                  />
                </div>
                <div className={styles.desktopColumnSlot} style={{ width: `${columnWidth}px` }}>
                  <TwinChatSectionView
                    messages={twinMessages}
                    isThinking={isTwinThinking}
                    suggestedQuestions={suggestedQuestions}
                    onSendQuestion={onAskTwin}
                    onResetConversation={onResetTwin}
                    onToggleScrollLock={setInnerScrollHovered}
                  />
                </div>
              </div>
            </div>
          )}
        </aside>
      ) : null}

      {/* 左下角可选前端状态管理方案对照角标 */}
      {stateBadgeLabel ? (
        <div className={styles.stateBadge} aria-label="前端状态架构标识">
          {stateBadgeLabel}
        </div>
      ) : null}

      {/* 第 5 层：顶部常驻悬浮磨砂胶囊导航栏 */}
      <FloatingCapsuleNavbar
        activeChapter={hasActiveDetail ? 'projects' : snapshot.activeChapter}
        brandName={bundle.profile.fullName.toLowerCase()}
        onChapterSelected={handleChapterSelected}
        onGithubTap={handleGithubTap}
      />

      {/* 顶部 2px 非阻塞加载细条 */}
      {isLoading ? (
        <div className={styles.loadingBar} role="progressbar" aria-label="加载中" />
      ) : null}

      {/* 底部悬浮反馈轻提示条 */}
      {activeToast ? (
        <div className={styles.toast} role="status" data-testid={JAXP_TEST_IDS.toastNotice}>
          <span>{activeToast}</span>
          <button
            type="button"
            className={styles.toastClose}
            onClick={() => {
              setLocalToast(null);
              onDismissToast?.();
            }}
          >
            关闭
          </button>
        </div>
      ) : null}
    </ScrollytellingViewport>
  );
}
