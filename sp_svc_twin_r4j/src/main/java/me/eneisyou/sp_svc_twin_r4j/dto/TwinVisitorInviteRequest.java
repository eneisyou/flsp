package me.eneisyou.sp_svc_twin_r4j.dto;

/**
 * 【文件定位】数字分身代交面试邀约的跨服务请求对象（sp_svc_twin_r4j/.../dto/TwinVisitorInviteRequest.java）
 * <p>
 * - 所属层级：后端控制/远程交互层 -> 出站请求数据传输对象（dto/）。
 * - 【作用与原理】
 *   当面试官在数字分身对话中提出约谈意向时，由 {@code TwinChatService} 或 {@code TwinResumeAiTools}
 *   组装这个不可变的 Java 25 {@code record}，交给 {@code VisitorHttpClient} 转成 JSON 发往访客微服务保存。
 * - 【数据流向】
 *   {@code TwinChatService#dispatchInterviewInvite} / {@code TwinResumeAiTools#submitInterviewInvite} 组装本对象 →
 *   {@code VisitorHttpClient#submitMessage} 序列化为 JSON → 发往 {@code sp_svc_visitor_jpa}（8082）或 {@code sp_svc_visitor_mybatis}（8182）
 *   的 {@code POST /api/v1/visitor/messages} 接口存入数据库。
 */
public record TwinVisitorInviteRequest(
        // 面试官或访客称呼，对应下游访客服务入参的 visitorName 字段
        String visitorName,
        // 面试官所属公司或招聘团队名称，方便后续在管理后台识别邀约来源
        String company,
        // 访客身份标签，经由数字分身代发时固定填 "Interviewer"
        String role,
        // 面试官留下的联系邮箱、微信或 LinkedIn 地址，供候选人后续回访
        String contact,
        // 留言业务分类，经由数字分身代发时固定填 "INTERVIEW_INVITE" 以区别于普通公开留言
        String messageType,
        // 面试官原始提问或大模型提炼后的面试邀约正文
        String content
) {
}
