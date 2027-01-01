# `jaxp` — 个人动态 3D 简历网站四项目 Monorepo

`jaxp` 是一个**个人动态 3D 交互简历网站**与 **MicroDuck 双足机器人**的完整工程仓库，采用**四项目根目录 + 3 层递归同构 V-Model**结构：

- **`spring/`**：Java 25 + Spring Boot 4.2.0 + Maven 3.10.3（12 子模块，双静态模块化单体 `jaxp-mybatis` / `jaxp-jpa` + SSR 管理后台 + Spring AI 2.0 数字分身）
- **`react/`**：React 19.3.1 + Vite+ 1.12.0 + 纯 `.js`/`.jsx` + JSDoc + TypeScript 7 `checkJs`（4 子模块，双状态管理路线 `app_zustand` / `app_rtk`）
- **`blend/`**：Python 3.13 + Blender `bpy` 个人 3D 肖像自动化精修与 96 帧 `.webp` 序列帧渲染工坊（独立单包，零机器人依赖）
- **`robot/`**：Python 3.13 + `uv` 3 模块工作区（MicroDuck 15-DoF 规格、MJCF 模型编译与 MuJoCo + `rsl_rl` 强化学习训练）

完整架构图、模块对照表与学习导览见 [doc/instruct.md](./doc/instruct.md)；协作硬规范见 [AGENTS.md](./AGENTS.md)。

---

## 运行前准备

| 运行场景 | 所需工具与版本 |
| :--- | :--- |
| **仅预览 3D 简历前端** | Vite+ `1.12.0`（托管 Node `26.15.1` LTS 与 `npm@11.21.3`） |
| **本地完整全栈启动** | JDK `25`（Oracle GraalVM / Temurin） + Docker Desktop 或 Colima |
| **3D 肖像渲染与机器人仿真** | Python `3.13` + `uv`（Blender `bpy` 渲染推荐 Apple Silicon macOS） |
| **可选工具** | Terraform `1.9+`、GitHub CLI `gh`、VS Code（**必须**打开根目录 `jaxp.code-workspace`） |

---

## 快速启动指南

### 方式 1：只预览 3D 简历前端（无需 Docker 与后端，30 秒启动）

```bash
cd react
vp install            # 安装 4 个 npm Workspace 前端模块依赖
npm run dev:zustand   # 监听 http://localhost:5173（TanStack Query + Zustand）
# 或切换为 Redux Toolkit + RTK Query 对照客户端：
npm run dev:rtk       # 监听 http://localhost:5174（Redux Toolkit + RTK Query）
```

常用前端质量门禁命令（在 `react/` 目录执行）：

```bash
vp check               # Oxfmt 格式校验 + Oxlint React/JSDoc 与架构禁令检查
npm run typecheck      # TypeScript 7.1 严格检查纯 JS/JSX 中的 JSDoc 类型
npm run test:coverage  # 逐工作区 Vitest 5 单测 + 独立 C0/C1 覆盖率门禁
npm run build          # 生产构建两套 React 静态产物（dist/）
npm run e2e:zustand    # 路线 A 全栈真 Chromium E2E（后端需在 8080）
npm run e2e:rtk        # 路线 B 全栈真 Chromium E2E（后端需在 8080）
npm run uat:zustand    # 路线 A 只读 UAT 冒烟
npm run uat:rtk        # 路线 B 只读 UAT 冒烟
```

### 方式 2：本地完整全栈运行（PG 17 + Redis 7 + Spring 单体 + React）

```bash
# 1. 在仓库根目录启动临时 PostgreSQL 17（初始化 resume/visitor/twin Schema）与 Redis 7
docker compose up -d

# 2. 在 spring/ 启动一套模块化单体后端（默认监听 8080，自动 Liquibase 建表并导入演示数据）
cd spring && ./mvnw -pl app_mybatis -am test-compile spring-boot:run -DskipTests
# 可选：同时启动 JPA 对照单体到 8081 端口：
# cd spring && PORT=8081 ./mvnw -pl app_jpa -am test-compile spring-boot:run -DskipTests

# 3. 另开终端启动 React 前台
cd react && vp install && npm run dev:zustand
```

| 服务入口 | 本地地址 | 说明 |
| :--- | :--- | :--- |
| **3D 简历展示站（Zustand）** | `http://localhost:5173` | 默认连接 `http://localhost:8080` |
| **3D 简历展示站（RTK）** | `http://localhost:5174` | 与 Zustand 版 100% 等价的状态管理对照组 |
| **管理后台（SSR）** | `http://localhost:8080/admin` | 本地默认开发账号：`admin` / `admin2026` |
| **在线 API 文档** | `http://localhost:8080/swagger-ui.html` | Swagger UI 接口调试 |
| **健康检查探针** | `http://localhost:8080/actuator/health` | 应用、PostgreSQL 与 Redis 健康状态 |

单体只读 UAT-0 探活脚本：`./spring/app_mybatis/vmodel/f_uat/uat0-probe.sh http://127.0.0.1:8080` 与 `./spring/app_jpa/vmodel/f_uat/uat0-probe.sh http://127.0.0.1:8080`。

### 方式 3：运行 `blend/` 个人 3D 肖像与 `robot/` 机器人仿真

```bash
# 个人 3D 肖像渲染工坊（与 robot/ 完全解耦）
cd blend && uv sync --extra blender
uv run jaxp-blend avatar --frames 96 --samples 32

# MicroDuck 15-DoF 机器人工作区
cd robot && uv sync --all-packages --extra blender --extra train
uv run robot-model microduck && uv run duckrl check-model
```

### 可选：启动本地 PlantUML 服务器预览架构图

```bash
# macOS + Colima 需先 export DOCKER_HOST="unix://${HOME}/.colima/default/docker.sock"
cd spring && ./mvnw -N docker:start   # 启动 http://localhost:18080
cd spring && ./mvnw -N docker:stop    # 停止并清理容器
```

---

## 仓库目录结构速览

```text
jaxp/
├── .github/workflows/{put,sit,uat}.yml   # 双分支三对称 CI/CD 流水线
├── .vscode/settings.json                 # W1-b：第 1 个根排重配置（隐藏 4 个子根避免树/搜索双份）
├── jaxp.code-workspace                   # VS Code 5 根多工作区（窗口配置唯一来源，双 .venv 隔离）
├── doc/                                  # 跨项目说明文档（instruct.md / vision.md / design/）
├── vmodel/{a_rdd..f_uat}/doc/.gitkeep    # 第 0 层：跨项目 V-Model 产物骨架
├── docker/ & docker-compose.yml          # Dockerfile.{jvm,native} + PG 17 / Redis 7（jaxp-net）
├── infra/{gcp,aliyun}/                   # 双云 Terraform IaC（jaxp-mybatis / jaxp-jpa）
├── spring/                               # Java 25 + Maven 12 模块（lib_*, svc_*, app_*）
├── react/                                # React 19 + Vite+ 4 模块（lib_*, app_*）
├── blend/                                # 个人 3D 肖像 Blender bpy 单包工坊
└── robot/                                # MicroDuck 15-DoF uv 3 模块工作区（lib_common, model, duckrl）
```

---

## 延伸文档导航

| 文档 | 内容说明 |
| :--- | :--- |
| **[doc/instruct.md](./doc/instruct.md)** | 全仓四项目清单、双静态模块化单体架构、技术路线对照表、阅读路线与完整命令大全 |
| **[doc/vision.md](./doc/vision.md)** | 黑·青·橙配色令牌、四阶段 3D 滚轮进度公式、真实 3D 资产替换指南与 Stitch 参考提示词 |
| **[doc/design/](./doc/design/)** | 日本 IT 业界 SIer 最佳实践瀑布开发 6 阶段通用教材（[01_rdd](./doc/design/01_rdd.md) 〜 [06_uat](./doc/design/06_uat.md)） |
| **[AGENTS.md](./AGENTS.md)** | 人类与 AI 长期协作硬规范、三流水线门禁、注释标准与 Git 操作红线 |
