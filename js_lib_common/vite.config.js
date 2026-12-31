/**
 * 【文件定位】纯 JS 数据与领域公共底座测试配置（js_lib_common/vite.config.js）
 *
 * - 所属层级：前端第 1 层 Data + 第 2 层 Domain 共享库 -> 独立测试与覆盖率门禁配置。
 * - 【作用与原理】
 *   `js_lib_common` 不依赖任何浏览器 DOM 或 React 框架，因此在 Node.js 纯运行环境中执行单元测试最快、最稳定。
 *   本文件参考后端公共契约库 `ja_lib_common/pom.xml` 的示范性门禁标准，独立要求：
 *   C0 行覆盖率（lines）>= 90%、C1 分支覆盖率（branches）>= 80%，既支持根命令聚合运行，
 *   也支持单独进入本模块目录或使用 `--workspace` 校验覆盖率达标情况。
 */

// 导入 Vite+ 统一配置工厂函数。
import { defineConfig } from 'vite-plus';

export default defineConfig({
  test: {
    // 命名本项目为 js_lib_common，便于根 `vite.config.js` 的 multi-project 测试报告清晰区分来源。
    name: 'js_lib_common',
    // 本模块是零 DOM、零 React 的纯 JS 库，使用轻量的 node 运行环境即可完整验证所有网络、仓储与用例逻辑。
    environment: 'node',
    // 仅匹配本模块 vmodel/d_put/ 目录下的纯 JS 单元测试文件（与全仓递归同构 vmodel 布局对齐）。
    include: ['vmodel/d_put/**/*.test.js'],
    // 开启 V8 原生覆盖率收集并执行日本 SIer 高标准双门禁（C0 lines >= 90%、C1 branches >= 80%）。
    coverage: {
      provider: 'v8',
      reporter: ['text', 'lcov', 'json-summary'],
      // 将机器自动生成的覆盖率报告收敛到本模块 vmodel/d_put/coverage/（由 .gitignore 忽略，与 vmodel/d_put/doc/ 人工静态文档隔离）。
      reportsDirectory: './vmodel/d_put/coverage',
      // 仅统计本模块源码目录中的业务实现，排除纯再导出桶文件 `src/index.js` 和仅放静态演示常量的说明文件。
      include: ['src/**/*.js'],
      exclude: ['src/index.js'],
      thresholds: {
        lines: 90,
        branches: 80,
      },
    },
  },
});
