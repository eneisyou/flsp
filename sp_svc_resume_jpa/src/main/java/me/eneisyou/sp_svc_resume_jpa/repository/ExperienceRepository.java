package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ExperienceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【L1 文件定位】履历时间线 Spring Data JPA 数据访问仓储接口（负责 {@code t_experience} 表读写）
 * <p>
 * - 核心职责：按确定的排序顺序读取全部教育与工作履历节点，同时通过继承 {@link JpaRepository} 自动获得全套基础增删改查能力。
 * - 控制变量对照：与 {@code sp_svc_resume_mybatis} 中需要手写 {@code @Select("SELECT ... ORDER BY display_order ASC, id ASC")} 的
 *   {@code ExperienceMapper} 不同，Spring Data JPA 直接靠规范的方法名即可自动生成等价的排序查询语句。
 * - 上下游引用：操作 {@link ExperienceEntity} 数据库实体；由 {@code ResumeJpaService#getBundle} 在组装首屏全量简历数据包时调用。
 */
public interface ExperienceRepository extends JpaRepository<ExperienceEntity, Long> {

    // =========================================================================
    // 【L2 方法名派生查询（确定性双列升序排序）】
    // =========================================================================

    /**
     * 【作用】优先按展示权重 {@code displayOrder} 从小到大排列，当两条经历权重相同时再按主键 {@code id} 从小到大兜底排序，
     *         确保前端时间线每次刷新加载到的经历顺序都 100% 稳定，不会因为数据库执行计划变化而左右跳动。
     * 【原理】Spring Data JPA 会自动将方法名解析为 JPQL 语句
     *         {@code SELECT e FROM ExperienceEntity e ORDER BY e.displayOrder ASC, e.id ASC}。
     */
    List<ExperienceEntity> findAllByOrderByDisplayOrderAscIdAsc();
}
