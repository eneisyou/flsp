package me.eneisyou.sp_svc_twin_vt.manager;

import java.time.Instant;

/**
 * 【文件定位】数字分身短期会话快照值对象（sp_svc_twin_vt/.../manager/TwinSessionSnapshot.java）
 * <p>
 * - 所属层级：后端通用能力管理层值对象（manager/）。
 * - 【作用与原理】
 *   以不可变 Java 25 {@code record} 记录单个访客在数字分身中的最近提问、回答摘要、累计对话轮次、
 *   写入本轮快照时的 {@code ScopedValue} 请求追踪号 {@code lastTraceId}，以及最后活跃时间；
 *   由 {@link TwinSessionManager} 通过 Jackson 3 序列化成标准 JSON 写入 Redis 键 {@code twin:session:<sessionId>}。
 * - 【对比学习】
 *   1. <b>相比 {@code sp_svc_twin_r4j} 的同名快照</b>：本模块多记录了一个 {@code lastTraceId} 字段，
 *      直观展示 Java 25 {@code ScopedValue} 无需层层传参就能把入口追踪号一路保存到持久化快照中；
 *   2. <b>相比老项目常用的 Lombok {@code @Value}</b>：Java 25 原生 {@code record} 直接从语言和字节码层面保证不可变，
 *      免去了写 getter、构造器、{@code equals/hashCode} 的样板代码，也无需依赖编译期注解插件，对 Jackson 3 与 GraalVM 原生编译更加友好。
 * - 【数据流向】
 *   {@link TwinSessionManager#recordTurn} 创建本快照并序列化写入 Redis（30 分钟滑动续期）→
 *   {@link TwinSessionManager#findById} 反序列化还原供后续对话轮次与集成测试核对。
 */
public record TwinSessionSnapshot(
        // 会话唯一业务键后缀（优先取访客联系方式，其次取访客姓名，匿名访客统一归入 "web-guest"）
        String sessionId,
        // 访客在最近一轮对话中输入的原始提问文本，供后续多轮上下文扩展使用
        String lastQuestion,
        // 数字分身最近一次回复的精简预览（超过 120 字符自动截断），防止大段文本占用过多 Redis 内存
        String lastAnswerPreview,
        // 当前会话累计完成的问答轮次计数，每轮对话递增 1 并同步续期 30 分钟有效期
        int turnCount,
        // 写入本轮快照时从 Java 25 ScopedValue（TwinTraceContext）读取到的请求追踪号，便于线上从 Redis 反向定位日志
        String lastTraceId,
        // 本轮会话记录的 UTC 更新时间戳，由 Jackson 3 自动按 ISO-8601 格式完成序列化与反序列化
        Instant updatedAt
) {
}
