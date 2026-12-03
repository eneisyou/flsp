package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 【L1 文件定位】个人档案 Spring Data JPA 数据访问仓储接口（负责 {@code t_profile} 表读写）
 * <p>
 * - 核心职责：为 {@code ResumeJpaService} 提供站主个人名片的查询与新增/更新持久化能力。
 * - 工作原理：只需声明接口并继承 {@link JpaRepository}（无需额外加 {@code @Repository} 注解），Spring Data JPA 就会在应用启动阶段
 *   （或在 Spring Boot 4 AOT 提前编译阶段）自动生成实现代理对象，替开发者省去全部手写 JDBC 和常规增删改查语句的样板工作。
 * - 上下游引用：操作 {@link ProfileEntity} 数据库实体；由 {@code ResumeJpaService#getProfile} 和 {@code ResumeJpaService#updateProfile} 直接调用。
 */
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    // =========================================================================
    // 【L2 方法名派生查询（Spring Data JPA 自动解析方法名生成 SQL）】
    // =========================================================================

    /**
     * 【作用】按主键从小到大读取第一条个人档案记录，Spring Data JPA 会自动将本方法名翻译为
     *         {@code SELECT * FROM t_profile ORDER BY id ASC LIMIT 1} 并执行。
     * 【设计原因】使用 {@link Optional} 包装返回值，可以强制调用方显式处理“档案尚未初始化”的空表场景，
     *             从编译期彻底杜绝直接对 null 调用 getter 导致的空指针异常。
     */
    Optional<ProfileEntity> findFirstByOrderByIdAsc();
}
