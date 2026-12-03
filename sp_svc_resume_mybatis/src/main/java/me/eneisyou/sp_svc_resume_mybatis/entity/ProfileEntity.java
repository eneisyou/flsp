package me.eneisyou.sp_svc_resume_mybatis.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 【L1 文件定位】个人档案纯 MyBatis POJO 持久化实体（映射数据库表 {@code resume.t_profile}，零 JPA 注解）
 * <p>
 * - Lombok 核心对比教学（为什么 MyBatis POJO 可以放心使用 {@code @Data}，而 JPA 实体绝对不行？）：
 *   1) MyBatis 是轻量级 SQL 映射框架，它查出来的 {@code ProfileEntity} 就是一个普普通通的、与数据库连接完全脱钩的内存数据对象，
 *      不存在 Hibernate 代理子类、不存在一级缓存持久化上下文追踪，也没有会在调用 {@code toString()} 时偷偷发 SQL 的双向懒加载关联；
 *   2) 因此在这里直接使用 {@code @Data} 自动生成全部 getter、setter、{@code equals}、{@code hashCode} 和 {@code toString} 非常安全，
 *      完全不会像 JPA 实体那样触发无限递归 {@code StackOverflowError} 或隐藏的 N+1 懒加载查询；
 *   3) 另一方面，为什么这里不用不可变的 Java {@code record}？因为 MyBatis 执行 {@code @Insert} 配合
 *      {@code @Options(useGeneratedKeys = true, keyProperty = "id")} 时，必须在插入完成后通过 {@code setId(Long)} 把数据库自增主键原地写回到入参对象里，
 *      而 {@code record} 的字段全部是 {@code final} 不可修改的，所以 MyBatis 写入模型必须使用可变 POJO！
 * - 上下游引用：由 {@link me.eneisyou.sp_svc_resume_mybatis.mapper.ProfileMapper} 直接读写，借由
 *   {@code mybatis.configuration.map-underscore-to-camel-case: true} 自动把蛇形列名映射到本类的驼峰属性上。
 */
// 【注解】@Data：Lombok 组合注解，一次性生成全部字段的 getter、setter、equals、hashCode 和 toString；因为本类是不带任何 Hibernate 代理和懒加载关联的纯 MyBatis POJO，所以可以完全放心地使用 @Data（与 JPA 实体禁止 @Data 形成鲜明对照）。
@Data
// 【注解】@Builder：Lombok 建造者模式注解，让 ResumeMybatisService 可以通过链式方法清晰直观地组装 ProfileEntity 字段，避免参数一长串传错顺序。
@Builder
// 【注解】@NoArgsConstructor：Lombok 无参构造器注解，供 MyBatis 结果集对象工厂在把 JDBC ResultSet 转成 Java 对象时先通过反射创建空实例再逐列调用 setter 赋值。
@NoArgsConstructor
// 【注解】@AllArgsConstructor：Lombok 全参构造器注解，既支撑 @Builder 内部 build() 方法创建实例，也方便测试代码或 MyBatis 按构造器顺序组装对象。
@AllArgsConstructor
public class ProfileEntity {

    // =========================================================================
    // 【L2 数据库表 t_profile 对应字段（依靠全局驼峰配置自动对齐蛇形列名）】
    // =========================================================================

    /** 数据库自增主键（插入新记录时初始为 null，执行 ProfileMapper#insert 后由数据库自动回填） */
    private Long id;
    /** 站主显示姓名（对应数据库列 full_name） */
    private String fullName;
    /** 一句话职业定位标题（对应数据库列 headline） */
    private String headline;
    /** 个人详细介绍长文本（对应数据库列 bio） */
    private String bio;
    /** 所在城市与办公方式（对应数据库列 location） */
    private String location;
    /** 公开联系电子邮箱（对应数据库列 email） */
    private String email;
    /** GitHub 开源主页地址（对应数据库列 github_url） */
    private String githubUrl;
    /** 前端 3D 舞台加载的人物形象模型地址（对应数据库列 avatar_model_url） */
    private String avatarModelUrl;
    /** 是否处于开放求职机会状态（对应数据库列 open_to_work） */
    private boolean openToWork;
    /** 档案最近一次修改的 UTC 时间戳（对应数据库列 updated_at，由 MyBatis 内置 InstantTypeHandler 自动转换） */
    private Instant updatedAt;
}
