# `flsp` 视觉与交互设计蓝图

> **文档定位**：本文件专门说明个人动态 3D 简历展示站的**视觉配色令牌、响应式断点、四阶段 3D 滚轮单轴公式与章节落点、真实 3D 形象资产替换流程（含 `py_model_blend` Blender 渲染衔接）**，以及后续派生页面可直接复用的 **Google Stitch 4 画板参考提示词**。
>
> 每个 Flutter 组件的逐行实现原理、父子约束与官方 Widget 选型均已按统一 11 标签写在对应源码注释中；全仓 20 模块架构、三栈分层图、学习路线与命令大全请看 [instruct.md](./instruct.md)；快速本地启动请看根目录 [README.md](../README.md)。

---

## 一、视觉基调、核心令牌与源码文件对照表

- **统一电影感深色配色**：全站采用单一的**黑曜石深暗（Cinematic Obsidian）→ 深海松石青（Deep Ocean Cyan/Teal）→ 暖日落橙（Warm Sunset Orange）**流光渐变方案，不设明暗双主题切换，避免单调纯黑块或普通白底表格感。
- **三套前端共用同一套纯展示视觉层**：无论运行 `fl_app_client_riverpod`、`fl_app_client_bloc` 还是 `fl_app_client_cubit`，页面布局、配色、动效与交互完全一致——全部纯展示视图与主题令牌抽离在 `fl_pkg_widget` 中，三套客户端各自仅负责通过不同状态管理框架向视图提供不可变状态与回调。

### 1.1 `FlspThemeTokens` 核心视觉令牌（与 `flsp_theme.dart` 精确同步）

| 令牌分组 | 字段名 | 精确值 | 主要应用场景 |
| :--- | :--- | :--- | :--- |
| **五大基础电影色** | `obsidian` | `#0A1115` | `Scaffold` 底层画布与 3D 舞台渐变最暗端 |
| | `deepTeal` | `#113C46` | 3D 舞台中段冷色过渡、玻璃卡片悬停底色 |
| | `luminousCyan` | `#1E7A82` | 3D 舞台背景中后段冷光提亮 |
| | `sunsetOrange` | `#D97736` | 3D 舞台背景右下暖橙背光过渡 |
| | `amberGlow` | `#F59E0B` | 3D 舞台右下边缘强暖光与高光点 |
| **文字与强调色** | `textPrimary` | `#F6F4EF` | 全站主标题与正文（暖米白，避免纯白刺眼） |
| | `textSecondary` | `#9BB5BC` | 副标题、时间区间与次要标签（雾青灰） |
| | `accentCyan` | `#2DD4BF` | 返回链接高亮、激活图标、顶部加载条、3D 左侧冷光 |
| | `accentOrange` | `#FB923C` | 悬停边框高亮、分类标签、时间线激活点、3D 右侧暖光 |
| | `accentOrangeDeep` | `#F97316` | 高饱和行动按钮（AI 分身 / 发送）暖色终点 |
| **圆角、模糊与断点** | `cardRadius` / `glassBlurSigma` | `16.0 px` / `18.0` | 全局玻璃卡片圆角半径与 `BackdropFilter` 高斯模糊标准差 |
| | 响应式三档视口断点 | `< 768px` / `768–1199px` / `>= 1200px` | 移动端（上 30% 舞台 + 下 70% 标签页）/ 平板端 / 桌面端（左 28% 舞台 + 右 72% 横向专栏） |

### 1.2 视觉与交互能力源码文件对照表

| 视觉或交互能力 | 对应源码文件（内含逐行与参数级中文注释） |
| :--- | :--- |
| 黑·青·橙流光色彩令牌、字体层级、响应式断点与 Material 3 主题 | [`fl_pkg_widget/lib/src/theme/flsp_theme.dart`](../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| 顶部常驻悬浮毛玻璃胶囊导航栏（`BackdropFilter` + `1px` 青橙渐变描边） | [`fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart`](../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| 四阶段单轴进度状态机（`0.00 → 0.25 → 1.50 → 1.85 → 3.20` 正倒放 + 顶栏平滑跳转） | [`fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart`](../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |
| Stage 2 无卡片悬浮 `Résumé` 纵向时间线与当前里程碑聚光灯高亮 | [`fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart`](../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| Stage 4 杂志专栏容器、悬停毛玻璃卡片、交错入场动效、容器级自适应网格 | [`editorial_column.dart`](../fl_pkg_widget/lib/src/components/editorial_column.dart) · [`glass_card.dart`](../fl_pkg_widget/lib/src/components/glass_card.dart) · [`fade_slide_entrance.dart`](../fl_pkg_widget/lib/src/animation/fade_slide_entrance.dart) · [`responsive_container.dart`](../fl_pkg_widget/lib/src/layout/responsive_container.dart) |
| 可替换渲染器的 3D 舞台（内置 7 层 2.5D 矢量光影渲染器 + `.webp` 序列帧渲染器） | [`fl_pkg_widget/lib/src/stage/avatar_stage.dart`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| 共享 3D 外壳、4 大业务专栏与右侧局域项目详情纯展示视图 | [`portfolio_shell_view.dart`](../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) · [`projects_section_view.dart`](../fl_pkg_widget/lib/src/views/projects_section_view.dart) · [`skills_section_view.dart`](../fl_pkg_widget/lib/src/views/skills_section_view.dart) · [`visitor_section_view.dart`](../fl_pkg_widget/lib/src/views/visitor_section_view.dart) · [`twin_chat_section_view.dart`](../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) · [`scoped_project_detail_view.dart`](../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| 三套客户端的 `ShellRoute` 局域路由（`/` ↔ `/projects/:slug`）与薄连接页 | Riverpod：[`app_router.dart`](../fl_app_client_riverpod/lib/router/app_router.dart) · [`portfolio_shell_page.dart`](../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)<br>Bloc：[`app_router.dart`](../fl_app_client_bloc/lib/router/app_router.dart) · [`portfolio_shell_page.dart`](../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart)<br>Cubit：[`app_router.dart`](../fl_app_client_cubit/lib/router/app_router.dart) · [`portfolio_shell_page.dart`](../fl_app_client_cubit/lib/pages/portfolio_shell_page.dart) |

---

## 二、四阶段 3D 滚轮叙事节奏与精确进度公式

整页动效全部绑定在 `NarrativeScrollController` 维护的单轴主进度 `masterProgress`（取值范围 `0.00` 到 `3.20`，滚轮灵敏度 `wheelSensitivity = 0.00145`，指数阻尼追随速率 `lerpSpeed = 8.5`）上：向下滚动为正放，向上滚动为 100% 原路倒放。

```text
[0.00 ─ 0.25]         [0.25 ─ 1.50]                 [1.50 ─ 1.85]              [1.85 ─ 3.20]
Stage 1 首屏待机  ──▶  Stage 2 多机位环绕+时间线  ──▶  Stage 3 拉远左移过渡  ──▶  Stage 4 分屏横向面板
全屏居中 3D 肖像        多角度特写环绕 + cameraPreset   镜头平滑拉远回半身中景      左 28% 常驻 3D 视窗
鼠标实时视线追踪        右侧无卡片悬浮 Résumé 纵滑      人物顺势停靠左侧 ~28%       右 72% 黑青橙面板依次左滑
底部斜体大标题简介      （向下滚正放 / 向上滚 100% 倒放）                            01 → 02 → 03 → 04
```

### 2.1 四阶段归一化子进度公式与机位映射

| 阶段 / 派生属性 | 主轴区间 | 归一化公式（`clamp(..., 0.0, 1.0)`） | 机位预设（`activeCameraPreset`）与画面驱动效果 |
| :--- | :---: | :--- | :--- |
| **Stage 1 · `introFadeProgress`** | `[0.00, 0.25)` | `masterProgress / 0.25` | 固定 `intro_front`；向下滚动时平滑淡出底部开场大标题 |
| **Stage 2 · `orbitProgress`** | `[0.25, 1.50)` | `(masterProgress - 0.25) / (1.50 - 0.25)` | 按履历条目数均分并映射到后端 `ExperienceDto.cameraPreset`；同步推进右侧无卡片 `Résumé` 时间线 |
| **Stage 3 · `dockProgress`** | `[1.50, 1.85)` | `(masterProgress - 1.50) / (1.85 - 1.50)` | 固定 `docked_left`；镜头拉远并停靠桌面端左侧 28%（移动端顶部 30%），右侧面板开始滑入 |
| **Stage 4 · `panelProgress`** | `[1.85, 3.20]` | `(masterProgress - 1.85) / (3.20 - 1.85)` | 固定 `docked_left`；驱动右侧 72% 杂志面板按 `panelProgress` 横向推进 `01 → 02 → 03 → 04` 四个专栏 |

### 2.2 顶部悬浮胶囊栏 6 章节落点与滚轮锁机制

- **6 个章节枚举目标值（`NarrativeChapter`）**：`开场 (0.00)` · `经历 (0.62)` · `01 项目 (1.90)` · `02 技能 (2.35)` · `03 邀约 (2.80)` · `AI 分身 (3.20)`。
- **平滑快进/倒放跳转（Animated Scrub Jump）**：点击顶栏任意章节按钮后，控制器按 `0.9s–2.2s` 的 `Curves.easeInOutCubic` 缓动曲线完整播完沿途每一帧；一旦用户在跳转中途主动拨动滚轮，自动跳转立刻终止并把控制权交还给用户。
- **右侧面板局域路由与滚轮锁（`lockScroll`）**：进入项目详情 `/projects/:slug` 或鼠标移入内部纵向滚动列表（如 AI 对话列表、项目列表）时，自动将 `lockScroll` 置为 `true`，锁定外层 `masterProgress` 并由 `ShellRoute` 保持左侧 28% 3D 舞台原地不重建；返回列表或移出内滚区域后立即解锁。

---

## 三、替换个人 3D 形象资产指南

[`AvatarStageRenderer`](../fl_pkg_widget/lib/src/stage/avatar_stage.dart) 将「3D 渲染实现」与「外层布局和滚轮状态机」完全解耦。准备好自己的真实 3D 模型后，无需修改任何页面布局代码，只需按以下两条路线二选一接入：

1. **路线 A（推荐，跨浏览器帧率最稳）：使用本仓库 `py_model_blend` 渲染 `.webp` 序列帧**
   - 本仓库内置基于 Blender `bpy` 的自动化 3D 渲染流水线（[`pipeline.py`](../py_model_blend/src/py_model_blend/avatar/pipeline.py) 与黑·青·橙 Cycles Metal GPU 光棚 [`studio.py`](../py_model_blend/src/py_model_blend/avatar/studio.py)）。
   - 将个人 3D 胸像 `.glb` 放到 `py_model_blend/assets/raw/avatar/self.glb` 后，在仓库根目录执行以下命令一键自动精修、布光并导出 96 张 `.webp` 环绕帧图（Python 环境安装命令见 [instruct.md §七](./instruct.md#七分层本地验证启动与发布命令速查)）：
     ```bash
     uv run py-model-blend avatar --input-glb py_model_blend/assets/raw/avatar/self.glb --frames 96 --samples 32
     ```
   - 将生成的 90–120 张 `.webp` 帧图复制到前端应用的 `assets/frames/` 目录并在 `pubspec.yaml` 中声明资源，在应用启动时预解码为 `List<ui.Image>`，最后通过 `PortfolioShellPage(stageRenderer: FrameSequenceAvatarStage(frames: decodedFrames))` 传入现成渲染器即可实现 60fps 丝滑正倒放。
2. **路线 B（实时 3D 渲染）：接入 `.glb` 实时场景**
   - 引入 `flutter_scene` 编写自定义 `FlutterSceneAvatarStage implements AvatarStageRenderer`，在 `buildStage(BuildContext context, AvatarStageState state)` 中直接读取传入的 `state.orbitProgress`（环绕进度）、`state.dockProgress`（停靠进度）、`state.cameraPreset`（当前机位名）、`state.pointerOffset`（鼠标视线偏移）和 `state.isSpeaking`（AI 分身回答态），实时驱动 3D 相机视角与角色骨骼动作。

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
