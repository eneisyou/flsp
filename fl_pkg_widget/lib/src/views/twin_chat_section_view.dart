// =============================================================================
// 【L1 文件定位】Stage 4 共享专栏视图「04 AI 数字分身」（fl_pkg_widget/lib/src/views/twin_chat_section_view.dart）
// -----------------------------------------------------------------------------
// - 职责：作为完全独立于任何状态管理框架（零 Bloc / Cubit / Riverpod 依赖）的纯展示对话视图，
//   完整呈现面向面试官的数字分身问答界面——包含页眉重置会话按钮、顶部高频快捷提问胶囊流、
//   中部带滚轮防冲突感知与 `@Tool` 溯源标签的气泡消息流，以及底部磨砂玻璃输入栏与发送按钮。
// - 交互与工程细节：
//   1) 直接消费 `da_pkg_common` 暴露的不可变值对象 `TwinChatEntry`，确保 Bloc、Cubit 与
//      Riverpod 三套前端应用共享同一套聊天数据结构，无需任何视图层适配转换；
//   2) 在发送提问以及外部 `messages` 长度或 `isThinking` 状态发生变化时，统一借助
//      `WidgetsBinding.instance.addPostFrameCallback` 等待最新气泡完成排版后再平滑滚底，
//      彻底规避“新消息刚插入还未布局就调用滚动导致停在上一条”的经典时序问题；
//   3) 鼠标移入对话流时调用 `onToggleScrollLock(true)` 锁住外层 3D 滚轮主轴，移出即解锁。
// - 上下游联动：
//   * 上游挂载方：`PortfolioShellView`（桌面端第 4 栏及移动端底部抽屉第 4 个标签页）；
//   * 上游数据模型：消费 `da_pkg_common` 中的 `TwinChatEntry`；
//   * 下游视觉积木：复用本包内的 `EditorialColumn`、`FlspGlassSurface` 与 `FlspThemeTokens`。
// =============================================================================

import 'package:da_pkg_common/da_pkg_common.dart';
import 'package:material_ui/material_ui.dart';

import '../components/editorial_column.dart';
import '../theme/flsp_theme.dart';

/// Stage 4 第四专栏「04 AI 数字分身」纯展示共享对话交互视图组件。
///
/// 本地状态仅持有输入框文本控制器 `_inputController` 与对话滚动控制器 `_scrollController`，
/// 所有消息历史、思考中标志、推荐问题列表及发问/重置动作全部由外部状态容器通过参数和回调注入。
class TwinChatSectionView extends StatefulWidget {
  /// 构造 AI 数字分身共享专栏视图，接收消息流、思考状态、快捷问题集以及发送、重置和滚轮锁回调。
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

  /// 当前会话中的全部不可变对话记录，按时间顺序依次渲染用户提问与数字分身回复气泡。
  final List<TwinChatEntry> messages;

  /// 标识数字分身是否正在检索简历并组织回答；为 `true` 时在列表末尾挂载思考中气泡并禁用重复发送。
  final bool isThinking;

  /// 展示在对话框上方的推荐快捷提问文案列表，方便面试官一键点击即可发起典型技术追问。
  final List<String> suggestedQuestions;

  /// 用户点击快捷胶囊或提交输入框问题时触发的回调，向外层状态控制器传递已去空白的问题文本。
  final ValueChanged<String> onSendQuestion;

  /// 用户点击页眉右上角重置按钮时触发的回调，用于清空当前历史并恢复开场欢迎气泡。
  final VoidCallback onResetConversation;

  /// 鼠标指针进出中部对话列表滚动区时触发，用于动态启停外层 3D 滚轮叙事主轴锁。
  final ValueChanged<bool> onToggleScrollLock;

  /// 是否在桌面端专栏右侧绘制一条极细渐变竖线；作为最末一栏默认值为 `false`。
  final bool showRightDivider;

  // 【注解】@override（Dart 核心内置注解）：由编译器严格校验准确覆写 `StatefulWidget.createState`，
  // 创建负责管理输入框文字控制器与消息列表滚动位置的私有状态类 `_TwinChatSectionViewState`。
  @override
  State<TwinChatSectionView> createState() => _TwinChatSectionViewState();
}

class _TwinChatSectionViewState extends State<TwinChatSectionView> {
  final _inputController = TextEditingController();
  final _scrollController = ScrollController();

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.didUpdateWidget`，当外部注入的新消息
  // 数量增长或思考态开启时自动安排帧末平滑滚底，保证外部触发的跨栏追问也能立刻滚到最新一条。
  @override
  void didUpdateWidget(covariant TwinChatSectionView oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.messages.length != oldWidget.messages.length ||
        (widget.isThinking && !oldWidget.isThinking)) {
      _scrollToBottomNextFrame();
    }
  }

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.dispose`，严格释放文本控制器与滚动
  // 控制器持有的底层监听器，避免视图切换卸载时发生内存泄漏。
  @override
  void dispose() {
    _inputController.dispose();
    _scrollController.dispose();
    super.dispose();
  }

  /// 在本帧新气泡布局完成后把对话列表平滑滚动至最底部，避免读取到尚未更新的旧 `maxScrollExtent`。
  void _scrollToBottomNextFrame() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!mounted || !_scrollController.hasClients) return;
      _scrollController.animateTo(
        _scrollController.position.maxScrollExtent + 120,
        duration: const Duration(milliseconds: 280),
        curve: Curves.easeOutCubic,
      );
    });
  }

  /// 校验非空问题并触发外部 `onSendQuestion` 回调，随后清空手动输入框并安排帧末自动滚底。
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

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `State.build`，组合专栏骨架、重置会话入口、
  // 推荐提问胶囊流、带滚轮锁的气泡列表以及底部玻璃输入栏。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    // 【Widget】EditorialColumn（本包自定义 Stage 4 杂志专栏骨架组件）：提供「04」编号、标题、
    // 顶部安全留白以及右上角会话重置按钮插槽。
    return EditorialColumn(
      indexLabel: '04',
      title: 'AI 数字分身',
      subtitle: 'Spring AI 2.0 实时查库对话 · 回复时联动左侧 3D 人物呼吸与语态微动',
      showRightDivider: widget.showRightDivider,
      // 【Widget】Tooltip（Flutter 官方桌面悬停提示组件）：为紧凑的重置图标胶囊提供语义化文字说明。
      trailingHeader: Tooltip(
        message: '重置对话',
        // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：空闲态悬停显示手型光标提示可点击。
        child: MouseRegion(
          cursor: widget.isThinking
              ? SystemMouseCursors.basic
              : SystemMouseCursors.click,
          // 【Widget】GestureDetector（Flutter 官方手势识别组件）：思考中禁用点击防止中途打断正在生成的回复。
          child: GestureDetector(
            onTap: widget.isThinking ? null : widget.onResetConversation,
            // 【Widget】Container（Flutter 官方装饰盒组件）：半透玻璃圆角胶囊包裹刷新图标与简洁文案。
            child: Container(
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(999),
                color: tokens.panelCardSurface,
                border: Border.all(
                  color: tokens.accentCyan.withValues(alpha: 0.30),
                ),
              ),
              // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑并排重置图标与「重置」等宽文字。
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: <Widget>[
                  // 【Widget】Icon（Flutter 官方矢量图标组件）：旋转刷新箭头图标清晰传达清空重置语义。
                  Icon(
                    Icons.refresh_rounded,
                    size: 13,
                    color: tokens.accentCyan,
                  ),
                  // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：图标与文案间的 4 像素间距。
                  const SizedBox(width: 4),
                  // 【Widget】Text（Flutter 官方文本渲染组件）：小号科技青等宽文字标识重置操作。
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
      // 【Widget】Column（Flutter 官方垂直线性布局组件）：自上而下依次排列快捷提问流、中部弹性消息流
      // 以及固定贴底的磨砂玻璃输入条。
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：按 8 像素横纵间距排布推荐提问胶囊，
          // 当问题文案较长或面板较窄时自动换至下一行，绝不产生水平溢出。
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: <Widget>[
              for (final q in widget.suggestedQuestions)
                // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：桌面与 Web 端悬停时呈现手型光标。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：AI 思考期间置空回调防重入。
                  child: GestureDetector(
                    onTap: widget.isThinking ? null : () => _sendQuestion(q),
                    // 【Widget】Container（Flutter 官方装饰盒组件）：全圆角深青半透底板加青色细描边胶囊。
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
                      // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑并排闪电图标与单条推荐问题文案。
                      child: Row(
                        mainAxisSize: MainAxisSize.min,
                        children: <Widget>[
                          // 【Widget】Icon（Flutter 官方矢量图标组件）：暖日落橙闪电图标强调一键直问快捷体验。
                          Icon(
                            Icons.bolt_rounded,
                            size: 13,
                            color: tokens.accentOrange,
                          ),
                          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：闪电图标与问题文字间的 4 像素间距。
                          const SizedBox(width: 4),
                          // 【Widget】Text（Flutter 官方文本渲染组件）：高对比暖米白文案呈现推荐问题内容。
                          Text(
                            q,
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
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：快捷提问区与对话流之间的 14 像素垂直留白。
          const SizedBox(height: 14),
          // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：占据顶部快捷区与底部输入栏之间的全部
          // 剩余垂直高度，确保内部的 `ListView.separated` 获得有界视口约束并可流畅滚动。
          Expanded(
            // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：鼠标移入消息流时通知外层锁定 3D
            // 滚轮主轴，移出后自动解除锁定，彻底杜绝滚轮翻阅聊天记录时误触页面倒放。
            child: MouseRegion(
              onEnter: (_) => widget.onToggleScrollLock(true),
              onExit: (_) => widget.onToggleScrollLock(false),
              // 【Widget】ListView.separated（Flutter 官方带均匀分隔的按需懒构建滚动列表）：关联内部
              // `_scrollController` 并在 `isThinking` 为真时在列表末尾额外追加一条思考中指示气泡。
              child: ListView.separated(
                controller: _scrollController,
                padding: const EdgeInsets.only(bottom: 12),
                itemCount: widget.messages.length + (widget.isThinking ? 1 : 0),
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：相邻对话气泡之间的 12 像素均匀间距。
                separatorBuilder: (_, _) => const SizedBox(height: 12),
                itemBuilder: (context, index) {
                  if (index == widget.messages.length) {
                    // 【Widget】_ThinkingIndicator（本文件私有 AI 思考中指示气泡组件）：在等待分身生成
                    // 回复期间展示旋转加载圈与检索提示文案，与左侧 3D 舞台声波光环形成跨区呼应。
                    return _ThinkingIndicator(tokens: tokens);
                  }
                  final msg = widget.messages[index];
                  // 【Widget】_ChatBubble（本文件私有对话消息气泡组件）：按发送者身份渲染右置用户渐变气泡
                  // 或左置分身磨砂玻璃气泡与工具调用溯源标签。
                  return _ChatBubble(message: msg);
                },
              ),
            ),
          ),
          // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：对话消息流与底部输入栏间的 10 像素间隔。
          const SizedBox(height: 10),
          // 【Widget】Container（Flutter 官方装饰盒组件）：统一包裹文本输入框与发送按钮的圆角磨砂玻璃外框。
          Container(
            padding: const EdgeInsets.all(6),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(14),
              color: tokens.panelCardSurface,
              border: Border.all(color: tokens.panelCardBorder),
            ),
            // 【Widget】Row（Flutter 官方水平线性布局组件）：左侧弹性输入框与右侧固定尺寸发送按钮水平并排。
            child: Row(
              children: <Widget>[
                // 【Widget】Expanded（Flutter 官方弹性空间分配组件）：为 `TextField` 提供除去发送按钮外的
                // 全部有界水平宽度，避免横向排布时发生无界宽度布局异常。
                Expanded(
                  // 【Widget】TextField（Flutter 官方轻量文本输入框组件）：聊天输入仅需回车提交而无需多字段
                  // 联动表单校验，选用更轻量的 `TextField` 并移除默认下划线边框以融入自定义玻璃壳。
                  child: TextField(
                    controller: _inputController,
                    onSubmitted: (_) => _sendQuestion(),
                    style: TextStyle(
                      color: tokens.textPrimary,
                      fontSize: 14,
                    ),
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
                // 【Widget】MouseRegion（Flutter 官方指针悬停感知组件）：发送按钮悬停时切换为手型点击指针。
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  // 【Widget】GestureDetector（Flutter 官方手势识别组件）：思考中禁用点击防止重复发送请求。
                  child: GestureDetector(
                    onTap: widget.isThinking ? null : _sendQuestion,
                    // 【Widget】Container（Flutter 官方装饰盒组件）：高对比度青橙渐变圆角发送按钮底板。
                    child: Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 10,
                      ),
                      decoration: BoxDecoration(
                        borderRadius: BorderRadius.circular(10),
                        gradient: tokens.topBarCtaGradient,
                      ),
                      // 【Widget】Icon（Flutter 官方矢量图标组件）：深曜石黑纸飞机图标清晰表达消息发送动作。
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

/// 单条聊天气泡组件：用户提问靠右呈现青橙渐变胶囊气泡，数字分身回复靠左呈现玻璃底板与工具徽标。
class _ChatBubble extends StatelessWidget {
  const _ChatBubble({required this.message});

  final TwinChatEntry message;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，依据 `message.isUser`
  // 分别渲染右对齐用户气泡或左对齐 AI 数字分身回复气泡。
  @override
  Widget build(BuildContext context) {
    final tokens = context.flspTokens;

    if (message.isUser) {
      // 【Widget】Align（Flutter 官方单子对齐定位组件）：解除列表项默认的满宽紧约束并将用户气泡靠右对齐。
      return Align(
        alignment: Alignment.centerRight,
        // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束组件）：封顶用户提问气泡最大宽度为 420px，
        // 让短问题精致紧贴内容、长问题自动优雅折行。
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 420),
          // 【Widget】Container（Flutter 官方装饰盒组件）：青橙渐变圆角用户提问气泡外壳。
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(16),
              gradient: tokens.topBarCtaGradient,
            ),
            // 【Widget】Text（Flutter 官方文本渲染组件）：高对比度深曜石黑半粗体展示用户原始提问文字。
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

    // 【Widget】Align（Flutter 官方单子对齐定位组件）：将数字分身回复气泡稳妥对齐至对话流左侧。
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】ConstrainedBox（Flutter 官方尺寸上限约束组件）：封顶分身长文气泡最大宽度为 500px，
      // 在技术解释信息密度与阅读舒适度之间取得平衡。
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 500),
        // 【Widget】FlspGlassSurface（本包自定义轻量静态磨砂玻璃表面组件）：承托数字分身回复内容与徽标。
        child: FlspGlassSurface(
          padding: const EdgeInsets.all(14),
          borderRadius: 14,
          // 【Widget】Column（Flutter 官方垂直线性布局组件）：上方按需展示工具溯源徽标，下方呈现回答正文。
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              if (message.toolsUsed.isNotEmpty) ...<Widget>[
                // 【Widget】Wrap（Flutter 官方流式自动换行布局组件）：自动折行排布本轮回答调用的全部后端工具徽标。
                Wrap(
                  spacing: 6,
                  runSpacing: 4,
                  children: <Widget>[
                    for (final tool in message.toolsUsed)
                      // 【Widget】Container（Flutter 官方装饰盒组件）：半透明青色底板搭配青框的微型溯源标签。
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
                        // 【Widget】Text（Flutter 官方文本渲染组件）：以等宽小字渲染 `@Tool <name>` 调用溯源标识。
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
                // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：工具溯源标签区与回复正文间的 8 像素间距。
                const SizedBox(height: 8),
              ],
              // 【Widget】Text（Flutter 官方文本渲染组件）：采用 1.6 宽松行高呈现数字分身生成的完整回复文案。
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

/// AI 数字分身思考中占位指示气泡组件：在等待异步回答期间挂载于列表末尾并提示当前检索进度。
class _ThinkingIndicator extends StatelessWidget {
  const _ThinkingIndicator({required this.tokens});

  final FlspThemeTokens tokens;

  // 【注解】@override（Dart 核心内置注解）：准确覆写 `StatelessWidget.build`，构建左对齐的微型思考指示气泡。
  @override
  Widget build(BuildContext context) {
    // 【Widget】Align（Flutter 官方单子对齐定位组件）：与数字分身回复保持同侧左对齐。
    return Align(
      alignment: Alignment.centerLeft,
      // 【Widget】FlspGlassSurface（本包自定义轻量静态磨砂玻璃表面组件）：包裹加载圈与思考提示语。
      child: FlspGlassSurface(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
        borderRadius: 12,
        // 【Widget】Row（Flutter 官方水平线性布局组件）：紧凑并排环形进度条与科技青状态说明文案。
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 【Widget】SizedBox（Flutter 官方固定尺寸约束盒）：将旋转进度指示器精确锁定为 14x14 像素。
            SizedBox(
              width: 14,
              height: 14,
              // 【Widget】CircularProgressIndicator（Flutter 官方 Material 环形加载进度条）：以科技青细描边
              // 旋转动效直观告知访客数字分身正在执行简历检索与回复生成。
              child: CircularProgressIndicator(
                strokeWidth: 2,
                color: tokens.accentCyan,
              ),
            ),
            // 【Widget】SizedBox（Flutter 官方轻量留白占位组件）：旋转加载圈与思考说明文案间的 10 像素间距。
            const SizedBox(width: 10),
            // 【Widget】Text（Flutter 官方文本渲染组件）：科技青等宽体展示实时检索组织回答提示文案。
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
