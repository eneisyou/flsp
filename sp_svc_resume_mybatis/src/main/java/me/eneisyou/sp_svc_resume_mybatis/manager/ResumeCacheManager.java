package me.eneisyou.sp_svc_resume_mybatis.manager;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 【文件定位】简历聚合数据缓存管理组件（sp_svc_resume_mybatis/.../manager/ResumeCacheManager.java）
 * <p>
 * - 所属层级：简历业务微服务（纯 MyBatis 实现） -> 通用能力管理（Manager）层。
 * - 【作用与原理】
 *   专门负责首屏“完整简历聚合包”的缓存读取与写后清除。缓存底层具体存放在进程内内存还是 Redis，
 *   由 {@code application.yaml} 中的 {@code spring.cache.type} 决定，本类本身不关心底层存储差异。
 * - 【依赖来源】
 *   由 {@code config/ResumeCacheConfig} 上的 {@code @EnableCaching} 启用缓存拦截代理，
 *   再通过构造器注入到 {@code ResumeMybatisService} 中使用。
 * - 【调用链路】
 *   读链路：{@code ResumeController#getBundle} -> {@code ResumeMybatisService#getBundle} -> 本类 {@link #getOrLoadBundle} ->
 *   缓存命中直接返回；未命中时回调 {@code loader.get()} 执行 4 个 MyBatis Mapper SQL 并将结果写入缓存。
 *   写链路：任意档案/项目/技能写入成功后 -> {@code ResumeMybatisService} 调用 {@link #evictResumeBundle()} 清空旧缓存。
 * - 【避坑提醒】
 *   之所以把缓存方法拆到独立的 {@code ResumeCacheManager} 而不是写在 {@code ResumeMybatisService} 内部，
 *   是因为 Spring Cache 基于动态代理工作：如果同一个类内部用 {@code this.xxx()} 自调用，请求不会经过代理对象，
 *   {@code @Cacheable} 和 {@code @CacheEvict} 就会静默失效。
 * - 【对比学习】
 *   缓存命名空间 {@code resumeBundle}、键名 {@code 'default'} 以及先写数据库后删缓存的策略，均与 {@code sp_svc_resume_jpa} 完全一致。
 */
// 【注解】@Component（Spring 核心注解）：将本类注册为 Spring 容器中的独立单例 Bean，确保外部调用时每次都经过 Spring Cache 代理。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【分区】一、缓存命名空间常量
    // =========================================================================

    /** 首屏完整简历数据使用的缓存区名称，与 JPA 版保持一致，方便复用同一套清理规则 */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【分区】二、声明式缓存读取与写后清除
    // =========================================================================

    /**
     * 【作用与原理】先查询键名为 {@code resumeBundle::default} 的缓存条目，命中时直接返回缓存内容；
     * 未命中时才执行 {@code loader.get()} 通过 4 个 MyBatis Mapper 查询数据库，并把非空结果自动存入缓存。
     */
    // 【注解】@Cacheable（Spring Cache 注解）：读取缓存 `resumeBundle::default`；`unless = "#result == null"` 表示不缓存空值，防止异常空结果长期占位。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(Supplier<ResumeBundleDto> loader) {
        return loader.get();
    }

    /**
     * 【作用与原理】当个人档案、项目或技能成功写入数据库后调用，立即清空 {@code resumeBundle} 缓存区中的所有条目，
     * 让下一次读取重新查询数据库拿到最新数据。
     */
    // 【注解】@CacheEvict（Spring Cache 注解）：`allEntries = true` 表示在方法正常返回后清空 `resumeBundle` 区域内的全部缓存项。
    // 【规则级别】[工程规范] 采用“先写数据库成功、再删缓存”的旁路缓存模式，避免写事务失败时误删有效缓存。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体留空即可，Spring Cache 拦截器会在方法成功返回后自动执行缓存清理
    }
}
