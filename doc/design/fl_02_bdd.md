# 前端（Flutter Web）02 基本设计文档（基本設計書 / BDD / 外部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Flutter Web 前端 5 包 → 日本 IT 瀑布开发第 2 阶段：**基本设计文档（基本設計書 / BD / BDD / 外部設計）**。
> - **上游输入（インプット）**：已冻结的 [Flutter Web 需求定义文档（fl_01_rdd.md）](./fl_01_rdd.md)、视觉设计蓝图 [doc/vision.md](../vision.md) 以及后端接口契约 [后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md)。
> - **下游输出（アウトプット）**：前端 5 包架构与三套状态管理方式比较、**画面一覧**、**画面遷移図**、**ワイヤーフレーム（线框图）**、**画面項目定義書**、**イベント・アクション定義書**、**API 項目マッピング表**与**メッセージ一覧**，直接输入给 [Flutter Web 详细设计文档（fl_03_ddd.md）](./fl_03_ddd.md)，并在右侧由 [Flutter Web 系统集成测试（fl_05_sit.md）](./fl_05_sit.md) 核验。
> - **全仓共享全景大图出口**：[15 模块双云架构全景（flsp_system_architecture.puml）](./uml/flsp_system_architecture.puml)。

---

## 一、阶段定位与大白话理解：日本前端基本设计的核心“老四样”是什么？

**【作用与原理】**
在日本 IT 现场，前端/画面系基本设计书有四张最经典的“灵魂表格和图”，几乎 99% 的项目都会要求交付：
1. **画面一覧（Screen List）**：把全站所有页面、弹窗、局部视图编上固定 ID（`SCR-FL-001`~`007`）和 URL 路径；
2. **画面遷移図（Screen Transition Diagram）**：画清楚从哪个页面点什么按钮/怎么滚轮会跳到哪个页面、怎么返回；
3. **画面レイアウト / ワイヤーフレーム（Wireframe 线框图） + 画面項目定義書**：把页面上的**每一个输入框、按钮、标签、列表字段**编上号，写清楚它是输入还是输出、什么类型、最大几个字、是不是必填、初始值是什么、什么状态下变灰禁用；
4. **イベント・アクション定義書 + メッセージ一覧**：写清楚点下每个按钮后调哪个后端 API、成功弹什么提示、失败弹什么提示、断网怎么降级！

只要把这“老四样”写实了，前端开发、后端联调、UI 设计、测试人员看同一份文档绝对不会各说各话！

---

## 二、【現場用語】前端基本设计阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **画面一覧（がめんいちらん）** | 画面清单 | 登记全站所有画面 ID、画面名、URL 路由和所属功能要件的目录总表。 |
| **画面遷移図（がめんせんいず）** | 画面迁移图 / 路由跳转图 | 用箭头表示页面间的跳转路径与触发条件（如点击项目行、点返回链接、点顶栏导航）。 |
| **ワイヤーフレーム（Wireframe）** | 低保真布局线框图 | 只画区块位置和控件排布、不纠结颜色渐变阴影的结构草图（PlantUML 可用 `@startsalt` 直接代码化维护！）。 |
| **画面項目定義書（がめんこうもくていぎしょ）** | 画面字段/控件定义书 | 日本前端基本设计最细致的表：逐项写清項目ID、項目名、種別（文本框/按钮/标签）、I/O（输入/输出）、型、桁数、必須、初期値、バリデーション与表示制御。 |
| **活性・非活性（かっせい / ひかっせい）** | 按钮可用 / 禁用置灰 | 日本现场超常用词！比如提交留言或 AI 思考期间，发送按钮要变成**非活性（disabled）**防止用户手抖连点提交两次！ |
| **イベント定義（Event 定義）** | 界面事件动作定义 | 描述“初期表示（页面刚打开）”“ボタン押下（点击按钮）”“スクロール（滚动）”“バリデーションエラー（校验失败）”时系统该做什么反应。 |
| **項目マッピング（API マッピング）** | 画面字段 ↔ API JSON 映射表 | 把界面上显示的每个字和后端 JSON 的蛇形键名逐个对上号，联调时再也不会问“后端这个字段到底对应页面哪一栏”。 |
| **メッセージ一覧** | 统一提示文案表 | 给全站所有成功提示、校验报错、断网降级提示编上 `MSG-FL-*` 编号集中管理，保证 Riverpod / Bloc / Cubit 三套客户端提示语一字不差！ |

---

## 三、【成果物范本】基于 `flsp` 项目的 Flutter Web 基本设计文档实战

### 3.1 前端 5 包架构与三套状态管理方式比較検討表

本项目前端采用 **Dart Pub Workspaces 5 包分层架构**（严格遵循 Flutter 官方 `UI → Domain → Data` 与 MVVM + 单向数据流 UDF）：
- **共享 Data 层**：`da_pkg_common`（纯 Dart，零 Flutter 依赖：Freezed DTO + Dio 客户端 + `DemoResumeData` 本地源 + 3 个 Repository）；
- **共享 View 层**：`fl_pkg_widget`（纯展示 UI，零状态管理库依赖：黑·青·橙主题 + 3D 舞台 + 6 个业务视图 + `FlspTestKeys`）；
- **三套平等控制变量应用**：`fl_app_client_riverpod` ∥ `fl_app_client_bloc` ∥ `fl_app_client_cubit`（各自内含完全对称的 5 个 Domain UseCase 与 `go_router` `ShellRoute`）。

**【对比学习】方式比較検討表：三种主流 Flutter 状态管理与 DI 路线平等对照**

| 比较维度 | 路线 A：`fl_app_client_riverpod` | 路线 B：`fl_app_client_bloc` | 路线 C：`fl_app_client_cubit` |
| :--- | :--- | :--- | :--- |
| **核心范式** | 声明式响应式图（`@Riverpod` + `AsyncNotifier` + `family`） | 严格事件驱动单向流（`add(Event)` → `mapEventToState` → `emit(State)`） | 轻量方法驱动单向流（直接调用 `cubit.load()` → `emit(State)`，零 Event 样板类） |
| **依赖注入（DI）方式** | **原生 `@Riverpod(keepAlive: true)`**（自带编译期依赖图，零外部 DI 库） | **`get_it` + `injectable`**（`@module` / `@lazySingleton` / `@injectable` + `@dev`/`@prod`） | **`get_it` + `injectable`**（与 Bloc 路线完全一致，精准控制变量） |
| **局部重绘粒度** | `ref.watch` / `ref.select` / `ref.listen`（副作用弹 `SnackBar`） | `BlocBuilder` / `BlocSelector` / `BlocConsumer` / `BlocListener` | 与 Bloc 共享同一套 `flutter_bloc` 订阅组件 |
| **单元测试风格** | 纯 Dart `ProviderContainer(overrides: [...])`，零全局状态污染 | `bloc_test`（`build` / `act` / `expect` 事件→状态序列断言） | `bloc_test`（直接调方法断言状态序列，代码最简） |
| **适用日本现场团队** | 追求现代高研发效率、全 Dart 编译安全与测试隔离的中大型 Flutter 团队 | 强审计、金融/大团队需要把每个用户动作都记录成严格可回放 Event 日志的场景 | 中小团队或从传统 MVVM 转来、希望保留 Bloc 生态但嫌 Event 样板太多的项目 |

---

### 3.2 画面一覧、画面遷移図与ワイヤーフレーム（`@startsalt` 线框图）

#### （1）画面一覧（`SCR-FL-*`）

| 画面 ID | 画面名 | URL 路由 / 进度区间 | 关联需求 | 职责概要 | 对应共享 View 源码 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `SCR-FL-000` | 常驻悬浮外壳与顶栏 | 全站常驻（`ShellRoute`） | `FR-FL-002`, `008` | 顶部磨砂胶囊导航栏 + 2px 异步细进度条 + 离线/反馈 `SnackBar` 宿主 | [portfolio_shell_view.dart](../../fl_pkg_widget/lib/src/views/portfolio_shell_view.dart) · [floating_capsule_navbar.dart](../../fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart) |
| `SCR-FL-001` | Stage 1 全屏 3D 首屏开场 | `/` (`0.00 ~ 0.25`) | `FR-FL-001` | 全屏居中 3D 肖像、鼠标实时视线追踪、底部斜体大标题与名片简介 | [avatar_stage.dart](../../fl_pkg_widget/lib/src/stage/avatar_stage.dart) |
| `SCR-FL-002` | Stage 2 环绕特写与履历时间线 | `/` (`0.25 ~ 1.50`) | `FR-FL-001` | 左侧 3D 侧颜特写随节点切换 `camera_preset`，右侧无卡片悬浮 `Résumé` 纵滑时间线 | [resume_timeline_overlay.dart](../../fl_pkg_widget/lib/src/components/resume_timeline_overlay.dart) |
| `SCR-FL-003` | Stage 4 [01] 精选项目目录 | `/` (`1.85 ~ 2.25`) | `FR-FL-003` | 左 28% 常驻 3D，右 72% 杂志专栏：悬停封面横幅 + 项目细线列表 + 实时点赞胶囊 | [projects_section_view.dart](../../fl_pkg_widget/lib/src/views/projects_section_view.dart) |
| `SCR-FL-004` | 右侧局域项目详情页 | `/projects/:slug`（锁定外轴） | `FR-FL-003` | 仅覆盖右侧 72% 面板（左侧 3D 原地保活）：返回链接、技术栈标签、架构正文、外链、点赞与「问问 AI」 | [scoped_project_detail_view.dart](../../fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart) |
| `SCR-FL-005` | Stage 4 [02] 技术栈与统计看板 | `/` (`2.25 ~ 2.65`) | `FR-FL-004` | 顶部统计汇总卡片 + 分类筛选胶囊（「全部」及各分类）+ 熟练度动态进度条列表 | [skills_section_view.dart](../../fl_pkg_widget/lib/src/views/skills_section_view.dart) |
| `SCR-FL-006` | Stage 4 [03] 访客留言与邀约 | `/` (`2.65 ~ 3.00`) | `FR-FL-005` | 类型切换胶囊 + 校验表单 + 提交按钮 + 下方公开已审核留言墙列表 | [visitor_section_view.dart](../../fl_pkg_widget/lib/src/views/visitor_section_view.dart) |
| `SCR-FL-007` | Stage 4 [04] AI 数字分身问答 | `/` (`3.00 ~ 3.20`) | `FR-FL-006` | 快捷提问胶囊 + 对话气泡流（含 `@Tool` 徽章与降级提示）+ 回车发送输入框 + 重置按钮 | [twin_chat_section_view.dart](../../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart) |

#### （2）画面遷移図（含 4 阶段单轴滚轮正倒放与 `ShellRoute` 局域路由）

```plantuml
@startuml
title フロントエンド（Flutter Web）画面遷移図（4段階スクロール ＆ ShellRoute 局域ルート）
skinparam shadowing false

[*] --> SCR_FL_001 : URL '/' 初期表示（并发拉取 /bundle & /analytics）

state "ShellRoute 常驻外壳（SCR-FL-000 顶部悬浮胶囊栏常驻）" {
  state "SCR-FL-001\nStage 1 首屏 3D 开场\n[0.00..0.25]" as SCR_FL_001
  state "SCR-FL-002\nStage 2 环绕 + Résumé\n[0.25..1.50]" as SCR_FL_002
  state "Stage 3 拉远停靠过渡\n[1.50..1.85]" as Stage3
  state "Stage 4 分屏布局（左 28% 3D + 右 72% 横向专栏）" as Stage4 {
    state "SCR-FL-003\n01 精选项目" as SCR_FL_003
    state "SCR-FL-005\n02 技术栈统计" as SCR_FL_005
    state "SCR-FL-006\n03 访客留言" as SCR_FL_006
    state "SCR-FL-007\n04 AI 数字分身" as SCR_FL_007
    SCR_FL_003 <--> SCR_FL_005 : 滚轮横滑 / 顶栏跳转
    SCR_FL_005 <--> SCR_FL_006 : 滚轮横滑 / 顶栏跳转
    SCR_FL_006 <--> SCR_FL_007 : 滚轮横滑 / 顶栏「AI 分身」
  }
  state "SCR-FL-004\n右侧局域项目详情\nURL '/projects/:slug'\n（左侧 3D 保活 + 锁外轴）" as SCR_FL_004

  SCR_FL_001 <--> SCR_FL_002 : 向下正放 / 向上倒放
  SCR_FL_002 <--> Stage3 : 向下正放 / 向上倒放
  Stage3 <--> Stage4 : 镜头停靠左 28%
  SCR_FL_003 --> SCR_FL_004 : 点击项目行 / 封面横幅\ncontext.go('/projects/:slug')
  SCR_FL_004 --> SCR_FL_003 : 点击「返回 01 项目」\ncontext.go('/')
  SCR_FL_004 --> SCR_FL_007 : 点击「问问 AI 分身」\n返回 '/' 并平滑飞跃至 04 + 预填问题
}

note right of SCR_FL_004
  浏览器直接输入或刷新 `/projects/:slug` 时，
  借助 CDN SPA 404 回退至 index.html，
  GoRouter 直接落地到 Stage 4 + 右侧详情层！
end note
@enduml
```

#### （3）画面レイアウト / ワイヤーフレーム（PlantUML `@startsalt` 低保真线框图）

```plantuml
@startsalt
title Stage 4 分屏桌面端（1440x900）线框结构示意（左 28% 3D 视窗 + 右 72% 专栏/详情）
{+
  { [eneisyou] | "Intro" | "Résumé" | "[01 Projects]" | "02 Skills" | "03 Contact" | [GitHub] | [AI Twin CTA] }
  ---
  {
    {+
      "  [ 左 28% 常驻 3D 舞台 ]  "
      "  AvatarStageRenderer   "
      "  (RepaintBoundary隔离)  "
      "  鼠标视线追踪 / 说话动效 "
      "  [离线演示徽章(条件显示)]"
    }
    |
    {+
      "01  Featured Projects（或 /projects/:slug 局域详情覆盖层）"
      ---
      { [ 顶部悬停项目架构预览横幅（点击进详情） ] }
      ---
      {#
        项目标题 / 分类标签 | 技术栈摘要 | 点赞胶囊
        flsp-monorepo [全栈架构] | Java 25 · Flutter | [♥ 42]
        spring-ai-twin [AI 工程] | Spring AI · Redis | [♥ 28]
      }
      ---
      "底部非阻塞 SnackBar 提示区（提交反馈 / 离线演示提示）"
    }
  }
}
@endsalt
```

> **窄屏响应式布局规则（`<768px`）**：外层 `LayoutBuilder` 监测到可用宽度 `< 768px` 时，自动把上述「左 28% / 右 72% 横向分屏」切换为「**上 30% 精简 3D 视窗 + 下 70% 可滚动标签专栏**」，同时悬浮顶栏外包 `SingleChildScrollView(scrollDirection: Axis.horizontal)` 防止窄屏文字折行溢出。

---

### 3.3 画面項目定義書（代表性核心交互画面：`SCR-FL-006` 访客留言表单 & `SCR-FL-007` AI 对话专栏）

#### 表 A：`SCR-FL-006`（03 访客留言与面试邀约专栏 — 对应 [visitor_section_view.dart](../../fl_pkg_widget/lib/src/views/visitor_section_view.dart)）

| 項目 ID | 項目名 | 種別 | I/O | 型 / 桁数 | 必須 | 初期値 | バリデーション・表示制御（活性/非活性） | 测试锚点 Key (`FlspTestKeys`) |
| :--- | :--- | :--- | :---: | :--- | :---: | :--- | :--- | :--- |
| `IT-FL-601` | 留言类型切换 | 单选胶囊组 | I/O | Enum (`INTERVIEW_INVITE` / `GUESTBOOK`) | 必須 | `INTERVIEW_INVITE` | 点击切换；用例层兜底非 `INTERVIEW_INVITE` 一律归为 `GUESTBOOK` | `visitorTypeInterview` / `visitorTypeGuestbook` |
| `IT-FL-602` | 访客称呼 | `TextFormField` | I | String (max 64) | **必須** | 空 | 去首尾空格后非空；空时本地拦下，不发网络请求并提示 `MSG-FL-002` | `visitorNameField` |
| `IT-FL-603` | 公司 / 团队 | `TextFormField` | I | String (max 120) | 任意 | 空 | 选填；全空白时自动规范为 `null` | `visitorCompanyField` |
| `IT-FL-604` | 联系方式 | `TextFormField` | I | String (max 120) | 任意 | 空 | 选填（邮箱/微信）；后端脱敏不打印日志 | `visitorContactField` |
| `IT-FL-605` | 留言/邀约正文 | 多行 `TextFormField` | I | String (max 2000) | **必須** | 空 | 去首尾空格后非空；空时本地拦下并提示 `MSG-FL-003` | `visitorContentField` |
| `IT-FL-606` | 提交按钮 | 主渐变按钮 | Event | - | - | 活性 | `isSubmitting == true` 时切换为**非活性**并显示 `CircularProgressIndicator` 防重复提交 | `visitorSubmitButton` |
| `IT-FL-607` | 公开留言墙列表 | 滚动列表 | O | `List<VisitorMessageDto>` | - | 初始拉取 | 仅展示后端已审核通过留言（或离线演示留言） | `visitorMessageList` |

#### 表 B：`SCR-FL-007`（04 AI 数字分身专栏 — 对应 [twin_chat_section_view.dart](../../fl_pkg_widget/lib/src/views/twin_chat_section_view.dart)）

| 項目 ID | 項目名 | 種別 | I/O | 型 / 桁数 | 必須 | 初期値 | バリデーション・表示制御 | 测试锚点 Key (`FlspTestKeys`) |
| :--- | :--- | :--- | :---: | :--- | :---: | :--- | :--- | :--- |
| `IT-FL-701` | 快捷提问胶囊 | `Wrap` 胶囊组 | Event | `List<String>` | - | 接口/默认 3 条 | 点击直接将问题文本填入并触发发送；`isThinking` 时非活性 | `twinSuggestionChip(i)` |
| `IT-FL-702` | 重置对话按钮 | 幽灵按钮 | Event | - | - | 活性 | 清空当前聊天记录并重新生成新 `sessionId` | `twinResetButton` |
| `IT-FL-703` | 消息气泡流 | `ListView.separated` | O | `List<TwinChatTurn>` | - | 欢迎开场白 | 用户气泡靠右（青橙渐变），AI 气泡靠左（暗青玻璃 + `@Tool xxx` 徽章 + 降级提示） | `twinMessageList` |
| `IT-FL-704` | 提问输入框 | `TextField` | I | String (max 500) | **必須** | 空 | 支持回车（`onSubmitted`）直发；纯空白拦截不发请求 | `twinInputField` |
| `IT-FL-705` | 发送按钮 | 图标按钮 | Event | - | - | 活性 | `isThinking == true` 时变**非活性**并展示旋转加载指示器 | `twinSendButton` |

---

### 3.4 API 項目マッピング表 & メッセージ一覧

#### （1）前后端接口与模型映射摘要（对齐 [sp_02_bdd.md](./sp_02_bdd.md)）

| 前端仓储方法 (`da_pkg_common`) | 调用后端 API ID | 后端 JSON 蛇形键示例 | 前端 Freezed 驼峰字段 (`resume_models.dart`) | 离线降级行为 |
| :--- | :--- | :--- | :--- | :--- |
| `ResumeRepository.loadResumeSnapshot()` | `API-RS-001` ∥ `API-RS-011`（并发） | `full_name`, `camera_preset`, `tech_stack`, `avg_proficiency` | `fullName`, `cameraPreset`, `techStack`, `avgProficiency` | 任意失败切 `DemoResumeData.bundle` & `analytics` |
| `VisitorRepository.loadVisitorSnapshot()` | `API-VS-001` ∥ `API-VS-006`（并发） | `visitor_name`, `message_type`, `project_slug`, `like_count` | `visitorName`, `messageType`, `projectSlug`, `likeCount` | 失败切本地演示留言与默认点赞数 |
| `VisitorRepository.submitMessageDetailed()` | `API-VS-002` (`POST`) | `visitor_name`, `message_type`, `content` | `SubmitVisitorMessageRequest` | 失败生成本地演示记录并返 `demoSubmitFeedback` |
| `VisitorRepository.likeProject()` | `API-VS-007` (`POST`) | `project_slug`, `like_count`, `view_count` | `ProjectLikeStatsDto` | 失败保留本地乐观 +1 快照不回退 |
| `TwinRepository.askQuestion()` | `API-TW-001` (`POST`) | `answer`, `tools_used`, `degraded` | `TwinChatResponseDto` | 失败切本地规则兜底回复并标 `degraded: true` |

#### （2）メッセージ一覧（全站统一中文反馈文案）

| メッセージ ID | 種別 | 文案内容（源码核对） | 触发时机 |
| :--- | :---: | :--- | :--- |
| `MSG-FL-001` | 警告/提示 | `后端微服务未连接，已自动切换至本地离线演示数据集` | `ResumeRepository.demoFallbackNotice`：首屏并发拉取失败切离线模式 |
| `MSG-FL-002` | 入力エラー | `请填写您的称呼后再提交留言。` | `SubmitVisitorInquiryUseCase.missingNameFeedback`：称呼为空 |
| `MSG-FL-003` | 入力エラー | `请填写留言或面试邀约内容后再提交。` | `SubmitVisitorInquiryUseCase.missingContentFeedback`：正文为空 |
| `MSG-FL-004` | 正常反馈 | `VisitorRepository.remoteSubmitFeedback`（真实后端提交成功提示） | 访客留言成功落库后端（`app_e2e_test.dart` 严格断言此文案出现！） |
| `MSG-FL-005` | 离线反馈 | `VisitorRepository.demoSubmitFeedback`（本地演示记录反馈） | 后端未连上时本地模拟提交成功（E2E 测试严格断言此文案**不得**出现！） |

---

## 四、日本 SIer 前端基本设计阶段常见但「本项目未用到」的交付物大白话科普

1. **画面帳票連携設計（画面上的 PDF 预览与 CSV 导入/导出设计）**
   - **大白话**：企业前端页面上经常有「CSV 一括取込（批量上传 CSV）」和「CSV ダウンロード（导出当前检索结果）」按钮。基本设计必须写清：前端能不能先校验文件大小（如限 5MB）、上传进度条怎么显、后台校验出第 38 行出错怎么在页面高亮行号、导出 CSV 用 UTF-8 with BOM（防止日本员工双击用 Excel 打开中文/日文全乱码！）。
2. **モーダル・サブ画面・共通ダイアログ一覧（通用弹窗与子窗口规范）**
   - **大白话**：大型 ERP 前端有几十种“查客户编号子弹窗”“查商品代码子弹窗”“确认删除弹窗”“离开未保存表单提醒（ブラウザバック警告 / 離脱確認）”，会在基本设计里单列一份共通弹窗规格表。
3. **SSO / OIDC ログイン・セッションタイムアウト画面設計（单点登录与超时踢出）**
   - **大白话**：企业 SPA 接入 Azure AD / Auth0 / Keycloak 时，基本设计要画清“Token 过期自动静默 Refresh 失败后怎么保存当前 URL、跳回登录页、登完再原路跳回刚刚在填的页面”。

---

## 五、【レビュー観点】前端《基本設計書》评审要点与准出门禁

1. **画面項目定義无遗漏**：表单每一个必填框是否都写清了前端校验文案、最大长度与提交中禁用（非活性）规则？
2. **前后端字段零拼写漂移**：`API 項目マッピング表` 里的每一个蛇形键名是否逐字核对过 [sp_02_bdd.md](./sp_02_bdd.md)？
3. **离线与加载态闭环**：首屏加载中、离线演示、按钮防连点、空列表这 4 种边缘画面状态是否都有设计？
4. **测试锚点前置规范**：所有交互控件是否都已在设计期约定统一的 `FlspTestKeys` 命名规范（`flsp.<域>.<动作>`）？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 5 包分层与 3 套状态管理选型表、全部 8 个画面定义、画面迁移图、线框图、画面项目定义、API 映射与文案表全部定稿；
- [x] 与 [sp_02_bdd.md](./sp_02_bdd.md) 完成跨端 JSON 契约核对；
- [x] 正式放行进入下一阶段：[Flutter Web 详细设计文档（fl_03_ddd.md）](./fl_03_ddd.md)。
