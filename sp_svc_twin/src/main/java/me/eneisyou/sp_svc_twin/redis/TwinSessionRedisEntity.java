package me.eneisyou.sp_svc_twin.redis;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;

import java.time.Instant;

/**
 * 【L1 文件定位】数字分身短期会话上下文 Redis 实体（{@code @RedisHash} 对象映射教学标杆）
 * <p>
 * - Redis 用法对照（本项目核心设计）：
 *   * <b>方案 A（{@code sp_svc_resume/.../ResumeCacheManager}）</b>：声明式 Spring Cache（{@code @Cacheable}），适合缓存整包只读查询结果；
 *   * <b>方案 B（本类）</b>：Spring Data Redis {@code @RedisHash} 实体映射，把 Java 对象直接存成 Redis Hash 结构
 *     （Key 形如 {@code twin:session:<sessionId>}），并支持动态独立 TTL 过期与像 JPA 一样的 {@code CrudRepository} 操作！
 * - 上下游引用：
 *   * 仓储：{@link TwinSessionRedisRepository}；
 *   * 弹性封装：{@link TwinSessionStore}（有 Redis 写 Redis，无 Redis 自动降级内存 Map）；
 *   * 业务调用：{@code TwinChatService#chat} 记录每位面试官访客的对话轮次与最近问题。
 */
// 【注解】@Data：Lombok 组合注解（@Getter + @Setter + @ToString + @EqualsAndHashCode + @RequiredArgsConstructor）
//   - [取舍] 与 JPA 实体避用 @Data 不同，Redis Hash 实体无延迟加载代理，使用 @Data 简洁安全。
@Data
// 【注解】@Builder：Lombok 建造者模式注解，在 TwinSessionStore#recordTurn 中支持链式构造会话快照对象
@Builder
// 【注解】@NoArgsConstructor：生成无参构造器，供 Spring Data Redis 反序列化 Hash 字段回 Java 对象时反射实例化
//   - [强制] 配合 @Builder 使用时必须显式补全无参构造与全参构造，否则框架反序列化会报错。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：生成全参构造器（@Builder 内部依赖全参构造器完成对象组装）
@AllArgsConstructor
// 【注解】@RedisHash：Spring Data Redis 对象映射核心注解，将本类映射到 Redis Hash 命名空间 "twin:session"（物理 Key 形如 twin:session:{sessionId}），默认 TTL 1800 秒（30 分钟）
//   - 底层机制：调用 CrudRepository#save 时底层自动执行 HSET 逐字段写入 Hash，并同步维护过期时间与主键索引集合；
//   - [对照] 对比 sp_svc_resume 的 @Cacheable 整包缓存，@RedisHash 更适合有独立主键、需频繁增量读写与动态续期的会话态实体。
@RedisHash(value = "twin:session", timeToLive = 1800L)
public class TwinSessionRedisEntity {

    /**
     * 【作用】标识 Redis Hash 主键（注意导入的是 {@code org.springframework.data.annotation.Id}，
     *         而非 JPA 的 {@code jakarta.persistence.Id}！这是新手最容易导错包的坑）。
     * 【性质】[Spring Data Redis 强制]
     */
    // 【注解】@Id：Spring Data 通用主键注解（org.springframework.data.annotation.Id），拼接在 @RedisHash 前缀后组成完整 Redis Key
    @Id
    private String sessionId;

    /** 【作用】记录该访客最近一次提问内容，供多轮上下文参考 */
    private String lastQuestion;

    /** 【作用】记录最近一次回答摘要（截断存储，避免大文本膨胀 Redis 内存） */
    private String lastAnswerPreview;

    /** 【作用】该会话累计对话轮数 */
    private int turnCount;

    /** 【作用】最后活跃时间戳 */
    private Instant updatedAt;

    /**
     * 【作用】动态覆盖类级别默认 TTL（单位默认秒），允许按访客活跃度弹性续期。
     * 【原理】Spring Data Redis 写入时自动对该 Key 执行 {@code EXPIRE twin:session:<id> <ttlSeconds>}。
     */
    // 【注解】@TimeToLive：Spring Data Redis 动态过期时间字段注解（默认单位 TimeUnit.SECONDS），覆盖类级默认 TTL 实现单会话弹性续期
    @TimeToLive
    private Long ttlSeconds;
}
