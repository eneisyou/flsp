# 前端（Flutter Web）04 实装单体测试（実装・単体テスト / PUT / PG・UT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Flutter Web 前端 5 包 → 日本 IT 瀑布开发第 4 阶段：**实装单体测试（実装・単体テスト / PG・UT / PUT）**。
> - **上游输入（インプット）**：已冻结的 [Flutter Web 详细设计文档（fl_03_ddd.md）](./fl_03_ddd.md)（三套状态管理架构、5 个 UseCase 规格、3D 状态机算法与离线降级逻辑）。
> - **下游输出（アウトプット）**：符合 Dart 静态检查与 `build_runner` 零漂移约束的源码、5 包完整纯 Dart/状态机/Widget 自动化单测套件、覆盖率报告（`lcov.info`）与单测成绩书，交付给 [Flutter Web 系统集成测试（fl_05_sit.md）](./fl_05_sit.md)。
> - **跨端同阶段协同文档**：后端编码单测见 [sp_04_put.md](./sp_04_put.md)，管理台安全与模板单测见 [th_04_put.md](./th_04_put.md)。

---

## 一、阶段定位与大白话理解：Flutter 前端代码怎么做到“不用开浏览器就能秒测 90% 逻辑”？

**【作用与原理】**
很多做前端的同学误以为“前端测试就是打开 Chrome 点点按钮，没法写自动化单测”。其实，正是因为我们在 [fl_03_ddd.md](./fl_03_ddd.md) 把前端严密拆成了 **Data（纯 Dart）→ Domain（纯 Dart 5 个用例）→ VM（Riverpod / Bloc / Cubit）→ View（纯展示 Widget）** 四层，才能在**零浏览器、零后端、毫秒级耗时**下完成三层全覆盖单体测试：

```plantuml
@startuml
title Flutter 前端单体测试（UT）三层金字塔（全部零浏览器、零后端秒跑）
skinparam shadowing false

package "层 1：纯 Dart 极速单测（dart test · 几百毫秒）" #EBF5FB {
  [da_pkg_common_test.dart\nFreezed JSON 序列化 / Dio 异常翻译 / 仓储并发与离线降级]
  [usecases_test.dart（3 套应用各一份）\n5 个纯 Dart 业务用例（边界值 / 空提交 / 乐观点赞）]
}

package "层 2：三套状态管理 VM 逻辑单测（flutter test）" #FEF9E7 {
  [riverpod_suite_test.dart\nProviderContainer(overrides: [...])]
  [bloc_suite_test.dart\nbloc_test (Event -> State 序列断言)]
  [cubit_suite_test.dart\nbloc_test (Method -> State 序列断言)]
}

package "层 3：无头 Widget 强交互单测（flutter test · 内存渲染引擎）" #E8F8F5 {
  [fl_pkg_widget_test.dart\n3D 状态机 / 顶栏飞行打断 / 滚轮锁 / FlspTestKeys 交互]
  [fl_app_client_*/test/widget_test.dart\n全页面装配 + ShellRoute 详情路由跳转验证]
}
@enduml
```

---

## 二、【現場用語】前端 PUT 阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **静的解析（せいてきかいせき）** | 静态代码分析 | 不运行 App 直接扫描未用变量、缺少 `const`、类型不安全等隐患（本项目由 `dart format` + `dart analyze` + `flutter_lints` 强制卡控）。 |
| **コード生成ドリフト防止** | 防止生成代码漂移 | 改了 `@freezed` 或 `@Riverpod` 注解却忘了重跑 `dart run build_runner build`，导致提交进 Git 的 `.g.dart`/`.freezed.dart` 过期！本仓 CI 会重跑生成器并用 `git diff --exit-code` 强拦截！ |
| **ウィジェットテスト（Widget Test）** | 组件交互单体测试 | 在内存里挂载真实 Flutter Widget 树，模拟 `tap`、`enterText`、鼠标滚轮事件，验证界面重绘与回调是否正确。 |
| **モック注入（DI 差し替え）** | 依赖替身替换 | 测试时把真实网络仓储替换成 `mocktail` 模拟对象（Riverpod 用 `ProviderContainer(overrides: ...)`；Bloc/Cubit 用 `get_it` 注册或构造器直传）。 |
| **無限アニメーション罠（`pumpAndSettle` 禁止）** | 无限动画超时陷阱 | 界面里只要有循环呼吸动效（如本项目的 3D 舞台），调 `tester.pumpAndSettle()` 会永远等不到动画停下来直接超时报错！必须用固定步长 `tester.pump(Duration(...))` 推进帧！ |

---

## 三、【成果物范本】基于 `flsp` 项目的 Flutter Web 编码规约与单体测试实战

### 3.1 Dart 3.14 + Flutter コーディング規約（核心铁律）

| 规约编号 | 规约条款（大白话说明） | 【规则级别】 | 源码锚点 |
| :--- | :--- | :---: | :--- |
| `CODE-FL-01` | **全仓统一使用 `package:material_ui/material_ui.dart`**：紧跟 Flutter 3.27+ / Dart 3.14 解耦路线。 | `[框架强制]` | [pubspec.yaml](../../fl_pkg_widget/pubspec.yaml) |
| `CODE-FL-02` | **交互控件 100% 绑定 `FlspTestKeys`**：严禁在测试中用中文按钮文案定位，所有测试锚点统一声明于 [flsp_test_keys.dart](../../fl_pkg_widget/lib/src/testing/flsp_test_keys.dart)，禁止手写裸字符串 Key。 | `[工程規範]` | [flsp_test_keys.dart](../../fl_pkg_widget/lib/src/testing/flsp_test_keys.dart) |
| `CODE-FL-03` | **零生成代码手改与防漂移**：`*.freezed.dart`、`*.g.dart`、`*.config.dart` 严禁手工编辑，改完注解立即跑 `dart run build_runner build`。 | `[框架强制]` | [.github/workflows/ci.yaml](../../.github/workflows/ci.yaml) |
| `CODE-FL-04` | **只用 `MediaQuery.sizeOf(context)`**：禁止在高频页面里调用全量 `MediaQuery.of(context)` 导致键盘/字体变化引发整树无谓重绘。 | `[工程規範]` | [flsp_theme.dart](../../fl_pkg_widget/lib/src/theme/flsp_theme.dart) |
| `CODE-FL-05` | **测试无限动画页禁用 `pumpAndSettle()`**：统一使用有限步长 `pump(Duration)` 或 `_pumpUntilFound(...)` 循环等待控件出现。 | `[避坑铁律]` | [app_e2e_test.dart](../../fl_app_client_riverpod/integration_test/app_e2e_test.dart#L29-L45) |
| `CODE-FL-06` | **与后端对齐的 `///` Markdown 文档注释规范**：公开类/方法/字段文档注释统一用 `///`（善用 Markdown 代码块与反引号），普通解释用多行 `//`，内嵌 PlantUML 图用无行前缀普通块注释 `/* @startuml ... @enduml */`，全仓弃用 `/** ... */`。 | `[工程規範]` | [narrative_scroll_controller.dart](../../fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart) |

---

### 3.2 単体テスト仕様書兼成績書范本（全 5 包平等分块映射）

#### 块 A：共享数据层与共享 UI 层（`da_pkg_common` & `fl_pkg_widget`）

| テスト ID | 所属包 | 对应真实测试文件 | テスト観点（同値分割・境界値・異常系） | 期待結果（断言） | 判定 |
| :--- | :--- | :--- | :--- | :--- | :---: |
| `UT-FL-001` | `da_pkg_common` | [da_pkg_common_test.dart](../../da_pkg_common/test/da_pkg_common_test.dart) | Freezed 蛇形 JSON `fromJson`/`toJson` 往返转换；`ResumeRepository` 并发成功 vs 网络超时断网；`VisitorRepository` 提交与离线点赞保留 | 字段零丢失；断网自动返回 `isDemoMode: true` 与 `DemoResumeData` 且不抛未捕获异常 | OK |
| `UT-FL-002` | `fl_pkg_widget` | [fl_pkg_widget_test.dart](../../fl_pkg_widget/test/fl_pkg_widget_test.dart) | `NarrativeScrollController` 边界值 `0.00`/`0.25`/`1.50`/`1.85`/`3.20` 幕次判定、滚轮正倒放、顶栏飞行中途被滚轮打断、`lockScroll` 锁定；全部 6 个纯展示视图通过 `FlspTestKeys` 点击交互 | 幕次枚举精准；飞行可被滚轮瞬时打断；所有按钮点击准确触发回调；窄屏 `<768px` 无溢出错误 | OK |

#### 块 B：5 个对称 Domain UseCase 单测（三套应用均配备同名 `test/usecases_test.dart`）

| テスト ID | 对应真实测试文件（三套对称） | 覆盖用例与境界値/分岐 | 期待結果（断言） | 判定 |
| :--- | :--- | :--- | :--- | :---: |
| `UT-FL-003` | [riverpod/usecases_test.dart](../../fl_app_client_riverpod/test/usecases_test.dart)<br>[bloc/usecases_test.dart](../../fl_app_client_bloc/test/usecases_test.dart)<br>[cubit/usecases_test.dart](../../fl_app_client_cubit/test/usecases_test.dart) | ① `LoadResumeOverviewUseCase` 排序与分类提取；② `FilterSkillsByCategoryUseCase` 「全部」与具体分类筛选；③ `SubmitVisitorInquiryUseCase` 空称呼/纯空格正文/非法 `messageType` 规整；④ `ToggleProjectLikeUseCase` 新项目 0→1 乐观计算与离线保留；⑤ `AskDigitalTwinUseCase` 空提问拦截与正常拼接 | 纯空白输入被本地拦截返回 `isValid=false` 且 **0 次**调用仓储；合法请求清洗空白后正确送达；点赞两阶段精确对齐 | OK |

#### 块 C：三套控制变量状态管理 VM 与页面装配单测（Riverpod ∥ Bloc ∥ Cubit 平等展开）

| テスト ID | 路线 | 对应真实测试文件 | 专属测试写法与核心验证点 | 期待結果（断言） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :---: |
| `UT-FL-004` | **Riverpod** | [riverpod_suite_test.dart](../../fl_app_client_riverpod/test/riverpod_suite_test.dart) & [widget_test.dart](../../fl_app_client_riverpod/test/widget_test.dart) | 使用 `ProviderContainer(overrides: [resumeRepositoryProvider.overrideWithValue(mock)])` 纯内存测试 `ResumeNotifier`、派生 `filteredSkills`、`projectBySlugProvider(slug)` Family、访客提交流程与 AI 问答；`widget_test` 验证 `ProviderScope + GoRouter` 页面装配 | 零全局单例污染；状态流转与 `ShellRoute` 跳转 `/projects/:slug` 全部精确通过 | OK |
| `UT-FL-005` | **Bloc** | [bloc_suite_test.dart](../../fl_app_client_bloc/test/bloc_suite_test.dart) & [widget_test.dart](../../fl_app_client_bloc/test/widget_test.dart) | 使用官方 `blocTest<ResumeBloc, ResumeState>(build: ..., act: (b) => b.add(...), expect: () => [...])` 严格断言每一个 Event 触发的不可变 State 序列；验证 `get_it` 装配与 `MultiBlocProvider` 页面渲染 | 事件驱动状态序列 100% 匹配；副作用提示不触发多余重绘 | OK |
| `UT-FL-006` | **Cubit** | [cubit_suite_test.dart](../../fl_app_client_cubit/test/cubit_suite_test.dart) & [widget_test.dart](../../fl_app_client_cubit/test/widget_test.dart) | 使用 `blocTest<ResumeCubit, ResumeState>(act: (c) => c.loadOverview(), expect: () => [...])` 直接通过方法调用断言状态序列；对比验证与 Bloc 路线最终产出完全一致的界面行为 | 方法驱动代码更精简，所有业务状态变化与 Riverpod/Bloc 100% 等价 | OK |

### 3.3 本地一键质量门禁与覆盖率命令

```bash
flutter pub get
(cd da_pkg_common && dart run build_runner build && dart test --coverage=coverage)
(cd fl_pkg_widget && flutter test --coverage)
(cd fl_app_client_riverpod && dart run build_runner build && flutter test --coverage && flutter build web --release)
(cd fl_app_client_bloc && dart run build_runner build && flutter test --coverage && flutter build web --release)
(cd fl_app_client_cubit && dart run build_runner build && flutter test --coverage && flutter build web --release)
dart format --output=none --set-exit-if-changed da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod
dart analyze da_pkg_common fl_pkg_widget fl_app_client_bloc fl_app_client_cubit fl_app_client_riverpod
```

---

## 四、日本 SIer 前端 PUT 阶段常见但「本项目未用到」的交付物大白话科普

1. **ゴールデンテスト / ビジュアルリグレッションテスト（视觉像素回归测试）**
   - **大白话**：利用 Flutter 的 `matchesGoldenFile('goldens/home.png')` 或 Storybook + Chromatic，把每个组件的渲染截图存成“标准黄金图”；以后改了 CSS 或主题颜色，CI 自动像素级逐点比对新旧截图，只要按钮歪了 2 个像素立刻报警！适合设计极其严格的日本电商/品牌 App。
2. **デザインレビュー（UI 像素级走查）**：前端开发完后，设计师会拿 Figma 稿叠在真实网页上逐像素核对字号、行高、圆角和动画缓动曲线，并把偏差记成 UI 修正票。

---

## 五、【レビュー観点】前端 PUT 阶段评审要点与准出门禁

1. **Mock 过度防线**：Widget 测试里有没有把真实视图全替换成空占位，导致布局溢出和手势回调根本没测到？
2. **文案解耦检查**：新增测试是否 100% 使用 `FlspTestKeys` 而非脆弱的中文文本选择器？
3. **三套应用代码生成零漂移**：CI 里重跑 `build_runner` 后 `git status` 是否完全干净？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 5 包 `dart format`、`dart analyze`、代码生成防漂移、`dart test` / `flutter test --coverage` 与 3 套 `flutter build web --release` 100% 绿灯；
- [x] 正式放行进入下一阶段：[Flutter Web 系统集成测试（fl_05_sit.md）](./fl_05_sit.md)。
