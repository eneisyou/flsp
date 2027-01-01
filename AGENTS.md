# 仓库常驻协作规范（`AGENTS.md`）

> 本文件供人类协作者与 AI Agent 在本仓库内长期共同遵守。凡是改代码、调配置、写注释、跑检查或动流水线，都以这里的硬规则为准。想看完整架构图、分层目录与学习导览请读 [doc/instruct.md](./doc/instruct.md)；快速本地启动说明请读 [README.md](./README.md)。

---

## 1. 四项目架构与 3 层递归同构 V-Model 拓扑

- **四项目分层 Monorepo（`jaxp`）布局**：仓库根目录保持极简，只放跨项目基础设施与文档；全部源码按真实工程边界收拢进 **4 个独立项目根目录**，去掉模块上的语言前缀（`ja_` / `sp_` / `js_` / `re_` / `py_`），保留架构分层前缀（`lib_` / `svc_` / `app_`）：
  - **`spring/`**（Java 25 + Spring Boot 4.2.0 + Apache Maven 3.10.3，12 子模块）：`pom.xml`（`me.eneisyou.jaxp:jaxp-spring`）+ `mvnw` + `.mvn/` + `lombok.config` + `.dockerignore`；
  - **`react/`**（React 19.3.1 + Vite+ 1.12.0 + npm Workspaces，4 子模块）：`package.json`（`jaxp-react-workspace`）+ `package-lock.json` + `.node-version` + `vite.config.js` + `tsconfig.json` + `playwright.config.js`；
  - **`blend/`**（个人 3D 肖像 Blender `bpy` 工坊 — 方案 P-A 单包独立项目，与 `robot/` 零代码耦合）：`pyproject.toml`（`jaxp-blend`）+ `uv.lock` + `.python-version`（`3.13`）+ `src/blend/` + `assets/{raw,exported}/`；
  - **`robot/`**（MicroDuck 15-DoF 机器人 — 方案 P-A，`uv` 3 模块 Workspace，与 `blend/` 零代码耦合）：`pyproject.toml` + `uv.lock` + `.python-version`（`3.13`）+ `lib_common/`（`robot_common`）、`model/`（`robot_model`）、`duckrl/`（`duckrl`）。
- **3 层递归同构 V 字模型目录规范（仓库根 → 4 项目根 → 子模块，D2 唯一占位符）**：
  - 每一层都统一采用 **`doc/`**（说明文档）+ **`vmodel/{a_rdd,b_bdd,c_ddd,d_put,e_sit,f_uat}`**（6 个阶段统一仅保留 `doc/.gitkeep` 作为唯一空目录占位符），业务源码统一放各自 **`src/`**（严禁放 `src/test/`、`tests/`、`e2e/` 或 `coverage/`）。
  - 跨项目根 **`vmodel/`** 留空待跨项目产物；各项目根 **`vmodel/d_put/`** 收拢自身门禁工具：`spring/vmodel/d_put/spotbugs/exclude.xml`、`react/vmodel/d_put/{vitest/setup.js,typescript/tsconfig.base.json}`（Playwright 报告收敛至 `react/vmodel/e_sit/{playwright-report,test-results}`）、`blend/vmodel/d_put/pytest/check_coverage.py`、`robot/vmodel/d_put/pytest/check_coverage.py`。
- **全仓统一 `.yml` 后缀**：所有 YAML 配置文件一律使用 `.yml` 后缀，全仓禁止出现 `.yaml` 文件。
- **后端 `spring/` 12 个 Maven 子模块（`groupId = me.eneisyou.jaxp`，Java 根包 `me.eneisyou.jaxp.<目录名>`）**：
  - **单个根 `spring/pom.xml`（聚合 + 父工程双职责，配套 Maven Wrapper `3.3.4` 与 `.mvn/jvm.config`）**：
    - 继承 `spring-boot-starter-parent:4.2.0`，集中锁定版本号（`<properties>` + `<dependencyManagement>`）；
    - `maven-enforcer-plugin`：强制 JDK ≥ 25、Maven ≥ 3.10.0，并用 `bannedDependencies` 硬拦截架构越界（`lib_common` 禁 Spring、MyBatis 模块禁 JPA、JPA 模块禁 MyBatis、管理台禁 WebJars）；
    - `maven-compiler-plugin`：`<release>25</release>`、`<parameters>true</parameters>` 与 Lombok 注解处理器；
    - `spotless-maven-plugin` + `spotbugs-maven-plugin`（SpotBugs `4.10.5`）+ `maven-javadoc-plugin`；
    - `maven-surefire-plugin`（`vmodel/d_put/java/**/*Test.java`）+ `maven-failsafe-plugin`（`vmodel/e_sit/java/**/*IT.java`，显式 `classesDirectory` 避开 Fat JAR 冲突）+ `build-helper-maven-plugin`；
    - `jacoco-maven-plugin`：各模块独立报告 + 日本 SIer **C0 (`LINE`) ≥ 80% & C1 (`BRANCH`) ≥ 70%** 双门禁（`lib_common` 示范性 **90% / 80%**，两个零逻辑总装入口豁免）；
    - 根目录辅助插件（`<inherited>false</inherited>`）：`docker-maven-plugin`（`cd spring && ./mvnw -N docker:start|stop` 启停 PlantUML 18080 容器）与 `exec-maven-plugin`（`cd spring && ./mvnw -N exec:java` 纯 Java 安装 Playwright Chromium，Linux CI 加 `-Pplaywright-with-deps`）。
  - **2 个公共底座库**：
    - `spring/lib_common`：纯 Java 25 契约库（零 Spring 依赖），含 `ResumeModuleApi`、`VisitorModuleApi`、DTO、`ApiResponse`、`ResumeUpdatedLocalEvent` 与 `CloudEventEnvelope`；
    - `spring/lib_config`：Spring Boot 4 自动装配基座（`JaxpConfigProperties` 前缀 `me.eneisyou.jaxp.config`、`JaxpConfigRuntimeHints`、CORS、`GlobalExceptionHandler`、`@AuditLog`、双云 CloudEvents 发布器与令牌守卫、按需开启的 `@Order(1)` `MonolithApiSecurityAutoConfiguration`）。
  - **8 个 `svc_*` 业务域实现库**（普通 JAR，各自独立单测和集成测试，绝不单独打 Fat JAR 或镜像）：
    - 简历域：`spring/svc_resume_mybatis` / `spring/svc_resume_jpa`
    - 访客域：`spring/svc_visitor_mybatis` / `spring/svc_visitor_jpa`
    - 数字分身域：`spring/svc_twin_vt` / `spring/svc_twin_r4j`
    - 管理后台 SSR 域：`spring/svc_admin_vendor` / `spring/svc_admin_vanilla`
  - **2 个静态可执行模块化单体入口（真正打 OCI 镜像上线）**：
    - `spring/app_mybatis`（主类 `JaxpMybatisApplication`）：装配 `svc_resume_mybatis + svc_visitor_mybatis + svc_twin_vt + svc_admin_vendor` → 镜像 **`jaxp-mybatis`** → **GCP Cloud Run**（同名服务）；
    - `spring/app_jpa`（主类 `JaxpJpaApplication`）：装配 `svc_resume_jpa + svc_visitor_jpa + svc_twin_r4j + svc_admin_vanilla` → 镜像 **`jaxp-jpa`** → **阿里云 FC 3.0**（同名函数）。
- **模块间通信与云托管红线**：
  - 同一单体进程内同步调用一律走 Java 接口直调（`ResumeModuleApi` / `VisitorModuleApi`），严禁回环 HTTP。
  - 业务表共享一台 PostgreSQL 17 实例，按域拆独立 Schema（`resume.t_*`、`visitor.t_*`、`twin` 保留），严禁跨 Schema `JOIN`。
  - 生产直连托管 PostgreSQL 17 与托管 Redis（前缀 `jaxp:cache:` / `twin:session:` / `jaxp:session`），绝不在 Serverless 生产自建数据库容器。仅慢外部通知事件 `me.eneisyou.visitor.invite.created` 走 HTTP Push 回调（`/internal/events/visitor-invite`）。
  - `@ConfigurationProperties` 前缀与自定义配置键（`me.eneisyou.jaxp.{config,visitor,twin,admin}.*`）**严禁出现下划线 `_`**，一律使用 kebab-case。
- **前端 `react/` 4 个 Vite+ / npm Workspaces 子模块（纯 `.js`/`.jsx` + JSDoc + TypeScript 7.1.2 `checkJs`）**：
  - **禁止编写 `.ts` / `.tsx` 源码文件**；全仓统一纯 `.js`/`.jsx` + JSDoc，由 `react/tsconfig.json` 执行严格静态类型检查。
  - `react/lib_common`（`@eneisyou/jaxp-lib-common`）：纯 JS Data（`JaxpApiClient`、DTO、`demoResumeData`、3 仓储）+ Domain（5 用例），禁引入 React/路由/状态库；门禁 **C0 ≥ 90% / C1 ≥ 80%**；
  - `react/lib_ui`（`@eneisyou/jaxp-lib-ui`）：纯展示 React UI 与 3D 舞台（`tokens.css` `--jaxp-*`、`jaxpTheme.js`、`jaxpTestIds.js`），禁引入路由/状态库；门禁 **C0 ≥ 80% / C1 ≥ 70%**；
  - `react/app_zustand`（`@eneisyou/jaxp-app-zustand`）：React Router v8 + TanStack Query v5 + Zustand v5（配对 GCP / `jaxp-mybatis`），禁混入 RTK；
  - `react/app_rtk`（`@eneisyou/jaxp-app-rtk`）：React Router v8 + Redux Toolkit v2 + RTK Query（配对阿里云 / `jaxp-jpa`），禁混入 TanStack Query/Zustand。
  - 两套客户端统一读取 `VITE_API_BASE_URL`（本地默认 `http://localhost:8080`）。
- **VS Code 多根工作区（方案 `W1-b` 零重复隔离）**：因 `blend/.venv` 与 `robot/.venv` 独立并存，日常**必须**用 VS Code 直接打开根目录 **`jaxp.code-workspace`**（同时挂载 `.`、`spring`、`react`、`blend`、`robot` 5 个根）。全部窗口级配置与默认 `"python.testing.pytestEnabled": false` 唯一放在 `jaxp.code-workspace`；根 `.vscode/settings.json` 仅保留第 1 个根 `.` 的 `files.exclude` / `search.exclude`（隐藏 4 个子目录防文件树与全局搜索双份）；`blend/.vscode/settings.json` 与 `robot/.vscode/settings.json` 各自保留 4 条 resource 级 Python 隔离配置（`pytestEnabled: true` 覆写全局默认）；不设 `react/.vscode/settings.json`。

---

## 2. 双分支三流水线与测试质量门禁

- **双常驻分支 × 三对称流水线（`dev → PR main`，`dev` 长期复用）**：
  - **`put.yml`**（`dev` push / PR）：0 Docker 容器极速纯 PUT（`spring-put-ut-aot`、`react-put-ut`、`blend-put-ut`、`robot-put-ut`、`terraform-validate`）→ **`PUT Gate`**；
  - **`sit.yml`**（`dev → main` PR）：完整 SIT（ITa + ITb + 双并行真容器 E2E：`jaxp-mybatis` 配 `svc_admin_vendor`/`app_zustand`，`jaxp-jpa` 配 `svc_admin_vanilla`/`app_rtk`）→ 全绿后仅推送 `:tree-<12>` & `:sha-<7>` 至 GHCR → **`SIT Gate`**；
  - **`uat.yml`**（PR Merge 合入 `main`，零镜像构建）：原子预检 GHCR `:tree-<12>` → 补挂 `:sha-<main7>` → 双云 1:1 部署 + UAT-0 探活 + 失败自动秒切旧版（仅正常 `push: [main]` 失败清理坏镜像）→ 前端三档 `Cache-Control` 同步 GCS/OSS → 全绿后推进 `:latest` → **`UAT Gate`**。
- **镜像构建边界**：容器镜像只由 `sit.yml` 构建推送（默认 `spring-boot:build-image-no-fork` 精简 JVM 25 OCI；备选手动脚本 `docker/Dockerfile.{jvm,native}`，构建上下文固定为 `spring`）。**严禁在本地执行任何容器镜像推送**。
- **本地离线验证与品质门禁（改动对应项目后必须跑通）**：
  - **Spring**：`cd spring && ./mvnw test spotless:check spotbugs:check javadoc:javadoc --batch-mode --no-transfer-progress` 与双总装 `-Paot` 预检 `cd spring && ./mvnw -pl app_mybatis,app_jpa -am prepare-package -Paot -DskipTests -Djacoco.skip=true -Dspotbugs.skip=true -Dspotless.check.skip=true --batch-mode --no-transfer-progress`
  - **临时容器边界**：`docker compose up -d`（网络 `jaxp-net`）+ `cd spring && ./mvnw -pl app_mybatis -am test-compile spring-boot:run -DskipTests`。**严禁删除 `docker/postgres/init-schemas.sql`**。
  - **React**：`cd react && vp check && npm run typecheck && npm run test:coverage && npm run build`
  - **Blend**：`cd blend && uv run --no-sync ruff format --check src vmodel && uv run --no-sync ruff check src vmodel && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`（C0 ≥ 80% / C1 ≥ 70%）
  - **Robot**：`cd robot && uv run --no-sync ruff format --check lib_common model duckrl vmodel/d_put/pytest && uv run --no-sync ruff check lib_common model duckrl vmodel/d_put/pytest && uv run --no-sync python vmodel/d_put/pytest/check_coverage.py`（`lib_common` 90%/80%，其余 80%/70%）
  - **IaC（Terraform）**：`terraform fmt -check -recursive -diff infra/`，并在 `infra/gcp` 与 `infra/aliyun` 执行 `terraform init -backend=false && terraform validate`（完成后**立即清理 `.terraform/` 与 `.terraform.lock.hcl`**）。

---

## 3. 代码注释与设计文档规范

- **文档注释统一 `/** ... */`**：Java 25 与 JS/JSX 统一使用标准 `/** ... */`（严禁写 `///`）；Java 内转义 HTML 特殊字符并使用 `{@code ...}` / `{@link ...}`；空白行尾严禁留空格。
- **普通注释风格（优先 `#`）**：Terraform（`infra/**/*.tf` / `*.tfvars.example`）、YAML（`.yml`）、`.properties`、Dockerfile、`.gitignore` 统一用 `#`（`infra/` 严禁 `//`）；Python 用 `#` 与 `"""..."""`；Java / JS / JSX / JSONC 用 `//`；CSS 用 `/* ... */`；Thymeleaf 局部碎片用 `<!--/* ... */-->`；`package.json` 与 `.node-version` 严禁写任何注释。
- **源码内嵌 PlantUML 图**：统一包裹在无行前缀的普通块注释 `/* ... */` 中（绝不用 `/**`）。
- **14 类标准标签与双书名号徽标**：遵循 [doc/instruct.md](./doc/instruct.md) 定义的 11 类源码标签与 3 类工程文档标签；规则级别一律写双书名号 **`《框架强制》`、`《工程规范》`、`《架构取舍》`**。
- **逐行目的说明、全参数注释、注解三段式解释与真实相对路径**：以真实代码为唯一事实来源；跨文件关联用「仓库根目录相对路径 + 类/方法/配置键」（不写易失效的硬编码行号），且路径必须真实存在；全文用通俗无隐喻中文大白话。

---

## 4. Git 操作与保留模板规范

- 除非用户明确要求，**严禁自行执行 `git commit` 或 `git push`**。
- 完整保留 `spring/pom.xml`（`<distributionManagement>`、`<repositories>`）与 `react/vite.config.js` 中已注释掉的 GitHub Packages 独立制品分发参考模板，勿擅自删除。
