# `flsp` 视觉与交互设计蓝图（代码同步版 + 3D 资产替换指南 + Stitch 生图提示词）

> **文档定位**：本文件与全仓源码注释互为补充——每个 Flutter 组件的详细实现原理、官方 Widget 选型和参数说明均已按统一 11 标签写在对应源码中；本文件专门保留**全局视觉规范、页面与源码文件对照表、3D 资产替换步骤**以及 **Google Stitch 4 画板生图 Prompt**。全仓学习导览与分层架构图请阅读 [instruct.md](./instruct.md)。

---

## 一、视觉基调与源码文件一一对应表

- **核心色调**：**深邃墨黑（Cinematic Black）↔ 深海青蓝（Deep Ocean Cyan/Teal）↔ 暖日落橙（Warm Sunset Orange）** 单一电影感配色模式（不设明暗双主题切换，拒绝大片死黑块或普通白底表格卡片）。
- **设计规范与真实源码对应关系**：

| 视觉或交互能力 | 对应源码文件（内含 11 标签大白话教学注释） |
| :--- | :--- |
| 黑·青·橙流光色彩变量、字体层级与 Material 3 主题 | [`fl_pkg_widget/lib/src/theme/flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| 顶部常驻悬浮胶囊导航栏（半透明磨砂玻璃 `BackdropFilter`） | [`fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| 四阶段单轴进度状态机（`0.00 → 0.25 → 1.50 → 1.85 → 3.20` 正倒放 + 导航平滑飞跃） | [`fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |
| Stage 2 无卡片悬浮 `Résumé` 纵向时间线 | [`fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| Stage 4 杂志专栏容器、悬停玻璃卡片、交错入场动效、自适应宽度容器 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) · [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) · [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) · [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| 可替换渲染器的 3D 舞台（内置矢量光影渲染器 + `.webp` 序列帧渲染器） | [`fl_pkg_widget/lib/src/stage/avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| 共享 3D 外壳与 4 大业务专栏 + 局域项目详情纯展示视图 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) · [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) · [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) · [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) · [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) · [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| 三套控制变量前端的 `ShellRoute` 局域路由（`/` ↔ `/projects/:slug`）与页面胶水 | Riverpod 主线：[`app_router.dart`](../fl_app_client_riverpod/lib/router/app_router.dart) · [`portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)（`fl_app_client_bloc` 与 `fl_app_client_cubit` 同名路径完全对称） |

---

## 二、四阶段 3D 滚轮叙事节奏速查

```text
[0.00 ─ 0.25]         [0.25 ─ 1.50]                 [1.50 ─ 1.85]              [1.85 ─ 3.20]
Stage 1 首屏待机  ──▶  Stage 2 多机位环绕+时间线  ──▶  Stage 3 拉远左移过渡  ──▶  Stage 4 分屏横向面板
全屏居中 3D 肖像        多角度特写环绕 + cameraPreset   镜头平滑拉远回半身中景      左 28% 常驻 3D 视窗
鼠标实时视线追踪        右侧无卡片悬浮 Résumé 纵滑      人物顺势停靠左侧 ~28%       右 72% 黑青橙面板依次左滑
底部斜体大标题简介      （向下滚正放 / 向上滚 100% 倒放）                            01 → 02 → 03 → 04
```

- **顶部悬浮胶囊栏平滑跳转（Animated Scrub Jump）**：点击任意章节按钮后，页面会按 `0.9s–2.2s` 的 `easeInOutCubic` 缓动曲线平滑快进或倒放途经的所有 3D 动画帧；只要用户在跳转中途手动滚动鼠标滚轮，动画会立刻把控制权交还给用户。
- **右侧面板局域路由与滚轮锁**：点击项目卡片进入 `/projects/:slug` 时，只替换右侧 72% 面板里的内容，左侧 28% 的 3D 舞台保持原地不重绘并锁定外层 `masterProgress`；在宽度小于 `768px` 的小屏幕上，布局自动切换为“上 30% 3D 视窗 + 下 70% 标签页”。

---

## 三、替换个人 3D 形象资产指南（无需修改页面布局代码）

[`AvatarStageRenderer`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) 已经把 3D 渲染实现与外层页面布局彻底分开。准备好真实个人 3D 资产后，只需在三套客户端应用的 `PortfolioShellPage(stageRenderer: ...)` 里传入对应渲染器即可：

1. **接入 Blender 导出的 `.webp` 序列帧（兼容性最稳、无实时渲染卡顿）**：把导出的 90–120 张 `.webp` 帧图放进前端应用的 `assets/frames/` 目录，在启动时预解码为 `List<ui.Image>`，再直接传入现成的 `FrameSequenceAvatarStage(frames: decodedFrames)`。
2. **接入实时 `.glb` 3D 模型**：引入 `flutter_scene` 实现一个自定义 `FlutterSceneAvatarStage implements AvatarStageRenderer`，读取传入的 `state.orbitProgress`、`state.dockProgress`、`state.pointerOffset` 与 `state.isSpeaking` 驱动 3D 相机视角和骨骼动作即可。

---

## 四、Google Stitch 专属 4 画板参考 Prompt

> 后续如需继续细化视觉稿或设计衍生页面，可直接复制下面 4 段英文提示词粘贴到 Google Stitch 生成参考图。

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
