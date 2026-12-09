# 前端（Flutter Web）05 系统集成测试（システム結合・総合テスト / SIT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Flutter Web 前端 5 包 → 日本 IT 瀑布开发第 5 阶段：**系统集成测试（システム結合・総合テスト / SIT）**，位于 V 字模型右侧中上层，验证 [Flutter Web 基本设计文档（fl_02_bdd.md）](./fl_02_bdd.md) 的画面流转、前后端联调与真实浏览器综合表现。
> - **上游输入（インプット）**：通过单测和 Release 构建验证的前端 5 包（[fl_04_put.md](./fl_04_put.md)）与已通过后端 ITa 的真实后端微服务容器（[sp_05_sit.md](./sp_05_sit.md)）。
> - **下游输出（アウトプット）**：真实 Chrome 全栈 E2E 集成测试记录（严禁离线降级假绿）、CORS 与断网切换实测证据、前端障害管理票，放行进入最终阶段 [Flutter Web 受入测试（fl_06_uat.md）](./fl_06_uat.md)。
> - **跨端同阶段协同文档**：后端真实容器测试见 [sp_05_sit.md](./sp_05_sit.md)，管理后台 Playwright 测试见 [th_05_sit.md](./th_05_sit.md)。

---

## 一、阶段定位与大白话理解：前端最可怕的“假绿陷阱”是什么？SIT 怎么根治？

**【作用与原理】**
因为本项目有个极其贴心的设计——**连不上后端时，`da_pkg_common` 会自动切到本地离线演示数据 `DemoResumeData`**。但这个好功能在系统集成测试（SIT）时反而可能变成一个致命陷阱：**如果后端接口地址配错了、或者 CORS 跨域拦住了请求、或者后端报 500 了，前端默默降级切成本地演示数据，页面居然照常显示、表单居然也能点提交成功！测试人员要是不仔细检查，就会以为前后端联调成功了（典型的“离线降级假绿”事故）！**

所以本项目前端 SIT 的核心灵魂就是：**把真实 Chrome 浏览器连上真实运行中的后端容器（8081/8082/8083），并在自动化 E2E 用例里用“双重硬断言”锁死——既断言必须出现真实后端确认文案 `VisitorRepository.remoteSubmitFeedback` 与真实 `@Tool resume_http_client.get_bundle`，又明确断言绝不允许出现离线演示文案 `VisitorRepository.demoSubmitFeedback`！**

```plantuml
@startuml
title 前端（Flutter Web）SIT 三层联调推进图（ITa → ITb → ST）
skinparam shadowing false

package "ITa：前端应用内部全装配结合" #EBF5FB {
  [Router ShellRoute + DI + State VM\n+ 共享 3D Widget 树完整联动] as ITa
}

package "ITb：真实 Chrome ↔ 真实后端容器全栈联调" #E8F8F5 {
  [Flutter 官方 integration_test\n(chromedriver --port=4444 + --dart-define 注入 8081/8082/8083)\n严禁离线假绿双重断言！] as ITb
}

package "ST：综合异常・跨端视口・性能・CORS 回归" #FEF9E7 {
  [故意停掉后端验证无白屏降级\n桌面 1440x900 ∥ 移动 <768px 响应式\nCDN 三档缓存头与 SPA 404 直链刷新验证] as ST
}

ITa -right-> ITb : 路由/状态/UI 内部闭环
ITb -right-> ST : 在线真实读写 100% 穿透真库
@enduml
```

---

## 二、【現場用語】前端 SIT 阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **フロント・バック結合テスト（疎通確認）** | 前后端连通联调 | 首先确认网络通、CORS 预检（`OPTIONS`）过得去、JSON 蛇形/驼峰反序列化不报错（日本现场开联调第一天必叫「疎通確認（そつうかくにん）」）。 |
| **E2E テスト（エンドツーエンド）** | 端到端真实浏览器测试 | 用真实 Chrome 模拟真人从打开网页、点击、填表、提交到后端落库再刷新验证的完整闭环。 |
| **クロスブラウザテスト** | 跨浏览器兼容测试 | 检查 Chrome / Safari / Edge / Firefox 在字体渲染、滚轮灵敏度、毛玻璃滤镜（`BackdropFilter`）和 Wasm 支持上有没有差异。 |
| **レスポンシブ・表示崩れ確認** | 响应式与防排版错乱检查 | 在不同分辨率窗口下拖拽缩放，检查有没有文字截断、按钮重叠、水平溢出。 |
| **キャッシュ不整合（古い資産の残留）** | 发版缓存不一致事故 | 经典前端线上血案：发了新版前端，但浏览器还死死缓存着老版本 `main.dart.js` 导致调用新接口报错或白屏！ |

---

## 三、【成果物范本】基于 `flsp` 项目的 Flutter Web 系统集成测试实战

### 3.1 結合テスト環境与执行命令（CD Stage 3 与本地完全一致）

```bash
# 1. 拉起真实后端基础与 3 大微服务（8081 / 8082 / 8083，可自由切换 JPA 或 MyBatis / R4j 或 VT 路线）
# 2. 启动本机 chromedriver（端口 4444）
chromedriver --port=4444

# 3. 运行官方跨端 integration_test（riverpod / bloc / cubit 三套均有同名测试文件！）
(cd fl_app_client_riverpod && flutter drive \
  --driver=test_driver/integration_test.dart \
  --target=integration_test/app_e2e_test.dart \
  -d web-server --browser-name=chrome --headless \
  --dart-define=RESUME_API_BASE_URL=http://localhost:8081 \
  --dart-define=VISITOR_API_BASE_URL=http://localhost:8082 \
  --dart-define=TWIN_API_BASE_URL=http://localhost:8083)
```

---

### 3.2 結合テスト仕様書兼成績書范本（三套应用平等覆盖）

| SIT ID | 层次 | 对应真实测试文件（三套对称） | テストシナリオ（操作步骤） | 期待結果（严格防假绿断言） | 判定 |
| :--- | :---: | :--- | :--- | :--- | :---: |
| **`SIT-FL-001`** | **ITb** | [riverpod/app_e2e_test.dart](../../fl_app_client_riverpod/integration_test/app_e2e_test.dart)<br>[bloc/app_e2e_test.dart](../../fl_app_client_bloc/integration_test/app_e2e_test.dart)<br>[cubit/app_e2e_test.dart](../../fl_app_client_cubit/integration_test/app_e2e_test.dart) | **作品详情与真实点赞闭环**：点击顶栏 `FlspTestKeys.navChapter('projects')` → 打开 `flsp-monorepo` 右侧局域详情 → 点击详情页点赞按钮 → 点击返回列表 | 左侧 3D 舞台未闪烁重建；URL 切至 `/projects/flsp-monorepo` 再回 `/`；后端 `POST /stats/flsp-monorepo/like` 真实递增落库 | OK |
| **`SIT-FL-002`** | **ITb** | 同上三套 `app_e2e_test.dart` | **真实访客留言穿透后端（防假绿核心！）**：点击顶栏 `contact` → 填写带时间戳唯一标记的称呼、公司、正文 → 点击提交 | 底部精确出现 `VisitorRepository.remoteSubmitFeedback`，且严格断言 `find.text(VisitorRepository.demoSubmitFeedback)` 为 **0**（证明 100% 穿透真实后端入库！） | OK |
| **`SIT-FL-003`** | **ITb** | 同上三套 `app_e2e_test.dart` | **AI 数字分身真实工具调用**：点击顶栏 `navTwinCta` → 输入“请介绍一下 flsp 的双云微服务架构”并发送 | 回复气泡中真实出现远端调用工具标识 `@Tool resume_http_client.get_bundle`，证明 `Flutter → Twin → Resume` 三跳链路贯通 | OK |
| **`SIT-FL-004`** | **ST** | 手动 / 故障注入验证 | **断网自动降级与恢复**：故意停止 8081/8082/8083 后硬刷新网页，浏览 3D 叙事、筛选技能、点一次赞并提问 AI | 页面零白屏、零红屏，自动切换 `DemoResumeData` 并弹出 `MSG-FL-001` 中文降级提示条，所有演示交互丝滑可用 | OK |
| **`SIT-FL-005`** | **ST** | 跨视口与直链刷新验证 | ① 浏览器直接输入并 `F5` 刷新 `/projects/flsp-monorepo`；② 将 Chrome 窗口宽度调窄至 `390×844`（手机尺寸）操作 4 个专栏与顶栏 | ① SPA 404 回退生效直接落地详情页；② 自动切换“上 30% + 下 70%”移动端布局，顶栏横向可滚无任何溢出报错 | OK |

---

### 3.3 前端障害管理票（バグ票）真实经典案例范本

| 項目 | 前端经典障害票 #1：`BUG-FL-001` | 前端经典障害票 #2：`BUG-FL-002` |
| :--- | :--- | :--- |
| **件名** | 在带无限呼吸动画的 3D 主画布上执行 E2E 时 `pumpAndSettle()` 永久挂死超时 | Flutter Web 发版后老用户打开页面偶发白屏或拉到旧版代码 |
| **重要度 / 発見工程** | **高（テスト不能）** / SIT（E2E 编写期） | **高（本番障害リスク）** / ST（CDN 发布预演） |
| **根本原因** | 3D 舞台背景带有持续循环呼吸动效，`pumpAndSettle()` 永远等不到下一帧静止。 | `main.dart.js` 与 `*.wasm` 不带文件哈希；若把整个存储桶统一配成 `Cache-Control: max-age=31536000, immutable`，老浏览器会 1 年不更新！ |
| **恒久対策** | 封装有限步长轮询助手 `_pumpUntilFound(tester, finder, timeout: 15s, step: 100ms)` 替代 `pumpAndSettle()`。 | 在 [.github/workflows/cd.yaml](../../.github/workflows/cd.yaml) Stage 5C/5D 严格落地 **三档精细 `Cache-Control` + `.wasm` MIME + 零中断三步上传 + CDN 全网失效**。 |
| **横展開チェック** | 同步核查 `fl_app_client_riverpod`、`fl_app_client_bloc`、`fl_app_client_cubit` 全部三套 `app_e2e_test.dart` 与 `widget_test.dart` 全部禁用 `pumpAndSettle()`。 | 同步核查谷歌云 GCS/Cloud CDN 与阿里云 OSS/CDN（`ossutil v2`）两条发布通道，3 套前端各自独立桶不互覆。 |

---

## 四、日本 SIer 前端 SIT 阶段常见但「本项目未用到」的测试大白话科普

1. **Lighthouse / Core Web Vitals 性能审计（LCP / INP / CLS）**
   - **大白话**：面向公网 C 端获客的日本大厂网站，ST 阶段会强制跑 Chrome **Lighthouse**，卡死首屏最大内容绘制（LCP < 2.5s）、交互延迟（INP < 200ms）与布局抖动（CLS < 0.1）三项核心网页指标。
2. **実機端末テスト（真实多机型农场测试）**
   - **大白话**：不仅在电脑 Chrome 里拉窄窗口，还会去机房或用 BrowserStack / Firebase Test Lab 拿真实 iPhone、iPad、安卓手机连上测试，专抓移动端 Safari 底部工具栏遮挡输入框、软键盘弹起挤压布局、触屏滑动手势冲突等真机专属 Bug！
3. **ネットワーク遅延・低速回線テスト（弱网模拟测试）**
   - **大白话**：在 Chrome DevTools 里把网速限成 **Slow 3G**，检查慢网下加载骨架屏/进度条体验好不好、用户在慢网下连点 5 次提交按钮会不会发出 5 条重复请求（防連打テスト）。

---

## 五、【レビュー観点】前端 SIT 评审要点与准出门禁

1. **假绿杜绝检查**：E2E 脚本是否明确断言“真实后端文案出现 + 离线兜底文案绝不出现”？
2. **三套客户端同步校验**：Riverpod / Bloc / Cubit 三套前端是否均能编译 Release 包且结构对称？
3. **跨域与直链检查**：真实域名/端口下的 CORS 响应头与 `/projects/:slug` 刷新回退是否经实测验证？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] `cd.yaml` Stage 3 真实容器 + Chrome 官方 `integration_test` 绿灯通过；
- [x] 断网降级、移动端响应与直链刷新验证合格，高/中缺陷清零；
- [x] 正式放行进入最终阶段：[Flutter Web 受入测试（fl_06_uat.md）](./fl_06_uat.md)。
