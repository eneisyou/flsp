package me.eneisyou.sp_svc_twin_vt.dto;

/**
 * 【L1 文件定位】数字分身代发面试邀约跨服务请求体（发往 {@code sp_svc_visitor} 访客微服务）
 * <p>
 * - 职责：当虚拟线程路线数字分身在对话中捕捉到面试官约谈意向时，组装本不可变 Java 25 {@code record}，
 *   经由 {@link me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient#submitMessage} 以 JSON 形式提交至下游访客服务落库。
 * - 上下游引用：
 *   * 生产方：{@code TwinChatService} 确定性邀约分支与 {@code TwinResumeAiTools} 大模型工具回调；
 *   * 消费方：下游访客微服务的 {@code POST /api/v1/visitor/messages} 端点。
 */
public record TwinVisitorInviteRequest(
        // 面试官或访客姓名，严格对齐下游访客服务入参中的 visitorName 字段
        String visitorName,
        // 面试官所属公司或招聘团队名称，便于在管理后台列表快速辨识来源
        String company,
        // 访客角色分类标签，由数字分身代发通道固定填写为 "Interviewer"
        String role,
        // 面试官预留的邮箱、微信或社交账号，供候选人后续直接联系敲定面试时间
        String contact,
        // 消息业务类型标识，经数字分身触发面试约谈时固定填写为 "INTERVIEW_INVITE"
        String messageType,
        // 面试官提问原文或由大模型提炼整理后的正式面试邀约说明
        String content
) {
}
