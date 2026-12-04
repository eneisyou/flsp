package me.eneisyou.sp_svc_visitor_jpa.repository;

import me.eneisyou.sp_svc_visitor_jpa.entity.VisitorMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【文件定位】访客留言与面试邀约 JPA 仓储接口（sp_svc_visitor_jpa/.../repository/VisitorMessageRepository.java）
 * <p>
 * - 所属层级：微服务数据访问层（映射表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   继承 {@link JpaRepository}，向 {@code VisitorService} 提供前台已审核公开留言列表查询、
 *   管理后台全量留言列表查询以及标准的保存、按主键查找、存在性判断与删除能力。
 *   我们不需要手写实现类，也不必在接口上加 {@code @Repository}：应用启动时 Spring Data JPA 会自动扫描接口，
 *   在运行期生成代理 Bean 放进 Spring 容器，并将下方派生查询方法名自动解析成对应的 JPQL 和 SQL 语句。
 * - 【调用链路】
 *   由 {@code VisitorService} 注入调用，底层经由 Hibernate 执行 SQL 并与 PostgreSQL（或测试环境 H2）交互。
 * - 【对比学习】
 *   在对照组 {@code sp_svc_visitor_mybatis/.../VisitorMessageMapper.java} 中，同样的两个列表查询需要开发者手写清晰可见的 SQL；
 *   Spring Data JPA 的优势在于简单单表 CRUD 几乎不用写 SQL 样板代码，而 MyBatis 的优势在于发往数据库的每一条 SQL 都完全直观可控。
 */
public interface VisitorMessageRepository extends JpaRepository<VisitorMessageEntity, Long> {

    /**
     * 【作用与原理】查询全部已审核通过（{@code approved = true}）的公开留言，按创建时间倒序排列（时间相同时按主键倒序保证顺序确定）。
     * 该查询的过滤列与排序列刚好对应 Liquibase 001 脚本中的联合索引 {@code idx_visitor_message_approved_created}。
     */
    List<VisitorMessageEntity> findAllByApprovedTrueOrderByCreatedAtDescIdDesc();

    /**
     * 【作用与原理】查询全部访客留言与面试邀约（含未审核和已审核两种状态），按最新提交时间倒序排列，供 {@code sp_svc_admin} 管理后台审核面板展示。
     */
    List<VisitorMessageEntity> findAllByOrderByCreatedAtDescIdDesc();
}
