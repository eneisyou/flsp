package me.eneisyou.sp_svc_twin_r4j.dto;

/**
 * 【L1 文件定位】数字分身代发面试邀约的跨服务请求载荷（发往 {@code sp_svc_visitor} 访客微服务）
 * <p>
 * - 职责：当面试官在对话中表达约谈意向时，由 {@code TwinChatService} 或 Spring AI 工具 {@code TwinResumeAiTools}
 *   组装本不可变 {@code record}，经由 {@code VisitorHttpClient} 序列化为 JSON 发送给下游访客微服务落库。
 * - 上下游引用：
 *   * 生产方：{@code TwinChatService#dispatchInterviewInvite} 与 {@code TwinResumeAiTools#submitInterviewInvite}；
 *   * 消费方：通过 HTTP POST 发送至下游访客微服务的 {@code POST /api/v1/visitor/messages} 接口。
 */
public record TwinVisitorInviteRequest(
        // 面试官或访客的称呼，与下游访客服务入参中的 visitorName 字段保持一一对应
        String visitorName,
        // 面试官所属的公司或招聘团队名称，方便后续在管理后台快速识别邀约来源
        String company,
        // 访客身份角色标签，经由数字分身通道代发时统一固定填写为 "Interviewer"
        String role,
        // 面试官留下的联系邮箱、微信或 LinkedIn 地址，用于候选人后续回访确认面试时段
        String contact,
        // 消息业务分类枚举值，经由数字分身触发约谈时固定填写为 "INTERVIEW_INVITE" 以便与普通留言区分
        String messageType,
        // 面试官原始提问或大模型汇总后的面试邀约正文详情
        String content
) {
}
