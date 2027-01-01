/**
 * 【文件定位】JaxpApiClient、ApiResponse 与 DTO 规范化单元测试（react/lib_common/vmodel/d_put/apiClient.test.js）
 *
 * - 所属层级：前端第 1 层 Data 单元测试（零真实网络、零浏览器依赖）。
 * - 【作用与原理】
 *   通过注入内存版 `fetchImpl` 桩函数完整验证全部 13 个公开 REST 接口方法、统一外层信封解包、
 *   蛇形字段 ↔ 驼峰属性映射、URL 安全编码、HTTP 4xx/5xx 标准错误体透传、超时/断网翻译及畸形 JSON 兜底。
 */

import { describe, expect, it, vi } from 'vite-plus/test';
import {
  ApiException,
  JaxpApiClient,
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
  parseApiResponse,
  serializeSubmitVisitorMessageRequest,
} from '../../src/index.js';

/**
 * 构造返回指定 JSON 对象与 HTTP 状态码的模拟 fetch 函数。
 *
 * @param {unknown} body - 需要序列化为响应文本的 JSON 对象或原始值。
 * @param {Object} [options={}] - 模拟响应可选配置。
 * @param {number} [options.status=200] - 返回的 HTTP 状态码，默认 200。
 * @returns {import('vite-plus/test').Mock} 供 `JaxpApiClient` 调用的内存版 `fetch` 桩函数。
 */
function mockJsonFetch(body, { status = 200 } = {}) {
  return vi.fn(async () => new Response(JSON.stringify(body), { status }));
}

/**
 * 构造标准后端成功信封 `{ code: 200, message: 'OK', data, trace_id, timestamp }`。
 *
 * @param {unknown} data - 业务载荷对象，对应信封的 `data` 字段。
 * @returns {Record<string, unknown>} 符合后端 `ApiResponse` 契约的成功响应 JSON 对象。
 */
function okEnvelope(data) {
  return {
    code: 200,
    message: 'OK',
    data,
    trace_id: 'trace-ok-1',
    timestamp: '2026-12-31T00:00:00Z',
  };
}

describe('ApiException & parseApiResponse', () => {
  it('formats user friendly error message and supports deterministic mockServerError', () => {
    const err = ApiException.mockServerError('t-500');
    expect(err).toBeInstanceOf(Error);
    expect(err.name).toBe('ApiException');
    expect(err.code).toBe(500);
    expect(err.statusCode).toBe(500);
    expect(err.traceId).toBe('t-500');
    expect(err.toUserFriendlyMessage()).toBe('[500] Mock internal server error');
    expect(Object.isFrozen(err)).toBe(true);

    const defaultErr = ApiException.mockServerError();
    expect(defaultErr.traceId).toBe('trace-mock-500');
    const customErr = new ApiException({ code: 404, message: '未找到' });
    expect(customErr.traceId).toBeNull();
    expect(customErr.statusCode).toBeNull();
  });

  it('rejects non-object envelopes and maps valid/failed envelopes safely', () => {
    expect(() => parseApiResponse(null, (v) => v)).toThrow();
    expect(() => parseApiResponse([], (v) => v)).toThrow();

    const parsed = parseApiResponse(okEnvelope({ id: 1 }), (raw) => raw);
    expect(parsed.isSuccess).toBe(true);
    expect(parsed.traceId).toBe('trace-ok-1');
    expect(parsed.timestamp).toBe('2026-12-31T00:00:00Z');
    expect(parsed.data).toEqual({ id: 1 });

    const missing = parseApiResponse({}, (v) => v);
    expect(missing.isSuccess).toBe(false);
    expect(missing.code).toBe(-1);
    expect(missing.message).toBe('');
    expect(missing.traceId).toBeNull();
    expect(missing.timestamp).toBeNull();
    expect(missing.data).toBeNull();
  });
});

describe('resumeModels normalization & serialization', () => {
  it('normalizes all 11 DTOs with safe defaults and rejects non-object inputs', () => {
    expect(() => normalizeProfileDto(null)).toThrow();
    expect(() => normalizeProjectDto([])).toThrow();

    const profile = normalizeProfileDto({
      id: 1,
      full_name: 'Eneisyou',
      headline: 'Dev',
      github_url: 'https://github.com/eneisyou/jaxp',
      avatar_model_url: null,
      open_to_work: false,
    });
    expect(profile.fullName).toBe('Eneisyou');
    expect(profile.bio).toBe('');
    expect(profile.openToWork).toBe(false);

    const exp = normalizeExperienceDto({
      id: 2,
      period: '2024',
      organization: 'Lab',
      role: 'SE',
      highlights: ['H1', 2],
      camera_preset: 'closeup_right',
      display_order: 3,
    });
    expect(exp.highlights).toEqual(['H1', '2']);
    expect(exp.cameraPreset).toBe('closeup_right');
    expect(exp.displayOrder).toBe(3);

    const expDefaults = normalizeExperienceDto({ id: 'bad' });
    expect(expDefaults.id).toBe(0);
    expect(expDefaults.icon).toBe('work');
    expect(expDefaults.highlights).toEqual([]);

    const skill = normalizeSkillDto({ id: 5, category: 'Java', name: 'Boot', proficiency: 95 });
    expect(skill.proficiency).toBe(95);
    expect(skill.summary).toBe('');

    const stat = normalizeSkillCategoryStatDto({
      category: 'Java',
      skill_count: 2,
      avg_proficiency: 90,
      max_proficiency: 92,
    });
    expect(stat.skillCount).toBe(2);

    const analytics = normalizeResumeAnalyticsDto({
      total_skills: 2,
      total_projects: 1,
      highlighted_projects: 1,
      category_stats: [stat],
    });
    expect(analytics.categoryStats).toHaveLength(1);
    expect(normalizeResumeAnalyticsDto({}).categoryStats).toEqual([]);

    const project = normalizeProjectDto({
      id: 10,
      slug: 'demo',
      title: 'Demo',
      summary: 'Sum',
      tech_stack: ['Java 25'],
      highlight: true,
    });
    expect(project.techStack).toEqual(['Java 25']);
    expect(project.highlight).toBe(true);

    const bundle = normalizeResumeBundleDto({
      profile: { id: 1, full_name: 'A' },
      experiences: null,
      skills: null,
      projects: null,
    });
    expect(bundle.experiences).toEqual([]);
    expect(bundle.skills).toEqual([]);
    expect(bundle.projects).toEqual([]);

    const msg = normalizeVisitorMessageDto({
      id: 7,
      visitor_name: 'Alice',
      message_type: 'INTERVIEW_INVITE',
      content: 'Hi',
      created_at: '2026-12-31T00:00:00Z',
    });
    expect(msg.visitorName).toBe('Alice');
    expect(msg.approved).toBe(true);

    expect(
      serializeSubmitVisitorMessageRequest({
        visitorName: 'Bob',
        content: 'Hello',
      }),
    ).toEqual({
      visitor_name: 'Bob',
      company: null,
      role: null,
      contact: null,
      message_type: 'INTERVIEW_INVITE',
      content: 'Hello',
    });

    const likeStats = normalizeProjectLikeStatsDto({
      project_slug: 'jaxp',
      like_count: 10,
      view_count: 20,
    });
    expect(likeStats.projectSlug).toBe('jaxp');
    expect(likeStats.likeCount).toBe(10);

    const twin = normalizeTwinChatResponseDto({
      answer: 'OK',
      tools_used: ['resume_module_api.get_bundle'],
      degraded: true,
    });
    expect(twin.toolsUsed).toEqual(['resume_module_api.get_bundle']);
    expect(twin.degraded).toBe(true);
  });
});

describe('JaxpApiClient', () => {
  it('calls all resume, visitor, and twin endpoints and trims trailing slashes', async () => {
    /** @type {Array<{ url: string, method: string | undefined, body: unknown }>} */
    const calls = [];
    const fetchImpl = vi.fn(async (url, init) => {
      calls.push({ url, method: init?.method, body: init?.body });
      if (url.endsWith('/api/v1/resume/bundle')) {
        return new Response(
          JSON.stringify(
            okEnvelope({
              profile: { id: 1, full_name: 'Eneisyou', headline: 'H' },
              experiences: [],
              skills: [],
              projects: [],
            }),
          ),
        );
      }
      if (url.endsWith('/api/v1/resume/profile')) {
        return new Response(JSON.stringify(okEnvelope({ id: 1, full_name: 'Eneisyou' })));
      }
      if (url.endsWith('/api/v1/resume/projects')) {
        return new Response(JSON.stringify(okEnvelope([{ id: 1, slug: 'a', title: 'A' }])));
      }
      if (url.includes('/api/v1/resume/projects/a%2Fb')) {
        return new Response(JSON.stringify(okEnvelope({ id: 1, slug: 'a/b', title: 'AB' })));
      }
      if (url.includes('/api/v1/resume/skills')) {
        return new Response(
          JSON.stringify(okEnvelope([{ id: 1, category: 'Java', name: 'J', proficiency: 90 }])),
        );
      }
      if (url.endsWith('/api/v1/resume/analytics')) {
        return new Response(
          JSON.stringify(
            okEnvelope({ total_skills: 1, total_projects: 1, highlighted_projects: 1 }),
          ),
        );
      }
      if (url.endsWith('/api/v1/visitor/messages') && init?.method === 'GET') {
        return new Response(
          JSON.stringify(okEnvelope([{ id: 1, visitor_name: 'V', content: 'C' }])),
        );
      }
      if (url.endsWith('/api/v1/visitor/messages') && init?.method === 'POST') {
        return new Response(
          JSON.stringify(okEnvelope({ id: 2, visitor_name: 'V2', content: 'C2' })),
        );
      }
      if (url.endsWith('/api/v1/visitor/stats')) {
        return new Response(
          JSON.stringify(okEnvelope([{ project_slug: 'a', like_count: 1, view_count: 2 }])),
        );
      }
      if (url.endsWith('/like') || url.endsWith('/view')) {
        return new Response(
          JSON.stringify(okEnvelope({ project_slug: 'a', like_count: 2, view_count: 3 })),
        );
      }
      if (url.endsWith('/api/v1/twin/chat')) {
        return new Response(
          JSON.stringify(okEnvelope({ answer: 'Hi', tools_used: ['t1'], degraded: false })),
        );
      }
      return new Response(JSON.stringify(okEnvelope(['Q1'])));
    });

    const client = new JaxpApiClient({
      apiBaseUrl: 'http://localhost:8080/',
      fetchImpl,
    });

    expect((await client.fetchResumeBundle()).profile.fullName).toBe('Eneisyou');
    expect((await client.fetchProfile()).fullName).toBe('Eneisyou');
    expect(await client.fetchProjects()).toHaveLength(1);
    expect((await client.fetchProjectBySlug('a/b')).slug).toBe('a/b');
    expect(await client.fetchSkills({ category: 'Java', minProficiency: 80 })).toHaveLength(1);
    expect(await client.fetchSkills()).toHaveLength(1);
    expect((await client.fetchResumeAnalytics()).totalSkills).toBe(1);
    expect(await client.fetchVisitorMessages()).toHaveLength(1);
    expect(
      (await client.submitVisitorMessage({ visitorName: 'V2', content: 'C2' })).visitorName,
    ).toBe('V2');
    expect(await client.fetchProjectStats()).toHaveLength(1);
    expect((await client.likeProject('a')).likeCount).toBe(2);
    expect((await client.recordProjectView('a')).viewCount).toBe(3);
    expect(
      (
        await client.askDigitalTwin({
          question: 'Q',
          visitorName: 'Alice',
          company: 'Co',
          contact: 's-1',
        })
      ).answer,
    ).toBe('Hi');
    expect(await client.askDigitalTwin({ question: 'Q2' })).toBeTruthy();
    expect(await client.fetchTwinSuggestions()).toEqual(['Q1']);

    expect(calls.some((c) => c.url.includes('//api/'))).toBe(false);
    expect(calls.some((c) => c.url.includes('minProficiency=80'))).toBe(true);
  });

  it('translates HTTP errors, timeouts, network errors, invalid JSON, empty bodies, and failed envelopes into ApiException', async () => {
    const httpErrClient = new JaxpApiClient({
      fetchImpl: mockJsonFetch(
        { code: 409, message: '版本冲突', trace_id: 'tr-409' },
        { status: 409 },
      ),
    });
    await expect(httpErrClient.fetchProfile()).rejects.toMatchObject({
      name: 'ApiException',
      code: 409,
      message: '版本冲突',
      traceId: 'tr-409',
      statusCode: 409,
    });

    const plainHttpErrClient = new JaxpApiClient({
      fetchImpl: vi.fn(async () => new Response('""', { status: 502 })),
    });
    await expect(plainHttpErrClient.fetchProfile()).rejects.toMatchObject({
      code: 502,
      statusCode: 502,
    });

    const timeoutClient = new JaxpApiClient({
      fetchImpl: vi.fn(async () => {
        const err = new Error('timeout');
        err.name = 'TimeoutError';
        throw err;
      }),
    });
    await expect(timeoutClient.fetchProfile()).rejects.toMatchObject({
      code: -1,
      message: '请求超时，请检查后端单体服务是否已启动',
    });

    const netErrClient = new JaxpApiClient({
      fetchImpl: vi.fn(async () => {
        throw new TypeError('Failed to fetch');
      }),
    });
    await expect(netErrClient.fetchProfile()).rejects.toMatchObject({
      code: -1,
      message: '无法连接后端服务，已自动回退至本地演示模式',
    });

    const badJsonClient = new JaxpApiClient({
      fetchImpl: vi.fn(async () => new Response('<html>502</html>', { status: 200 })),
    });
    await expect(badJsonClient.fetchProfile()).rejects.toMatchObject({
      code: 200,
    });

    const emptyClient = new JaxpApiClient({
      fetchImpl: vi.fn(async () => new Response('   ', { status: 200 })),
    });
    await expect(emptyClient.fetchProfile()).rejects.toMatchObject({
      message: '服务器返回空响应体',
    });

    const bizFailClient = new JaxpApiClient({
      fetchImpl: mockJsonFetch({ code: 400, message: '参数非法', data: null }),
    });
    await expect(bizFailClient.fetchProfile()).rejects.toMatchObject({
      code: 400,
      message: '参数非法',
    });

    const badShapeClient = new JaxpApiClient({
      fetchImpl: mockJsonFetch(okEnvelope({ not: 'array' })),
    });
    await expect(badShapeClient.fetchProjects()).rejects.toMatchObject({ code: -1 });
    await expect(badShapeClient.fetchSkills()).rejects.toMatchObject({ code: -1 });
    await expect(badShapeClient.fetchVisitorMessages()).rejects.toMatchObject({ code: -1 });
    await expect(badShapeClient.fetchProjectStats()).rejects.toMatchObject({ code: -1 });
    await expect(badShapeClient.fetchTwinSuggestions()).rejects.toMatchObject({ code: -1 });
  });
});
