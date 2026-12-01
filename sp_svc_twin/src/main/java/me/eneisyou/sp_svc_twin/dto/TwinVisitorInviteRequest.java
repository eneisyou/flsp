package me.eneisyou.sp_svc_twin.dto;

/**
 * 【L1 文件定位】数字分身代发面试邀约跨服务请求体（发往 {@code sp_svc_visitor}）
 * <p>
 * - 上下游联动：经 {@code VisitorHttpClient#submitMessage} 序列化后，匹配 {@code sp_svc_visitor} 的 {@code CreateVisitorMessageRequest}。
 */
public record TwinVisitorInviteRequest(
        // 【字段】面试官或访客姓名（对齐 CreateVisitorMessageRequest.visitorName）
        String visitorName,
        // 【字段】所属公司或团队
        String company,
        // 【字段】角色身份（由数字分身固定填写为 "Interviewer"）
        String role,
        // 【字段】联系方式（邮箱/微信等）
        String contact,
        // 【字段】消息业务类型（由数字分身固定填写为 "INTERVIEW_INVITE"）
        String messageType,
        // 【字段】面试邀约正文内容
        String content
) {
}
