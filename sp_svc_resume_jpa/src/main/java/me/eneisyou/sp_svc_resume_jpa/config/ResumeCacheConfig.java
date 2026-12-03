package me.eneisyou.sp_svc_resume_jpa.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * 【L1 文件定位】声明式 Spring Cache 独立开关配置类（纯 Spring Data JPA 版简历服务）
 * <p>
 * - 核心职责：专门负责打开 Spring 声明式缓存拦截器，把 {@code @EnableCaching} 从启动类 {@code ResumeJpaApplication} 中安全拆离。
 * - 为什么一定要单独建一个配置类而不是把注解直接写在启动类上？
 *   因为当开发者运行 {@code @DataJpaTest} 持久层切片测试时，Spring 只会加载启动类和 JPA 相关组件，会自动跳过普通的 {@code @Configuration} 配置类，
 *   同时也完全不会创建 {@code CacheManager}；如果启动类上直接贴了 {@code @EnableCaching}，切片测试一启动就会因为找不到缓存管理器而直接失败。
 * - 上下游联动：
 *   本类生效后，{@link me.eneisyou.sp_svc_resume_jpa.manager.ResumeCacheManager} 上的 {@code @Cacheable} 与 {@code @CacheEvict} 才会真正开始拦截方法调用；
 *   具体把数据存进本地内存还是存进 Redis，完全由 {@code application.yaml} 中的 {@code spring.cache.type} 配置决定。
 */
// 【注解】@Configuration：告诉 Spring 容器本类是一个专门存放基础设施配置的配置类，在全量应用启动时会被自动扫描加载，而在 @DataJpaTest 等持久层切片测试中会被自动排除，从而保护切片测试不因缺少缓存组件而报错。
@Configuration
// 【注解】@EnableCaching：正式打开 Spring 声明式缓存功能，让容器在启动阶段自动为所有标注了 @Cacheable 和 @CacheEvict 的组件创建代理拦截器；如果没有这个总开关，ResumeCacheManager 里的所有缓存注解都会静默失效而不会有任何报错提示。
@EnableCaching
public class ResumeCacheConfig {
}
