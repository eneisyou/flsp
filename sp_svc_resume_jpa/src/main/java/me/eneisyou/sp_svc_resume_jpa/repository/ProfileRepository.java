package me.eneisyou.sp_svc_resume_jpa.repository;

import me.eneisyou.sp_svc_resume_jpa.entity.ProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/// 【文件定位】个人档案 Spring Data JPA 仓储接口（sp_svc_resume_jpa/.../repository/ProfileRepository.java）
///
/// - 所属层级：数据访问层（Repository，操作物理表 `resume.t_profile`）。
/// - 【作用与原理】
///   继承 [JpaRepository] 后无需编写实现类，也无需额外添加 `@Repository` 注解：
///   Spring Boot 启动时，`JpaRepositoriesAutoConfiguration` 会自动扫描本接口，
///   由 Spring Data JPA 通过 `JpaRepositoryFactoryBean` 在运行期（或 Spring Boot 4 AOT 编译期）
///   基于 `SimpleJpaRepository` 生成 JDK 动态代理 Bean 注册进容器，自动提供整套基础增删改查和按方法名派生的查询。
/// - 【调用链路】
///   `ResumeJpaService#getProfile` / `ResumeJpaService#updateProfile`
///   -> 本接口的 Spring Data JPA 代理 Bean -> Hibernate `EntityManager` -> PostgreSQL / H2 的 `t_profile` 表。
/// - 【对比学习】
///   在 `sp_svc_resume_mybatis` 中，等价的 `ProfileMapper` 需要标注 `@Mapper` 并手写
///   `@Select("SELECT ... ORDER BY id ASC LIMIT 1")`；而在 Spring Data JPA 里，只要按约定命名方法即可自动生成查询。
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    // =========================================================================
    // 【分区】方法名派生查询（Spring Data JPA 自动解析方法名生成查询）
    // =========================================================================

    /// 【作用与原理】
    /// 按主键从小到大取出第一条个人档案记录；Spring Data JPA 会自动把方法名解析为等价于
    /// `SELECT * FROM t_profile ORDER BY id ASC LIMIT 1` 的查询。
    /// 返回 [Optional] 可以强制调用方显式处理「表里还没有初始化档案」的情况，避免直接解包触发空指针异常。
    Optional<ProfileEntity> findFirstByOrderByIdAsc();
}
