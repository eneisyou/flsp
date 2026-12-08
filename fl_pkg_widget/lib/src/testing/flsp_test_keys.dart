// =============================================================================
// 【文件定位】全端统一自动化测试锚点常量表（fl_pkg_widget/lib/src/testing/flsp_test_keys.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 跨端测试定位契约（testing/）。
// - 【作用与原理】
//   在 Flutter Widget 测试和官方 `integration_test` 端到端测试中，如果依赖中文按钮文案
//   （如 `find.text('发送邀约 / 留言')`）去定位控件，一旦产品文案微调或做多语言国际化，测试就会大面积误报失败。
//   本文件把全部核心交互控件的 `ValueKey<String>` 统一收口到一个位置，形成“界面组件 ↔ 自动化测试”之间的稳定契约：
//   1. `fl_pkg_widget` 中的 6 个共享视图把这些 `Key` 挂到对应的按钮、输入框、筛选胶囊和列表行上；
//   2. `fl_pkg_widget`、Bloc、Cubit、Riverpod 四个包的 Widget 测试，以及运行在 Web Chrome / 未来 iOS / Android
//      上的官方 `integration_test`，统一通过 `find.byKey(FlspTestKeys.xxx)` 精准定位，跨端 100% 通用且不受文案改动影响。
// - 【调用链路】
//   * 上游提供方：由 `fl_pkg_widget/lib/fl_pkg_widget.dart` 公开导出；
//   * 界面挂载方：`FloatingCapsuleNavbar`、`ProjectsSectionView`、`ScopedProjectDetailView`、
//     `SkillsSectionView`、`VisitorSectionView`、`TwinChatSectionView`；
//   * 测试消费方：各包 `test/` 下的 Widget 测试与三套应用 `integration_test/app_e2e_test.dart`。
// - 【对比学习】
//   本文件与后端 Thymeleaf 管理后台（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`）模板中的
//   `data-testid="..."` 属性扮演完全相同的工程角色：把“样式/文案”与“自动化测试选择器”彻底解耦。
// - 【规则级别】[工程规范] 私有构造器 `FlspTestKeys._()` 防止被实例化；所有 Key 统一以 `flsp.<域>.<动作>` 命名，
//   切勿在业务代码或测试中手写裸字符串 Key，避免拼写漂移。
// =============================================================================

import 'package:material_ui/material_ui.dart';

// 【分区】跨端共享交互控件 ValueKey 契约集合

/// 集中管理全站交互控件的跨平台测试定位锚点（兼容 Flutter Web、iOS、Android 与桌面端）。
abstract final class FlspTestKeys {
  FlspTestKeys._();

  // ---------------------------------------------------------------------------
  // 【分区】一、顶部悬浮胶囊导航栏（FloatingCapsuleNavbar）
  // ---------------------------------------------------------------------------

  /// 左侧品牌标识按钮（点击平滑倒放回到开场第一幕）。
  static const ValueKey<String> navBrandButton = ValueKey<String>(
    'flsp.nav.brand',
  );

  /// 右侧高饱和青橙主按钮「AI 分身」（点击快进跳转到 04 AI 数字分身专栏）。
  static const ValueKey<String> navTwinCta = ValueKey<String>(
    'flsp.nav.twin_cta',
  );

  /// 中央章节导航按钮，按 `NarrativeChapter.name`（如 `intro`、`resume`、`projects`、`skills`、`contact`）生成唯一 Key。
  static ValueKey<String> navChapter(String chapterName) =>
      ValueKey<String>('flsp.nav.chapter.$chapterName');

  // ---------------------------------------------------------------------------
  // 【分区】二、01 精选项目与局域详情页（ProjectsSectionView / ScopedProjectDetailView）
  // ---------------------------------------------------------------------------

  /// 顶部架构封面预览横幅的点击热区（点击打开当前预览项目的深度详情）。
  static const ValueKey<String> projectPreviewBanner = ValueKey<String>(
    'flsp.project.preview_banner',
  );

  /// 项目列表中按 `slug` 标识的单行项目入口（点击进入右侧局域详情）。
  static ValueKey<String> projectRow(String slug) =>
      ValueKey<String>('flsp.project.row.$slug');

  /// 项目列表行尾按 `slug` 标识的点赞胶囊按钮。
  static ValueKey<String> projectLikePill(String slug) =>
      ValueKey<String>('flsp.project.like.$slug');

  /// 局域项目详情页顶部的「返回 01 精选项目」返回链接。
  static const ValueKey<String> projectDetailBackButton = ValueKey<String>(
    'flsp.project.detail.back',
  );

  /// 局域项目详情页右上角的点赞按钮。
  static const ValueKey<String> projectDetailLikeButton = ValueKey<String>(
    'flsp.project.detail.like',
  );

  /// 局域项目详情页底部的「问问 AI 分身」一键追问按钮。
  static const ValueKey<String> projectDetailAskTwinButton = ValueKey<String>(
    'flsp.project.detail.ask_twin',
  );

  // ---------------------------------------------------------------------------
  // 【分区】三、02 技术栈与架构（SkillsSectionView）
  // ---------------------------------------------------------------------------

  /// 技能分类筛选区的「全部」恢复胶囊。
  static const ValueKey<String> skillFilterAll = ValueKey<String>(
    'flsp.skill.filter.all',
  );

  /// 按分类名称标识的单个技能筛选胶囊（例如 `Java / Spring`、`Flutter / Dart`）。
  static ValueKey<String> skillFilterCategory(String category) =>
      ValueKey<String>('flsp.skill.filter.$category');

  /// 按技能名称标识的单条技能熟练度展示行。
  static ValueKey<String> skillItem(String skillName) =>
      ValueKey<String>('flsp.skill.item.$skillName');

  // ---------------------------------------------------------------------------
  // 【分区】四、03 访客留言与邀约（VisitorSectionView）
  // ---------------------------------------------------------------------------

  /// 留言表单顶部的「面试邀约」类型单选胶囊。
  static const ValueKey<String> visitorTypeInterview = ValueKey<String>(
    'flsp.visitor.type.interview',
  );

  /// 留言表单顶部的「公开留言」类型单选胶囊。
  static const ValueKey<String> visitorTypeGuestbook = ValueKey<String>(
    'flsp.visitor.type.guestbook',
  );

  /// 访客称呼必填输入框。
  static const ValueKey<String> visitorNameField = ValueKey<String>(
    'flsp.visitor.field.name',
  );

  /// 访客公司/团队选填输入框。
  static const ValueKey<String> visitorCompanyField = ValueKey<String>(
    'flsp.visitor.field.company',
  );

  /// 访客联系方式选填输入框。
  static const ValueKey<String> visitorContactField = ValueKey<String>(
    'flsp.visitor.field.contact',
  );

  /// 访客留言正文必填输入框。
  static const ValueKey<String> visitorContentField = ValueKey<String>(
    'flsp.visitor.field.content',
  );

  /// 访客留言提交按钮「发送邀约 / 留言」。
  static const ValueKey<String> visitorSubmitButton = ValueKey<String>(
    'flsp.visitor.submit',
  );

  /// 表单下方的公开访客留言墙滚动列表。
  static const ValueKey<String> visitorMessageList = ValueKey<String>(
    'flsp.visitor.list',
  );

  // ---------------------------------------------------------------------------
  // 【分区】五、04 AI 数字分身（TwinChatSectionView）
  // ---------------------------------------------------------------------------

  /// 聊天专栏底部的提问输入框。
  static const ValueKey<String> twinInputField = ValueKey<String>(
    'flsp.twin.input',
  );

  /// 聊天专栏底部的发送按钮。
  static const ValueKey<String> twinSendButton = ValueKey<String>(
    'flsp.twin.send',
  );

  /// 聊天专栏右上角的「重置」对话按钮。
  static const ValueKey<String> twinResetButton = ValueKey<String>(
    'flsp.twin.reset',
  );

  /// 聊天专栏中部的消息气泡列表。
  static const ValueKey<String> twinMessageList = ValueKey<String>(
    'flsp.twin.list',
  );

  /// 聊天专栏顶部按顺序下标标识的推荐快捷提问胶囊（从 0 开始）。
  static ValueKey<String> twinSuggestionChip(int index) =>
      ValueKey<String>('flsp.twin.suggestion.$index');
}
