package me.eneisyou.sp_svc_resume.manager;

import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 【L1 文件定位】通用业务缓存层（Manager 层 —— 声明式 Spring Cache 教学标杆）
 * <p>
 * - 职责：将高频只读的简历聚合包缓存逻辑从 {@code ResumeService} 中独立拆出，统一维护缓存命名空间与失效策略。
 * - 为什么企业规范（如阿里 Java 开发手册）推荐独立出 Manager 层放缓存，而不是直接把 {@code @Cacheable} 写在 Service 里？
 *   <ol>
 *     <li><b>彻底规避 Spring AOP 自调用失效坑</b>：若 {@code ResumeService.methodA()} 内部调用 {@code this.getBundle()}，
 *         不经过 Spring 代理会导致 {@code @Cacheable} 失效；抽成独立 Bean {@code ResumeCacheManager} 后跨 Bean 调用 100% 走代理！</li>
 *     <li><b>统一缓存键治理</b>：所有读写与失效集中在同一类，杜绝某处写错 cache name（如把 {@code resumeBundle} 拼成 {@code resumeBundles}）导致脏读。</li>
 *   </ol>
 * - Redis 用法对照：
 *   * 本类展示 **方案 A：声明式 Spring Cache**（适合整包查询结果缓存，零 Redis API 侵入）；
 *   * {@code sp_svc_twin/.../TwinSessionRedisEntity} 展示 **方案 B：Spring Data Redis {@code @RedisHash}**（适合有状态会话对象级存储与 TTL）。
 * - 上下游引用：由 {@code ResumeService} 注入调用；由 {@code config/ResumeCacheConfig} 上的 {@code @EnableCaching} 激活。
 */
// 【注解】@Component：Spring 通用组件注册注解，将本 Manager 类纳入 IoC 容器并允许被 Spring Cache AOP 动态代理包裹。
// 【原理】在标准分层架构中，Manager 层语义介于 Service（业务编排）与 Repository/Mapper（数据访问）之间，使用 @Component 标识最恰当；
//         独立成 Bean 后，Service 对其调用必然跨过代理对象，彻底杜绝同类自调用导致 @Cacheable 失效的经典坑。
// 【性质】[Spring 分层与 AOP 最佳实践]
@Component
public class ResumeCacheManager {

    // =========================================================================
    // 【L2 缓存区域常量定义】
    // =========================================================================

    /** 【规范】用常量统一缓存区域名，供 @Cacheable 与 @CacheEvict 共享，彻底杜绝手写字符串拼错 */
    public static final String CACHE_RESUME_BUNDLE = "resumeBundle";

    // =========================================================================
    // 【L2 声明式缓存读取与 Cache-Aside 失效操作】
    // =========================================================================

    /**
     * 【作用】声明式读取缓存：先查缓存键 {@code resumeBundle::default}，命中直接返回；未命中才执行 {@code loader.get()} 查库并自动回填缓存。
     * 【原理】
     * - {@code value = CACHE_RESUME_BUNDLE}：缓存命名空间（Redis 中生成 Key 前缀 {@code resumeBundle::}）；
     * - {@code key = "'default'"}：SpEL 表达式，注意单引号表示字面量字符串（不加单引号会被当作变量名解析报错！）；
     * - {@code unless = "#result == null"}：防御缓存穿透——当返回 null 时不写入缓存，避免把异常空结果锁死在缓存中。
     * 【性质】[Spring Cache 最佳实践]
     */
    // 【注解】@Cacheable：Spring 声明式缓存读取注解，在方法执行前先按 `resumeBundle::default` 查缓存，命中则直接短路返回，未命中才执行回源 Supplier 并写入缓存。
    // 【联动】由 ResumeCacheConfig 的 @EnableCaching 激活，底层缓存存储由 application.yaml 的 `spring.cache.type`（simple/redis）无缝切换。
    @Cacheable(value = CACHE_RESUME_BUNDLE, key = "'default'", unless = "#result == null")
    public ResumeBundleDto getOrLoadBundle(Supplier<ResumeBundleDto> loader) {
        // 仅在缓存未命中时回调传入的 Lambda 执行四表聚合查询
        return loader.get();
    }

    /**
     * 【作用】声明式清空缓存：每当个人档案、项目（JPA）或技能（MyBatis）发生增删改时调用，立即驱逐旧缓存保证读写一致性。
     * 【原理】采用经典的「Cache-Aside（旁路缓存）先更新数据库、再删除缓存」策略；
     *         {@code allEntries = true} 清空该命名空间下的全部条目，简单可靠不易遗漏。
     * 【联动】被 {@code ResumeService} 的 {@code updateProfile}、{@code createProject}、{@code deleteProject}、
     *         {@code createSkill}、{@code updateSkill}、{@code deleteSkill} 在落库成功后统一调用。
     */
    // 【注解】@CacheEvict：Spring 声明式缓存驱逐注解，`allEntries = true` 在方法正常返回后清空 `resumeBundle` 命名空间下的全部缓存键。
    // 【性质】[Cache-Aside 一致性规范] 默认 `beforeInvocation = false`（方法成功后再删缓存），确保异常回滚时不误清缓存。
    @CacheEvict(value = CACHE_RESUME_BUNDLE, allEntries = true)
    public void evictResumeBundle() {
        // 方法体留空即可：Spring Cache 拦截器在方法正常返回后自动执行缓存清除动作
    }
}
