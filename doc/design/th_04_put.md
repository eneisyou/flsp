# 管理台（Thymeleaf）04 实装单体测试（実装・単体テスト / PUT / PG・UT）

> **【文件定位】**
> - **所属技术线与工程阶段**：Thymeleaf SSR 管理台双路线（`sp_svc_admin_vendor` ∥ `sp_svc_admin_vanilla`）→ 日本 IT 瀑布开发第 4 阶段：**实装单体测试（実装・単体テスト / PG・UT / PUT）**。
> - **上游输入（インプット）**：已冻结的 [Thymeleaf 详细设计文档（th_03_ddd.md）](./th_03_ddd.md)（模板碎片结构、安全过滤链、三通道请求分流决定表与 Vendor ∥ Vanilla 交互规格）。
> - **下游输出（アウトプット）**：通过 Spotless / SpotBugs / `processAot` 门禁的 SSR 源码与静态资产、零浏览器/零 Docker 秒级反馈的 `MockMvc` 安全与模板渲染单测套件（`AdminVendorSecurityTest` ∥ `AdminVanillaSecurityTest`），交付给下一阶段 [Thymeleaf 系统集成测试（th_05_sit.md）](./th_05_sit.md)。
> - **跨端同阶段协同文档**：后端单测见 [sp_04_put.md](./sp_04_put.md)，前台单测见 [fl_04_put.md](./fl_04_put.md)。

---

## 一、阶段定位与大白话理解：SSR 管理台在不开浏览器的单体测试阶段到底测什么？

**【作用与原理】**
在 `04_put` 阶段，我们不启动笨重的 Chromium 浏览器，也不启动下游 PostgreSQL/微服务（那些留给下一阶段 `th_05_sit.md` 的 Playwright for Java 去做）；而是用 Spring Test 经典的 **`MockMvc + springSecurity() + @MockitoBean`** 在几秒钟内，把管理后台最致命的 **6 道服务端防线** 打个底朝天：
1. 未登录能不能蹭进 `/admin`？（必须 302 踢回 `/admin/login`！）
2. 登录页和本地 CSS/JS 是不是被自己不小心拦住了？（必须 200 匿名可访！）
3. 拿普通 `USER` 角色能不能越权进后台？（必须 403 拒之门外！）
4. 发 `POST` 写操作漏传 CSRF 令牌会不会被拦？（必须 403 拦截；带上 `.with(csrf())` 才放行！）
5. HTMX 的 `HX-Request: true` 返回的是不是纯净单行 `<tr>`（绝不含 `<html>`）？Vanilla 的 `X-Requested-With: fetch` 返回的是不是标准 200 JSON？
6. 下游第一次抽风抛异常时，`AdminGatewayService` 的 Spring 7 `@Retryable` 有没有真重试把页面救回来？

---

## 二、【現場用語】SSR 管理台 PUT 阶段高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **セキュリティ単体テスト（認可・CSRF テスト）** | 安全边界单体测试 | 日本企业对后台审核最严的测试项：必须写专门的**異常系安全用例**证明“未登录 302、低权限 403、缺 CSRF 403”，光测正常登录通过绝不算合格！ |
| **MockMvc（サーブレット模擬テスト）** | 模拟 Servlet 请求测试 | 不开真实网络端口，但完整跑过真实 Spring Security 过滤链、Controller 参数绑定、`@Valid` 校验与真实 Thymeleaf HTML 渲染。 |
| **テスト用属性（`data-testid` 規約）** | 界面自动化定位锚点 | 与 Flutter 侧的 `FlspTestKeys` 完全等价：在 HTML 标签上放稳定不变的 `data-testid="visitor-approve-btn"`，让后续 Playwright 测试彻底与样式类名和中文文案解耦！ |
| **テンプレート構文チェック** | Thymeleaf 模板语法校验 | 靠真实渲染测试提前抓出 `${msg.wrongField()}` 拼写错、`th:replace` 碎片名找不到、变量为空拼接出 `"null"` 字符串等运行时炸弹。 |

---

## 三、【成果物范本】基于 `flsp` 项目的 Thymeleaf 管理台编码规约与单体测试实战

### 3.1 Thymeleaf + Spring Security 7 + CSS/JS コーディング規約

| 规约编号 | 规约条款（大白话说明） | 【规则级别】 | 源码锚点 |
| :--- | :--- | :---: | :--- |
| `CODE-TH-01` | **控制器一律 `@Controller`（非 `@RestController`）**：避免公共库 `GlobalExceptionHandler` 劫持页面异常成 JSON；仅异步空体/JSON 方法单贴 `@ResponseBody`。 | `[框架强制]` | [VisitorAdminController.java](../../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/controller/VisitorAdminController.java) |
| `CODE-TH-02` | **局部碎片必用服务端注释 `<!--/* ... */-->`**：绝不在会被 HTMX 单独返回的 `<tr>` 碎片中写 `<!-- ... -->`，避免注释污染浏览器 DOM。 | `[工程規範]` | [visitor-row.html](../../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html#L16-L18) |
| `CODE-TH-03` | **防 XSS 铁律**：模板统一用 `th:text`（禁 `th:utext`）；Vanilla 原生 JS 统一用 `textContent`（禁 `innerHTML`）。 | `[業界標準]` | [visitor-actions.js](../../sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js#L27) |
| `CODE-TH-04` | **表单必用 `th:action` 自动注入 `_csrf`**：手写原生 `<form action="...">` 会漏掉隐藏 CSRF 字段导致提交直接 403！ | `[框架强制]` | [visitor-row.html](../../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html#L60) |
| `CODE-TH-05` | **拼接展示字段前先判空**：在 Thymeleaf 表达式中拼接 `company` 与 `role` 时必须三元判空，防页面印出难看的 `"null"` 字样。 | `[工程規範]` | [visitor-row.html](../../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html#L32-L35) |

---

### 3.2 単体テスト仕様書兼成績書范本（Vendor ∥ Vanilla 平等分块映射）

#### 区块 A：`sp_svc_admin_vendor`（端口 `8084` — [AdminVendorSecurityTest.java](../../sp_svc_admin_vendor/src/test/java/me/eneisyou/sp_svc_admin_vendor/AdminVendorSecurityTest.java)）

| テスト ID | 测试类别 | テスト観点（前提・模拟请求） | 期待結果（MockMvc 精确断言） | 判定 |
| :--- | :--- | :--- | :--- | :---: |
| `UT-TH-001` | 认证拦截 | 未登录发起 `GET /admin` | `302 Redirection` → `/admin/login` | OK |
| `UT-TH-002` | 匿名白名单 | 未登录依次请求 `/admin/login`、`/css/vendor/tailwind.css`、`/css/admin-custom.css`、`/js/vendor/htmx.min.js`、`/js/vendor/alpine.min.js`、`/js/admin-htmx-csrf.js` | 全部 `200 OK`；登录页含「后台管理登录」与本地样式路径 | OK |
| `UT-TH-003` | 角色边界 | `@WithMockUser(roles="USER")` 访 `/admin` vs `@WithMockUser(roles="ADMIN")` 访 `/admin` | `USER` 返回 `403 Forbidden`；`ADMIN` 返回 `200 OK`，完整渲染母版顶栏、仪表盘、档案表单与隐藏域 `name="_csrf"` | OK |
| `UT-TH-004` | CSRF 防线 | `ADMIN` 角色不带 CSRF 发起 `POST /admin/projects` vs 带 `.with(csrf())` 提交合法表单 | 无 CSRF 返 `403 Forbidden`；合法 CSRF 调下游创建后返 `302` PRG 重定向回 `/admin/projects` | OK |
| `UT-TH-005` | HTMX 碎片分流 | `ADMIN` + `.with(csrf())` + Header `HX-Request: true` 分别请求审核 `/approve` 与删除 `/delete` | 审核返回 `200 OK` 纯单行 `<tr id="visitor-row-...">` 且**不包含** `<html>` 或 `<!DOCTYPE`；删除返回 `200 OK` 空体（下游异常时返回 `502`） | OK |
| `UT-TH-006` | `@Retryable` 自愈 | 模拟 `resumeAdminClient.getBundle()` 第 1 次抛异常、第 2 次成功，访问 `GET /admin` | Spring 7 `@Retryable` 自动重试成功，页面 `200 OK` 正常渲染，验证下游被精确调用 2 次 | OK |

#### 区块 B：`sp_svc_admin_vanilla`（端口 `8184` — [AdminVanillaSecurityTest.java](../../sp_svc_admin_vanilla/src/test/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaSecurityTest.java)）

| テスト ID | 测试类别 | テスト観点（前提・模拟请求） | 期待結果（MockMvc 精确断言） | 判定 |
| :--- | :--- | :--- | :--- | :---: |
| `UT-TH-007` | 认证与白名单 | 未登录访 `/admin`；匿名拉取 `/css/{base,layout,components}.css` 与 `/js/{admin-csrf,confirm-dialog,visitor-actions}.js` | `/admin` 302 跳登录；6 个纯原生静态资产全部 `200 OK` | OK |
| `UT-TH-008` | 角色与 CSRF | 对称验证 `USER` 403、`ADMIN` 200 渲染、漏 CSRF 403、带 CSRF 正常 PRG 提交 | 与 Vendor 路线安全边界 100% 一致 | OK |
| `UT-TH-009` | 原生 `fetch` JSON 分流 | `ADMIN` + `.with(csrf())` + Header `X-Requested-With: fetch` 发起审核与删除；对比无该头时的普通表单提交 | 带 `fetch` 头返回 `200 OK` JSON 响应体；无头时走 302 PRG 重定向；下游报错返回 `502` | OK |
| `UT-TH-010` | `@Retryable` 自愈 | 模拟下游首次报错、二次成功 | 自动重试恢复 `200 OK` 页面渲染 | OK |

### 3.3 本地快速执行命令

```bash
./gradlew :sp_svc_admin_vendor:test :sp_svc_admin_vanilla:test :sp_svc_admin_vendor:spotlessCheck :sp_svc_admin_vanilla:spotlessCheck --no-daemon
```

---

## 四、日本 SIer SSR 管理台 PUT 阶段常见但「本项目未用到」的交付物大白话科普

1. **HTML バリデーション（W3C 静态语法检查）**：部分日本严格客户会要求用工具扫描渲染出来的最终 HTML，确保没有任何没闭合的 `<div>` / `<tr>` 标签、无重复 `id` 属性。
2. **フロント JS ユニットテスト（Jest / Vitest）**：当管理后台的原生 JS 或前端逻辑复杂到几千行（例如动态算税率、联动省市区级联下拉）时，会单独给 JS 配一套 Vitest 单测。本项目 `sp_svc_admin_vanilla` 的 3 个原生 JS 精简克制且直接在下一阶段通过真实 Chromium Playwright 全链路覆盖。

---

## 五、【レビュー観点】管理台 PUT 阶段评审要点与准出门禁

1. **安全负面用例齐备**：有没有真的测了“缺 CSRF 返回 403”“`USER` 角色返回 403”“未登录跳 `/admin/login`”？
2. **双路线完全对称**：`sp_svc_admin_vendor` 与 `sp_svc_admin_vanilla` 的模板结构、校验注解与安全测试覆盖面是否保持 100% 一致？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 双路线管理台 Spotless、SpotBugs、MockMvc 安全与模板单测、JaCoCo 覆盖率与 `processAot` 100% 绿灯；
- [x] 正式放行进入下一阶段：[Thymeleaf 系统集成测试（th_05_sit.md）](./th_05_sit.md)。
