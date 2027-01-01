// 声明本接口所属包路径，位于纯 Spring Data JPA 简历业务模块的数据访问（Repository）包下
package me.eneisyou.jaxp.svc_resume_jpa.repository;

// 引入个人档案 JPA 实体类（同模块 entity/ProfileEntity.java）
import me.eneisyou.jaxp.svc_resume_jpa.entity.ProfileEntity;
// 引入 Spring Data JPA 通用仓储父接口，内置 save / findById / deleteById 等全部基础读写方法
import org.springframework.data.jpa.repository.JpaRepository;

// 引入 JDK Optional，承载表为空时可能查不到档案记录的结果
import java.util.Optional;

/**
 * 【文件定位】个人档案 Spring Data JPA 仓储接口（{@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/repository/ProfileRepository.java}）
 *
 * - 所属层级：简历业务域模块（JPA 线，静态装入 {@code app_jpa}） -&gt; 数据访问（Repository）层（操作物理表 {@code resume.t_profile}）。
 * - 【作用与原理】
 *   继承 {@code JpaRepository<ProfileEntity, Long>} 后无需手写实现类，也无需额外标注 {@code @Repository}：
 *   应用启动时，{@code JpaRepositoriesAutoConfiguration} 扫描本接口，由 {@code JpaRepositoryFactoryBean} 基于 {@code SimpleJpaRepository}
 *   生成动态代理 Bean（Spring Boot 4 AOT 模式下于构建期生成静态代码）注册进容器，
 *   供 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 通过构造器注入调用。
 * - 【调用链路】
 *   {@code ResumeJpaService#getProfile} / {@code ResumeJpaService#updateProfile}
 *   -&gt; 本接口代理 Bean（{@code findFirstByOrderByIdAsc} / 继承的 {@code save}） -&gt; Hibernate {@code EntityManager} -&gt; {@code resume.t_profile} 表。
 * - 【对比学习】
 *   对照组 {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/mapper/ProfileMapper.java}
 *   需要手写 {@code @Select}、{@code @Insert} 与 {@code @Update} 三条显式 SQL；本接口借助方法名派生与 {@code JpaRepository#save} 即可完成等价读写。
 */
public interface ProfileRepository extends JpaRepository<ProfileEntity, Long> {

    // =========================================================================
    // 【分区】方法名派生查询（按主键升序读取首条记录）
    // =========================================================================

    /**
     * 【作用与原理】按主键 {@code id} 升序取出 {@code resume.t_profile} 表中的第一条个人档案记录，
     * Spring Data JPA 自动将其翻译为等价于 {@code SELECT * FROM resume.t_profile ORDER BY id ASC LIMIT 1} 的查询。
     * 返回 {@link Optional} 迫使调用方显式处理空表场景（读取时抛 404，更新时 {@code orElseGet(ProfileEntity::new)} 新建记录）。
     * （等效替代：使用 {@code @Query("SELECT p FROM ProfileEntity p ORDER BY p.id ASC LIMIT 1")}。）
     *
     * @return 命中时返回包含 {@link ProfileEntity} 的 {@code Optional}，表为空时返回 {@code Optional.empty()}
     */
    Optional<ProfileEntity> findFirstByOrderByIdAsc();
}
