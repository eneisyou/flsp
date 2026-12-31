/**
 * 【文件定位】纯 JS 数据与领域公共底座统一导出入口（js_lib_common/src/index.js）
 *
 * - 所属层级：前端第 1 层 Data + 第 2 层 Domain 共享库 -> 包级公开出口（`package.json` 的 `exports["."]`）。
 * - 【作用与原理】
 *   集中对外导出全部异常类、信封解析函数、DTO 规范化函数、统一 HTTP 客户端、离线演示数据、
 *   三大数据仓储和 5 个纯业务用例，同时透出全部 JSDoc `@typedef` 类型定义，
 *   让上游 `re_lib_ui`、`re_app_client_zustand`、`re_app_client_rtk` 统一从 `@eneisyou/js-lib-common` 导入，
 *   无需耦合内部目录层级。
 */

// 异常与统一响应信封模型
export { ApiException } from './data/model/apiException.js';
export { parseApiResponse } from './data/model/apiResponse.js';

// 11 个契约 DTO 规范化与序列化纯函数
export {
  normalizeExperienceDto,
  normalizeProfileDto,
  normalizeProjectDto,
  normalizeProjectLikeStatsDto,
  normalizeResumeAnalyticsDto,
  normalizeResumeBundleDto,
  normalizeSkillCategoryStatDto,
  normalizeSkillDto,
  normalizeTwinChatResponseDto,
  normalizeVisitorMessageDto,
  serializeSubmitVisitorMessageRequest,
} from './data/model/resumeModels.js';

// 远程 HTTP 请求客户端
export { FlspApiClient } from './data/client/flspApiClient.js';

// 本地离线演示数据常量
export {
  DEMO_ANALYTICS,
  DEMO_BUNDLE,
  DEMO_EXPERIENCES,
  DEMO_INITIAL_PROJECT_STATS,
  DEMO_PROFILE,
  DEMO_PROJECTS,
  DEMO_SKILLS,
  DEMO_VISITOR_MESSAGES,
} from './data/local/demoResumeData.js';

// 三大数据仓储（统筹在线请求与断网本地回退）
export { ResumeRepository } from './data/repository/resumeRepository.js';
export { VisitorRepository } from './data/repository/visitorRepository.js';
export { TwinRepository, toAssistantChatEntry } from './data/repository/twinRepository.js';

// 5 个纯 JS 领域业务用例
export { LoadResumeOverviewUseCase } from './domain/usecases/loadResumeOverview.js';
export { FilterSkillsByCategoryUseCase } from './domain/usecases/filterSkillsByCategory.js';
export { SubmitVisitorInquiryUseCase } from './domain/usecases/submitVisitorInquiry.js';
export { ToggleProjectLikeUseCase } from './domain/usecases/toggleProjectLike.js';
export { AskDigitalTwinUseCase } from './domain/usecases/askDigitalTwin.js';

/**
 * @template T
 * @typedef {import('./data/model/apiResponse.js').ApiResponse<T>} ApiResponse
 */

/**
 * @typedef {import('./data/model/resumeModels.js').ProfileDto} ProfileDto
 * @typedef {import('./data/model/resumeModels.js').ExperienceDto} ExperienceDto
 * @typedef {import('./data/model/resumeModels.js').SkillDto} SkillDto
 * @typedef {import('./data/model/resumeModels.js').SkillCategoryStatDto} SkillCategoryStatDto
 * @typedef {import('./data/model/resumeModels.js').ResumeAnalyticsDto} ResumeAnalyticsDto
 * @typedef {import('./data/model/resumeModels.js').ProjectDto} ProjectDto
 * @typedef {import('./data/model/resumeModels.js').ResumeBundleDto} ResumeBundleDto
 * @typedef {import('./data/model/resumeModels.js').VisitorMessageDto} VisitorMessageDto
 * @typedef {import('./data/model/resumeModels.js').SubmitVisitorMessageRequest} SubmitVisitorMessageRequest
 * @typedef {import('./data/model/resumeModels.js').ProjectLikeStatsDto} ProjectLikeStatsDto
 * @typedef {import('./data/model/resumeModels.js').TwinChatResponseDto} TwinChatResponseDto
 * @typedef {import('./data/repository/resumeRepository.js').ResumeLoadResult} ResumeLoadResult
 * @typedef {import('./data/repository/visitorRepository.js').VisitorInitialResult} VisitorInitialResult
 * @typedef {import('./data/repository/visitorRepository.js').VisitorSubmitResult} VisitorSubmitResult
 * @typedef {import('./data/repository/twinRepository.js').TwinChatEntry} TwinChatEntry
 * @typedef {import('./data/repository/twinRepository.js').TwinReplyResult} TwinReplyResult
 * @typedef {import('./domain/usecases/loadResumeOverview.js').ResumeOverviewResult} ResumeOverviewResult
 * @typedef {import('./domain/usecases/submitVisitorInquiry.js').SubmitVisitorInquiryOutcome} SubmitVisitorInquiryOutcome
 * @typedef {import('./domain/usecases/askDigitalTwin.js').TwinReplyTurn} TwinReplyTurn
 */
