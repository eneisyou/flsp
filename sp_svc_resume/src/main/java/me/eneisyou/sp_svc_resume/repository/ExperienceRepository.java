package me.eneisyou.sp_svc_resume.repository;

import me.eneisyou.sp_svc_resume.entity.ExperienceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【L1 文件定位】履历时间线 Spring Data JPA 仓储接口
 * <p>
 * - 职责：提供 {@code t_experience} 表的标准 CRUD 与确定性升序查询，无需手写实现类（Spring Data JPA 在启动/AOT 阶段自动生成代理）。
 * - 上下游引用：
 *   <ul>
 *     <li>操作实体：{@link ExperienceEntity}；</li>
 *     <li>调用方：{@code ResumeService#getBundle}，为前端 Stage 2 时间线按展示权重升序提供履历数据。</li>
 *   </ul>
 */
public interface ExperienceRepository extends JpaRepository<ExperienceEntity, Long> {

    // =========================================================================
    // 【L2 方法名派生查询（Derived Query Method）】
    // =========================================================================

    /**
     * 【作用】按展示顺序优先、主键 ID 兜底的确定性升序查询，防止同序号记录在分页/重载时顺序漂移。
     * 【原理】Spring Data JPA 解析方法名自动翻译为
     *         {@code SELECT e FROM ExperienceEntity e ORDER BY e.displayOrder ASC, e.id ASC}。
     */
    List<ExperienceEntity> findAllByOrderByDisplayOrderAscIdAsc();
}
