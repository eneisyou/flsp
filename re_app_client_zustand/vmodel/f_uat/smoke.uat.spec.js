/**
 * 【文件定位】Zustand 路线 React 客户端只读 UAT 上线冒烟验收脚本（re_app_client_zustand/vmodel/f_uat/smoke.uat.spec.js）
 *
 * - 所属层级：前端第 4 层 Application（路线 A：TanStack Query + Zustand）-> V 字模型第 6 阶段（UAT 与运用测试）。
 * - 【作用与原理】
 *   专门用于发布后或交付后日常巡检，严格保持 **100% 只读**（绝不点赞、绝不提交访客留言、绝不写入生产数据库）：
 *   1. 监听浏览器运行时 `pageerror`，确保生产构建包打开首页 `/` 没有任何未捕获 JS 异常；
 *   2. 核验顶栏导航 `FLSP_TEST_IDS.navTwinCta` 与路线 A 状态方案徽标 `TanStack Query + Zustand` 正常显示；
 *   3. 直接通过 Playwright HTTP 客户端 GET 只读简历聚合接口 `/api/v1/resume/bundle`，确认返回 HTTP 200 且含有效 `projects` 数组；
 *   4. 验证 `/projects/flsp-monorepo` 深链直达返回 200 且详情返回按钮可见，点击后能平滑回到首页 `/`。
 * - 【调用链路】
 *   * 运行配置：根目录 `playwright.config.js` 的 `zustand-uat` 项目（`testDir: './re_app_client_zustand/vmodel/f_uat'`）。
 *   * 本地演练：`E2E_API_BASE_URL=http://127.0.0.1:8080 npm run uat:zustand`。
 *   * 线上巡检：`UAT_ZUSTAND_URL=https://zustand.example.com E2E_API_BASE_URL=https://api.eneisyou.me npm run uat:zustand`。
 * - 【规则级别】《工程规范》 UAT 验收脚本严禁产生任何数据库写副作用。
 */

// 导入 Playwright 测试框架与断言工具。
import { expect, test } from '@playwright/test';
// 导入共享 UI 组件库维护的稳定定位 ID，避免因文案微调导致巡检误报。
import { FLSP_TEST_IDS } from '@eneisyou/re-lib-ui';

// 读取后端只读探活基址（优先取 UAT_API_BASE_URL，其次取 E2E_API_BASE_URL，默认指向本地 8080 端口）。
const rawApiBaseUrl =
  process.env.UAT_API_BASE_URL || process.env.E2E_API_BASE_URL || 'http://127.0.0.1:8080';
// 去除末尾多余斜杠，防止拼接 `/api/v1/resume/bundle` 时出现双斜杠。
const apiBaseUrl = rawApiBaseUrl.replace(/\/+$/, '');

test('passes read-only UAT smoke check on Zustand client without writing data', async ({
  page,
  request,
}) => {
  // 收集页面运行期未捕获的 JavaScript 异常，测试结尾统一断言数组为空。
  /** @type {string[]} */
  const pageErrors = [];
  page.on('pageerror', (error) => {
    pageErrors.push(error.message);
  });

  // 第 1 步：打开首页 `/` 并确认 HTTP 响应成功、顶栏 AI 分身入口与 Zustand 徽标均正常渲染。
  const homeResponse = await page.goto('/');
  expect(homeResponse?.status()).toBe(200);
  await expect(page.getByTestId(FLSP_TEST_IDS.navTwinCta)).toBeVisible();
  await expect(page.getByText('TanStack Query + Zustand')).toBeVisible();

  // 第 2 步：以纯只读 GET 方式验证后端简历聚合接口健康且返回包含 projects 列表的有效 JSON。
  const bundleResponse = await request.get(`${apiBaseUrl}/api/v1/resume/bundle`);
  expect(bundleResponse.status()).toBe(200);
  const bundleJson = await bundleResponse.json();
  const projects = bundleJson?.data?.projects ?? bundleJson?.projects ?? [];
  expect(Array.isArray(projects)).toBe(true);
  expect(projects.length).toBeGreaterThan(0);

  // 第 3 步：验证 SPA 深链 `/projects/flsp-monorepo` 直接打开正常，不出现 404，并能点击返回首页 `/`。
  const detailResponse = await page.goto('/projects/flsp-monorepo');
  expect(detailResponse?.status()).toBe(200);
  await expect(page.getByTestId(FLSP_TEST_IDS.projectDetailBackButton)).toBeVisible();
  await page.getByTestId(FLSP_TEST_IDS.projectDetailBackButton).click();
  await expect(page).toHaveURL(/\/$/);

  // 第 4 步：确认整个只读巡检过程中页面未发生任何未捕获 JS 运行时异常。
  expect(pageErrors).toEqual([]);
});
