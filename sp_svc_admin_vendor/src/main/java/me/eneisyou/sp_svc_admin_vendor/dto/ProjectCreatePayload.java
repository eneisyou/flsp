package me.eneisyou.sp_svc_admin_vendor.dto;

import java.util.List;

/**
 * 【L1 文件定位】管理后台发往 {@code sp_svc_resume} 的新建作品项目不可变 JSON 载荷（对应 {@code POST /api/v1/resume/projects}）
 * <p>
 * - 上下游联动：由 {@link ProjectForm#toPayload()} 将逗号分隔文本转为 {@code List<String>} 后构建，
 *   经 {@code ResumeAdminClient#createProject} 发送至 8081 简历服务入库并刷新缓存。
 * - 现代 Java 25 {@code record} vs 旧版 Lombok {@code @Value} 教学对照：
 *   旧项目常通过 Lombok {@code @Value} 为数据传输对象生成只读字段与构造器；而在 Java 25 中使用原生 {@code record}
 *   可以直接消除第三方编译期黑盒改写，拥有最紧凑的不可变数据结构、语义清晰的组件访问器，以及 Jackson 3 / GraalVM Native Image 的一级原生支持。
 */
public record ProjectCreatePayload(
        // 项目 URL 友好唯一标识（小写字母、数字与连字符）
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
