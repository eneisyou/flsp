package me.eneisyou.sp_svc_admin.dto;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的更新个人档案 JSON 载荷（对应 {@code PUT /api/v1/resume/profile}）
 * <p>
 * - 上下游联动：由 {@link ProfileForm#toPayload()} 转换生成，经 {@code ResumeAdminClient#updateProfile} 序列化发往 8081 服务。
 * - 设计取舍：采用 Java 25 不可变 Record 表达跨服务 RPC 契约，与面向 SSR 表单双向绑定的可变 {@link ProfileForm} 职责分离。
 */
public record ProfileUpdatePayload(
        // 【字段】候选人姓名
        String fullName,
        // 【字段】一句话职业定位
        String headline,
        // 【字段】详细个人简介
        String bio,
        // 【字段】常驻城市/远程说明
        String location,
        // 【字段】公开联系邮箱
        String email,
        // 【字段】GitHub 主页地址
        String githubUrl,
        // 【字段】前端 3D 虚拟形象模型路径（GLB）
        String avatarModelUrl,
        // 【字段】是否开放求职与面试沟通
        boolean openToWork
) {
}
