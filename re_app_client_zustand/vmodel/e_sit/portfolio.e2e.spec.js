/**
 * 【文件定位】Zustand 路线 React 客户端真 Chromium 全栈 E2E 测试（re_app_client_zustand/vmodel/e_sit/portfolio.e2e.spec.js）
 *
 * - 所属层级：前端第 4 层 Application（路线 A：TanStack Query + Zustand）-> V 字模型第 5 阶段（SIT 端到端测试）。
 * - 【作用与原理】
 *   面向正在本机 `http://127.0.0.1:8080` 运行的真实配对后端容器（`sp-app-flsp-mybatis`），
 *   通过 Playwright 无头 Chromium 完整验收在线主链路，严禁依赖离线演示数据假绿：
 *   1. 打开首页 `/` 并确认路线 A 专属状态方案徽标 `TanStack Query + Zustand` 正常渲染；
 *   2. 点击「01 项目」→ 进入 `flsp-monorepo` 局域详情 → 触发真实点赞 → 返回首页 `/`；
 *   3. 直接访问 `/projects/flsp-monorepo`，验证 SPA 深链刷新不会出现 404；
 *   4. 点击「03 邀约」→ 提交真实访客留言 → 严格断言页面弹出远端成功文案而非离线降级文案；
 *   5. 点击顶栏「AI 分身」→ 发起架构提问 → 严格断言出现后端进程内直调工具徽标 `@Tool resume_module_api.get_bundle`。
 * - 【调用链路】
 *   * 运行配置：根目录 `playwright.config.js` 的 `zustand` 项目（`testDir: './re_app_client_zustand/vmodel/e_sit'`）。
 *   * 本地命令：`npm run e2e:zustand`（默认直连 `http://127.0.0.1:8080`）。
 *   * CI 入口：`.github/workflows/sit.yml` Stage 3A / Stage 3B。
 */

// 导入 Playwright 测试声明与断言工具。
import { expect, test } from '@playwright/test';
// 导入统一访客提交反馈文案常量，确保远端成功与离线降级判定与业务代码同源。
import { VisitorRepository } from '@eneisyou/js-lib-common';
// 导入共享 UI 测试定位 ID 字典，避免测试脚本与展示文案强耦合。
import { FLSP_TEST_IDS } from '@eneisyou/re-lib-ui';

test('completes full-stack online journey on Zustand + MyBatis stack', async ({
  page,
}, testInfo) => {
  // 第 1 步：打开站点首页，确认顶栏 AI 分身按钮与路线 A 专属状态方案徽标均已渲染可见。
  await page.goto('/');
  await expect(page.getByTestId(FLSP_TEST_IDS.navTwinCta)).toBeVisible();
  await expect(page.getByText('TanStack Query + Zustand')).toBeVisible();

  // 第 2 步：点击顶部导航「01 项目」，打开代表项目 `flsp-monorepo` 局域详情页，发起真实点赞并返回首页。
  await page.getByTestId(FLSP_TEST_IDS.navChapter('projects')).click();
  const projectRow = page.getByTestId(FLSP_TEST_IDS.projectRow('flsp-monorepo'));
  await expect(projectRow).toBeVisible();
  await projectRow.click();
  await expect(page).toHaveURL(/\/projects\/flsp-monorepo$/);
  await expect(page.getByTestId(FLSP_TEST_IDS.projectDetailLikeButton)).toBeVisible();
  await page.getByTestId(FLSP_TEST_IDS.projectDetailLikeButton).click();
  await page.getByTestId(FLSP_TEST_IDS.projectDetailBackButton).click();
  await expect(page).toHaveURL(/\/$/);

  // 第 3 步：直接跳转到深链 `/projects/flsp-monorepo`，验证 SPA 客户端路由刷新不会返回 404 错误。
  await page.goto('/projects/flsp-monorepo');
  await expect(page.getByTestId(FLSP_TEST_IDS.projectDetailBackButton)).toBeVisible();
  await page.getByTestId(FLSP_TEST_IDS.projectDetailBackButton).click();
  await expect(page).toHaveURL(/\/$/);

  // 第 4 步：导航至「03 邀约」专栏，填写真实访客留言并提交，严格校验走通了真实后端 PostgreSQL 数据库。
  await page.getByTestId(FLSP_TEST_IDS.navChapter('contact')).click();
  const marker = `E2E-${testInfo.project.name}-${Date.now()}`;
  await page.getByTestId(FLSP_TEST_IDS.visitorNameField).fill(`${testInfo.project.name} 验收官`);
  await page.getByTestId(FLSP_TEST_IDS.visitorCompanyField).fill('Tokyo Cloud E2E');
  await page
    .getByTestId(FLSP_TEST_IDS.visitorContentField)
    .fill(`来自 Playwright 全栈真实提交验证：${marker}`);
  await page.getByTestId(FLSP_TEST_IDS.visitorSubmitButton).click();

  // 严格断言页面底部轻提示为远端入库成功文案，且绝不能包含离线演示降级文案（杜绝断网假绿）。
  const toast = page.getByTestId(FLSP_TEST_IDS.toastNotice);
  await expect(toast).toContainText(VisitorRepository.REMOTE_SUBMIT_FEEDBACK);
  await expect(toast).not.toContainText(VisitorRepository.DEMO_SUBMIT_FEEDBACK);

  // 第 5 步：点击顶栏「AI 分身」按钮并提问双云模块化单体架构，验证后端进程内直调工具徽标正常回显。
  await page.getByTestId(FLSP_TEST_IDS.navTwinCta).click();
  await page.getByTestId(FLSP_TEST_IDS.twinInputField).fill('请介绍一下 flsp 的双云模块化单体架构');
  await page.getByTestId(FLSP_TEST_IDS.twinSendButton).click();
  await expect(page.getByText('@Tool resume_module_api.get_bundle')).toBeVisible();
});
