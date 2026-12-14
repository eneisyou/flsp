// =============================================================================
// 【文件定位】全端统一自动化测试锚点常量表（fl_pkg_widget/lib/src/testing/flsp_test_keys.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 跨端测试定位契约（testing/）。
// - 【作用与原理】
//   在 Flutter Widget 测试和官方 `integration_test` 端到端测试中，如果依赖界面展示的中文文案
//   （如 `find.text('发送邀约 / 留言')`）去定位控件，一旦产品微调文案或做多语言国际化，测试就会大面积误报失败。
//   本文件把全站全部核心交互控件的 `ValueKey<String>` 集中声明到一个命名空间中，形成「界面组件 ↔ 自动化测试」之间的稳定契约：
//   1. `fl_pkg_widget` 中的导航栏与共享视图把这些 `Key` 挂到对应的按钮、输入框、筛选胶囊和列表行上；
//   2. `fl_pkg_widget` 与三套客户端应用的 Widget 测试以及 `integration_test/app_e2e_test.dart`，
//      统一用 `find.byKey(FlspTestKeys.xxx)` 精准定位，在 Flutter Web、iOS、Android 与桌面端 100% 通用且不受文案变动影响。
// - 【调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 界面挂载方：
//     - `fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart`（第 1 组导航栏 Key）；
//     - `fl_pkg_widget/lib/src/views/projects_section_view.dart` 与 `fl_pkg_widget/lib/src/views/scoped_project_detail_view.dart`（第 2 组项目 Key）；
//     - `fl_pkg_widget/lib/src/views/skills_section_view.dart`（第 3 组技能 Key）；
//     - `fl_pkg_widget/lib/src/views/visitor_section_view.dart`（第 4 组访客 Key）；
//     - `fl_pkg_widget/lib/src/views/twin_chat_section_view.dart`（第 5 组 AI 分身 Key）；
//   * 测试消费方：`fl_pkg_widget/test/fl_pkg_widget_test.dart`、`fl_app_client_bloc/test/widget_test.dart`、
//     `fl_app_client_cubit/test/widget_test.dart`、`fl_app_client_riverpod/test/widget_test.dart`，
//     以及 `fl_app_client_{bloc,cubit,riverpod}/integration_test/app_e2e_test.dart`。
// - 【对比学习】
//   本文件与后端 Thymeleaf 管理后台（`sp_svc_admin_vendor`、`sp_svc_admin_vanilla`）模板中的
//   `data-testid="..."` 属性承担相同的工程职责：把「视觉样式/展示文案」与「自动化测试定位选择器」彻底解耦。
// - 【规则级别】《工程规范》 所有 Key 字符串统一采用 `flsp.<业务域>.<控件或动作>` 命名格式，
//   严禁在业务视图或测试文件里手写裸字符串 `ValueKey('flsp....')`，防止拼写漂移导致测试找不到控件。
// =============================================================================

// 引入 `material_ui` 包以使用其中的 `ValueKey<T>` 基础标识类型（底层转发自 `flutter/foundation.dart`）。
import 'package:material_ui/material_ui.dart';

// 【分区】跨端共享交互控件 ValueKey 契约集合

/// 集中管理全站交互控件的跨平台测试定位锚点（兼容 Flutter Web、iOS、Android 与桌面端）。
///
/// 【语法说明】使用 Dart 3 组合修饰符 `abstract final class`：
/// - `abstract` 表示本类仅作静态常量命名空间，不允许直接 `FlspTestKeys()` 实例化；
/// - `final` 禁止外部包通过 `extends` 继承或 `implements` 实现本类，彻底锁死常量契约边界。
abstract final class FlspTestKeys {
  // 私有命名构造器，进一步阻止同库代码意外实例化本常量命名空间类。
  FlspTestKeys._();

  // ---------------------------------------------------------------------------
  // 【分区】一、顶部悬浮胶囊导航栏（fl_pkg_widget/lib/src/navbar/floating_capsule_navbar.dart）
  // ---------------------------------------------------------------------------

  /// 左侧品牌标识按钮（挂载于 `FloatingCapsuleNavbar` 左侧，点击平滑倒放回到开场第一幕）。
  static const ValueKey<String> navBrandButton = ValueKey<String>(
    'flsp.nav.brand',
  );

  /// 右侧高饱和青橙主按钮「AI 分身」（挂载于 `FloatingCapsuleNavbar` 右侧，点击快进跳转到 04 AI 数字分身专栏，
  /// 在三套应用的 `integration_test/app_e2e_test.dart` 中也被用来判断首屏已完成渲染）。
  static const ValueKey<String> navTwinCta = ValueKey<String>(
    'flsp.nav.twin_cta',
  );

  /// 生成中央章节导航按钮的唯一 `ValueKey<String>`，挂载于 `FloatingCapsuleNavbar` 的每个章节项上。
  static ValueKey<String> navChapter(
    // 章节枚举名，来自 `fl_pkg_widget/lib/src/stage/narrative_scroll_controller.dart` 中 `NarrativeChapter.name`
    //（有效取值包括 `'intro'`、`'resume'`、`'projects'`、`'skills'`、`'contact'`、`'twin'`）。
    String chapterName,
  ) => ValueKey<String>('flsp.nav.chapter.$chapterName');

  // ---------------------------------------------------------------------------
  // 【分区】二、01 精选项目与局域详情页（projects_section_view.dart / scoped_project_detail_view.dart）
  // ---------------------------------------------------------------------------

  /// 顶部架构封面预览横幅的点击热区（挂载于 `ProjectsSectionView` 的 `_ProjectPreviewBanner`，点击打开当前预览项目的深度详情）。
  static const ValueKey<String> projectPreviewBanner = ValueKey<String>(
    'flsp.project.preview_banner',
  );

  /// 生成项目列表中单行项目入口的唯一 `ValueKey<String>`（挂载于 `ProjectsSectionView` 的 `EditorialHairlineRow`，点击进入右侧局域详情）。
  static ValueKey<String> projectRow(
    // 项目的 URL 唯一标识，来自 `da_pkg_common/lib/src/model/resume_models.dart` 中 `ProjectDto.slug`（例如 `'flsp-monorepo'`）。
    String slug,
  ) => ValueKey<String>('flsp.project.row.$slug');

  /// 生成项目列表行尾点赞胶囊按钮的唯一 `ValueKey<String>`（挂载于 `ProjectsSectionView` 的 `_LikePill`，单独点击触发点赞而不打开详情）。
  static ValueKey<String> projectLikePill(
    // 项目的 URL 唯一标识，来自 `da_pkg_common/lib/src/model/resume_models.dart` 中 `ProjectDto.slug`。
    String slug,
  ) => ValueKey<String>('flsp.project.like.$slug');

  /// 局域项目详情页顶部的「返回 01 精选项目」返回链接（挂载于 `ScopedProjectDetailView` 顶部返回 `GestureDetector`）。
  static const ValueKey<String> projectDetailBackButton = ValueKey<String>(
    'flsp.project.detail.back',
  );

  /// 局域项目详情页右上角的点赞按钮（挂载于 `ScopedProjectDetailView` 的 `_DetailLikeButton`）。
  static const ValueKey<String> projectDetailLikeButton = ValueKey<String>(
    'flsp.project.detail.like',
  );

  /// 局域项目详情页底部的「问问 AI 分身」一键追问按钮（挂载于 `ScopedProjectDetailView` 底部 `_GradientOutlineCta`）。
  static const ValueKey<String> projectDetailAskTwinButton = ValueKey<String>(
    'flsp.project.detail.ask_twin',
  );

  // ---------------------------------------------------------------------------
  // 【分区】三、02 技术栈与架构（fl_pkg_widget/lib/src/views/skills_section_view.dart）
  // ---------------------------------------------------------------------------

  /// 技能分类筛选区的「全部」恢复胶囊（挂载于 `SkillsSectionView` 首个 `_CategoryFilterChip`，点击清除分类过滤）。
  static const ValueKey<String> skillFilterAll = ValueKey<String>(
    'flsp.skill.filter.all',
  );

  /// 生成单个技能分类筛选胶囊的唯一 `ValueKey<String>`（挂载于 `SkillsSectionView` 的分类 `_CategoryFilterChip`）。
  static ValueKey<String> skillFilterCategory(
    // 技能分类名称，来自 `da_pkg_common/lib/src/model/resume_models.dart` 中 `SkillDto.category`（例如 `'Java / Spring'`、`'Flutter / Dart'`）。
    String category,
  ) => ValueKey<String>('flsp.skill.filter.$category');

  /// 生成单条技能熟练度展示行的唯一 `ValueKey<String>`（挂载于 `SkillsSectionView` 的 `_SkillProficiencyRow`）。
  static ValueKey<String> skillItem(
    // 单项技能名称，来自 `da_pkg_common/lib/src/model/resume_models.dart` 中 `SkillDto.name`。
    String skillName,
  ) => ValueKey<String>('flsp.skill.item.$skillName');

  // ---------------------------------------------------------------------------
  // 【分区】四、03 访客留言与邀约（fl_pkg_widget/lib/src/views/visitor_section_view.dart）
  // ---------------------------------------------------------------------------

  /// 留言表单顶部的「面试邀约」类型单选胶囊（点击把表单 `messageType` 设为 `'INTERVIEW_INVITE'`）。
  static const ValueKey<String> visitorTypeInterview = ValueKey<String>(
    'flsp.visitor.type.interview',
  );

  /// 留言表单顶部的「公开留言」类型单选胶囊（点击把表单 `messageType` 设为 `'GUESTBOOK'`）。
  static const ValueKey<String> visitorTypeGuestbook = ValueKey<String>(
    'flsp.visitor.type.guestbook',
  );

  /// 访客称呼必填输入框（挂载于 `VisitorSectionView` 称呼 `TextFormField`）。
  static const ValueKey<String> visitorNameField = ValueKey<String>(
    'flsp.visitor.field.name',
  );

  /// 访客公司/团队选填输入框（挂载于 `VisitorSectionView` 公司 `TextFormField`）。
  static const ValueKey<String> visitorCompanyField = ValueKey<String>(
    'flsp.visitor.field.company',
  );

  /// 访客联系方式选填输入框（挂载于 `VisitorSectionView` 联系方式 `TextFormField`）。
  static const ValueKey<String> visitorContactField = ValueKey<String>(
    'flsp.visitor.field.contact',
  );

  /// 访客留言正文必填输入框（挂载于 `VisitorSectionView` 正文 `TextFormField`，校验至少 4 个非空字符）。
  static const ValueKey<String> visitorContentField = ValueKey<String>(
    'flsp.visitor.field.content',
  );

  /// 访客留言提交按钮「发送邀约 / 留言」（挂载于 `VisitorSectionView` 表单右下角提交 `GestureDetector`）。
  static const ValueKey<String> visitorSubmitButton = ValueKey<String>(
    'flsp.visitor.submit',
  );

  /// 表单下方的公开访客留言墙滚动列表（挂载于 `VisitorSectionView` 的 `ListView.separated`）。
  static const ValueKey<String> visitorMessageList = ValueKey<String>(
    'flsp.visitor.list',
  );

  // ---------------------------------------------------------------------------
  // 【分区】五、04 AI 数字分身（fl_pkg_widget/lib/src/views/twin_chat_section_view.dart）
  // ---------------------------------------------------------------------------

  /// 聊天专栏底部的提问输入框（挂载于 `TwinChatSectionView` 底部 `TextField`）。
  static const ValueKey<String> twinInputField = ValueKey<String>(
    'flsp.twin.input',
  );

  /// 聊天专栏底部的发送按钮（挂载于 `TwinChatSectionView` 输入框右侧发送 `GestureDetector`）。
  static const ValueKey<String> twinSendButton = ValueKey<String>(
    'flsp.twin.send',
  );

  /// 聊天专栏右上角的「重置」对话按钮（挂载于 `TwinChatSectionView` 页眉右侧重置 `GestureDetector`）。
  static const ValueKey<String> twinResetButton = ValueKey<String>(
    'flsp.twin.reset',
  );

  /// 聊天专栏中部的消息气泡滚动列表（挂载于 `TwinChatSectionView` 的 `ListView.separated`）。
  static const ValueKey<String> twinMessageList = ValueKey<String>(
    'flsp.twin.list',
  );

  /// 生成聊天专栏顶部推荐快捷提问胶囊的唯一 `ValueKey<String>`（挂载于 `TwinChatSectionView` 顶部快捷提问 `GestureDetector`）。
  static ValueKey<String> twinSuggestionChip(
    // 推荐问题在 `TwinChatSectionView.suggestedQuestions` 列表中的 0 起始下标
    //（默认列表定义于 `da_pkg_common/lib/src/repository/twin_repository.dart` 的 `TwinRepository.defaultSuggestedQuestions`）。
    int index,
  ) => ValueKey<String>('flsp.twin.suggestion.$index');
}
