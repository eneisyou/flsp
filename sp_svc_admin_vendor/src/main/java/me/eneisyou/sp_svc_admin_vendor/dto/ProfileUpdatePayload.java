package me.eneisyou.sp_svc_admin_vendor.dto;

/**
 * 【文件定位】发往 {@code sp_svc_resume} 的更新个人档案不可变请求数据（sp_svc_admin_vendor/.../dto/ProfileUpdatePayload.java）
 * <p>
 * - 所属层级：后端跨服务请求数据传输对象层（dto/）。
 * - 【作用与原理】
 *   对应下游简历服务的 {@code PUT /api/v1/resume/profile} 请求体，以不可变 Java 25 {@code record} 结构承载已通过校验的个人档案字段。
 * - 【数据流向】
 *   {@link ProfileForm#toPayload()} 构造本对象 -> {@code ResumeAdminClient#updateProfile} 通过 Jackson 序列化为 JSON ->
 *   发往 8081 简历服务更新数据库并刷新缓存。
 * - 【对比学习】
 *   在 Java 8/11 时期，开发者常给普通类加 Lombok {@code @Value} 来模拟不可变值对象；
 *   而在 Java 25 + Spring Boot 4 中，原生 {@code record} 直接在语言和字节码层面提供全字段 {@code private final}、全参构造器与
 *   {@code equals/hashCode/toString}，且无需注解处理器改写源码，Jackson 3 与 GraalVM Native Image 都能零配置直接编解码。
 *   因此跨服务不可变请求数据首选 {@code record}，仅把 Lombok {@code @Getter/@Setter} 留给需要可变赋值的表单对象 {@link ProfileForm}。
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
        // 公开联系邮箱地址
        String email,
        // GitHub 个人主页链接
        String githubUrl,
        // 前台 3D 虚拟形象模型路径（GLB）
        String avatarModelUrl,
        // 是否开放求职与面试邀约
        boolean openToWork
) {
}
