/**
 * 【文件定位】全站统一自动化测试锚点常量表（re_lib_ui/src/testing/flspTestIds.js）
 *
 * - 所属层级：前端第 3 层 UI -> 测试定位契约（`testing/`）。
 * - 【作用与原理】
 *   将全站核心交互按钮、输入框、筛选胶囊和列表行的 `data-testid` 字符串集中收口在一处，
 *   使 Vitest 组件测试和 Playwright 真 Chromium E2E 测试不再依赖易变的中文展示文案去定位元素。
 * - 【对比学习】
 *   与后端 Thymeleaf 管理台模板中的 `data-testid="..."` 承担完全相同的工程解耦职责。
 * - 【规则级别】《工程规范》 所有测试锚点统一采用 `flsp.<业务域>.<控件或动作>` 格式，严禁在视图或测试中散落硬编码裸字符串。
 */

/**
 * 全站核心交互控件 `data-testid` 契约命名空间。
 */
export const FLSP_TEST_IDS = Object.freeze({
  // 1. 顶部悬浮胶囊导航栏
  navBrandButton: 'flsp.nav.brand',
  navTwinCta: 'flsp.nav.twin_cta',
  /**
   * 生成顶部章节导航按钮的唯一测试标识。
   *
   * @param {string} chapterKey - 章节标识名（`'intro'` / `'resume'` / `'projects'` / `'skills'` / `'contact'` / `'twin'`）。
   * @returns {string} `flsp.nav.chapter.<chapterKey>`。
   */
  navChapter: (chapterKey) => `flsp.nav.chapter.${chapterKey}`,

  // 2. 01 精选项目与右侧局域详情页
  projectPreviewBanner: 'flsp.project.preview_banner',
  /**
   * 生成项目列表行的唯一测试标识。
   *
   * @param {string} slug - 项目 URL 唯一标识。
   * @returns {string} `flsp.project.row.<slug>`。
   */
  projectRow: (slug) => `flsp.project.row.${slug}`,
  /**
   * 生成项目行尾点赞胶囊的唯一测试标识。
   *
   * @param {string} slug - 项目 URL 唯一标识。
   * @returns {string} `flsp.project.like.<slug>`。
   */
  projectLikePill: (slug) => `flsp.project.like.${slug}`,
  projectDetailBackButton: 'flsp.project.detail.back',
  projectDetailLikeButton: 'flsp.project.detail.like',
  projectDetailAskTwinButton: 'flsp.project.detail.ask_twin',

  // 3. 02 技术栈与架构
  skillFilterAll: 'flsp.skill.filter.all',
  /**
   * 生成技能分类筛选胶囊的唯一测试标识。
   *
   * @param {string} category - 技能分类名称。
   * @returns {string} `flsp.skill.filter.<category>`。
   */
  skillFilterCategory: (category) => `flsp.skill.filter.${category}`,
  /**
   * 生成单条技能进度行的唯一测试标识。
   *
   * @param {string} skillName - 技能名称。
   * @returns {string} `flsp.skill.item.<skillName>`。
   */
  skillItem: (skillName) => `flsp.skill.item.${skillName}`,

  // 4. 03 访客留言与邀约
  visitorTypeInterview: 'flsp.visitor.type.interview',
  visitorTypeGuestbook: 'flsp.visitor.type.guestbook',
  visitorNameField: 'flsp.visitor.field.name',
  visitorCompanyField: 'flsp.visitor.field.company',
  visitorContactField: 'flsp.visitor.field.contact',
  visitorContentField: 'flsp.visitor.field.content',
  visitorSubmitButton: 'flsp.visitor.submit',
  visitorMessageList: 'flsp.visitor.list',

  // 5. 04 AI 数字分身
  twinInputField: 'flsp.twin.input',
  twinSendButton: 'flsp.twin.send',
  twinResetButton: 'flsp.twin.reset',
  twinMessageList: 'flsp.twin.list',
  /**
   * 生成 AI 推荐快捷提问胶囊的唯一测试标识。
   *
   * @param {number} index - 推荐问题数组下标（从 0 开始）。
   * @returns {string} `flsp.twin.suggestion.<index>`。
   */
  twinSuggestionChip: (index) => `flsp.twin.suggestion.${index}`,

  // 全局轻提示条
  toastNotice: 'flsp.toast.notice',
});
