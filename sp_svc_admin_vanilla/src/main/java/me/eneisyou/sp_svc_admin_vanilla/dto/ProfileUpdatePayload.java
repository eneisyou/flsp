package me.eneisyou.sp_svc_admin_vanilla.dto;

/**
 * 【文件定位】发往 {@code sp_svc_resume} 的更新个人档案不可变 JSON 请求载荷（sp_svc_admin_vanilla/.../dto/ProfileUpdatePayload.java）
 * <p>
 * - 所属层级：后端远程调用请求数据结构层（dto/）。
 * - 【作用与原理】
 *   对应下游简历服务 {@code PUT /api/v1/resume/profile} 接口的 JSON 请求体结构，把管理员修改并校验通过后的个人档案数据
 *   以不可变值对象的形式交给 {@code RestClient} 序列化发送。
 * - 【调用链路】
 *   由 {@link ProfileForm#toPayload()} 构造 → 传入 {@link me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient#updateProfile(ProfileUpdatePayload)} →
 *   经 Jackson 3 序列化为 JSON 发送至 8081 简历服务。
 * - 【对比学习】
 *   旧版 Java 8/11 项目常用普通类加 Lombok {@code @Value} 来模拟不可变传输对象；
 *   而在 Java 25 + Spring Boot 4 中，语言原生 {@code record} 天然具备全字段 {@code private final}、规范全参构造器和值语义 {@code equals/hashCode/toString}，
 *   无需额外编译期代码生成，且对 Jackson 3 与 GraalVM 原生编译更加友好，是跨服务 HTTP 请求载荷的首选写法。
 */
public record ProfileUpdatePayload(
        // 候选人显示姓名
        String fullName,
        // 一句话职业定位标题
        String headline,
        // 个人详细介绍正文
        String bio,
        // 常驻城市或远程办公说明
        String location,
        // 公开联系邮箱
        String email,
        // GitHub 主页地址
        String githubUrl,
        // 前台 3D 虚拟形象模型资源路径（GLB 文件）
        String avatarModelUrl,
        // 是否开放求职与面试沟通
        boolean openToWork
) {
}
