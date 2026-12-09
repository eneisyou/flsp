# 前端（Flutter Web）03 详细设计文档（詳細設計書 / DDD / 内部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Flutter Web 前端 5 包（`da_pkg_common`、`fl_pkg_widget`、`fl_app_client_riverpod`、`fl_app_client_bloc`、`fl_app_client_cubit`）→ 日本 IT 瀑布开发第 3 阶段：**详细设计文档（詳細設計書 / DD / DDD / 内部設計）**。
> - **上游输入（インプット）**：已冻结的 [Flutter Web 基本设计文档（fl_02_bdd.md）](./fl_02_bdd.md)（画面迁移、画面项目定义、API 映射与 3 套状态管理架构）。
> - **下游输出（アウトプット）**：直接指导 Dart/Flutter 编码与单元测试的内部设计蓝图，输入给 [Flutter Web 实装单体测试（fl_04_put.md）](./fl_04_put.md)。

---

## 一、阶段定位与大白话理解：前端详细设计要画透哪 5 件核心大事？

**【作用与原理】**
如果说前端基本设计是“把页面长什么样、点什么跳去哪”画给产品和后端看，那么**前端详细设计就是把“代码怎么分层、数据怎么流、状态怎么变、动画数学怎么算、三套状态管理各自怎么装配”画给程序员看**：
1. **三套状态管理（Riverpod ∥ Bloc ∥ Cubit）的平等内部类结构与 DI 装配**；
2. **5 个纯 Dart 业务用例（Domain UseCase）的内部算法与处理流程**；
3. **3D 滚轮叙事控制器（`NarrativeScrollController`）的数学分段公式与状态机**；
4. **`PortfolioShellView` 5 层 `Stack` 渲染树与性能优化（`RepaintBoundary`、`OverflowBox`、滚轮锁）**；
5. **Data 层并发拉取、断网降级与两阶段乐观点赞的时序与决定表**。

---

## 二、【現場用語】前端详细设计阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **単方向データフロー（UDF）** | 单向数据流 | 用户操作只能“向上”发意图（调方法 / `add(Event)`），新状态只能“向下”推给纯展示视图重绘，严禁子组件偷偷修改父级数据！ |
| **イミュータブル（Immutable / 不変オブジェクト）** | 不可变数据对象 | 用 `@freezed` 或 `@immutable` 锁死所有字段为 `final`，每次更新状态都用 `copyWith(...)` 产出全新对象，彻底消灭“改了字段但界面没刷新”的灵异 Bug。 |
| **ステートマシン（状態遷移設計）** | 状态机设计 | 把复杂的异步过程（加载中/在线就绪/离线演示/提交中）或 3D 动效（Stage 1~4 / 飞行跳转 / 滚轮锁定）画成严格受控的状态转移图。 |
| **楽観的 UI 更新（Optimistic UI）** | 乐观界面更新 | 点赞时不等后端 200ms 返回，先把界面爱心数字立刻 +1 让用户感觉“零延迟”，后台再异步发请求对齐真实数字。 |
| **コンポーネント分割 / 責務分離** | 组件拆分与职责分离 | 把“画界面（`fl_pkg_widget`）”“算业务规则（`domain/usecases/`）”“管状态（`features/`）”“取数据（`da_pkg_common`）”彻底解耦，换状态库不用改一行 UI！ |
| **再描画最適化（リビルド制御）** | 重绘范围收敛优化 | 用 `RepaintBoundary`、`BlocSelector`、`ref.select`、`ListenableBuilder` 和 `MediaQuery.sizeOf` 把每帧重绘控制在最小子树，保住 60fps。 |

---

## 三、【成果物范本】基于 `flsp` 项目的 Flutter Web 详细设计文档实战

### 3.1 总体分层与三套控制变量状态管理平等クラス図（Riverpod ∥ Bloc ∥ Cubit）

```plantuml
@startuml
title Flutter 5 包 MVVM + UDF 架构与 3 套状态管理平等对照类图
skinparam shadowing false
skinparam classAttributeIconSize 0

package "Data 层共享包：da_pkg_common（纯 Dart · 零 Flutter）" #EBF5FB {
  class FlspApiClient {
    +fetchResumeBundle(): Future<ResumeBundleDto>
    +fetchResumeAnalytics(): Future<ResumeAnalyticsDto>
    +submitVisitorMessage(req): Future<VisitorMessageDto>
    +likeProject(slug): Future<ProjectLikeStatsDto>
    +askTwin(req): Future<TwinChatResponseDto>
  }
  class DemoResumeData <<local const>>
  class ResumeRepository
  class VisitorRepository
  class TwinRepository
  ResumeRepository --> FlspApiClient
  ResumeRepository --> DemoResumeData
  VisitorRepository --> FlspApiClient
  TwinRepository --> FlspApiClient
}

package "Domain 层：5 个对称纯 Dart 业务用例（3 套 App 各自持有）" #FEF9E7 {
  class LoadResumeOverviewUseCase
  class FilterSkillsByCategoryUseCase
  class SubmitVisitorInquiryUseCase
  class ToggleProjectLikeUseCase
  class AskDigitalTwinUseCase
}

package "Presentation · 状态管理 VM（三路线平等并列）" #E8F8F5 {
  package "区块 A：Riverpod 3\n(fl_app_client_riverpod)" {
    class "data_providers.dart\n(@Riverpod keepAlive 原生 DI)" as RpDI
    class "ResumeNotifier / projectBySlugProvider" as RpResume
    class "VisitorNotifier / TwinChatNotifier" as RpOther
    RpResume --> RpDI
    RpOther --> RpDI
  }
  package "区块 B：纯 Bloc 事件驱动\n(fl_app_client_bloc)" {
    class "injection.dart\n(get_it + @injectable DI)" as BlDI
    class "ResumeBloc (+ ResumeEvent)" as BlResume
    class "VisitorBloc / TwinChatBloc" as BlOther
    BlResume --> BlDI
    BlOther --> BlDI
  }
  package "区块 C：纯 Cubit 方法驱动\n(fl_app_client_cubit)" {
    class "injection.dart\n(get_it + @injectable DI)" as CuDI
    class "ResumeCubit (无 Event 类)" as CuResume
    class "VisitorCubit / TwinChatCubit" as CuOther
    CuResume --> CuDI
    CuOther --> CuDI
  }
}

package "Presentation · View 共享包：fl_pkg_widget（零状态管理依赖）" #F4ECF7 {
  class PortfolioShellView
  class NarrativeScrollController
  interface AvatarStageRenderer
  class "6 Pure Section Views\n(Projects / Detail / Skills / Visitor / Twin)" as Views
  PortfolioShellView --> NarrativeScrollController
  PortfolioShellView --> AvatarStageRenderer
  PortfolioShellView --> Views
}

RpResume --> LoadResumeOverviewUseCase
BlResume --> LoadResumeOverviewUseCase
CuResume --> LoadResumeOverviewUseCase
LoadResumeOverviewUseCase --> ResumeRepository
SubmitVisitorInquiryUseCase --> VisitorRepository
ToggleProjectLikeUseCase --> VisitorRepository
AskDigitalTwinUseCase --> TwinRepository

RpResume ..> PortfolioShellView : ref.watch / ref.select
BlResume ..> PortfolioShellView : BlocBuilder / BlocConsumer
CuResume ..> PortfolioShellView : BlocBuilder / BlocConsumer
@enduml
```

---

### 3.2 三套前端应用内部实现平等分块详细设计

#### 区块 A：`fl_app_client_riverpod`（纯 Riverpod 3 + `@Riverpod` 原生编译期 DI）
- **DI 装配**（[data_providers.dart](../../fl_app_client_riverpod/lib/providers/data_providers.dart)）：
  - `String.fromEnvironment('RESUME_API_BASE_URL')` 等 3 个编译期常量 → 3 个 `@Riverpod(keepAlive: true)` 地址 Provider → `flspApiClientProvider` → 3 个仓储 Provider → 5 个用例 Provider；全依赖图在编译期检查，零全局 `GetIt.instance`。
- **状态控制器与派生计算**（[resume_providers.dart](../../fl_app_client_riverpod/lib/features/resume/provider/resume_providers.dart)、[visitor_provider.dart](../../fl_app_client_riverpod/lib/features/visitor/provider/visitor_provider.dart)、[twin_chat_provider.dart](../../fl_app_client_riverpod/lib/features/twin/provider/twin_chat_provider.dart)）：
  - 核心域使用 `@Riverpod(keepAlive: true)` + `Notifier` / `AsyncNotifier` 维持跨路由状态；
  - 轻量派生查询使用自动销毁 `@riverpod`（如 `filteredSkills`、`projectBySlugProvider(slug)` 的 **Family Provider**），离开详情页自动释放无用缓存。
- **页面胶水连接**（[portfolio_shell_page.dart](../../fl_app_client_riverpod/lib/pages/portfolio_shell_page.dart)）：
  - 读状态用 `ref.watch(...)` 和精细化 `ref.select((s) => s.isThinking)`；弹 `SnackBar` 等一次性副作用用 `ref.listen(...)`，绝不把弹窗逻辑写进 `build()`！

#### 区块 B：`fl_app_client_bloc`（纯事件驱动 Bloc + `get_it` / `injectable`）
- **DI 装配**（[injection.dart](../../fl_app_client_bloc/lib/di/injection.dart)）：
  - `@InjectableInit` 扫描生成 `injection.config.dart`；通过 `@module abstract class NetworkModule` 把纯 Dart 包 `da_pkg_common` 里的 `FlspApiClient` 和 3 个仓储注册为 `@lazySingleton`；3 个 URL 通过 `@Named('resumeBaseUrl')` + `@dev` / `@prod` 环境注解精准区分，防同类型 `String` 注入串台；5 个用例与 3 个 Bloc 标注 `@injectable` 每次工厂创建。
- **严格事件流**（[resume_bloc.dart](../../fl_app_client_bloc/lib/features/resume/bloc/resume_bloc.dart)、[visitor_bloc.dart](../../fl_app_client_bloc/lib/features/visitor/bloc/visitor_bloc.dart)、[twin_chat_bloc.dart](../../fl_app_client_bloc/lib/features/twin/bloc/twin_chat_bloc.dart)）：
  - 每个用户动作封装为 `@freezed sealed class ...Event`（如 `ResumeEvent.started()`、`ResumeEvent.categorySelected(cat)`、`VisitorEvent.messageSubmitted(req)`），通过 `context.read<ResumeBloc>().add(...)` 派发，所有状态变迁集中审计可追踪。
- **页面胶水连接**（[portfolio_shell_page.dart](../../fl_app_client_bloc/lib/pages/portfolio_shell_page.dart)）：
  - 顶层 `MultiBlocProvider` 拍平注入；`BlocBuilder` 局部刷新、`BlocSelector` 仅盯单字段（如 `isThinking`）、`BlocListener` 处理副作用、`BlocConsumer` 合并刷新与弹提示条。

#### 区块 C：`fl_app_client_cubit`（纯方法驱动 Cubit + `get_it` / `injectable`）
- **DI 装配**（[injection.dart](../../fl_app_client_cubit/lib/di/injection.dart)）：与 Bloc 路线 100% 对称的 `get_it` + `injectable` 装配，实现“只换状态范式、不动 DI”的严格控制变量。
- **轻量化方法驱动**（[resume_cubit.dart](../../fl_app_client_cubit/lib/features/resume/cubit/resume_cubit.dart)、[visitor_cubit.dart](../../fl_app_client_cubit/lib/features/visitor/cubit/visitor_cubit.dart)、[twin_chat_cubit.dart](../../fl_app_client_cubit/lib/features/twin/cubit/twin_chat_cubit.dart)）：
  - 彻底省去 `Event` 联合类与 `on<Event>` 样板代码，直接暴露语义化方法（如 `loadOverview()`、`selectCategory(cat)`、`likeProject(slug)`、`askQuestion(text)`），内部顺序调用对应 Domain UseCase 后 `emit(state.copyWith(...))`。
- **页面胶水连接**（[portfolio_shell_page.dart](../../fl_app_client_cubit/lib/pages/portfolio_shell_page.dart)）：复用与 Bloc 完全相同的 `BlocBuilder` / `BlocSelector` / `BlocConsumer` / `BlocListener` 四件套。

---

### 3.3 5 个纯 Dart Domain UseCase 処理仕様（三套应用 100% 业务对称）

| 用例类名 | 输入参数 | 内部处理规则（精确步骤） | 返回不可变结果对象 |
| :--- | :--- | :--- | :--- |
| `LoadResumeOverviewUseCase` | 无 | 调用 `ResumeRepository.loadResumeSnapshot()` → 按 `displayOrder` 升序稳定排序履历、技能与项目 → 去重提取全部分类列表（首位固定 `'全部'`） | `ResumeOverviewData`（含 `isDemoMode` 与 `notice`） |
| `FilterSkillsByCategoryUseCase` | `skills`, `selectedCategory` | 若 `selectedCategory == '全部'` 返回完整有序拷贝；否则按分类精确匹配并按熟练度降序、`displayOrder` 升序稳定输出 | `List<SkillDto>` |
| `SubmitVisitorInquiryUseCase` | `SubmitVisitorMessageRequest` | ① 裁剪 `visitorName`/`content` 首尾空白；② 任一为空直接返 `invalid(...)` 不发请求；③ 可选字段全空白规整为 `null`；④ `messageType` 非 `'INTERVIEW_INVITE'` 统一归为 `'GUESTBOOK'`；⑤ 交 `VisitorRepository.submitMessageDetailed` 提交 | `SubmitVisitorInquiryOutcome`（`invalid` / `submitted`） |
| `ToggleProjectLikeUseCase` | `slug`, `currentStats` | **阶段 1 同步**：`buildOptimisticStats` 取当前计数（无则从 0 起）返回 `likeCount + 1`；**阶段 2 异步**：`syncWithServer` 调 `VisitorRepository.likeProject(slug, fallback: optimistic)`，断网时保留乐观计数不弹回 | `ProjectLikeStatsDto` |
| `AskDigitalTwinUseCase` | `sessionId`, `rawQuestion` | 裁剪问题空白，为空直接拦截；否则构造用户气泡并调 `TwinRepository.askQuestion`，组装 AI 回复气泡（含 `toolsUsed` 与 `degraded` 标志） | `TwinAnswerOutcome` |

---

### 3.4 3D 滚轮状态机详细算法 & 并发离线降级时序图

#### （1）`NarrativeScrollController` 进度数学映射表（源码：[narrative_scroll_controller.dart](../../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart)）
> 完整状态迁移图亦已以普通块注释（`/* @startuml ... @enduml */`）直接内嵌在该 Dart 文件中，可按 `Alt+D` / `Option+D` 实时预览。

| 主轴区间 (`masterProgress`) | 所属幕次枚举 | 子进度派生公式（全部钳位在 `0.0..1.0`） | 视觉与交互表现 |
| :--- | :--- | :--- | :--- |
| `[0.00, 0.25]` | `stage1Intro` | `introFadeProgress = (p - 0.00) / 0.25` | 居中 3D 肖像 + 鼠标视线追踪，滚动推进时淡出底部斜体大标题 |
| `(0.25, 1.50]` | `stage2Resume` | `orbitProgress = (p - 0.25) / 1.25` | 多关键帧 3D 侧颜环绕 + 右侧 `ResumeTimelineOverlay` 聚光灯高亮与机位切换 |
| `(1.50, 1.85]` | `stage3DockTransition` | `dockProgress = (p - 1.50) / 0.35` | 镜头平滑拉远回半身中景并顺势左移停靠至左侧 `28%` 区域 |
| `(1.85, 3.20]` | `stage4SplitPanel` | `panelProgress = (p - 1.85) / 1.35` | 左 28% 常驻 3D 视窗，右 72% 杂志面板按 `Transform.translate` 依次横滑 `01 → 02 → 03 → 04` |

- **阻尼与性能设计**：采用指数阻尼 `lerpSpeed = 8.5` 追随 `_targetProgress`，差值 `< 0.0005` 时主动调用 `_ticker.stop()` 休眠零 CPU 消耗；`PortfolioShellView` 内部 3D 画布由 `RepaintBoundary` 隔离，右侧横滑面板用 `ClipRect` + `OverflowBox` 消除滑入滑出瞬间的黄黑溢出警告条。

#### （2）时序图：两阶段乐观点赞 + 并发加载离线降级

```plantuml
@startuml
title シーケンス図：两阶段乐观点赞（ToggleProjectLikeUseCase）与断网兜底
skinparam shadowing false

actor "訪客" as User
participant "ProjectsSectionView\n(Pure View)" as View
participant "VisitorNotifier /\nBloc / Cubit" as VM
participant "ToggleProjectLikeUseCase" as UC
participant "VisitorRepository\n(da_pkg_common)" as Repo
participant "sp_svc_visitor\n(POST /stats/{slug}/like)" as API

User -> View : 点击项目点赞胶囊（FlspTestKeys.projectLikePill）
View -> VM : onLikeProject(slug)
VM -> UC : 阶段1：buildOptimisticStats(slug, currentStats)
UC --> VM : optimisticStats (likeCount = old + 1)
VM --> View : 立刻 emit 新状态 -> 界面零延迟显示 +1！

VM -> UC : 阶段2：syncWithServer(slug, optimisticStats)
UC -> Repo : likeProject(slug, fallback: optimisticStats)
Repo -> API : POST /api/v1/visitor/stats/{slug}/like
alt 后端在线且原子递增成功
  API --> Repo : 200 OK {like_count: 真实最新值}
  Repo --> VM : 返回真实后端统计
  VM --> View : 静默校准为后端真实最新数字
else 后端未启动或网络超时
  API --> Repo : DioException -> ApiException
  Repo --> VM : 原样返回 optimisticStats（绝不回退旧数字）
end
@enduml
```

---

### 3.5 ディシジョンテーブル（決定表：滚轮事件分流与右侧详情路由控制）

| 条件 / 动作 | 规则 1 | 规则 2 | 规则 3 | 规则 4 |
| :--- | :---: | :---: | :---: | :---: |
| **C1**: 当前处于右侧局域详情页 `/projects/:slug` 或鼠标停在内滚列表（`lockScroll=true`）？ | Y | N | N | N |
| **C2**: 正在执行顶栏点击的平滑飞行动画（`_isScrubJumping=true`）？ | - | Y | N | N |
| **C3**: 收到新的用户滚轮事件 `PointerScrollEvent`？ | Y | Y | Y | N |
| **A1**: 忽略外层主轴变化，将滚轮完全放行给内部列表/详情页滚动 | ○ | | | |
| **A2**: 立即终止平滑飞行动画，以当前帧为起点无缝交还滚轮控制权 | | ○ | | |
| **A3**: 按 `wheelSensitivity` 累加 `_targetProgress` 并唤醒休眠 `Ticker` | | ○ | ○ | |
| **A4**: 进度已追平目标值，停止 `Ticker` 休眠节能 | | | | ○ |

---

## 四、日本 SIer 前端详细设计阶段常见但「本项目未用到」的交付物大白话科普

1. **ローカルストレージ・キャッシュ揮発設計（本地持久化缓存设计）**：大型客户端（如离线巡检 App 或电商购物车）会详细设计 IndexedDB / SQLite / SharedPreferences 存什么键、版本号升级怎么迁移本地表、退出登录必须清掉哪些隐私缓存防下一位登录人看到。
2. **デザインシステム・トークン詳細仕様（跨平台 Design Token 联动）**：大厂前端会从 Figma Variables 自动导出 JSON Token 生成 Dart/CSS 常量表，详细规定动效时长曲线、圆角阶梯、间距栅格与暗黑对比度公式（本项目精简收口在 [flsp_theme.dart](../../fl_pkg_widget/lib/src/theme/flsp_theme.dart) 的 `FlspThemeTokens`）。
3. **WebSocket / SSE 再接続（リトライ）とバックオフ詳細設計**：需要实时行情或流式大模型打字机的前端，必须在详细设计里画出 WebSocket 断线指数退避重连、心跳包（Heartbeat）与消息去重队列状态机。

---

## 五、【レビュー観点】前端《詳細設計書》评审要点与准出门禁

1. **严格单向依赖检查**：`da_pkg_common` 是否 0 依赖 Flutter？`fl_pkg_widget` 是否 0 依赖 Riverpod / Bloc / `go_router` / Dio？
2. **内存泄漏防线**：`NarrativeScrollController`、`TextEditingController`、`AnimationController` 是否全部在 `State.dispose()` 中释放？
3. **重绘隔离检查**：60fps 3D 舞台是否放进 `RepaintBoundary`？`MediaQuery` 是否只用 `MediaQuery.sizeOf(context)` 而非全量订阅 `MediaQuery.of(context)`？
4. **三套控制变量业务等价性**：Riverpod / Bloc / Cubit 是否调用完全对称的 5 个 Domain UseCase 而不把业务规则散落到 Widget 里？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 5 包分层架构、三套状态管理与 DI 详细设计、5 个 UseCase 规格、3D 滚轮数学模型、决定表与离线时序均已定稿；
- [x] 正式放行进入下一阶段：[Flutter Web 实装单体测试（fl_04_put.md）](./fl_04_put.md)。
