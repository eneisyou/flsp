// =============================================================================
// 【文件定位】Stage 4 共享专栏视图「04 AI 数字分身」（fl_pkg_widget/lib/src/views/twin_chat_section_view.dart）
// -----------------------------------------------------------------------------
// - 所属层级：前端 UI 展示层 -> 共享专栏视图（views/）。
// - 【作用与原理】
//   本组件负责展示 Stage 4 第四专栏「04 AI 数字分身」对话界面，包含四部分：
//   1. 右上角「重置」对话按钮（挂载在 `EditorialColumn.trailingHeader` 槽位，思考中禁用防打断）；
//   2. 顶部流式快捷推荐提问胶囊（点击即直接发问）；
//   3. 中部带外层滚轮防冲突感知（`MouseRegion` -> `onToggleScrollLock`）与 `@Tool` 调用标签的消息气泡滚动流；
//   4. 底部玻璃输入框与发送按钮（支持键盘回车和点击发送）。
//   每当新消息进入或进入思考状态时，统一在帧末回调 `WidgetsBinding.instance.addPostFrameCallback` 中平滑滚动到底部，
//   确保新气泡已经完成排版后再读取最新的 `maxScrollExtent`。
// - 【依赖来源与调用链路】
//   * 导出入口：`fl_pkg_widget/lib/fl_pkg_widget.dart`；
//   * 挂载方：`fl_pkg_widget/lib/src/views/portfolio_shell_view.dart`（桌面端第 4 栏 / 移动端第 4 个标签页）；
//   * 数据模型与默认推荐问题：`da_pkg_common/lib/src/repository/twin_repository.dart`（`TwinChatEntry`、`TwinRepository.welcomeEntry`、`TwinRepository.defaultSuggestedQuestions`）；
//   * 复用基础组件：`EditorialColumn`、`FlspGlassSurface`、`FlspTestKeys`、`FlspThemeTokens`；
//   * 测试覆盖：`fl_pkg_widget/test/fl_pkg_widget_test.dart`（验证快捷推荐提问、手动输入发送和重置回调）
//     及三套应用的 `integration_test/app_e2e_test.dart`。
// - 【数据流向】
//   多轮消息记录与思考中标志自 `PortfolioShellView` 向下流入渲染（思考态同时联动左侧 3D 人物说话口型与光环）；
//   用户点击推荐问题、提交输入或重置对话时，通过回调回传给外层 Bloc/Cubit/Riverpod 的 AI 状态控制器处理。
// =============================================================================

// 引入纯 Dart 数据包，使用不可变对话记录模型 `TwinChatEntry`。
import 'package:da_pkg_common/da_pkg_common.dart';
// 引入 Material 3 组件库，提供 `TextEditingController`、`ScrollController`、`ListView.separated`、`TextField`、`Tooltip` 与 `CircularProgressIndicator`。
import 'package:material_ui/material_ui.dart';

// 引入同包专栏容器 `EditorialColumn` 与轻量静态深青玻璃底板 `FlspGlassSurface`（用于 AI 回复与思考气泡）。
import '../components/editorial_column.dart';
// 引入跨端测试锚点契约 `FlspTestKeys`，为重置按钮、推荐提问胶囊、消息列表、输入框与发送按钮挂载稳定 `ValueKey<String>`。
import '../testing/flsp_test_keys.dart';
// 引入电影配色主题扩展，通过 `context.flspTokens` 读取配色令牌。
import '../theme/flsp_theme.dart';

// 【分区】04 AI 数字分身共享专栏视图

/// Stage 4 第四专栏「04 AI 数字分身」纯展示共享对话视图。
///
/// 【作用与原理】组件内部只持有纯界面交互控制器（输入框 `_inputController` 与消息滚动控制器 `_scrollController`），
/// 业务消息历史、思考中状态、推荐问题列表及发问/重置动作全部通过构造参数和回调函数由外层状态层控制。
class TwinChatSectionView extends StatefulWidget {
  /// 创建 AI 数字分身共享专栏视图，接收消息列表、思考态、快捷问题及发送、重置和滚轮锁回调。
  const TwinChatSectionView({
    // 组件标识键，由调用方按需传入。
    super.key,
    // 当前会话的全部不可变消息记录，来自 `PortfolioShellView.twinMessages`（`List<TwinChatEntry>`，由外层状态层维护）。
    required this.messages,
    // AI 数字分身是否正在检索简历并组织回答，来自 `PortfolioShellView.isTwinThinking`；为 `true` 时列表末尾多显示一条思考气泡并禁用重复发送。
    required this.isThinking,
    // 展示在聊天流上方的快捷推荐问题列表，默认来自 `da_pkg_common/lib/src/repository/twin_repository.dart` 的 `TwinRepository.defaultSuggestedQuestions`。
    required this.suggestedQuestions,
    // 用户点击推荐问题或提交输入框文本后的回调，传入去除首尾空白后的问题字符串，由外层调用 `TwinRepository.ask`。
    required this.onSendQuestion,
    // 用户点击右上角「重置」按钮时的回调，通知外层清空历史对话并恢复欢迎气泡。
    required this.onResetConversation,
    // 鼠标移入或移出中部聊天列表时的回调，接到 `PortfolioShellView._handleInnerScrollHover` 以启停外层 3D 主轴滚轮锁。
    required this.onToggleScrollLock,
    // 是否在桌面端右侧绘制 `1px` 青橙竖向细分割线（作为最末第 4 栏默认为 `false`）。
    this.showRightDivider = false,
  });

  /// 当前会话的全部不可变消息记录，按时间顺序依次渲染用户提问与数字分身回复。
  final List<TwinChatEntry> messages;

  /// 数字分身是否正在检索简历并组织回答；为 `true` 时在列表末尾显示思考气泡并禁用重复发送。
  final bool isThinking;

  /// 显示在聊天流上方的快捷推荐问题列表，方便访客一键发问。
  final List<String> suggestedQuestions;

  /// 用户点击快捷问题或提交输入框内容时触发的回调，传入去除首尾空白后的问题文本。
  final ValueChanged<String> onSendQuestion;

  /// 用户点击右上角重置按钮时触发的回调，用于清空历史对话并恢复欢迎气泡。
  final VoidCallback onResetConversation;

  /// 鼠标移入或移出中部聊天列表时触发的回调，用来通知外层启停 3D 主轴滚轮锁。
  final ValueChanged<bool> onToggleScrollLock;

  /// 是否在桌面端右侧绘制 1 像素青橙渐变细竖线，作为最末一栏默认为 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatefulWidget.createState`，创建持有文本输入与滚动控制器的私有 State；无等效替代注解。
  @override
  State<TwinChatSectionView> createState() => _TwinChatSectionViewState();
}

/// `TwinChatSectionView` 的私有状态类，持有底部输入框控制器和消息列表滚动控制器。
class _TwinChatSectionViewState extends State<TwinChatSectionView> {
  // 底部提问输入框控制器，读取输入内容并在成功发送后清空输入框。
  final _inputController = TextEditingController();
  // 中部聊天消息列表滚动控制器，用于在新消息到来后自动平滑滚到底部。
  final _scrollController = ScrollController();

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.didUpdateWidget`，当消息条数变化或刚进入思考态时预约帧末滚底，
  // 确保从项目详情页点击「问问 AI 分身」跨栏追问时也能自动滚动展示最新回复；无等效替代注解。
  @override
  void didUpdateWidget(
    // 上一次构建对应的旧 `TwinChatSectionView` 配置对象，用于对比消息数与 `isThinking` 是否变化。
    covariant TwinChatSectionView oldWidget,
  ) {
    super.didUpdateWidget(oldWidget);
    if (widget.messages.length != oldWidget.messages.length ||
        (widget.isThinking && !oldWidget.isThinking)) {
      _scrollToBottomNextFrame();
    }
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.dispose`，及时释放文本和滚动控制器避免内存泄漏；无等效替代注解。
  @override
  void dispose() {
    _inputController.dispose();
    _scrollController.dispose();
    super.dispose();
  }

  /// 等当前帧的新气泡完成布局后再平滑滚到底部，避免提前读取尚未更新的旧 `maxScrollExtent`。
  void _scrollToBottomNextFrame() {
    // 【避坑提醒】不能在刚触发消息新增时同步调用 `_scrollController.animateTo`，因为新气泡尚未排版完成，
    // 必须放到 `addPostFrameCallback` 里，并在执行前检查 `mounted` 与 `_scrollController.hasClients`。
    WidgetsBinding.instance.addPostFrameCallback((
      // 当前渲染帧结束时间戳，由引擎传入（本处无需使用）。
      _,
    ) {
      if (!mounted || !_scrollController.hasClients) return;
      _scrollController.animateTo(
        _scrollController.position.maxScrollExtent + 120,
        duration: const Duration(milliseconds: 280),
        curve: Curves.easeOutCubic,
      );
    });
  }

  /// 校验非空问题并回调 `onSendQuestion`，随后按需清空手动输入框并预约帧末自动滚底。
  void _sendQuestion([
    // 可选预置快捷问题字符串：点击顶部推荐问题胶囊时传入该问题，手动输入回车或点发送按钮时为 `null`（转而读取 `_inputController.text`）。
    String? preset,
  ]) {
    // 正在等待上一轮 AI 回答时忽略新的发送请求，防止并发乱序回复。
    if (widget.isThinking) return;
    final question = (preset ?? _inputController.text).trim();
    // 空白内容不发送。
    if (question.isEmpty) return;
    widget.onSendQuestion(question);
    // 仅当本次发送来自手动输入框时清空草稿，点击推荐胶囊不影响输入框里已打了一半的草稿。
    if (preset == null) {
      _inputController.clear();
    }
    _scrollToBottomNextFrame();
  }

  // 【注解】@override（Dart 内置常量注解）：覆写 `State.build`，组装专栏容器、重置按钮、推荐提问胶囊流、聊天消息列表与底部输入栏；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（本包自定义杂志画廊专栏容器）：提供「04」编号、标题、顶部安全留白与右上角重置按钮槽位。
    return EditorialColumn(
      indexLabel: '04',
      title: 'AI 数字分身',
      subtitle: 'Spring AI 2.0 实时查库对话 · 回复时联动左侧 3D 人物呼吸与语态微动',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Tooltip（Flutter 官方悬停文字提示组件）：鼠标停在重置按钮上时显示「重置对话」提示并兼顾无障碍语义。
      trailingHeader: Tooltip(
        message: '重置对话',
        // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：空闲时显示手型光标，思考中切回默认箭头提示暂时不可点。
        child: MouseRegion(
          cursor: widget.isThinking
              ? SystemMouseCursors.basic
              : SystemMouseCursors.click,
          // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.twinResetButton`，思考中置空回调防中途打断。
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
                  // 【Widget】Icon（Flutter 官方矢量图标组件）：旋转刷新图标表达清空对话并重开会话语义。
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
          // 【Widget】Wrap（Flutter 官方流式换行布局）：按 8px 横纵间距排布推荐提问胶囊，窄屏自动折行不溢出。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              for (var i = 0; i < widget.suggestedQuestions.length; i++)
                // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：悬停在推荐提问胶囊上时切为手型点击光标。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.twinSuggestionChip(i)`，思考期间置空防重复点击。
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
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：暖日落橙闪电图标提示点击即可快速提问。
                          Icon(
                            Icons.bolt_rounded,
                            size: 13,
                            color: tokens.accentOrange,
                          ),
                          // 【Widget】SizedBox（Flutter 官方固定留白盒）：闪电图标与问题文字之间的 4 像素间距。
                          const SizedBox(width: 4),
                          // 【Widget】Flexible（Flutter 官方弹性收缩包装器）：允许较长的后端推荐问题在窄列中自动换行，防止横向 RenderFlex 溢出。
                          Flexible(
                            // 【Widget】Text（Flutter 官方文本组件）：暖米白文案渲染单条推荐问题。
                            child: Text(
                              widget.suggestedQuestions[i],
                              style: TextStyle(
                                color: tokens.textPrimary.withValues(
                                  alpha: 0.90,
                                ),
                                fontSize: 12,
                              ),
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
              onEnter: (
                // 指针移入事件对象，本处只需通知外层加锁。
                _,
              ) => widget.onToggleScrollLock(true),
              onExit: (
                // 指针移出事件对象，本处只需通知外层解锁。
                _,
              ) => widget.onToggleScrollLock(false),
              // 【Widget】ListView.separated（Flutter 官方带分隔项的懒构建滚动列表）：配合 `_scrollController` 渲染全部消息气泡，思考中时末尾多加一条指示气泡。
              child: ListView.separated(
                key: FlspTestKeys.twinMessageList,
                controller: _scrollController,
                padding: const EdgeInsets.only(bottom: 12),
                itemCount: widget.messages.length + (widget.isThinking ? 1 : 0),
                // 【Widget】SizedBox（Flutter 官方固定留白盒）：相邻聊天气泡之间的 12 像素间隔。
                separatorBuilder: (
                  // 分隔项构建上下文（未使用）。
                  _,
                  // 分隔项下标（未使用）。
                  _,
                ) => const SizedBox(height: 12),
                itemBuilder:
                    (
                      // 列表项构建上下文，由 `ListView.separated` 传入。
                      context,
                      // 当前气泡下标：小于 `widget.messages.length` 时对应真实消息，等于 `widget.messages.length` 时对应末尾思考占位气泡。
                      index,
                    ) {
                      if (index == widget.messages.length) {
                        // 【Widget】_ThinkingIndicator（本文件私有思考中指示气泡）：在等待回答期间显示旋转加载圈和提示文案。
                        return _ThinkingIndicator(tokens: tokens);
                      }
                      final msg = widget.messages[index];
                      // 【Widget】_ChatBubble（本文件私有消息气泡）：用户消息靠右显示青橙渐变，分身回复靠左显示玻璃底板和 `@Tool` 标签。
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
                  // 【Widget】TextField（Flutter 官方轻量文本输入框）：聊天输入只需回车发送而无需多字段表单校验，显式清空默认边框以融入外层玻璃框。
                  child: TextField(
                    key: FlspTestKeys.twinInputField,
                    controller: _inputController,
                    onSubmitted: (
                      // 用户按下回车时提交的原始字符串（`_sendQuestion()` 内部直接从 `_inputController.text` 读取并去空白，故此处忽略参数）。
                      _,
                    ) => _sendQuestion(),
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
                // 【Widget】MouseRegion（Flutter 官方鼠标光标控制组件）：悬停在发送按钮上时切换成手型点击光标。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：挂载 `FlspTestKeys.twinSendButton`，思考期间置空回调防止重复发问。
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

/// 单条聊天气泡组件：用户消息靠右显示青橙渐变胶囊，数字分身回复靠左显示玻璃底板与后端 `@Tool` 工具调用标签。
class _ChatBubble extends StatelessWidget {
  /// 创建单条对话气泡。
  const _ChatBubble({
    // 当前要渲染的单条不可变对话记录，来自 `TwinChatSectionView.messages[index]`。
    required this.message,
  });

  /// 单条不可变对话记录（包含 `isUser` 角色标志、正文 `content` 以及本次回答调用的 `toolsUsed` 列表）。
  final TwinChatEntry message;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，按 `message.isUser` 分别渲染右侧用户气泡或左侧 AI 回复气泡；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，用于读取主题配色令牌。
    BuildContext context,
  ) {
    // 读取黑·青·橙配色令牌。
    final tokens = context.flspTokens;

    // 用户发送的提问气泡：靠右对齐、限制最宽 420px、青橙高饱和渐变底面配深黑文字。
    if (message.isUser) {
      // 【Widget】Align（Flutter 官方单子对齐定位组件）：解除列表满宽约束，把用户提问气泡靠右停放。
      return Align(
        alignment: Alignment.centerRight,
        // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把用户气泡最宽封顶在 420px，短句紧凑、长句自动换行。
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

    // 数字分身回复气泡：靠左对齐、限制最宽 500px、静态深青玻璃底板配可选 `@Tool` 标签与暖白正文。
    // 【Widget】Align（Flutter 官方单子对齐定位组件）：把数字分身回复气泡靠左对齐。
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束器）：把 AI 回复气泡最宽限制在 500px，兼顾技术内容密度与阅读舒适度。
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 500),
        // 【Widget】FlspGlassSurface（本包自定义静态深青玻璃底板）：稳重包裹数字分身回复文字与工具标签，无多余悬停开销。
        child: FlspGlassSurface(
          padding: const EdgeInsets.all(14),
          borderRadius: 14,
          // 【Widget】Column（Flutter 官方垂直线性布局）：上方按需展示调用过的工具标签，下方展示回答正文。
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              // 仅当本轮回复调用了后端 Spring AI `@Tool` 工具方法时才展示工具标签行。
              if (message.toolsUsed.isNotEmpty) ...<Widget>[
                // 【Widget】Wrap（Flutter 官方流式换行布局）：自动折行排布本轮回答触发的全部后端 `@Tool` 标签。
                Wrap(
                  spacing: 6,
                  runSpacing: 4,
                  children: <Widget>[
                    for (final tool in message.toolsUsed)
                      // 【Widget】Container（Flutter 官方装饰盒组件）：半透明淡青小底框突出单个后端工具名。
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
  /// 创建思考中指示气泡。
  const _ThinkingIndicator({
    // 全站黑·青·橙配色令牌，由 `_TwinChatSectionViewState.build` 传入避免重复查找主题。
    required this.tokens,
  });

  /// 全站配色令牌，用于设置进度圈与提示文字颜色。
  final FlspThemeTokens tokens;

  // 【注解】@override（Dart 内置常量注解）：覆写 `StatelessWidget.build`，绘制左对齐的思考中提示气泡；无等效替代注解。
  @override
  Widget build(
    // Flutter 当前构建上下文，由框架自动传入。
    BuildContext context,
  ) {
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
