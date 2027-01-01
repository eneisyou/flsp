/**
 * 【文件定位】03 访客留言与面试邀约专栏纯展示视图（react/lib_ui/src/views/VisitorSectionView.jsx）
 *
 * - 所属层级：前端第 3 层 UI -> 业务纯展示视图（`views/`）。
 * - 【作用与原理】
 *   包含顶部消息类型切换胶囊（面试邀约 / 公开留言）、受控表单输入框、带加载防重复提交按钮，
 *   以及可独立纵向滚动的公开留言墙列表；鼠标进入/离开留言墙时通过 `onToggleScrollLock` 协同锁住/解锁外层 3D 滚轮。
 */

/** @import { SubmitVisitorMessageRequest, VisitorMessageDto } from '@eneisyou/jaxp-lib-common' */
import { useState } from 'react';
import { EditorialColumn } from '../components/EditorialColumn.jsx';
import { GlassCard } from '../components/GlassCard.jsx';
import { JAXP_TEST_IDS } from '../testing/jaxpTestIds.js';
import styles from './Sections.module.css';

/**
 * 03 访客留言与邀约专栏纯展示视图组件。
 *
 * @param {Object} props - 组件属性。
 * @param {readonly VisitorMessageDto[]} props.messages - 公开展示的访客留言数组。
 * @param {boolean} [props.isSubmitting=false] - 表单是否正在向后端提交中（控制按钮禁用）。
 * @param {(request: SubmitVisitorMessageRequest) => void | Promise<unknown>} props.onSubmitMessage - 表单提交回调。
 * @param {(locked: boolean) => void} [props.onToggleScrollLock] - 鼠标进出内部滚动留言墙时启停外层滚轮锁。
 * @param {boolean} [props.showRightDivider=true] - 桌面端是否绘制右侧分隔线。
 * @returns {import('react').JSX.Element} 03 访客留言与邀约专栏 JSX 元素。
 */
export function VisitorSectionView({
  messages,
  isSubmitting = false,
  onSubmitMessage,
  onToggleScrollLock,
  showRightDivider = true,
}) {
  // 维护受控表单状态：默认选中 'INTERVIEW_INVITE'（面试邀约），方便面试官直达核心操作。
  const [messageType, setMessageType] = useState('INTERVIEW_INVITE');
  const [visitorName, setVisitorName] = useState('');
  const [company, setCompany] = useState('');
  const [contact, setContact] = useState('');
  const [content, setContent] = useState('');

  /**
   * 拦截原生表单整页刷新并向父层状态机上报待校验提交载荷；提交后清空输入正文。
   *
   * @param {import('react').FormEvent<HTMLFormElement>} event - 表单提交事件。
   */
  const handleSubmit = async (event) => {
    event.preventDefault();
    await onSubmitMessage({
      visitorName,
      company: company || null,
      contact: contact || null,
      messageType,
      content,
    });
    // 仅在必填的称呼和正文均非空时清空正文，防止校验失败时把用户刚写好的内容误清空。
    if (visitorName.trim().length > 0 && content.trim().length > 0) {
      setContent('');
    }
  };

  return (
    <EditorialColumn
      indexLabel="03"
      title="访客留言与邀约"
      subtitle="提交真实面试邀约将触发后端 CloudEvent 异步通知链路"
      showRightDivider={showRightDivider}
    >
      <GlassCard>
        <form className={styles.visitorForm} onSubmit={handleSubmit}>
          <div className={styles.chipRow}>
            <button
              type="button"
              className={`${styles.filterChip} ${messageType === 'INTERVIEW_INVITE' ? styles.filterChipActive : ''}`}
              data-testid={JAXP_TEST_IDS.visitorTypeInterview}
              onClick={() => setMessageType('INTERVIEW_INVITE')}
            >
              面试邀约
            </button>
            <button
              type="button"
              className={`${styles.filterChip} ${messageType === 'GUESTBOOK' ? styles.filterChipActive : ''}`}
              data-testid={JAXP_TEST_IDS.visitorTypeGuestbook}
              onClick={() => setMessageType('GUESTBOOK')}
            >
              公开留言
            </button>
          </div>

          <div className={styles.formGrid}>
            <input
              type="text"
              className={styles.input}
              placeholder="您的称呼 *"
              value={visitorName}
              data-testid={JAXP_TEST_IDS.visitorNameField}
              onChange={(event) => setVisitorName(event.target.value)}
            />
            <input
              type="text"
              className={styles.input}
              placeholder="所属公司 / 团队（选填）"
              value={company}
              data-testid={JAXP_TEST_IDS.visitorCompanyField}
              onChange={(event) => setCompany(event.target.value)}
            />
          </div>

          <input
            type="text"
            className={styles.input}
            placeholder="联系方式（邮箱 / 社交账号，选填）"
            value={contact}
            data-testid={JAXP_TEST_IDS.visitorContactField}
            onChange={(event) => setContact(event.target.value)}
          />

          <textarea
            className={styles.textarea}
            placeholder="写下留言或面试时间建议 *"
            rows={3}
            value={content}
            data-testid={JAXP_TEST_IDS.visitorContentField}
            onChange={(event) => setContent(event.target.value)}
          />

          <button
            type="submit"
            className={styles.primaryBtn}
            disabled={isSubmitting}
            data-testid={JAXP_TEST_IDS.visitorSubmitButton}
          >
            {isSubmitting ? '正在提交...' : '发送邀约 / 留言'}
          </button>
        </form>
      </GlassCard>

      <div
        className={styles.innerScrollList}
        data-testid={JAXP_TEST_IDS.visitorMessageList}
        onMouseEnter={() => onToggleScrollLock?.(true)}
        onMouseLeave={() => onToggleScrollLock?.(false)}
      >
        {messages.map((msg) => (
          <GlassCard key={msg.id} className={styles.messageCard}>
            <div className={styles.messageHead}>
              <span className={styles.messageAuthor}>{msg.visitorName}</span>
              <span className={styles.categoryTag}>
                {msg.messageType === 'INTERVIEW_INVITE' ? '面试邀约' : '公开留言'}
              </span>
            </div>
            {msg.company ? <div className={styles.messageMeta}>{msg.company}</div> : null}
            <p className={styles.messageContent}>{msg.content}</p>
          </GlassCard>
        ))}
      </div>
    </EditorialColumn>
  );
}
