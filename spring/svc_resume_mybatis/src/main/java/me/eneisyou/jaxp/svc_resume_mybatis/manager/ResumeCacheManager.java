// 声明本类所属包路径，位于纯 MyBatis 简历业务模块的通用能力管理（Manager）包下
package me.eneisyou.jaxp.svc_resume_mybatis.manager;

// 引入不可变完整简历聚合 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入 Spring Cache 清除注解，用于在数据库写操作成功后删除旧缓存
import org.springframework.cache.annotation.CacheEvict;
// 引入 Spring Cache 读取与回填注解，用于在缓存命中时直接返回结果、未命中时执行回源逻辑并写入缓存
import org.springframework.cache.annotation.Cacheable;
// 引入 Spring 通用组件注册注解，将本类注册为容器托管的单例 Bean
import org.springframework.stereotype.Component;

// 引入 JDK 函数式接口 Supplier，用于把“查库组装简历数据”的回调逻辑延迟传入缓存方法
import java.util.function.Supplier;

/**
 * 【文件定位】纯 MyBatis 简历聚合数据缓存管理组件（{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/manager/ResumeCacheManager.java}）
 *
 * - 所属层级：简历业务域模块（MyBatis 线，静态装入 {@code app_mybatis}） -&gt; 通用能力管理（Manager）层。
 * - 【作用与原理】
 *   集中负责首屏完整简历数据包（{@link ResumeBundleDto}）的声明式缓存读取与写后清除。
 *   本类只依赖 Spring Cache 抽象，不直接操作 Redis API：
 *   - 缓存区名称固定为 {@code resumeBundle}，缓存键固定为 {@code 'default'}；
 *   - 读取时先查缓存，命中则直接返回，不触发 4 次 MyBatis SQL 查询；未命中时才执行传入的 {@code loader.get()} 回源查库并回填缓存；
 *   - 任何档案、项目或技能写入数据库成功后，由 Service 调用 [#evictResumeBundle()] 清空整个 {@code resumeBundle} 缓存区，
 *     确保下一次读取重新从数据库加载最新内容。
 * - 【依赖来源】
 *   - 缓存代理开关：{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/config/ResumeCacheConfig.java} 上的 {@code @EnableCaching}；
 *   - 唯一调用方：{@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 通过构造器注入本类。
 * - 【调用链路】
 *   - 读链路：{@code ResumeController#getBundle} 或 {@code ResumeModuleApi#getBundle} -&gt; {@code ResumeMybatisService#getBundle} -&gt; 本类 [#getOrLoadBundle(Supplier)]
 *     -&gt; 命中缓存直接返回 / 未命中执行回调查询 {@code ProfileMapper}、{@code ExperienceMapper}、{@code SkillMapper}、{@code ProjectMapper} 后写入缓存；
 *   - 写链路：{@code ResumeMybatisService} 中 {@code updateProfile} / {@code createProject} / {@code updateProject} / {@code deleteProject} / {@code createSkill} / {@code updateSkill} / {@code deleteSkill}
 *     -&gt; 数据库写入成功后调用本类 [#evictResumeBundle()] 删除旧缓存。
 * - 【避坑提醒】
 *   为什么要单独拆分 {@code ResumeCacheManager}，而不是把 {@code @Cacheable} / {@code @CacheEvict} 直接写在 {@code ResumeMybatisService} 的方法上？
 *   因为 Spring Cache 底层依靠动态代理拦截外部对 Bean 的方法调用：如果在同一个类内部通过 {@code this.xxx()} 自调用带 {@code @Cacheable} 的方法，
 *   调用不会经过代理对象，缓存注解会静默失效。拆分为独立 Bean 后，由 {@code ResumeMybatisService} 外部调用本类方法，每次都能稳定触发代理拦截。
 * - 【对比学习】
 *   与 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java} 在缓存名、键名与失效策略上完全一致。
 */
// 【注解】@Component（来自 Spring Framework）：
//   1. 作用与效果：把本类注册为 Spring 单例 Bean，使 Spring Cache 代理能够包裹本类并供 ResumeMybatisService 通过构造器注入。
//   2. 等效替代：`@Service` 或 `@Repository`（两者元注解均包含 `@Component`）或在配置类中用 `@Bean` 手工声明；
//      本类属于纯缓存技术管理组件而非业务门面或数据库仓储，使用 `@Component` 语义最准确且不触发 `@Repository` 的异常翻译。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【分区】一、缓存命名空间常量
    // =========================================================================

    /**
     * 【作用与原理】首屏完整简历聚合包使用的缓存区名称（对应 Redis 中的前缀 {@code resumeBundle::}）。
     * 与 {@code spring/svc_resume_jpa/.../manager/ResumeCacheManager.java} 保持同名，保证双单体缓存监控和排查口径统一。
     */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【分区】二、声明式缓存读取与写后清除
    // =========================================================================

    /**
     * 【作用与原理】优先按缓存键 {@code resumeBundle::default} 读取缓存中的完整简历数据包；
     * 命中时直接返回缓存值，完全跳过 {@code loader.get()} 回调；未命中时才执行 {@code loader.get()} 回源查库，并把非空返回值自动写入缓存。
     *
     * @param loader 缓存未命中时的回源加载回调函数，由 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java} 的 {@code getBundle()} 传入，内部会顺序调用 4 个 MyBatis Mapper 查库并组装 {@link ResumeBundleDto}
     * @return 完整的个人简历聚合数据包（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java}）
     */
    // 【注解】@Cacheable（来自 Spring Cache）：
    //   1. 作用与效果：方法执行前先以 `cacheNames = "resumeBundle"`、`key = "'default'"` 查缓存；命中直接短路返回；
    //      未命中则执行方法体，当 `unless = "#result == null"` 不成立（即返回值非 null）时把结果写入缓存，防止异常空值长期占位。
    //   2. 等效替代：手工注入 `CacheManager` 编写 `cache.get("default")` 判空 + `cache.put("default", result)` 代码；
    //      使用 `@Cacheable` 可用声明式配置统一管理缓存读写且减少样板代码。注意 `value` 与 `cacheNames` 在 Spring Cache 中互为别名完全等效。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(
            // 缓存未命中时的回源查询回调，类型为 JDK Supplier<ResumeBundleDto>；
            // 由 ResumeMybatisService.java 的 getBundle() 方法以 Lambda 形式传入，返回值 ResumeBundleDto 定义于 lib_common/.../ResumeContracts.java
            Supplier<ResumeBundleDto> loader
    ) {
        // 仅当 Spring Cache 代理未命中缓存时才会执行到此行，调用 Lambda 从数据库查询 4 张表并组装聚合包
        return loader.get();
    }

    /**
     * 【作用与原理】在个人档案、项目作品或技能条目成功写入数据库后，立即清空 {@code resumeBundle} 缓存区下的全部条目，
     * 让下一次首屏读取重新回源查询数据库拿到最新数据。
     * 【规则级别】《工程规范》 采用“先写数据库成功、再删缓存”的旁路缓存失效顺序（且 {@code beforeInvocation} 保持默认 {@code false}），
     * 避免写事务中途异常回滚时误删仍然有效的旧缓存。
     */
    // 【注解】@CacheEvict（来自 Spring Cache）：
    //   1. 作用与效果：`value = CACHE_RESUME_BUNDLE` 指定清理目标缓存区，`allEntries = true` 表示在方法正常返回后清空该缓存区内的所有键；
    //      默认 `beforeInvocation = false` 表示只在方法未抛出异常正常返回后才执行清理。
    //   2. 等效替代：在只有单个固定键 `'default'` 时，也可以写成 `@CacheEvict(cacheNames = CACHE_RESUME_BUNDLE, key = "'default'")`，
    //      或手工调用 `cacheManager.getCache("resumeBundle").clear()`；使用 `allEntries = true` 能保证后续即使扩展多语言键也能一并清空。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体无需编写任何逻辑，Spring Cache 代理拦截器会在本方法正常返回后自动向底层 CacheManager 发起清除操作
    }
}
