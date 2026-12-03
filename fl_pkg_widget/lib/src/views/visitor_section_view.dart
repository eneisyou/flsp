// =============================================================================
// 【L1 文件定位】Stage 4 共享专栏视图「03 访客留言与邀约」（fl_pkg_widget/lib/src/views/visitor_section_view.dart）
// -----------------------------------------------------------------------------
// - 职责：作为完全独立于任何状态管理框架的纯展示交互视图，提供面向面试官与技术访客的
//   声明式校验留言/邀约表单以及实时公开留言墙，并在鼠标悬停于留言列表区域时通过回调通知
//   外层 3D 叙事外壳锁定滚轮主轴，确保嵌套列表独立滚动与外层 3D 滚轮互不冲突。
// - 局部状态与全局状态边界：
//   表单校验键 `GlobalKey<FormState>`、四个 `TextEditingController` 文本输入控制器以及当前
//   选中的留言类型属于只跟随当前 Widget 生命周期存活的短暂界面内部状态，因此保留在本组件的
//   `State` 内并在 `dispose()` 中严格释放；而留言列表、提交中状态与提交动作则全部通过构造
//   参数与回调函数交由外层 Bloc / Cubit / Riverpod 统一管理。
// - 上下游联动：
//   * 上游挂载方：`PortfolioShellView`（桌面端第 3 栏及移动端底部抽屉第 3 个标签页）；
//   * 上游数据模型：消费 `da_pkg_common` 中的 `VisitorMessageDto` 与 `SubmitVisitorMessageRequest`；
//   * 下游视觉积木：复用本包内的 `EditorialColumn`、`FlspGlassSurface` 与 `GlassCard`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../components/editorial_column.dart';
import '../components/glass_card.dart';
import '../theme/flsp_theme.dart';

/// Stage 4 第三专栏「03 访客留言与邀约」纯展示共享交互视图组件。
///
/// 通过将表单提交行为抽象为 `onSubmitMessage` 回调、将留言列表与提交中态提升为外部入参，
/// 三套不同状态管理路线的前端应用均可零修改复用本表单校验与留言墙界面。
class VisitorSectionView extends StatefulWidget {
  /// 构造访客留言与邀约共享专栏视图，接收公开留言列表、提交中标志以及提交和滚轮锁回调。
  const VisitorSectionView({
    super.key,
    required this.messages,
    required this.isSubmitting,
    required this.onSubmitMessage,
    required this.onToggleScrollLock,
    this.showRightDivider = true,
  });

  /// 当前已审核可公开展示的访客留言与面试邀约列表，按时间倒序渲染在表单下方。
  final List<VisitorMessageDto> messages;

  /// 标识当前是否正在向后端微服务提交留言；为 `true` 时禁用按钮并切换为环形加载动画。
  final bool isSubmitting;

  /// 表单全部字段校验通过后触发的回调，向外层状态控制器传递不可变的请求载荷对象。
  final ValueChanged<SubmitVisitorMessageRequest> onSubmitMessage;

  /// 当鼠标指针移入或移出下方留言墙滚动区域时触发，通知外层 3D 舞台外壳开启或解除滚轮锁。
  final ValueChanged<bool> onToggleScrollLock;

  /// 是否在桌面端专栏右侧绘制一条极细渐变竖向分割线；移动端单栏模式下通常传 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 核心内置注解）：由编译器严格校验准确覆写 `StatefulWidget.createState`，
  // 创建专门持有表单校验键与四个文本输入控制器的私有状态类 `_VisitorSectionViewState`。
  @override
  State<VisitorSectionView> createState() => _VisitorSectionViewState();
}

class _VisitorSectionViewState extends State<VisitorSectionView> {
  final _formKey = GlobalKey<FormState>();
  final _nameController = TextEditingController();
  final _companyController = TextEditingController();
  final _contactController = TextEditingController();
  final _contentController = TextEditingController();
  String _messageType = 'INTERVIEW_INVITE';

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.dispose`，在组件从树中卸载时逐一释放
  // 四个 `TextEditingController` 占用的原生监听资源，彻底杜绝文本编辑器的内存泄漏隐患。
  @override
  void dispose() {
    _nameController.dispose();
    _companyController.dispose();
    _contactController.dispose();
    _contentController.dispose();
    super.dispose();
  }

  /// 执行 Flutter 标准表单声明式校验；校验通过后组装不可变请求对象通知外层提交并清空正文输入框。
  void _submit() {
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
    _contentController.clear();
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.build`，组装专栏骨架、磨砂玻璃表单卡
  // 以及带滚轮防冲突鼠标感知的公开留言墙列表。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（本包自定义 Stage 4 杂志专栏骨架组件）：统一提供「03」序号、标题、
    // 顶部悬浮顶栏安全留白与桌面端右侧一像素分割线。
    return EditorialColumn(
      indexLabel: '03',
      title: '访客留言与邀约',
      subtitle: '发送面试邀约或技术交流留言（直连 sp_svc_visitor 微服务 · 离线自动演示收录）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Column（Flutter 官方垂直线性布局组件）：设置交叉轴拉伸，让上方玻璃表单卡、中间
      // 留言墙统计眉标与下方可滚动留言墙在水平方向严丝合缝对齐。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          // 【Widget】FlspGlassSurface（本包自定义轻量静态磨砂玻璃表面组件）：为输入表单提供稳重的暗色
          // 半透底板，相比悬停浮起卡片更契合需要专注打字的表单场景。
          FlspGlassSurface(
            padding: const EdgeInsets.all(16),
            // 【Widget】Form（Flutter 官方声明式表单管理容器）：通过 `_formKey` 将内部多个可校验输入
            // 框编组，点击提交时一键触发全部字段校验并自动在错误字段下方渲染红色提示语。
            child: Form(
              key: _formKey,
              // 【Widget】Column（Flutter 官方垂直线性布局组件）：自上而下依次排列类型切换行、称呼与
              // 公司并排行、联系方式通栏行、多行正文框以及右对齐提交胶囊按钮。
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: <Widget>[
                  // 【Widget】Row（Flutter 官方水平线性布局组件）：并排展示「面试邀约」与「公开留言」单选胶囊。
                  Row(
                    children: <Widget>[
                      // 【Widget】_TypeChip（本文件私有留言类型单选胶囊组件）：切换提交类型为面试邀约。
                      _TypeChip(
                        label: '面试邀约',
                        selected: _messageType == 'INTERVIEW_INVITE',
                        onTap: () =>
                            setState(() => _messageType = 'INTERVIEW_INVITE'),
                      ),
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：两枚单选胶囊间的 8 像素间距。
                      const SizedBox(width: 8),
                      // 【Widget】_TypeChip（本文件私有留言类型单选胶囊组件）：切换提交类型为公开留言。
                      _TypeChip(
                        label: '公开留言',
                        selected: _messageType == 'GUESTBOOK',
                        onTap: () => setState(() => _messageType = 'GUESTBOOK'),
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：类型切换行与第一排输入框间的 12 像素间隔。
                  const SizedBox(height: 12),
                  // 【Widget】Row（Flutter 官方水平线性布局组件）：将两个短文本字段并排摆放以节省宝贵纵高。
                  Row(
                    children: <Widget>[
                      // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：输入框放入横向 `Row` 时必须使用
                      // `Expanded` 提供有界宽度约束，否则会立刻引发无界宽度布局错误。
                      Expanded(
                        // 【Widget】TextFormField（Flutter 官方可校验文本输入框组件）：内置 `validator` 强校验
                        // 称呼不能为空，提交时由外层 `Form` 统一触发检查。
                        child: TextFormField(
                          controller: _nameController,
                          decoration: const InputDecoration(
                            labelText: '称呼 *',
                            isDense: true,
                          ),
                          validator: (v) => (v == null || v.trim().isEmpty)
                              ? '请输入你的称呼'
                              : null,
                        ),
                      ),
                      // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：两个并排输入框间的 10 像素水平间隔。
                      const SizedBox(width: 10),
                      // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：均分右半栏宽承载可选的公司/团队框。
                      Expanded(
                        // 【Widget】TextFormField（Flutter 官方可校验文本输入框组件）：可选输入字段，不设校验器。
                        child: TextFormField(
                          controller: _companyController,
                          decoration: const InputDecoration(
                            labelText: '公司 / 团队',
                            isDense: true,
                          ),
                        ),
                      ),
                    ],
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：输入行之间的 10 像素垂直留白。
                  const SizedBox(height: 10),
                  // 【Widget】TextFormField（Flutter 官方可校验文本输入框组件）：通栏单行联系方式输入框。
                  TextFormField(
                    controller: _contactController,
                    decoration: const InputDecoration(
                      labelText: '联系方式（邮箱 / 微信 / LinkedIn）',
                      isDense: true,
                    ),
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：联系方式与正文框之间的 10 像素间距。
                  const SizedBox(height: 10),
                  // 【Widget】TextFormField（Flutter 官方可校验文本输入框组件）：两行高度的留言正文框，校验
                  // 至少填写 4 个非空白字符以过滤无意义误触提交。
                  TextFormField(
                    controller: _contentController,
                    maxLines: 2,
                    decoration: const InputDecoration(
                      labelText: '岗位介绍或想说的话 *',
                      isDense: true,
                    ),
                    validator: (v) => (v == null || v.trim().length < 4)
                        ? '请填写至少 4 个字的内容'
                        : null,
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：正文框与提交按钮间的 12 像素垂直间隔。
                  const SizedBox(height: 12),
                  // 【Widget】Align（Flutter 官方单子对齐定位组件）：在拉伸纵列内解除水平拉伸并把提交按钮靠右对齐。
                  Align(
                    alignment: Alignment.centerRight,
                    // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：桌面与 Web 端悬停按钮显示手型光标。
                    child: MouseRegion(
                      cursor: SystemMouseCursors.click,
                      // 【Widget】GestureDetector（Flutter 官方手势识别组件）：提交进行中置空点击回调防止重复提交。
                      child: GestureDetector(
                        onTap: widget.isSubmitting ? null : _submit,
                        // 【Widget】Container（Flutter 官方装饰盒组件）：高饱和青橙渐变全圆角提交按钮底板。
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
                              // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：将加载指示器锁定在 16x16 像素，
                              // 避免提交状态切换时按钮高度发生明显跳变。
                              ? const SizedBox(
                                  width: 16,
                                  height: 16,
                                  // 【Widget】CircularProgressIndicator（Flutter 官方 Material 环形加载进度条）：
                                  // 在异步网络请求执行期间给予用户明确的进行中反馈。
                                  child: CircularProgressIndicator(
                                    strokeWidth: 2,
                                    color: Color(0xFF091114),
                                  ),
                                )
                              // 【Widget】Text（Flutter 官方文本渲染组件）：深曜石黑加粗主操作文案。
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
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：表单卡片与下方留言墙小标题间的 14 像素留白。
          const SizedBox(height: 14),
          // 【Widget】Text（Flutter 官方文本渲染组件）：科技青等宽体展示当前留言墙总条数眉标。
          Text(
            'GUESTBOOK · 精选访客留言 (${widget.messages.length})',
            style: tokens.monoStyle(
              fontSize: 11,
              color: tokens.accentCyan,
              letterSpacing: 1.2,
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：小标题与留言列表之间的 8 像素间距。
          const SizedBox(height: 8),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：将扣除表单与标题后的剩余垂直高度全部交给
          // 内部留言列表，保障 `ListView.separated` 获得有界高度约束并可顺畅滚动。
          Expanded(
            // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：当鼠标移入公开留言墙区域时向上回调
            // `onToggleScrollLock(true)` 暂时锁住外层 3D 滚轮叙事主轴，移出后立即解锁恢复全局翻页。
            child: MouseRegion(
              onEnter: (_) => widget.onToggleScrollLock(true),
              onExit: (_) => widget.onToggleScrollLock(false),
              // 【Widget】ListView.separated（Flutter 官方带均匀分隔的按需懒构建滚动列表）：自动仅在相邻两张
              // 留言卡片之间插入 10 像素间距，免去手写末项边界判断并支持长留言列表高效回收。
              child: ListView.separated(
                padding: EdgeInsets.zero,
                itemCount: widget.messages.length,
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：相邻访客留言卡片之间的 10 像素分隔空白。
                separatorBuilder: (_, _) => const SizedBox(height: 10),
                itemBuilder: (context, index) {
                  final item = widget.messages[index];
                  // 【Widget】GlassCard（本包自定义磨砂玻璃悬停卡片组件）：承托单条公开访客留言或面试邀约。
                  return GlassCard(
                    padding: const EdgeInsets.all(14),
                    borderRadius: 12,
                    // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方呈现访客身份元信息，下方展示正文。
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: <Widget>[
                        // 【Widget】Row（Flutter 官方水平线性布局组件）：依次排列访客称呼、可选所属公司与右端类型标签。
                        Row(
                          children: <Widget>[
                            // 【Widget】Text（Flutter 官方文本渲染组件）：高亮暖米白加粗显示访客称呼。
                            Text(
                              item.visitorName,
                              style: TextStyle(
                                color: tokens.textPrimary,
                                fontSize: 13.5,
                                fontWeight: FontWeight.w600,
                              ),
                            ),
                            if (item.company != null &&
                                item.company!.isNotEmpty) ...<Widget>[
                              // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：称呼与公司名间的 8 像素间距。
                              const SizedBox(width: 8),
                              // 【Widget】Text（Flutter 官方文本渲染组件）：灰蓝等宽体渲染 `@ 公司名` 标识。
                              Text(
                                '@ ${item.company}',
                                style: tokens.monoStyle(
                                  fontSize: 11,
                                  color: tokens.textSecondary,
                                ),
                              ),
                            ],
                            // 【Widget】Spacer（Flutter 官方弹性空白占位组件）：将右侧类型标签稳稳推至卡片右边缘。
                            const Spacer(),
                            // 【Widget】Text（Flutter 官方文本渲染组件）：面试邀约采用暖橙高亮，普通留言采用科技青。
                            Text(
                              item.messageType == 'INTERVIEW_INVITE'
                                  ? '邀约'
                                  : '留言',
                              style: tokens.monoStyle(
                                fontSize: 10.5,
                                color: item.messageType == 'INTERVIEW_INVITE'
                                    ? tokens.accentOrange
                                    : tokens.accentCyan,
                              ),
                            ),
                          ],
                        ),
                        // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：身份元信息行与留言正文间的 6 像素间隔。
                        const SizedBox(height: 6),
                        // 【Widget】Text（Flutter 官方文本渲染组件）：以高可读性行高 1.5 呈现访客留言全文内容。
                        Text(
                          item.content,
                          style: TextStyle(
                            color: tokens.textPrimary.withValues(alpha: 0.86),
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

/// 访客表单消息类型单选胶囊组件：用于在「面试邀约」与「公开留言」两种业务类型之间切换。
class _TypeChip extends StatelessWidget {
  const _TypeChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建带暖橙选中边框的单选胶囊。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector（Flutter 官方手势识别组件）：捕获点击并切换当前选中的消息类型。
    return GestureDetector(
      onTap: onTap,
      // 【Widget】Container（Flutter 官方装饰盒组件）：选中时呈现半透暖橙底板与橙色描边，未选时保持通透灰框。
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
        // 【Widget】Text（Flutter 官方文本渲染组件）：等宽半粗体渲染类型标签文案。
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
