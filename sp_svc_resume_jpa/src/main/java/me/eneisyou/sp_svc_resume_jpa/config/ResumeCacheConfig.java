package me.eneisyou.sp_svc_resume_jpa.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 【文件定位】声明式 Spring Cache 独立开关配置类（sp_svc_resume_jpa/.../config/ResumeCacheConfig.java）
 * <p>
 * - 所属层级：微服务本地配置层。
 * - 【作用与原理】
 *   专门负责开启 Spring 声明式缓存拦截机制。开启后，Spring 容器会在初始化阶段扫描所有带有
 *   {@code @Cacheable}、{@code @CacheEvict} 注解的组件，并为它们创建代理拦截器；
 *   底层实际把缓存存放在本地内存（{@code simple}）还是分布式 Redis（{@code redis}），
 *   由 {@code application.yaml} 中的 {@code spring.cache.type} 决定。
 * - 【调用链路】
 *   本配置类生效后，{@link me.eneisyou.sp_svc_resume_jpa.manager.ResumeCacheManager} 上的缓存注解才会真正起作用，
 *   为 {@code ResumeJpaService#getBundle} 提供查询缓存并在写操作后自动清缓存。
 * - 【避坑提醒】
 *   不要把 {@code @EnableCaching} 直接写到启动类 {@code ResumeJpaApplication} 上！
 *   运行 {@code @DataJpaTest} 持久层切片测试时，Spring 只加载启动类与 JPA 相关组件，会跳过普通的 {@code @Configuration} 类，
 *   也不会装配 {@code CacheManager}；把 {@code @EnableCaching} 拆到本独立配置类后，全量启动正常开启缓存，
 *   切片测试又能干净跳过，不会因缺少 {@code CacheManager} 报错。
 */
// 【注解】@Configuration（来自 Spring Framework）：声明这是一个基础设施配置类；全量应用启动时会被自动扫描加载，
//   但在 `@DataJpaTest` 等持久层切片测试中会被自动排除。
@Configuration
// 【注解】@EnableCaching（来自 Spring Framework Cache）：开启 Spring 声明式缓存总开关，
//   让容器为带有 `@Cacheable` / `@CacheEvict` 的 Bean（即 `ResumeCacheManager`）生成缓存拦截代理。
// 【规则级别】[框架强制] 如果不加 `@EnableCaching`，方法上的 `@Cacheable` 和 `@CacheEvict` 会静默失效且没有任何启动报错。
@EnableCaching
public class ResumeCacheConfig {
}
