// 声明本接口所属包路径，位于纯 Spring Data JPA 简历业务模块的数据访问（Repository）包下
package me.eneisyou.sp_svc_resume_jpa.repository;

// 引入履历时间线 JPA 实体类（同模块 entity/ExperienceEntity.java）
import me.eneisyou.sp_svc_resume_jpa.entity.ExperienceEntity;
// 引入 Spring Data JPA 通用仓储父接口，内置基础 CRUD、分页、排序与刷盘方法
import org.springframework.data.jpa.repository.JpaRepository;

// 引入 JDK List 集合，承载有序履历列表查询结果
import java.util.List;

/// 【文件定位】履历时间线 Spring Data JPA 仓储接口（`sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/repository/ExperienceRepository.java`）
///
/// - 所属层级：简历业务域模块（JPA 线，静态装入 `sp_app_flsp_jpa`） -> 数据访问（Repository）层（操作物理表 `resume.t_experience`）。
/// - 【作用与原理】
///   本接口继承 `JpaRepository<ExperienceEntity, Long>`，不需要手写实现类，也不需要贴 `@Repository` 注解：
///   Spring Boot 启动时，`JpaRepositoriesAutoConfiguration` 扫描到本接口后，通过 `JpaRepositoryFactoryBean`
///   基于 `SimpleJpaRepository` 生成动态代理 Bean 并注册到容器（底层委托 Hibernate `EntityManager` 执行 SQL），
///   随后通过构造器注入 `sp_svc_resume_jpa/src/main/java/me/eneisyou/sp_svc_resume_jpa/service/ResumeJpaService.java`。
/// - 【调用链路】
///   `ResumeController#getBundle`（或同进程 `ResumeModuleApi#getBundle`） -> `ResumeJpaService#getBundle`
///   -> `ResumeCacheManager#getOrLoadBundle`（缓存未命中回调） -> 本接口 [#findAllByOrderByDisplayOrderAscIdAsc()]
///   -> Hibernate 查询 `resume.t_experience` -> 返回 [ExperienceEntity] 列表。
/// - 【对比学习】
///   对比对照组 `sp_svc_resume_mybatis/src/main/java/me/eneisyou/sp_svc_resume_mybatis/mapper/ExperienceMapper.java`
///   需要显式编写 `@Select("SELECT ... ORDER BY display_order ASC, id ASC")`；
///   Spring Data JPA 只需按方法名派生规范声明 `findAllByOrderByDisplayOrderAscIdAsc()` 即可在启动期自动生成等价 JPQL。
public interface ExperienceRepository extends JpaRepository<ExperienceEntity, Long> {

    // =========================================================================
    // 【分区】方法名派生查询（双列升序确定性排序）
    // =========================================================================

    /// 【作用与原理】先按展示权重 `displayOrder` 升序排列，若权重相同再按主键 `id` 升序兜底，
    /// 确保前端履历时间线每次渲染顺序完全一致。
    /// Spring Data JPA 在启动期会自动解析本方法名并生成等价 JPQL：
    /// `SELECT e FROM ExperienceEntity e ORDER BY e.displayOrder ASC, e.id ASC`。
    /// （等效替代：在方法上手动写 `@Query("SELECT e FROM ExperienceEntity e ORDER BY e.displayOrder ASC, e.id ASC")` 或传入 `Sort.by("displayOrder", "id")` 调用 `findAll(Sort)`。）
    ///
    /// @return 按展示顺序排列的 [ExperienceEntity] 列表（定义于同模块 `entity/ExperienceEntity.java`）
    List<ExperienceEntity> findAllByOrderByDisplayOrderAscIdAsc();
}
