package me.eneisyou.sp_svc_twin_vt.manager;

import java.time.Instant;

/**
 * 【L1 文件定位】数字分身短期会话快照值对象（Java 25 {@code record} + Jackson 3 JSON + {@code ScopedValue} 链路印记）
 * <p>
 * - 职责：以不可变值对象承载单个访客在数字分身中的最近提问、回答摘要、累计对话轮次、最后一次写入该快照时的
 *   {@code ScopedValue} 请求追踪码 {@code lastTraceId} 以及最后活跃时间戳，由 {@link TwinSessionManager}
 *   通过 Jackson 3 序列化为标准 JSON 写入 Redis 键 {@code twin:session:<sessionId>}。
 * - Java 25 {@code record} 与老项目 Lombok {@code @Value} 的核心对比：
 *   1) 过去在 Java 8/11 中要写一个不可变 DTO，往往得给普通类贴上 Lombok {@code @Value}（甚至再叠 {@code @Builder} 与
 *      {@code @Jacksonized}）才能免去几十行 getter、构造器、{@code equals/hashCode} 样板代码；
 *   2) Java 25 原生 {@code record} 从语言与字节码层面直接确立不可变语义，不需要任何编译期语法树魔改插件，
 *      且与 Spring Boot 4.2 默认的 Jackson 3 以及 GraalVM Native Image 天然零阻力适配！
 * - 上下游引用：
 *   * 写入方：{@link TwinSessionManager#recordTurn(String, String, String)} 构造并写入 Redis（30 分钟滑动续期）；
 *   * 读取方：{@link TwinSessionManager#findById(String)} 反序列化还原，同时在集成测试中用于核验 {@code ScopedValue} 透传结果。
 */
public record TwinSessionSnapshot(
        // 会话唯一业务键后缀（优先取访客联系方式，其次取姓名，匿名访客统一归入 "web-guest"）
        String sessionId,
        // 访客在最近一轮对话中输入的原始提问文本，供后续多轮上下文扩展使用
        String lastQuestion,
        // 数字分身最近一次回复的精简预览（超过 120 字符自动截断），防止单个大文本快照浪费 Redis 内存
        String lastAnswerPreview,
        // 当前会话累计完成的问答轮次计数，每轮对话递增 1 并同步续期 30 分钟有效期
        int turnCount,
        // 写入本轮快照时从 Java 25 ScopedValue（TwinTraceContext）安全读取到的请求追踪号，便于线上从 Redis 反向定位日志
        String lastTraceId,
        // 本轮会话记录的 UTC 更新时间戳，由 Jackson 3 自动按 ISO-8601 格式完成序列化与反序列化
        Instant updatedAt
) {
}
