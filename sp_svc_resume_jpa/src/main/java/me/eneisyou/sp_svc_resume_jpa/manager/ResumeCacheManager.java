package me.eneisyou.sp_svc_resume_jpa.manager;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 【文件定位】简历聚合数据缓存管理器（sp_svc_resume_jpa/.../manager/ResumeCacheManager.java）
 * <p>
 * - 所属层级：通用业务管理层（Manager 层），集中负责声明式 Spring Cache 读写与失效。
 * - 【作用与原理】
 *   将高频访问的「首屏完整简历数据包」的缓存查询与写后清理逻辑独立放到本组件中：
 *   所有缓存区名称常量、读取规则和清除规则都集中维护在这里，避免在多个 Service 方法里手写字符串拼错导致旧缓存清不掉。
 * - 【调用链路】
 *   {@code config/ResumeCacheConfig} 上的 {@code @EnableCaching} 打开缓存拦截开关 ->
 *   Spring 自动为本 Bean 创建缓存代理，并把底层存取委托给容器里的 {@code CacheManager}（按 {@code spring.cache.type} 决定是内存 {@code ConcurrentMapCacheManager} 还是 {@code RedisCacheManager}） ->
 *   {@code ResumeJpaService} 在查询首屏时调用 {@link #getOrLoadBundle}，在任何档案/项目/技能写操作后调用 {@link #evictResumeBundle}。
 * - 【避坑提醒】为什么不直接把 {@code @Cacheable} 写在 {@code ResumeJpaService} 的方法上，而要单独拆出本 Manager？
 *   Spring 声明式缓存（以及 {@code @Transactional}）底层依赖 Spring AOP 动态代理拦截外部调用：
 *   如果同一个 Service 类里方法 A 用 {@code this.方法B()} 调用本类的 {@code @Cacheable} 方法，这次调用不会经过 Spring 代理对象，
 *   缓存注解会静默失效！把缓存方法拆到独立的 Spring Bean 后，{@code ResumeJpaService} 通过注入的代理对象调用本类，缓存拦截必然生效。
 */
// 【注解】@Component（来自 Spring Framework）：将本类注册为 Spring 容器中的独立单例 Bean，
//   让 Spring Cache 自动为它生成代理对象；外部 `ResumeJpaService` 注入的是这个代理对象，从而保证 `@Cacheable` 和 `@CacheEvict` 稳定生效。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【分区】缓存区域名称常量（统一维护，避免多处手写拼错）
    // =========================================================================

    /** 首屏完整简历聚合包专用的缓存区域名，同时被 `@Cacheable` 和 `@CacheEvict` 引用。 */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【分区】声明式缓存读取与写后清除方法（旁路缓存 Cache-Aside 模式）
    // =========================================================================

    /**
     * 【作用与原理】
     * 先按缓存键 {@code resumeBundle::default} 查找已缓存的完整简历包：
     * - 缓存命中时直接返回缓存里的 {@link ResumeBundleDto}，完全不执行 {@code loader} 也不查询数据库；
     * - 缓存未命中时才调用 {@code loader.get()} 去数据库查询四张 JPA 表，并把非空结果自动写入缓存供后续请求复用。
     * 【避坑提醒】
     * {@code key = "'default'"} 外层是双引号、内层是单引号，表示 SpEL 里的固定字符串字面量 {@code "default"}；
     * 如果漏掉内层单引号，SpEL 会试图找一个名为 {@code default} 的属性而直接报错。
     * {@code unless = "#result == null"} 确保意外返回空值时不会写进缓存把后续请求卡住。
     */
    // 【注解】@Cacheable（来自 Spring Framework Cache）：声明式读缓存注解；方法执行前先查 `resumeBundle::default`，
    //   命中就直接返回，未命中才执行方法体并把非空返回值自动存进底层 `CacheManager`。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(Supplier<ResumeBundleDto> loader) {
        // 只有缓存未命中时才会进入方法体，执行调用方传入的查询回调组装最新四表数据
        return loader.get();
    }

    /**
     * 【作用与原理】
     * 当个人档案、项目作品或技能条目完成新增、更新或删除后调用本方法，立即清空 {@code resumeBundle} 缓存区的全部旧条目，
     * 让下一次首屏查询重新从数据库读取最新数据。
     * 采用「先成功写数据库、再删旧缓存」顺序，并且默认 {@code beforeInvocation = false}（仅在本方法正常返回后才清缓存），
     * 如果前面写数据库抛异常回滚，不会白白删掉原本正常的缓存。
     */
    // 【注解】@CacheEvict（来自 Spring Framework Cache）：声明式清缓存注解；`allEntries = true` 表示方法正常返回后清空 `resumeBundle` 下的所有缓存条目。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体留空即可，真正的缓存删除动作由 Spring Cache 代理拦截器在方法正常返回后自动完成
    }
}
