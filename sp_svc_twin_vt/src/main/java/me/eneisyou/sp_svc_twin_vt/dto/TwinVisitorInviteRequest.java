package me.eneisyou.sp_svc_twin_vt.dto;

/**
 * 【文件定位】数字分身代发面试邀约跨服务请求体（sp_svc_twin_vt/.../dto/TwinVisitorInviteRequest.java）
 * <p>
 * - 所属层级：后端跨服务数据传输层（dto/）。
 * - 【作用与原理】
 *   当数字分身在对话中捕捉到面试官的约谈或面试意向时，组装本不可变 Java 25 {@code record}，
 *   通过 {@link me.eneisyou.sp_svc_twin_vt.client.VisitorHttpClient#submitMessage} 序列化成 JSON 发送到下游访客微服务保存。
 * - 【数据流向】
 *   {@code TwinChatService}（内置规则引擎分支）或 {@code TwinResumeAiTools}（Spring AI 大模型工具回调）构造本对象 →
 *   {@code VisitorHttpClient} 发送至下游访客微服务 {@code POST /api/v1/visitor/messages}。
 */
public record TwinVisitorInviteRequest(
        // 面试官或访客姓名，与下游访客微服务接口的 visitorName 字段一一对应
        String visitorName,
        // 面试官所属公司或招聘团队名称，方便候选人在后台列表快速识别来源
        String company,
        // 访客角色分类标签，经数字分身代发通道时固定填为 "Interviewer"
        String role,
        // 面试官留下的邮箱、微信或社交账号，供候选人后续直接联系敲定面试时间
        String contact,
        // 消息业务类型标识，经数字分身触发面试邀约时固定填为 "INTERVIEW_INVITE"
        String messageType,
        // 面试官提问原文或由大模型整理出的正式面试邀约说明
        String content
) {
}
