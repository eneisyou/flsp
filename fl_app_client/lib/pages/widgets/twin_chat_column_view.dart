// =============================================================================
// 【L1 文件定位】Stage 4 专栏「04 AI 数字分身」（fl_app_client/lib/pages/widgets/twin_chat_column_view.dart）
// -----------------------------------------------------------------------------
// - 职责：提供面向面试官的实时问答界面——顶部展示 3 枚高频快捷提问胶囊、中部为带滚轮锁与
//   `@Tool` 溯源标签的对话气泡流、底部为玻璃输入框与发送按钮，发问瞬间自动触发左侧 3D 人物
//   光环与呼吸语态联动（经由 `PortfolioShellPage` 的 `BlocSelector` 精准驱动）。
// - 交互与官方组件教学亮点：
//   * `WidgetsBinding.instance.addPostFrameCallback`：等待新消息气泡完成排版布局后，
//     再平滑把 `ScrollController` 滚至底部，彻底规避“刚 `add` 就滚动导致停在上一条消息”的经典时序坑；
//   * `MouseRegion(onEnter/onExit)`：鼠标移入对话流时激活外层 `lockScroll`，保证长对话顺畅翻阅；
//   * `Align` + `ConstrainedBox(maxWidth: ...)`：实现微信/ChatGPT 风格左右分边自适应最大宽气泡。
// - 上下游引用：
//   * 上游挂载：由 `PortfolioShellPage`（桌面端第 4 栏 & 移动端 Tab 3）传入 `onInnerScrollHoverChanged`；
//   * 状态消费：读写 `TwinChatBloc`（`lib/features/twin/bloc/twin_chat_bloc.dart`）；
//   * 对应后端服务：直连 `sp_svc_twin`（8083，Spring AI 2.0 `@Tool` + Resilience4j 熔断降级 + `@RedisHash`）。
// =============================================================================

import 'package:fl_pkg_widget/fl_pkg_widget.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/twin/bloc/twin_chat_bloc.dart';

/// Stage 4 第四专栏「04 AI 数字分身」对话交互组件。
///
/// 采用 `StatefulWidget` 仅在本地持有输入框控制器 `_inputController` 与对话滚动控制器 `_scrollController`，
/// 全部消息历史、思考态 `isSpeaking` 与降级逻辑均托管给事件驱动的 `TwinChatBloc`。
class TwinChatColumnView extends StatefulWidget {
  const TwinChatColumnView({
    super.key,
    required this.onInnerScrollHoverChanged,
  });

  /// 鼠标进出内部对话列表时通知 `PortfolioShellPage` 切换外层 3D 滚轮锁。
  final ValueChanged<bool> onInnerScrollHoverChanged;

  /// 【注解】`@override`：Dart 编译期覆写检查注解（对标 Java `@Override`），绑定聊天控制器状态类。
  @override
  State<TwinChatColumnView> createState() => _TwinChatColumnViewState();
}

class _TwinChatColumnViewState extends State<TwinChatColumnView> {
  final _inputController = TextEditingController();
  final _scrollController = ScrollController();

  // 【注解】`@override`：覆写 `State.dispose`，严格释放文本控制器与滚动控制器防止内存泄漏
  @override
  void dispose() {
    _inputController.dispose();
    _scrollController.dispose();
    super.dispose();
  }

  /// 派发 `TwinChatEvent.questionAsked` 并在新气泡渲染完成后平滑滚动到底部。
  void _sendQuestion([String? preset]) {
    final question = (preset ?? _inputController.text).trim();
    if (question.isEmpty) return;
    context.read<TwinChatBloc>().add(TwinChatEvent.questionAsked(question));
    if (preset == null) {
      _inputController.clear();
    }
    // 【关键帧回调】等待本帧新气泡布局完成后再读取 `maxScrollExtent`，避免滚不到最新一条消息
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_scrollController.hasClients) {
        _scrollController.animateTo(
          _scrollController.position.maxScrollExtent + 120,
          duration: const Duration(milliseconds: 280),
          curve: Curves.easeOutCubic,
        );
      }
    });
  }

  // 【注解】`@override`：覆写 `State.build`，组装专栏外壳、快捷提问流、对话消息流与底部玻璃输入栏
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（自定义 `fl_pkg_widget` 杂志专栏统一骨架）：作为最末一栏关闭右侧分割线（`showRightDivider: false`）
    return EditorialColumn(
      indexLabel: '04',
      title: 'AI 数字分身',
      subtitle: 'Spring AI 2.0 实时查库对话 · 回复时联动左侧 3D 人物呼吸与语态微动',
      showRightDivider: false,
      // 【Widget】child（`EditorialColumn.child`）：受 `BlocBuilder<TwinChatBloc, TwinChatState>` 驱动的聊天交互区
      // 【Widget】BlocBuilder<TwinChatBloc, TwinChatState>（flutter_bloc 状态渲染组件）
      // - 原理：订阅对话消息列表与 `isSpeaking` 思考态，有新气泡或状态翻转时仅重绘本聊天专栏，绝不影响其他专栏。
      child: BlocBuilder<TwinChatBloc, TwinChatState>(
        builder: (context, state) {
          // 【Widget】Column（官方垂直线性布局组件）：自上而下排布“快捷提问芯片流 -> 弹性滚动对话流 -> 固定底部输入栏”
          return Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            // 【Widget】children（`Column.children`）：快捷胶囊区 -> 间隔 -> 撑满中部的气泡列表 -> 底部输入条
            children: <Widget>[
              // 3 枚面试官高频快捷提问胶囊
              // 【Widget】Wrap（官方流式自动换行布局组件）
              // - 原理：长问题文案胶囊在窄栏自动换行排布，杜绝水平溢出并统一控制 `8px` 横纵间距。[规范]
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: <Widget>[
                  for (final q in TwinChatBloc.presetQuestions)
                    // 【Widget】MouseRegion（官方鼠标悬停感知组件）：桌面/Web 悬停切换手型光标
                    MouseRegion(
                      cursor: SystemMouseCursors.click,
                      // 【Widget】GestureDetector（官方手势识别器）：AI 回复中置空 `onTap` 防止连点重入，空闲时直接发问
                      child: GestureDetector(
                        onTap: state.isSpeaking ? null : () => _sendQuestion(q),
                        // 【Widget】Container（官方装饰盒）：全圆角暗底青框快捷问题胶囊
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 11,
                            vertical: 6,
                          ),
                          decoration: BoxDecoration(
                            borderRadius: BorderRadius.circular(999),
                            color: tokens.panelCardSurface,
                            border: Border.all(
                              color: tokens.accentCyan.withValues(alpha: 0.34),
                            ),
                          ),
                          // 【Widget】Row（官方水平线性布局组件）：`MainAxisSize.min` 紧包闪电图标与快捷问题文案
                          child: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: <Widget>[
                              // 【Widget】Icon（官方矢量图标组件）：暖橙闪电图标强调“一键直问”
                              Icon(
                                Icons.bolt_rounded,
                                size: 13,
                                color: tokens.accentOrange,
                              ),
                              // 【Widget】SizedBox（官方固定间距盒）：图标与问题文字之间的 4px 间距
                              const SizedBox(width: 4),
                              // 【Widget】Text（官方文本组件）：渲染单条快捷提问内容
                              Text(
                                q,
                                style: TextStyle(
                                  color: tokens.textPrimary.withValues(
                                    alpha: 0.90,
                                  ),
                                  fontSize: 12,
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                ],
              ),
              // 【Widget】SizedBox：快捷提问区与对话列表之间的 14px 垂直留白
              const SizedBox(height: 14),
              // 带悬停滚轮锁的可滚动对话历史区
              // 【Widget】Expanded（官方弹性撑满子项）：占据上方快捷区与底部输入栏之间的全部可用高度，为 `ListView` 提供有界约束 [强制]
              Expanded(
                // 【Widget】MouseRegion：鼠标进入对话区回调 `true` 锁住外层 3D 滚轮主轴，移出后解锁 [规范]
                child: MouseRegion(
                  onEnter: (_) => widget.onInnerScrollHoverChanged(true),
                  onExit: (_) => widget.onInnerScrollHoverChanged(false),
                  // 【Widget】ListView.separated（官方带均匀分隔的按需懒构建滚动列表）
                  // - 原理：绑定 `_scrollController` 实现发问后自动平滑滚底；当 `state.isSpeaking` 为真时在尾部额外多渲染 1 项思考指示器。[规范]
                  child: ListView.separated(
                    controller: _scrollController,
                    padding: const EdgeInsets.only(bottom: 12),
                    itemCount: state.messages.length + (state.isSpeaking ? 1 : 0),
                    // 【Widget】SizedBox：相邻对话气泡之间的 12px 垂直间距
                    separatorBuilder: (_, _) => const SizedBox(height: 12),
                    itemBuilder: (context, index) {
                      if (index == state.messages.length) {
                        // 【Widget】_ThinkingIndicator（本文件私有 AI 思考中提示气泡）：仅在等待回复期间挂载于列表末尾
                        return _ThinkingIndicator(tokens: tokens);
                      }
                      final msg = state.messages[index];
                      // 【Widget】_ChatBubble（本文件私有消息气泡）：按 `msg.isUser` 渲染右侧渐变用户气泡或左侧玻璃 AI 气泡
                      return _ChatBubble(message: msg);
                    },
                  ),
                ),
              ),
              // 【Widget】SizedBox：对话流与底部输入栏之间的 10px 间距
              const SizedBox(height: 10),
              // 磨砂玻璃风格消息输入条
              // 【Widget】Container：统一包裹文本输入框与发送按钮的圆角玻璃外框
              Container(
                padding: const EdgeInsets.all(6),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(14),
                  color: tokens.panelCardSurface,
                  border: Border.all(color: tokens.panelCardBorder),
                ),
                // 【Widget】Row：左侧弹性文本输入框 + 右侧固定尺寸发送按钮
                child: Row(
                  children: <Widget>[
                    // 【Widget】Expanded：为 `TextField` 分配除发送按钮外的全部剩余水平宽度，避免在 `Row` 内触发无限宽异常 [强制]
                    Expanded(
                      // 【Widget】TextField（Flutter 官方轻量文本输入框）
                      // - 原理：聊天输入条仅需回车发送（`onSubmitted`），不需要多字段联动校验，因此用比 `TextFormField` 更轻量的 `TextField`；
                      //   去掉默认下划线边框（`InputBorder.none`）使其无缝融入外层自定义玻璃框。[取舍]
                      child: TextField(
                        controller: _inputController,
                        onSubmitted: (_) => _sendQuestion(),
                        style: TextStyle(
                          color: tokens.textPrimary,
                          fontSize: 14,
                        ),
                        decoration: InputDecoration(
                          hintText: '问我关于项目架构、Java 25 或面试安排的问题...',
                          border: InputBorder.none,
                          enabledBorder: InputBorder.none,
                          focusedBorder: InputBorder.none,
                          filled: false,
                          contentPadding: const EdgeInsets.symmetric(
                            horizontal: 12,
                            vertical: 10,
                          ),
                        ),
                      ),
                    ),
                    // 【Widget】MouseRegion：发送按钮悬停切换手型光标
                    MouseRegion(
                      cursor: SystemMouseCursors.click,
                      // 【Widget】GestureDetector：AI 思考期间禁用点击防重入，空闲时发送当前输入问题
                      child: GestureDetector(
                        onTap: state.isSpeaking ? null : _sendQuestion,
                        // 【Widget】Container：青橙渐变圆角发送按钮底板
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                            horizontal: 14,
                            vertical: 10,
                          ),
                          decoration: BoxDecoration(
                            borderRadius: BorderRadius.circular(10),
                            gradient: tokens.topBarCtaGradient,
                          ),
                          // 【Widget】Icon：高对比深黑纸飞机发送图标
                          child: const Icon(
                            Icons.send_rounded,
                            size: 16,
                            color: Color(0xFF091114),
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

/// 单条聊天气泡组件：用户提问靠右呈现青橙渐变气泡，AI 回复靠左呈现玻璃卡片并附带 `@Tool` 溯源徽标。
class _ChatBubble extends StatelessWidget {
  const _ChatBubble({required this.message});

  final TwinChatMessage message;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，按发送角色分支渲染左右对称气泡
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    if (message.isUser) {
      // 【Widget】Align（官方单子对齐组件）：将用户提问气泡右对齐，同时解除 `ListView` 施加的默认满宽紧约束 [规范]
      return Align(
        alignment: Alignment.centerRight,
        // 【Widget】ConstrainedBox（官方盒约束限制组件）：封顶用户气泡最大宽度 `420px`，短句紧贴内容、长句自动折行
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          // 【Widget】Container：青橙渐变圆角用户消息气泡壳
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(16),
              gradient: tokens.topBarCtaGradient,
            ),
            // 【Widget】Text：深黑加粗用户提问正文
            child: Text(
              message.text,
              style: const TextStyle(
                color: Color(0xFF091114),
                fontSize: 13.5,
                fontWeight: FontWeight.w600,
                height: 1.45,
              ),
            ),
          ),
        ),
      );
    }

    // 【Widget】Align：将 AI 数字分身回复气泡左对齐展示
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】ConstrainedBox：封顶 AI 长文回答气泡最大宽度 `500px`，兼顾代码/架构说明信息量与阅读舒适度
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 500),
        // 【Widget】FlspGlassSurface（自定义 `fl_pkg_widget` 静态磨砂玻璃表面）：承托 AI 回复气泡底板
        child: FlspGlassSurface(
          padding: const EdgeInsets.all(14),
          borderRadius: 14,
          // 【Widget】Column：上方可选的 `@Tool` 溯源标签流 + 下方 AI 回答正文
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              if (message.toolsUsed.isNotEmpty) ...<Widget>[
                // 【Widget】Wrap：自动折行排列本轮回答触发的全部后端 Spring AI `@Tool` 徽标
                Wrap(
                  spacing: 6,
                  runSpacing: 4,
                  children: <Widget>[
                    for (final tool in message.toolsUsed)
                      // 【Widget】Container：半透青底 + 青框微型工具溯源徽标
                      Container(
                        padding: const EdgeInsets.symmetric(
                          horizontal: 7,
                          vertical: 2,
                        ),
                        decoration: BoxDecoration(
                          borderRadius: BorderRadius.circular(6),
                          color: tokens.accentCyan.withValues(alpha: 0.14),
                          border: Border.all(
                            color: tokens.accentCyan.withValues(alpha: 0.36),
                          ),
                        ),
                        // 【Widget】Text：等宽体呈现 `@Tool <toolName>` 后端调用溯源凭证
                        child: Text(
                          '@Tool $tool',
                          style: tokens.monoStyle(
                            fontSize: 10,
                            color: tokens.accentCyan,
                          ),
                        ),
                      ),
                  ],
                ),
                // 【Widget】SizedBox：`@Tool` 标签区与回复正文之间的 8px 间距
                const SizedBox(height: 8),
              ],
              // 【Widget】Text：宽松行高（1.6）AI 数字分身回答正文
              Text(
                message.text,
                style: TextStyle(
                  color: tokens.textPrimary.withValues(alpha: 0.92),
                  fontSize: 13.5,
                  height: 1.6,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// AI 数字分身思考中占位指示气泡：请求 `sp_svc_twin` 期间挂载于聊天流底部，与左侧 3D 光环同步呼吸。
class _ThinkingIndicator extends StatelessWidget {
  const _ThinkingIndicator({required this.tokens});

  final FlspThemeTokens tokens;

  // 【注解】`@override`：覆写 `StatelessWidget.build`，构建左对齐的微型加载气泡
  @override
  Widget build(BuildContext context) {
    // 【Widget】Align：左对齐展示思考状态气泡，与 AI 回复同侧呼应
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】FlspGlassSurface：磨砂玻璃底板包裹加载指示器与状态文案
      child: FlspGlassSurface(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        borderRadius: 12,
        // 【Widget】Row：`MainAxisSize.min` 紧包环形加载圈与提示语
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】SizedBox：将 `CircularProgressIndicator` 精确约束在 `14x14` 像素尺寸内
            SizedBox(
              width: 14,
              height: 14,
              // 【Widget】CircularProgressIndicator（官方 Material 环形加载器）：科技青细描边旋转动画，指示后端推理进行中
              child: CircularProgressIndicator(
                strokeWidth: 2,
                color: tokens.accentCyan,
              ),
            ),
            // 【Widget】SizedBox：加载圈与思考提示文案间的 10px 水平间距
            const SizedBox(width: 10),
            // 【Widget】Text：科技青等宽体“正在检索简历”实时状态说明
            Text(
              '数字分身正在检索简历并组织回答...',
              style: tokens.monoStyle(
                fontSize: 11.5,
                color: tokens.accentCyan,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
