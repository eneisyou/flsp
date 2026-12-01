package me.eneisyou.sp_svc_resume.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 【L1 文件定位】声明式 Spring Cache 独立开关配置类
 * <p>
 * - 职责：将 {@code @EnableCaching} 从启动类 {@code ResumeApplication} 中解耦出来。
 * - 为什么必须独立成 {@code @Configuration} 类？
 *   【原理】在运行 {@code @DataJpaTest} / {@code @WebMvcTest} 等切片测试时，Spring 只加载启动类而不扫描普通
 *   {@code @Configuration} 配置类，从而彻底避免切片测试因缺少 {@code CacheManager} 而崩溃！
 * - 上下游联动：
 *   * 激活 {@link me.eneisyou.sp_svc_resume.manager.ResumeCacheManager} 中的 {@code @Cacheable} / {@code @CacheEvict}；
 *   * 底层缓存后端由 {@code application.yaml} 中的 {@code spring.cache.type}（{@code simple} / {@code redis}）决定。
 */
// 【注解】@Configuration：声明本类为 Spring 配置类，容器启动全量上下文时扫描并应用其上的特性开关。
// 【原理】拆为独立 @Configuration 而非贴在 ResumeApplication 上，是为了让 @DataJpaTest 等切片测试按规则跳过本类，避免缺少 CacheManager 报错。
// 【性质】[Spring Boot 切片测试最佳实践]
@Configuration
// 【注解】@EnableCaching：开启 Spring 声明式缓存代理基础设施（注册 CacheInterceptor 与 BeanFactoryCacheOperationSourceAdvisor）。
// 【原理】启动后自动扫描所有 Bean 上标注了 @Cacheable / @CacheEvict / @CachePut 的方法并生成代理拦截，底层对接 CacheManager（由 spring.cache.type 决定 simple 或 redis）。
// 【性质】[Spring Cache 强制开关] 若缺失本注解，ResumeCacheManager 中的 @Cacheable 与 @CacheEvict 将静默完全不生效！
// 【联动】直接激活 manager/ResumeCacheManager 的缓存读取与驱逐切面。
@EnableCaching
public class ResumeCacheConfig {
}
