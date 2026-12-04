package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ExperienceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【文件定位】履历时间线 Spring Data JPA 仓储接口（sp_svc_resume_jpa/.../repository/ExperienceRepository.java）
 * <p>
 * - 所属层级：数据访问层（Repository，操作物理表 {@code resume.t_experience}）。
 * - 【作用与原理】
 *   继承 {@link JpaRepository} 后由 Spring Data JPA 自动生成基于 {@code SimpleJpaRepository} 的动态代理 Bean 并注册到容器，
 *   既提供默认的基础增删改查方法，也通过规范方法名自动派生出确定性排序查询。
 * - 【调用链路】
 *   {@code ResumeJpaService#getBundle} -> 本接口的 Spring Data JPA 代理 Bean -> Hibernate -> {@code t_experience} 表。
 * - 【对比学习】
 *   对比 {@code sp_svc_resume_mybatis} 中需要手写 {@code @Select("SELECT ... ORDER BY display_order ASC, id ASC")} 的
 *   {@code ExperienceMapper}，Spring Data JPA 直接靠方法名 {@code findAllByOrderByDisplayOrderAscIdAsc} 自动生成等价 JPQL。
 */
public interface ExperienceRepository extends JpaRepository<ExperienceEntity, Long> {

    // =========================================================================
    // 【分区】方法名派生查询（双列升序确定性排序）
    // =========================================================================

    /**
     * 【作用与原理】
     * 优先按展示权重 {@code displayOrder} 从小到大排列；若两条履历权重相同，再按主键 {@code id} 从小到大兜底排序，
     * 保证前端时间线每次刷新顺序完全一致。
     * Spring Data JPA 会自动将其翻译为 JPQL：
     * {@code SELECT e FROM ExperienceEntity e ORDER BY e.displayOrder ASC, e.id ASC}。
     */
    List<ExperienceEntity> findAllByOrderByDisplayOrderAscIdAsc();
}
