package me.eneisyou.sp_svc_resume_mybatis.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 【文件定位】声明式 Spring Cache 开关配置类（sp_svc_resume_mybatis/.../config/ResumeCacheConfig.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 基础设施配置层。
 * - 【作用与原理】
 *   专门开启 Spring 声明式缓存代理机制，使 {@link me.eneisyou.sp_svc_resume_mybatis.manager.ResumeCacheManager} 上的
 *   {@code @Cacheable} 和 {@code @CacheEvict} 注解真正生效。具体使用进程内内存缓存还是 Redis 缓存，
 *   由 {@code application.yaml} 中的 {@code spring.cache.type} 配置项决定。
 * - 【规则级别】[工程规范] 将 {@code @EnableCaching} 从启动类拆到独立配置类中，防止只加载 Web 层的切片测试因为容器里缺少
 *   {@code CacheManager} Bean 而直接启动失败。
 * - 【对比学习】与 {@code sp_svc_resume_jpa/.../config/ResumeCacheConfig} 保持完全一致的分层写法。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个 Spring 配置类；完整启动应用时会自动加载，
//   但在仅测试 Controller 的切片测试（如 `@WebMvcTest`）中不会被误加载。
@Configuration
// 【注解】@EnableCaching（来自 Spring Framework）：打开声明式缓存功能，让 Spring 为标注了 `@Cacheable` / `@CacheEvict`
//   的方法生成代理拦截器。如果漏写此注解，方法上的缓存注解不会报错但完全不会生效。
@EnableCaching
public class ResumeCacheConfig {
}
