/**
 * 【文件定位】全站统一自动化测试锚点常量表（react/lib_ui/src/testing/jaxpTestIds.js）
 *
 * - 所属层级：前端第 3 层 UI -> 测试定位契约（`testing/`）。
 * - 【作用与原理】
 *   将全站核心交互按钮、输入框、筛选胶囊和列表行的 `data-testid` 字符串集中收口在一处，
 *   使 Vitest 组件测试和 Playwright 真 Chromium E2E 测试不再依赖易变的中文展示文案去定位元素。
 * - 【对比学习】
 *   与后端 Thymeleaf 管理台模板中的 `data-testid="..."` 承担完全相同的工程解耦职责。
 * - 【规则级别】《工程规范》 所有测试锚点统一采用 `jaxp.<业务域>.<控件或动作>` 格式，严禁在视图或测试中散落硬编码裸字符串。
 */

/**
 * 全站核心交互控件 `data-testid` 契约命名空间。
 */
export const JAXP_TEST_IDS = Object.freeze({
  // 1. 顶部悬浮胶囊导航栏
  navBrandButton: 'jaxp.nav.brand',
  navTwinCta: 'jaxp.nav.twin_cta',
  /**
   * 生成顶部章节导航按钮的唯一测试标识。
   *
   * @param {string} chapterKey - 章节标识名（`'intro'` / `'resume'` / `'projects'` / `'skills'` / `'contact'` / `'twin'`）。
   * @returns {string} `jaxp.nav.chapter.<chapterKey>`。
   */
  navChapter: (chapterKey) => `jaxp.nav.chapter.${chapterKey}`,

  // 2. 01 精选项目与右侧局域详情页
  projectPreviewBanner: 'jaxp.project.preview_banner',
  /**
   * 生成项目列表行的唯一测试标识。
   *
   * @param {string} slug - 项目 URL 唯一标识。
   * @returns {string} `jaxp.project.row.<slug>`。
   */
  projectRow: (slug) => `jaxp.project.row.${slug}`,
  /**
   * 生成项目行尾点赞胶囊的唯一测试标识。
   *
   * @param {string} slug - 项目 URL 唯一标识。
   * @returns {string} `jaxp.project.like.<slug>`。
   */
  projectLikePill: (slug) => `jaxp.project.like.${slug}`,
  projectDetailBackButton: 'jaxp.project.detail.back',
  projectDetailLikeButton: 'jaxp.project.detail.like',
  projectDetailAskTwinButton: 'jaxp.project.detail.ask_twin',

  // 3. 02 技术栈与架构
  skillFilterAll: 'jaxp.skill.filter.all',
  /**
   * 生成技能分类筛选胶囊的唯一测试标识。
   *
   * @param {string} category - 技能分类名称。
   * @returns {string} `jaxp.skill.filter.<category>`。
   */
  skillFilterCategory: (category) => `jaxp.skill.filter.${category}`,
  /**
   * 生成单条技能进度行的唯一测试标识。
   *
   * @param {string} skillName - 技能名称。
   * @returns {string} `jaxp.skill.item.<skillName>`。
   */
  skillItem: (skillName) => `jaxp.skill.item.${skillName}`,

  // 4. 03 访客留言与邀约
  visitorTypeInterview: 'jaxp.visitor.type.interview',
  visitorTypeGuestbook: 'jaxp.visitor.type.guestbook',
  visitorNameField: 'jaxp.visitor.field.name',
  visitorCompanyField: 'jaxp.visitor.field.company',
  visitorContactField: 'jaxp.visitor.field.contact',
  visitorContentField: 'jaxp.visitor.field.content',
  visitorSubmitButton: 'jaxp.visitor.submit',
  visitorMessageList: 'jaxp.visitor.list',

  // 5. 04 AI 数字分身
  twinInputField: 'jaxp.twin.input',
  twinSendButton: 'jaxp.twin.send',
  twinResetButton: 'jaxp.twin.reset',
  twinMessageList: 'jaxp.twin.list',
  /**
   * 生成 AI 推荐快捷提问胶囊的唯一测试标识。
   *
   * @param {number} index - 推荐问题数组下标（从 0 开始）。
   * @returns {string} `jaxp.twin.suggestion.<index>`。
   */
  twinSuggestionChip: (index) => `jaxp.twin.suggestion.${index}`,

  // 全局轻提示条
  toastNotice: 'jaxp.toast.notice',
});
