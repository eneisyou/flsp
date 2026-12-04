package me.eneisyou.sp_svc_admin_vendor.dto;

import java.util.List;

/**
 * 【文件定位】发往 {@code sp_svc_resume} 的新建作品项目不可变请求数据（sp_svc_admin_vendor/.../dto/ProjectCreatePayload.java）
 * <p>
 * - 所属层级：后端跨服务请求数据传输对象层（dto/）。
 * - 【作用与原理】
 *   对应下游简历服务的 {@code POST /api/v1/resume/projects} 请求体，承载校验并清洗完成后的新建项目结构化字段。
 * - 【数据流向】
 *   {@link ProjectForm#toPayload()} 把逗号分隔的技术栈字符串清洗拆分为 {@code List<String>} 并构建本对象 ->
 *   {@code ResumeAdminClient#createProject} 序列化为 JSON 发送给 8081 简历服务保存并刷新缓存。
 * - 【对比学习】
 *   旧项目常通过 Lombok {@code @Value} 为传输对象生成只读字段与构造器；在 Java 25 中改用原生 {@code record}
 *   可以直接省去第三方编译期代码生成步骤，数据结构更紧凑清晰，并且得到 Jackson 3 与 GraalVM Native Image 的原生支持。
 */
public record ProjectCreatePayload(
        // 项目 URL 友好唯一标识（仅允许小写字母、数字与连字符）
        String slug,
        // 项目主标题
        String title,
        // 项目副标题（选填）
        String subtitle,
        // 项目所属分类标签
        String category,
        // 列表页展示的一句话核心简介
        String summary,
        // 详情页完整介绍正文或 Markdown
        String content,
        // 封面图片链接地址（选填）
        String coverUrl,
        // 清洗后的结构化技术栈标签列表
        List<String> techStack,
        // 源码仓库链接（选填）
        String repoUrl,
        // 在线演示地址（选填）
        String demoUrl,
        // 是否标记为首页精选项目
        boolean highlight,
        // 展示排序权重（数值越小越靠前）
        int displayOrder
) {
}
