# `flsp` 视觉与交互设计规范：黑·青·橙电影渐变 3D 叙事网站（综合全量定稿版 + Google Stitch 蓝本）

> **文档定位**：综合全部交互讨论、`3D简历示例.mov` 视频逐帧表现与 `intro3d.com/zh` 顶栏参考，形成 `fl_pkg_widget` 与 `fl_app_client` 的唯一视觉与动效真相源，并附 **Google Stitch 直接可用的 4 张关键帧画板 Prompt**。

---

## 一、核心视觉定位：黑 ↔ 青 ↔ 橙三色相互渐变（单一电影模式，无明暗切换）

- **核心调性**：**Cinematic Teal & Orange（好莱坞电影级黑·青·橙调色） · Editorial 3D Scrollytelling · Fine Film Grain（细腻胶片颗粒）**
- **为什么不是“死黑”也不是“纯白”**：
  - 保留参考视频深邃、沉浸、高级的电影感基调，但**绝不用大片死气沉沉的纯黑单色块**；
  - 也不做割裂的亮/暗主题切换——全站统一采用 **「深曜石黑 ↔ 深海青/青碧 ↔ 暖日落橙」三色之间相互流动渐变** 作为视觉主旋律：黑色负责承托层次与文字对比，青色赋予科技呼吸感与空间纵深，橙色点亮人物轮廓光、重点标签与交互焦点。

### Design Tokens（黑·青·橙三色流光色板）

| Token 名称 | 色值 / 渐变定义 | 使用场景 |
| :--- | :--- | :--- |
| `stageGradient` | `linear-gradient(135deg, #0A1115 0%, #113C46 38%, #1E7A82 65%, #D97736 92%, #F59E0B 100%)` | 3D 人物舞台氛围底色（深黑打底 → 青绿过渡 → 暖橙边缘辉光 + 细腻胶片颗粒层） |
| `stageOverlayScrim` | `linear-gradient(90deg, rgba(10, 17, 21, 0.0) 32%, rgba(10, 24, 30, 0.52) 100%)` | Stage 2 特写时右侧轻柔黑青暗角，确保悬浮暖白 `Résumé` 时间线清晰锐利 |
| `topBarSurface` | `linear-gradient(90deg, rgba(10, 18, 22, 0.78) 0%, rgba(15, 52, 60, 0.72) 55%, rgba(62, 34, 20, 0.68) 100%)` + `backdrop-filter: blur(18px)` | 顶部常驻悬浮胶囊横 Bar（致敬 `intro3d.com/zh` 形态，内蕴极克制的黑→青→橙流光通透感） |
| `topBarBorder` | `linear-gradient(90deg, rgba(45, 212, 191, 0.35), rgba(249, 115, 22, 0.45))`（`1px` 细描边） | 顶部悬浮胶囊横 Bar 轮廓光边 |
| `topBarCtaGradient` | `linear-gradient(90deg, #14B8A6 0%, #F97316 100%)`（文字 `#091114` 或 `#FFFFFF`） | 顶部横 Bar 右侧高亮胶囊主按钮（`AI 分身`） |
| `panelSurface` | `linear-gradient(145deg, #0C1317 0%, #102B34 48%, #17464F 74%, #3D2418 100%)`（叠局部柔和青/橙径向环境光晕） | Stage 4 右侧 72% 个人介绍面板底面——以**黑 → 青 → 橙**深邃渐变取代单调死黑，层次通透且对比极佳 |
| `panelCardSurface` | `rgba(14, 34, 41, 0.56)` + `1px solid rgba(45, 212, 191, 0.18)` | 面板内表单输入框、数字分身聊天气泡、项目详情内容区块 |
| `panelDivider` | `linear-gradient(180deg, rgba(45, 212, 191, 0.14), rgba(249, 115, 22, 0.14))`（`1px` 细线） | 极细竖向栏位分割线与项目列表横线 |
| `textPrimary` | `#F6F4EF`（暖纸白） | 主标题、项目名称、核心正文 |
| `textSecondary` | `#9BB5BC`（柔和青灰） | 编号 `01`–`04`、副标题、时间年份与次要说明 |
| `accentCyan` | `#2DD4BF`（清透青碧） | 链接高亮、导航活跃态、技术进度条起点、AI 工具徽标 |
| `accentOrange` | `#FB923C` / `#F97316`（暖日落橙） | 右侧列表分类标签（`微服务架构`、`互动项目`）、时间线高亮圆点、Hover 提亮与进度条终点 |

### 字体排版系统
- **艺术展示大标题**：`Playfair Display Italic` / 手绘艺术感展示体（`About Eneisyou`、`Résumé`）
- **中文与无衬线正文**：`PingFang SC` / `Noto Sans SC` / `Inter`
- **编号、年份与技术栈标签**：`JetBrains Mono`（`01`–`04`、`2021 - 2026`、`Java 25`、`Spring Boot 4`）

---

## 二、顶部常驻悬浮胶囊横 Bar（`intro3d` 形态 + 完整动画快进/倒放）

固定悬浮于视口顶部居中（距顶 `16px`，`z-index` 最高，**不随页面滚动移动或消失**）：

- **视觉结构**：
  - 全圆角胶囊（`border-radius: 999px`），桌面端宽约 `780px–920px`，高 `54px`，黑→青→橙微透磨砂底色 + `1px` 青橙渐变细边。
  - **左**：极简图形 Logo + `eneisyou`（后缀以青→橙渐变点缀）
  - **中**：章节快捷跳转项——`开场` · `经历` · `01 项目` · `02 技能` · `03 邀约`（当前所处阶段自动亮起青→橙渐变指示点/文字高亮）
  - **右**：极细竖分割线 + GitHub 图标 + 青→橙渐变高亮胶囊主按钮 **「AI 分身」**（直达 `04`）
- **核心动效铁律 —— 快速跳转必须完整播放中间动画（Animated Scrub Jump）**：
  - 点击横 Bar 中任意章节进行快速跳转时，**绝不瞬间硬切跳过动画**；
  - 而是通过 `AnimationController` 以 **`easeInOutCubic` 连续电影运镜曲线（跨度自适应 `0.9s–2.2s`）** 驱动 `masterProgress` 完整经过所有中间帧——清晰呈现 3D 环绕特写 → 时间线掠过 → 镜头拉远左移 → 右侧面板滑入并横向停靠至目标栏位；
  - 向前回跳则完整流畅倒放；且播放中途只要用户滚动鼠标滚轮，**立刻无缝交还手动滚轮控制权**。

---

## 三、全流程四阶段 3D 滚轮叙事状态机（正放与完整倒放）

综合前几轮界面描述与 `3D简历示例.mov`（`00:00 → 00:12`）的逐帧运动节奏，全站由单一连续主进度轴 **`masterProgress ∈ [0.00, 3.20]`**（配合 Lerp 物理阻尼平滑 macOS 触控板惯性）统一驱动；**向下滚轮正放，向上滚轮严格按逆序完整倒放**：

```text
[0.00 ─ 0.25]         [0.25 ─ 1.50]                 [1.50 ─ 1.85]              [1.85 ─ 3.20]
Stage 1 首屏待机  ──▶  Stage 2 多机位环绕+时间线  ──▶  Stage 3 拉远左移过渡  ──▶  Stage 4 分屏横向面板
全屏居中 3D 肖像        相机按经历节点多角度特写环绕    镜头平滑拉远回半身中景      左 28% 常驻 3D 视窗
鼠标实时眼球微动        右侧无卡片悬浮 Résumé 纵滑      人物顺势偏置至左侧 ~28%     右 72% 黑青橙面板依次左滑
底部艺术标题简介        时间线节点与特写视角同步推进                               01 → 02 → 03 → 04
```

### Stage 1：全屏居中 3D 开场 + 鼠标微动（`0.00 → 0.25`，视频 `00:00–00:03`）
- 个人 3D 半身像置中，背景为深邃流动的**黑 → 青 → 橙**电影渐变 + 细腻胶片颗粒；顶部悬浮胶囊横 Bar 常驻。
- **鼠标实时眼球/头部微追踪**：指针在画面移动时，3D 人物眼球与头部产生细腻跟随微动。
- 底部居中无卡片边框，排布艺术标题（`About Eneisyou`）+ 两行个人简介（`sp_svc_resume`）；向下滚轮启动后标题平滑淡出。

### Stage 2：多关键帧 3D 环绕特写 + 右侧无卡片 `Résumé` 时间线（`0.25 → 1.50`，视频 `00:04–00:10`）
- **多关键帧环绕运镜**：每段个人经历对应 3D 相机轨道上的一个特写关键机位（正面推近左颊 → 微降视角 → 扫过鼻梁转到右颊特写 → 微仰视角），随滚轮进度在关键帧间丝滑插值（可随时停在任意一帧或向上倒放）。
- **右侧悬浮时间线**：**零卡片底框**，直接叠加在右侧柔和黑青暗角之上；顶部斜体衬线标题 `Résumé`，贯通上下的 `1px` 青白细竖线 + 暖橙发光圆点，纵向依次滑过教育与工作经历（等宽年份、小图标、粗体机构名、职位与 2–3 条核心成果）。

### Stage 3：镜头拉远回中景并向左侧偏置（`1.50 → 1.85`，视频 `00:11` 关键过渡）
- 环绕与时间线播放完毕后继续向下滚轮：3D 镜头先平滑拉远恢复半身中景，人物顺势优雅偏置到**画面左侧约 28%**，面朝右侧，留出右侧 72% 空间。

### Stage 4：左 28% 常驻 3D 视窗 + 右 72% 黑·青·橙渐变面板横向滑动（`1.85 → 3.20`，视频 `00:12`）
- 右侧 72% 从右缘滑入**黑 → 青 → 橙多段渐变面板**（顶部为悬浮胶囊横 Bar 预留 `84px` 安全呼吸区）。
- 继续向下滚轮 → 右侧面板内部**依次向左横向滑动**，以极细 `1px` 青橙微光竖线分隔 4 个编号栏位（最右侧边缘始终微露下一栏标题提示可继续滑动）：

| 编号栏位 | 对应后端服务 | 栏内视觉与交互（还原视频 `00:12` 极简骨架 + 黑青橙流光调色） |
| :--- | :--- | :--- |
| **`01` 精选项目** | `sp_svc_resume` + `sp_svc_visitor` | 左上等宽编号 `01` + 大标题 + 副标题；中右偏上圆角项目封面预览图（Hover 列表行时平滑 Cross-fade 切换）；下方 `1px` 细横线可点击列表（左暖白项目名 + 右暖橙分类标签与点赞数）。**点击后在右侧 72% 面板原地切入项目深度详情页**！ |
| **`02` 技术栈与架构** | `sp_svc_resume` | Java 25 / Spring Boot 4 / Flutter / 云原生技能矩阵（带青→橙渐变细进度条）与 `flsp` 多微服务交互架构卡片。 |
| **`03` 访客留言与邀约** | `sp_svc_visitor` | 半透明深青玻璃质感表单（称呼、公司、岗位/留言、联系方式，青橙边框聚焦态）+ 精选访客公开留言墙。 |
| **`04` AI 数字分身** | `sp_svc_twin` | 左侧 28% 鲜活 3D 人物 + 右侧 72% Spring AI 2.0 数字分身对话区（3 个一键提问胶囊、青色 `@Tool` 实时查库微标、青→橙气泡对话；AI 回答时可联动左侧 3D 人物微动）。 |

---

## 四、局域跳转、滚轮防冲突与多端适配铁律

1. **右侧面板内局域路由（Scoped Navigation）**：点击面板内任意可交互条目（如项目列表项），跳转后的详情页**始终限定在右侧 72% 个人介绍面板区域内**（顶部提供「← 返回 `01 精选项目`」），同步 `go_router` 地址栏为 `/projects/:slug`；**左侧 28% 3D 视窗与顶部悬浮胶囊横 Bar 全程保持挂载、零闪屏**。
2. **局部纵向滚动锁定（Scroll Lock）**：进入面板内详情页，或鼠标悬停于 `04` 聊天记录 / `03` 留言列表内部滚动区时，自动锁定外层 `masterProgress` 主轴，优先消费内部纵向滚动；退出详情页或移出容器后即恢复外层正放/倒放。
3. **移动端竖屏降级（`< 768px`）**：保留顶部精简悬浮胶囊 Bar；Stage 4 自动切为**上方 30% 保留 3D 视窗 + 下方 70% 滑出黑·青·橙渐变面板**，支持手指左右滑动或顶部小标签切换 `01–04`，详情页同样限定在下方 70% 区域。

---

## 五、双引擎解耦 `AvatarStage`（`flutter_scene` 优先 + `.webp` 序列帧无缝切换）

在 `fl_pkg_widget` 中定义统一渲染抽象层 **`AvatarStageRenderer(AvatarStageState)`**：
- **一期首选：`FlutterSceneAvatarStage`**（官方 `flutter_scene` 加载 `.glb` 模型，Web 内置 WebGL2、原生走 Impeller/Flutter GPU；天然支持 Stage 1 鼠标眼球微跟随 + Stage 2 多关键帧相机环绕 + Stage 3 拉远左移）。
- **电影质感备选：`FrameSequenceAvatarStage`**（Blender 导出 90–120 张 `.webp` 序列帧，纯 Flutter `Canvas` 0 延迟正倒放，随时一行配置无缝切换）。

---

## 六、Google Stitch 专属 4 画板 Prompt（黑·青·橙三色电影渐变 + 视频 1:1 构图 + 悬浮胶囊顶栏）

> **色板提示**：明确要求 **Obsidian Black ↔ Teal/Cyan ↔ Warm Sunset Orange 三色无缝融合渐变**，禁止大面积单调死黑块，也禁止纯白 SaaS 网页风。

### 画板 1：Stage 1 全屏黑·青·橙渐变 3D 肖像开场 + 顶部悬浮胶囊横 Bar（Desktop 1440×900）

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

### 画板 2：Stage 2 3D 侧颜特写环绕 + 右侧无卡片 `Résumé` 纵滑时间线（Desktop 1440×900）

```text
Design the second scroll keyframe (Desktop 1440x900) of the exact same black-to-cyan-to-orange cinematic 3D scrollytelling portfolio. Keep the EXACT SAME floating frosted capsule navbar fixed at the top center.

Composition (strictly matching a cinematic close-up scrollytelling video frame):
- Background & Left 60%: extreme close-up side-profile shot of the stylized 3D character portrait bathed in rich teal-and-orange cinema rim lighting with shallow depth-of-field bokeh against the dark-obsidian-to-teal-to-orange film-grain backdrop.
- Right 40% overlay (ZERO card boxes, floating directly over a gentle dark-teal radial vignette):
  - Top elegant italic serif heading in warm white (#F6F4EF): "Résumé".
  - A full-height ultra-thin 1px vertical timeline hairline with a glowing warm sunset-orange dot (#FB923C) on the active milestone.
  - Clean vertical milestones stacked along the line: monospace year range ("2021 - 2025") in soft cyan-gray (#9BB5BC), small monochrome badge icon, bold warm-white company/university title, role subtitle, and 2–3 concise bullet lines.
```

### 画板 3：Stage 4 左 28% 3D 视窗 + 右 72% 黑·青·橙流光渐变横向杂志面板（Desktop 1440×900）

```text
Design the split-screen interactive portfolio view (Desktop 1440x900) of the same website. Keep the EXACT SAME floating frosted pill navbar fixed at the top center across the viewport.

Layout & Color Flow (NO flat dull black box — rich flowing Black -> Teal/Cyan -> Warm Orange gradient):
- Left 28% viewport column: cropped vertical slice of the stylized 3D character bust portrait against the obsidian-teal-orange film-grain backdrop, facing toward the right panel.
- Right 72% viewport panel: sleek editorial surface featuring a deep, atmospheric multi-stop gradient flowing smoothly from deep obsidian (#0C1317) through rich midnight ocean teal (#102B34 -> #17464F) into a subtle warm sunset-orange ambient glow (#3D2418 / soft orange rim wash) in the lower-right corner; generous top padding (88px) below the floating top navbar.
- Inside the right panel, horizontally arranged magazine columns separated by ultra-thin 1px subtle cyan-orange hairlines:
  - Main visible column ("01"):
    - Top-left tiny monospace number "01" in cyan-gray (#9BB5BC), bold warm-white heading (#F6F4EF) "Featured Projects", and concise subtitle.
    - Mid-right floating rounded-rectangle project preview thumbnail (14px radius, subtle cyan-orange edge glow).
    - Bottom ultra-clean interactive list separated by 1px horizontal hairlines: each row shows project title on the left in warm white (#F6F4EF) and a vibrant warm-orange category tag (#FB923C) with subtle cyan like count on the right.
  - Next column peeking on the far right edge ("02"):
    - Tiny monospace "02", bold heading "Tech Stack & Architecture" with clean horizontal rows peeking in to invite continued horizontal scrolling.
```

### 画板 4：右侧面板内「项目详情页」与「`04` AI 数字分身」（保持左侧 28% 3D 视窗与悬浮顶栏不变）

```text
Design two alternate interactive views strictly contained inside the same right 72% flowing Black -> Cyan/Teal -> Warm Orange gradient editorial panel, while keeping the left 28% 3D character portrait column and the top floating pill navbar completely intact:
1. Scoped Project Detail View: top minimal back link "<- Back to 01 Projects" in glowing cyan (#2DD4BF), bold warm-white project title, crisp monospace tech tags with subtle cyan and warm-orange tinted borders (Java 25, Spring Boot 4, Flutter, Liquibase, RabbitMQ), wide rounded architecture showcase image, clean readable warm-white editorial body text, and cyan-to-orange gradient outline CTA buttons ("Live Demo", "GitHub").
2. Column "04 AI Digital Twin" View: top monospace "04" + bold warm-white heading "Ask My Digital Twin", 3 translucent dark-teal suggested interviewer question chips with subtle cyan/orange glowing borders, conversational chat bubbles (user messages in rich cyan-to-orange gradient pills, AI twin replies in translucent dark-teal glass cards with a tiny cyan tool-call badge "Queried live resume service"), and a sleek rounded glass input bar at the bottom.
```
