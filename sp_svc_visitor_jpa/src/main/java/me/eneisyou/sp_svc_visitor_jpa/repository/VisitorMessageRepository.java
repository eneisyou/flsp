package me.eneisyou.sp_svc_visitor_jpa.repository;

import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【L1 文件定位】访客留言纯 Spring Data JPA 仓储接口（对应表 {@code visitor.t_visitor_message}）
 * <p>
 * - 职责：向 {@code VisitorService} 提供前台公开留言列表查询（仅过滤已审核通过的记录）以及管理后台全量审核列表查询，
 *   外加继承自 {@link JpaRepository} 的标准保存、按主键查询、存在性判断与删除能力。
 * - 框架工作原理：我们不需要手写实现类，也不需要在接口上额外贴 {@code @Repository}。应用启动时 Spring Data JPA
 *   会自动为本接口生成动态代理对象注册进容器，并把下方的方法名拆解翻译成对应的 JPQL 与底层 SQL 语句。
 * - 对比教学提示：在对照组 {@code sp_svc_visitor_mybatis} 的 {@code VisitorMessageMapper} 里，同样的查询需要开发自己写出清晰的 SQL；
 *   JPA 胜在简单单表查询几乎零样板 SQL，而 MyBatis 胜在每一条发往数据库的 SQL 都肉眼可见、完全可控。
 */
public interface VisitorMessageRepository extends JpaRepository<VisitorMessageEntity, Long> {

    /**
     * 查询所有已经通过管理员审核的公开留言，按创建时间从新到旧排序（时间相同时按主键倒序保证顺序稳定）。
     * 该查询的过滤与排序列刚好对应 001 脚本里的联合索引 {@code idx_visitor_message_approved_created}，前台高频访问时性能很稳。
     */
    List<VisitorMessageEntity> findAllByApprovedTrueOrderByCreatedAtDescIdDesc();

    /**
     * 查询全部访客留言与面试邀约（包含未审核和已审核两种状态），按最新提交时间倒序排列。
     * 主要供 {@code sp_svc_admin} 管理后台渲染审核清单，让博主能够一眼看到最新进来的待审核面试邀约。
     */
    List<VisitorMessageEntity> findAllByOrderByCreatedAtDescIdDesc();
}
