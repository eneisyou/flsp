package me.eneisyou.sp_svc_resume_jpa.manager;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 【L1 文件定位】通用业务缓存管理层（Manager 层 —— 声明式 Spring Cache 统一收口组件）
 * <p>
 * - 核心职责：把高频读取的「首屏简历全量聚合包」缓存读写与写后失效策略从 {@code ResumeJpaService} 中抽离出来集中维护，
 *   确保所有缓存键名称和淘汰规则只在一处定义，不会在多个业务方法里写错名字导致旧数据残留。
 * - 为什么企业规范强烈建议单独抽一个 {@code ResumeCacheManager} 组件，而不是直接把 {@code @Cacheable} 写在 {@code ResumeJpaService} 里？
 *   因为 Spring Cache 底层依赖动态代理拦截外部调用：如果同一个类里方法 A 直接用 {@code this.方法B()} 调用本类的缓存方法，请求会绕过 Spring 代理对象，
 *   导致 {@code @Cacheable} 静默失效；把它独立拆成另一个 Spring 组件后，Service 调用 Manager 每次都会穿过代理对象，缓存拦截 100% 稳定生效！
 * - 上下游引用：由 {@code ResumeJpaService} 注入并调用；由 {@code config/ResumeCacheConfig} 上的 {@code @EnableCaching} 总开关激活。
 */
// 【注解】@Component：把本缓存管理类注册为 Spring 容器里的独立单例组件，让 Spring Cache 代理能够包裹它，从而保证外部 Service 调用本类方法时缓存读取与缓存清除 100% 生效。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【L2 缓存命名空间常量（统一单一真相源，杜绝拼写不一致导致的脏读）】
    // =========================================================================

    /** 声明首屏简历聚合包专用的缓存区域名称，同时被读取注解和清除注解引用，防止手写字符串拼错 */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【L2 声明式缓存读取与写后清除方法（Cache-Aside 旁路缓存模式）】
    // =========================================================================

    /**
     * 【作用】优先尝试从缓存中读取键名为 {@code resumeBundle::default} 的完整简历包；如果缓存命中就直接返回，
     *         只有缓存未命中时才会真正执行传入的 {@code loader.get()} 查询四张 JPA 数据表，并把查询结果自动写进缓存供后续请求复用。
     * 【原理】{@code key = "'default'"} 里的单引号表示固定字符串字面量，不能省略；{@code unless = "#result == null"} 表示如果查出空值就不写入缓存，
     *         防止偶发异常空结果把缓存锁死。
     */
    // 【注解】@Cacheable：Spring 声明式缓存读取注解，在方法执行前先按 resumeBundle::default 查找缓存，命中时直接返回缓存值不再查库，未命中时执行方法体查库并自动把非空返回值存入缓存。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(Supplier<ResumeBundleDto> loader) {
        // 只有缓存未命中时才会执行到这里，通过调用方传入的 Lambda 去数据库聚合最新四表数据
        return loader.get();
    }

    /**
     * 【作用】每当个人档案、项目作品或技能条目完成数据库写入（新增、修改或删除）后调用本方法，立刻清空简历聚合包缓存，
     *         让下一次首页请求重新查询数据库读取最新内容，保证缓存和数据库之间的数据一致性。
     * 【原理】采用经典的「先成功写数据库、再删除旧缓存」策略；由于默认 {@code beforeInvocation = false}，只有本方法正常返回后才会清缓存，
     *         若前面写数据库报错回滚就不会白白把好好的缓存删掉。
     */
    // 【注解】@CacheEvict：Spring 声明式缓存清除注解，设置 allEntries = true 会在方法成功返回后一次性清空 resumeBundle 区域下的全部缓存条目，简单可靠且不易遗漏旧键。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体无需写任何删除代码，Spring Cache 拦截器会在方法顺利返回后自动执行底层缓存清空操作
    }
}
