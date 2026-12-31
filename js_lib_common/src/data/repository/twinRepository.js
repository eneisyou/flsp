/**
 * 【文件定位】AI 数字分身对话数据仓储（js_lib_common/src/data/repository/twinRepository.js）
 *
 * - 所属层级：前端第 1 层 Data -> 仓储层（`data/repository/`），统筹远程 `client/` 与本地 `local/`。
 * - 【作用与原理】
 *   集中管理 AI 数字分身问答通信、多轮会话编号分配、面试官快捷提问拉取以及后端离线时的 4 分支关键词应答规则，
 *   让 `re_app_client_zustand` 与 `re_app_client_rtk` 共享完全一致的对话模型与离线体验。
 */

/** @import { FlspApiClient } from '../client/flspApiClient.js' */
import { DEMO_PROFILE } from '../local/demoResumeData.js';

/**
 * 单条聊天气泡的不可变数据结构（被两个 React 应用的状态层与共享组件 `TwinChatSectionView` 直接复用）。
 *
 * @typedef {Object} TwinChatEntry
 * @property {string} id - 气泡唯一编号。
 * @property {boolean} isUser - 为 `true` 表示访客提问气泡（靠右），为 `false` 表示 AI 回答气泡（靠左）。
 * @property {string} content - 聊天气泡展示的纯文本正文。
 * @property {string | null} timestamp - 可选消息创建 UTC 时间 ISO 字符串。
 * @property {string | null} provider - 回答来源引擎标识（如 `'spring-ai-2.0'` / `'spring-ai-degraded'` / `'local-resume-snapshot'`）。
 * @property {readonly string[]} toolsUsed - 本轮回答触发的工具名列表（气泡顶部渲染 `@Tool` 青色徽标）。
 * @property {boolean} isDegraded - 是否经过后端熔断降级或前端离线规则应答。
 */

/**
 * 单轮 AI 问答返回的结构化结果对象。
 *
 * @typedef {Object} TwinReplyResult
 * @property {string} reply - AI 数字分身生成的中文回答正文。
 * @property {string} sessionId - 多轮对话会话编号。
 * @property {string} provider - 回答来源引擎标识。
 * @property {readonly string[]} suggestedQuestions - 输入框上方展示的推荐快捷追问列表。
 * @property {boolean} isDemoMode - 为 `true` 表示走了后端降级或前端本地离线关键词应答。
 * @property {readonly string[]} toolsUsed - 本轮调用到的后端工具或本地知识模块名列表。
 */

/**
 * 将 `TwinReplyResult` 转换为左侧 AI 气泡对象 `TwinChatEntry`，供业务用例追加进消息列表。
 *
 * @param {TwinReplyResult} result - 单轮问答仓储返回结果。
 * @param {Object} [options={}] - 可选覆写选项（供单元测试传入固定 ID 与时间确保断言确定性）。
 * @param {string} [options.id] - 可选气泡唯一编号。
 * @param {Date} [options.now] - 可选消息创建时刻。
 * @returns {TwinChatEntry} 冻结后的 AI 回复气泡对象。
 */
export function toAssistantChatEntry(result, { id, now } = {}) {
  const createdAt = now ?? new Date();
  return Object.freeze({
    id: id ?? `a-${createdAt.getTime()}-${Math.floor(Math.random() * 1000)}`,
    isUser: false,
    content: result.reply,
    timestamp: createdAt.toISOString(),
    provider: result.provider,
    toolsUsed: result.toolsUsed,
    isDegraded: result.isDemoMode,
  });
}

/**
 * AI 数字分身数据仓储实现类。
 */
export class TwinRepository {
  /**
   * 默认推荐给面试官的快捷提问列表（用于首屏预填与远端推荐接口离线兜底）。
   *
   * @type {readonly string[]}
   */
  static DEFAULT_SUGGESTED_QUESTIONS = Object.freeze([
    '介绍一下 flsp 项目的核心架构亮点？',
    '你在 Java 25 和 Spring Boot 4 方面有哪些工程实践？',
    '如何向你发送面试邀约或查看源码？',
  ]);

  /**
   * 聊天专栏初始化或点击「重置」后展示的默认欢迎气泡。
   *
   * @type {TwinChatEntry}
   */
  static WELCOME_ENTRY = Object.freeze({
    id: 'welcome',
    isUser: false,
    content:
      '你好！我是 Eneisyou 的 AI 数字分身（由 Spring AI 2.0 + Java 25 虚拟线程 / Resilience4j + 同进程模块契约驱动）。' +
      '你可以点击下方快捷问题，或直接向我询问简历经历、模块化单体架构细节与面试安排。',
    timestamp: null,
    provider: 'spring-ai-2.0',
    toolsUsed: Object.freeze(['resumeBundleReady']),
    isDegraded: false,
  });

  /**
   * 创建数字分身仓储实例。
   *
   * @param {FlspApiClient} apiClient - 统一远程请求客户端实例。
   * @param {Object} [options={}] - 仓储行为配置。
   * @param {number} [options.offlineThinkingDelayMs=450] - 离线演示回复前的思考过渡等待时长（毫秒；单测传 `0` 跳过等待加速执行）。
   */
  constructor(apiClient, { offlineThinkingDelayMs = 450 } = {}) {
    /**
     * 远程 HTTP 客户端，用于请求 `/api/v1/twin/**` 端点。
     *
     * @type {FlspApiClient}
     */
    this._apiClient = apiClient;
    /**
     * 离线模式模拟思考停顿时长（毫秒）。
     *
     * @type {number}
     */
    this._offlineThinkingDelayMs = offlineThinkingDelayMs;
  }

  /**
   * 拉取后端推荐的快捷提问列表；若远端不可达或返回空数组，自动回退为 `DEFAULT_SUGGESTED_QUESTIONS`。
   *
   * @returns {Promise<readonly string[]>} 冻结的快捷提问列表。
   */
  async loadSuggestedQuestions() {
    try {
      const remote = await this._apiClient.fetchTwinSuggestions();
      return remote.length > 0 ? remote : TwinRepository.DEFAULT_SUGGESTED_QUESTIONS;
    } catch {
      return TwinRepository.DEFAULT_SUGGESTED_QUESTIONS;
    }
  }

  /**
   * 向 AI 数字分身发送一轮提问：优先调用真实后端 `/api/v1/twin/chat`，失败时自动切换到本地关键词应答。
   *
   * @param {Object} params - 提问请求参数。
   * @param {string} params.message - 访客输入的提问正文。
   * @param {string | null} [params.sessionId=null] - 已有会话编号（首轮未传时由本方法自动分配）。
   * @returns {Promise<TwinReplyResult>} 包含回复正文、会话号、来源引擎与触发工具列表的不可变结果。
   */
  async ask({ message, sessionId = null }) {
    const trimmed = message.trim();
    const activeSessionId = sessionId && sessionId.length > 0 ? sessionId : `twin-${Date.now()}`;

    try {
      const response = await this._apiClient.askDigitalTwin({
        question: trimmed,
        contact: activeSessionId,
      });
      return Object.freeze({
        reply: response.answer,
        sessionId: activeSessionId,
        provider: response.degraded ? 'spring-ai-degraded' : 'spring-ai-2.0',
        suggestedQuestions: TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
        isDemoMode: response.degraded,
        toolsUsed: response.toolsUsed,
      });
    } catch {
      // 远端不可达时按配置短暂等待，让左侧 3D 人物思考光环动画平滑过渡。
      if (this._offlineThinkingDelayMs > 0) {
        await new Promise((resolve) => setTimeout(resolve, this._offlineThinkingDelayMs));
      }
      return this._buildOfflineDemoReply(trimmed, activeSessionId);
    }
  }

  /**
   * 后端离线时的 4 分支本地关键词应答逻辑，确保断网也能即时回答常见面试问题。
   *
   * @param {string} question - 已去除首尾空白的提问文本。
   * @param {string} sessionId - 保持不变的多轮会话编号。
   * @returns {TwinReplyResult} 标记为 `isDemoMode: true` 的离线演示回答对象。
   */
  _buildOfflineDemoReply(question, sessionId) {
    const lower = question.toLowerCase();
    /** @type {string} */
    let reply;
    /** @type {readonly string[]} */
    let tools;

    // 分支 1：询问 flsp 整体架构或项目亮点。
    if (lower.includes('flsp') || lower.includes('架构') || lower.includes('项目')) {
      reply =
        'flsp 是一个平铺式三栈 Monorepo（12 个 Java 后端模块 + 4 个 React 前端模块 + 3 个 Python 模块），采用日本 SIer 主流的模块化单体架构：' +
        '后端基于 Java 25 + Spring Boot 4 静态装入 sp_app_flsp_mybatis（GCP Cloud Run）与 sp_app_flsp_jpa（阿里云 FC 3.0）并直连托管 PostgreSQL 与 Redis；' +
        '前端基于 Vite+ 与 npm Workspaces 共享 3D 滚轮舞台，并分别用 TanStack Query + Zustand 与 Redux Toolkit 实现对照客户端。';
      tools = Object.freeze(['queryResumeBundle', 'listFeaturedProjects']);
    } else if (lower.includes('java') || lower.includes('spring') || lower.includes('技能')) {
      // 分支 2：询问 Java / Spring 工程实践与技能栈。
      reply =
        '在后端工程方面，Eneisyou 深度实践 Java 25 模块化单体与虚拟线程、ScopedValue、Spring Boot 4 自定义 ' +
        '@AutoConfiguration Starter、MyBatis 与 JPA 双持久层选型、进程内模块契约（ResumeModuleApi / VisitorModuleApi）、' +
        'Spring Security 7 双过滤链、托管 Redis 缓存与分布式 Session、Liquibase 多 Schema 迁移以及双云 Serverless 单容器交付。';
      tools = Object.freeze(['querySkillsMatrix']);
    } else if (
      lower.includes('面试') ||
      lower.includes('联系') ||
      lower.includes('邀约') ||
      lower.includes('github')
    ) {
      // 分支 3：询问联系方式、面试邀约或源码仓库地址。
      reply =
        `欢迎直接切换到「03 访客留言与邀约」提交公司与岗位信息，或发送邮件至 ${DEMO_PROFILE.email}。` +
        `项目完整三栈源码托管在 ${DEMO_PROFILE.githubUrl}，期待与你进一步技术交流！`;
      tools = Object.freeze(['queryContactProfile']);
    } else {
      // 分支 4：其他通用提问，返回基于本地名片快照的兜底简介。
      reply =
        `${DEMO_PROFILE.fullName}（${DEMO_PROFILE.headline}）目前位于 ${DEMO_PROFILE.location}，${DEMO_PROFILE.bio} ` +
        '当前后端单体服务未连接，已由本地简历数据为你即时应答。';
      tools = Object.freeze(['localResumeSnapshot']);
    }

    return Object.freeze({
      reply,
      sessionId,
      provider: 'local-resume-snapshot',
      suggestedQuestions: TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
      isDemoMode: true,
      toolsUsed: tools,
    });
  }
}
