# 管理台（Thymeleaf）05 系统集成测试（システム結合・総合テスト / SIT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Thymeleaf SSR 管理台双路线（`sp_svc_admin_vendor` ∥ `sp_svc_admin_vanilla`）→ 日本 IT 瀑布开发第 5 阶段：**系统集成测试（システム結合・総合テスト / SIT）**，通过 **Playwright for Java（零 Node.js、纯 Java 25 + JUnit 5 驱动真实 Chromium）** 在真实浏览器里端到端验证 [Thymeleaf 基本设计文档（th_02_bdd.md）](./th_02_bdd.md) 全部画面与交互！
> - **上游输入（インプット）**：通过安全单测与静态门禁的双路线后台（[th_04_put.md](./th_04_put.md)）及后端真实容器栈（[sp_05_sit.md](./sp_05_sit.md)）。
> - **下游输出（アウトプット）**：ITa 独立集成模式与 ITb/ST 全栈真容器模式双模式 Playwright 浏览器测试报告、禁 JS 回退与安全验证记录、管理台障害管理票，放行进入最终阶段 [Thymeleaf 受入测试（th_06_uat.md）](./th_06_uat.md)。
> - **跨端同阶段协同文档**：后端真库测试见 [sp_05_sit.md](./sp_05_sit.md)，前台 Chrome E2E 见 [fl_05_sit.md](./fl_05_sit.md)。

---

## 一、阶段定位与大白话理解：为什么一份 Playwright 代码能同时跑通 ITa（CI）和 ITb/ST（CD）？

**【作用与原理】**
在 `th_04_put.md` 里我们用 `MockMvc` 验了服务端 HTML 和安全过滤链，但 **`MockMvc` 不会真的执行浏览器里的 JavaScript！** 也就是说，`admin-htmx-csrf.js` 有没有成功把 CSRF 头塞进请求、Alpine.js 点“删除”能不能展开“确认删除”、原生 `<dialog>` 弹窗点了确认后 `visitor-actions.js` 有没有把状态徽章改成绿色「已公开」，这些必须拉起**真实 Chromium 浏览器**点一遍才算数！

本仓库把 Playwright for Java 设计成了超优雅的 **「一份测试代码、双运行模式」**（对应 [AdminVendorPlaywrightIT.java](../../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) 与 [AdminVanillaPlaywrightIT.java](../../sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java)）：

```plantuml
@startuml
title 管理台 Playwright for Java 双模式 SIT 架构（零 Node.js · 纯 Java 25）
skinparam shadowing false

package "模式 1：ITa 独立集成模式（默认 · CI 阶段秒跑）" #EBF5FB {
  [未设置 ADMIN_URL] --> [@SpringBootTest(RANDOM_PORT)\n真实 Tomcat + Security 7 + Thymeleaf + 真实静态 CSS/JS]
  [@SpringBootTest(RANDOM_PORT)\n真实 Tomcat + Security 7 + Thymeleaf + 真实静态 CSS/JS] --> [有状态内存 List Stub\n(@MockitoBean 下游客户端)]
  [真实 Chromium (Playwright)] --> [@SpringBootTest(RANDOM_PORT)\n真实 Tomcat + Security 7 + Thymeleaf + 真实静态 CSS/JS] : 完整执行 6 步真实点击与 JS 交互!
}

package "模式 2：ITb / ST 全栈真容器模式（CD Stage 3 验收）" #E8F8F5 {
  [设置 ADMIN_URL / VISITOR_API_URL / RESUME_API_URL] --> [真实已启动 Docker / Native 容器栈\nPG 17 + Redis 7 + Resume + Visitor + Admin]
  [真实 Chromium (Playwright) ] --> [真实已启动 Docker / Native 容器栈\nPG 17 + Redis 7 + Resume + Visitor + Admin] : ① JDK HttpClient 向真 Visitor 投待审留言\n② 浏览器登录后台审核通过\n③ 反查前台公开 API 确认真的出现!\n④ 浏览器删留言 -> 反查确认消失!
}
@enduml
```

---

## 二、【現場用語】管理台 SIT 阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **ブラウザ自動結合テスト（Playwright / Selenium）** | 真实浏览器自动化联调 | 用代码控制真实浏览器点击、填表、断言 DOM 变化，彻底消灭人工反复点屏幕漏测或看花眼的风险。 |
| **データ整合性確認（跨服务对账）** | 跨端数据一致性核验 | 后台点了“审核通过”，绝不能只看后台表格变成「已公开」就收工——必须同时去调前台公开 API `GET /api/v1/visitor/messages` 验证该记录真的对外可见，这叫跨服务数据整合性验证！ |
| **JavaScript 無効時フォールバック試験** | 禁用 JS 降级可用性测试 | 在浏览器里关闭 JavaScript 后再测一遍审核和删除，验证渐进增强 PRG 回退确实没坏。 |
| **ヘッドレス実行（Headless）** | 无头后台浏览器模式 | CI/CD Linux 服务器没有显示器，通过 `PLAYWRIGHT_HEADLESS=true`（默认）在后台静默拉起真实 Chromium 跑测试；本地排错时设 `PLAYWRIGHT_HEADLESS=false` 就能亲眼看着浏览器自己点！ |

---

## 三、【成果物范本】基于 `flsp` 项目的 Thymeleaf 管理台系统集成测试实战

### 3.1 环境准备与执行命令（纯 Java，零 Node.js！）

```bash
# 首次运行前纯 Java 下载匹配版本的 Chromium 浏览器（只需执行一次）
./gradlew :sp_svc_admin_vendor:installPlaywrightChromium --no-daemon

# 1. 运行 ITa 独立集成模式（Vendor & Vanilla 双路线并行验收）
./gradlew :sp_svc_admin_vendor:integrationTest :sp_svc_admin_vanilla:integrationTest --no-daemon

# 2. 本地想亲眼看着浏览器自动点击排错：
PLAYWRIGHT_HEADLESS=false ./gradlew :sp_svc_admin_vendor:integrationTest --no-daemon
```

---

### 3.2 結合テスト仕様書兼成績書范本（Vendor ∥ Vanilla 双路线平等覆盖 6 步全旅程）

| SIT ID | 层次 | 路线 | 对应真实测试类 | 6 步真实 Chromium 端到端旅程验证点 | 期待結果（Playwright 精确断言） | 判定 |
| :--- | :---: | :---: | :--- | :--- | :--- | :---: |
| **`SIT-TH-001`** | **ITa & ITb** | **Vendor** | [AdminVendorPlaywrightIT.java](../../sp_svc_admin_vendor/src/integrationTest/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorPlaywrightIT.java) | ① 匿名访 `/admin` 拦截；② 输错密码校验红字横幅；③ 正确登录进入总览 | ① 跳 `/admin/login` 且 `login-form` 可见；② 出现 `login-error-banner`；③ 登录成功后顶部 `nav-projects` 可见 | OK |
| **`SIT-TH-002`** | **ITa & ITb** | **Vendor** | 同上 | ④ 作品集管理：新建唯一 `slug` 项目（PRG 跳列表）→ 点 `project-delete-trigger` 触发 Alpine 展开 `project-delete-confirm` → 点击触发 HTMX 删行 | 新建行在列表可见；点击删除按钮后行内二次确认出现；点击确认后该 `<tr>` 计数变为 `0`（无整页刷新） | OK |
| **`SIT-TH-003`** | **ITa & ITb** | **Vendor** | 同上 | ⑤ 访客审核：种入待审核留言 → 点 `visitor-approve-btn` 触发 HTMX 换单行 → （全栈模式反查公开 API 存在）→ Alpine + HTMX 删除 → （反查公开 API 消失）→ ⑥ 点 `nav-logout` 退出 | 状态单元格无刷新由「待审核」变为「已公开」且审核按钮消失；跨服务公开 API 数据 100% 同步；退出后跳登录页并展示 `login-logout-banner` | OK |
| **`SIT-TH-004`** | **ITa & ITb** | **Vanilla** | [AdminVanillaPlaywrightIT.java](../../sp_svc_admin_vanilla/src/integrationTest/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaPlaywrightIT.java) | 完整执行与 `SIT-TH-001~003` 对称的 6 步旅程，专项验证 **原生 `<dialog>` 确认弹窗 + 原生 `fetch()` JSON 交互 + `textContent` 更新状态徽章 + `#vanilla-alert-region` 横幅 + 200ms 淡出删行** | 零第三方 JS 库下，登录、PRG 新建、`<dialog>` 确认、`fetch` 无刷新审核/删除、跨查公开 API 一致与 POST 安全退出全部 100% 通过 | OK |
| **`SIT-TH-005`** | **ST** | **双路线** | 异常与安全回归 | ① 故意关闭 `sp_svc_visitor` 后打开 `/admin` 仪表盘；② 在浏览器禁用 JS 后点击审核与删除 | ① 仪表盘仍 200 渲染简历指标且仅访客区显示离线提示；② 禁 JS 时表单平滑走 302 PRG 重定向完成审核与删除，功能零失效 | OK |

---

### 3.3 管理台障害管理票（バグ票）经典案例范本

| 項目 | 管理台经典障害票：`BUG-TH-001` |
| :--- | :--- |
| **件名** | HTMX 删除项目时若下游微服务离线，前端列表行仍被静默删掉造成“假删除” |
| **重要度 / 発見工程** | **高（データ不整合）** / SIT（异常场景联调） |
| **根本原因** | 早期草稿在捕获下游异常后返回了空内容的 `200 OK`；HTMX 收到 `200` 就会忠实执行 `hx-swap="outerHTML"` 把该 `<tr>` 替换成空（视觉上删掉了，数据库里其实还在！）。 |
| **恒久対策** | 在 `ResumeAdminController#deleteProjectHtmx` 与 `VisitorAdminController#deleteMessageHtmx` 捕获异常后严格返回 **`HttpStatus.BAD_GATEWAY (502)`**；HTMX 遇非 2xx 响应默认不执行 swap，完好保留原行。 |
| **横展開チェック** | 横向检查 `sp_svc_admin_vanilla` 的 `visitor-actions.js`：确认其检查 `if (!response.ok) throw ...`，遇 502 时不删行、恢复提交按钮可点并插入红色错误横幅。 |

---

## 四、日本 SIer 管理台 SIT 阶段常见但「本项目未用到」的测试大白话科普

1. **セッションタイムアウト・並行操作テスト（多窗口并发编辑冲突测试）**：在两个浏览器标签页同时登录后台编辑同一条记录，验证先保存成功、后保存准确拦截提示“数据已被他人更新，请刷新”（对应后端的 409 乐观锁体验闭环）。
2. **OWASP セキュリティ診断（XSS / CSRF / Clickjacking / Cookie 属性审计）**：检查 `JSESSIONID` 是否开启 `HttpOnly`、`Secure`、`SameSite=Lax`，检查响应头是否包含 `X-Frame-Options: DENY` 防点击劫持、输入 `<script>alert(1)</script>` 到作品标题里是否被 100% 转义成纯文本而绝不弹窗！

---

## 五、【レビュー観点】管理台 SIT 评审要点与准出门禁

1. **真实 JS 执行覆盖**：Playwright 是否真点了 Alpine 展开按钮、真弹了原生 `<dialog>`、真触发了 HTMX/`fetch` 网络请求（而不是只测了表单回退）？
2. **跨服务数据闭环**：全栈模式下审核通过和删除后，是否都反向校验了 `sp_svc_visitor` 公开接口的数据一致性？
3. **测试数据零残留**：每次 Playwright 用例是否使用 `UUID` 唯一后缀并在用例结尾把新建测试项目与测试留言清理干净，防污染数据库？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] `AdminVendorPlaywrightIT` 与 `AdminVanillaPlaywrightIT` 在 CI 独立模式（ITa）与 CD 真容器全栈模式（ITb/ST）100% 绿灯；
- [x] 下游单服务离线降级与禁 JS 渐进增强验证通过；
- [x] 正式放行进入最终阶段：[Thymeleaf 受入测试（th_06_uat.md）](./th_06_uat.md)。
