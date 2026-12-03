package me.eneisyou.sp_svc_resume_mybatis.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 【L1 文件定位】声明式 Spring Cache 独立开关配置类（纯 MyBatis 4.0.1 版简历服务）
 * <p>
 * - 核心职责：与 {@code sp_svc_resume_jpa} 保持完全一致的分层约定，将 {@code @EnableCaching} 从启动类拆离为独立配置类，
 *   统一开启声明式缓存切面基础设施，同时保护切片测试不会因为容器里没有 {@code CacheManager} 而启动崩溃。
 * - 上下游联动：本类生效后，{@link me.eneisyou.sp_svc_resume_mybatis.manager.ResumeCacheManager} 上的 {@code @Cacheable}
 *   与 {@code @CacheEvict} 开始正常工作，具体使用本地内存还是 Redis 由 {@code application.yaml} 中的 {@code spring.cache.type} 决定。
 */
// 【注解】@Configuration：声明本类是专门负责基础设施开关的 Spring 配置类，全量应用启动时自动生效，而在只加载局部组件的切片测试中会被自动排除。
@Configuration
// 【注解】@EnableCaching：打开 Spring 声明式缓存总开关，让容器自动为标注了 @Cacheable 和 @CacheEvict 的方法创建拦截代理；缺少本注解时 ResumeCacheManager 的缓存功能会静默失效。
@EnableCaching
public class ResumeCacheConfig {
}
