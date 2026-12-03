package me.eneisyou.sp_svc_admin_vanilla.dto;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的更新个人档案不可变 JSON 载荷（对应 {@code PUT /api/v1/resume/profile}）
 * <p>
 * - 上下游联动：由 {@link ProfileForm#toPayload()} 构造生成，经 {@code ResumeAdminClient#updateProfile} 序列化发往 8081 简历服务。
 * - 现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 教学对照：
 *   旧版 Java 代码通常给普通类加上 Lombok {@code @Value} 来模拟不可变值对象；而在 Java 25 + Spring Boot 4 中，
 *   语言原生 {@code record} 自带全部字段 {@code private final}、规范全参构造器与值语义 {@code equals/hashCode/toString}，
 *   同时让 Jackson 3 与 GraalVM Native Image 无需依赖注解处理器黑盒即可零反射障碍序列化，是跨服务 RPC 载荷的首选形态。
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
        // 前台 3D 虚拟形象模型资源路径（GLB）
        String avatarModelUrl,
        // 是否开放求职与面试沟通
        boolean openToWork
) {
}
