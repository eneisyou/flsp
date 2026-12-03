package me.eneisyou.sp_svc_admin_vendor.dto;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的更新个人档案不可变 JSON 载荷（对应 {@code PUT /api/v1/resume/profile}）
 * <p>
 * - 上下游联动：由 {@link ProfileForm#toPayload()} 构造生成，经 {@code ResumeAdminClient#updateProfile} 序列化发往 8081 简历服务。
 * - 现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 教学对照：
 *   在 Java 8/11 时代，为了表达“全字段 private final + 全参构造器 + equals/hashCode/toString”的不可变值对象，开发者通常会给普通 class 标注
 *   Lombok {@code @Value}；但在 Java 25 + Spring Boot 4 时代，语言原生 {@code record} 直接在字节码和反射元数据层提供同等不可变语义，
 *   无需注解处理器改写 AST，且 Jackson 3 与 GraalVM Native Image 对原生 Record 零额外配置即可高效编解码——因此不可变传输载荷一律首选 {@code record}，
 *   而把 Lombok {@code @Getter/@Setter} 仅保留给需要无参构造与可变赋值的 {@link ProfileForm} 等视图表单对象！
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
        // 前台 3D 虚拟形象资产路径（GLB）
        String avatarModelUrl,
        // 是否开放求职与面试沟通状态标识
        boolean openToWork
) {
}
