/**
 * 【文件定位】三大数据仓储在线/离线回退单元测试（react/lib_common/vmodel/d_put/repositories.test.js）
 *
 * - 所属层级：前端第 1 层 Data 仓储层单元测试。
 */

import { describe, expect, it, vi } from 'vite-plus/test';
import {
  DEMO_ANALYTICS,
  DEMO_BUNDLE,
  DEMO_VISITOR_MESSAGES,
  ResumeRepository,
  TwinRepository,
  VisitorRepository,
  toAssistantChatEntry,
} from '../../src/index.js';

describe('ResumeRepository', () => {
  it('returns online snapshot when remote succeeds and falls back to demo on error', async () => {
    const onlineClient = {
      fetchResumeBundle: vi.fn(async () => DEMO_BUNDLE),
      fetchResumeAnalytics: vi.fn(async () => DEMO_ANALYTICS),
    };
    const onlineRepo = new ResumeRepository(/** @type {any} */ (onlineClient));
    const ok = await onlineRepo.loadResumeSnapshot();
    expect(ok.isDemoMode).toBe(false);
    expect(ok.notice).toBeNull();
    expect(ok.bundle.profile.fullName).toBe('Eneisyou');

    const offlineClient = {
      fetchResumeBundle: vi.fn(async () => {
        throw new Error('offline');
      }),
      fetchResumeAnalytics: vi.fn(async () => DEMO_ANALYTICS),
    };
    const offlineRepo = new ResumeRepository(/** @type {any} */ (offlineClient));
    const fallback = await offlineRepo.loadResumeSnapshot();
    expect(fallback.isDemoMode).toBe(true);
    expect(fallback.notice).toBe(ResumeRepository.DEMO_FALLBACK_NOTICE);
    expect(fallback.bundle).toBe(DEMO_BUNDLE);
  });
});

describe('VisitorRepository', () => {
  it('merges remote stats over baseline, handles likes and submit online/offline', async () => {
    const onlineClient = {
      fetchVisitorMessages: vi.fn(async () => [
        {
          id: 99,
          visitorName: 'Remote',
          company: 'Co',
          role: 'SE',
          contact: null,
          messageType: 'GUESTBOOK',
          content: 'OK',
          approved: true,
          createdAt: '2026-12-31T00:00:00Z',
        },
      ]),
      fetchProjectStats: vi.fn(async () => [
        { projectSlug: 'jaxp-monorepo', likeCount: 999, viewCount: 1000 },
      ]),
      likeProject: vi.fn(async () => ({
        projectSlug: 'jaxp-monorepo',
        likeCount: 1000,
        viewCount: 1000,
      })),
      submitVisitorMessage: vi.fn(async (req) => ({
        id: 100,
        visitorName: req.visitorName,
        company: req.company ?? null,
        role: req.role ?? null,
        contact: req.contact ?? null,
        messageType: req.messageType ?? 'GUESTBOOK',
        content: req.content,
        approved: true,
        createdAt: '2026-12-31T00:00:00Z',
      })),
    };
    const repo = new VisitorRepository(/** @type {any} */ (onlineClient));
    const init = await repo.loadInitialData();
    expect(init.isDemoMode).toBe(false);
    expect(init.messages).toHaveLength(1);
    expect(init.projectStats['jaxp-monorepo'].likeCount).toBe(999);

    const liked = await repo.likeProject('jaxp-monorepo', {
      projectSlug: 'jaxp-monorepo',
      likeCount: 1,
      viewCount: 1,
    });
    expect(liked.likeCount).toBe(1000);

    const submitted = await repo.submitMessage({
      visitorName: 'Tester',
      content: 'Nice',
    });
    expect(submitted.id).toBe(100);

    const detailed = await repo.submitMessageDetailed({
      visitorName: 'Tester',
      content: 'Nice',
    });
    expect(detailed.isDemoMode).toBe(false);
    expect(detailed.feedbackMessage).toBe(VisitorRepository.REMOTE_SUBMIT_FEEDBACK);

    const offlineClient = {
      fetchVisitorMessages: vi.fn(async () => {
        throw new Error('down');
      }),
      fetchProjectStats: vi.fn(async () => {
        throw new Error('down');
      }),
      likeProject: vi.fn(async () => {
        throw new Error('down');
      }),
      submitVisitorMessage: vi.fn(async () => {
        throw new Error('down');
      }),
    };
    const offlineRepo = new VisitorRepository(/** @type {any} */ (offlineClient));
    const offInit = await offlineRepo.loadInitialData();
    expect(offInit.isDemoMode).toBe(true);
    expect(offInit.messages).toBe(DEMO_VISITOR_MESSAGES);

    const fallbackStats = { projectSlug: 'x', likeCount: 7, viewCount: 3 };
    expect(await offlineRepo.likeProject('x', fallbackStats)).toBe(fallbackStats);

    const offSubmit = await offlineRepo.submitMessageDetailed({
      visitorName: 'Off',
      content: 'Hello',
    });
    expect(offSubmit.isDemoMode).toBe(true);
    expect(offSubmit.feedbackMessage).toBe(VisitorRepository.DEMO_SUBMIT_FEEDBACK);
    expect(offSubmit.message.messageType).toBe('GUESTBOOK');
  });
});

describe('TwinRepository', () => {
  it('handles online suggestions/chat and all 4 offline keyword fallback branches', async () => {
    const onlineClient = {
      fetchTwinSuggestions: vi.fn(async () => ['自定义问题 1']),
      askDigitalTwin: vi.fn(async () => ({
        answer: '来自后端 Spring AI',
        toolsUsed: ['resume_module_api.get_bundle'],
        degraded: false,
      })),
    };
    const onlineRepo = new TwinRepository(/** @type {any} */ (onlineClient), {
      offlineThinkingDelayMs: 0,
    });
    expect(await onlineRepo.loadSuggestedQuestions()).toEqual(['自定义问题 1']);

    const onlineReply = await onlineRepo.ask({ message: '你好', sessionId: 's-1' });
    expect(onlineReply.isDemoMode).toBe(false);
    expect(onlineReply.provider).toBe('spring-ai-2.0');
    expect(onlineReply.sessionId).toBe('s-1');
    const entry = toAssistantChatEntry(onlineReply, {
      id: 'fixed-a',
      now: new Date('2026-12-31T00:00:00Z'),
    });
    expect(entry.id).toBe('fixed-a');
    expect(entry.isUser).toBe(false);
    expect(entry.toolsUsed).toEqual(['resume_module_api.get_bundle']);

    const emptySuggestClient = {
      fetchTwinSuggestions: vi.fn(async () => []),
      askDigitalTwin: vi.fn(async () => ({
        answer: '降级回答',
        toolsUsed: [],
        degraded: true,
      })),
    };
    const degradedRepo = new TwinRepository(/** @type {any} */ (emptySuggestClient), {
      offlineThinkingDelayMs: 0,
    });
    expect(await degradedRepo.loadSuggestedQuestions()).toEqual(
      TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
    );
    expect((await degradedRepo.ask({ message: 'hi' })).provider).toBe('spring-ai-degraded');

    const offlineClient = {
      fetchTwinSuggestions: vi.fn(async () => {
        throw new Error('offline');
      }),
      askDigitalTwin: vi.fn(async () => {
        throw new Error('offline');
      }),
    };
    const offlineRepo = new TwinRepository(/** @type {any} */ (offlineClient), {
      offlineThinkingDelayMs: 0,
    });
    expect(await offlineRepo.loadSuggestedQuestions()).toEqual(
      TwinRepository.DEFAULT_SUGGESTED_QUESTIONS,
    );

    const arch = await offlineRepo.ask({ message: '介绍 jaxp 架构' });
    expect(arch.toolsUsed).toContain('queryResumeBundle');
    const java = await offlineRepo.ask({ message: '说说 Java Spring 技能' });
    expect(java.toolsUsed).toEqual(['querySkillsMatrix']);
    const contact = await offlineRepo.ask({ message: '如何面试联系' });
    expect(contact.toolsUsed).toEqual(['queryContactProfile']);
    const other = await offlineRepo.ask({ message: '你好呀' });
    expect(other.toolsUsed).toEqual(['localResumeSnapshot']);
  });
});
