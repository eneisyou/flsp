# 管理台（Thymeleaf）02 基本设计文档（基本設計書 / BDD / 外部設計）

> **【文件定位】**
> - **所属技术线与工程阶段**：Thymeleaf SSR 管理台双路线（`sp_svc_admin_vendor` ∥ `sp_svc_admin_vanilla`）→ 日本 IT 瀑布开发第 2 阶段：**基本设计文档（基本設計書 / BD / BDD / 外部設計）**。
> - **上游输入（インプット）**：已冻结的 [Thymeleaf 需求定义文档（th_01_rdd.md）](./th_01_rdd.md) 与下游接口契约 [后端基本设计文档（sp_02_bdd.md）](./sp_02_bdd.md)。
> - **下游输出（アウトプット）**：BFF 网关架构、Vendor ∥ Vanilla 双路线方式比较、**管理画面一覧**、**画面遷移図**、**ワイヤーフレーム（线框图）**、**画面項目定義書（含 `ProfileForm` / `ProjectForm` 全量校验）**、**权限与 CSRF 矩阵**以及 **Flash メッセージ一覧**，直接输入给 [Thymeleaf 详细设计文档（th_03_ddd.md）](./th_03_ddd.md)，并在右侧由 [Thymeleaf 系统集成测试（th_05_sit.md）](./th_05_sit.md) 验收。
> - **全仓共享全景大图出口**：[15 模块双云架构全景（flsp_system_architecture.puml）](./uml/flsp_system_architecture.puml)。

---

## 一、阶段定位与大白话理解：SSR 管理台的基本设计有什么独特之处？

**【作用与原理】**
和纯前后端分离的 Flutter 不同，Thymeleaf 管理台本质上是 **「Java 服务端 BFF（Backend For Frontend）+ HTML 画面一体化」** 架构：
- 它自己**不直连 PostgreSQL**，而是通过 Spring 7 `@HttpExchange` 声明式客户端把 `sp_svc_resume` 和 `sp_svc_visitor` 聚合起来，拼成完整的后台运营页面；
- 因此在基本设计阶段，必须把三件事画死：**① 哪些 URL 需要登录、哪些允许匿名、CSRF 令牌怎么传；② 每个表单提交后什么时候走 PRG 302 重定向、什么时候原地回显红字校验错误、什么时候走异步局部无刷新；③ Vendor（Tailwind/HTMX/Alpine）和 Vanilla（纯原生 CSS/ES `fetch`）两条路线如何保证画面与功能 100% 对称！**

---

## 二、【現場用語】SSR 管理台基本设计高频日文术语大白话词典

| 日文原词 / 缩写 | 中文大白话含义 | 在日本现场怎么用（附场景说明） |
| :--- | :--- | :--- |
| **PRG パターン（Post-Redirect-Get）** | 提交→重定向→查询模式 | 表单 `POST` 保存成功后，服务端绝不直接渲染列表页面，而是返回 `302 Redirect` 让浏览器发 `GET` 重新打开列表页，彻底防用户按 `F5` 重复提交！ |
| **フラッシュスコープ（Flash 属性）** | 一次性跨重定向提示消息 | 用 Spring `RedirectAttributes.addFlashAttribute("successMessage", ...)` 把成功提示暂存到 Session 里，302 跳转展示一次后自动销毁，再按 F5 也不会反复弹出。 |
| **入力値保持（入力エラー時再表示）** | 校验失败原地保留已填内容 | 管理员填了 10 个框只有第 10 个格式错了，绝不能清空前面 9 个框让人重写！通过 `@ModelAttribute` + `BindingResult` 原样回显用户输入并紧贴字段标红。 |
| **権限マトリクス（URL 認可表）** | URL 路径权限矩阵 | 列出每一条 URL 和 HTTP 方法，标出“匿名 / 普通用户 / ADMIN”各自允许还是拦截（302 跳登录或 403 拒绝）。 |
| **確認ダイアログ（二次確認）** | 危险操作二次确认 | 删除数据前强制弹出确认（Vendor 用 Alpine 行内展开「确认删除/取消」，Vanilla 用浏览器原生 `<dialog>` 模态窗），防止手滑误删。 |

---

## 三、【成果物范本】基于 `flsp` 项目的 Thymeleaf 管理台基本设计实战

### 3.1 方式比較検討表（`sp_svc_admin_vendor` ∥ `sp_svc_admin_vanilla` 平等对照）

| 比较维度 | 路线 A：`sp_svc_admin_vendor` (`8084`) | 路线 B：`sp_svc_admin_vanilla` (`8184`) | 共同遵循的工程红线 |
| :--- | :--- | :--- | :--- |
| **样式方案** | **Tailwind CSS v4 独立 CLI 编译**（`src/main/tailwind/input.css` → `static/css/vendor/tailwind.css`）+ `admin-custom.css` | **纯原生模块化 CSS**（`base.css` + `layout.css` + `components.css`），零构建步骤 | **严禁引入外网 Play CDN**（防断网/内网失效），**严禁使用 WebJars**（防止破坏 GraalVM Native 编译） |
| **局部无刷新交互** | **本地静态 HTMX**（`HX-Request: true`）：后端直接返回单行 Thymeleaf HTML 碎片 `visitors/visitor-row :: row` 替换 `<tr>`，前端零 JSON 解析与 DOM 拼接 | **纯原生 ES `fetch()`**（`X-Requested-With: fetch`）：后端返回轻量 200 JSON，由 `visitor-actions.js` 用原生 DOM API + `textContent` 精准更新徽章/淡出删行 | **双通道渐进增强**：禁用 JS 时，同一套标准 `<form th:action method="post">` 自动走传统 PRG 302 重定向，功能 100% 正常！ |
| **二次确认交互** | **本地静态 Alpine.js**（`x-data="{ confirming: false }"` 行内原地展开「确认删除 / 取消」） | **浏览器原生 `<dialog>` 弹窗**（`confirm-dialog.js` 零依赖模态确认） | 均须通过 CSRF 令牌头 + `credentials: 'same-origin'`，删除前必须二次确认 |
| **适合日本现场场景** | 追求极速研发、现代视觉与最少 JS 胶水代码的 Spring Boot + SSR 敏捷/现代团队 | 银行/官公厅等极度保守、审批新 JS 依赖极其困难、要求零第三方库可控性的现场 | 对外 5 个页面 URL、安全规则、表单字段与 Playwright 验收流程 100% 对称 |

---

### 3.2 画面一覧、画面遷移図与ワイヤーフレーム（`@startsalt` 线框图）

#### （1）管理画面一覧（`SCR-TH-*`）

| 画面 ID | 画面名 | HTTP 路径 | 模板文件（双路线对称） | 关联需求 | 所需权限 |
| :--- | :--- | :--- | :--- | :--- | :---: |
| `SCR-TH-001` | 管理员登录页 | `GET /admin/login`（含 `?error` / `?logout`） | `templates/auth/login.html` | `FR-TH-001` | 匿名可访 |
| `SCR-TH-002` | 控制台总览与个人档案快捷编辑 | `GET /admin`（表单 `POST /admin/profile`） | `templates/dashboard/index.html` + `stat-card.html` + `profile-form.html` | `FR-TH-002` | `ROLE_ADMIN` |
| `SCR-TH-003` | 作品集列表管理页 | `GET /admin/projects`（删 `POST /admin/projects/{id}/delete`） | `templates/projects/list.html` + `project-row.html` | `FR-TH-003` | `ROLE_ADMIN` |
| `SCR-TH-004` | 新建作品集项目表单页 | `GET /admin/projects/new`（提交 `POST /admin/projects`） | `templates/projects/form.html` | `FR-TH-003` | `ROLE_ADMIN` |
| `SCR-TH-005` | 访客留言与面试邀约审核页 | `GET /admin/visitors`（审 `POST .../approve`、删 `POST .../delete`） | `templates/visitors/list.html` + `visitor-row.html` | `FR-TH-004` | `ROLE_ADMIN` |

#### （2）管理画面遷移図（含同步 PRG 重定向与异步局部刷新路径）

```plantuml
@startuml
title 管理台（Thymeleaf SSR）画面遷移図（認証・PRG・局部無刷新ルート）
skinparam shadowing false

[*] --> SCR_TH_001 : 未登录访问 /admin/**\nSpring Security 302 重定向

state "SCR-TH-001 管理员登录页\n/admin/login" as SCR_TH_001
state "SCR-TH-002 控制台总览 + 档案编辑\n/admin" as SCR_TH_002
state "SCR-TH-003 作品集列表\n/admin/projects" as SCR_TH_003
state "SCR-TH-004 新建作品表单\n/admin/projects/new" as SCR_TH_004
state "SCR-TH-005 访客留言审核\n/admin/visitors" as SCR_TH_005

SCR_TH_001 --> SCR_TH_001 : 账号密码错误\n302 /admin/login?error（红字横幅）
SCR_TH_001 --> SCR_TH_002 : 登录成功 (ROLE_ADMIN)\n302 /admin

SCR_TH_002 --> SCR_TH_002 : POST /admin/profile\n保存/校验后 302 PRG + Flash 提示
SCR_TH_002 <--> SCR_TH_003 : 顶部导航栏切换
SCR_TH_002 <--> SCR_TH_005 : 顶部导航栏切换
SCR_TH_003 <--> SCR_TH_005 : 顶部导航栏切换

SCR_TH_003 --> SCR_TH_004 : 点击「新建作品」
SCR_TH_004 --> SCR_TH_004 : POST /admin/projects @Valid 校验失败\n（原地渲染保留输入 + 红字提示）
SCR_TH_004 --> SCR_TH_003 : POST /admin/projects 成功\n302 PRG + Flash 成功提示

SCR_TH_003 --> SCR_TH_003 : 二次确认删除\n[JS开启] HTMX/fetch 原地淡出删行\n[禁JS] 302 PRG 重定向
SCR_TH_005 --> SCR_TH_005 : 审核通过 / 二次确认删除\n[JS开启] HTMX 换单行 <tr> / fetch 改徽章\n[禁JS] 302 PRG 重定向

SCR_TH_002 --> SCR_TH_001 : POST /admin/logout (+CSRF)\n302 /admin/login?logout
SCR_TH_003 --> SCR_TH_001 : POST /admin/logout (+CSRF)
SCR_TH_005 --> SCR_TH_001 : POST /admin/logout (+CSRF)
@enduml
```

#### （3）管理画面ワイヤーフレーム（`@startsalt` 控制台总览 & 访客审核表格示意）

```plantuml
@startsalt
title SCR-TH-002 控制台总览 & SCR-TH-005 访客审核列表线框示意
{+
  { "FLSP CONTROL PLANE" | [总览] | [作品管理] | [访客审核] | "admin" | [安全退出(POST)] }
  ---
  { "Flash 提示横幅区（#vanilla-alert-region / Alpine 可关闭 alerts）" }
  ---
  {
    {+ "简历服务" | "[在线]" | "作品: 3 / 技能: 12" } |
    {+ "访客服务" | "[在线]" | "待审核: 2 / 总赞: 98" }
  }
  ---
  {+
    "访客留言与面试邀约审核列表（SCR-TH-005）"
    {#
      访客与联系方式 | 类型 | 留言正文 | 审核状态 | 操作
      张三 · Tokyo Cloud | [INTERVIEW_INVITE] | 诚邀沟通全栈架构岗位 | [待审核] | [审核通过] [删除 -> 确认删除/取消]
      李四 · Indie Dev | [GUESTBOOK] | 3D 动效很酷！ | [已公开] | [删除 -> 确认删除/取消]
    }
  }
}
@endsalt
```

---

### 3.3 画面項目定義書（`ProfileForm` 与 `ProjectForm` 全字段精确校验规格）

#### 表 A：`SCR-TH-002` 个人档案快捷编辑表单（[ProfileForm.java](../../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/dto/ProfileForm.java)）

| 項目 ID | 表单字段名 (`th:field`) | 項目名 | 型 / 最大桁数 | 必須 | 校验规则（Jakarta Validation） | 对应下游表列 |
| :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| `IT-TH-201` | `fullName` | 姓名 | String (64) | **必須** | `@NotBlank("姓名不能为空")` + `@Size(max=64)` | `t_profile.full_name` |
| `IT-TH-202` | `headline` | 个人定位 | String (200) | **必須** | `@NotBlank("个人定位不能为空")` + `@Size(max=200)` | `t_profile.headline` |
| `IT-TH-203` | `bio` | 个人简介 | Text | **必須** | `@NotBlank("个人简介不能为空")` | `t_profile.bio` |
| `IT-TH-204` | `location` | 常驻城市 | String (80) | 任意 | `@Size(max=80)` | `t_profile.location` |
| `IT-TH-205` | `email` | 联系邮箱 | String (120) | 任意 | `@Email("邮箱格式不正确")` + `@Size(max=120)` | `t_profile.email` |
| `IT-TH-206` | `githubUrl` | GitHub 链接 | String (255) | 任意 | `@Size(max=255)` | `t_profile.github_url` |
| `IT-TH-207` | `avatarModelUrl` | 3D 模型地址 | String (255) | 任意 | `@Size(max=255)` | `t_profile.avatar_model_url` |
| `IT-TH-208` | `openToWork` | 求职开放状态 | Boolean | 必須 | 复选框，默认 `true` | `t_profile.open_to_work` |

#### 表 B：`SCR-TH-004` 新建作品表单（[ProjectForm.java](../../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/dto/ProjectForm.java)）

| 項目 ID | 表单字段名 | 項目名 | 型 / 最大桁数 | 必須 | 校验规则 & 转换说明 | `data-testid` |
| :--- | :--- | :--- | :--- | :---: | :--- | :--- |
| `IT-TH-401` | `slug` | 项目标识 | String (80) | **必須** | `@NotBlank` + `@Pattern("^[a-z0-9-]+$")` + `@Size(max=80)` | `project-field-slug` |
| `IT-TH-402` | `title` | 项目主标题 | String (120) | **必須** | `@NotBlank` + `@Size(max=120)` | `project-field-title` |
| `IT-TH-403` | `subtitle` | 副标题 | String (180) | 任意 | `@Size(max=180)` | - |
| `IT-TH-404` | `category` | 分类 | String (60) | **必須** | `@NotBlank` + `@Size(max=60)` | `project-field-category` |
| `IT-TH-405` | `summary` | 一句话简介 | String (400) | **必須** | `@NotBlank` + `@Size(max=400)` | `project-field-summary` |
| `IT-TH-406` | `content` | 详情正文 | Text | 任意 | 选填详细架构说明 | `project-field-content` |
| `IT-TH-407` | `techStackText` | 技术栈标签 | String | 任意 | 逗号分隔文本，`toPayload()` 清洗拆为 `List<String>` | `project-field-techstack` |
| `IT-TH-408` | `coverUrl`/`repoUrl`/`demoUrl` | 外链三件套 | String (255) | 任意 | 各 `@Size(max=255)` | - |
| `IT-TH-409` | `highlight` / `displayOrder` | 精选 / 排序 | Boolean / Int | 必須 | 默认 `false` / `10` | - |

---

### 3.4 権限マトリクス（Spring Security 7 过滤链规则 — 对照 [AdminSecurityConfig.java](../../sp_svc_admin_vendor/src/main/java/me/eneisyou/sp_svc_admin_vendor/config/AdminSecurityConfig.java)）

| 匹配顺序 | URL 路径模式 | 匿名未登录 | 已登录 `ROLE_USER` | 已登录 `ROLE_ADMIN` | CSRF 要求 |
| :---: | :--- | :---: | :---: | :---: | :---: |
| 1 | `/admin/login`, `/css/**`, `/js/**`, `/images/**`, `/actuator/health` | **許可 (200)** | 許可 | 許可 | GET 免检；`POST /admin/login` 必检 |
| 2 | `/admin/**`（全部后台页、表单提交、HTMX/`fetch` 写操作） | **302 跳 `/admin/login`** | **403 Forbidden** | **許可** | 所有 `POST` 必检（表单 `_csrf` 或请求头 `X-CSRF-TOKEN`） |
| 3 | `POST /admin/logout` | 放行 | 許可 | **销毁 Session → 302 `?logout`** | **强制校验 CSRF**（防诱导登出） |
| 4 | 其他任意未声明路径 (`anyRequest`) | **拒绝（最小权限兜底）** | 需认证 | 需认证 | 写操作必检 |

---

## 四、日本 SIer 管理台基本设计阶段常见但「本项目未用到」的交付物大白话科普

1. **検索条件保持・ページング・ソート共通仕様（一览检索分页共通规格）**：日本业务后台几乎都有“带 8 个查询条件 + 分页（每页 20/50/100 条）+ 点击表头升降序 + 点进详情返回时**必须保留刚才的筛选条件和第几页**”的共通设计规格书。
2. **一括操作（チェックボックス一括承認・一括削除）仕様**：批量勾选多行记录一键审批或导出，必须设计“部分成功、部分失败时怎么展示逐行结果与是否整体回滚事务”。
3. **セッションタイムアウト・多重ログイン制御設計**：金融后台常规定无操作 30 分钟自动失效并弹出重新登录提示，甚至限制同一管理员账号不能在两台电脑同时在线（后登录踢掉前登录）。

---

## 五、【レビュー観点】管理台《基本設計書》评审要点与准出门禁

1. **安全规则排序检查**：Spring Security 7 的 `requestMatchers` 遵循首次命中生效，白名单 `/admin/login`、`/css/**`、`/js/**` 是否严格写在 `/admin/**` 与 `anyRequest()` 之前？
2. **PRG 与原地回显分离检查**：新建作品校验失败是否原地渲染保留输入，成功才 302 重定向防重复提交？
3. **表单上限与下游库对齐**：`ProfileForm` 与 `ProjectForm` 的每一个 `@Size(max=...)` 是否 100% 对齐 [sp_02_bdd.md](./sp_02_bdd.md) 的物理表列宽？

### 阶段完了基準（Exit Criteria / 准出门禁）
- [x] 双路线方式比较、5 个管理画面定义、画面迁移图、线框图、全量表单校验规格、权限与 CSRF 矩阵定稿；
- [x] 正式放行进入下一阶段：[Thymeleaf 详细设计文档（th_03_ddd.md）](./th_03_ddd.md)。
