package me.eneisyou.jaxp.svc_twin_r4j.manager;

// 导入 Java 8+ 时间类型 Instant，表示与时区无关的 UTC 时间点（Jackson 3 默认按 ISO-8601 字符串序列化与反序列化）
import java.time.Instant;

/**
 * 【文件定位】数字分身短期会话快照不可变值对象（spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionSnapshot.java）
 *
 * - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-&gt; 通用能力管理层值对象（{@code manager/}）。
 * - 【作用与原理】
 *   使用 Java 25 原生不可变 {@code record} 封装单个访客最近一轮问答的持久化快照数据，
 *   包含会话标识、最近提问、回答摘要、累计轮次与最后活跃 UTC 时间；
 *   由 {@link TwinSessionManager} 使用 Jackson 3（{@code tools.jackson.databind.json.JsonMapper}）序列化为明文 UTF-8 JSON，
 *   存入 Redis 键 {@code twin:session:<sessionId>}（或降级保存在进程内 {@code ConcurrentHashMap}）。
 * - 【对比学习】
 *   1. <b>对比对照组 `spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionSnapshot.java`</b>：
 *      本路线未引入 Java 25 {@code ScopedValue} 上下文，因此快照仅保留 5 个核心业务字段（不含 {@code lastTraceId}）；
 *   2. <b>对比 Lombok `@Value`</b>：Java 25 原生 {@code record} 在语言与字节码层面直接提供 {@code final} 类、全参规范构造器、访问器与 {@code equals/hashCode/toString}，
 *      不依赖编译期注解生成，Jackson 3 直接按规范构造器反序列化且无需无参构造器或 setter，对 GraalVM AOT 更友好。
 * - 【多对多关联文件】
 *   * 构造与序列化读写方：{@code spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionManager.java}（{@code recordTurn()}、{@code findById()}）
 *   * 测试断言方：
 *     - {@code spring/svc_twin_r4j/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jChatServiceTest.java}
 *     - {@code spring/svc_twin_r4j/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_r4j/TwinR4jRedisIT.java}
 *
 * @param sessionId         规范化后的会话业务标识后缀（由 {@code TwinChatService#resolveSessionKey} 按“联系方式 → 姓名 → web-guest”计算，并经 {@code TwinSessionManager#normalizeSessionId} 兜底为 {@code "anonymous"}）
 * @param lastQuestion      访客在最近一轮对话中输入的原始提问文本（来自 {@code dto/TwinChatRequest.java#question}）
 * @param lastAnswerPreview 数字分身最近一次回复的精简预览（由 {@code TwinSessionManager#recordTurn} 对超过 120 字符的内容截断并追加 {@code "..."}，控制 Redis 单键大小）
 * @param turnCount         当前会话累计完成的问答轮次计数（从 1 起步，每轮递增 1 并刷新 30 分钟 TTL）
 * @param updatedAt         本轮快照写入时的 UTC 时间戳（由 {@code TwinSessionManager#recordTurn} 通过 {@code Instant.now()} 生成）
 */
public record TwinSessionSnapshot(
        // 参数含义：规范化后的会话键后缀，对应 Redis 键 twin:session:<sessionId> 的后缀部分（由 manager/TwinSessionManager.java 传入）
        String sessionId,
        // 参数含义：访客在最近一轮对话提交的原始提问文本（源头为 dto/TwinChatRequest.java 的 question 字段）
        String lastQuestion,
        // 参数含义：数字分身最近一次回复的截断预览（最多 120 字符加省略号，由 manager/TwinSessionManager.java#recordTurn 生成）
        String lastAnswerPreview,
        // 参数含义：该会话累计已完成的问答轮次总数（首次为 1，每轮递增 1）
        int turnCount,
        // 参数含义：本轮会话写入的 UTC 时间点，Jackson 3 按 ISO-8601 字符串读写
        Instant updatedAt
) {
}
