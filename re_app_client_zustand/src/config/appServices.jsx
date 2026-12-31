/**
 * 【文件定位】Zustand 客户端服务装配容器与 React Context（re_app_client_zustand/src/config/appServices.jsx）
 *
 * - 所属层级：前端第 4 层 Application -> 环境配置与依赖注入装配（`config/`）。
 * - 【作用与原理】
 *   读取构建期环境变量 `import.meta.env.VITE_API_BASE_URL`（本地默认 `http://localhost:8080`，
 *   生产构建由 `.github/workflows/uat.yml` 注入 GCP Cloud Run 入口），一次性创建并共享
 *   `FlspApiClient`、3 个仓储和 5 个纯业务用例，同时支持单元测试通过 `<AppServicesProvider services={mockServices}>` 无侵入替换。
 */

import { createContext, useContext } from 'react';
import {
  AskDigitalTwinUseCase,
  FilterSkillsByCategoryUseCase,
  FlspApiClient,
  LoadResumeOverviewUseCase,
  ResumeRepository,
  SubmitVisitorInquiryUseCase,
  ToggleProjectLikeUseCase,
  TwinRepository,
  VisitorRepository,
} from '@eneisyou/js-lib-common';

/**
 * 应用运行期共享的 Data + Domain 服务容器对象定义。
 *
 * @typedef {Object} AppServices
 * @property {FlspApiClient} apiClient - 统一远程 HTTP 请求客户端。
 * @property {ResumeRepository} resumeRepository - 简历与统计报表数据仓储。
 * @property {VisitorRepository} visitorRepository - 访客留言与点赞统计数据仓储。
 * @property {TwinRepository} twinRepository - AI 数字分身对话数据仓储。
 * @property {LoadResumeOverviewUseCase} loadResumeOverviewUseCase - 首屏简历总览加载与排序用例。
 * @property {FilterSkillsByCategoryUseCase} filterSkillsByCategoryUseCase - 技能分类筛选与排序用例。
 * @property {SubmitVisitorInquiryUseCase} submitVisitorInquiryUseCase - 访客留言校验与提交用例。
 * @property {ToggleProjectLikeUseCase} toggleProjectLikeUseCase - 项目两阶段乐观点赞用例。
 * @property {AskDigitalTwinUseCase} askDigitalTwinUseCase - AI 数字分身两阶段提问用例。
 */

/**
 * 创建一套完整的 Data + Domain 服务依赖容器。
 *
 * @param {Object} [options={}] - 可选覆写选项。
 * @param {string} [options.apiBaseUrl] - 后端单体统一入口 URL（默认读取 `VITE_API_BASE_URL` 或 `'http://localhost:8080'`）。
 * @param {typeof fetch} [options.fetchImpl] - 可选自定义 `fetch` 函数（供单测打桩）。
 * @param {number} [options.offlineThinkingDelayMs=450] - 离线 AI 演示回复思考过渡等待时间（毫秒）。
 * @returns {AppServices} 冻结后的服务依赖容器对象。
 */
export function createAppServices({ apiBaseUrl, fetchImpl, offlineThinkingDelayMs = 450 } = {}) {
  const resolvedBaseUrl =
    apiBaseUrl ??
    (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL
      ? String(import.meta.env.VITE_API_BASE_URL)
      : 'http://localhost:8080');

  const apiClient = new FlspApiClient({
    apiBaseUrl: resolvedBaseUrl,
    fetchImpl,
  });
  const resumeRepository = new ResumeRepository(apiClient);
  const visitorRepository = new VisitorRepository(apiClient);
  const twinRepository = new TwinRepository(apiClient, { offlineThinkingDelayMs });

  return Object.freeze({
    apiClient,
    resumeRepository,
    visitorRepository,
    twinRepository,
    loadResumeOverviewUseCase: new LoadResumeOverviewUseCase(resumeRepository),
    filterSkillsByCategoryUseCase: new FilterSkillsByCategoryUseCase(),
    submitVisitorInquiryUseCase: new SubmitVisitorInquiryUseCase(visitorRepository),
    toggleProjectLikeUseCase: new ToggleProjectLikeUseCase(visitorRepository),
    askDigitalTwinUseCase: new AskDigitalTwinUseCase(twinRepository),
  });
}

const AppServicesContext = createContext(/** @type {AppServices | null} */ (null));

/**
 * 向整棵 React 组件树注入 Data + Domain 服务容器的 Provider 组件。
 *
 * @param {Object} props - 组件属性。
 * @param {AppServices} props.services - 当前运行或测试注入的服务依赖容器。
 * @param {import('react').ReactNode} props.children - 子组件树。
 * @returns {import('react').JSX.Element} 上下文 Provider 元素。
 */
export function AppServicesProvider({ services, children }) {
  return <AppServicesContext.Provider value={services}>{children}</AppServicesContext.Provider>;
}

/**
 * 在 Hooks 或连接页中读取当前注入的 `AppServices` 服务容器。
 *
 * @returns {AppServices} 服务依赖容器。
 */
export function useAppServices() {
  const ctx = useContext(AppServicesContext);
  if (!ctx) {
    throw new Error('useAppServices 必须在 AppServicesProvider 内部调用');
  }
  return ctx;
}
