---

## 第 6 章：Redis 缓存层（Manager 通用业务层）

### 架构解答：Redis 缓存层是独立的一层吗？

**答案是：在规范的中大型微服务架构中，强烈建议将缓存抽离为独立的 `Manager` 层（通用业务处理层），位于 `Service` 层与 `Repository` 层之间。**

原因有三个非常现实的工程痛点：
1. **彻底规避 Spring AOP「同类自调用失效」陷阱**：`@Cacheable` 底层依赖 Spring 动态代理。如果把 `@Cacheable` 写在 `OrderService` 内部，一旦 `OrderService.methodA()` 直接调用本类的 `this.getOrderById()`，**缓存代理会被直接绕过，根本不会查 Redis！** 拆分成独立的 `OrderCacheManager` Bean 后，由 `OrderService` 注入调用，100% 走代理。
2. **隔离缓存策略与核心业务规则**：缓存键前缀设计、防缓存击穿（`sync = true`）、防缓存穿透（缓存空值或布隆过滤器）、多级缓存同步都收敛在 Manager 层，不污染纯业务逻辑。
3. **区分 Redis 的两种工程定位**：
   - **定位一（结果缓存 / Look-Aside Cache）**：数据库才是真相源，Redis 只存热点查询结果。使用 **Spring Cache 抽象注解**（`@Cacheable` / `@CachePut` / `@CacheEvict`），未来想从 Redis 切换成 Caffeine 本地缓存只需改配置，业务代码零改动。
   - **定位二（NoSQL 主存储 / 临时状态存储）**：购物车、分布式 Session、短信验证码等直接存在 Redis 里不落关系型数据库。使用 **Spring Data Redis 实体映射注解**（`@RedisHash` / `@TimeToLive` / `@Indexed`）。

---

### 6.1 声明式结果缓存源码：`svc_order/.../manager/OrderCacheManager.java`

```java
package com.example.api.order.manager;

import com.example.api.common.exception.BusinessException;
import com.example.api.order.entity.OrderEntity;
import com.example.api.order.repository.OrderJpaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Component;

/**
 * 独立缓存管理层（Manager 层）：
 * 封装 Redis 缓存读写与一致性策略，确保 Service 调用时 100% 经过 Spring AOP 缓存代理
 */
@Slf4j
@Component
@CacheConfig(cacheNames = "orders")
@RequiredArgsConstructor
public class OrderCacheManager {

    private final OrderJpaRepository orderRepository;

    /**
     * 查询前先查 Redis（Key 为 orders::1001）：
     * - 命中则直接反序列化返回，不查数据库；
     * - sync = true：高并发秒杀热点 Key 过期瞬间，同一 JVM 仅放行一个虚拟线程回源查库，其余排队等结果，防止「缓存击穿」；
     * - unless = "#result == null"：不缓存 null 结果（若需防缓存穿透，可改为缓存特殊空标记对象）。
     */
    @Cacheable(key = "#id", sync = true)
    public OrderEntity getOrLoadOrder(Long id) {
        log.info("[Cache Miss] 缓存未命中，回源查询 PostgreSQL, orderId={}", id);
        return orderRepository.findById(id)
                .orElseThrow(() -> new BusinessException(4040, "订单不存在: " + id));
    }

    /**
     * 更新数据库后同步刷新 Redis 缓存（每次必执行方法体，并用最新返回值覆盖旧缓存）
     */
    @CachePut(key = "#updatedOrder.id")
    public OrderEntity refreshOrderCache(OrderEntity updatedOrder) {
        log.info("[Cache Put] 刷新 Redis 订单缓存, orderId={}", updatedOrder.getId());
        return updatedOrder;
    }

    /**
     * 状态变更或删除订单时直接剔除旧缓存（Cache-Aside 旁路缓存最佳实践：更新 DB 后删缓存而非改缓存）
     */
    @CacheEvict(key = "#id", beforeInvocation = false)
    public void evictOrderCache(Long id) {
        log.info("[Cache Evict] 剔除 Redis 订单缓存, orderId={}", id);
    }

    /**
     * 组合缓存操作：例如管理员批量重算后，同时清理单条订单缓存和用户订单列表缓存
     */
    @Caching(evict = {
            @CacheEvict(cacheNames = "orders", key = "#orderId"),
            @CacheEvict(cacheNames = "user_order_list", key = "#userId")
    })
    public void evictOrderAndUserListCache(Long orderId, Long userId) {
        log.info("[Caching Combo] 级联清理订单 {} 与用户 {} 列表缓存", orderId, userId);
    }
}
```

#### 代码注解逐一详解（Spring Cache 抽象生态）

| 注解               | 所属生态 / 库                       | 通俗作用与原理                                                                                                                                                                                  | 同类可替换方案 / 避坑指南                                                                                                                                                     |
| :----------------- | :---------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@CacheConfig`** | Spring Framework (`spring-context`) | 类级别的公共缓存配置，统一指定 `cacheNames = "orders"`（或 `keyGenerator`），避免下面每个方法重复写相同的缓存区名称。                                                                           | 无替代，纯语法简化注解。                                                                                                                                                      |
| **`@Cacheable`**   | Spring Framework (`spring-context`) | **读缓存核心注解**。执行方法前先按 `cacheNames::key` 查缓存；命中直接返回，未命中才执行方法体并把返回值写入缓存。支持 SpEL 表达式（如 `#id`、`#req.userId`）和条件过滤 `condition` / `unless`。 | 手写编程式替代：直接注入 `StringRedisTemplate` 或 `RedisTemplate<String, Object>` 手动 `opsForValue().get/set`（适合复杂数据结构如 ZSet 排行榜、BitMap 签到、Lua 原子脚本）。 |
| **`@CachePut`**    | Spring Framework (`spring-context`) | **写缓存更新注解**。与 `@Cacheable` 不同，它**每次都会真正执行方法体**，然后把最新返回值写入/覆盖缓存。注意：方法返回值类型必须与 `@Cacheable` 方法一致，否则反序列化会类型不匹配！             | 高并发写多读少场景下，相比 `@CachePut` 覆盖缓存，业界更推荐用 `@CacheEvict` 直接删缓存，避免并发写乱序导致脏数据。                                                            |
| **`@CacheEvict`**  | Spring Framework (`spring-context`) | **删缓存注解**。默认 `beforeInvocation = false`（方法成功执行完、没抛异常才删缓存）；若设置 `allEntries = true`，则一次性清空整个 `"orders"` 分区下的所有 Key。                                 | 支持定时自动过期，TTL 统一在 `application.yml` 的 `spring.cache.redis.time-to-live` 中配置。                                                                                  |
| **`@Caching`**     | Spring Framework (`spring-context`) | 组合容器注解，当单个方法需要同时操作多个不同缓存分区（例如同时清理详情缓存 + 分页列表缓存）时使用。                                                                                             | 无替代，因为 Java 默认不允许在同一方法上直接重复贴两个 `@CacheEvict`（除非通过 `@Caching` 聚合）。                                                                            |

---

### 6.2 Spring Data Redis 实体映射源码：`svc_order/.../manager/OrderSessionRedisEntity.java`

当需要把 Redis 当作高速 NoSQL 数据库直接存取对象（如临时下单草稿、购物车、分布式会话）时，可使用 Spring Data Redis 实体映射：

```java
package com.example.api.order.manager;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.redis.core.RedisHash;
import org.springframework.data.redis.core.TimeToLive;
import org.springframework.data.redis.core.index.Indexed;

import java.io.Serializable;
import java.util.concurrent.TimeUnit;

/**
 * Spring Data Redis 实体映射示例：直接以 Redis Hash 结构存储临时下单草稿，并支持二级索引与自动过期
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@RedisHash("order_draft")
public class OrderSessionRedisEntity implements Serializable {

    @Id
    private String draftId;

    @Indexed
    private Long userId;

    private String skuCode;

    /**
     * 动态过期时间（TTL）：写入 Redis 时自动设置 EXPIRE，到期自动销毁
     */
    @TimeToLive(unit = TimeUnit.MINUTES)
    private Long expirationMinutes;
}
```

#### 代码注解逐一详解（Spring Data Redis 生态）

| 注解              | 所属生态 / 库                               | 通俗作用与原理                                                                                                                                                      | 同类可替换方案                                                                |
| :---------------- | :------------------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :---------------------------------------------------------------------------- |
| **`@RedisHash`**  | Spring Data Redis (`spring-data-redis`)     | 声明该类映射为 Redis 中的 `Hash` 键空间（如 `order_draft:abc123`），配合继承 `CrudRepository<OrderSessionRedisEntity, String>` 即可像操作 JPA 一样免写命令做 CRUD。 | 复杂数据结构（分布式锁、布隆过滤器、延迟队列）通常引入 **Redisson** 客户端。  |
| **`@Id`**         | Spring Data Commons (`spring-data-commons`) | 标记 Redis 实体主键。**极其常见的导包陷阱**：这里是 `org.springframework.data.annotation.Id`，千万别和 JPA 关系型数据库的 `jakarta.persistence.Id` 导混了！         | 无替代。                                                                      |
| **`@Indexed`**    | Spring Data Redis (`spring-data-redis`)     | 为非主键字段（如 `userId`）在 Redis 中额外维护一个 `Set` 二级索引，从而支持 `findByUserId(Long userId)` 等派生条件查询。                                            | 无索引查询时无需添加，避免产生额外的 Redis 索引 Key 开销。                    |
| **`@TimeToLive`** | Spring Data Redis (`spring-data-redis`)     | 贴在数值字段或方法上，为每条 Redis 记录单独动态指定过期时间（TTL），比在 `@RedisHash(timeToLive = 60)` 写死固定秒数更灵活。                                         | 也可直接在类级注解写 `@RedisHash(value = "order_draft", timeToLive = 1800)`。 |

---

## 第 7 章：数据访问层（Repository / Persistence 层）

请求的最后一站抵达数据库。2026 年 Java 企业级持久层主要有两大流派：

- **Spring Data JPA（Hibernate 7 驱动）**：面向对象映射、自动生成 CRUD、审计字段自动填充、乐观锁、方言无关，海外与现代云原生微服务首选。
- **MyBatis / MyBatis-Plus**：SQL 完全可控、复杂多表关联与报表优化极其顺手，国内互联网/政企高频使用。

下面在 `svc_order` 中同时展示 **JPA 完整实现** 与 **MyBatis 注解对照**。

### 7.1 JPA 实体类源码：`svc_order/.../entity/OrderEntity.java`

```java
package com.example.api.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 订单数据库实体（映射 PostgreSQL 表 t_orders）
 * 注意：JPA 实体使用 @Getter + @Setter，刻意不用 @Data 防止 equals/hashCode/toString 引发代理问题
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "t_orders",
        indexes = {
                @Index(name = "idx_orders_user_id", columnList = "user_id"),
                @Index(name = "idx_orders_status_created", columnList = "status, created_at")
        }
)
@EntityListeners(AuditingEntityListener.class)
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "sku_code", nullable = false, length = 64)
    private String skuCode;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(name = "created_by", nullable = false, length = 64)
    private String createdBy;

    /**
     * 乐观锁版本号：防止两个并发请求同时修改同一笔订单导致覆盖丢失（触发 OptimisticLockingFailureException）
     */
    @Version
    private Long version;

    /**
     * Spring Data JPA 审计时间（需在配置类上启用 @EnableJpaAuditing 自动填充）
     */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * 临时计算字段：不映射数据库表列，仅在内存传输时使用
     */
    @Transient
    private String displayStatusText;
}
```

---

### 7.2 Spring Data JPA 仓库源码：`svc_order/.../repository/OrderJpaRepository.java`

```java
package com.example.api.order.repository;

import com.example.api.order.entity.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

/**
 * Spring Data JPA 持久层接口：
 * 继承 JpaRepository 后自动获得 save/findById/deleteById/findAll(Pageable) 等全套方法
 */
@Repository
public interface OrderJpaRepository extends JpaRepository<OrderEntity, Long> {

    /**
     * 派生查询（Derived Query）：Spring Data 自动根据方法名翻译成
     * SELECT * FROM t_orders WHERE user_id = ? ORDER BY created_at DESC
     */
    List<OrderEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * 自定义 JPQL 更新语句：
     * 凡是执行 UPDATE / DELETE 的 @Query，必须同时加 @Modifying！
     * clearAutomatically = true 会在执行完 UPDATE 后自动清空 Hibernate 一级缓存，防止后续读到脏实体
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE OrderEntity o SET o.status = :status WHERE o.id = :id")
    int updateStatusById(@Param("id") Long id, @Param("status") String status);

    /**
     * 定时关单批量更新 JPQL
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE OrderEntity o SET o.status = :newStatus WHERE o.status = :oldStatus AND o.createdAt < :deadline")
    int closeExpiredOrders(
            @Param("oldStatus") String oldStatus,
            @Param("newStatus") String newStatus,
            @Param("deadline") Instant deadline
    );

    /**
     * 原生 SQL 查询示例（nativeQuery = true）：适用于使用 PostgreSQL 特有 JSONB 或窗口函数
     */
    @Query(value = "SELECT COUNT(*) FROM t_orders WHERE user_id = :userId AND status = 'PAID'", nativeQuery = true)
    long countPaidOrdersNative(@Param("userId") Long userId);
}
```

#### 代码注解逐一详解（Jakarta Persistence JPA + Spring Data JPA）

| 注解                                                                  | 所属生态 / 库                               | 通俗作用与原理                                                                                                                                                                                      | 同类可替换注解 / 实用补充                                                                                                                                  |
| :-------------------------------------------------------------------- | :------------------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@Entity`** & **`@Table`**                                          | Jakarta Persistence (`jakarta.persistence`) | `@Entity` 声明该 Java 类映射一张数据库表；`@Table` 指定物理表名（如 `t_orders`）、唯一约束和联合索引（`@Index`）。                                                                                  | 属于 Jakarta EE 规范接口，底层由 Hibernate 7 执行。                                                                                                        |
| **`@Id`** & **`@GeneratedValue`**                                     | Jakarta Persistence (`jakarta.persistence`) | 声明数据库主键及生成策略：`GenerationType.IDENTITY` 对应 PostgreSQL `BIGSERIAL`/`IDENTITY` 或 MySQL `AUTO_INCREMENT`；分布式雪花 ID 或 UUID v7 则用 `GenerationType.UUID` 或手动赋值。              | 序列数据库（如 Oracle / PostgreSQL 序列）也可用 `GenerationType.SEQUENCE` + `@SequenceGenerator`。                                                         |
| **`@Column`**                                                         | Jakarta Persistence (`jakarta.persistence`) | 映射字段与表列名的对应关系、字段长度 `length`、非空 `nullable`、高精度小数 `precision`/`scale` 及 `updatable = false`。                                                                             | 枚举字段映射常搭配 **`@Enumerated(EnumType.STRING)`**（务必选 `STRING` 存枚举名字，千万别用默认的 `ORDINAL` 存数字下标，否则以后调整枚举顺序数据全乱！）。 |
| **`@Version`**                                                        | Jakarta Persistence (`jakarta.persistence`) | **开箱即用乐观锁**。Hibernate 每次 `UPDATE` 时会自动在 `WHERE` 条件里拼接 `AND version = 旧版本号` 并自动 `version + 1`；若被其他线程抢先改过，影响行数为 0 并直接抛出乐观锁冲突异常。              | 悲观锁（`SELECT ... FOR UPDATE`）在 Repository 方法上使用 Spring Data JPA 的 **`@Lock(LockModeType.PESSIMISTIC_WRITE)`**。                                 |
| **`@Transient`**                                                      | Jakarta Persistence (`jakarta.persistence`) | 告诉 JPA/Hibernate 忽略该字段，不要在建表或读写 SQL 时映射它。                                                                                                                                      | 同名但不同包：Spring Data 的 `org.springframework.data.annotation.Transient` 用于 NoSQL；Jackson 忽略请用 `@JsonIgnore`。                                  |
| **`@EntityListeners`** / **`@CreatedDate`** / **`@LastModifiedDate`** | Jakarta Persistence + Spring Data Commons   | 实体审计自动化：配合启动/配置类上的 **`@EnableJpaAuditing`**，在插入和更新记录时自动填入创建时间和最后修改时间（搭配 `@CreatedBy` / `@LastModifiedBy` 还能自动填入当前登录人）。                    | Hibernate 原生替代方案：**`@CreationTimestamp`** / **`@UpdateTimestamp`**（无需配置 `@EnableJpaAuditing` 即可生效）。                                      |
| **`@Repository`**                                                     | Spring Framework (`spring-context`)         | 持久层组件标识，核心附加价值是**持久化异常翻译**（把不同数据库厂商五花八门的 `SQLException` 统一翻译成 Spring 标准的 `DataAccessException`）。继承 `JpaRepository` 的接口默认已带此行为。           | MyBatis 接口对应使用 **`@Mapper`**。                                                                                                                       |
| **`@Query`** & **`@Modifying`**                                       | Spring Data JPA (`spring-data-jpa`)         | `@Query` 编写自定义 JPQL（默认，面向实体类名和属性名）或原生 SQL（`nativeQuery = true`）；执行 `UPDATE` / `DELETE` 语句时**必须额外贴 `@Modifying`**，否则 Spring Data 会当成 `SELECT` 执行并报错。 | 解决关联查询 N+1 问题时，可在查询方法上贴 **`@EntityGraph(attributePaths = {"items"})`** 一次性 `LEFT JOIN` 抓取关联子表。                                 |
| **`@Param`**                                                          | Spring Data Commons (`spring-data-commons`) | 将方法参数绑定到 `@Query` 语句中的命名占位符（`:status`）。开启 `-parameters` 编译参数且同名时可省略，但显式标注更稳妥。                                                                            | 注意区分：MyBatis 有同名注解 `org.apache.ibatis.annotations.Param`，切勿导错包。                                                                           |

---

### 7.3 MyBatis 注解写法对照源码：`svc_order/.../repository/OrderMyBatisMapper.java`

在国内企业级项目中，MyBatis 同样极其常见。以下展示如何用纯注解方式编写 MyBatis Mapper（无需 XML 文件，完美契合 GraalVM Native 编译）：

```java
package com.example.api.order.repository;

import com.example.api.order.entity.OrderEntity;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * MyBatis 纯注解版 Mapper 对照（已由启动类 @MapperScan 统一扫描）
 */
@Mapper
public interface OrderMyBatisMapper {

    @Select("SELECT id, user_id, sku_code, amount, status, created_by FROM t_orders WHERE user_id = #{userId}")
    @Results(id = "orderResultMap", value = {
            @Result(column = "id", property = "id", id = true),
            @Result(column = "user_id", property = "userId"),
            @Result(column = "sku_code", property = "skuCode"),
            @Result(column = "created_by", property = "createdBy")
    })
    List<OrderEntity> selectByUserId(@Param("userId") Long userId);

    @Insert("INSERT INTO t_orders(user_id, sku_code, amount, status, created_by) VALUES(#{userId}, #{skuCode}, #{amount}, #{status}, #{createdBy})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertOrder(OrderEntity order);

    @Update("UPDATE t_orders SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    @Delete("DELETE FROM t_orders WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
```

#### 代码注解逐一详解（MyBatis 生态）

| 注解                                              | 所属生态 / 库                                   | 通俗作用与原理                                                                                                                         | 同类可替换方案                                                                                                               |
| :------------------------------------------------ | :---------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------- | :--------------------------------------------------------------------------------------------------------------------------- |
| **`@Mapper`**                                     | MyBatis (`org.mybatis:mybatis`)                 | 标记接口为 MyBatis 数据映射器，生成 JDK 动态代理 Bean。                                                                                | 启动类使用 `@MapperScan("...")` 后可省略单个接口上的 `@Mapper`。                                                             |
| **`@Select` / `@Insert` / `@Update` / `@Delete`** | MyBatis (`org.mybatis:mybatis`)                 | 直接在接口方法上写 SQL 语句（`#{param}` 预编译防 SQL 注入，`${param}` 字符串拼接慎用）。                                               | 复杂动态条件拼接（如多条件搜索 `<if>`/`<where>`）仍建议写在 XML 映射文件或使用 `@SelectProvider`。                           |
| **`@Results`** & **`@Result`**                    | MyBatis (`org.mybatis:mybatis`)                 | 显式映射数据库下划线列名（`user_id`）到 Java 驼峰属性（`userId`）。                                                                    | 在 `application.yml` 开启 `mybatis.configuration.map-underscore-to-camel-case: true` 后可全局自动映射，省去手写 `@Results`。 |
| **`@Options`**                                    | MyBatis (`org.mybatis:mybatis`)                 | 配置 SQL 执行附加选项，最常用 `useGeneratedKeys = true, keyProperty = "id"` 在插入后自动把数据库自增主键回填到实体对象的 `id` 字段上。 | 对应 XML `<insert useGeneratedKeys="true" keyProperty="id">`。                                                               |
| **`@Param`**                                      | MyBatis (`org.apache.ibatis.annotations.Param`) | 为 Mapper 方法的多个参数命名，供 SQL 中的 `#{name}` 精确引用。                                                                         | 与 Spring Data 的 `@Param` 功能相同、包路径不同。                                                                            |

---

## 第 8 章：自动化测试金字塔（单体、切片结合、系统集成测试）

2026 年高质量微服务工程遵循 **测试金字塔**：越底层跑得越快、覆盖越密；越顶层越接近真实生产环境。

1. **单体测试（Unit Test）**：不启动 Spring 容器，纯内存 + Mockito 假对象，**毫秒级**验证业务分支；
2. **切片结合测试（Slice Test）**：只加载 Web 层（`@WebMvcTest`）或持久层（`@DataJpaTest`），**秒级**验证 HTTP 路由、鉴权、参数校验或真实 SQL；
3. **系统端到端集成测试（System Test）**：`@SpringBootTest` + **Testcontainers** 自动拉起真实 PostgreSQL Docker 容器，从真实 HTTP 端口发请求打穿全链路。

---

### 8.1 纯单元测试源码：`svc_order/.../unit/OrderServiceUnitTest.java`

```java
package com.example.api.order.unit;

import com.example.api.common.exception.BusinessException;
import com.example.api.common.model.ApiResponse;
import com.example.api.order.client.UserServiceClient;
import com.example.api.order.client.UserServiceClient.UserSummary;
import com.example.api.order.controller.CreateOrderRequest;
import com.example.api.order.entity.OrderEntity;
import com.example.api.order.manager.OrderCacheManager;
import com.example.api.order.repository.OrderJpaRepository;
import com.example.api.order.service.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 纯单元测试：零 Spring 容器启动开销，10ms 内完成业务规则验证
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceUnitTest {

    @Mock
    private OrderJpaRepository orderRepository;

    @Mock
    private OrderCacheManager orderCacheManager;

    @Mock
    private UserServiceClient userServiceClient;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private OrderService orderService;

    @Test
    @DisplayName("正常用户下单应保存订单并发布领域事件")
    void shouldCreateOrderWhenUserIsActive() {
        // Given
        var req = new CreateOrderRequest(1001L, "SKU-9527", new BigDecimal("199.90"));
        when(userServiceClient.getUserSummary(1001L))
                .thenReturn(ApiResponse.ok(new UserSummary(1001L, "zhangsan", "VIP", true)));
        when(orderRepository.save(any(OrderEntity.class))).thenAnswer(inv -> {
            OrderEntity e = inv.getArgument(0);
            e.setId(888L);
            return e;
        });

        // When
        Long orderId = orderService.createOrder(req, "zhangsan", "trace-001");

        // Then
        assertThat(orderId).isEqualTo(888L);
        verify(eventPublisher).publishEvent(any(Object.class));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false})
    @DisplayName("冻结用户下单应直接抛出 BusinessException(4001)")
    void shouldRejectInactiveUser(boolean activeFlag) {
        var req = new CreateOrderRequest(1002L, "SKU-9527", new BigDecimal("99.00"));
        when(userServiceClient.getUserSummary(1002L))
                .thenReturn(ApiResponse.ok(new UserSummary(1002L, "banned_user", "NORMAL", activeFlag)));

        assertThatThrownBy(() -> orderService.createOrder(req, "banned_user", "trace-002"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("冻结");
    }
}
```

#### 代码注解逐一详解（JUnit 5 + Mockito 纯单测）

| 注解                                          | 所属生态 / 库                       | 通俗作用与原理                                                                                                           | 同类可替换注解                                                                                                                                               |
| :-------------------------------------------- | :---------------------------------- | :----------------------------------------------------------------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`@ExtendWith(MockitoExtension.class)`**     | JUnit 5 (`junit-jupiter`) + Mockito | 让 JUnit 5 测试引擎自动识别并初始化类里的 `@Mock` 和 `@InjectMocks` 字段，完全不启动 Spring 容器。                       | JUnit 4 老式写法为 `@RunWith(MockitoJUnitRunner.class)`（已淘汰）。                                                                                          |
| **`@Mock`** & **`@InjectMocks`**              | Mockito (`org.mockito`)             | `@Mock` 创建一个纯内存虚拟替身；`@InjectMocks` 自动实例化被测类（`OrderService`），并把上面声明的 `@Mock` 注入其构造器。 | **关键区分**：纯单测用 Mockito 原生 `@Mock`；启动了 Spring 测试上下文（如 `@WebMvcTest`、`@SpringBootTest`）时，必须用 Spring Boot 4 的 **`@MockitoBean`**！ |
| **`@Test`** & **`@DisplayName`**              | JUnit 5 (`junit-jupiter`)           | `@Test` 标记普通测试方法；`@DisplayName` 为测试报告提供可读的中文业务描述。                                              | 无替代。                                                                                                                                                     |
| **`@ParameterizedTest`** & **`@ValueSource`** | JUnit 5 (`junit-jupiter-params`)    | 参数化测试：用同一套断言逻辑批量跑多组输入数据（如边界值测试），避免复制粘贴多个相似的 `@Test` 方法。                    | 多列输入表格数据可用 **`@CsvSource({"10, true", "-5, false"})`** 或 **`@MethodSource`**。                                                                    |

---

### 8.2 Web 切片结合测试源码：`svc_order/.../slice/OrderControllerSliceTest.java`

```java
package com.example.api.order.slice;

import com.example.api.common.exception.GlobalExceptionHandler;
import com.example.api.order.config.SecurityConfig;
import com.example.api.order.controller.OrderController;
import com.example.api.order.service.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 层切片测试：只加载 Controller + Security 过滤链 + 全局异常处理，不加载数据库和 Redis
 */
@WebMvcTest(OrderController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class OrderControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    /**
     * Spring Boot 3.4+ / Spring Boot 4 官方标准 Mock 注解（正式取代已废弃的 @MockBean）
     */
    @MockitoBean
    private OrderService orderService;

    /**
     * 演示 @MockitoSpyBean：保留真实 Bean 逻辑，仅对特定方法打桩监控（取代旧版 @SpyBean）
     */
    @MockitoSpyBean
    private GlobalExceptionHandler spyExceptionHandler;

    @Test
    @DisplayName("普通 USER 角色合法下单应返回 HTTP 201 与订单 ID")
    @WithMockUser(username = "zhangsan", roles = {"USER"})
    void shouldReturn201WhenAuthorizedUserCreatesOrder() throws Exception {
        when(orderService.createOrder(any(), any(), any())).thenReturn(9001L);

        String body = """
                {
                  "userId": 1001,
                  "skuCode": "SKU-9527",
                  "amount": 199.90
                }
                """;

        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Trace-Id", "trace-web-01")
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data").value(9001));
    }

    @Test
    @DisplayName("普通 USER 角色尝试删除订单应被 @PreAuthorize 拦截返回 403 Forbidden")
    @WithMockUser(username = "zhangsan", roles = {"USER"})
    void shouldForbidNonAdminDeleteOrder() throws Exception {
        mockMvc.perform(delete("/api/v1/orders/9001"))
                .andExpect(status().isForbidden());
    }
}
```

---

### 8.3 持久层切片测试源码：`svc_order/.../slice/OrderRepositorySliceTest.java`

```java
package com.example.api.order.slice;

import com.example.api.order.entity.OrderEntity;
import com.example.api.order.repository.OrderJpaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 持久层切片测试：只加载 JPA 实体与 Repository，结合 Testcontainers 启动真实 PostgreSQL 验证原生 SQL
 */
@DataJpaTest
@EnableJpaAuditing
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class OrderRepositorySliceTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private OrderJpaRepository orderRepository;

    @Test
    @DisplayName("保存订单后自动填充审计时间，且更新状态 JPQL 生效")
    void shouldSaveAndUpdateStatus() {
        OrderEntity entity = new OrderEntity();
        entity.setUserId(1001L);
        entity.setSkuCode("SKU-100");
        entity.setAmount(new BigDecimal("50.00"));
        entity.setStatus("PENDING_PAYMENT");
        entity.setCreatedBy("tester");

        OrderEntity saved = orderRepository.saveAndFlush(entity);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();

        int updated = orderRepository.updateStatusById(saved.getId(), "PAID");
        assertThat(updated).isEqualTo(1);
        assertThat(orderRepository.findById(saved.getId()).orElseThrow().getStatus()).isEqualTo("PAID");
    }
}
```

---

### 8.4 系统端到端集成测试源码：`svc_order/.../integration/OrderSystemIntegrationTest.java`

```java
package com.example.api.order.integration;

import com.example.api.common.model.ApiResponse;
import com.example.api.order.client.UserServiceClient;
import com.example.api.order.client.UserServiceClient.UserSummary;
import com.example.api.order.controller.CreateOrderRequest;
import com.example.api.order.repository.OrderJpaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * 端到端系统集成测试（E2E）：
 * 启动完整 Spring Boot Web 容器 + 真实 PostgreSQL 容器 + 真实 Redis 容器，
 * 仅对外部微服务 UserServiceClient 打桩，验证从 HTTP 请求到数据库落库的完整闭环！
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.cloud.consul.enabled=false"
        }
)
@ActiveProfiles("test")
@Testcontainers
class OrderSystemIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private OrderJpaRepository orderRepository;

    @MockitoBean
    private UserServiceClient userServiceClient;

    @Test
    @DisplayName("完整下单 E2E 链路：HTTP POST -> Security -> AOP -> Service -> PostgreSQL 落库")
    void fullOrderCreationFlowShouldPersistToPostgres() {
        // 1. 模拟外部用户微服务返回激活用户
        when(userServiceClient.getUserSummary(1001L))
                .thenReturn(ApiResponse.ok(new UserSummary(1001L, "user", "VIP", true)));

        // 2. 携带 Basic 认证发起真实 HTTP 请求
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth("user", "password"); // 需配合测试配置中的测试用户或自定义 JWT
        var request = new CreateOrderRequest(1001L, "SKU-E2E-01", new BigDecimal("299.00"));

        ResponseEntity<ApiResponse<Long>> response = restTemplate.exchange(
                "/api/v1/orders",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                new ParameterizedTypeReference<>() {}
        );

        // 3. 验证 HTTP 响应与数据库真实记录
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        Long createdOrderId = response.getBody().data();
        assertThat(orderRepository.findById(createdOrderId)).isPresent();
    }
}
```

#### 代码注解逐一详解（Spring Boot 4 测试 + Security Test + Testcontainers）

| 注解                                       | 所属生态 / 库                                             | 通俗作用与原理                                                                                                                                                                                                                 | 同类可替换注解 / 2026 演进                                                                                                                                                                                    |
| :----------------------------------------- | :-------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **`@WebMvcTest`**                          | Spring Boot Test (`spring-boot-test-autoconfigure`)       | **Web 层切片测试**。只启动 DispatcherServlet、指定 Controller、过滤器链和 Jackson 序列化器，不扫描 `@Service` 和数据库，启动极快。                                                                                             | 其他常用切片测试注解：**`@DataJpaTest`**（只测 JPA 仓库，默认每个测试方法后自动回滚）、**`@JsonTest`**（专门测试复杂对象的 Jackson 序列化/反序列化格式）、**`@RestClientTest`**（专门测试外部 HTTP 客户端）。 |
| **`@MockitoBean`** & **`@MockitoSpyBean`** | Spring Framework Test (`spring-test`) / Boot 4            | **Spring Boot 3.4+ / Spring Boot 4 全新标准注解**（包路径 `org.springframework.test.context.bean.override.mockito.*`），正式取代已标记废弃的 `@MockBean` 和 `@SpyBean`。用于在 Spring 测试容器中用 Mockito 替身替换真实 Bean。 | 旧版 `@MockBean` / `@SpyBean` 已废弃，新建项目一律使用 `@MockitoBean` / `@MockitoSpyBean`。                                                                                                                   |
| **`@WithMockUser`**                        | Spring Security Test (`spring-security-test`)             | 在测试中伪造一个已认证的登录用户及其角色（如 `roles = {"USER"}`），无需走真实登录流程即可测试 `@PreAuthorize` 权限拦截规则。                                                                                                   | 若项目使用 OAuth2 / JWT，可用 **`@WithMockJwt`** 或 `mockMvc.perform(... .with(jwt()))`；自定义 `UserDetails` 实现类可用 **`@WithUserDetails("zhangsan")`**。                                                 |
| **`@SpringBootTest`**                      | Spring Boot Test (`spring-boot-test`)                     | 启动完整的 Spring Boot 应用上下文进行端到端集成测试。`webEnvironment = RANDOM_PORT` 会启动真实内嵌服务器并分配随机空闲端口，避免 CI/CD 并发跑测试时端口冲突。                                                                  | 无需启动 Web 端口、仅测完整 Bean 协作时用 `WebEnvironment.NONE`。                                                                                                                                             |
| **`@Testcontainers`** & **`@Container`**   | Testcontainers (`org.testcontainers:junit-jupiter`)       | 自动管理 Docker 测试容器生命周期：测试开始前自动拉起 PostgreSQL / Redis 容器，测试结束后自动销毁清理，彻底告别「本地 H2 内存库能过、线上 PostgreSQL 语法报错」的尴尬。                                                         | 声明 `static` 字段的容器会在整个测试类所有方法间共享复用（启动一次，速度最快）；非 `static` 字段则每个 `@Test` 重建一次。                                                                                     |
| **`@ServiceConnection`**                   | Spring Boot Testcontainers (`spring-boot-testcontainers`) | **Spring Boot 3.1+ / Boot 4 神级注解**：贴在 `@Container` 上后，Spring Boot 会自动读取容器动态映射的随机端口、数据库名、账号密码并注入数据源/Redis 配置，**彻底省去以前手写一长串 `@DynamicPropertySource` 的样板代码**！      | 对于 Testcontainers 暂未内置自动适配的冷门中间件，仍可保留使用 **`@DynamicPropertySource`** 动态注册属性。                                                                                                    |
| **`@ActiveProfiles`**                      | Spring Framework Test (`spring-test`)                     | 强制激活指定的测试环境配置（如 `application-test.yml`），隔离开发/生产配置。                                                                                                                                                   | 临时覆盖一两个属性也可直接写在 `@SpringBootTest(properties = {"..."})` 或 **`@TestPropertySource`** 上。                                                                                                      |

---

## 附录：2026 Spring Boot 4 + Java 25 全生态高频注解速查总表

为方便日常查阅与架构评审，下表按 **「所属生态 / 依赖库」** 归纳了本手册覆盖的全部核心注解：

| 所属生态 / 依赖库                             | 核心注解清单                                                                                                                                                                                                                                                                                                                                                        | 一句话定位                                                                              |
| :-------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | :-------------------------------------------------------------------------------------- |
| **Spring Boot 4 自动装配与配置**              | `@SpringBootApplication`, `@AutoConfiguration`, `@ConfigurationProperties`, `@ConfigurationPropertiesScan`, `@ConditionalOnProperty`, `@ConditionalOnMissingBean`, `@ConditionalOnClass`, `@ConditionalOnBean`                                                                                                                                                      | 零 XML 自动装配、类型安全配置绑定、Starter 条件化加载基石                               |
| **Spring Framework 7 IoC 与生命周期**         | `@Configuration`, `@Bean`, `@Component`, `@Service`, `@Repository`, `@Controller`, `@Autowired`, `@Qualifier`, `@Primary`, `@Lazy`, `@Scope`, `@Value`, `@Profile`, `@Import`, `@Order`, `@Validated`                                                                                                                                                               | 核心容器托管、依赖注入冲突仲裁、环境隔离与参数校验                                      |
| **Spring Framework 7 Web MVC 与客户端**       | `@RestController`, `@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping`, `@PathVariable`, `@RequestParam`, `@RequestBody`, `@RequestHeader`, `@CookieValue`, `@ResponseStatus`, `@CrossOrigin`, `@RestControllerAdvice`, `@ExceptionHandler`, `@HttpExchange`, `@GetExchange`, `@PostExchange`, `@ImportHttpServices` | 服务端 RESTful 路由入参解析、统一异常包装，以及 2026 官方推荐的声明式微服务 HTTP 客户端 |
| **Spring Framework 7 事务、异步、定时与事件** | `@Transactional`, `@EnableAsync`, `@Async`, `@EnableScheduling`, `@Scheduled`, `@EventListener`, `@TransactionalEventListener`, `@Retryable`, `@ConcurrencyLimit`                                                                                                                                                                                                   | 声明式数据库事务、结合 Java 25 虚拟线程的异步执行、定时调度、事务提交后领域事件         |
| **Spring Framework 7 AOT / GraalVM Native**   | `@RegisterReflectionForBinding`, `@ImportRuntimeHints`, `@Reflective`                                                                                                                                                                                                                                                                                               | 为 GraalVM 原生镜像静态编译注册反射、资源文件与动态代理白名单                           |
| **Spring Cache & Spring Data**                | `@EnableCaching`, `@CacheConfig`, `@Cacheable`, `@CachePut`, `@CacheEvict`, `@Caching`, `@RedisHash`, `@TimeToLive`, `@Indexed`, `@Query`, `@Modifying`, `@EntityGraph`, `@Lock`, `@CreatedDate`, `@LastModifiedDate`, `@EnableJpaAuditing`                                                                                                                         | 声明式缓存（Redis / Caffeine）、Redis 实体映射、JPA 派生查询与审计                      |
| **Spring Security 7**                         | `@EnableWebSecurity`, `@EnableMethodSecurity`, `@PreAuthorize`, `@PostAuthorize`, `@AuthenticationPrincipal`                                                                                                                                                                                                                                                        | 无状态过滤链配置、基于 SpEL 的接口前后权限与数据归属校验                                |
| **Spring Cloud 微服务治理**                   | `@EnableDiscoveryClient`, `@LoadBalanced`, `@RefreshScope`                                                                                                                                                                                                                                                                                                          | 服务注册发现、客户端负载均衡寻址、配置中心动态热刷新                                    |
| **Spring AI 2.0**                             | `@Tool`, `@ToolParam`                                                                                                                                                                                                                                                                                                                                               | 将普通 Java 方法暴露为大模型（LLM / MCP）可自主调用的结构化工具                         |
| **Spring AMQP / RabbitMQ**                    | `@RabbitListener`, `@RabbitHandler`, `@QueueBinding`, `@Queue`, `@Exchange`, `@Payload`, `@Header`, `@SendTo`                                                                                                                                                                                                                                                        | 轻量级异步消息消费、指数退避重试、死信交换机/队列（DLX/DLQ）兜底（支持 Serverless 开关降级） |
| **Thymeleaf SSR & Liquibase**                 | `@Controller`, `@ModelAttribute`, `@SessionAttributes`, `th:text`, `th:object`, `th:field`, `th:errors`, `layout:decorate`；Liquibase YAML `changeSet` / `context` / `rollback`                                                                                                                                                                                        | 后台服务端渲染 HTML 表单校验回显、企业级版本化数据库迁移与回滚（详见 `doc/annotation_4.md`） |
| **Jakarta EE 11 标准规范**                    | `@Entity`, `@Table`, `@Id`, `@GeneratedValue`, `@Column`, `@Enumerated`, `@Version`, `@Transient`, `@Valid`, `@NotNull`, `@NotBlank`, `@Size`, `@Min`, `@Max`, `@DecimalMin`, `@PostConstruct`, `@PreDestroy`, `@Resource`, `@RolesAllowed`                                                                                                                         | 行业通用持久层 ORM、Bean 校验与生命周期标准接口（跨框架通用）                           |
| **AspectJ / Micrometer / Resilience4j**       | `@Aspect`, `@Pointcut`, `@Around`, `@Before`, `@After`, `@AfterReturning`, `@AfterThrowing`, `@Observed`, `@CircuitBreaker`, `@Retry`, `@RateLimiter`                                                                                                                                                                                                               | AOP 横切日志监控、OpenTelemetry + Prometheus 可观测性、微服务熔断限流                   |
| **Lombok / Jackson / MyBatis / OpenAPI**      | `@Slf4j`, `@Getter`, `@Setter`, `@Data`, `@Builder`, `@RequiredArgsConstructor`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@JsonProperty`, `@JsonFormat`, `@JsonIgnore`, `@JsonInclude`, `@MapperScan`, `@Mapper`, `@Select`, `@Insert`, `@Update`, `@Delete`, `@Options`, `@Tag`, `@Operation`, `@Parameter`, `@Schema`                                        | 编译期样板代码消除、JSON 序列化定制、SQL 精细控制映射、Swagger 3.1 接口文档             |
| **自动化测试金字塔**                          | `@ExtendWith`, `@Mock`, `@InjectMocks`, `@Test`, `@DisplayName`, `@ParameterizedTest`, `@ValueSource`, `@WebMvcTest`, `@DataJpaTest`, `@SpringBootTest`, `@MockitoBean`, `@MockitoSpyBean`, `@WithMockUser`, `@Testcontainers`, `@Container`, `@ServiceConnection`, `@ActiveProfiles`                                                                               | 从毫秒级纯单测、切片结合测试到真实 Docker 容器端到端集成测试                            |
