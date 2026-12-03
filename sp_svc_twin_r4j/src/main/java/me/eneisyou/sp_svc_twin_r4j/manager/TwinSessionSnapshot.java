package me.eneisyou.sp_svc_twin_r4j.manager;

import java.time.Instant;

/**
 * 【L1 文件定位】数字分身短期会话快照值对象（Java 25 {@code record} + Jackson 3 JSON 序列化模型）
 * <p>
 * - 职责：以完全不可变的数据载体保存单个面试官或访客的最近一轮提问、回答摘要、累计对话轮次与最后活跃时间，
 *   由 {@link TwinSessionManager} 使用 Jackson 3 的 {@code JsonMapper} 序列化为纯 UTF-8 JSON 字符串存入 Redis。
 * - 为什么在 Java 25 中首选原生 {@code record} 而不是老项目常见的 Lombok {@code @Value} 或 {@code @Data}？
 *   1) 在 Java 8/11 时代，开发者必须借助 Lombok 的 {@code @Value} 在编译期魔改抽象语法树来生成不可变类的
 *      {@code final} 字段、全参构造器、{@code equals/hashCode/toString}，升级 JDK 时常因编译器内部 API 变化而报错；
 *   2) Java 25 原生 {@code record} 是语言级一等公民，零编译期插件魔法、字节码更紧凑，且 Spring Boot 4.2 默认的
 *      Jackson 3 能够不依赖无参构造器与反射 setter 直接按规范构造器反序列化，在 GraalVM Native Image 下也无需额外反射配置！
 * - 上下游引用：
 *   * 生产与持久化方：{@link TwinSessionManager#recordTurn(String, String, String)} 负责构造并写入 Redis 或内存降级表；
 *   * 读取与断言方：{@link TwinSessionManager#findById(String)} 与单元测试用于核对会话轮次递增值与最新问答预览。
 */
public record TwinSessionSnapshot(
        // 会话唯一业务标识（优先取访客留下的联系方式，其次取姓名，匿名访客统一落到 "web-guest"）
        String sessionId,
        // 该访客最近一次向数字分身提出的问题原文，方便多轮对话追溯上下文语义
        String lastQuestion,
        // 数字分身最近一次回复的截断摘要（限制在 120 字符内），避免超长回答直接塞满 Redis 内存空间
        String lastAnswerPreview,
        // 该会话截至目前累计完成的问答轮次计数，每次成功对话自动递增 1 并同步续期 30 分钟 TTL
        int turnCount,
        // 本次会话最后活跃的 UTC 时间戳，Jackson 3 原生支持 java.time.Instant 的标准 ISO-8601 字符串编解码
        Instant updatedAt
) {
}
