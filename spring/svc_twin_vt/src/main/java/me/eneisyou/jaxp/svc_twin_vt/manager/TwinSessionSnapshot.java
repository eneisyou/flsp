package me.eneisyou.jaxp.svc_twin_vt.manager;

// 导入 Java 8+ 时间类型 Instant，表示与时区无关的 UTC 时间点（Jackson 3 默认按 ISO-8601 字符串读写）
import java.time.Instant;

/**
 * 【文件定位】数字分身短期会话快照不可变值对象（spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionSnapshot.java）
 *
 * - 所属层级：后端 AI 数字分身域（虚拟线程路线）-&gt; 通用能力管理层值对象（{@code manager/}）。
 * - 【作用与原理】
 *   使用 Java 25 原生不可变 {@code record} 封装单个访客最近一轮问答的持久化快照数据，
 *   包含会话标识、最近提问、回答摘要、累计轮次、来自 {@link ScopedValue} 的请求追踪号 {@code lastTraceId} 以及 UTC 更新时间；
 *   由 {@link TwinSessionManager} 通过 Jackson 3（{@code tools.jackson.databind.json.JsonMapper}）序列化为明文 UTF-8 JSON，
 *   写入 Redis 键 {@code twin:session:<sessionId>}（或降级保存在本地 {@code ConcurrentHashMap} 中）。
 * - 【对比学习】
 *   1. <b>对比对照组 `spring/svc_twin_r4j/src/main/java/me/eneisyou/jaxp/svc_twin_r4j/manager/TwinSessionSnapshot.java`</b>：
 *      本类多出 {@code lastTraceId} 字段，用来验证 {@code TwinSessionManager#recordTurn} 在不增加方法形参的前提下，
 *      可以直接从 Java 25 {@code ScopedValue}（{@code context/TwinTraceContext.java}）读取追踪号并落盘到 Redis；
 *   2. <b>对比 Lombok `@Value`</b>：Java 25 {@code record} 由语言原生提供 {@code final} 类、规范构造器、访问器、{@code equals/hashCode/toString}，
 *      不依赖注解处理器生成字节码，Jackson 3 与 GraalVM AOT 均原生支持。
 * - 【多对多关联文件】
 *   * 构造与序列化写入方：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/manager/TwinSessionManager.java}（{@code recordTurn()}、{@code findById()}）
 *   * {@code lastTraceId} 数值来源：{@code spring/svc_twin_vt/src/main/java/me/eneisyou/jaxp/svc_twin_vt/context/TwinTraceContext.java}
 *   * 测试断言方：
 *     - {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtChatServiceTest.java}
 *     - {@code spring/svc_twin_vt/vmodel/d_put/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtResilienceIntegrationTest.java}
 *     - {@code spring/svc_twin_vt/vmodel/e_sit/java/me/eneisyou/jaxp/svc_twin_vt/TwinVtRedisIT.java}
 *
 * @param sessionId         规范化后的会话业务标识后缀（由 {@code TwinChatService#resolveSessionKey} 按“联系方式 → 姓名 → web-guest”计算，并经 {@code TwinSessionManager#normalizeSessionId} 兜底为 {@code "anonymous"}）
 * @param lastQuestion      访客在最近一轮对话提交的原始提问文本（来自 {@code dto/TwinChatRequest.java#question}）
 * @param lastAnswerPreview 数字分身最近一次回复的精简预览（由 {@code TwinSessionManager#recordTurn} 对超过 120 字符的内容截断并追加 {@code "..."}，避免 Redis 单键体积过大）
 * @param turnCount         当前会话累计完成的问答轮次总数（首次为 1，每调用一次 {@code recordTurn} 递增 1）
 * @param lastTraceId       写入本轮快照时从 {@code context/TwinTraceContext.java#currentTraceId()} 读取到的请求追踪号，便于从 Redis 反查后端日志
 * @param updatedAt         本轮快照写入时的 UTC 时间戳（由 {@code TwinSessionManager#recordTurn} 通过 {@code Instant.now()} 生成）
 */
public record TwinSessionSnapshot(
        // 参数含义：规范化后的会话键后缀，对应 Redis 键名 twin:session:<sessionId> 中的后缀部分（由 manager/TwinSessionManager.java 传入）
        String sessionId,
        // 参数含义：最近一轮问答中访客输入的完整问题文本（源头为 dto/TwinChatRequest.java 的 question 字段）
        String lastQuestion,
        // 参数含义：最近一轮回答的精简预览文本（最长 120 字符加省略号，由 manager/TwinSessionManager.java#recordTurn 截断生成）
        String lastAnswerPreview,
        // 参数含义：该会话累计已完成的问答轮次（从 1 开始，每轮递增 1，并触发 30 分钟过期时间滑动续期）
        int turnCount,
        // 参数含义：写入本轮快照时的链路追踪号（由 manager/TwinSessionManager.java 直接从 context/TwinTraceContext.java 读取）
        String lastTraceId,
        // 参数含义：本轮会话写入的 UTC 时间点，Jackson 3 序列化为 ISO-8601 字符串写入 Redis JSON
        Instant updatedAt
) {
}
