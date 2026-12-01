package me.eneisyou.sp_svc_visitor.repository;

import me.eneisyou.sp_svc_visitor.entity.VisitorMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【L1 文件定位】访客留言 JPA 仓储接口（对应 {@code visitor.t_visitor_message}）
 * <p>
 * - 职责：区分前台公开只读列表（仅查 {@code approved = true}）与管理后台全量审核列表查询。
 * - 框架原理：继承 {@link JpaRepository} 后由 Spring Data JPA 自动生成代理实现与衍生查询 SQL，无需手写实现类或 {@code @Repository}。
 */
public interface VisitorMessageRepository extends JpaRepository<VisitorMessageEntity, Long> {

    /** 【作用】前台公开查询：仅返回已审核留言（精准命中复合索引 idx_visitor_message_approved_created） */
    List<VisitorMessageEntity> findAllByApprovedTrueOrderByCreatedAtDescIdDesc();

    /** 【作用】后台审核查询：返回全部留言（含未审核面试邀约），按最新时间倒序 */
    List<VisitorMessageEntity> findAllByOrderByCreatedAtDescIdDesc();
}
