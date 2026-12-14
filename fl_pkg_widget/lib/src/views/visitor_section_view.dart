// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「03 访客留言与邀约」（fl_pkg_widget/lib/src/views/visitor_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件负责展示 Stage 4 第三专栏「03 访客留言与邀约」：
//   上方提供带 Flutter 声明式字段校验的面试邀约/公开留言表单（使用静态深青底板 `FlspGlassSurface` 包裹），
//   下方展示公开留言墙滚动列表（每条留言渲染在 `GlassCard` 中）。
//   当桌面端鼠标移入下方留言墙列表时，通过 `onToggleScrollLock(true)` 通知外层锁住 3D 主轴滚轮，
//   移出时自动解锁，确保用户在留言墙里上下滚动阅读时不会误触发整页 3D 翻动。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（桌面端第 3 栏 / 移动端第 3 个标签页）；
//   * 数据模型：`da_pkg_common/lib/src/model/resume_models.dart`（`VisitorMessageDto`、`SubmitVisitorMessageRequest`），
//     最终提交动作由三套客户端应用通过 `da_pkg_common/lib/src/repository/visitor_repository.dart` 发往后端访客模块；
//   * 复用基础组件：`EditorialColumn`、`FlspGlassSurface`、`GlassCard`、`FlspTestKeys`、`FlspThemeTokens`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart`（校验空字段拦截、类型切换与去除空白后的提交载荷）
//     及三套应用的 `integration_test/app_e2e_test.dart`。
// - 【数据流向】
//   公开留言列表与提交中标志自 `PortfolioShellView` 向下流入渲染；
//   表单通过 `FormState.validate()` 后组装不可变 `SubmitVisitorMessageRequest` 经 `onSubmitMessage` 回传给外层状态层提交。
// =============================================================================

// 引入纯 Dart 数据包，使用不可变访客留言模型 `VisitorMessageDto` 与提交请求模型 `SubmitVisitorMessageRequest`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Material 3 组件库，提供 `Form`、`TextFormField`、`TextEditingController`、`ListView.separated`、`MouseRegion` 与 `CircularProgressIndicator`。
import 'package:material_ui/material_ui.dart';

// 引入同包专栏容器 `EditorialColumn` 与轻量静态深青玻璃底板 `FlspGlassSurface`。
import '../components/editorial_column.dart';
// 引入同包磨砂玻璃交互卡片 `GlassCard`，渲染下方公开留言墙中的每一条留言。
import '../components/glass_card.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，为类型单选、全部输入框、提交按钮与留言列表挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，通过 `context.flspTokens` 读取主题配色。
import '../theme/flsp_theme.dart';

// 【分区】03 访客留言与邀约共享专栏视图

/// Stage 4 第三专栏「03 访客留言与邀约」纯展示共享交互视图。
///
/// 【作用与原理】表单校验键 `GlobalKey<FormState>`、四个 `TextEditingController` 以及当前选中的消息类型 `_messageType`，
/// 只在本组件存活期间有效，属于纯界面交互草稿状态，因此保存在私有 `State` 里并在 `dispose()` 释放；
/// 而已提交的公开留言列表、提交中标志以及真正发请求落库/离线演示收录的逻辑则全部交给外层状态层统一管理。
class VisitorSectionView extends StatefulWidget {
  /// 创建「03 访客留言与邀约」专栏视图，接收留言列表、提交中标志以及提交和滚轮锁回调。
  const VisitorSectionView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 已审核可公开展示的访客留言与面试邀约列表，来自 `PortfolioShellView.visitorMessages`（`List<VisitorMessageDto>`）。
    required this.messages,
    // 是否正在向后端提交留言，来自 `PortfolioShellView.isSubmittingVisitor`；为 `true` 时禁用按钮并显示加载圈。
    required this.isSubmitting,
    // 表单字段全部通过校验后触发的回调，传出 `SubmitVisitorMessageRequest`，由外层状态层调用 `VisitorRepository.submitMessage`。
    required this.onSubmitMessage,
    // 鼠标移入或移出下方留言墙列表时的回调，接到 `PortfolioShellView._handleInnerScrollHover` 以启停外层 3D 滚轮锁。
    required this.onToggleScrollLock,
    // 是否在桌面端右侧绘制 `1px` 青橙竖向细分割线分隔邻栏（默认 `true`；移动端标签页模式传 `false`）。
    this.showRightDivider = true,
  });

  /// 已审核可公开展示的访客留言与面试邀约列表，按时间倒序渲染在表单下方。
  final List<VisitorMessageDto> messages;

  /// 是否正在向后端提交留言；为 `true` 时禁用按钮并显示加载圈防止重复提交。
  final bool isSubmitting;

  /// 表单字段全部通过校验后触发的回调，向外层传出不可变的 `SubmitVisitorMessageRequest`。
  final ValueChanged<SubmitVisitorMessageRequest> onSubmitMessage;

  /// 鼠标移入或移出下方留言墙滚动区时触发的回调，用来启停外层 3D 滚轮锁。
  final ValueChanged<bool> onToggleScrollLock;

  /// 是否在桌面端右侧绘制 1 像素青橙渐变细竖线分隔邻栏；移动端标签页模式传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建持有表单校验键和文本控制器的私有 State；无等效替代注解。
  @override
  State<VisitorSectionView> createState() => _VisitorSectionViewState();
}

/// `VisitorSectionView` 的私有状态类，持有表单校验键、4 个输入框控制器以及当前选中的消息类型。
class _VisitorSectionViewState extends State<VisitorSectionView> {
  // 表单校验控制键，供 `_submit()` 统一调用 `validate()` 触发全部 `TextFormField` 的校验器。
  final _formKey = GlobalKey<FormState>();
  // 访客称呼必填输入框控制器。
  final _nameController = TextEditingController();
  // 访客公司/团队选填输入框控制器。
  final _companyController = TextEditingController();
  // 访客联系方式选填输入框控制器。
  final _contactController = TextEditingController();
  // 留言/邀约正文必填输入框控制器。
  final _contentController = TextEditingController();
  // 当前选中的消息类型枚举字符串：默认 `'INTERVIEW_INVITE'`（面试邀约），可切为 `'GUESTBOOK'`（公开留言），与后端访客表字段对齐。
  String _messageType = 'INTERVIEW_INVITE';

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，及时释放全部 4 个 `TextEditingController` 避免内存泄漏；无等效替代注解。
  @override
  void dispose() {
    _nameController.dispose();
    _companyController.dispose();
    _contactController.dispose();
    _contentController.dispose();
    super.dispose();
  }

  /// 触发 Flutter 表单校验；全部通过后去除首尾空白并组装不可变 `SubmitVisitorMessageRequest` 回调给外层，随后清空正文框保留称呼和联系方式方便续发。
  void _submit() {
    // 任一必填校验未通过时立即中断提交，同时各 `TextFormField` 自动在框下方显示红色错误提示。
    if (!(_formKey.currentState?.validate() ?? false)) return;
    widget.onSubmitMessage(
      SubmitVisitorMessageRequest(
        visitorName: _nameController.text.trim(),
        company: _companyController.text.trim().isEmpty
            ? null
            : _companyController.text.trim(),
        contact: _contactController.text.trim().isEmpty
            ? null
            : _contactController.text.trim(),
        messageType: _messageType,
        content: _contentController.text.trim(),
      ),
    );
    // 仅清空正文输入框，保留访客称呼/公司/联系方式，减少连续留言时重复填写。
    _contentController.clear();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，组装专栏容器、静态玻璃表单卡和带滚轮锁的留言墙列表；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：统一排布「03」序号、标题、顶部安全留白与桌面右侧细分割线。
    return EditorialColumn(
      indexLabel: '03',
      title: '访客留言与邀约',
      subtitle: '发送面试邀约或技术交流留言（直连后端访客模块 · 离线自动演示收录）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局）：设为交叉轴拉伸，让上方表单卡、中间眉标与下方留言墙水平对齐。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          // 【Widget】FlspGlassSurface（本包自定义轻量静态深青玻璃底板）：稳重包裹输入表单，相比悬停会缩放的 `GlassCard` 更适合打字输入场景。
          FlspGlassSurface(
            padding: const EdgeInsets.all(16),
            // 【Widget】Form（Flutter 官方声明式表单容器）：通过 `_formKey` 统一管理内部多个 `TextFormField`，点击提交时一起校验并展示错误。
            child: Form(
              key: _formKey,
              // 【Widget】Column（Flutter 官方垂直线性布局）：自上而下排布类型单选行、称呼与公司并排行、联系方式行、正文多行框与提交按钮。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: <Widget>[
                  // 【Widget】Row（Flutter 官方水平线性布局）：并排摆放「面试邀约」与「公开留言」两枚类型单选胶囊。
                  Row(
                    children: <Widget>[
                      // 【Widget】_TypeChip（本文件私有类型单选胶囊）：挂载 `FlspTestKeys.visitorTypeInterview`，切换到面试邀约类型。
                      _TypeChip(
                        key: FlspTestKeys.visitorTypeInterview,
                        label: '面试邀约',
                        selected: _messageType == 'INTERVIEW_INVITE',
                        onTap: () =>
                            setState(() => _messageType = 'INTERVIEW_INVITE'),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：两枚类型胶囊之间的 8 像素间距。
                      const SizedBox(width: 8),
                      // 【Widget】_TypeChip（本文件私有类型单选胶囊）：挂载 `FlspTestKeys.visitorTypeGuestbook`，切换到公开留言类型。
                      _TypeChip(
                        key: FlspTestKeys.visitorTypeGuestbook,
                        label: '公开留言',
                        selected: _messageType == 'GUESTBOOK',
                        onTap: () => setState(() => _messageType = 'GUESTBOOK'),
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：类型单选行与第一排输入框之间的 12 像素间隔。
                  const SizedBox(height: 12),
                  // 【Widget】Row（Flutter 官方水平线性布局）：把称呼和公司两个短字段并排放在一行以节省纵向空间。
                  Row(
                    children: <Widget>[
                      // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：横向 `Row` 里的输入框必须包上 `Expanded` 拿到有限宽度，否则会报宽度无界错误。
                      Expanded(
                        // 【Widget】TextFormField（Flutter 官方可校验文本输入框）：校验称呼去除空白后不能为空，样式自动继承 `buildFlspTheme()` 的 `inputDecorationTheme`。
                        child: TextFormField(
                          key: FlspTestKeys.visitorNameField,
                          controller: _nameController,
                          decoration: const InputDecoration(
                            labelText: '称呼 *',
                            isDense: true,
                          ),
                          validator:
                              (
                                // 当前称呼输入框的文本值，由 `FormState.validate()` 自动传入。
                                v,
                              ) => (v == null || v.trim().isEmpty)
                              ? '请输入你的称呼'
                              : null,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方固定留白盒）：两个并排输入框之间的 10 像素间隔。
                      const SizedBox(width: 10),
                      // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：均分右半宽度放置可选的公司或团队输入框。
                      Expanded(
                        // 【Widget】TextFormField（Flutter 官方可校验文本输入框）：可选输入项，不设必填校验。
                        child: TextFormField(
                          key: FlspTestKeys.visitorCompanyField,
                          controller: _companyController,
                          decoration: const InputDecoration(
                            labelText: '公司 / 团队',
                            isDense: true,
                          ),
                        ),
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：相邻输入行之间的 10 像素留白。
                  const SizedBox(height: 10),
                  // 【Widget】TextFormField（Flutter 官方可校验文本输入框）：通栏单行联系方式选填输入框。
                  TextFormField(
                    key: FlspTestKeys.visitorContactField,
                    controller: _contactController,
                    decoration: const InputDecoration(
                      labelText: '联系方式（邮箱 / 微信 / LinkedIn）',
                      isDense: true,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：联系方式与正文框之间的 10 像素间距。
                  const SizedBox(height: 10),
                  // 【Widget】TextFormField（Flutter 官方可校验文本输入框）：两行高的留言正文输入框，要求去除首尾空白后至少 4 个字符。
                  TextFormField(
                    key: FlspTestKeys.visitorContentField,
                    controller: _contentController,
                    maxLines: 2,
                    decoration: const InputDecoration(
                      labelText: '岗位介绍或想说的话 *',
                      isDense: true,
                    ),
                    validator:
                        (
                          // 当前正文输入框的文本值，由 `FormState.validate()` 自动传入。
                          v,
                        ) => (v == null || v.trim().length < 4)
                        ? '请填写至少 4 个字的内容'
                        : null,
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：正文框与提交按钮之间的 12 像素间隔。
                  const SizedBox(height: 12),
                  // 【Widget】Align（Flutter 官方单子对齐定位组件）：解除拉伸约束，把提交胶囊按钮靠右对齐。
                  Align(
                    alignment: Alignment.centerRight,
                    // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：桌面端悬停在提交按钮上时显示手型点击光标。
                    child: MouseRegion(
                      cursor: SystemMouseCursors.click,
                      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.visitorSubmitButton`，提交期间置空回调防重放。
                      child: GestureDetector(
                        key: FlspTestKeys.visitorSubmitButton,
                        onTap: widget.isSubmitting ? null : _submit,
                        // 【Widget】Container（Flutter 官方装饰容器）：高饱和青橙渐变全圆角提交按钮底面。
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 18,
                            vertical: 9,
                          ),
                          decoration: BoxDecoration(
                            borderRadius: BorderRadius.circular(999),
                            gradient: tokens.topBarCtaGradient,
                          ),
                          child: widget.isSubmitting
                              // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把加载圈锁在 `16x16`，防止切换提交态时按钮高度跳动。
                              ? const SizedBox(
                                  width: 16,
                                  height: 16,
                                  // 【Widget】CircularProgressIndicator（Flutter 官方环形进度条）：提示当前正在向后端提交留言。
                                  child: CircularProgressIndicator(
                                    strokeWidth: 2,
                                    color: Color(0xFF091114),
                                  ),
                                )
                              // 【Widget】Text（Flutter 官方文本组件）：深曜石黑粗体提交按钮文字。
                              : const Text(
                                  '发送邀约 / 留言',
                                  style: TextStyle(
                                    color: Color(0xFF091114),
                                    fontSize: 13,
                                    fontWeight: FontWeight.w700,
                                  ),
                                ),
                        ),
                      ),
                    ),
                  ),
                ],
              ),
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：表单卡片与下方留言墙小标题之间的 14 像素留白。
          const SizedBox(height: 14),
          // 【Widget】Text（Flutter 官方文本组件）：荧光青等宽字体展示当前公开留言总数眉标。
          Text(
            'GUESTBOOK · 精选访客留言 (${widget.messages.length})',
            style: tokens.monoStyle(
              fontSize: 11,
              color: tokens.accentCyan,
              letterSpacing: 1.2,
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：眉标与留言列表之间的 8 像素间距。
          const SizedBox(height: 8),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：把扣除表单和眉标后剩余的垂直高度交给下方留言列表，避免无界高度报错。
          Expanded(
            // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：指针移入留言墙时锁住外层 3D 滚轮主轴，移出后解锁。
            child: MouseRegion(
              onEnter: (
                // 指针移入事件对象，本处只需通知外层加锁。
                _,
              ) => widget.onToggleScrollLock(true),
              onExit: (
                // 指针移出事件对象，本处只需通知外层解锁。
                _,
              ) => widget.onToggleScrollLock(false),
              // 【Widget】ListView.separated（Flutter 官方带分隔项的懒构建滚动列表）：在相邻留言卡片之间自动插入 10px 间距，高效复用长列表项。
              child: ListView.separated(
                key: FlspTestKeys.visitorMessageList,
                padding: EdgeInsets.zero,
                itemCount: widget.messages.length,
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：相邻留言卡片之间的 10 像素分隔空白。
                separatorBuilder: (
                  // 分隔项构建上下文（未使用，以 `_` 忽略）。
                  _,
                  // 分隔项下标（未使用，以 `_` 忽略）。
                  _,
                ) => const SizedBox(height: 10),
                itemBuilder:
                    (
                      // 列表项构建上下文，由 `ListView.separated` 传入。
                      context,
                      // 当前留言在 `widget.messages` 中的 0 起始下标。
                      index,
                    ) {
                      // 取出当前索引对应的单条公开留言对象。
                      final item = widget.messages[index];
                      // 【Widget】GlassCard（本包自定义磨砂玻璃交互卡片）：展示单条公开访客留言或面试邀约。
                      return GlassCard(
                        padding: const EdgeInsets.all(14),
                        borderRadius: 12,
                        // 【Widget】Column（Flutter 官方垂直线性布局）：上方显示访客称呼、可选公司名和类型标签，下方展示正文。
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: <Widget>[
                            // 【Widget】Row（Flutter 官方水平线性布局）：左侧排列称呼和可选公司名，右侧对齐类型标签。
                            Row(
                              children: <Widget>[
                                // 【Widget】Text（Flutter 官方文本组件）：暖米白半粗体展示访客称呼。
                                Text(
                                  item.visitorName,
                                  style: TextStyle(
                                    color: tokens.textPrimary,
                                    fontSize: 13.5,
                                    fontWeight: FontWeight.w600,
                                  ),
                                ),
                                // 仅当该条留言填写了公司/团队名称时渲染 8px 间距与 `@ 公司名`。
                                if (item.company != null &&
                                    item.company!.isNotEmpty) ...<Widget>[
                                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：称呼与公司名之间的 8 像素间距。
                                  const SizedBox(width: 8),
                                  // 【Widget】Text（Flutter 官方文本组件）：雾青灰等宽字体展示 `@ 公司名`。
                                  Text(
                                    '@ ${item.company}',
                                    style: tokens.monoStyle(
                                      fontSize: 11,
                                      color: tokens.textSecondary,
                                    ),
                                  ),
                                ],
                                // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：把右侧类型标签推到卡片右边缘。
                                const Spacer(),
                                // 【Widget】Text（Flutter 官方文本组件）：面试邀约显示暖日落橙「邀约」，普通留言显示荧光青「留言」。
                                Text(
                                  item.messageType == 'INTERVIEW_INVITE'
                                      ? '邀约'
                                      : '留言',
                                  style: tokens.monoStyle(
                                    fontSize: 10.5,
                                    color:
                                        item.messageType == 'INTERVIEW_INVITE'
                                        ? tokens.accentOrange
                                        : tokens.accentCyan,
                                  ),
                                ),
                              ],
                            ),
                            // 【Widget】SizedBox（Flutter 官方固定留白盒）：元信息行与留言正文之间的 6 像素间隔。
                            const SizedBox(height: 6),
                            // 【Widget】Text（Flutter 官方文本组件）：以 `1.5` 舒适行高展示留言正文全文。
                            Text(
                              item.content,
                              style: TextStyle(
                                color: tokens.textPrimary.withValues(
                                  alpha: 0.86,
                                ),
                                fontSize: 13,
                                height: 1.5,
                              ),
                            ),
                          ],
                        ),
                      );
                    },
              ),
            ),
          ),
        ],
      ),
    );
  }
}

// 【分区】留言类型单选胶囊

/// 访客表单顶部的消息类型单选胶囊，用于在「面试邀约」与「公开留言」之间切换。
class _TypeChip extends StatelessWidget {
  /// 创建留言类型单选胶囊。
  const _TypeChip({
    // 组件标识键，由 `VisitorSectionView` 传入 `FlspTestKeys.visitorTypeInterview` 或 `FlspTestKeys.visitorTypeGuestbook`。
    super.key,
    // 类型显示文案（`'面试邀约'` 或 `'公开留言'`）。
    required this.label,
    // 当前类型是否被选中。
    required this.selected,
    // 点击胶囊切换消息类型的回调函数。
    required this.onTap,
  });

  /// 类型胶囊显示名称。
  final String label;

  /// 当前是否处于选中状态。
  final bool selected;

  /// 点击胶囊时的回调函数。
  final VoidCallback onTap;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，绘制带暖橙选中态边框的单选胶囊；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：响应点击并切换当前选中的留言类型。
    return GestureDetector(
      onTap: onTap,
      // 【Widget】Container（Flutter 官方装饰盒组件）：选中时亮起 20% 半透明暖橙底色与橙色边框，未选时保持透明细框。
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 5),
        decoration: BoxDecoration(
          borderRadius: BorderRadius.circular(999),
          color: selected
              ? tokens.accentOrange.withValues(alpha: 0.20)
              : Colors.transparent,
          border: Border.all(
            color: selected ? tokens.accentOrange : tokens.panelCardBorder,
          ),
        ),
        // 【Widget】Text（Flutter 官方文本组件）：等宽半粗体渲染类型名称。
        child: Text(
          label,
          style: tokens.monoStyle(
            fontSize: 11,
            color: selected ? tokens.accentOrange : tokens.textSecondary,
            fontWeight: FontWeight.w600,
          ),
        ),
      ),
    );
  }
}
