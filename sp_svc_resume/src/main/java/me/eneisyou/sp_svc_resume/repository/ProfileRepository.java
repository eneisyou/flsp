package me.eneisyou.sp_svc_resume.repository;

import me.eneisyou.sp_svc_resume.entity.ProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 【L1 文件定位】个人档案 Spring Data JPA 仓储接口
 * <p>
 * - 职责：提供 {@code t_profile} 表的单条个人档案读取与持久化能力。
 * - 原理：只需声明接口并继承 {@link JpaRepository}（无需加 {@code @Repository}），Spring Data JPA 在启动
 *   （或 Spring Boot 4 AOT 编译）阶段自动生成动态代理实现类，省去全部手写 DAO 样板 SQL。
 * - 上下游引用：
 *   <ul>
 *     <li>操作实体：{@link ProfileEntity}；</li>
 *     <li>调用方：{@code ResumeService#getProfile} 与 {@code ResumeService#updateProfile}。</li>
 *   </ul>
 */
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    // =========================================================================
    // 【L2 方法名派生查询（Derived Query Method）】
    // =========================================================================

    /**
     * 【作用】Spring Data 方法名派生查询（Derived Query Method）：自动翻译为
     *         {@code SELECT * FROM t_profile ORDER BY id ASC LIMIT 1}。
     * 【性质】[Spring Data JPA 规范] 返回 {@link Optional} 强制调用方显式处理“库表为空”场景，杜绝 NullPointerException。
     */
    Optional<ProfileEntity> findFirstByOrderByIdAsc();
}
