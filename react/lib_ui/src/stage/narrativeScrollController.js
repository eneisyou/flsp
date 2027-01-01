/**
 * 【文件定位】四阶段 3D 滚轮单轴叙事阻尼控制器（react/lib_ui/src/stage/narrativeScrollController.js）
 *
 * - 所属层级：前端第 3 层 UI -> 3D 舞台交互控制（`stage/`）。
 * - 【作用与原理】
 *   将鼠标滚轮增量、触控板滑动和顶栏章节点击统一收敛到一条连续的单轴主进度 `masterProgress`（`0.00..3.20`），
 *   向下滚动正放、向上滚动 100% 原路倒放：
 *   - Stage 1（`0.00..0.25`）：首屏全屏居中 3D 肖像与底部大标题淡出；
 *   - Stage 2（`0.25..1.50`）：多关键帧 3D 环绕特写与右侧无卡片 `Résumé` 时间线；
 *   - Stage 3（`1.50..1.85`）：镜头拉远并停靠桌面端左侧 28% / 移动端顶部 30%；
 *   - Stage 4（`1.85..3.20`）：左侧 3D 视窗常驻，右侧 72% 杂志面板按 `panelProgress` 横向推进 01→04。
 *   同时内置顶栏平滑快进/倒放（Animated Scrub Jump，`0.9s..2.2s` 缓入缓出曲线）和滚轮即时打断机制，
 *   并在静止到达目标值后自动停止 `requestAnimationFrame` 实现零后台功耗。
 */

/*
【作用与原理】四阶段 3D 滚轮叙事状态机（VS Code PlantUML 插件预览）
@startuml
skinparam shadowing false
[*] --> Stage1_Intro : masterProgress = 0.00
Stage1_Intro --> Stage2_Resume : 向下滚轮 (正放)
Stage2_Resume --> Stage1_Intro : 向上滚轮 (100% 倒放)
Stage2_Resume --> Stage3_Dock : 向下滚轮
Stage3_Dock --> Stage4_Split : 向下滚轮
Stage4_Split --> ScrubJumping : 点击顶栏任意章节 (0.9s~2.2s)
ScrubJumping --> Stage4_Split : 抵达终点 / 滚轮中途打断交还控制权
Stage4_Split --> ScrollLocked : 进入 /projects/:slug 或鼠标悬停内滚列表
ScrollLocked --> Stage4_Split : 返回列表或移出内滚区
@enduml
*/

/**
 * 四个主叙事阶段枚举常量对象（遵循 TypeScript 7 规范，用 `Object.freeze` 替代废弃的 JSDoc `@enum`）。
 */
export const NARRATIVE_STAGES = Object.freeze({
  STAGE1_INTRO: 'stage1Intro',
  STAGE2_RESUME: 'stage2Resume',
  STAGE3_DOCK_TRANSITION: 'stage3DockTransition',
  STAGE4_SPLIT_PANEL: 'stage4SplitPanel',
});

/**
 * 顶部悬浮胶囊导航栏 6 个快捷章节配置列表（严格对齐 `doc/vision.md` §2.2）。
 *
 * @typedef {Object} NarrativeChapterItem
 * @property {string} key - 章节稳定键名，用于 `data-testid="jaxp.nav.chapter.<key>"`。
 * @property {string} label - 导航按钮上展示的中文短标签。
 * @property {number} targetProgress - 点击后平滑快进/倒放到达的主轴进度落点。
 */

/** @type {readonly NarrativeChapterItem[]} */
export const NARRATIVE_CHAPTERS = Object.freeze([
  Object.freeze({ key: 'intro', label: '开场', targetProgress: 0.0 }),
  Object.freeze({ key: 'resume', label: '经历', targetProgress: 0.62 }),
  Object.freeze({ key: 'projects', label: '01 项目', targetProgress: 1.9 }),
  Object.freeze({ key: 'skills', label: '02 技能', targetProgress: 2.35 }),
  Object.freeze({ key: 'contact', label: '03 邀约', targetProgress: 2.8 }),
  Object.freeze({ key: 'twin', label: 'AI 分身', targetProgress: 3.2 }),
]);

/**
 * 按章节键名查找对应的目标主进度落点，未命中时返回开场 `0.0`。
 *
 * @param {string} chapterKey - 章节键名（例如 `'projects'`、`'twin'`）。
 * @returns {number} 对应的 `masterProgress` 目标值。
 */
export function getChapterTargetProgress(chapterKey) {
  const found = NARRATIVE_CHAPTERS.find((chapter) => chapter.key === chapterKey);
  return found ? found.targetProgress : 0.0;
}

/**
 * 将数值安全钳位到闭区间 `[min, max]` 内。
 *
 * @param {number} value - 原始输入数值。
 * @param {number} min - 下界。
 * @param {number} max - 上界。
 * @returns {number} 钳位后的安全数值。
 */
export function clamp(value, min, max) {
  if (value < min) return min;
  if (value > max) return max;
  return value;
}

/**
 * 三次缓入缓出曲线函数（与 React `Curves.easeInOutCubic` 数学等效，用于顶栏平滑快进/倒放）。
 *
 * @param {number} t - 归一化时间进度 `[0, 1]`。
 * @returns {number} 缓动后的进度值 `[0, 1]`。
 */
export function easeInOutCubic(t) {
  const x = clamp(t, 0, 1);
  return x < 0.5 ? 4 * x * x * x : 1 - (-2 * x + 2) ** 3 / 2;
}

/**
 * 单轴 3D 叙事控制器快照对象（每次进度变化后推送给订阅视图）。
 *
 * @typedef {Object} NarrativeScrollSnapshot
 * @property {number} masterProgress - 当前画面实际渲染进度（`0.00..3.20`）。
 * @property {number} targetProgress - 目标进度（`0.00..3.20`）。
 * @property {number} introFadeProgress - Stage 1 大标题淡出归一化进度（`0..1`）。
 * @property {number} orbitProgress - Stage 2 环绕与时间线归一化进度（`0..1`）。
 * @property {number} dockProgress - Stage 3 拉远停靠归一化进度（`0..1`）。
 * @property {number} panelProgress - Stage 4 四专栏横滑归一化进度（`0..1`）。
 * @property {string} currentStage - 当前离散阶段标识（取自 `NARRATIVE_STAGES`）。
 * @property {string} activeChapter - 当前高亮顶栏章节键名（取自 `NARRATIVE_CHAPTERS`）。
 * @property {boolean} lockScroll - 外层滚轮锁当前状态。
 * @property {boolean} isScrubJumping - 是否正在执行顶栏点击平滑飞行。
 */

/**
 * 单轴物理阻尼与顶栏快进跳转控制器（纯 JS，可在 Node 单测中通过 `stepFrame(deltaMs)` 确定性驱动）。
 */
export class NarrativeScrollController {
  static MIN_PROGRESS = 0.0;
  static STAGE1_END = 0.25;
  static STAGE2_END = 1.5;
  static STAGE3_END = 1.85;
  static MAX_PROGRESS = 3.2;

  /**
   * 构造单轴叙事控制器实例。
   *
   * @param {Object} [options={}] - 控制器参数选项。
   * @param {number} [options.initialProgress=0] - 初始主轴进度值（直链打开项目详情时传入 `1.9` 确保右侧面板到位）。
   * @param {number} [options.wheelSensitivity=0.00145] - 滚轮像素转进度灵敏度系数。
   * @param {number} [options.lerpSpeed=8.5] - 帧率无关指数阻尼追随速率。
   */
  constructor({ initialProgress = 0, wheelSensitivity = 0.00145, lerpSpeed = 8.5 } = {}) {
    const clamped = clamp(
      initialProgress,
      NarrativeScrollController.MIN_PROGRESS,
      NarrativeScrollController.MAX_PROGRESS,
    );
    /** @type {number} */
    this.wheelSensitivity = wheelSensitivity;
    /** @type {number} */
    this.lerpSpeed = lerpSpeed;
    /** @type {number} */
    this._masterProgress = clamped;
    /** @type {number} */
    this._targetProgress = clamped;
    /** @type {boolean} */
    this._lockScroll = false;
    /** @type {boolean} */
    this._isScrubJumping = false;
    /** @type {number} */
    this._scrubStart = 0;
    /** @type {number} */
    this._scrubEnd = 0;
    /** @type {number} */
    this._scrubElapsed = 0;
    /** @type {number} */
    this._scrubDuration = 1.2;
    /** @type {number | null} */
    this._rafId = null;
    /** @type {number | null} */
    this._lastRafTime = null;
    /** @type {Set<() => void>} */
    this._listeners = new Set();
    /** @type {NarrativeScrollSnapshot} 缓存当前快照引用，满足 React 19 useSyncExternalStore 引用稳定性要求。 */
    this._snapshot = this._buildSnapshot();
  }

  /**
   * 当前已渲染的主进度值（`0.00..3.20`）。
   *
   * @returns {number} 实时主进度。
   */
  get masterProgress() {
    return this._masterProgress;
  }

  /**
   * 目标主进度值（`0.00..3.20`）。
   *
   * @returns {number} 目标主进度。
   */
  get targetProgress() {
    return this._targetProgress;
  }

  /**
   * 外层滚轮锁当前开关状态。
   *
   * @returns {boolean} 为 `true` 时锁定外层滚轮。
   */
  get lockScroll() {
    return this._lockScroll;
  }

  /**
   * 设置外层滚轮锁状态（变化时立刻通知所有订阅方同步）。
   *
   * @param {boolean} value - 新的滚轮锁开关值。
   */
  set lockScroll(value) {
    this.setLockScroll(value);
  }

  /**
   * 以显式方法调用更新外层滚轮锁状态（方便 React 组件在 Effect 与事件处理中调用而不直接改写状态对象属性）。
   *
   * @param {boolean} value - 新的滚轮锁开关值。
   */
  setLockScroll(value) {
    if (this._lockScroll === value) return;
    this._lockScroll = value;
    this._notify();
  }

  /**
   * 是否正在执行顶栏点击触发的平滑快进/倒放动画。
   *
   * @returns {boolean} 飞行态布尔值。
   */
  get isScrubJumping() {
    return this._isScrubJumping;
  }

  /** @returns {number} Stage 1 大标题淡出归一化进度 `[0, 1]`。 */
  get introFadeProgress() {
    return clamp(this._masterProgress / NarrativeScrollController.STAGE1_END, 0, 1);
  }

  /** @returns {number} Stage 2 环绕特写归一化进度 `[0, 1]`。 */
  get orbitProgress() {
    return clamp(
      (this._masterProgress - NarrativeScrollController.STAGE1_END) /
        (NarrativeScrollController.STAGE2_END - NarrativeScrollController.STAGE1_END),
      0,
      1,
    );
  }

  /** @returns {number} Stage 3 拉远停靠归一化进度 `[0, 1]`。 */
  get dockProgress() {
    return clamp(
      (this._masterProgress - NarrativeScrollController.STAGE2_END) /
        (NarrativeScrollController.STAGE3_END - NarrativeScrollController.STAGE2_END),
      0,
      1,
    );
  }

  /** @returns {number} Stage 4 四专栏横滑归一化进度 `[0, 1]`。 */
  get panelProgress() {
    return clamp(
      (this._masterProgress - NarrativeScrollController.STAGE3_END) /
        (NarrativeScrollController.MAX_PROGRESS - NarrativeScrollController.STAGE3_END),
      0,
      1,
    );
  }

  /** @returns {string} 当前离散主阶段名称（取自 `NARRATIVE_STAGES`）。 */
  get currentStage() {
    if (this._masterProgress < NarrativeScrollController.STAGE1_END) {
      return NARRATIVE_STAGES.STAGE1_INTRO;
    }
    if (this._masterProgress < NarrativeScrollController.STAGE2_END) {
      return NARRATIVE_STAGES.STAGE2_RESUME;
    }
    if (this._masterProgress < NarrativeScrollController.STAGE3_END) {
      return NARRATIVE_STAGES.STAGE3_DOCK_TRANSITION;
    }
    return NARRATIVE_STAGES.STAGE4_SPLIT_PANEL;
  }

  /** @returns {string} 顶部导航栏当前应高亮的章节键名。 */
  get activeChapter() {
    if (this._masterProgress < NarrativeScrollController.STAGE1_END) return 'intro';
    if (this._masterProgress < NarrativeScrollController.STAGE3_END) return 'resume';
    if (this._masterProgress < 2.18) return 'projects';
    if (this._masterProgress < 2.62) return 'skills';
    if (this._masterProgress < 3.02) return 'contact';
    return 'twin';
  }

  /**
   * 订阅进度变化事件（兼容 React 19 `useSyncExternalStore`）。
   *
   * @param {() => void} listener - 每次状态快照变化后触发的无参回调。
   * @returns {() => void} 取消订阅清理函数。
   */
  subscribe(listener) {
    this._listeners.add(listener);
    return () => {
      this._listeners.delete(listener);
    };
  }

  /**
   * 导出当前帧完整只读快照对象（仅在状态变化 `_notify()` 时重建引用，避免 `useSyncExternalStore` 死循环重渲染）。
   *
   * @returns {NarrativeScrollSnapshot} 当前叙事状态不可变快照。
   */
  getSnapshot() {
    return this._snapshot;
  }

  /**
   * 根据内部进度字段构建一份全新的冻结快照对象。
   *
   * @returns {NarrativeScrollSnapshot} 新的不可变状态快照。
   */
  _buildSnapshot() {
    return Object.freeze({
      masterProgress: this._masterProgress,
      targetProgress: this._targetProgress,
      introFadeProgress: this.introFadeProgress,
      orbitProgress: this.orbitProgress,
      dockProgress: this.dockProgress,
      panelProgress: this.panelProgress,
      currentStage: this.currentStage,
      activeChapter: this.activeChapter,
      lockScroll: this._lockScroll,
      isScrubJumping: this._isScrubJumping,
    });
  }

  /**
   * 根据 Stage 2 环绕进度把当前 3D 机位映射到后端履历预设名。
   *
   * @param {readonly string[]} presets - 来自 `bundle.experiences` 的机位预设名列表。
   * @returns {string} 当前激活的 3D 机位预设名。
   */
  activeCameraPreset(presets) {
    if (this._masterProgress < NarrativeScrollController.STAGE1_END) return 'intro_front';
    if (this._masterProgress >= NarrativeScrollController.STAGE2_END) return 'docked_left';
    if (presets.length === 0) return 'closeup_left';
    const index = clamp(Math.floor(this.orbitProgress * presets.length), 0, presets.length - 1);
    return presets[index];
  }

  /**
   * 处理浏览器鼠标滚轮或触控板纵向像素增量（正值向下正放，负值向上倒放）。
   *
   * @param {number} deltaY - 原始滚轮事件纵向像素增量。
   */
  handleScrollDelta(deltaY) {
    if (this._lockScroll || deltaY === 0) return;
    // 用户在顶栏自动飞行中途拨动滚轮时立刻中止飞行，防止放手后被拉回旧终点。
    if (this._isScrubJumping) {
      this._isScrubJumping = false;
      this._targetProgress = this._masterProgress;
    }
    const clampedDelta = clamp(deltaY, -240, 240);
    this._targetProgress = clamp(
      this._targetProgress + clampedDelta * this.wheelSensitivity,
      NarrativeScrollController.MIN_PROGRESS,
      NarrativeScrollController.MAX_PROGRESS,
    );
    this._ensureRafRunning();
  }

  /**
   * 启动平滑快进或倒放动画飞往指定主轴进度（按跨度在 `0.9s..2.2s` 之间自适应时长）。
   *
   * @param {number} target - 目标主进度值。
   */
  animateToProgress(target) {
    const clamped = clamp(
      target,
      NarrativeScrollController.MIN_PROGRESS,
      NarrativeScrollController.MAX_PROGRESS,
    );
    const distance = Math.abs(clamped - this._masterProgress);
    if (distance < 1e-4) {
      this._isScrubJumping = false;
      this._targetProgress = clamped;
      return;
    }
    this._isScrubJumping = true;
    this._scrubStart = this._masterProgress;
    this._scrubEnd = clamped;
    this._scrubElapsed = 0;
    const ratio = clamp(distance / NarrativeScrollController.MAX_PROGRESS, 0, 1);
    this._scrubDuration = 0.9 + ratio * 1.3;
    this._targetProgress = clamped;
    this._ensureRafRunning();
    this._notify();
  }

  /**
   * 平滑飞往顶部导航栏指定章节落点。
   *
   * @param {string} chapterKey - 章节键名（例如 `'projects'`、`'contact'`、`'twin'`）。
   */
  animateToChapter(chapterKey) {
    this.animateToProgress(getChapterTargetProgress(chapterKey));
  }

  /**
   * 立即定位到指定主进度值（不播放飞行过渡，供详情直链初始化或测试使用）。
   *
   * @param {number} value - 目标主进度值。
   */
  jumpToProgress(value) {
    const clamped = clamp(
      value,
      NarrativeScrollController.MIN_PROGRESS,
      NarrativeScrollController.MAX_PROGRESS,
    );
    this._isScrubJumping = false;
    this._masterProgress = clamped;
    this._targetProgress = clamped;
    this._stopRaf();
    this._notify();
  }

  /**
   * 按指定毫秒步长推进一帧阻尼或飞行动画（既服务于真实 `rAF`，也供 Vitest 确定性步进测试）。
   *
   * @param {number} deltaMs - 距离上一帧经过的毫秒数（内部封顶 50ms 防止切标签页后画面瞬移）。
   */
  stepFrame(deltaMs) {
    const dt = clamp(deltaMs / 1000, 0, 0.05);
    if (dt <= 0) return;

    let changed = false;
    if (this._isScrubJumping) {
      this._scrubElapsed += dt;
      const linearT = clamp(this._scrubElapsed / this._scrubDuration, 0, 1);
      const curvedT = easeInOutCubic(linearT);
      const next = this._scrubStart + (this._scrubEnd - this._scrubStart) * curvedT;
      if (Math.abs(next - this._masterProgress) > 1e-6) {
        this._masterProgress = clamp(
          next,
          NarrativeScrollController.MIN_PROGRESS,
          NarrativeScrollController.MAX_PROGRESS,
        );
        changed = true;
      }
      if (linearT >= 1) {
        this._masterProgress = this._scrubEnd;
        this._targetProgress = this._scrubEnd;
        this._isScrubJumping = false;
        changed = true;
      }
    } else {
      const diff = this._targetProgress - this._masterProgress;
      if (Math.abs(diff) > 1e-4) {
        // 帧率无关指数衰减公式：无论显示器是 60Hz 还是 120Hz，相同时间内的滚动手感完全一致。
        const alpha = clamp(1 - Math.exp(-this.lerpSpeed * dt), 0, 1);
        this._masterProgress = clamp(
          this._masterProgress + diff * alpha,
          NarrativeScrollController.MIN_PROGRESS,
          NarrativeScrollController.MAX_PROGRESS,
        );
        changed = true;
      } else if (this._masterProgress !== this._targetProgress) {
        this._masterProgress = this._targetProgress;
        changed = true;
      }
    }

    if (changed) {
      this._notify();
    }
    if (!this._isScrubJumping && Math.abs(this._targetProgress - this._masterProgress) <= 1e-4) {
      this._stopRaf();
    }
  }

  /**
   * 销毁控制器并释放可能仍在调度的 `requestAnimationFrame` 回调。
   */
  dispose() {
    this._stopRaf();
    this._listeners.clear();
  }

  /** 启动按需 `requestAnimationFrame` 帧循环（仅在浏览器环境可用时运行）。 */
  _ensureRafRunning() {
    if (this._rafId !== null || typeof window === 'undefined') return;
    if (typeof window.requestAnimationFrame !== 'function') return;
    this._lastRafTime = null;
    /**
     * 每一帧动画步进回调，计算相邻两帧时间差并驱动阻尼插值。
     *
     * @param {number} now - 浏览器 `requestAnimationFrame` 传入的高精度毫秒时间戳。
     */
    const tick = (now) => {
      if (this._lastRafTime === null) {
        this._lastRafTime = now;
      } else {
        const delta = now - this._lastRafTime;
        this._lastRafTime = now;
        this.stepFrame(delta);
      }
      if (this._isScrubJumping || Math.abs(this._targetProgress - this._masterProgress) > 1e-4) {
        this._rafId = window.requestAnimationFrame(tick);
      } else {
        this._rafId = null;
        this._lastRafTime = null;
      }
    };
    this._rafId = window.requestAnimationFrame(tick);
  }

  /** 停止当前 `requestAnimationFrame` 回调并清零计时基准。 */
  _stopRaf() {
    if (this._rafId !== null && typeof window !== 'undefined') {
      window.cancelAnimationFrame?.(this._rafId);
    }
    this._rafId = null;
    this._lastRafTime = null;
  }

  /** 刷新缓存快照引用并通知全部订阅监听方。 */
  _notify() {
    this._snapshot = this._buildSnapshot();
    for (const listener of this._listeners) {
      listener();
    }
  }
}
