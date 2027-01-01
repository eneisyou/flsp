/**
 * 【文件定位】四阶段 3D 滚轮单轴叙事控制器单元测试（react/lib_ui/vmodel/d_put/narrativeScrollController.test.js）
 */

import { describe, expect, it, vi } from 'vite-plus/test';
import {
  NARRATIVE_CHAPTERS,
  NARRATIVE_STAGES,
  NarrativeScrollController,
  easeInOutCubic,
  getChapterTargetProgress,
} from '../../src/index.js';

describe('NarrativeScrollController', () => {
  it('supports forward/reverse wheel scrubbing, chapter mapping, and stage boundaries', () => {
    const ctrl = new NarrativeScrollController();
    const listener = vi.fn();
    const unsubscribe = ctrl.subscribe(listener);

    expect(ctrl.currentStage).toBe(NARRATIVE_STAGES.STAGE1_INTRO);
    expect(ctrl.activeChapter).toBe('intro');
    expect(ctrl.activeCameraPreset(['closeup_left', 'closeup_right'])).toBe('intro_front');

    // 向下滚动进入 Stage 2 并验证机位映射
    ctrl.handleScrollDelta(240);
    for (let i = 0; i < 40; i++) ctrl.stepFrame(16);
    expect(ctrl.masterProgress).toBeGreaterThan(0.25);
    expect(ctrl.currentStage).toBe(NARRATIVE_STAGES.STAGE2_RESUME);
    expect(ctrl.activeChapter).toBe('resume');
    expect(ctrl.activeCameraPreset(['closeup_left', 'closeup_right'])).toBe('closeup_left');
    expect(ctrl.activeCameraPreset([])).toBe('closeup_left');

    // 向上滚轮精确倒放回 Stage 1 起点
    ctrl.handleScrollDelta(-240);
    for (let i = 0; i < 60; i++) ctrl.stepFrame(16);
    expect(ctrl.masterProgress).toBeCloseTo(0, 2);

    // 验证 Stage 3 与 Stage 4 各章节区间
    ctrl.jumpToProgress(1.65);
    expect(ctrl.currentStage).toBe(NARRATIVE_STAGES.STAGE3_DOCK_TRANSITION);
    ctrl.jumpToProgress(1.95);
    expect(ctrl.activeChapter).toBe('projects');
    expect(ctrl.activeCameraPreset(['a'])).toBe('docked_left');
    ctrl.jumpToProgress(2.4);
    expect(ctrl.activeChapter).toBe('skills');
    ctrl.jumpToProgress(2.85);
    expect(ctrl.activeChapter).toBe('contact');
    ctrl.jumpToProgress(3.2);
    expect(ctrl.activeChapter).toBe('twin');
    expect(ctrl.getSnapshot().panelProgress).toBe(1);

    expect(listener).toHaveBeenCalled();
    unsubscribe();
    ctrl.dispose();
  });

  it('animates chapter jumps symmetrically, interrupts on wheel, and respects lockScroll', () => {
    const ctrl = new NarrativeScrollController();
    ctrl.animateToChapter('twin');
    expect(ctrl.isScrubJumping).toBe(true);
    expect(ctrl.targetProgress).toBe(3.2);

    // 步进中途用户拨动滚轮应立刻中断自动飞行并将目标锁回当前已渲染进度
    for (let i = 0; i < 15; i++) ctrl.stepFrame(30);
    const mid = ctrl.masterProgress;
    expect(mid).toBeGreaterThan(0);
    expect(mid).toBeLessThan(3.2);

    ctrl.handleScrollDelta(10);
    expect(ctrl.isScrubJumping).toBe(false);
    expect(ctrl.targetProgress).toBeGreaterThan(mid);

    // 再次完整飞往目标直到自然结束
    ctrl.animateToChapter('projects');
    for (let i = 0; i < 100; i++) ctrl.stepFrame(40);
    expect(ctrl.isScrubJumping).toBe(false);
    expect(ctrl.masterProgress).toBeCloseTo(getChapterTargetProgress('projects'), 4);

    // 锁定滚轮后忽略一切滚轮增量
    ctrl.lockScroll = true;
    ctrl.lockScroll = true;
    const lockedAt = ctrl.targetProgress;
    ctrl.handleScrollDelta(200);
    expect(ctrl.targetProgress).toBe(lockedAt);

    expect(NARRATIVE_CHAPTERS).toHaveLength(6);
    expect(getChapterTargetProgress('unknown')).toBe(0);
    expect(easeInOutCubic(0.5)).toBeCloseTo(0.5, 4);
    expect(easeInOutCubic(0.2)).toBeLessThan(0.2);
    expect(easeInOutCubic(0.8)).toBeGreaterThan(0.8);
    ctrl.dispose();
  });
});
