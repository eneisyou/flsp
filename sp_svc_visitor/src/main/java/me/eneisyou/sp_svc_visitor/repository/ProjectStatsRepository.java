package me.eneisyou.sp_svc_visitor.repository;

import me.eneisyou.sp_svc_visitor.entity.ProjectStatsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 【L1 文件定位】项目互动统计 JPA 仓储接口（对应 {@code visitor.t_project_stats}）
 * <p>
 * - 职责：向 {@code VisitorService} 提供基于项目 slug 的统计查询与按点赞数倒序的榜单查询。
 * - 框架原理：继承 {@link JpaRepository} 后，Spring Data JPA 在启动期通过 JDK 动态代理自动生成实现类并注册为 Bean
 *   （无需手写 {@code @Repository}），并将方法名自动解析为等价 JPQL 查询。
 */
public interface ProjectStatsRepository extends JpaRepository<ProjectStatsEntity, Long> {

    /** 【作用】按项目 slug 精确定位统计行，用于点赞/浏览累加前的查改或首次动态初始化 */
    Optional<ProjectStatsEntity> findByProjectSlug(String projectSlug);

    /** 【作用】按点赞数降序展示热门作品榜单 */
    List<ProjectStatsEntity> findAllByOrderByLikeCountDescProjectSlugAsc();
}
