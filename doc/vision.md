# `flsp` 视觉与交互设计蓝图

> **文档定位**：本文件专门讲清楚个人 3D 简历展示站的**视觉配色基调、四阶段 3D 滚轮叙事节奏、真实 3D 形象资产替换流程（含 `py_model_blend` Blender 渲染衔接）**，以及后续画衍生页面可直接复用的 **Google Stitch 4 画板参考提示词**。
>
> 每个 Flutter 组件的逐行代码原理、尺寸约束和官方 Widget 选型，都已经用统一标签直接写在源码注释里；全仓 20 模块架构、三栈分层图与学习路线请看 [instruct.md](./instruct.md)。

---

## 一、视觉基调与源码文件对照表

- **电影感核心色调**：全站只做一套统一的**深邃墨黑（Cinematic Black）↔ 深海青蓝（Deep Ocean Cyan/Teal）↔ 暖日落橙（Warm Sunset Orange）**流光配色，不额外做亮暗双主题切换，避免单调的大片死黑背景或普通的白底后台表格感。
- **三套前端共用同一套视觉壳子**：不管你打开 `fl_app_client_riverpod`、`fl_app_client_bloc` 还是 `fl_app_client_cubit`，看到的画面、动效和交互 100% 一模一样——因为所有纯展示界面全部抽离在共享包 `fl_pkg_widget` 中，三套客户端各自只负责用不同的状态管理框架给界面喂数据。

| 视觉或交互能力 | 对应源码文件（打开即见大白话注释） |
| :--- | :--- |
| 黑·青·橙流光色彩变量、字体层级与 Material 3 主题 | [`fl_pkg_widget/lib/src/theme/flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| 顶部常驻悬浮毛玻璃胶囊导航栏（`BackdropFilter` + 渐变描边） | [`fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| 四阶段单轴进度状态机（`0.00 → 0.25 → 1.50 → 1.85 → 3.20` 正倒放 + 平滑飞跃） | [`fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |
| Stage 2 无卡片悬浮 `Résumé` 纵向时间线 | [`fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| Stage 4 杂志专栏容器、悬停毛玻璃卡片、交错入场动效、容器级自适应宽度 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) · [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) · [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) · [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| 可替换渲染器的 3D 舞台（内置 2.5D 矢量光影渲染器 + `.webp` 序列帧渲染器） | [`fl_pkg_widget/lib/src/stage/avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| 共享 3D 外壳、4 大业务专栏与右侧局域项目详情纯展示视图 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) · [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) · [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) · [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) · [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) · [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| 三套客户端的 `ShellRoute` 局域路由（`/` ↔ `/projects/:slug`）与薄连接页 | Riverpod：[`app_router.dart`](../fl_app_client_riverpod/lib/router/app_router.dart) · [`portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)<br>Bloc / Cubit：[`fl_app_client_bloc/.../app_router.dart`](../fl_app_client_bloc/lib/router/app_router.dart) · [`fl_app_client_cubit/.../app_router.dart`](../fl_app_client_cubit/lib/router/app_router.dart)（三套目录与行为完全对称） |

---

## 二、四阶段 3D 滚轮叙事节奏

整页所有动效都绑在同一根“时间轴进度值 `masterProgress`（`0.00` 到 `3.20`）”上——往下滚鼠标就是正放电影，往上滚就是 100% 倒放：

```text
[0.00 ─ 0.25]         [0.25 ─ 1.50]                 [1.50 ─ 1.85]              [1.85 ─ 3.20]
Stage 1 首屏待机  ──▶  Stage 2 多机位环绕+时间线  ──▶  Stage 3 拉远左移过渡  ──▶  Stage 4 分屏横向面板
全屏居中 3D 肖像        多角度特写环绕 + cameraPreset   镜头平滑拉远回半身中景      左 28% 常驻 3D 视窗
鼠标实时视线追踪        右侧无卡片悬浮 Résumé 纵滑      人物顺势停靠左侧 ~28%       右 72% 黑青橙面板依次左滑
底部斜体大标题简介      （向下滚正放 / 向上滚 100% 倒放）                            01 → 02 → 03 → 04
```

- **顶部悬浮胶囊栏平滑跳转（Animated Scrub Jump）**：点击顶部导航栏任意章节按钮，画面会按 `0.9s–2.2s` 的 `easeInOutCubic` 缓动曲线平滑快进或倒放途经的所有 3D 帧；一旦你在飞跃途中自己拨动滚轮，控制权会立刻交还给你，绝不和用户抢滚动条。
- **右侧面板局域路由与滚轮锁**：点进某个项目详情（`/projects/:slug`）时，路由只替换右侧 72% 区域的内容，左侧 28% 的 3D 舞台原地保活、不闪屏不重绘，并自动锁住外层 `masterProgress` 防止误滚；在宽度小于 `768px` 的窄屏设备上，会自动切为“上 30% 3D 视窗 + 下 70% 标签页”的移动端布局。

---

## 三、替换个人 3D 形象资产指南

[`AvatarStageRenderer`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) 已经把“3D 画面怎么画”和“外层页面怎么排版”彻底拆开。你准备好自己的真实 3D 模型后，不需要改任何页面布局代码，只需按下面两种路线二选一即可：

1. **路线 A（推荐，最稳零卡顿）：用本仓库内置的 `py_model_blend` 渲染 `.webp` 序列帧**
   - 本仓库已经自带基于 Blender `bpy` 的自动化 3D 渲染工厂（[`pipeline.py`](../py_model_blend/src/py_model_blend/avatar/pipeline.py) 与黑·青·橙 Cycles Metal GPU 光棚 [`studio.py`](../py_model_blend/src/py_model_blend/avatar/studio.py)）。
   - 在仓库根目录把你的个人 3D 胸像 `.glb` 交给 `py_model_blend`，一键自动修模、打光并导出 96 张 `.webp` 环绕帧图（完整 Python 环境初始化命令见 [instruct.md §七](./instruct.md#七分层本地验证启动与发布命令速查)）：
     ```bash
     uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96
     ```
   - 把导出的 90–120 张 `.webp` 帧图放进前端应用的 `assets/frames/` 并在启动时预解码为 `List<ui.Image>`，最后在 `PortfolioShellPage(stageRenderer: FrameSequenceAvatarStage(frames: decodedFrames))` 传入现成渲染器即可实现丝滑正倒放。
2. **路线 B（实时 3D 渲染）：接入 `.glb` 实时场景**
   - 引入 `flutter_scene` 编写自定义 `FlutterSceneAvatarStage implements AvatarStageRenderer`，读取框架实时传进来的 `state.orbitProgress`（环绕进度）、`state.dockProgress`（停靠进度）、`state.pointerOffset`（鼠标视线偏移）和 `state.isSpeaking`（AI 分身说话状态），去驱动 3D 相机视角和骨骼动作即可。

---

## 四、Google Stitch 专属 4 画板参考提示词

> 后续如果需要继续细化视觉稿、调整构图或派生新页面，可以直接复制下面 4 段英文 Prompt 到 Google Stitch 生成参考图。

### 画板 1：Stage 1 全屏黑·青·橙渐变 3D 肖像开场 + 顶部悬浮胶囊导航栏（Desktop 1440×900）

```text
Design a full-screen cinematic editorial 3D scrollytelling landing page (Desktop 1440x900) for a creative full-stack engineer's personal portfolio.

Signature Color Palette (Single Unified Mode — Black to Cyan/Teal to Warm Orange Mutual Gradient):
- NEVER use flat monotonous solid black or plain white SaaS layouts.
- Full-bleed atmospheric background: rich, smooth diagonal cinematic gradient seamlessly blending deep obsidian black (#0A1115) -> deep ocean teal & luminous cyan (#113C46 -> #1E7A82) -> warm sunset orange glow (#D97736 -> #F59E0B), finished with subtle fine film grain texture.

Fixed Top Floating Pill Navbar (centered, 16px from top edge, inspired by intro3d.com):
- Full-pill capsule bar (border-radius: 999px, height 54px, width ~820px) with frosted translucent black-to-teal-to-orange glass surface and a crisp 1px cyan-to-orange gradient hairline border.
- Left: playful minimalist icon + brand name "eneisyou" with subtle cyan-orange accent.
- Center: clean navigation links ("Intro", "Résumé", "01 Projects", "02 Skills", "03 Contact") in warm off-white (#F6F4EF).
- Right: thin vertical divider, GitHub icon, and a vibrant cyan-to-orange gradient pill CTA button ("AI Twin").

Main Stage:
- Centerpiece: a stylized Pixar-like 3D character bust portrait facing forward with playful personality and cinematic teal-and-orange rim lighting, centered cleanly on the canvas.
- Bottom center overlay (NO boxed cards, NO cluttered buttons): large expressive handwritten artistic title in warm off-white (#F6F4EF): "About Eneisyou", followed by two concise lines of clean sans-serif intro text below.
```

### 画板 2：Stage 2 3D 侧颜特写环绕 + 右侧无卡片 `Résumé` 纵向时间线（Desktop 1440×900）

```text
Design the second scroll keyframe (Desktop 1440x900) of the exact same black-to-cyan-to-orange cinematic 3D scrollytelling portfolio. Keep the EXACT SAME floating frosted capsule navbar fixed at the top center.

Composition:
- Background & Left 60%: extreme close-up side-profile shot of the stylized 3D character portrait bathed in rich teal-and-orange cinema rim lighting with shallow depth-of-field bokeh against the dark-obsidian-to-teal-to-orange film-grain backdrop.
- Right 40% overlay (ZERO card boxes, floating directly over a gentle dark-teal radial vignette):
  - Top elegant italic serif heading in warm white (#F6F4EF): "Résumé".
  - A full-height ultra-thin 1px vertical timeline hairline with a glowing warm sunset-orange dot (#FB923C) on the active milestone.
  - Clean vertical milestones stacked along the line: monospace year range ("2021 - 2025") in soft cyan-gray (#9BB5BC), small monochrome badge icon, bold warm-white company/university title, role subtitle, and 2–3 concise bullet lines.
```

### 画板 3：Stage 4 左 28% 3D 视窗 + 右 72% 黑·青·橙流光渐变横向杂志面板（Desktop 1440×900）

```text
Design the split-screen interactive portfolio view (Desktop 1440x900) of the same website. Keep the EXACT SAME floating frosted pill navbar fixed at the top center across the viewport.

Layout & Color Flow:
- Left 28% viewport column: cropped vertical slice of the stylized 3D character bust portrait against the obsidian-teal-orange film-grain backdrop, facing toward the right panel.
- Right 72% viewport panel: sleek editorial surface featuring a deep multi-stop gradient flowing from deep obsidian (#0C1317) through midnight ocean teal (#102B34 -> #17464F) into a subtle warm sunset-orange ambient glow (#3D2418) in the lower-right corner; generous top padding (88px) below the floating top navbar.
- Inside the right panel, horizontally arranged magazine columns separated by ultra-thin 1px subtle cyan-orange hairlines:
  - Main visible column ("01"): tiny monospace "01", bold warm-white "Featured Projects", mid-right floating rounded preview thumbnail, bottom interactive 1px hairline list with warm-orange category tags and cyan like counts.
  - Next column peeking on the far right edge ("02"): tiny monospace "02", "Tech Stack & Architecture".
```

### 画板 4：右侧面板内「项目详情页」与「`04` AI 数字分身」（保持左侧 28% 3D 视窗与悬浮顶栏不变）

```text
Design two alternate interactive views strictly contained inside the same right 72% flowing Black -> Cyan/Teal -> Warm Orange gradient editorial panel, while keeping the left 28% 3D character portrait column and the top floating pill navbar completely intact:
1. Scoped Project Detail View: top minimal back link "<- Back to 01 Projects" in glowing cyan (#2DD4BF), bold warm-white project title, crisp monospace tech tags with subtle cyan and warm-orange tinted borders (Java 25, Spring Boot 4, Flutter, JPA, MyBatis, Liquibase, CloudEvents), wide rounded architecture showcase block, clean readable warm-white editorial body text, and cyan-to-orange gradient outline CTA buttons ("Live Demo", "GitHub").
2. Column "04 AI Digital Twin" View: top monospace "04" + bold warm-white heading "Ask My Digital Twin", 3 translucent dark-teal suggested interviewer question chips, conversational chat bubbles (user messages in cyan-to-orange gradient pills, AI twin replies in translucent dark-teal glass cards with cyan @Tool badges), and a sleek rounded glass input bar at the bottom.
```
