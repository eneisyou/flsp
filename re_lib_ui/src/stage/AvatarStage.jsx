/**
 * 【文件定位】可插拔 3D 叙事舞台与双内置渲染引擎（re_lib_ui/src/stage/AvatarStage.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 3D 舞台层（`stage/`）。
 * - 【作用与原理】
 *   将「页面布局与滚轮状态机」和「底层图形渲染实现」彻底解耦，内置两套即插即用的渲染器：
 *   1. `InteractiveStylizedAvatarStage`（默认）：7 层 HTML5 `<canvas>` 电影感 2.5D 视差舞台
 *      （黑·青·橙五色渐变底板、双散景氛围光、四阶段摄影机轨迹、双倾斜全息轨道环与卫星、
 *      球面视差人物半身像、Stage 2 右侧暗青渐晕护眼遮罩、AI 说话脉冲光环）；
 *   2. `FrameSequenceAvatarStage`：接收 `py_model_blend` 渲染导出的 96 帧 `.webp` 图片数组，
 *      按 `orbitProgress` 精确取帧实现 60fps 无卡顿正倒放，彻底规避 `<video>` 倒放掉帧问题。
 */

import { useEffect, useRef, useState } from 'react';
import { FLSP_THEME_TOKENS } from '../theme/flspTheme.js';
import { clamp } from './narrativeScrollController.js';
import styles from './AvatarStage.module.css';

/**
 * 引擎无关的单帧舞台状态快照，由 `PortfolioShellView` 组装传入具体渲染器。
 *
 * @typedef {Object} AvatarStageState
 * @property {number} orbitProgress - Stage 2 环绕归一化进度（`0..1`）。
 * @property {number} dockProgress - Stage 3 拉远停靠归一化进度（`0..1`）。
 * @property {string} cameraPreset - 当前激活的 3D 机位预设名。
 * @property {{ x: number, y: number }} pointerOffset - 归一化鼠标偏移向量（`[-1, 1]`）。
 * @property {boolean} isSpeaking - AI 数字分身是否正在思考或回答（驱动脉冲光环与口型律动）。
 * @property {boolean} compactMobileDock - 为 `true` 时停靠于顶部居中 30%（移动端），否则停靠桌面左侧 28%。
 */

/**
 * 分段正弦缓动多关键帧偏航角解算（驱动 Stage 2 三段式侧颜环绕特写）。
 *
 * @param {number} orbit - 钳位后的 Stage 2 环绕进度（`0..1`）。
 * @returns {number} 水平偏航角（负值朝左、正值朝右）。
 */
function evaluateOrbitYaw(orbit) {
  if (orbit <= 0) return 0;
  if (orbit < 0.35) {
    const t = Math.sin(((orbit / 0.35) * Math.PI) / 2);
    return -0.56 * t;
  }
  if (orbit < 0.72) {
    const t = Math.sin((((orbit - 0.35) / 0.37) * Math.PI) / 2);
    return -0.56 + (0.54 + 0.56) * t;
  }
  const t = Math.sin((((orbit - 0.72) / 0.28) * Math.PI) / 2);
  return 0.54 + (0.18 - 0.54) * t;
}

/**
 * 线性插值工具函数。
 *
 * @param {number} a - 起点值。
 * @param {number} b - 终点值。
 * @param {number} t - 插值权重（`0..1`）。
 * @returns {number} 插值结果。
 */
function lerp(a, b, t) {
  return a + (b - a) * t;
}

/**
 * 在 HTML5 2D Canvas 上按由远及近顺序绘制 7 层电影感 2.5D 视差人物舞台。
 *
 * @param {CanvasRenderingContext2D} ctx - 2D 绘图上下文。
 * @param {number} width - 画布逻辑宽度（像素）。
 * @param {number} height - 画布逻辑高度（像素）。
 * @param {AvatarStageState} state - 当前帧只读舞台状态快照。
 * @param {number} ambientPhase - 8 秒周期环境呼吸相位（`0..1`）。
 */
function drawStylizedStageFrame(ctx, width, height, state, ambientPhase) {
  const orbit = clamp(state.orbitProgress, 0, 1);
  const dock = clamp(state.dockProgress, 0, 1);
  const dockEase = 1 - (1 - dock) ** 3;
  const breathe = Math.sin(ambientPhase * Math.PI * 2);
  const speakingPulse = state.isSpeaking ? 0.55 + 0.45 * Math.sin(ambientPhase * Math.PI * 16) : 0;

  // 第 1 层：黑曜石 -> 深海青 -> 暖日落橙五色斜向电影感渐变底板。
  const bg = ctx.createLinearGradient(0, 0, width, height);
  bg.addColorStop(0, FLSP_THEME_TOKENS.obsidian);
  bg.addColorStop(0.36, FLSP_THEME_TOKENS.deepTeal);
  bg.addColorStop(0.62, FLSP_THEME_TOKENS.luminousCyan);
  bg.addColorStop(0.86, FLSP_THEME_TOKENS.sunsetOrange);
  bg.addColorStop(1, FLSP_THEME_TOKENS.amberGlow);
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, width, height);

  // 第 2 层：左荧光青 + 右暖橙双动态径向散景氛围光。
  const cyanCenterX = width * (0.28 - dockEase * 0.1 + breathe * 0.015);
  const cyanCenterY = height * (0.34 + orbit * 0.08);
  const cyanGrad = ctx.createRadialGradient(
    cyanCenterX,
    cyanCenterY,
    0,
    cyanCenterX,
    cyanCenterY,
    Math.max(width, height) * 0.52,
  );
  cyanGrad.addColorStop(0, `rgba(45, 212, 191, ${0.24 + speakingPulse * 0.12})`);
  cyanGrad.addColorStop(0.55, 'rgba(17, 60, 70, 0.08)');
  cyanGrad.addColorStop(1, 'rgba(17, 60, 70, 0)');
  ctx.fillStyle = cyanGrad;
  ctx.fillRect(0, 0, width, height);

  const orangeCenterX = width * (0.78 - dockEase * 0.42);
  const orangeCenterY = height * (0.64 - orbit * 0.14 + breathe * 0.015);
  const orangeGrad = ctx.createRadialGradient(
    orangeCenterX,
    orangeCenterY,
    0,
    orangeCenterX,
    orangeCenterY,
    Math.max(width, height) * 0.48,
  );
  orangeGrad.addColorStop(0, `rgba(251, 146, 60, ${0.3 + speakingPulse * 0.1})`);
  orangeGrad.addColorStop(0.52, 'rgba(217, 119, 54, 0.1)');
  orangeGrad.addColorStop(1, 'rgba(217, 119, 54, 0)');
  ctx.fillStyle = orangeGrad;
  ctx.fillRect(0, 0, width, height);

  // 第 3 层：四阶段摄影机中心点、景别缩放与偏航/俯仰角计算。
  const anchorX = state.compactMobileDock
    ? width * 0.5
    : lerp(lerp(width * 0.5, width * 0.33, orbit), width * 0.145, dockEase);
  const anchorY = state.compactMobileDock
    ? lerp(lerp(height * 0.48, height * 0.44, orbit), height * 0.18, dockEase)
    : lerp(lerp(height * 0.47, height * 0.45, orbit), height * 0.52, dockEase);

  const baseRadius = Math.min(width, height) * 0.2;
  const closeupScale = 1 + Math.sin(orbit * Math.PI * 0.85) * 0.44;
  const scale = lerp(closeupScale, state.compactMobileDock ? 0.52 : 0.84, dockEase);
  const r = baseRadius * scale;
  const cx = anchorX;
  const cy = anchorY + breathe * 4;

  const pointerInfluence = 1 - orbit * 0.45;
  const yaw = lerp(
    evaluateOrbitYaw(orbit) + state.pointerOffset.x * 0.28 * pointerInfluence,
    0.26 + state.pointerOffset.x * 0.14,
    dockEase,
  );
  const pitch = lerp(
    Math.sin(orbit * Math.PI * 1.5) * 0.12 + state.pointerOffset.y * 0.18 * pointerInfluence,
    state.pointerOffset.y * 0.1 + (state.isSpeaking ? breathe * 0.04 : 0),
    dockEase,
  );

  // 第 4 层：双层倾斜全息轨道环与公转暖橙卫星光点。
  ctx.save();
  ctx.translate(cx, cy - r * 0.05);
  ctx.rotate(-0.22 + yaw * 0.35 + ambientPhase * 0.12);
  ctx.beginPath();
  ctx.ellipse(0, 0, r * 1.56, r * 0.56, 0, 0, Math.PI * 2);
  ctx.lineWidth = 1.2 + speakingPulse * 1.2;
  const ringGrad = ctx.createLinearGradient(-r * 1.56, 0, r * 1.56, 0);
  ringGrad.addColorStop(0, `rgba(45, 212, 191, ${0.42 + speakingPulse * 0.32})`);
  ringGrad.addColorStop(1, `rgba(251, 146, 60, ${0.46 + speakingPulse * 0.28})`);
  ctx.strokeStyle = ringGrad;
  ctx.stroke();

  ctx.rotate(0.62 + orbit * 0.45);
  ctx.beginPath();
  ctx.ellipse(0, 0, r * 1.26, r * 0.42, 0, 0, Math.PI * 2);
  ctx.lineWidth = 0.9;
  ctx.strokeStyle = `rgba(45, 212, 191, ${0.24 + speakingPulse * 0.25})`;
  ctx.stroke();

  const satAngle = ambientPhase * Math.PI * 2 + orbit * Math.PI;
  const satX = Math.cos(satAngle) * r * 1.26;
  const satY = Math.sin(satAngle) * r * 0.42;
  ctx.beginPath();
  ctx.arc(satX, satY, 3.5 + speakingPulse * 2.5, 0, Math.PI * 2);
  ctx.fillStyle = FLSP_THEME_TOKENS.accentOrange;
  ctx.fill();
  ctx.restore();

  // 第 5 层：2.5D 球面视差人物半身像（光晕、夹克、颈部、头部、头发、双眼与嘴部）。
  const shiftX = yaw * r * 0.42;
  const shiftY = pitch * r * 0.28;

  const halo = ctx.createRadialGradient(cx, cy - r * 0.08, 0, cx, cy - r * 0.08, r * 1.9);
  halo.addColorStop(0, `rgba(45, 212, 191, ${0.18 + speakingPulse * 0.18})`);
  halo.addColorStop(0.58, `rgba(251, 146, 60, ${0.12 + speakingPulse * 0.12})`);
  halo.addColorStop(1, 'rgba(10, 17, 21, 0)');
  ctx.fillStyle = halo;
  ctx.beginPath();
  ctx.arc(cx, cy - r * 0.08, r * 2.0, 0, Math.PI * 2);
  ctx.fill();

  // 双肩立领夹克轮廓。
  ctx.beginPath();
  ctx.moveTo(cx - r * 1.42, cy + r * 1.85);
  ctx.quadraticCurveTo(cx - r * 1.18, cy + r * 0.92, cx - r * 0.34, cy + r * 0.78);
  ctx.lineTo(cx + r * 0.34, cy + r * 0.78);
  ctx.quadraticCurveTo(cx + r * 1.18, cy + r * 0.92, cx + r * 1.42, cy + r * 1.85);
  ctx.closePath();
  const jacketGrad = ctx.createLinearGradient(
    cx - r * 1.3,
    cy + r * 0.8,
    cx + r * 1.3,
    cy + r * 1.8,
  );
  jacketGrad.addColorStop(0, '#0E2A33');
  jacketGrad.addColorStop(0.56, '#143C47');
  jacketGrad.addColorStop(1, '#28211C');
  ctx.fillStyle = jacketGrad;
  ctx.fill();
  ctx.lineWidth = 2;
  ctx.strokeStyle = ringGrad;
  ctx.stroke();

  // 颈部。
  ctx.fillStyle = '#9BA0A2';
  ctx.beginPath();
  ctx.roundRect(cx - r * 0.22 + shiftX * 0.15, cy + r * 0.42, r * 0.44, r * 0.48, r * 0.18);
  ctx.fill();

  // 头部（冷青左缘光 -> 暖橙右主光）。
  const headGrad = ctx.createRadialGradient(
    cx + r * 0.35 + shiftX * 0.3,
    cy - r * 0.35,
    r * 0.1,
    cx,
    cy - r * 0.04,
    r * 1.05,
  );
  headGrad.addColorStop(0, '#F5CBA7');
  headGrad.addColorStop(0.55, '#C89B82');
  headGrad.addColorStop(1, '#2D5560');
  ctx.fillStyle = headGrad;
  ctx.beginPath();
  ctx.roundRect(cx - r * 0.76, cy - r * 0.91, r * 1.52, r * 1.72, [
    r * 0.76,
    r * 0.76,
    r * 0.66,
    r * 0.66,
  ]);
  ctx.fill();

  // 风格化顶部短发轮廓。
  ctx.fillStyle = '#0B161B';
  ctx.beginPath();
  ctx.ellipse(cx + shiftX * 0.1, cy - r * 0.62, r * 0.78, r * 0.46, 0, Math.PI, Math.PI * 2);
  ctx.fill();

  // 追焦双眼与高光瞳孔（随鼠标视线向量同步移动）。
  const eyeY = cy - r * 0.08 + shiftY;
  const eyeSpread = r * 0.28;
  for (const dir of [-1, 1]) {
    const ex = cx + dir * eyeSpread + shiftX;
    ctx.fillStyle = '#0B161B';
    ctx.beginPath();
    ctx.ellipse(ex, eyeY, r * 0.095, r * 0.115, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = FLSP_THEME_TOKENS.accentCyan;
    ctx.beginPath();
    ctx.arc(ex + state.pointerOffset.x * r * 0.025, eyeY - r * 0.025, r * 0.028, 0, Math.PI * 2);
    ctx.fill();
  }

  // 口型：AI 发言时按正弦声波动态开合，静默时呈柔和微笑弧线。
  ctx.strokeStyle = state.isSpeaking ? FLSP_THEME_TOKENS.accentOrange : '#5B3D32';
  ctx.lineWidth = r * 0.055;
  ctx.lineCap = 'round';
  ctx.beginPath();
  const mouthY = cy + r * 0.34 + shiftY;
  const mouthX = cx + shiftX * 0.9;
  if (state.isSpeaking) {
    ctx.ellipse(mouthX, mouthY, r * 0.14, r * (0.04 + speakingPulse * 0.09), 0, 0, Math.PI * 2);
    ctx.stroke();
  } else {
    ctx.moveTo(mouthX - r * 0.18, mouthY);
    ctx.quadraticCurveTo(mouthX, mouthY + r * (0.1 + breathe * 0.01), mouthX + r * 0.18, mouthY);
    ctx.stroke();
  }

  // 第 6 层：Stage 2 右侧暗青渐晕护眼遮罩，提高无卡片暖白履历文字对比度。
  const scrimStrength = clamp(orbit * (1 - dockEase), 0, 1);
  if (scrimStrength > 0.01) {
    const scrim = ctx.createLinearGradient(width * 0.3, 0, width, 0);
    scrim.addColorStop(0, 'rgba(10, 24, 30, 0)');
    scrim.addColorStop(1, `rgba(10, 24, 30, ${0.56 * scrimStrength})`);
    ctx.fillStyle = scrim;
    ctx.fillRect(0, 0, width, height);
  }
}

/**
 * 内置渲染器 A：7 层 Canvas 电影感 2.5D 视差人物舞台。
 *
 * @param {Object} props - 组件属性。
 * @param {AvatarStageState} props.state - 当前帧只读舞台状态快照。
 * @returns {import('react').JSX.Element} 铺满全屏的背景 `<canvas>` 舞台元素。
 */
export function InteractiveStylizedAvatarStage({ state }) {
  const canvasRef = useRef(/** @type {HTMLCanvasElement | null} */ (null));
  const stateRef = useRef(state);
  useEffect(() => {
    stateRef.current = state;
  }, [state]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return undefined;
    const ctx = canvas.getContext('2d');
    if (!ctx) return undefined;

    /** 按设备像素比同步画布尺寸，确保 Retina 高清屏下人物边缘锐利。 */
    const syncSize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const rect = canvas.getBoundingClientRect();
      const logicalW = rect.width || window.innerWidth || 1440;
      const logicalH = rect.height || window.innerHeight || 960;
      canvas.width = Math.round(logicalW * dpr);
      canvas.height = Math.round(logicalH * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      drawStylizedStageFrame(ctx, logicalW, logicalH, stateRef.current, 0);
    };

    syncSize();
    window.addEventListener('resize', syncSize);

    let rafId = 0;
    const startTime = performance.now();
    /**
     * 8 秒周期环境呼吸渲染循环。
     *
     * @param {number} now - 浏览器 `requestAnimationFrame` 传入的高精度毫秒时间戳，用于计算当前环境呼吸相位。
     */
    const renderLoop = (now) => {
      const phase = ((now - startTime) % 8000) / 8000;
      const rect = canvas.getBoundingClientRect();
      drawStylizedStageFrame(
        ctx,
        rect.width || window.innerWidth || 1440,
        rect.height || window.innerHeight || 960,
        stateRef.current,
        phase,
      );
      rafId = window.requestAnimationFrame(renderLoop);
    };
    if (typeof window.requestAnimationFrame === 'function') {
      rafId = window.requestAnimationFrame(renderLoop);
    }

    return () => {
      window.removeEventListener('resize', syncSize);
      if (rafId && typeof window.cancelAnimationFrame === 'function') {
        window.cancelAnimationFrame(rafId);
      }
    };
  }, []);

  return (
    <div className={styles.stageLayer} data-camera-preset={state.cameraPreset}>
      <canvas ref={canvasRef} className={styles.canvas} aria-hidden="true" />
      <div className={styles.grainOverlay} aria-hidden="true" />
    </div>
  );
}

/**
 * 内置渲染器 B：Blender `py_model_blend` 预渲染 `.webp` 序列帧舞台（支持 60fps 顺滑正倒放）。
 *
 * @param {Object} props - 组件属性。
 * @param {AvatarStageState} props.state - 当前帧只读舞台状态快照。
 * @param {readonly string[]} props.frames - 按环绕角度排序的 `.webp` 图片 URL 数组。
 * @returns {import('react').JSX.Element} 序列帧渲染舞台元素。
 */
export function FrameSequenceAvatarStage({ state, frames }) {
  const [loaded] = useState(() => frames.length > 0);
  if (!loaded || frames.length === 0) {
    return <InteractiveStylizedAvatarStage state={state} />;
  }
  const index = clamp(Math.floor(state.orbitProgress * (frames.length - 1)), 0, frames.length - 1);
  return (
    <div className={styles.stageLayer} data-camera-preset={state.cameraPreset}>
      <img
        src={frames[index]}
        alt="3D 个人肖像环绕帧"
        className={styles.frameImage}
        style={{
          transform: state.compactMobileDock
            ? `translateY(${-state.dockProgress * 22}%) scale(${1 - state.dockProgress * 0.35})`
            : `translateX(${-state.dockProgress * 32}%) scale(${1 - state.dockProgress * 0.14})`,
        }}
      />
      <div className={styles.grainOverlay} aria-hidden="true" />
    </div>
  );
}
