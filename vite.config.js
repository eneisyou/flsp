/**
 * 【文件定位】Vite+ 1.12.0 根目录统一工具链总配置文件（vite.config.js）
 *
 * - 所属层级：仓库根目录 -> 前端 4 个 npm Workspace 子模块的统一构建、格式化、静态检查、架构禁令与测试入口。
 * - 【作用与原理】
 *   与后端根 `pom.xml`（Apache Maven 多模块）和 Python 根 `pyproject.toml`（uv Workspace）职责完全对称：
 *   把原本分散在 ESLint、Prettier、Vitest、Vite 与任务编排器中的多份配置文件统一收敛到本文件。
 *   同时通过 Oxlint 的 `no-restricted-imports` 规则在前端实现与后端 Maven Enforcer `bannedDependencies`
 *   等价的分层依赖硬拦截，防止 npm 依赖提升（hoisting）导致子模块误引用越界库。
 * - 【多对多关联文件】
 *   * 工作区成员清单：根目录 `package.json` 的 `workspaces` 字段（管辖 4 个平铺子模块）。
 *   * JSDoc 严格类型检查：`vmodel/d_put/typescript/tsconfig.base.json` 与根目录 `tsconfig.json`。
 *   * jsdom 画布与浏览器 API 桩：`vmodel/d_put/vitest/setup.js`。
 *   * 子模块专属配置：`js_lib_common/vite.config.js`、`re_lib_ui/vite.config.js`、
 *     `re_app_client_zustand/vite.config.js`、`re_app_client_rtk/vite.config.js`。
 *   * CI/CD 调用入口：`.github/workflows/put.yml`、`sit.yml`、`uat.yml`。
 * - 【规则级别】《工程规范》 全仓前端禁止编写 `.ts` / `.tsx` 源码文件，统一采用纯 `.js` / `.jsx` 配合 JSDoc 类型注释。
 */

/*
 * 【分区】保留参考模板：将 @eneisyou/* 前端共享库独立发布到 GitHub Packages npm 仓库
 *
 * 说明：因为 `package.json` 是严格 JSON 格式无法写注释，因此与根 `pom.xml` 对称，把独立分发模板保留在此处。
 * 当未来需要把 `@eneisyou/js-lib-common` 或 `@eneisyou/re-lib-ui` 单独提供给其他仓库消费时：
 *   1. 在本机或 CI 的 `~/.npmrc` 中配置作用域镜像地址与访问令牌（严禁把令牌提交到 Git）：
 *        @eneisyou:registry=https://npm.pkg.github.com
 *        //npm.pkg.github.com/:_authToken=${NODE_AUTH_TOKEN}
 *   2. 在对应子模块的 `package.json` 中移除 `"private": true`（若存在），并添加：
 *        "publishConfig": { "registry": "https://npm.pkg.github.com" },
 *        "repository": { "type": "git", "url": "https://github.com/eneisyou/js_lib_common.git" }
 *   3. 在对应子模块目录执行 `npm publish`；外部消费方即可安装 `"@eneisyou/js-lib-common": "^0.1.0"`。
 */

// 导入 Vite+ 统一配置工厂函数，使编辑器能对 fmt、lint、test、run 全部区块提供 JSDoc 自动补全与校验。
import { defineConfig } from 'vite-plus';

export default defineConfig({
  // ==========================================================================
  // 【分区】一、Oxfmt 代码格式化规则（替代传统 Prettier，保持温和排版保护中文注释）
  // ==========================================================================
  fmt: {
    // 统一使用 2 个空格缩进，符合现代 React 与 npm 生态主流习惯。
    tabWidth: 2,
    // 禁止使用 Tab 制表符，避免不同编辑器或终端展示宽度不一致。
    useTabs: false,
    // 字符串优先使用单引号，减少无意义的转义与视觉干扰。
    singleQuote: true,
    // JSX 属性值同样保留双引号，更贴近 HTML 编写直觉。
    jsxSingleQuote: false,
    // 语句末尾统一保留分号，避免 JavaScript 自动分号插入（ASI）带来的隐蔽语法坑。
    semi: true,
    // 多行对象、数组、参数末尾统一添加逗号，使 Git diff 增删单行时只改动一行。
    trailingComma: 'all',
    // 单行代码宽容度设为 100 列，尽量不把中文大白话注释和长路径强行折断。
    printWidth: 100,
    // 文件末尾统一保留单个 LF 换行符，兼容 macOS / Linux / Git diff。
    endOfLine: 'lf',
    // 忽略构建产物、覆盖率报告、后端 Java 目录、Python 目录、YAML/TOML/Markdown 与基础设施配置，避免误扫非前端文件。
    ignorePatterns: [
      '**/dist/**',
      '**/coverage/**',
      '**/node_modules/**',
      '**/target/**',
      '**/.venv/**',
      'sp_*/**',
      'ja_lib_common/**',
      'py_*/**',
      'infra/**',
      '**/doc/**',
      '**/vmodel/a_rdd/**',
      '**/vmodel/b_bdd/**',
      '**/vmodel/c_ddd/**',
      'vmodel/d_put/spotbugs/**',
      'vmodel/d_put/pytest/**',
      'vmodel/e_sit/playwright-report/**',
      'vmodel/e_sit/test-results/**',
      'vmodel/f_uat/**',
      'playwright-report/**',
      'test-results/**',
      '**/*.yml',
      '**/*.yaml',
      '**/*.toml',
      '**/*.md',
      '.md.css',
    ],
  },

  // ==========================================================================
  // 【分区】二、Oxlint 静态缺陷检查、JSDoc 完整性检查与分层架构禁令
  // ==========================================================================
  lint: {
    // 启用内置的 Rust 高速插件：react（React 19 与 Hooks 规则）、jsdoc（参数/返回值文档校验）、import（导入规范）。
    plugins: ['react', 'jsdoc', 'import'],
    // 声明浏览器、Node 与 ES2025 运行环境全局变量，避免 no-undef 误报 window、setTimeout、Response、URLSearchParams 等标准 API。
    env: {
      browser: true,
      node: true,
      es2025: true,
    },
    // 仅扫描前端 4 个工作区模块与根配置脚本，跳过后端、Python、Terraform、构建产物和第三方静态资源。
    ignorePatterns: [
      '**/dist/**',
      '**/coverage/**',
      '**/node_modules/**',
      '**/target/**',
      '**/.venv/**',
      'sp_*/**',
      'ja_lib_common/**',
      'py_*/**',
      'infra/**',
      '**/doc/**',
      '**/vmodel/a_rdd/**',
      '**/vmodel/b_bdd/**',
      '**/vmodel/c_ddd/**',
      'vmodel/d_put/spotbugs/**',
      'vmodel/d_put/pytest/**',
      'vmodel/e_sit/playwright-report/**',
      'vmodel/e_sit/test-results/**',
      'vmodel/f_uat/**',
      'playwright-report/**',
      'test-results/**',
    ],
    // 全局启用的核心代码质量与 JSDoc 文档规则。
    rules: {
      // 严禁在代码中使用未声明变量，提前拦截拼写错误和漏导入问题。
      'no-undef': 'error',
      // 禁止存在未使用的局部变量或导入，保持源码整洁。
      'no-unused-vars': [
        'error',
        {
          // 允许以下划线 `_` 开头的占位参数，方便在回调签名中显式保留未使用的形参。
          argsIgnorePattern: '^_',
          varsIgnorePattern: '^_',
        },
      ],
      // 强制检查 React Hooks 的调用顺序规则（严禁在条件分支或循环中调用 Hook）。
      'react/rules-of-hooks': 'error',
      // 提醒检查 useEffect / useMemo / useCallback 的依赖数组完整性，避免读到过期闭包状态。
      'react/exhaustive-deps': 'warn',
      // 强制写了 JSDoc 的函数为每个参数补充 @param 标签（注：参数名与类型一致性同时由 TypeScript 7 tsc --noEmit 严格校验）。
      'jsdoc/require-param': 'error',
      // 强制每个 @param 必须写出具体说明文字，禁止只写类型不解释含义。
      'jsdoc/require-param-description': 'error',
      // 强制有 return 返回值的函数补充 @returns 说明（构造函数与无返回函数不强求）。
      'jsdoc/require-returns': 'error',
      // 允许在纯 JS/JSX 文件中使用 TypeScript 7 JSDoc 的 `@typedef`、`@import` 等扩展写法。
      'jsdoc/no-defaults': 'off',
    },
    // 分模块架构越界硬禁令（与后端根 pom.xml / 子模块 maven-enforcer-plugin bannedDependencies 1:1 对称）。
    overrides: [
      {
        // 【规则级别】《架构取舍》 `js_lib_common` 是零界面、零框架的纯 JS Data + Domain 底座库，严禁反向依赖任何 UI/路由/状态库。
        files: ['js_lib_common/src/**/*.{js,jsx}'],
        rules: {
          'no-restricted-imports': [
            'error',
            {
              patterns: [
                {
                  group: [
                    'react',
                    'react-dom',
                    'react-router',
                    '@tanstack/react-query',
                    'zustand',
                    '@reduxjs/toolkit',
                    'react-redux',
                    '@eneisyou/re-lib-ui',
                  ],
                  message:
                    'js_lib_common 必须保持纯 JavaScript 数据与领域底座，严禁引入 React、路由、状态管理库或 UI 组件库。',
                },
              ],
            },
          ],
        },
      },
      {
        // 【规则级别】《架构取舍》 `re_lib_ui` 是纯展示 React UI 与 3D 舞台库，严禁绑定任何路由或全局状态管理框架。
        files: ['re_lib_ui/src/**/*.{js,jsx}'],
        rules: {
          'no-restricted-imports': [
            'error',
            {
              patterns: [
                {
                  group: [
                    'react-router',
                    '@tanstack/react-query',
                    'zustand',
                    '@reduxjs/toolkit',
                    'react-redux',
                  ],
                  message:
                    're_lib_ui 必须保持零路由、零状态管理框架依赖的纯展示组件库，请通过 props 与回调由上层应用注入。',
                },
              ],
            },
          ],
        },
      },
      {
        // 【规则级别】《架构取舍》 控制变量应用 A（Zustand 路线）严禁混入 Redux Toolkit / react-redux。
        files: ['re_app_client_zustand/src/**/*.{js,jsx}'],
        rules: {
          'no-restricted-imports': [
            'error',
            {
              patterns: [
                {
                  group: ['@reduxjs/toolkit', 'react-redux'],
                  message:
                    're_app_client_zustand 是 TanStack Query + Zustand 对照应用，严禁混入 Redux Toolkit 或 react-redux。',
                },
              ],
            },
          ],
        },
      },
      {
        // 【规则级别】《架构取舍》 控制变量应用 B（RTK 路线）严禁混入 TanStack Query / Zustand。
        files: ['re_app_client_rtk/src/**/*.{js,jsx}'],
        rules: {
          'no-restricted-imports': [
            'error',
            {
              patterns: [
                {
                  group: ['@tanstack/react-query', 'zustand'],
                  message:
                    're_app_client_rtk 是 Redux Toolkit + RTK Query 对照应用，严禁混入 TanStack Query 或 Zustand。',
                },
              ],
            },
          ],
        },
      },
      {
        // 测试文件（vmodel/d_put、vmodel/e_sit、vmodel/f_uat）与构建脚本允许灵活使用 Vitest/Playwright 全局对象，不强制所有局部辅助函数都写 @returns。
        files: [
          '**/vmodel/d_put/**/*.{js,jsx}',
          '**/vmodel/e_sit/**/*.{js,jsx}',
          '**/vmodel/f_uat/**/*.{js,jsx}',
          '**/vite.config.js',
          'playwright.config.js',
          'vmodel/d_put/vitest/setup.js',
        ],
        rules: {
          'jsdoc/require-param': 'off',
          'jsdoc/require-param-description': 'off',
          'jsdoc/require-returns': 'off',
        },
      },
    ],
  },

  // ==========================================================================
  // 【分区】三、Vitest 5 多项目聚合测试配置（对应 4 个前端模块的 PUT 单元测试）
  // ==========================================================================
  test: {
    // 显式登记 4 个平铺子模块的独立 Vite+ 配置：
    // - `vp test --run` 用于快速聚合执行 4 个子模块的 PUT 单测；
    // - `npm run test:coverage` 通过 `npm run test:coverage --workspaces` 逐模块独立运行并强制执行各自的 C0/C1 门禁阈值（产出 4 份 `<module>/vmodel/d_put/coverage/`）。
    projects: ['js_lib_common', 're_lib_ui', 're_app_client_zustand', 're_app_client_rtk'],
    // 全局默认排除 SIT/UAT 浏览器脚本、工程文档目录、根 vmodel/ 工具配置与构建产物，确保 PUT 阶段零浏览器执行。
    exclude: [
      '**/node_modules/**',
      '**/dist/**',
      '**/vmodel/a_rdd/**',
      '**/vmodel/b_bdd/**',
      '**/vmodel/c_ddd/**',
      '**/vmodel/e_sit/**',
      '**/vmodel/f_uat/**',
      '**/doc/**',
      'vmodel/**',
      'playwright-report/**',
      'test-results/**',
    ],
  },

  // ==========================================================================
  // 【分区】四、Vite Task 工作区任务编排缓存配置
  // ==========================================================================
  run: {
    // 开启本地基于输入文件哈希的缓存能力，加速未改动子模块的重复校验。
    cache: true,
  },
});
