// =============================================================================
// 【L1 文件定位】Stage 4 专栏「03 访客留言与邀约」（fl_app_client/lib/pages/widgets/visitor_column_view.dart）
// -----------------------------------------------------------------------------
// - 职责：提供面向面试官与访客的留言/面试邀约提交表单，以及实时展示的公开留言墙，
//   并在鼠标悬停于留言列表时通知外层锁定 3D 滚轮主轴，实现嵌套滚轮零冲突体验。
// - 官方组件与状态管理教学亮点：
//   * **Bloc 四件套 #4 · `BlocConsumer<VisitorCubit, VisitorState>`**：
//     二合一合并 `listener`（`listenWhen` 精准捕捉一次性 `feedbackMessage` 弹出 `SnackBar`）
//     与 `builder`（驱动按钮加载态与留言列表渲染）；
//   * **`Form` + `GlobalKey<FormState>` + `TextFormField.validator`**：Flutter 标准声明式表单校验，
//     并在 `dispose()` 严格释放 4 个 `TextEditingController` 防止内存泄漏；
//   * **`MouseRegion(onEnter/onExit)`**：鼠标进入留言列表时打开外层 `lockScroll`，保证长列表丝滑翻阅。
// - 上下游引用：
//   * 上游挂载：由 `PortfolioShellPage`（桌面端第 3 栏 & 移动端 Tab 2）传入 `onInnerScrollHoverChanged`；
//   * 状态消费：读写 `VisitorCubit`（`lib/features/visitor/cubit/visitor_cubit.dart`）；
//   * 对应后端服务：直连 `sp_svc_visitor`（8082，Java 25 虚拟线程 + `ScopedValue` + `POST/GET /api/v1/visitor/messages`）。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/visitor/cubit/visitor_cubit.dart';

/// Stage 4 第三专栏「03 访客留言与邀约」交互组件。
///
/// 采用 `StatefulWidget` 持有 `GlobalKey<FormState>` 与 4 个输入框控制器（生命周期严格绑定本组件），
/// 业务状态（留言列表、提交中态、一次性反馈消息）则统一交由 `VisitorCubit` 管理。
class VisitorColumnView extends StatefulWidget {
  const VisitorColumnView({
    super.key,
    required this.onInnerScrollHoverChanged,
    this.showRightDivider = true,
  });

  /// 鼠标进出内部留言墙列表时回调给 `PortfolioShellPage`，用于动态开关外层 3D 滚轮锁。
  final ValueChanged<bool> onInnerScrollHoverChanged;
  final bool showRightDivider;

  /// 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），创建表单与输入控制器状态对象。
  @override
  State<VisitorColumnView> createState() => _VisitorColumnViewState();
}

class _VisitorColumnViewState extends State<VisitorColumnView> {
  // 表单校验全局键：提交时统一调用 `_formKey.currentState?.validate()` 触发所有 `TextFormField.validator`
  final _formKey = GlobalKey<FormState>();
  final _nameController = TextEditingController();
  final _companyController = TextEditingController();
  final _contactController = TextEditingController();
  final _contentController = TextEditingController();
  String _messageType = 'INTERVIEW_INVITE';

  // 【注解】`@override`：覆写 `State.dispose`，严格释放 4 个 `TextEditingController` 底层监听资源防止内存泄漏
  @override
  void dispose() {
    _nameController.dispose();
    _companyController.dispose();
    _contactController.dispose();
    _contentController.dispose();
    super.dispose();
  }

  /// 执行声明式表单校验并通过 `VisitorCubit.submitMessage` 提交数据，随后清空正文框。
  void _submit() {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    // 【Cubit 直调对比】直接调用语义方法 submitMessage，无需像 Bloc 一样额外封装并 add(Event)
    context.read<VisitorCubit>().submitMessage(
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

  // 【注解】`@override`：覆写 `State.build`，组装专栏骨架、`BlocConsumer`、校验表单与可滚动留言墙
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（自定义 `fl_pkg_widget` 杂志专栏统一骨架）：承载「03」序号、标题与右侧分割线
    return EditorialColumn(
      indexLabel: '03',
      title: '访客留言与邀约',
      subtitle: '发送面试邀约或技术交流留言（直连 sp_svc_visitor · Cubit 状态管理）',
      showRightDivider: widget.showRightDivider,
      // 【Widget】child（`EditorialColumn.child`）：专栏内容整体托管给 `BlocConsumer`
      // 【Widget】BlocConsumer<VisitorCubit, VisitorState>（flutter_bloc 二合一消费组件 · 四件套 #4）
      // - 原理：将 `BlocListener`（一次性副作用：弹 `SnackBar` 并清零 `feedbackMessage`）与
      //   `BlocBuilder`（声明式 UI 渲染：按钮加载态 + 留言墙列表）合并为单个组件，消除双层嵌套样板。
      // - 选型对比：[规范] 当同一块区域既需要响应一次性 Toast/导航、又需要根据状态重绘界面时，首选 `BlocConsumer`！
      child: BlocConsumer<VisitorCubit, VisitorState>(
        listenWhen: (prev, curr) =>
            prev.feedbackMessage != curr.feedbackMessage &&
            curr.feedbackMessage != null,
        listener: (context, state) {
          final msg = state.feedbackMessage;
          if (msg != null) {
            // 【Widget】SnackBar（官方底部悬浮轻提示）：反馈表单提交成功或演示模式收录结果
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(
                // 【Widget】Text（官方文本组件）：显示一次性操作反馈文案
                content: Text(msg),
                behavior: SnackBarBehavior.floating,
              ),
            );
            // 立即清空一次性反馈字段，杜绝页面重建时重复弹窗
            context.read<VisitorCubit>().clearFeedback();
          }
        },
        builder: (context, state) {
          // 【Widget】Column（官方垂直线性布局组件）
          // - 原理：`CrossAxisAlignment.stretch` 令上方玻璃表单卡、小节标题与下方弹性留言列表横向对齐撑满栏宽。
          return Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            // 【Widget】children（`Column.children`）：留言提交表单卡 -> 标题 -> `Expanded` 滚动留言墙
            children: <Widget>[
              // 【Widget】FlspGlassSurface（自定义 `fl_pkg_widget` 静态磨砂玻璃表面）
              // - 原理：为表单区块提供与全站一致的暗色半透玻璃质感与圆角描边；表单需稳重输入，故选用无悬停浮起的版本。[取舍]
              FlspGlassSurface(
                padding: const EdgeInsets.all(16),
                // 【Widget】Form（Flutter 官方声明式表单容器）
                // - 原理：通过 `_formKey` 将内部全部 `TextFormField` 编组管理，调用 `validate()` 一键校验并就地渲染红字报错，
                //   比手写零散 `if` 判断和错误状态变量简洁可靠得多。[规范]
                child: Form(
                  key: _formKey,
                  // 【Widget】Column：纵向依次排布类型切换行、称呼+公司行、联系方式、正文框与右对齐提交按钮
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: <Widget>[
                      // 【Widget】Row（官方水平线性布局组件）：并排展示“面试邀约”与“公开留言”两个单选类型芯片
                      Row(
                        children: <Widget>[
                          // 【Widget】_TypeChip（本文件私有类型单选芯片）：选中“面试邀约”类型
                          _TypeChip(
                            label: '面试邀约',
                            selected: _messageType == 'INTERVIEW_INVITE',
                            onTap: () => setState(
                              () => _messageType = 'INTERVIEW_INVITE',
                            ),
                          ),
                          // 【Widget】SizedBox（官方固定间距盒）：两枚类型芯片之间的 8px 水平留白
                          const SizedBox(width: 8),
                          // 【Widget】_TypeChip：选中“公开留言”类型
                          _TypeChip(
                            label: '公开留言',
                            selected: _messageType == 'GUESTBOOK',
                            onTap: () =>
                                setState(() => _messageType = 'GUESTBOOK'),
                          ),
                        ],
                      ),
                      // 【Widget】SizedBox：类型行与第一排输入框之间的 12px 间距
                      const SizedBox(height: 12),
                      // 【Widget】Row：将“称呼”与“公司/团队”两个短字段并排放置，节省纵向空间
                      Row(
                        children: <Widget>[
                          // 【Widget】Expanded（官方弹性撑满子项）：`TextField`/`TextFormField` 默认要求有界宽度，放入 `Row` 必须包 `Expanded` 防溢出异常 [强制]
                          Expanded(
                            // 【Widget】TextFormField（Flutter 官方可校验文本输入框）
                            // - 原理：内置 `FormField` 包装，支持 `validator` 接入外层 `Form.validate()` 统一校验；此处强校验称呼非空。[规范]
                            child: TextFormField(
                              controller: _nameController,
                              decoration: const InputDecoration(
                                labelText: '称呼 *',
                                isDense: true,
                              ),
                              validator: (v) =>
                                  (v == null || v.trim().isEmpty)
                                  ? '请输入你的称呼'
                                  : null,
                            ),
                          ),
                          // 【Widget】SizedBox：并排输入框之间的 10px 水平间距
                          const SizedBox(width: 10),
                          // 【Widget】Expanded：均分另一半行宽承载可选的“公司/团队”输入框
                          Expanded(
                            // 【Widget】TextFormField：可选字段输入框（不设 `validator`，允许留空）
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
                      // 【Widget】SizedBox：表单行之间的 10px 垂直间距
                      const SizedBox(height: 10),
                      // 【Widget】TextFormField：单行通栏联系方式输入框（邮箱 / 微信 / LinkedIn，选填）
                      TextFormField(
                        controller: _contactController,
                        decoration: const InputDecoration(
                          labelText: '联系方式（邮箱 / 微信 / LinkedIn）',
                          isDense: true,
                        ),
                      ),
                      // 【Widget】SizedBox：联系方式与正文框之间的 10px 垂直间距
                      const SizedBox(height: 10),
                      // 【Widget】TextFormField：2 行多行正文输入框，通过 `validator` 校验至少输入 4 个有效字符
                      TextFormField(
                        controller: _contentController,
                        maxLines: 2,
                        decoration: const InputDecoration(
                          labelText: '岗位介绍或想说的话 *',
                          isDense: true,
                        ),
                        validator: (v) =>
                            (v == null || v.trim().length < 4)
                            ? '请填写至少 4 个字的内容'
                            : null,
                      ),
                      // 【Widget】SizedBox：正文框与提交按钮之间的 12px 垂直间距
                      const SizedBox(height: 12),
                      // 【Widget】Align（官方单子对齐组件）：在 `CrossAxisAlignment.stretch` 列中打破拉伸，将渐变提交胶囊精准右对齐
                      Align(
                        alignment: Alignment.centerRight,
                        // 【Widget】MouseRegion（官方鼠标悬停感知组件）：桌面/Web 端悬停按钮切换手型光标
                        child: MouseRegion(
                          cursor: SystemMouseCursors.click,
                          // 【Widget】GestureDetector（官方手势识别器）：提交中（`state.isSubmitting == true`）置空 `onTap` 防止重复提交
                          child: GestureDetector(
                            onTap: state.isSubmitting ? null : _submit,
                            // 【Widget】Container（官方装饰盒）：青橙渐变全圆角胶囊按钮外观
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                horizontal: 18,
                                vertical: 9,
                              ),
                              decoration: BoxDecoration(
                                borderRadius: BorderRadius.circular(999),
                                gradient: tokens.topBarCtaGradient,
                              ),
                              child: state.isSubmitting
                                  // 【Widget】SizedBox：将环形加载指示器约束在 `16x16` 防止按钮高度跳变
                                  ? const SizedBox(
                                      width: 16,
                                      height: 16,
                                      // 【Widget】CircularProgressIndicator（官方 Material 环形加载进度条）
                                      // - 原理：提交请求进行中向用户提供即时异步反馈，细描边 `strokeWidth: 2` 适配紧凑按钮尺寸。[规范]
                                      child: CircularProgressIndicator(
                                        strokeWidth: 2,
                                        color: Color(0xFF091114),
                                      ),
                                    )
                                  // 【Widget】Text：高对比深黑粗体按钮文案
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
              // 【Widget】SizedBox：表单卡与下方留言墙小标题之间的 14px 垂直间距
              const SizedBox(height: 14),
              // 【Widget】Text：青色等宽体展示精选留言墙计数眉标
              Text(
                'GUESTBOOK · 精选访客留言 (${state.messages.length})',
                style: tokens.monoStyle(
                  fontSize: 11,
                  color: tokens.accentCyan,
                  letterSpacing: 1.2,
                ),
              ),
              // 【Widget】SizedBox：眉标与留言列表之间的 8px 间距
              const SizedBox(height: 8),
              // 【Widget】Expanded：将剩余全部垂直空间分配给内部可滚动留言墙，确保 `ListView.separated` 获得有界高度 [强制]
              Expanded(
                // 【Widget】MouseRegion：核心滚轮锁触发器——鼠标进入留言墙时回调 `true` 锁住外层 3D 主轴，移出时恢复 `false`！[规范]
                child: MouseRegion(
                  onEnter: (_) => widget.onInnerScrollHoverChanged(true),
                  onExit: (_) => widget.onInnerScrollHoverChanged(false),
                  // 【Widget】ListView.separated（官方带分隔项的按需懒加载列表）
                  // - 原理：相比 `ListView.builder` 手动在每个 item 底部加 `margin`（还要特判最后一项不加间距），
                  //   `.separated` 自动仅在相邻两项之间插入 `10px` 间隔，代码更整洁且支持长列表懒回收。[规范]
                  child: ListView.separated(
                    padding: EdgeInsets.zero,
                    itemCount: state.messages.length,
                    // 【Widget】SizedBox：相邻留言卡片之间的 10px 均匀分隔空白
                    separatorBuilder: (_, _) => const SizedBox(height: 10),
                    itemBuilder: (context, index) {
                      final item = state.messages[index];
                      // 【Widget】GlassCard（自定义 `fl_pkg_widget` 悬停微浮起玻璃卡片）：承托单条访客留言或面试邀约
                      return GlassCard(
                        padding: const EdgeInsets.all(14),
                        borderRadius: 12,
                        // 【Widget】Column：上方元信息行（称呼、公司、类型标签）+ 下方留言正文
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: <Widget>[
                            // 【Widget】Row：单行排列访客称呼、可选公司名，并以 `Spacer` 将类型标签推至最右侧
                            Row(
                              children: <Widget>[
                                // 【Widget】Text：高亮加粗访客称呼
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
                                  // 【Widget】SizedBox：称呼与公司名间的 8px 间距
                                  const SizedBox(width: 8),
                                  // 【Widget】Text：灰蓝等宽 `@ 公司名` 标识
                                  Text(
                                    '@ ${item.company}',
                                    style: tokens.monoStyle(
                                      fontSize: 11,
                                      color: tokens.textSecondary,
                                    ),
                                  ),
                                ],
                                // 【Widget】Spacer（官方弹性占位）：占满中间剩余宽度，把右侧“邀约/留言”标签对齐到卡片右边缘
                                const Spacer(),
                                // 【Widget】Text：按类型区分颜色（面试邀约用暖橙，普通留言用科技青）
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
                            // 【Widget】SizedBox：元信息行与留言正文之间的 6px 间距
                            const SizedBox(height: 6),
                            // 【Widget】Text：高可读性留言正文段落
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
          );
        },
      ),
    );
  }
}

/// 表单消息类型切换胶囊（“面试邀约” / “公开留言”）。
class _TypeChip extends StatelessWidget {
  const _TypeChip({
    required this.label,
    required this.selected,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final VoidCallback onTap;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建暖橙高亮单选胶囊
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;
    // 【Widget】GestureDetector：捕获点击切换表单 `_messageType`
    return GestureDetector(
      onTap: onTap,
      // 【Widget】Container：按 `selected` 渲染半透暖橙底 + 橙色描边或透明底 + 细灰框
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
        // 【Widget】Text：等宽体标签文案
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
