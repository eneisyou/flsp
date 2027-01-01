// 声明本接口所属包路径，位于纯 Spring Data JPA 访客业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_visitor_jpa.repository;

// 引入访客留言 JPA 实体类（同模块 entity/VisitorMessageEntity.java）
import me.eneisyou.jaxp.svc_visitor_jpa.entity.VisitorMessageEntity;
// 引入 Spring Data JPA 通用仓储父接口，内置 save / findById / existsById / deleteById / count
import org.springframework.data.jpa.repository.JpaRepository;

// 引入 JDK List 集合，承载留言列表查询结果
import java.util.List;

/**
 * 【文件定位】访客留言与面试邀约 Spring Data JPA 仓储接口
 *            （{@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/repository/VisitorMessageRepository.java}）
 *
 * - 所属层级：访客互动域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作表 {@code visitor.t_visitor_message}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<VisitorMessageEntity, Long>}，无需手写实现类或额外标注 {@code @Repository}：
 *   应用启动时 Spring Data JPA 自动生成动态代理 Bean 注册到容器，并把下方方法名自动翻译为对应的 JPQL 与 SQL。
 * - 【调用链路】
 *   {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 注入调用 -&gt;
 *   Hibernate {@code EntityManager} -&gt; {@code visitor.t_visitor_message} 表。
 * - 【对比学习】
 *   对照组 {@code spring/svc_visitor_mybatis/.../mapper/VisitorMessageMapper.java} 需显式手写每条 {@code @Select}/{@code @Insert}/{@code @Update}/{@code @Delete}；
 *   Spring Data JPA 在标准单表 CRUD 上零 SQL 样板代码。
 */
public interface VisitorMessageRepository extends JpaRepository<VisitorMessageEntity, Long> {

    /**
     * 【作用与原理】查询全部已审核通过（{@code approved = true}）的公开留言，按创建时间倒序、主键倒序排列；
     * 过滤列与排序列精准命中 {@code 001-init-visitor-schema.yml} 创建的联合索引 {@code idx_visitor_message_approved_created}。
     *
     * @return 按时间倒序排列的已审核 {@link VisitorMessageEntity} 列表
     */
    List<VisitorMessageEntity> findAllByApprovedTrueOrderByCreatedAtDescIdDesc();

    /**
     * 【作用与原理】查询包含未审核项在内的全量访客留言与面试邀约，按最新提交时间倒序排列，
     * 供同进程管理后台 {@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java} 审核面板展示。
     *
     * @return 按时间倒序排列的全量 {@link VisitorMessageEntity} 列表
     */
    List<VisitorMessageEntity> findAllByOrderByCreatedAtDescIdDesc();
}
