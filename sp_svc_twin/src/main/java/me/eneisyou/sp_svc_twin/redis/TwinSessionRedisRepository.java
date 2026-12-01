package me.eneisyou.sp_svc_twin.redis;

import org.springframework.data.repository.CrudRepository;

/**
 * 【L1 文件定位】数字分身会话 Spring Data Redis 仓储接口
 * <p>
 * - 原理：继承通用 {@link CrudRepository} 后，Spring Data Redis 自动扫描并生成基于 {@code RedisKeyValueAdapter}
 *   的动态代理 Bean（无需手写 {@code @Repository}），提供与 JPA 几乎一致的 {@code save} / {@code findById} / {@code deleteById} 体验。
 * - 联动：由 {@link TwinSessionStore} 按 {@code me.eneisyou.redis.enabled} 开关安全调用（未开 Redis 时平滑降级内存 Map）。
 */
public interface TwinSessionRedisRepository extends CrudRepository<TwinSessionRedisEntity, String> {
}
