// 声明本类所属包路径，位于纯 Spring Data JPA 简历业务模块的通用能力管理（Manager）包下
package me.eneisyou.jaxp.svc_resume_jpa.manager;

// 引入公共不可变完整简历聚合包 DTO（定义于 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 引入 Spring Cache 清除注解，在数据库写入成功后删除旧缓存
import org.springframework.cache.annotation.CacheEvict;
// 引入 Spring Cache 读取与回填注解，命中时直接返回缓存值、未命中时执行回源回调并写入缓存
import org.springframework.cache.annotation.Cacheable;
// 引入 Spring 通用组件注解，将本类注册为容器托管的单例 Bean
import org.springframework.stereotype.Component;

// 引入 JDK 函数式接口 Supplier，用于接收“缓存未命中时查询 4 张 JPA 表”的延迟执行回调
import java.util.function.Supplier;

/**
 * 【文件定位】纯 JPA 简历聚合数据缓存管理组件（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/manager/ResumeCacheManager.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 通用能力管理（Manager）层。
 * - 【作用与原理】
 *   集中管理首屏完整简历数据包（{@link ResumeBundleDto}）的缓存命名空间常量、声明式读取和写后清除逻辑，
 *   采用旁路缓存（Cache-Aside）模式：
 *   - 读操作：先查缓存键 {@code resumeBundle::default}，命中则直接返回不查库；未命中则执行 {@code loader.get()} 查 4 张 JPA 表并写回缓存；
 *   - 写操作：档案、项目或技能写入数据库成功后，由 Service 调用 [#evictResumeBundle()] 清空整个 {@code resumeBundle} 缓存区。
 * - 【依赖来源】
 *   - 缓存代理开关：{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/config/ResumeCacheConfig.java} 上的 {@code @EnableCaching}；
 *   - 唯一调用方：{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 通过构造器注入本类。
 * - 【避坑提醒】为什么要把缓存方法单独拆到本 Manager Bean，而不是直接贴在 {@code ResumeJpaService} 内部？
 *   因为 Spring Cache 与 {@code @Transactional} 底层均基于 Spring AOP 动态代理拦截“外部对 Bean 的方法调用”：
 *   若在 {@code ResumeJpaService} 内部通过 {@code this.xxx()} 自调用带 {@code @Cacheable} 的方法，会绕过代理对象导致缓存注解静默失效；
 *   拆成独立 Spring Bean 后，由 {@code ResumeJpaService} 跨 Bean 调用本类代理对象，缓存拦截稳定生效。
 * - 【对比学习】
 *   与 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/manager/ResumeCacheManager.java}
 *   保持完全相同的缓存区名称 {@code resumeBundle}、键名 {@code 'default'} 与清缓存时机。
 */
// 【注解】@Component（来自 Spring Framework）：
//   1. 作用与效果：把本类注册为 Spring 单例 Bean，使其被 `CacheInterceptor` 动态代理包裹，供 `ResumeJpaService` 构造器注入调用。
//   2. 等效替代：`@Service`、`@Repository` 或配置类中的 `@Bean` 工厂方法；本类属于纯缓存管理基础设施组件，使用 `@Component` 语义最贴切。
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【分区】一、缓存区域名称常量（统一维护，防止多处手写字符串拼错）
    // =========================================================================

    /**
     * 【作用与原理】首屏完整简历聚合包专用的缓存区名称（Redis 中对应键前缀 {@code resumeBundle::}），
     * 同时被下方 {@code @Cacheable} 和 {@code @CacheEvict} 引用。
     */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【分区】二、声明式缓存读取与写后清除方法（旁路缓存 Cache-Aside 模式）
    // =========================================================================

    /**
     * 【作用与原理】先查找缓存键 {@code resumeBundle::default}：
     * - 命中时直接返回缓存中的 {@link ResumeBundleDto}，完全不触发 {@code loader.get()} 与 4 次 JPA 数据库查询；
     * - 未命中时执行 {@code loader.get()} 回源查询 4 张表，并在返回值非 {@code null} 时自动存入缓存供后续请求复用。
     * 【避坑提醒】{@code key = "'default'"} 内部必须包一层单引号，表示 SpEL 常量字符串 {@code "default"}；若漏写单引号，
     * SpEL 会把 {@code default} 当作属性名解析而报错。{@code unless = "#result == null"} 防止异常空值被写入缓存长期占位。
     *
     * @param loader 缓存未命中时的回源查库回调函数，由 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java}
     *               的 {@code getBundle()} 方法传入，内部调用 4 个 JPA Repository 组装 {@link ResumeBundleDto}
     * @return 完整的个人简历聚合数据包（定义于 {@code spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java}）
     */
    // 【注解】@Cacheable（来自 Spring Cache）：
    //   1. 作用与效果：读取缓存 `resumeBundle::default`；命中即短路返回，未命中执行方法体并将非空结果写入当前 `CacheManager`（本地内存或 Redis）。
    //   2. 等效替代：手工注入 `CacheManager` 执行 `cache.get("default")` 判空再 `cache.put(...)`；`value` 与 `cacheNames` 属性完全等价。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(
            // 缓存未命中时的回源查库回调，类型为 JDK Supplier<ResumeBundleDto>；
            // 由 ResumeJpaService.java 的 getBundle() 方法以 Lambda 形式传入，返回值 ResumeBundleDto 定义于 lib_common/.../ResumeContracts.java
            Supplier<ResumeBundleDto> loader
    ) {
        // 仅缓存未命中时进入此处，触发回调查询 4 张 JPA 表并组装聚合包
        return loader.get();
    }

    /**
     * 【作用与原理】在个人档案、项目作品或技能条目成功写入数据库后，立即清空 {@code resumeBundle} 缓存区的全部旧条目，
     * 确保下一次首屏查询重新从数据库加载最新数据。
     * 【规则级别】《工程规范》 采用“先写库成功、再清缓存”顺序，且 {@code beforeInvocation} 保持默认 {@code false}（仅方法正常返回后才清缓存），
     * 避免写事务异常回滚时白白删掉有效缓存。
     */
    // 【注解】@CacheEvict（来自 Spring Cache）：
    //   1. 作用与效果：方法正常返回后清空 `resumeBundle` 缓存区下的全部键（`allEntries = true`）。
    //   2. 等效替代：在单键场景下可写成 `@CacheEvict(cacheNames = CACHE_RESUME_BUNDLE, key = "'default'")` 或手工调用 `cache.clear()`；
    //      `allEntries = true` 能在未来扩展多语言/多视图键时一次性清理干净。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体保持为空，缓存清除动作由 Spring Cache 动态代理在方法正常返回后自动向底层 CacheManager 执行
    }
}
