/**
 * 【文件定位】5 个纯 JS 业务用例单元测试（react/lib_common/vmodel/d_put/usecases.test.js）
 *
 * - 所属层级：前端第 2 层 Domain 单元测试。
 */

import { describe, expect, it, vi } from 'vite-plus/test';
import {
  AskDigitalTwinUseCase,
  DEMO_ANALYTICS,
  DEMO_PROFILE,
  FilterSkillsByCategoryUseCase,
  LoadResumeOverviewUseCase,
  SubmitVisitorInquiryUseCase,
  ToggleProjectLikeUseCase,
  VisitorRepository,
} from '../../src/index.js';

describe('LoadResumeOverviewUseCase', () => {
  it('sorts skills and experiences deterministically and prepends 全部 category', async () => {
    const repo = {
      loadResumeSnapshot: vi.fn(async () => ({
        bundle: {
          profile: DEMO_PROFILE,
          experiences: [
            {
              id: 2,
              period: '2022',
              organization: 'B',
              role: 'R',
              icon: 'work',
              highlights: [],
              cameraPreset: 'closeup_right',
              displayOrder: 2,
            },
            {
              id: 1,
              period: '2018',
              organization: 'A',
              role: 'R',
              icon: 'school',
              highlights: [],
              cameraPreset: 'closeup_left',
              displayOrder: 1,
            },
          ],
          skills: [
            {
              id: 1,
              category: 'Backend',
              name: 'zeta',
              proficiency: 90,
              summary: '',
              displayOrder: 2,
            },
            {
              id: 2,
              category: 'Backend',
              name: 'Alpha',
              proficiency: 90,
              summary: '',
              displayOrder: 1,
            },
            {
              id: 3,
              category: 'Frontend',
              name: 'React',
              proficiency: 95,
              summary: '',
              displayOrder: 3,
            },
          ],
          projects: [],
        },
        analytics: DEMO_ANALYTICS,
        isDemoMode: false,
        notice: null,
      })),
    };
    const uc = new LoadResumeOverviewUseCase(/** @type {any} */ (repo));
    const result = await uc.execute();
    expect(result.bundle.experiences.map((e) => e.id)).toEqual([1, 2]);
    expect(result.bundle.skills.map((s) => s.name)).toEqual(['React', 'Alpha', 'zeta']);
    expect(result.skillCategories).toEqual(['全部', 'Frontend', 'Backend']);
  });
});

describe('FilterSkillsByCategoryUseCase', () => {
  const sample = [
    { id: 1, category: 'A', name: 'b', proficiency: 80, summary: '', displayOrder: 1 },
    { id: 2, category: 'A', name: 'a', proficiency: 80, summary: '', displayOrder: 2 },
    { id: 3, category: 'B', name: 'c', proficiency: 92, summary: '', displayOrder: 3 },
  ];

  it('returns all sorted skills when category is empty/null/全部 and filters exact category otherwise', () => {
    const uc = new FilterSkillsByCategoryUseCase();
    expect(uc.execute({ allSkills: sample }).map((s) => s.name)).toEqual(['c', 'a', 'b']);
    expect(uc.execute({ allSkills: sample, selectedCategory: '全部' })).toHaveLength(3);
    expect(uc.execute({ allSkills: sample, selectedCategory: ' A ' }).map((s) => s.name)).toEqual([
      'a',
      'b',
    ]);
  });
});

describe('SubmitVisitorInquiryUseCase', () => {
  it('blocks blank name/content before calling repository and normalizes valid payload', async () => {
    const repo = {
      submitMessageDetailed: vi.fn(async (req) => ({
        message: {
          id: 1,
          visitorName: req.visitorName,
          company: req.company ?? null,
          role: req.role ?? null,
          contact: req.contact ?? null,
          messageType: req.messageType ?? 'GUESTBOOK',
          content: req.content,
          approved: true,
          createdAt: '2026-12-31T00:00:00Z',
        },
        isDemoMode: false,
        feedbackMessage: VisitorRepository.REMOTE_SUBMIT_FEEDBACK,
      })),
    };
    const uc = new SubmitVisitorInquiryUseCase(/** @type {any} */ (repo));

    const badName = await uc.execute({ visitorName: '   ', content: 'hi' });
    expect(badName.isValid).toBe(false);
    expect(badName.feedbackMessage).toBe(SubmitVisitorInquiryUseCase.MISSING_NAME_FEEDBACK);

    const badContent = await uc.execute({ visitorName: 'Alice', content: '  ' });
    expect(badContent.isValid).toBe(false);
    expect(badContent.feedbackMessage).toBe(SubmitVisitorInquiryUseCase.MISSING_CONTENT_FEEDBACK);
    expect(repo.submitMessageDetailed).not.toHaveBeenCalled();

    const okInvite = await uc.execute({
      visitorName: ' Alice ',
      company: '   ',
      role: ' Tech Lead ',
      contact: null,
      messageType: ' interview_invite ',
      content: ' 约聊一下 ',
    });
    expect(okInvite.isValid).toBe(true);
    expect(repo.submitMessageDetailed).toHaveBeenCalledWith({
      visitorName: 'Alice',
      company: null,
      role: 'Tech Lead',
      contact: null,
      messageType: 'INTERVIEW_INVITE',
      content: '约聊一下',
    });

    await uc.execute({ visitorName: 'Bob', messageType: 'OTHER', content: 'Hi' });
    expect(repo.submitMessageDetailed).toHaveBeenLastCalledWith({
      visitorName: 'Bob',
      company: null,
      role: null,
      contact: null,
      messageType: 'GUESTBOOK',
      content: 'Hi',
    });
  });
});

describe('ToggleProjectLikeUseCase', () => {
  it('computes optimistic +1 from existing or default stats and delegates server sync', async () => {
    const repo = {
      likeProject: vi.fn(async (_slug, fallback) => fallback),
    };
    const uc = new ToggleProjectLikeUseCase(/** @type {any} */ (repo));
    const existing = uc.buildOptimisticStats({
      slug: 'jaxp',
      currentStats: { jaxp: { projectSlug: 'jaxp', likeCount: 5, viewCount: 20 } },
    });
    expect(existing).toEqual({ projectSlug: 'jaxp', likeCount: 6, viewCount: 20 });

    const brandNew = uc.buildOptimisticStats({ slug: 'new-p', currentStats: {} });
    expect(brandNew).toEqual({ projectSlug: 'new-p', likeCount: 1, viewCount: 0 });

    expect(await uc.syncWithServer({ slug: 'new-p', optimisticStats: brandNew })).toBe(brandNew);
  });
});

describe('AskDigitalTwinUseCase', () => {
  it('filters blank questions, builds user entry, and fetches assistant turn', async () => {
    const repo = {
      ask: vi.fn(async () => ({
        reply: 'Hello back',
        sessionId: 's-42',
        provider: 'spring-ai-2.0',
        suggestedQuestions: ['Next'],
        isDemoMode: false,
        toolsUsed: ['resume_module_api.get_bundle'],
      })),
    };
    const uc = new AskDigitalTwinUseCase(/** @type {any} */ (repo));
    expect(uc.buildUserEntry('   ')).toBeNull();

    const user = uc.buildUserEntry(' 你好 ', { now: new Date('2026-12-31T00:00:00Z') });
    expect(user?.content).toBe('你好');
    expect(user?.isUser).toBe(true);

    const turn = await uc.fetchAssistantTurn({ question: '你好' });
    expect(turn.sessionId).toBe('s-42');
    expect(turn.assistantEntry.content).toBe('Hello back');
    expect(turn.assistantEntry.toolsUsed).toEqual(['resume_module_api.get_bundle']);
  });
});
