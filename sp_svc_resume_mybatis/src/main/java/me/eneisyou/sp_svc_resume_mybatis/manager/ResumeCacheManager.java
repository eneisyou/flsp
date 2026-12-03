package me.eneisyou.sp_svc_resume_mybatis.manager;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 【L1 文件定位】通用业务缓存管理层（Manager 层 —— 纯 MyBatis 版声明式 Spring Cache 统一收口组件）
 * <p>
 * - 核心职责：与 {@code sp_svc_resume_jpa} 中的 {@code ResumeCacheManager} 保持 100% 一致的缓存键名与淘汰策略，
 *   把高频读取的「首屏简历全量聚合包」缓存读写从 {@code ResumeMybatisService} 中独立拆出，保证跨组件调用每次都穿过 Spring Cache 代理，
 *   彻底避开同一类内部方法自调用导致 {@code @Cacheable} 静默失效的经典坑。
 * - 上下游引用：由 {@code ResumeMybatisService} 注入并调用；由 {@code config/ResumeCacheConfig} 上的 {@code @EnableCaching} 总开关激活。
 */
// 【注解】@Component：将本缓存管理类注册为 Spring 容器里的独立单例组件，让 Spring Cache 动态代理包裹本类方法，保证 Service 调用本类时缓存切面 100% 生效。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【L2 缓存区域常量定义（全服务统一使用同一常量杜绝拼写错误）】
    // =========================================================================

    /** 首屏简历全量聚合包使用的缓存命名空间常量，与 JPA 版本保持完全一致 */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【L2 声明式缓存读取与 Cache-Aside 写后清除操作】
    // =========================================================================

    /**
     * 【作用】先查键名为 {@code resumeBundle::default} 的缓存条目，命中直接返回；未命中才回调 {@code loader.get()}
     *         通过 4 个 MyBatis Mapper 查询最新数据并把非空结果自动存入缓存。
     */
    // 【注解】@Cacheable：Spring 声明式缓存读取注解，按 resumeBundle::default 读取缓存，命中即跳过数据库查询，未命中则执行方法体并把非空返回值写入底层缓存。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(Supplier<ResumeBundleDto> loader) {
        return loader.get();
    }

    /**
     * 【作用】在个人档案、项目作品或技能条目成功写入数据库后调用，立即清空 {@code resumeBundle} 缓存区中的所有旧数据，
     *         确保下一次读取能够拿到刚刚保存的最新内容。
     */
    // 【注解】@CacheEvict：Spring 声明式缓存清除注解，设置 allEntries = true 会在方法正常返回后清空 resumeBundle 区域内的全部缓存项，遵循先写库后删缓存的旁路缓存规范。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 无需编写手动删缓存代码，Spring Cache 拦截器会在方法成功执行完毕后自动清理底层缓存存储
    }
}
