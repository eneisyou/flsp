// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的基础设施配置包下
package me.eneisyou.jaxp.svc_resume_mybatis.config;

// 引入 Spring Cache 开关注解，用于启用基于代理的 @Cacheable / @CacheEvict 拦截器
import org.springframework.cache.annotation.EnableCaching;
// 引入 Spring 配置类注解，将本类声明为 Spring 容器的配置源
import org.springframework.context.annotation.Configuration;

/**
 * 【文件定位】纯 MyBatis 简历模块声明式缓存开关配置类（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/config/ResumeCacheConfig.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 基础设施配置层（{@code config}）。
 * - 【作用与原理】
 *   专门打开 Spring 声明式缓存代理机制，让 {@link me.eneisyou.jaxp.svc_resume_mybatis.manager.ResumeCacheManager}
 *   方法上的 {@code @Cacheable} 和 {@code @CacheEvict} 注解在运行期真正被拦截执行。
 *   本类只负责“打开缓存开关”，不写死缓存存放在哪里：
 *   - 单元测试与独立集成测试：由 {@code spring/svc_resume_mybatis/vmodel/d_put/resources/application-test.yml} 和
 *     {@code spring/svc_resume_mybatis/vmodel/d_put/resources/application.yml} 配置 {@code spring.cache.type: simple}，走进程内内存缓存；
 *   - 生产与双单体全栈运行：由 {@code spring/app_mybatis/src/main/resources/application.yml} 配置 {@code spring.cache.type: redis}，
 *     走托管 Redis 缓存。
 * - 【依赖来源】
 *   - 启动入口：{@code spring/app_mybatis/src/main/java/me/eneisyou/jaxp/app_mybatis/JaxpMybatisApplication.java}
 *     或独立测试入口 {@code spring/svc_resume_mybatis/vmodel/d_put/java/me/eneisyou/jaxp/svc_resume_mybatis/ResumeMybatisTestApplication.java}
 *     在组件扫描时自动发现本配置类；
 *   - 依赖库：{@code spring/svc_resume_mybatis/pom.xml} 中引入的 {@code spring-boot-starter-cache}。
 * - 【对比学习】
 *   与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/config/ResumeCacheConfig.java} 写法完全一致。
 * - 【规则级别】《工程规范》 不要把 {@code @EnableCaching} 直接写在 {@code @SpringBootApplication} 启动类上，必须拆到独立配置类里；
 *   否则在只加载 Web 层的切片测试（例如 {@code @WebMvcTest}）中，启动类被加载但容器里没有配置完整的 {@code CacheManager} 时会引发上下文启动异常。
 */
// 【注解】@Configuration（来自 Spring Framework）：
//   1. 作用与效果：标识本类为 Spring 配置类，容器启动时会解析其上的配置注解并生成 CGLIB 配置代理（默认 `proxyBeanMethods = true`）。
//   2. 等效替代：若本类内部没有互相调用的 `@Bean` 方法，等效于 `@Configuration(proxyBeanMethods = false)` 或 `@Component`（仅就触发 `@EnableCaching` 而言）；
//      保留标准 `@Configuration` 能清晰表达“基础设施配置类”语义，方便后续按需追加自定义 `CacheManager` 或 `KeyGenerator` Bean。
@Configuration
// 【注解】@EnableCaching（来自 Spring Cache）：
//   1. 作用与效果：向 Spring 容器注册缓存拦截器（`CacheInterceptor`）和切点顾问，使容器内所有 Bean 方法上的
//      `@Cacheable`、`@CacheEvict`、`@CachePut` 注解生效；如果缺少本注解，这些注解不会编译报错，但运行期完全不会执行缓存读写。
//   2. 等效替代：早期 Spring XML 配置中的 `<cache:annotation-driven/>`，或手工编写 Spring AOP 环绕切面调用 `CacheManager`；
//      使用 `@EnableCaching` 与 Spring Boot 自动装配的 `CacheManager` 无缝衔接，且完全兼容 GraalVM AOT 处理。
@EnableCaching
public class ResumeCacheConfig {
    // 本类仅用于集中承载 @EnableCaching 开关注解，无需额外声明字段或方法
}
