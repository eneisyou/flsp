# 管理台（Thymeleaf）03 详细设计文档（詳細設計書 / DDD / 内部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Thymeleaf SSR 管理台双路线（`sp_svc_admin_vendor` ∥ `sp_svc_admin_vanilla`）→ 日本 IT 瀑布开发第 3 阶段：**详细设计文档（詳細設計書 / DD / DDD / 内部設計）**。
> - **上游输入（インプット）**：已冻结的 [Thymeleaf 基本设计文档（th_02_bdd.md）](./th_02_bdd.md)（5 个画面、表单校验规格、权限矩阵与双路线选型）。
> - **下游输出（アウトプット）**：服务端控制器/网关重试/客户端代理设计、**Thymeleaf 模板继承与碎片结构图**、**双路线请求分流ディシジョンテーブル（决定表）**、Vendor ∥ Vanilla 平等分块完整时序图与安全防坑细节，直接输入给 [Thymeleaf 实装单体测试（th_04_put.md）](./th_04_put.md)。

---

## 一、阶段定位与大白话理解：Thymeleaf 详细设计最容易漏掉哪 3 个技术暗坑？

**【作用与原理】**
写 Thymeleaf SSR 后台时，如果详细设计只画个粗略页面草图就开写代码，极易踩进三个经典生产坑：
1. **坑 1：误贴 `@RestController` 或未隔离全局异常处理**：公共库 `sp_lib_config` 的 `GlobalExceptionHandler` 只拦截 `@RestController` 返回 JSON；后台控制器必须用普通 `@Controller`（仅在返回空体/JSON 的个别方法上单贴 `@ResponseBody`），否则表单报错会被硬塞成一坨 JSON 甩给浏览器！
2. **坑 2：下游删除失败却返回了 `200 OK`**：在 HTMX 路线下，`hx-swap="outerHTML"` 只要收到 `200` 就会把整行 `<tr>` 删掉！如果下游 `sp_svc_resume` 离线报错，控制器抓到异常必须返回 **`502 Bad Gateway`** 绝不能返回 `200`，否则界面上行没了、数据库里其实根本没删掉！
3. **坑 3：把普通 HTML 注释 `<!-- ... -->` 写进局部碎片模板**：HTMX 返回 `visitors/visitor-row :: row` 单行碎片时，普通 HTML 注释会被发到浏览器甚至可能干扰 DOM 替换；必须使用 Thymeleaf **服务端解析器注释 `<!--/* ... */-->`**，渲染瞬间自动剥离干干净净！

---

## 二、【現場用語】SSR 管理台详细设计高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **レイアウト継承 / フラグメント分割** | 母版继承与碎片拆分 | 通过 `layout:decorate="~{common/layout}"` 复用统一的顶栏/页脚/告警区，用 `th:fragment="row(msg)"` 把表格单行抽成既给整页循环、又给 HTMX 局部替换的唯一模板源（DRY）！ |
| **モデル属性契約（Model バインド）** | 控制器 ↔ 模板变量契约 | 精确写清 `model.addAttribute("msg", updated)` 里的每一个键名和 Java 类型，防止模板里写 `${message.id}` 拼错键名导致运行时空指针报错！ |
| **ヘッダベースルーティング（请求头分流）** | 按请求头分流同 URL 路由 | 同一个 `POST /admin/visitors/{id}/approve`，带 `HX-Request=true` 走局部 HTML 碎片方法，带 `X-Requested-With=fetch` 走 JSON 方法，啥都不带走传统 302 PRG 方法！ |
| **DOM XSS 対策（サニタイズ）** | 前端 DOM 跨站脚本防护 | 原生 JS 动态拼装提示横幅或更新状态徽章时，一律用 `element.textContent = ...` 纯文本赋值，严禁使用 `innerHTML` 解析未信任字符串！ |

---

## 三、【成果物范本】基于 `flsp` 项目的 Thymeleaf 管理台详细设计实战

### 3.1 Thymeleaf 模板继承与业务域碎片结构图（Vendor ∥ Vanilla 目录 100% 对称）

```plantuml
@startuml
title Thymeleaf テンプレート継承 ＆ 業務別フラグメント構成図（Vendor ∥ Vanilla 対称）
skinparam shadowing false
skinparam componentStyle rectangle

package "common/（全站公共母版与骨架碎片）" #F4ECF7 {
  [common/layout.html\n(layout:fragment="content" 母版)] as Layout
  [common/head.html\n(CSRF <meta> + CSS/JS 静态资产)] as Head
  [common/navbar.html\n(activeNav 高亮 + POST 退出表单)] as Nav
  [common/alerts.html\n(Flash 提示 + #vanilla-alert-region)] as Alerts
  Layout --> Head : th:replace assets
  Layout --> Nav : th:replace navbar
  Layout --> Alerts : th:replace alerts
}

package "auth/（独立认证页，不套管理顶栏）" #FDEDEC {
  [auth/login.html\n(data-testid: login-form / error / logout)] as Login
}

package "dashboard/（控制台总览域）" #EBF5FB {
  [dashboard/index.html] as DashIdx
  [dashboard/stat-card.html\n(服务在线徽章 + 指标卡碎片)] as StatCard
  [dashboard/profile-form.html\n(th:object="${profileForm}")] as ProfForm
  DashIdx -up-|> Layout : layout:decorate
  DashIdx --> StatCard
  DashIdx --> ProfForm
}

package "projects/（作品集管理域）" #E8F8F5 {
  [projects/list.html] as ProjList
  [projects/project-row.html\n(th:fragment="row(project)")] as ProjRow
  [projects/form.html\n(th:object="${projectForm}" 红字回显)] as ProjForm
  ProjList -up-|> Layout : layout:decorate
  ProjList --> ProjRow : 循环渲染每行 <tr>
  ProjForm -up-|> Layout : layout:decorate
}

package "visitors/（访客审核域）" #FEF9E7 {
  [visitors/list.html] as VisList
  [visitors/visitor-row.html\n(th:fragment="row(msg)" 唯一模板源!)] as VisRow
  VisList -up-|> Layout : layout:decorate
  VisList --> VisRow : 整页首次循环渲染
}

note bottom of VisRow
  【核心架构亮点】
  在 Vendor 路线下，VisitorAdminController#approveMessageHtmx
  直接返回 "visitors/visitor-row :: row"，
  整页首次加载与 HTMX 局部单行刷新共享同一份模板源！
end note
@enduml
```

---

### 3.2 服务端核心类职责与 Model 属性契约

| 组件类（双路线对称） | 职责边界与关键注解 | 关键避坑规则 |
| :--- | :--- | :--- |
| `AdminSecurityConfig` | `@EnableWebSecurity` + `@EnableMethodSecurity`；装配 `SecurityFilterChain`、`BCryptPasswordEncoder`、`InMemoryUserDetailsManager`。 | 严禁关闭 CSRF；匿名白名单写在 `/admin/**` 前面。 |
| `AdminHttpClientConfig` | 注册 `ResumeAdminClient` 与 `VisitorAdminClient`（Spring 7 `@HttpExchange` 代理）。 | **必须配置 `JdkClientHttpRequestFactory`**，否则下游 `PATCH /approve` 报错！ |
| `AdminGatewayService` | 仅封装**幂等只读查询**（`fetchResumeBundle`、`fetchProjects`、`fetchAllMessages`、`fetchProjectStats`）并加 Spring 7 **`@Retryable`**（由 `AdminResilienceConfig` 的 `@EnableResilientMethods` 开启）。 | 写操作（新建/修改/删除/审核）绕过重试服务，由 Controller 直接调 `*AdminClient`，防止非幂等接口因超时重试重复建记录！ |
| `AdminDashboardController` | `GET /admin` 聚合两下游，独立 `try/catch` 写入 `resumeOnline` / `visitorOnline` / 6 项统计与 `profileForm`。 | 若 Flash 属性已含 `profileForm` 则不覆盖，保留校验上下文。 |
| `ResumeAdminController` | 作品列表、新建表单（`@Valid @ModelAttribute` + `BindingResult`）、删除双通道、仪表盘档案快捷更新。 | HTMX/fetch 删除下游报错时返回 **`502 BAD_GATEWAY`**，严禁返 200 误删前端行！ |
| `VisitorAdminController` | 访客列表、审核通过双通道、删除双通道。 | 始终使用 `@Controller`；仅异步空体/JSON 方法单贴 `@ResponseBody`。 |

---

### 3.3 ディシジョンテーブル（決定表：同一写接口 URL 的三通道精准分流）

| 条件 / 动作 | 规则 1（Vendor 异步成功） | 规则 2（Vendor 异步失败） | 规则 3（Vanilla 异步成功） | 规则 4（Vanilla 异步失败） | 规则 5（禁 JS 传统回退） |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **C1**: CSRF 令牌合法且已持有 `ROLE_ADMIN`？ | Y | Y | Y | Y | Y |
| **C2**: 请求头特征 | `HX-Request=true` | `HX-Request=true` | `X-Requested-With=fetch` | `X-Requested-With=fetch` | 无上述异步头（纯 HTML 表单） |
| **C3**: 下游微服务调用结果 | 成功 | 异常/离线 | 成功 | 异常/离线 | 成功或失败 |
| **A1**: 返回单行 HTML 碎片 `visitor-row :: row` 或 `200` 空体（删行） | ○ | | | | |
| **A2**: 返回 `502 Bad Gateway`（阻止前端误删行！） | | ○ | | ○ | |
| **A3**: 返回 `200 OK` 轻量 JSON（前端原生 DOM 更新） | | | ○ | | |
| **A4**: 写入 Flash `successMessage`/`errorMessage` 并 `302 Redirect`（PRG） | | | | | ○ |

---

### 3.4 双路线完整交互详细设计（平等分块展开 + 时序图）

#### 区块 A：`sp_svc_admin_vendor`（端口 `8084` — Tailwind v4 CLI + 本地 HTMX + Alpine.js）

1. **零外网/零 WebJars 构建管线**（[sp_svc_admin_vendor/build.gradle.kts](../../sp_svc_admin_vendor/build.gradle.kts)）：使用独立 Tailwind v4 命令行将 `src/main/tailwind/input.css` 预编译为静态 `static/css/vendor/tailwind.css`；将 `htmx.min.js` 与 `alpine.min.js` 下载保存在 `static/js/vendor/`，100% 离线可用且 GraalVM Native 零额外反射配置。
2. **CSRF 自动注入机制**（`common/head.html` + `static/js/admin-htmx-csrf.js`）：服务端在 `<head>` 输出 `<meta name="_csrf">` 与 `<meta name="_csrf_header">`，JS 监听全局 `htmx:configRequest` 事件自动把 CSRF Token 塞入每一个 HTMX 请求头。
3. **行内二次确认与局部替换**（[templates/visitors/visitor-row.html](../../sp_svc_admin_vendor/src/main/resources/templates/visitors/visitor-row.html)）：删除区挂 `x-data="{ confirming: false }"`，首次点击展开「确认删除 / 取消」，确认后由 `hx-post` + `hx-target="closest tr"` + `hx-swap="outerHTML swap:200ms"` 平滑移除。

```plantuml
@startuml
title 区块 A シーケンス図：sp_svc_admin_vendor（Alpine 二次确认 + HTMX 局部删除与 502 防误删）
skinparam shadowing false
actor Admin
participant "visitor-row.html\n(Alpine x-data)" as UI
participant "admin-htmx-csrf.js\n+ htmx.min.js" as HTMX
participant "VisitorAdminController\n(headers='HX-Request=true')" as Ctrl
participant "sp_svc_visitor" as Down

Admin -> UI : 点击「删除」按钮 (data-testid="visitor-delete-trigger")
UI -> UI : Alpine confirming: false -> true（行内展开「确认删除 / 取消」）
Admin -> UI : 点击「确认删除」 (data-testid="visitor-delete-confirm")
UI -> HTMX : 触发 hx-post="/admin/visitors/{id}/delete"
HTMX -> Ctrl : POST + Header(HX-Request: true, X-CSRF-TOKEN: ***)
Ctrl -> Down : DELETE /api/v1/visitor/messages/{id}
alt 下游删除成功
  Down --> Ctrl : 200 OK
  Ctrl --> HTMX : 200 OK（空响应体 @ResponseBody）
  HTMX -> UI : hx-swap="outerHTML swap:200ms" 淡出移除该 <tr>
else 下游离线或报错
  Down --> Ctrl : Exception
  Ctrl --> HTMX : 502 Bad Gateway（绝不返 200！）
  HTMX -> UI : 保留该 <tr> 不误删
end
@enduml
```

#### 区块 B：`sp_svc_admin_vanilla`（端口 `8184` — 纯原生模块化 CSS + 原生 ES JS）

1. **三模块原生 CSS + 三模块原生 JS（零第三方依赖）**：
   - CSS：`base.css`（黑青橙变量与排版）+ `layout.css`（顶栏与容器网格）+ `components.css`（按钮、徽章、表格与 `.row-removing` 200ms 淡出动画）；
   - JS：`admin-csrf.js`（读取 `<meta>` 并提供 `window.FlspCsrf.buildHeaders(...)`）+ `confirm-dialog.js`（封装原生 HTML5 `<dialog>` 返回 `Promise<boolean>`）+ [visitor-actions.js](../../sp_svc_admin_vanilla/src/main/resources/static/js/visitor-actions.js)（文档级 `submit` 事件委托，自动拦截 `data-async-action="approve|delete"`）。
2. **防双击与防 DOM XSS 细节**：提交瞬间禁用 `submitButton.disabled = true` 防连点；`fetch()` 强制带 `credentials: 'same-origin'` 与 `X-Requested-With: fetch`；更新徽章和插入顶部 `#vanilla-alert-region` 提示条全部使用 `document.createElement` + `textContent`，0 处 `innerHTML`！

```plantuml
@startuml
title 区块 B シーケンス図：sp_svc_admin_vanilla（原生 <dialog> + fetch JSON + textContent 防 XSS）
skinparam shadowing false
actor Admin
participant "visitor-actions.js\n(事件委托)" as JS
participant "confirm-dialog.js\n(原生 <dialog>)" as Dlg
participant "VisitorAdminController\n(headers='X-Requested-With=fetch')" as Ctrl
participant "sp_svc_visitor" as Down

Admin -> JS : 提交带 data-async-action="delete" data-confirm="..." 的表单
JS -> JS : event.preventDefault()
JS -> Dlg : await FlspConfirm.ask(message)
alt 用户点取消
  Dlg --> JS : false（中止操作）
else 用户点确认
  Dlg --> JS : true
  JS -> JS : submitButton.disabled = true（防连点）
  JS -> Ctrl : fetch(POST, credentials:'same-origin', X-Requested-With:'fetch', CSRF)
  Ctrl -> Down : DELETE /api/v1/visitor/messages/{id}
  alt 成功 (response.ok)
    Down --> Ctrl : 200 OK
    Ctrl --> JS : 200 OK JSON
    JS -> JS : row.classList.add('row-removing') -> 200ms 后 row.remove()\n+ textContent 插入成功横幅
  else 失败 (502 / 网络断线)
    Ctrl --> JS : 502 Bad Gateway
    JS -> JS : 恢复 submitButton.disabled = false\n+ textContent 插入红色错误横幅（不删行）
  end
end
@enduml
```

---

## 四、日本 SIer SSR 详细设计阶段常见但「本项目未用到」的交付物大白话科普

1. **画面遷移・セッション変数ライフサイクル設計書**：传统多步骤向导表单（入力画面 → 確認画面 → 完了画面，日本网站最经典的“提交前必须多一步确认页”流程！）在详细设计里要明确写清跨页表单对象放在 `@SessionAttributes` 里的存入时机与完了页强制 `SessionStatus.setComplete()` 销毁时机，防止内存泄漏或旧数据串页。
2. **ダブルクリック・ブラウザバック制御詳細**：在老派金融 SSR 后台里，除了 PRG，还会用服务端一次性 **ワンタイムトークン（Synchronizer Token）** 防用户在 1 秒内狂点两次提交按钮或者点浏览器后退键再次提交同一笔转账。

---

## 五、【レビュー観点】管理台《詳細設計書》评审要点与准出门禁

1. **服务端注释规范**：所有局部返回碎片（如 `visitor-row.html`）是否都使用 `<!--/* ... */-->` 而非 `<!-- ... -->`？
2. **异步删除防误删**：两条路线下游删除异常时是否都明确返回非 2xx（`502`）阻止前端把行移除？
3. **XSS 零隐患**：所有动态输出是否 100% 为 `th:text` 与原生 `textContent`，无 `th:utext` / `innerHTML`？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 模板母版与碎片图、服务端类职责、三通道请求分流决定表、Vendor ∥ Vanilla 双路线完整时序图全部定稿；
- [x] 正式放行进入下一阶段：[Thymeleaf 实装单体测试（th_04_put.md）](./th_04_put.md)。
