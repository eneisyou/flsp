// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「04 AI 数字分身」（fl_pkg_widget/lib/src/views/twin_chat_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件负责展示「04 AI 数字分身」对话专栏，包含右上角重置按钮、顶部快捷推荐提问胶囊、
//   中部带滚轮防冲突感知与 `@Tool` 工具标签的气泡消息流，以及底部玻璃输入栏。
//   每当新消息进入或开始思考时，统一在帧末回调 `addPostFrameCallback` 里平滑滚到底部，
//   确保最新气泡已经完成排版后再读取滚动高度。
// - 【依赖来源】
//   * `messages`（`TwinChatEntry` 列表）、`isThinking`、`suggestedQuestions` 来自 `PortfolioShellView` 传入的状态快照；
//   * `onSendQuestion`、`onResetConversation` 由外层页面接到 Bloc/Cubit/Riverpod 的 AI 状态控制器；
//   * `onToggleScrollLock` 由 `PortfolioShellView` 传入，用来在鼠标悬停于聊天流时锁住外层 3D 滚轮。
// - 【调用链路】
//   `PortfolioShellView`（桌面第 4 栏 / 移动第 4 个标签页）──▶ `TwinChatSectionView`
//   ──▶ `EditorialColumn` + `_ChatBubble` + `_ThinkingIndicator`。
// - 【数据流向】
//   多轮消息记录与思考态向下流入渲染；用户点击快捷提问、输入回车或重置对话时，通过回调回传外层状态层处理。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../components/editorial_column.dart';
import '../testing/flsp_test_keys.dart';
import '../theme/flsp_theme.dart';

// 【分区】04 AI 数字分身共享专栏视图

/// Stage 4 第四专栏「04 AI 数字分身」纯展示共享对话视图。
///
/// 【作用与原理】组件内部只持有纯界面交互控制器（输入框 `_inputController` 与消息滚动控制器 `_scrollController`），
/// 业务消息历史、思考状态、快捷问题及发问/重置动作全部由外部通过参数和回调提供。
class TwinChatSectionView extends StatefulWidget {
  /// 创建 AI 数字分身共享专栏视图，接收消息列表、思考态、快捷问题及发送、重置和滚轮锁回调。
  const TwinChatSectionView({
    super.key,
    required this.messages,
    required this.isThinking,
    required this.suggestedQuestions,
    required this.onSendQuestion,
    required this.onResetConversation,
    required this.onToggleScrollLock,
    this.showRightDivider = false,
  });

  /// 当前会话的全部不可变消息记录，按时间顺序依次渲染用户提问与数字分身回复。
  final List<TwinChatEntry> messages;

  /// 数字分身是否正在检索简历并组织回答；为 `true` 时在列表末尾显示思考气泡并禁用重复发送。
  final bool isThinking;

  /// 显示在聊天流上方的快捷推荐问题列表，方便一键发问。
  final List<String> suggestedQuestions;

  /// 用户点击快捷问题或提交输入框内容时触发的回调，传入去除首尾空白后的问题文本。
  final ValueChanged<String> onSendQuestion;

  /// 用户点击右上角重置按钮时触发的回调，用于清空历史对话并恢复欢迎气泡。
  final VoidCallback onResetConversation;

  /// 鼠标移入或移出中部聊天列表时触发的回调，用来通知外层启停 3D 主轴滚轮锁。
  final ValueChanged<bool> onToggleScrollLock;

  /// 是否在桌面端右侧绘制 1 像素青橙渐变细竖线，作为最末一栏默认为 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置注解）：覆写 `StatefulWidget.createState`，创建持有文本输入与滚动控制器的私有 State。
  @override
  State<TwinChatSectionView> createState() => _TwinChatSectionViewState();
}

class _TwinChatSectionViewState extends State<TwinChatSectionView> {
  final _inputController = TextEditingController();
  final _scrollController = ScrollController();

  // 【注解】@override（Dart 内置注解）：覆写 `State.didUpdateWidget`，当新消息加入或进入思考态时预约帧末滚到底部，
  // 这样从项目详情页跨栏一键追问时也能自动看到最新回复。
  @override
  void didUpdateWidget(covariant TwinChatSectionView oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.messages.length != oldWidget.messages.length ||
        (widget.isThinking && !oldWidget.isThinking)) {
      _scrollToBottomNextFrame();
    }
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.dispose`，及时释放文本和滚动控制器，避免页面卸载后内存泄漏。
  @override
  void dispose() {
    _inputController.dispose();
    _scrollController.dispose();
    super.dispose();
  }

  /// 等当前帧的新气泡完成布局后再平滑滚到底部，避免提前读取尚未更新的旧 `maxScrollExtent`。
  void _scrollToBottomNextFrame() {
    // 【避坑提醒】不能在刚插入新消息时立刻调用 `_scrollController.animateTo`，因为新气泡还没排版出来，
    // 必须放在 `addPostFrameCallback` 里并先检查 `mounted` 和 `hasClients`。
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || !_scrollController.hasClients) return;
      _scrollController.animateTo(
        _scrollController.position.maxScrollExtent + 120,
        duration: const Duration(milliseconds: 280),
        curve: Curves.easeOutCubic,
      );
    });
  }

  /// 校验非空问题并触发 `onSendQuestion`，随后清空手动输入框并预约帧末自动滚底。
  void _sendQuestion([String? preset]) {
    if (widget.isThinking) return;
    final question = (preset ?? _inputController.text).trim();
    if (question.isEmpty) return;
    widget.onSendQuestion(question);
    if (preset == null) {
      _inputController.clear();
    }
    _scrollToBottomNextFrame();
  }

  // 【注解】@override（Dart 内置注解）：覆写 `State.build`，组装专栏容器、重置按钮、推荐提问胶囊流、聊天消息列表与底部输入栏。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：提供「04」编号、标题、顶部安全留白与右上角重置按钮槽位。
    return EditorialColumn(
      indexLabel: '04',
      title: 'AI 数字分身',
      subtitle: 'Spring AI 2.0 实时查库对话 · 回复时联动左侧 3D 人物呼吸与语态微动',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Tooltip（Flutter 官方悬停文字提示组件）：鼠标停在重置按钮上时显示「重置对话」提示。
      trailingHeader: Tooltip(
        message: '重置对话',
        // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：空闲时显示手型光标，思考中切回默认箭头。
        child: MouseRegion(
          cursor: widget.isThinking
              ? SystemMouseCursors.basic
              : SystemMouseCursors.click,
          // 【Widget】GestureDetector（Flutter 官方手势识别组件）：思考中置空回调防止中途打断正在生成的回答。
          child: GestureDetector(
            key: FlspTestKeys.twinResetButton,
            onTap: widget.isThinking ? null : widget.onResetConversation,
            // 【Widget】Container（Flutter 官方装饰容器）：半透明玻璃圆角胶囊包裹刷新图标与「重置」文字。
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(999),
                color: tokens.panelCardSurface,
                border: Border.all(
                  color: tokens.accentCyan.withValues(alpha: 0.30),
                ),
              ),
              // 【Widget】Row（Flutter 官方水平线性布局）：紧贴并排刷新图标与「重置」等宽文字。
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Icon（Flutter 官方矢量图标组件）：旋转刷新图标表达清空对话语义。
                  Icon(
                    Icons.refresh_rounded,
                    size: 13,
                    color: tokens.accentCyan,
                  ),
                  // 【Widget】SizedBox（Flutter 官方固定留白盒）：图标与文字之间的 4 像素间距。
                  const SizedBox(width: 4),
                  // 【Widget】Text（Flutter 官方文本组件）：荧光青小号等宽文字标注重置操作。
                  Text(
                    '重置',
                    style: tokens.monoStyle(
                      fontSize: 10.5,
                      color: tokens.accentCyan,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
      // 【Widget】Column（Flutter 官方垂直线性布局）：顶部放推荐问题胶囊，中部弹性区域放消息列表，底部贴底放输入栏。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          // 【Widget】Wrap（Flutter 官方流式换行布局）：按 8 像素间距排布推荐提问胶囊，窄屏自动折行绝不溢出。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              for (var i = 0; i < widget.suggestedQuestions.length; i++)
                // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：悬停在推荐提问胶囊上时切为手型光标。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：AI 思考期间置空回调防止重复点击。
                  child: GestureDetector(
                    key: FlspTestKeys.twinSuggestionChip(i),
                    onTap: widget.isThinking
                        ? null
                        : () => _sendQuestion(widget.suggestedQuestions[i]),
                    // 【Widget】Container（Flutter 官方装饰容器）：深青半透明底色加淡青细描边的圆角提问胶囊。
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
                      // 【Widget】Row（Flutter 官方水平线性布局）：紧贴并排闪电图标和推荐问题文本。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：暖日落橙闪电图标提示点击即可快速发问。
                          Icon(
                            Icons.bolt_rounded,
                            size: 13,
                            color: tokens.accentOrange,
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：闪电图标与问题文字之间的 4 像素间距。
                          const SizedBox(width: 4),
                          // 【Widget】Text（Flutter 官方文本组件）：暖米白文案渲染单条推荐问题。
                          Text(
                            widget.suggestedQuestions[i],
                            style: TextStyle(
                              color: tokens.textPrimary.withValues(alpha: 0.90),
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
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：推荐提问区与消息列表之间的 14 像素留白。
          const SizedBox(height: 14),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：占据快捷区和底部输入栏之间的全部剩余高度，让聊天列表拿到有界高度并顺畅滚动。
          Expanded(
            // 【Widget】MouseRegion（Flutter 官方鼠标悬停感知组件）：指针移入聊天列表时通知外层锁定 3D 滚轮主轴，移出后解锁。
            child: MouseRegion(
              onEnter: (_) => widget.onToggleScrollLock(true),
              onExit: (_) => widget.onToggleScrollLock(false),
              // 【Widget】ListView.separated（Flutter 官方带分隔项的懒构建滚动列表）：配合 `_scrollController` 展示全部消息气泡，思考中时末尾多渲染一条加载气泡。
              child: ListView.separated(
                key: FlspTestKeys.twinMessageList,
                controller: _scrollController,
                padding: const EdgeInsets.only(bottom: 12),
                itemCount: widget.messages.length + (widget.isThinking ? 1 : 0),
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：相邻气泡之间的 12 像素间隔。
                separatorBuilder: (_, _) => const SizedBox(height: 12),
                itemBuilder: (context, index) {
                  if (index == widget.messages.length) {
                    // 【Widget】_ThinkingIndicator（本文件私有思考中指示气泡）：在等待回答期间显示旋转加载圈和提示文案。
                    return _ThinkingIndicator(tokens: tokens);
                  }
                  final msg = widget.messages[index];
                  // 【Widget】_ChatBubble（本文件私有消息气泡）：用户消息靠右显示青橙渐变，分身回复靠左显示玻璃底板和工具标签。
                  return _ChatBubble(message: msg);
                },
              ),
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方固定留白盒）：消息列表与底部输入栏之间的 10 像素间距。
          const SizedBox(height: 10),
          // 【Widget】Container（Flutter 官方装饰容器）：把文本输入框和发送按钮包在同一个圆角深青玻璃框里。
          Container(
            padding: const EdgeInsets.all(6),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(14),
              color: tokens.panelCardSurface,
              border: Border.all(color: tokens.panelCardBorder),
            ),
            // 【Widget】Row（Flutter 官方水平线性布局）：左侧放弹性输入框，右侧放固定尺寸发送按钮。
            child: Row(
              children: <Widget>[
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：给横向行里的 `TextField` 提供明确的剩余宽度，避免宽度无界报错。
                Expanded(
                  // 【Widget】TextField（Flutter 官方轻量文本输入框）：聊天输入只需回车发送而不需要多字段表单校验，去掉默认边框融入外层玻璃框。
                  child: TextField(
                    key: FlspTestKeys.twinInputField,
                    controller: _inputController,
                    onSubmitted: (_) => _sendQuestion(),
                    style: TextStyle(color: tokens.textPrimary, fontSize: 14),
                    decoration: const InputDecoration(
                      hintText: '问我关于项目架构、Java 25 或面试安排的问题...',
                      border: InputBorder.none,
                      enabledBorder: InputBorder.none,
                      focusedBorder: InputBorder.none,
                      filled: false,
                      contentPadding: EdgeInsets.symmetric(
                        horizontal: 12,
                        vertical: 10,
                      ),
                    ),
                  ),
                ),
                // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：悬停在发送按钮上时切换成手型光标。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：思考期间置空点击回调防止重复发问。
                  child: GestureDetector(
                    key: FlspTestKeys.twinSendButton,
                    onTap: widget.isThinking ? null : _sendQuestion,
                    // 【Widget】Container（Flutter 官方装饰容器）：高对比度青橙渐变圆角发送按钮底色。
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 10,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(10),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：深曜石黑纸飞机图标清晰表达发送动作。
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
      ),
    );
  }
}

// 【分区】单条对话气泡与思考中指示器

/// 单条聊天气泡组件：用户消息靠右显示青橙渐变胶囊，数字分身回复靠左显示玻璃底板与工具调用标签。
class _ChatBubble extends StatelessWidget {
  const _ChatBubble({required this.message});

  final TwinChatEntry message;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，按 `message.isUser` 分别渲染用户或 AI 气泡。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    if (message.isUser) {
      // 【Widget】Align（Flutter 官方单子对齐定位组件）：解除列表满宽约束，把用户提问气泡靠右停放。
      return Align(
        alignment: Alignment.centerRight,
        // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把用户气泡最宽封顶在 420 像素，短句紧凑、长句自动换行。
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          // 【Widget】Container（Flutter 官方装饰容器）：青橙渐变圆角用户提问气泡底面。
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(16),
              gradient: tokens.topBarCtaGradient,
            ),
            // 【Widget】Text（Flutter 官方文本组件）：深曜石黑半粗体展示用户提问文字。
            child: Text(
              message.content,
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

    // 【Widget】Align（Flutter 官方单子对齐定位组件）：把数字分身回复气泡靠左对齐。
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把 AI 回复气泡最宽限制在 500 像素，兼顾技术内容密度与阅读舒适度。
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 500),
        // 【Widget】FlspGlassSurface（本包自定义静态深青玻璃底板）：稳妥包裹数字分身回复文字与工具标签。
        child: FlspGlassSurface(
          padding: const EdgeInsets.all(14),
          borderRadius: 14,
          // 【Widget】Column（Flutter 官方垂直线性布局）：上方按需展示调用过的工具标签，下方展示回答正文。
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              if (message.toolsUsed.isNotEmpty) ...<Widget>[
                // 【Widget】Wrap（Flutter 官方流式换行布局）：自动折行排布本轮回答触发的全部后端 `@Tool` 标签。
                Wrap(
                  spacing: 6,
                  runSpacing: 4,
                  children: <Widget>[
                    for (final tool in message.toolsUsed)
                      // 【Widget】Container（Flutter 官方装饰盒组件）：半透明淡青小底框突出单个工具名。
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
                        // 【Widget】Text（Flutter 官方文本组件）：小号等宽字体渲染 `@Tool <name>` 标识。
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
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：工具标签与回复正文之间的 8 像素间距。
                const SizedBox(height: 8),
              ],
              // 【Widget】Text（Flutter 官方文本组件）：以 `1.6` 宽松行高呈现数字分身的回答全文。
              Text(
                message.content,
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

/// AI 数字分身思考中占位气泡，等待异步回答期间挂在列表末尾提示当前检索进度。
class _ThinkingIndicator extends StatelessWidget {
  const _ThinkingIndicator({required this.tokens});

  final FlspThemeTokens tokens;

  // 【注解】@override（Dart 内置注解）：覆写 `StatelessWidget.build`，绘制左对齐的思考中提示气泡。
  @override
  Widget build(BuildContext context) {
    // 【Widget】Align（Flutter 官方单子对齐定位组件）：与数字分身回复保持同侧左对齐。
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】FlspGlassSurface（本包自定义静态深青玻璃底板）：包裹旋转加载圈和状态提示文字。
      child: FlspGlassSurface(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        borderRadius: 12,
        // 【Widget】Row（Flutter 官方水平线性布局）：紧贴并排环形进度条与荧光青提示语。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸盒）：把环形加载圈尺寸固定为 `14x14` 像素。
            SizedBox(
              width: 14,
              height: 14,
              // 【Widget】CircularProgressIndicator（Flutter 官方环形进度条）：以荧光青细圈旋转提示正在生成回答。
              child: CircularProgressIndicator(
                strokeWidth: 2,
                color: tokens.accentCyan,
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方固定留白盒）：加载圈与提示文案之间的 10 像素间距。
            const SizedBox(width: 10),
            // 【Widget】Text（Flutter 官方文本组件）：以荧光青等宽字体提示「数字分身正在检索简历并组织回答...」。
            Text(
              '数字分身正在检索简历并组织回答...',
              style: tokens.monoStyle(fontSize: 11.5, color: tokens.accentCyan),
            ),
          ],
        ),
      ),
    );
  }
}
