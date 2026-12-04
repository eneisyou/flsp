package me.eneisyou.sp_svc_twin_r4j.manager;

import java.time.Instant;

/**
 * 【文件定位】数字分身短期会话快照数据模型（sp_svc_twin_r4j/.../manager/TwinSessionSnapshot.java）
 * <p>
 * - 所属层级：后端通用能力管理层 -> Redis 缓存值对象（manager/）。
 * - 【作用与原理】
 *   以不可变的 Java 25 {@code record} 保存单个访客或面试官的最近一轮提问、回答摘要、累计对话轮数和最后活跃时间，
 *   交由 {@link TwinSessionManager} 使用 Jackson 3 的 {@code JsonMapper} 序列化为纯 UTF-8 JSON 存入 Redis。
 * - 【对比学习】为什么在 Java 25 中首选原生 {@code record} 而不是老项目里常见的 Lombok {@code @Value}？
 *   在早年 Java 8/11 时代，为了少写不可变类的 {@code final} 字段、全参构造器和 {@code equals/hashCode/toString}，
 *   大家常在类上贴 Lombok 的 {@code @Value}；现在 Java 25 原生 {@code record} 已经把这些能力全部做进了语言本身，
 *   并且 Spring Boot 4.2 默认的 Jackson 3 可以直接按 {@code record} 构造器反序列化，不需要无参构造器或 setter，
 *   打包 GraalVM 原生镜像时也更省心。
 * - 【调用链路】
 *   由 {@link TwinSessionManager#recordTurn(String, String, String)} 构造并写入 Redis / 本地内存，
 *   由 {@link TwinSessionManager#findById(String)} 与单元测试读取并校验轮次递增。
 */
public record TwinSessionSnapshot(
        // 会话唯一标识（优先用访客联系方式，其次用访客姓名，匿名访客统一为 "web-guest"）
        String sessionId,
        // 该访客最近一次向数字分身提出的问题原文
        String lastQuestion,
        // 数字分身最近一次回复的截断预览（最多保留 120 字符，避免长回复占用过多 Redis 内存）
        String lastAnswerPreview,
        // 该会话截至目前累计完成的问答轮数，每轮问答成功自动加 1 并续期 30 分钟 TTL
        int turnCount,
        // 本次会话最后活跃的 UTC 时间戳，Jackson 3 原生支持把 Instant 按标准 ISO-8601 字符串读写
        Instant updatedAt
) {
}
