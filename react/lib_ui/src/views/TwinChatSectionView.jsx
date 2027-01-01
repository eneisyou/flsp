/**
 * 【文件定位】04 AI 数字分身对话专栏纯展示视图（react/lib_ui/src/views/TwinChatSectionView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 业务纯展示视图（`views/`）。
 * - 【作用与原理】
 *   对齐 `doc/vision.md` 画板 4：顶部提供可点击的面试官推荐快捷问题胶囊；
 *   中部展示区分左右的用户青橙气泡与 AI 暗青毛玻璃气泡（逐个渲染 `@Tool <name>` 徽标，供 E2E 严格校验后端直调工具）；
 *   底部提供输入栏与发送按钮，右上角提供「重置」对话按钮，并在鼠标悬停聊天列表时锁住外层 3D 滚轮。
 */

/** @import { TwinChatEntry } from '@eneisyou/jaxp-lib-common' */
import { useState } from 'react';
import { EditorialColumn } from '../components/EditorialColumn.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './Sections.module.css';

/**
 * 04 AI 数字分身专栏纯展示视图组件。
 *
 * @param {Object} props - 组件属性。
 * @param {readonly TwinChatEntry[]} props.messages - 多轮对话历史气泡数组。
 * @param {boolean} [props.isThinking=false] - AI 是否正在生成回答（同时驱动左侧 3D 人物说话光环）。
 * @param {readonly string[]} props.suggestedQuestions - 快捷推荐提问列表。
 * @param {(question: string) => void} props.onSendQuestion - 发送提问回调。
 * @param {() => void} props.onResetConversation - 点击「重置」清空对话回调。
 * @param {(locked: boolean) => void} [props.onToggleScrollLock] - 鼠标进出聊天列表时启停外层滚轮锁。
 * @param {boolean} [props.showRightDivider=true] - 桌面端是否绘制右侧分隔线。
 * @returns {import('react').JSX.Element} 04 AI 数字分身专栏 JSX 元素。
 */
export function TwinChatSectionView({
  messages,
  isThinking = false,
  suggestedQuestions,
  onSendQuestion,
  onResetConversation,
  onToggleScrollLock,
  showRightDivider = true,
}) {
  const [draft, setDraft] = useState('');

  /**
   * 提交输入框中的提问并立即清空草稿。
   *
   * @param {import('react').FormEvent<HTMLFormElement>} event - 表单提交事件对象，用于阻止浏览器默认的整页刷新行为。
   */
  const handleSubmit = (event) => {
    event.preventDefault();
    if (draft.trim().length === 0 || isThinking) return;
    onSendQuestion(draft);
    setDraft('');
  };

  return (
    <EditorialColumn
      indexLabel="04"
      title="AI 数字分身"
      subtitle="Spring AI 2.0 · 进程内直调 ResumeModuleApi / VisitorModuleApi"
      showRightDivider={showRightDivider}
      headerAction={
        <button
          type="button"
          className={styles.outlineBtn}
          data-testid={JAXP_TEST_IDS.twinResetButton}
          onClick={onResetConversation}
        >
          重置
        </button>
      }
    >
      <div className={styles.chipRow}>
        {suggestedQuestions.map((question, idx) => (
          <button
            key={question}
            type="button"
            className={styles.filterChip}
            data-testid={JAXP_TEST_IDS.twinSuggestionChip(idx)}
            onClick={() => onSendQuestion(question)}
          >
            {question}
          </button>
        ))}
      </div>

      <div
        className={styles.chatScrollList}
        data-testid={JAXP_TEST_IDS.twinMessageList}
        onMouseEnter={() => onToggleScrollLock?.(true)}
        onMouseLeave={() => onToggleScrollLock?.(false)}
      >
        {messages.map((entry) => (
          <div key={entry.id} className={entry.isUser ? styles.bubbleUser : styles.bubbleAssistant}>
            {!entry.isUser && entry.toolsUsed.length > 0 ? (
              <div className={styles.toolBadgeRow}>
                {entry.toolsUsed.map((toolName) => (
                  <span key={toolName} className={styles.toolBadge}>
                    {`@Tool ${toolName}`}
                  </span>
                ))}
              </div>
            ) : null}
            <p className={styles.bubbleText}>{entry.content}</p>
          </div>
        ))}
        {isThinking ? (
          <div className={styles.bubbleAssistant}>
            <p className={styles.bubbleText}>数字分身正在思考并检索简历工具...</p>
          </div>
        ) : null}
      </div>

      <form className={styles.chatInputBar} onSubmit={handleSubmit}>
        <input
          type="text"
          className={styles.input}
          placeholder="向 AI 数字分身询问架构细节、项目经历或面试安排..."
          value={draft}
          data-testid={JAXP_TEST_IDS.twinInputField}
          onChange={(event) => setDraft(event.target.value)}
        />
        <button
          type="submit"
          className={styles.primaryBtn}
          disabled={isThinking}
          data-testid={JAXP_TEST_IDS.twinSendButton}
        >
          发送
        </button>
      </form>
    </EditorialColumn>
  );
}
