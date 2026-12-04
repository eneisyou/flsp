package me.eneisyou.sp_svc_admin_vanilla.dto;

import java.util.List;

/**
 * 【文件定位】发往 {@code sp_svc_resume} 的新建作品项目不可变 JSON 请求载荷（sp_svc_admin_vanilla/.../dto/ProjectCreatePayload.java）
 * <p>
 * - 所属层级：后端远程调用请求数据结构层（dto/）。
 * - 【作用与原理】
 *   对应下游简历服务 {@code POST /api/v1/resume/projects} 接口的 JSON 请求体结构，把经过表单校验与技术栈拆分清洗后的项目数据
 *   打包为只读不可变对象，交由 {@code RestClient} 序列化后发往下游简历服务保存。
 * - 【调用链路】
 *   由 {@link ProjectForm#toPayload()} 构造 → 传入 {@link me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient#createProject(ProjectCreatePayload)} →
 *   序列化为 JSON 发往 8081 简历服务。
 * - 【对比学习】
 *   相比早期依赖 Lombok {@code @Value} 生成不可变类的做法，Java 25 原生 {@code record} 是语言内置的一等语法，
 *   代码量更少、语义更直白，Jackson 3 可直接读取规范构造器完成序列化，没有任何反射黑盒。
 */
public record ProjectCreatePayload(
        // 项目 URL 友好唯一标识（仅包含小写字母、数字与连字符）
        String slug,
        // 项目主标题
        String title,
        // 项目副标题（选填）
        String subtitle,
        // 项目所属分类名称
        String category,
        // 一句话核心简介
        String summary,
        // 项目详细介绍正文或 Markdown 内容（选填）
        String content,
        // 项目封面图地址（选填）
        String coverUrl,
        // 清洗后的结构化技术栈标签列表
        List<String> techStack,
        // 源码仓库链接（选填）
        String repoUrl,
        // 在线演示链接（选填）
        String demoUrl,
        // 是否标记为首页精选项目
        boolean highlight,
        // 展示排序权重（数值越小显示越靠前）
        int displayOrder
) {
}
