/**
 * 【文件定位】纯 React 19 UI 与 3D 舞台共享库统一导出入口（react/lib_ui/src/index.js）
 *
 * - 所属层级：前端第 3 层 UI -> 包级公开出口（`package.json` 的 `exports["."]`）。
 */

export { JAXP_BREAKPOINTS, JAXP_THEME_TOKENS, isMobileViewportWidth } from './theme/jaxpTheme.js';
export { JAXP_TEST_IDS } from './testing/jaxpTestIds.js';
export {
  NARRATIVE_CHAPTERS,
  NARRATIVE_STAGES,
  NarrativeScrollController,
  clamp,
  easeInOutCubic,
  getChapterTargetProgress,
} from './stage/narrativeScrollController.js';
export { ScrollytellingViewport } from './stage/ScrollytellingViewport.jsx';
export { FrameSequenceAvatarStage, InteractiveStylizedAvatarStage } from './stage/AvatarStage.jsx';
export { FloatingCapsuleNavbar } from './components/FloatingCapsuleNavbar.jsx';
export { ResumeTimelineOverlay } from './components/ResumeTimelineOverlay.jsx';
export { GlassCard } from './components/GlassCard.jsx';
export { EditorialColumn } from './components/EditorialColumn.jsx';
export { FadeSlideEntrance } from './components/FadeSlideEntrance.jsx';
export { ProjectsSectionView } from './views/ProjectsSectionView.jsx';
export { SkillsSectionView } from './views/SkillsSectionView.jsx';
export { VisitorSectionView } from './views/VisitorSectionView.jsx';
export { TwinChatSectionView } from './views/TwinChatSectionView.jsx';
export { ScopedProjectDetailView, resolveProjectBySlug } from './views/ScopedProjectDetailView.jsx';
export { PortfolioShellView } from './views/PortfolioShellView.jsx';

/**
 * @typedef {import('./stage/narrativeScrollController.js').NarrativeChapterItem} NarrativeChapterItem
 * @typedef {import('./stage/narrativeScrollController.js').NarrativeScrollSnapshot} NarrativeScrollSnapshot
 * @typedef {import('./stage/AvatarStage.jsx').AvatarStageState} AvatarStageState
 */
