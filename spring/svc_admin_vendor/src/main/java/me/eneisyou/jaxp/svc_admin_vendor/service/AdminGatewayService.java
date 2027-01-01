package me.eneisyou.jaxp.svc_admin_vendor.service;

// 导入 Lombok 构造器生成注解，自动生成包含两个 final 跨模块契约字段的构造器
import lombok.RequiredArgsConstructor;
// 导入纯 Java 公共契约库中的同进程简历域与访客域调用接口（定义于 lib_common）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 导入公共契约库中的跨模块不可变 DTO（均定义于 lib_common/.../dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入 Spring Framework 7 内置原生重试注解（由 config/AdminResilienceConfig.java 的 @EnableResilientMethods 激活）
import org.springframework.resilience.annotation.Retryable;
// 导入 Spring 业务层组件注解，注册单例 Bean 并使容器为其生成重试代理
import org.springframework.stereotype.Service;

// 导入 Java 列表接口
import java.util.List;

/**
 * 【文件定位】管理后台跨模块只读查询重试服务（spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/service/AdminGatewayService.java）
 *
 * - 所属层级：后端管理后台 SSR 域（Vendor 路线）-&gt; 业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   统一收口后台页面所需的 4 项跨模块只读查询，通过纯 Java 接口 {@link ResumeModuleApi} 与 {@link VisitorModuleApi}
 *   在同进程内直接调用简历与访客业务模块，并在每个方法上标注 Spring Framework 7 原生 {@code @Retryable}，
 *   当云托管 PostgreSQL 连接池偶发抖动或托管 Redis 短暂超时时，自动按指数退避加随机抖动重试，避免后台页面直接降级。
 * - 【规则级别】《架构取舍》
 *   只有天然幂等的只读查询方法才放在本类并贴 {@code @Retryable}；
 *   新建项目、更新档案、审核留言、删除记录等具有写库副作用的操作由各 Controller 直接调用 {@code ResumeModuleApi} / {@code VisitorModuleApi}，
 *   严禁对非幂等写操作盲目自动重试，防止产生重复数据。
 * - 【多对多关联文件】
 *   * 激活本类 {@code @Retryable} 的开关配置：{@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/config/AdminResilienceConfig.java}
 *   * 上游调用控制器：
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/AdminDashboardController.java}
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/ResumeAdminController.java}
 *     - {@code spring/svc_admin_vendor/src/main/java/me/eneisyou/jaxp/svc_admin_vendor/controller/VisitorAdminController.java}
 *   * 下游同进程实现（{@code app_mybatis} 运行期）：
 *     - {@code spring/svc_resume_mybatis/src/main/java/me/eneisyou/jaxp/svc_resume_mybatis/service/ResumeMybatisService.java}
 *     - {@code spring/svc_visitor_mybatis/src/main/java/me/eneisyou/jaxp/svc_visitor_mybatis/service/VisitorService.java}
 *   * 重试行为测试验证：{@code spring/svc_admin_vendor/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vendor/AdminVendorSecurityTest.java#shouldRetryTransientReadFailureViaSpring7Retryable}
 */
// 【注解】@Service（来自 Spring Framework）：
//   作用与效果：将本类注册为 Spring 业务层单例 Bean，使 RetryAnnotationBeanPostProcessor 为其生成动态代理并拦截所有 @Retryable 方法。
//   等效说明：底层与 @Component 等效，按分层语义服务层统一使用 @Service。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   作用与效果：自动生成包含 resumeModuleApi 与 visitorModuleApi 的唯一 public 构造器，Spring 自动通过该构造器完成依赖注入（单构造器无需额外贴 @Autowired）。
//   等效说明：与手写两参构造器完全等效。
@RequiredArgsConstructor
public class AdminGatewayService {

    // 作用：同进程简历域契约接口依赖（定义于 lib_common/.../api/ResumeModuleApi.java，生产注入 svc_resume_mybatis 实现）
    private final ResumeModuleApi resumeModuleApi;
    // 作用：同进程访客域契约接口依赖（定义于 lib_common/.../api/VisitorModuleApi.java，生产注入 svc_visitor_mybatis 实现）
    private final VisitorModuleApi visitorModuleApi;

    /**
     * 【作用与原理】带指数退避重试地通过同进程 {@link ResumeModuleApi#getBundle()} 拉取完整简历聚合包（个人档案 + 经历 + 技能 + 项目），
     * 供 {@code AdminDashboardController#dashboard} 汇总控制台统计卡片与个人档案表单初值。
     *
     * @return 完整的不可变 {@link ResumeBundleDto}（定义于 {@code lib_common/.../dto/ResumeContracts.java}）
     */
    // 【注解】@Retryable（来自 Spring Framework 7，由 config/AdminResilienceConfig.java 的 @EnableResilientMethods 激活）：
    //   作用与效果：首次调用失败后最多额外重试 2 次（maxRetries = 2，总计最多 3 次尝试）；
    //   等待间隔从 100ms 起步（delay = 100），按 2.0 倍指数增长（multiplier = 2.0），并叠加 ±20ms 随机抖动（jitter = 20）错开重试峰值。
    //   等效说明：等价于 Resilience4j 的 @Retry(max-attempts: 3, wait-duration: 100ms, exponential-backoff-multiplier: 2.0)，此处使用 Spring 7 内置注解零外部依赖。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ResumeBundleDto fetchResumeBundle() {
        // 同进程直接调用简历域契约拉取聚合数据（异常不在此吞掉，以便抛出给 Spring 7 重试拦截器）
        return resumeModuleApi.getBundle();
    }

    /**
     * 【作用与原理】带指数退避重试地通过同进程 {@link ResumeModuleApi#listProjects()} 拉取全部作品集项目列表，
     * 供 {@code ResumeAdminController#listProjects} 渲染 {@code templates/projects/list.html}。
     *
     * @return 按排序权重排列的 {@link ProjectDto} 列表
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：
    //   作用与效果：首次失败后最多再重试 2 次（共 3 次尝试），从较短的 50ms 起步、2.0 倍退避加 10ms 随机抖动，兼顾后台列表页打开响应速度与容错自愈。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public List<ProjectDto> fetchProjects() {
        // 同进程直接调用简历域契约查询全部作品列表
        return resumeModuleApi.listProjects();
    }

    /**
     * 【作用与原理】带指数退避重试地通过同进程 {@link VisitorModuleApi#listAllMessages()} 拉取全部访客留言与面试邀约（含待审核与已公开），
     * 供 {@code AdminDashboardController#dashboard} 统计待审核条数以及 {@code VisitorAdminController#listVisitors} 渲染审核表格。
     *
     * @return 全量 {@link VisitorMessageDto} 列表
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：首次失败后最多再重试 2 次（100ms 起步，2.0 倍退避，±20ms 抖动）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<VisitorMessageDto> fetchAllMessages() {
        // 同进程直接调用访客域契约拉取全部留言（含未公开的待审核记录）
        return visitorModuleApi.listAllMessages();
    }

    /**
     * 【作用与原理】带指数退避重试地通过同进程 {@link VisitorModuleApi#listProjectStats()} 拉取全部作品点赞与浏览统计，
     * 供 {@code AdminDashboardController#dashboard} 累加计算“作品累计获赞”指标卡片。
     *
     * @return 各作品的 {@link ProjectLikeStatsDto} 统计列表
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：首次失败后最多再重试 2 次（100ms 起步，2.0 倍退避，±20ms 抖动）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<ProjectLikeStatsDto> fetchProjectStats() {
        // 同进程直接调用访客域契约拉取全量点赞与浏览统计
        return visitorModuleApi.listProjectStats();
    }
}
