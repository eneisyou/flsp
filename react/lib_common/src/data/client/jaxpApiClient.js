/**
 * 【文件定位】前端统一远程 HTTP 请求客户端（react/lib_common/src/data/client/jaxpApiClient.js）
 *
 * - 所属层级：前端第 1 层 Data -> 远程请求层（`data/client/`），与本地离线数据源 `data/local/` 相对。
 * - 【作用与原理】
 *   基于 Node 26 与现代浏览器原生内置的 `fetch` + `AbortSignal.timeout`（零第三方 HTTP 依赖），
 *   集中封装前端对后端双静态模块化单体（`spring/app_mybatis` / `spring/app_jpa`，本地默认 `http://localhost:8080`）
 *   全部三大公开 REST 接口域（简历、访客、AI 数字分身）的调用，统一完成四件事：
 *   1. 拼接服务基址（默认复用 `apiBaseUrl`，也允许按业务域单独覆盖）与 URL 安全编码后的路径/查询参数；
 *   2. 强制设置短超时（普通接口 4 秒快速回退离线演示，AI 问答预留 12 秒生成时间）；
 *   3. 解包后端外层 `ApiResponse<T>` 信封并核验 `code === 200` 且 `data !== null`；
 *   4. 将网络断连、超时中断、HTTP 4xx/5xx 以及 JSON 结构异常统一翻译为 `ApiException` 抛给上层仓储。
 *   注意：本类只负责发出真实请求并抛异常，绝不混入离线演示数据切换逻辑（该职责归 `data/repository/`）。
 * - 【多对多关联文件】
 *   * 调用方：`resumeRepository.js`、`visitorRepository.js`、`twinRepository.js`。
 *   * 依赖装配方：`react/app_zustand/src/config/appServices.jsx`、`react/app_rtk/src/config/appServices.jsx`。
 *   * 后端跨域放行：`spring/lib_config/src/main/java/me/eneisyou/jaxp/lib_config/properties/JaxpConfigProperties.java`。
 */

/** @import { ExperienceDto, ProfileDto, ProjectDto, ProjectLikeStatsDto, ResumeAnalyticsDto, ResumeBundleDto, SkillDto, SubmitVisitorMessageRequest, TwinChatResponseDto, VisitorMessageDto } from '../model/resumeModels.js' */
import { ApiException } from '../model/apiException.js';
import { parseApiResponse } from '../model/apiResponse.js';
import {
  normalizeProfileDto,
  normalizeProjectDto,
  normalizeProjectLikeStatsDto,
  normalizeResumeAnalyticsDto,
  normalizeResumeBundleDto,
  normalizeSkillDto,
  normalizeTwinChatResponseDto,
  normalizeVisitorMessageDto,
  serializeSubmitVisitorMessageRequest,
} from '../model/resumeModels.js';

/**
 * 去除服务根地址末尾可能误带的多余斜杠 `/`，防止拼接 `/api/v1/...` 时产生双斜杠路径。
 *
 * @param {string} baseUrl - 待规范化的服务基址字符串。
 * @returns {string} 不带末尾斜杠的干净根地址。
 */
function trimTrailingSlash(baseUrl) {
  return baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl;
}

/**
 * 前端统一远程 HTTP 请求客户端类。
 */
export class JaxpApiClient {
  /**
   * 构造远程请求客户端实例；支持注入自定义 `fetchImpl` 供单元测试零网络打桩。
   *
   * @param {Object} [options={}] - 客户端初始化选项。
   * @param {string} [options.apiBaseUrl='http://localhost:8080'] - 后端模块化单体统一基址（生产构建由 `VITE_API_BASE_URL` 注入）。
   * @param {string} [options.resumeBaseUrl] - 可选单独覆盖简历接口域基址，未传时复用 `apiBaseUrl`。
   * @param {string} [options.visitorBaseUrl] - 可选单独覆盖访客接口域基址，未传时复用 `apiBaseUrl`。
   * @param {string} [options.twinBaseUrl] - 可选单独覆盖 AI 数字分身接口域基址，未传时复用 `apiBaseUrl`。
   * @param {typeof fetch} [options.fetchImpl] - 可选自定义 `fetch` 函数实现（单测传入内存桩函数，生产默认使用全局 `fetch`）。
   * @param {number} [options.timeoutMs=4000] - 普通查询/写入请求超时毫秒数（默认 4000ms，后端未启动时可快速切回离线演示模式）。
   * @param {number} [options.twinTimeoutMs=12000] - AI 数字分身问答接口超时毫秒数（默认 12000ms，为大模型推理留足等待窗口）。
   */
  constructor({
    apiBaseUrl = 'http://localhost:8080',
    resumeBaseUrl,
    visitorBaseUrl,
    twinBaseUrl,
    fetchImpl,
    timeoutMs = 4000,
    twinTimeoutMs = 12000,
  } = {}) {
    /**
     * 简历域接口根地址（默认复用统一单体入口 `apiBaseUrl`）。
     *
     * @type {string}
     */
    this.resumeBaseUrl = trimTrailingSlash(resumeBaseUrl ?? apiBaseUrl);
    /**
     * 访客域接口根地址（默认复用统一单体入口 `apiBaseUrl`）。
     *
     * @type {string}
     */
    this.visitorBaseUrl = trimTrailingSlash(visitorBaseUrl ?? apiBaseUrl);
    /**
     * AI 数字分身域接口根地址（默认复用统一单体入口 `apiBaseUrl`）。
     *
     * @type {string}
     */
    this.twinBaseUrl = trimTrailingSlash(twinBaseUrl ?? apiBaseUrl);
    /**
     * 实际发起 HTTP 请求的函数引用（必须绑定全局上下文防止浏览器调用 `this._fetch` 报 Illegal invocation）。
     *
     * @type {typeof fetch}
     */
    this._fetch = fetchImpl ?? ((input, init) => globalThis.fetch(input, init));
    /**
     * 常规业务请求超时时间（毫秒）。
     *
     * @type {number}
     */
    this._timeoutMs = timeoutMs;
    /**
     * AI 数字分身问答请求超时时间（毫秒）。
     *
     * @type {number}
     */
    this._twinTimeoutMs = twinTimeoutMs;
  }

  // ==========================================================================
  // 【分区】一、简历与作品集领域接口（`/api/v1/resume/**`）
  // ==========================================================================

  /**
   * 一次性拉取首屏完整简历数据（名片、履历、技能与项目）。
   *
   * @returns {Promise<ResumeBundleDto>} 规范化后的不可变首屏简历聚合包。
   */
  async fetchResumeBundle() {
    return this._request(
      `${this.resumeBaseUrl}/api/v1/resume/bundle`,
      { method: 'GET' },
      normalizeResumeBundleDto,
      this._timeoutMs,
    );
  }

  /**
   * 单独拉取个人名片资料（对应后端 `GET /api/v1/resume/profile`）。
   *
   * @returns {Promise<ProfileDto>} 不可变个人名片对象。
   */
  async fetchProfile() {
    return this._request(
      `${this.resumeBaseUrl}/api/v1/resume/profile`,
      { method: 'GET' },
      normalizeProfileDto,
      this._timeoutMs,
    );
  }

  /**
   * 查询全部精选作品列表（对应后端 `GET /api/v1/resume/projects`）。
   *
   * @returns {Promise<readonly ProjectDto[]>} 冻结的项目列表。
   */
  async fetchProjects() {
    return this._request(
      `${this.resumeBaseUrl}/api/v1/resume/projects`,
      { method: 'GET' },
      (raw) => {
        if (!Array.isArray(raw)) {
          throw new Error('项目列表响应不是数组');
        }
        return Object.freeze(raw.map((item) => normalizeProjectDto(item)));
      },
      this._timeoutMs,
    );
  }

  /**
   * 按项目 URL 唯一标识查询单个项目详情（对应后端 `GET /api/v1/resume/projects/{slug}`）。
   *
   * @param {string} slug - 目标项目的 URL 唯一标识。
   * @returns {Promise<ProjectDto>} 命中的不可变项目详情对象。
   */
  async fetchProjectBySlug(slug) {
    // 路径参数必须经过 encodeURIComponent 编码，避免包含 `/`、`?`、`#` 破坏 URL 路径结构。
    const encodedSlug = encodeURIComponent(slug);
    return this._request(
      `${this.resumeBaseUrl}/api/v1/resume/projects/${encodedSlug}`,
      { method: 'GET' },
      normalizeProjectDto,
      this._timeoutMs,
    );
  }

  /**
   * 按可选分类名与最低熟练度动态筛选技能列表（对应后端 `GET /api/v1/resume/skills`）。
   *
   * @param {Object} [filters={}] - 技能查询过滤条件。
   * @param {string | null} [filters.category] - 可选技能分类名（为空时不发送该参数）。
   * @param {number | null} [filters.minProficiency] - 可选最低熟练度阈值（为空时不发送该参数）。
   * @returns {Promise<readonly SkillDto[]>} 冻结的技能列表。
   */
  async fetchSkills({ category, minProficiency } = {}) {
    // 使用标准 URLSearchParams 安全拼接查询串，自动完成中文和特殊字符编码。
    const params = new URLSearchParams();
    if (category && category.trim().length > 0) {
      params.set('category', category.trim());
    }
    if (typeof minProficiency === 'number' && Number.isFinite(minProficiency)) {
      params.set('minProficiency', String(minProficiency));
    }
    const queryString = params.toString();
    const url = queryString
      ? `${this.resumeBaseUrl}/api/v1/resume/skills?${queryString}`
      : `${this.resumeBaseUrl}/api/v1/resume/skills`;
    return this._request(
      url,
      { method: 'GET' },
      (raw) => {
        if (!Array.isArray(raw)) {
          throw new Error('技能列表响应不是数组');
        }
        return Object.freeze(raw.map((item) => normalizeSkillDto(item)));
      },
      this._timeoutMs,
    );
  }

  /**
   * 拉取技能分类统计与项目计数报表（对应后端 `GET /api/v1/resume/analytics`）。
   *
   * @returns {Promise<ResumeAnalyticsDto>} 不可变简历统计报表对象。
   */
  async fetchResumeAnalytics() {
    return this._request(
      `${this.resumeBaseUrl}/api/v1/resume/analytics`,
      { method: 'GET' },
      normalizeResumeAnalyticsDto,
      this._timeoutMs,
    );
  }

  // ==========================================================================
  // 【分区】二、访客留言与项目点赞统计接口（`/api/v1/visitor/**`）
  // ==========================================================================

  /**
   * 拉取全部已审核通过的公开访客留言列表（对应后端 `GET /api/v1/visitor/messages`）。
   *
   * @returns {Promise<readonly VisitorMessageDto[]>} 冻结的公开访客留言列表。
   */
  async fetchVisitorMessages() {
    return this._request(
      `${this.visitorBaseUrl}/api/v1/visitor/messages`,
      { method: 'GET' },
      (raw) => {
        if (!Array.isArray(raw)) {
          throw new Error('访客留言响应不是数组');
        }
        return Object.freeze(raw.map((item) => normalizeVisitorMessageDto(item)));
      },
      this._timeoutMs,
    );
  }

  /**
   * 向后端提交一条新的访客留言或面试邀约（对应后端 `POST /api/v1/visitor/messages`）。
   *
   * @param {SubmitVisitorMessageRequest} request - 经业务用例清理校验后的留言提交载荷。
   * @returns {Promise<VisitorMessageDto>} 后端落库后返回的不可变留言对象。
   */
  async submitVisitorMessage(request) {
    return this._request(
      `${this.visitorBaseUrl}/api/v1/visitor/messages`,
      {
        method: 'POST',
        body: JSON.stringify(serializeSubmitVisitorMessageRequest(request)),
      },
      normalizeVisitorMessageDto,
      this._timeoutMs,
    );
  }

  /**
   * 拉取全部作品集项目的累计点赞数与浏览量（对应后端 `GET /api/v1/visitor/stats`）。
   *
   * @returns {Promise<readonly ProjectLikeStatsDto[]>} 冻结的项目统计列表。
   */
  async fetchProjectStats() {
    return this._request(
      `${this.visitorBaseUrl}/api/v1/visitor/stats`,
      { method: 'GET' },
      (raw) => {
        if (!Array.isArray(raw)) {
          throw new Error('项目统计响应不是数组');
        }
        return Object.freeze(raw.map((item) => normalizeProjectLikeStatsDto(item)));
      },
      this._timeoutMs,
    );
  }

  /**
   * 为指定项目执行点赞加一（对应后端原子 SQL 接口 `POST /api/v1/visitor/stats/{slug}/like`）。
   *
   * @param {string} slug - 被点赞项目的 URL 唯一标识。
   * @returns {Promise<ProjectLikeStatsDto>} 后端返回的最新点赞与浏览统计。
   */
  async likeProject(slug) {
    const encodedSlug = encodeURIComponent(slug);
    return this._request(
      `${this.visitorBaseUrl}/api/v1/visitor/stats/${encodedSlug}/like`,
      { method: 'POST' },
      normalizeProjectLikeStatsDto,
      this._timeoutMs,
    );
  }

  /**
   * 为指定项目记录一次浏览量加一（对应后端 `POST /api/v1/visitor/stats/{slug}/view`）。
   *
   * @param {string} slug - 被浏览项目的 URL 唯一标识。
   * @returns {Promise<ProjectLikeStatsDto>} 后端返回的最新统计对象。
   */
  async recordProjectView(slug) {
    const encodedSlug = encodeURIComponent(slug);
    return this._request(
      `${this.visitorBaseUrl}/api/v1/visitor/stats/${encodedSlug}/view`,
      { method: 'POST' },
      normalizeProjectLikeStatsDto,
      this._timeoutMs,
    );
  }

  // ==========================================================================
  // 【分区】三、AI 数字分身领域接口（`/api/v1/twin/**`）
  // ==========================================================================

  /**
   * 向后端 AI 数字分身发送一轮提问并等待结构化回答（对应后端 `POST /api/v1/twin/chat`）。
   *
   * @param {Object} params - 提问请求参数。
   * @param {string} params.question - 用户输入的提问正文。
   * @param {string | null} [params.visitorName] - 可选提问访客姓名（非空时写入 JSON `visitor_name`）。
   * @param {string | null} [params.company] - 可选访客所在公司（非空时写入 JSON `company`）。
   * @param {string | null} [params.contact] - 可选联系方式或会话标识（非空时写入 JSON `contact`）。
   * @returns {Promise<TwinChatResponseDto>} AI 数字分身结构化回答 DTO。
   */
  async askDigitalTwin({ question, visitorName, company, contact }) {
    /** @type {Record<string, string>} */
    const payload = { question };
    // 仅在可选字段非空时写入请求体，避免向后端发送无意义的空字符串。
    if (visitorName && visitorName.length > 0) {
      payload.visitor_name = visitorName;
    }
    if (company && company.length > 0) {
      payload.company = company;
    }
    if (contact && contact.length > 0) {
      payload.contact = contact;
    }
    return this._request(
      `${this.twinBaseUrl}/api/v1/twin/chat`,
      {
        method: 'POST',
        body: JSON.stringify(payload),
      },
      normalizeTwinChatResponseDto,
      this._twinTimeoutMs,
    );
  }

  /**
   * 拉取后端推荐的面试官快捷提问列表（对应后端 `GET /api/v1/twin/suggestions`）。
   *
   * @returns {Promise<readonly string[]>} 冻结的快捷提问字符串数组。
   */
  async fetchTwinSuggestions() {
    return this._request(
      `${this.twinBaseUrl}/api/v1/twin/suggestions`,
      { method: 'GET' },
      (raw) => {
        if (!Array.isArray(raw)) {
          throw new Error('推荐提问响应不是数组');
        }
        return Object.freeze(raw.map((item) => String(item)));
      },
      this._timeoutMs,
    );
  }

  // ==========================================================================
  // 【分区】四、统一请求执行、信封解包与异常翻译管道
  // ==========================================================================

  /**
   * 执行底层 `fetch` 请求、校验 HTTP 状态与外层信封 `code === 200`，并统一将错误转化为 `ApiException`。
   *
   * @template T
   * @param {string} url - 完整目标接口 URL。
   * @param {RequestInit} init - 请求方法与请求体配置。
   * @param {(rawData: unknown) => T} mapData - 内层 `data` 节点反序列化映射函数。
   * @param {number} timeoutMs - 本次请求的超时时间（毫秒）。
   * @returns {Promise<T>} 解包后的强类型业务数据 `T`。
   */
  async _request(url, init, mapData, timeoutMs) {
    // 为每次请求挂上独立的超时中断信号（现代 Node 26 与主流浏览器均原生支持 AbortSignal.timeout）。
    const signal = AbortSignal.timeout(timeoutMs);
    /** @type {Response} */
    let response;

    try {
      response = await this._fetch(url, {
        ...init,
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
          ...(init.headers ?? {}),
        },
        signal,
      });
    } catch (error) {
      // 超时异常（DOMException.name 为 TimeoutError 或 AbortError）与断网连接失败均归一化为 ApiException。
      const isTimeout =
        error instanceof Error && (error.name === 'TimeoutError' || error.name === 'AbortError');
      throw new ApiException({
        code: -1,
        message: isTimeout
          ? '请求超时，请检查后端单体服务是否已启动'
          : '无法连接后端服务，已自动回退至本地演示模式',
      });
    }

    // 读取响应文本并尝试解析为 JSON；非 JSON 文本（如网关 502 HTML 错误页）也安全兜底。
    const rawText = await response.text();
    /** @type {unknown} */
    let parsedBody = null;
    if (rawText.trim().length > 0) {
      try {
        parsedBody = JSON.parse(rawText);
      } catch {
        throw new ApiException({
          code: response.status || -1,
          message: `数据解析异常：响应体不是合法 JSON（HTTP ${response.status}）`,
          statusCode: response.status || null,
        });
      }
    }

    // 若 HTTP 状态码非 2xx（如 400/404/409/429/500），优先透传后端 GlobalExceptionHandler 返回的标准字段。
    if (!response.ok) {
      if (parsedBody !== null && typeof parsedBody === 'object' && !Array.isArray(parsedBody)) {
        const errBody = /** @type {Record<string, unknown>} */ (parsedBody);
        throw new ApiException({
          code: typeof errBody.code === 'number' ? errBody.code : response.status,
          message:
            typeof errBody.message === 'string'
              ? errBody.message
              : `服务请求失败（HTTP ${response.status}）`,
          traceId: typeof errBody.trace_id === 'string' ? errBody.trace_id : null,
          statusCode: response.status,
        });
      }
      throw new ApiException({
        code: response.status,
        message: `服务请求失败（HTTP ${response.status}）`,
        statusCode: response.status,
      });
    }

    // 2xx 响应体为空时主动报错，避免上层仓储拿到 null 载荷。
    if (parsedBody === null) {
      throw new ApiException({
        code: response.status,
        message: '服务器返回空响应体',
        statusCode: response.status,
      });
    }

    // 解析统一外层信封并校验 code === 200 与 data 非空。
    try {
      const envelope = parseApiResponse(parsedBody, mapData);
      if (!envelope.isSuccess || envelope.data === null) {
        throw new ApiException({
          code: envelope.code,
          message: envelope.message || '业务处理失败',
          traceId: envelope.traceId,
          statusCode: response.status,
        });
      }
      return envelope.data;
    } catch (error) {
      if (error instanceof ApiException) {
        throw error;
      }
      const detail = error instanceof Error ? error.message : String(error);
      throw new ApiException({
        code: -1,
        message: `数据解析异常: ${detail}`,
        statusCode: response.status,
      });
    }
  }
}
