# 仓库常驻协作规范（`AGENTS.md`）

> 本文件供人类协作者与 AI Agent 在本仓库内长期共同遵守。凡是改代码、调配置、写注释、跑检查或动流水线，都以这里的硬规则为准。想看完整架构图、分层目录与学习导览请读 [doc/instruct.md](./doc/instruct.md)；快速本地启动说明请读 [README.md](./README.md)。

---

## 1. 架构与 19 模块拓扑

- **扁平モノレポ（Monorepo）布局**：全仓 **19 个子模块（12 后端 + 4 前端 + 3 Python）**全部直接平铺在仓库根目录，不套 `backend/`、`frontend/`、`python/` 中间层目录；后端通过根 `pom.xml` + `.mvn/` 统一纳管，前端通过根 `package.json` + `vite.config.js` + `tsconfig.json` + `.node-version` 统一纳管，Python 通过根 `pyproject.toml` + `uv.lock` + `.python-version` 统一纳管。
- **全仓递归同构 V 字模型目录规范（仓库根 + 19 子模块 100% 同构 + D2）**：每个子模块根目录下统一仅保留 **`doc/`**（模块额外文档）、**`src/`**（仅纯生产业务源码）与 **`vmodel/{a_rdd,b_bdd,c_ddd,d_put,e_sit,f_uat}`**（使用 `a_`〜`f_` 字母前缀保证 VS Code 按 V 字顺序排列且兼容 Python 标识符规则；6 个阶段全部统一保留 `doc/.gitkeep` 作为唯一空目录占位符，不在阶段根目录重复放 `.gitkeep`）。仓库根目录 **`doc/`** 仅放额外说明文档（`instruct.md`、`vision.md`、`design/`），**根目录 `vmodel/`** 与子模块同构，统管跨模块 6 阶段产物与质量门禁配置（`vmodel/d_put/spotbugs/exclude.xml`、`vmodel/d_put/vitest/setup.js`、`vmodel/d_put/typescript/tsconfig.base.json`、`vmodel/d_put/pytest/check_coverage.py` 以及 Playwright 报告输出目录 `vmodel/e_sit/{playwright-report,test-results}`）；**严禁在根目录散放 `e2e/` 或 `coverage/`**。
- **全仓统一 `.yml` 后缀**：所有 YAML 配置文件（Liquibase、Spring Boot、GitHub Actions、`docker-compose.yml` 等）一律使用 `.yml` 后缀，全仓禁止出现 `.yaml` 文件。
- **后端 12 个 Maven 子模块（日本 SIer 主流モジュラーモノリス / 双静态模块化单体，Java 25 + Spring Boot 4.2.0 + Apache Maven 3.10.3）**：
  - **单个根 `pom.xml`（聚合 + 父工程双职责，配套 Maven Wrapper `3.3.4` `only-script` 与 `.mvn/jvm.config`）**：
    - 继承 `spring-boot-starter-parent:4.2.0`，集中锁定全部版本号（`<properties>` + `<dependencyManagement>`）；
    - `maven-enforcer-plugin`：强制 JDK ≥ 25、Maven ≥ 3.10.0，并用 `bannedDependencies` 硬拦截架构越界（`ja_lib_common` 禁 Spring、MyBatis 模块禁 JPA、JPA 模块禁 MyBatis、管理台禁 WebJars）；
    - `maven-compiler-plugin`：锁定 `<release>25</release>`、`<parameters>true</parameters>` 与 Lombok 注解处理器路径；
    - `spotless-maven-plugin` + `spotbugs-maven-plugin`（SpotBugs `4.10.5` 支持 Java 25）：格式与生产字节码缺陷检查；
    - `maven-surefire-plugin`（零 Docker `vmodel/d_put/java/**/*Test.java`）+ `maven-failsafe-plugin`（真容器/浏览器 `vmodel/e_sit/java/**/*IT.java`，显式指定 `classesDirectory` 避开 Fat JAR 冲突），并通过 `build-helper-maven-plugin` 注册 `vmodel/e_sit/java` 与 `vmodel/f_uat/java` 为标准测试源码根（彻底移出 `src/test/`）；
    - `jacoco-maven-plugin`：各模块独立报告 + 日本 SIer **C0 (`LINE`) ≥ 80% & C1 (`BRANCH`) ≥ 70%** 双门禁（`ja_lib_common` 示范性 **90% / 80%**，两个零逻辑总装入口豁免卡点）；
    - `maven-javadoc-plugin`：校验传统标准 HTML Javadoc `/** ... */` 文档注释；
    - 根目录专属辅助插件（`<inherited>false</inherited>`）：`io.fabric8:docker-maven-plugin`（`./mvnw -N docker:start` / `docker:stop` 一键启停 PlantUML 18080 容器）与 `org.codehaus.mojo:exec-maven-plugin`（`./mvnw -N exec:java` 纯 Java 安装 Playwright Chromium，Linux CI 加 `-Pplaywright-with-deps`）。
  - **2 个公共底座库**：
    - `ja_lib_common`：纯 Java 25 公共契约库（**零 Spring 依赖**），放跨模块直调接口 `ResumeModuleApi` / `VisitorModuleApi`、不可变 DTO、`ApiResponse`、`ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope`；
    - `sp_lib_config`：Spring Boot 4 自动装配基座（CORS、`GlobalExceptionHandler`、`@AuditLog` 审计切面、双云 CloudEvents HTTP Push 发布器与令牌守卫、GraalVM AOT 白名单，以及按需开启的 `@Order(1)` `MonolithApiSecurityAutoConfiguration`）。
  - **8 个 `sp_svc_*` 业务域实现库**（均产出普通 JAR，各自独立跑単体テスト和結合テスト，**绝不单独产出 Fat JAR 或 Docker 镜像**）：
    - 简历域：`sp_svc_resume_mybatis` / `sp_svc_resume_jpa`
    - 访客域：`sp_svc_visitor_mybatis` / `sp_svc_visitor_jpa`
    - 数字分身域：`sp_svc_twin_vt` / `sp_svc_twin_r4j`
    - 管理后台 SSR 域：`sp_svc_admin_vendor` / `sp_svc_admin_vanilla`
  - **2 个静态可执行模块化单体入口（真正打 OCI 镜像并上线）**：
    - `sp_app_flsp_mybatis`（主类 `FlspMybatisApplication`）：固定装配 `resume_mybatis + visitor_mybatis + twin_vt + admin_vendor` → 产出无状态镜像 **`sp-app-flsp-mybatis`** → 部署 **GCP Cloud Run**（服务名同名）；
    - `sp_app_flsp_jpa`（主类 `FlspJpaApplication`）：固定装配 `resume_jpa + visitor_jpa + twin_r4j + admin_vanilla` → 产出无状态镜像 **`sp-app-flsp-jpa`** → 部署 **阿里云 FC 3.0**（函数名同名）。
- **模块间通信与云托管基础设施红线**：
  - 同一单体进程内的跨模块同步调用**一律走 Java 接口直调**（`ResumeModuleApi` / `VisitorModuleApi`），严禁自己调自己走回环 HTTP。
  - 全部业务表共享同一台 PostgreSQL 17 实例，按业务域拆成独立 Schema（`resume.t_*`、`visitor.t_*`、`twin` 保留 Schema），**严禁跨 Schema 直接 `JOIN`**。
  - 生产环境直连双云 **マネージドサービス（托管 PostgreSQL 17 与托管 Redis）**，绝不在 Serverless 生产环境里自建数据库容器；Redis 统一承担简历缓存、AI 数字分身会话和 Spring Session 管理台登录态共享。仅慢外部通知事件 `me.eneisyou.visitor.invite.created` 保留 GCP Pub/Sub / 阿里云 EventBridge 的 HTTP Push 回调（`/internal/events/visitor-invite`）。
- **前端 4 个 Vite+ / npm Workspaces 子模块（Vite+ `1.12.0` + Node `26.15.1` LTS + `npm@11.21.3` + React `19.3.1` + 纯 `.js`/`.jsx` + JSDoc + TypeScript `7.1.2` `checkJs`）**：
  - **禁止编写 `.ts` / `.tsx` 源码文件**：全仓前端统一使用纯 `.js`/`.jsx` 搭配标准 JSDoc（`/** ... */`），并由 `tsconfig.json`（`allowJs`、`checkJs`、`strict`、`noEmit`）通过 `npm run typecheck` 执行严格静态类型检查。
  - **4 层清晰架构与 Oxlint `no-restricted-imports` 硬拦截**：
    - `js_lib_common`（`@eneisyou/js-lib-common`）：第 1 层 Data（原生 `fetch` `FlspApiClient`、11 个 JSDoc DTO、`demoResumeData`、3 大仓储）+ 第 2 层 Domain（5 个纯业务用例），严禁引入 React / 路由 / 状态管理库；覆盖率门禁 **C0 ≥ 90% / C1 ≥ 80%**；
    - `re_lib_ui`（`@eneisyou/re-lib-ui`）：第 3 层 UI（CSS Modules + `tokens.css`、单轴 3D 滚轮控制器、7 层 `<canvas>` 2.5D 舞台与 `.webp` 序列帧渲染器、悬浮胶囊导航栏、Stage 2 时间线、6 个纯展示视图与 `flspTestIds.js`），严禁引入路由或全局状态管理库；覆盖率门禁 **C0 ≥ 80% / C1 ≥ 70%**；
    - `re_app_client_zustand`（`@eneisyou/re-app-client-zustand`）：第 4 层 Application · 路线 A — React Router v8 + **TanStack Query v5 + Zustand v5**（配对 **GCP / `sp_app_flsp_mybatis`**），严禁混入 Redux Toolkit；
    - `re_app_client_rtk`（`@eneisyou/re-app-client-rtk`）：第 4 层 Application · 路线 B — React Router v8 + **Redux Toolkit v2 + RTK Query**（配对 **阿里云 / `sp_app_flsp_jpa`**），严禁混入 TanStack Query 或 Zustand。
  - 两套客户端统一只认 1 个后端入口环境变量 `VITE_API_BASE_URL`（本地默认 `http://localhost:8080`，生产由 `uat.yml` 分别注入 Cloud Run / FC 3.0 入口）。
  - 测试统一采用 Vite+ 内置 **Vitest `5.1.2` + `@vitest/coverage-v8`** 执行各模块 `vmodel/d_put/` 单元测试并经 `npm run test:coverage --workspaces` 产出独立 `<module>/vmodel/d_put/coverage/` 强制卡点 C0/C1，以及 **`@playwright/test`** 执行各客户端自己的 `vmodel/e_sit/portfolio.e2e.spec.js`（全栈 SIT）与 `vmodel/f_uat/smoke.uat.spec.js`（只读 UAT 冒烟），不使用 Jest 或 `vitest-native`。
- **Python 3 个 `uv` Workspace 子项目（Python 3.13 + `pyproject.toml`）**：
  - `py_lib_common`（纯 Python 共享底座：15-DoF MicroDuck 规格、3D 数学与跨环境路径解析，`web_avatar_frames_dir` 指向 `re_app_client_zustand/public/assets/frames`）、`py_model_blend`（本机 macOS Metal GPU Blender `bpy` 3D 资产工厂：个人肖像 96 帧 `.webp` 渲染 + MicroDuck MJCF 导出）、`py_algo_duckrl`（MuJoCo + `rsl_rl` 强化学习、ONNX/`weights.bin` 导出与 Google Colab CLI 远端训练）。

---

## 2. 双分支三流水线与测试质量门禁

- **双常驻分支 × 三对称流水线（`dev → PR main`，`dev` 长期复用）**：
  - **`put.yml`**（`dev` 分支 push / PR）：**0 Docker 容器**极速纯 PUT（19 模块静态检查 + 单测 + 覆盖率 + 双总装 AOT + 前端 Vite+ 检查/TS7/Vitest/构建预检 + Terraform 语法）→ 汇总产出 **`PUT Gate`**；
  - **`sit.yml`**（`dev → main` PR，合并前触发）：**完整 SIT**（ITa + ITb + 双并行真容器 E2E：`mybatis` 配 `vendor`/`re_app_client_zustand`，`jpa` 配 `vanilla`/`re_app_client_rtk`）→ 全绿后**仅推送 2 个单体启动镜像**（`:tree-<12>` & `:sha-<7>`，绝不推 `postgres`/`redis` 等测试辅助镜像、绝不动 `:latest`）至 GHCR → 汇总产出 **`SIT Gate`**；
  - **`uat.yml`**（PR Merge 合入 `main` 触发，**零镜像构建**）：原子预检 GHCR `:tree-<12>`（缺则立刻报错退出）→ 补挂 `:sha-<main7>` → 双云 1:1 部署 + UAT-0 线上探活 → 探活失败自动秒切旧版/占位镜像，且**仅在正常 `push: [main]` 发版失败时清理 GAR/ACR/GHCR 坏镜像**（`workflow_dispatch` 手动回滚或前进测试绝不删任何已上传镜像）→ 前端按 Vite 三档 `Cache-Control`（`dist/assets/*` 1y immutable / 其他静态 30d / `dist/index.html` no-cache）同步至 GCS/OSS → 全绿后推进 `:latest` 并汇总产出 **`UAT Gate`**；版本 Release 由站主纯手工在 GitHub 网页按需发布。
- **镜像构建边界**：容器镜像只由 `sit.yml` 构建并推送（默认 `spring-boot:build-image` 产出精简 JVM 25 OCI 镜像，GraalVM Native Image 靠 `-Pnative` 按需开启；备选手动脚本为 `docker/Dockerfile.jvm` 与 `docker/Dockerfile.native`）。**严禁在本地执行任何容器镜像推送**。
- **本地离线验证与品質ゲート（改动对应技术栈后必须跑通）**：
  - **后端 12 模块 PUT 检查**：`./mvnw test spotless:check spotbugs:check javadoc:javadoc --batch-mode --no-transfer-progress` 与双总装 AOT 预检 `./mvnw -pl sp_app_flsp_mybatis,sp_app_flsp_jpa -am prepare-package -Paot -DskipTests -Djacoco.skip=true -Dspotbugs.skip=true -Dspotless.check.skip=true --batch-mode --no-transfer-progress`
  - **后端临时容器边界**：临时 PostgreSQL 17 与 Redis 7 容器仅用于結合テスト（Testcontainers `./mvnw verify -DskipUTs=true`）、`sit.yml` 真容器 E2E（复用 `docker-compose.yml` + `flsp-net`）或按需本地预览（`docker compose up -d` + `./mvnw -pl sp_app_flsp_mybatis -am test-compile spring-boot:run -DskipTests`）。**严禁删除 `docker/postgres/init-schemas.sql`**（`sit.yml` 与 `docker-compose.yml` 共同依赖它初始化 `resume` / `visitor` / `twin` 三个 Schema）。
  - **前端 4 模块 PUT 检查**：`vp check`（Oxfmt + Oxlint + 架构禁令）、`npm run typecheck`（TypeScript 7 `checkJs`）、`npm run test:coverage`（Vitest 5 + V8 覆盖率）、`npm run build`（两套 React 生产构建预检）。
  - **Python 3 包检查**：`uv run --no-sync ruff format --check py_lib_common py_model_blend py_algo_duckrl vmodel/d_put/pytest`、`uv run --no-sync ruff check py_lib_common py_model_blend py_algo_duckrl vmodel/d_put/pytest`、`uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`（逐包产出 `<pkg>/vmodel/d_put/coverage/` 并独立卡点 C0/C1：`py_lib_common` 90%/80%，其余两包纯 CPU 核心域 80%/70%）。
  - **IaC（Terraform）检查**：`terraform fmt -check -recursive -diff infra/`，并在 `infra/gcp` 与 `infra/aliyun` 执行 `terraform init -backend=false && terraform validate`（校验完成后**立即清理 `.terraform/` 与 `.terraform.lock.hcl`，切勿遗留未跟踪文件**）。

---

## 3. 代码注释与设计文档规范

- **统一使用传统 `/** ... */` 文档注释（支持该语法的语言）**：
  - **Java 25** 与 **JS/JSX**（含前端 4 模块与后端管理台 `static/js/*.js`）统一使用标准 **`/** ... */`** 文档注释（严禁再写 `///` 文档注释）；Java 内需正确转义 HTML 特殊字符并使用 `{@code ...}` / `{@link ...}`；空白行尾严禁留空格（配合 Spotless / Oxfmt）。
- **按语言统一的普通注释风格（优先 `#`）**：
  - **Terraform（`infra/**/*.tf` / `*.tfvars.example`）、YAML（`.yml`）、`.properties`、Dockerfile、`.gitignore`** 统一使用 **`#`** 注释（`infra/` 下严禁出现 `//` 普通注释）；
  - **Python** 使用 **`#`** 行注释与 **`"""..."""`** 文档字符串（`pyproject.toml` 已忽略 `RUF001~003` 以兼容中文全角标点）；
  - **Java、JS/JSX** 行内普通说明使用 **`//`**；
  - **JSONC（`tsconfig*.json`、`.vscode/settings.json`）** 使用 **`//`**；
  - **CSS** 用 **`/* ... */`**；**Thymeleaf** 局部碎片用 **`<!--/* ... */-->`**；
  - **严格禁注释文件**：`package.json` 与 `.node-version` 严禁写任何注释。
- **源码内嵌 PlantUML 图**：在 Java / JS / JSX 里画 `@startuml ... @enduml` 时，统一包裹在**无行前缀的普通块注释 `/* ... */`** 中（绝不能用 `/**`），防止 VS Code PlantUML 插件或 Javadoc 把图表当文档语法报错。
- **14 类标准标签与双书名号徽标**：源码注释遵循 [doc/instruct.md](./doc/instruct.md#11-14-个中文和日企标准标签汇总) 定义的 11 类源码标签（`【文件定位】`、`【分区】`、`【注解】`、`【组件】`/`【Widget】`、`【作用与原理】`、`【规则级别】`、`【依赖来源】`、`【调用链路】`、`【数据流向】`、`【对比学习】`、`【避坑提醒】`），`doc/design/`（6 篇通用日本 SIer 瀑布工程文档 `01_rdd.md` 〜 `06_uat.md`）额外使用 3 类工程文档标签；规则级别一律写双书名号 **`《框架强制》`、`《工程规范》`、`《架构取舍》`**。
- **以真实代码为唯一事实来源（严禁脚本批量生成或机械替换）**：
  - 写或改注释前必须先按模块通读上下游代码与跨文件引用关系；发现过时、不准确或与现行架构矛盾的旧注释时，以实际业务代码和配置逻辑为准逐条纠正。
- **逐行目的说明、全参数注释与注解三段式解释**：
  - 关键语句、配置项以及**每一个函数、方法、构造器、记录类的全部参数**都必须写明「代表什么含义、来自哪个上游文件或调用方、起什么作用」，禁止省略成分、掐头去尾或模棱两可。
  - 对 Java 注解、JSDoc 标签与 Python 装饰器，写清实际效果、等效替代写法及本项目选择原因。
- **多对多可跳转路径与无隐喻大白话**：
  - 跨文件关联统一使用「仓库根目录相对路径 + 类/方法/配置键」标注（支持多对多引用，不写易随编辑失效的硬编码行号），并确保所引用路径在磁盘真实存在。
  - 全文使用通俗、完整、无歧义的中文大白话说明（保留日企现场/官方专有名词），**不使用比喻或拟人说法**；纯注释改动完成后必须确认未误改任何运行逻辑并跑通对应质量门禁。

---

## 4. Git 操作与保留模板规范

- 除非用户明确要求，**严禁自行执行 `git commit` 或 `git push`**。
- 完整保留根 `pom.xml`（`<distributionManagement>`、`<repositories>`）与根 `vite.config.js` 中已注释掉的 GitHub Packages 独立制品分发参考模板，勿擅自删除。
