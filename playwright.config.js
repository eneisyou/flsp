/**
 * 【文件定位】Playwright 双 React 应用全栈 SIT E2E 与只读 UAT 冒烟测试配置（playwright.config.js）
 *
 * - 所属层级：仓库根目录 -> 统一编排两个 React 客户端各自的 `vmodel/e_sit/`（全栈集成端到端）与 `vmodel/f_uat/`（只读上线验收）。
 * - 【作用与原理】
 *   彻底取消早期散落在根目录的 `e2e/`，改为在每个 Playwright `project` 中显式指定对应模块自己的目录：
 *   1. `zustand`      -> `./re_app_client_zustand/vmodel/e_sit`（连接本地 `http://127.0.0.1:4173` 与 `sp-app-flsp-mybatis`）
 *   2. `rtk`          -> `./re_app_client_rtk/vmodel/e_sit`（连接本地 `http://127.0.0.1:4174` 与 `sp-app-flsp-jpa`）
 *   3. `zustand-uat`  -> `./re_app_client_zustand/vmodel/f_uat`（纯只读冒烟；传入外部 `UAT_ZUSTAND_URL` 时自动跳过本地预览服务）
 *   4. `rtk-uat`      -> `./re_app_client_rtk/vmodel/f_uat`（纯只读冒烟；传入外部 `UAT_RTK_URL` 时自动跳过本地预览服务）
 * - 【调用链路】
 *   * 本地 SIT：`npm run e2e:zustand` / `npm run e2e:rtk`（内部设定 `E2E_PROJECT` 仅拉起目标预览服务）。
 *   * 本地或线上 UAT：`npm run uat:zustand` / `npm run uat:rtk`（支持通过 `UAT_*_URL` 指向线上 CDN 地址）。
 *   * CI/CD SIT：`.github/workflows/sit.yml` Stage 3A / Stage 3B 自动调用 `--project=zustand` 或 `--project=rtk`。
 */

// 导入 Playwright 配置工厂函数与标准桌面浏览器设备预设。
import { defineConfig, devices } from '@playwright/test';

// 读取外部注入的真实后端单体基址，未指定时默认连接本机 8080 端口。
const apiBaseUrl = process.env.E2E_API_BASE_URL || 'http://127.0.0.1:8080';
// 读取可选的单路线过滤开关（如 'zustand'、'rtk'、'zustand-uat'、'rtk-uat'），避免仅构建单应用时误拉起另一套未构建服务。
const targetProject = process.env.E2E_PROJECT || '';

// 计算 4 个命名项目各自实际使用的前端访问基址（UAT 项目优先读取专属 UAT_*_URL 环境变量）。
const zustandSitUrl = process.env.E2E_ZUSTAND_URL || 'http://127.0.0.1:4173';
const rtkSitUrl = process.env.E2E_RTK_URL || 'http://127.0.0.1:4174';
const zustandUatUrl = process.env.UAT_ZUSTAND_URL || zustandSitUrl;
const rtkUatUrl = process.env.UAT_RTK_URL || rtkSitUrl;

/**
 * 判断给定 URL 是否指向本机回环地址；若 UAT 指向线上真实域名，则无需拉起本地 `vite preview`。
 *
 * @param {string} url - 待检测的前端目标 URL 字符串。
 * @returns {boolean} 指向 `127.0.0.1`、`localhost` 或 `[::1]` 时返回 true。
 */
function isLocalUrl(url) {
  try {
    const parsed = new URL(url);
    return (
      parsed.hostname === '127.0.0.1' ||
      parsed.hostname === 'localhost' ||
      parsed.hostname === '::1' ||
      parsed.hostname === '[::1]'
    );
  } catch {
    return false;
  }
}

// 定义两套客户端各自对应的本地 Vite 生产静态预览服务，并在需要时按项目开关与本机地址条件按需拉起。
const allWebServers = [
  {
    projects: ['zustand', 'zustand-uat'],
    shouldStart:
      (!targetProject || targetProject === 'zustand' || targetProject === 'zustand-uat') &&
      isLocalUrl(targetProject === 'zustand-uat' ? zustandUatUrl : zustandSitUrl),
    command:
      'npm run preview --workspace=@eneisyou/re-app-client-zustand -- --host 127.0.0.1 --port 4173 --strictPort',
    url: 'http://127.0.0.1:4173',
    reuseExistingServer: !process.env.CI,
    timeout: 30_000,
  },
  {
    projects: ['rtk', 'rtk-uat'],
    shouldStart:
      (!targetProject || targetProject === 'rtk' || targetProject === 'rtk-uat') &&
      isLocalUrl(targetProject === 'rtk-uat' ? rtkUatUrl : rtkSitUrl),
    command:
      'npm run preview --workspace=@eneisyou/re-app-client-rtk -- --host 127.0.0.1 --port 4174 --strictPort',
    url: 'http://127.0.0.1:4174',
    reuseExistingServer: !process.env.CI,
    timeout: 30_000,
  },
];

// 过滤出本次运行确实需要自动启动的预览服务器列表，剔除自定义辅助字段以符合 Playwright 类型签名。
const selectedWebServers = allWebServers
  .filter((server) => server.shouldStart)
  .map(({ projects: _projects, shouldStart: _shouldStart, ...config }) => config);

export default defineConfig({
  // 每条端到端用例最长等待 45 秒，覆盖真实后端查库、3D 动画飞行以及 AI 数字分身工具调用耗时。
  timeout: 45_000,
  // 单个断言默认等待 15 秒，避免刚提交请求或切换路由时因异步网络延迟发生偶发误报。
  expect: {
    timeout: 15_000,
  },
  // 关闭多 Worker 并发争抢同一份本地数据库测试数据，保证断言结果稳定可复现。
  workers: 1,
  // 在 CI 环境最多自动重试 1 次吸收偶发网络抖动；本地调试失败立刻暴露真实原因。
  retries: process.env.CI ? 1 : 0,
  // 将 Playwright 运行期临时产物（Trace 与失败截图）收敛到 vmodel/e_sit/test-results，
  // 独立于 vmodel/e_sit/doc/ 存放，既保持仓库根目录整洁，又避免重跑测试时清空人工维护的 SIT 文档。
  outputDir: './vmodel/e_sit/test-results',
  // CI 输出列表日志 + 收敛到 vmodel/e_sit/playwright-report/ 的 HTML 报告；本地控制台输出简洁行日志。
  reporter: process.env.CI
    ? [['list'], ['html', { outputFolder: './vmodel/e_sit/playwright-report', open: 'never' }]]
    : 'list',
  // 全局共享的浏览器上下文默认参数。
  use: {
    // 统一使用 1440×960 桌面宽屏分辨率验收左 28% 3D 舞台 + 右 72% 横向四专栏分屏布局。
    viewport: { width: 1440, height: 960 },
    // 失败时自动保留 Trace 与截图，便于快速还原出错现场。
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    // 将目标后端单体基址作为附加头信息传递，便于抓包或服务端日志核对来源。
    extraHTTPHeaders: {
      'X-E2E-Target': apiBaseUrl,
    },
  },
  // 分别配置 2 个 SIT 全栈 E2E 项目与 2 个 UAT 只读冒烟项目，使测试代码严格归属各自模块目录。
  projects: [
    {
      name: 'zustand',
      testDir: './re_app_client_zustand/vmodel/e_sit',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1440, height: 960 },
        baseURL: zustandSitUrl,
      },
    },
    {
      name: 'rtk',
      testDir: './re_app_client_rtk/vmodel/e_sit',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1440, height: 960 },
        baseURL: rtkSitUrl,
      },
    },
    {
      name: 'zustand-uat',
      testDir: './re_app_client_zustand/vmodel/f_uat',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1440, height: 960 },
        baseURL: zustandUatUrl,
      },
    },
    {
      name: 'rtk-uat',
      testDir: './re_app_client_rtk/vmodel/f_uat',
      use: {
        ...devices['Desktop Chrome'],
        viewport: { width: 1440, height: 960 },
        baseURL: rtkUatUrl,
      },
    },
  ],
  // 仅当目标 URL 指向本机回环地址时自动拉起静态预览服务器；若为外部线上 UAT 地址则直接访问目标域名。
  webServer: selectedWebServers,
});
