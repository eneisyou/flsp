// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的基础设施配置包下
package me.eneisyou.jaxp.svc_resume_jpa.config;

// 引入 Spring Cache 开关注解，用于注册基于代理的 @Cacheable / @CacheEvict 拦截器
import org.springframework.cache.annotation.EnableCaching;
// 引入 Spring 配置类注解，将本类声明为 Spring 容器的配置源
import org.springframework.context.annotation.Configuration;

/**
 * 【文件定位】纯 JPA 简历模块声明式缓存开关配置类（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/config/ResumeCacheConfig.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 基础设施配置层（{@code config}）。
 * - 【作用与原理】
 *   专门负责打开 Spring 声明式缓存代理开关，使 {@link me.eneisyou.jaxp.svc_resume_jpa.manager.ResumeCacheManager}
 *   方法上的 {@code @Cacheable} 和 {@code @CacheEvict} 注解在运行期真正被代理拦截执行。
 *   底层缓存存储位置由配置文件中的 {@code spring.cache.type} 决定：
 *   - 离线单元测试与独立集成测试：在 {@code spring/svc_resume_jpa/vmodel/d_put/resources/application.yml} 与 {@code application-test.yml} 中为 {@code simple}（进程内内存缓存）；
 *   - 生产与全栈单体运行：在 {@code spring/app_jpa/src/main/resources/application.yml} 中为 {@code redis}（托管 Redis 缓存）。
 * - 【调用链路】
 *   全量启动入口 {@code spring/app_jpa/src/main/java/me/eneisyou/jaxp/app_jpa/JaxpJpaApplication.java}（或测试入口
 *   {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaTestApplication.java}）扫描加载本配置类 -&gt;
 *   打开缓存代理 -&gt; {@link me.eneisyou.jaxp.svc_resume_jpa.manager.ResumeCacheManager} 上的缓存注解生效 -&gt;
 *   {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 实现首屏读缓存与写后清缓存。
 * - 【避坑提醒】
 *   绝对不能把 {@code @EnableCaching} 直接写在 {@code @SpringBootApplication} 启动类（如 {@code ResumeJpaTestApplication} 或 {@code JaxpJpaApplication}）上！
 *   因为运行 {@code spring/svc_resume_jpa/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_jpa/ResumeJpaRepositorySliceTest.java}（{@code @DataJpaTest} 持久层切片测试）时，
 *   Spring 只加载引导类和 JPA 相关组件，不装配 {@code CacheManager}；把 {@code @EnableCaching} 隔离在独立 {@code @Configuration} 类里，
 *   {@code @DataJpaTest} 会自动跳过本类，避免因容器缺少 {@code CacheManager} 而启动失败。
 * - 【对比学习】
 *   与 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/config/ResumeCacheConfig.java} 分层写法完全一致。
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   1. 作用与效果：声明本类是 Spring 基础设施配置类；全量上下文启动时自动加载，而在 `@DataJpaTest` / `@WebMvcTest` 等切片测试中被自动过滤跳过。
//   2. 等效替代：若无内部互调的 `@Bean` 方法，等效于 `@Configuration(proxyBeanMethods = false)`；标准 `@Configuration` 表达清晰且便于后续扩展自定义缓存 Bean。
@Configuration
// 【注解】@EnableCaching（来自 Spring Cache）：
//   1. 作用与效果：注册 `CacheInterceptor` 与缓存切面，使容器内所有 `@Cacheable` / `@CacheEvict` / `@CachePut` 注解生效；漏写本注解不会编译报错，但缓存会完全静默失效。
//   2. 等效替代：传统 Spring XML 配置 `<cache:annotation-driven/>` 或手工编写 AOP 环绕通知操作 `CacheManager`；注解写法与 Spring Boot 自动装配及 GraalVM AOT 完美兼容。
// 【规则级别】《框架强制》 必须开启 `@EnableCaching`，声明式缓存注解才会执行。
@EnableCaching
public class ResumeCacheConfig {
    // 本类仅用于独立承载 @EnableCaching 开关，避免污染 @SpringBootApplication 引导类，无需额外成员
}
