// 声明当前类所属的 Java 包路径，归属纯原生 SSR 管理后台模块的业务服务层
package me.eneisyou.jaxp.svc_admin_vanilla.service;

// 导入 Lombok @RequiredArgsConstructor，在编译期为两个 final 契约接口字段自动生成构造方法用于构造器注入
import lombok.RequiredArgsConstructor;
// 导入简历模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/ResumeModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.ResumeModuleApi;
// 导入访客模块跨模块直调契约接口（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/api/VisitorModuleApi.java）
import me.eneisyou.jaxp.lib_common.api.VisitorModuleApi;
// 导入项目列表展示 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectDto;
// 导入项目点赞统计 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
// 导入简历整包聚合 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.ResumeBundleDto;
// 导入访客留言 DTO（定义在 spring/lib_common/src/main/java/me/eneisyou/jaxp/lib_common/dto/ResumeContracts.java）
import me.eneisyou.jaxp.lib_common.dto.ResumeContracts.VisitorMessageDto;
// 导入 Spring Framework 7 内置的声明式方法重试注解 @Retryable
import org.springframework.resilience.annotation.Retryable;
// 导入 Spring @Service 注解，将本类托管为单例业务 Bean 并允许框架生成重试代理
import org.springframework.stereotype.Service;

// 导入 List 接口，作为项目、留言与点赞统计列表的返回类型
import java.util.List;

/**
 * 【文件定位】后台同进程只读查询网关服务（{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/service/AdminGatewayService.java}）
 *
 * - 所属层级：后端业务服务层（{@code service/}）。
 * - 【作用与原理】
 *   集中封装纯原生管理后台对同进程简历模块（{@link ResumeModuleApi}）与访客模块（{@link VisitorModuleApi}）的全部<b>幂等只读查询</b>，
 *   并在 4 个查询方法上标注 Spring Framework 7 原生 {@code @Retryable}。当托管 PostgreSQL 17 或托管 Redis 发生瞬时连接抖动时，
 *   由容器生成的 AOP 代理会自动按照“指数退避 + 随机抖动”策略重试，避免管理员打开管理页时因偶发抖动直接看到报错或空数据。
 * - 【依赖来源】
 *   - {@link ResumeModuleApi}：在 {@code app_jpa} 单体运行时由 {@code spring/svc_resume_jpa/src/main/java/me/eneisyou/jaxp/svc_resume_jpa/service/ResumeJpaService.java} 实现并注入；
 *   - {@link VisitorModuleApi}：在 {@code app_jpa} 单体运行时由 {@code spring/svc_visitor_jpa/src/main/java/me/eneisyou/jaxp/svc_visitor_jpa/service/VisitorService.java} 实现并注入；
 *   - 重试代理开关：依赖同模块 {@link me.eneisyou.jaxp.svc_admin_vanilla.config.AdminResilienceConfig} 上的 {@code @EnableResilientMethods}。
 * - 【调用链路】
 *   - 仪表盘：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/AdminDashboardController.java}
 *     （{@code dashboard}）调用 [#fetchResumeBundle()]、[#fetchAllMessages()]、[#fetchProjectStats()]；
 *   - 作品集列表：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/ResumeAdminController.java}
 *     （{@code listProjects}）调用 [#fetchProjects()]；
 *   - 访客审核列表：{@code spring/svc_admin_vanilla/src/main/java/me/eneisyou/jaxp/svc_admin_vanilla/controller/VisitorAdminController.java}
 *     （{@code listVisitors}）调用 [#fetchAllMessages()]；
 *   - 自动化验证：{@code spring/svc_admin_vanilla/vmodel/d_put/java/me/eneisyou/jaxp/svc_admin_vanilla/AdminVanillaSecurityTest.java}
 *     中的 {@code shouldRetryTransientReadFailureViaSpring7Retryable} 验证首次异常后重试成功。
 * - 【避坑提醒】
 *   1. 只对<b>幂等只读查询</b>开启自动重试，绝不把新建项目这类非幂等写操作放进本类盲目重试，否则重试可能写入重复数据；
 *   2. {@code @Retryable} 依赖 Spring AOP 代理拦截，只有经由外部控制器调用本类 Bean 时才会生效，同类内部 {@code this.xxx()} 自调用不会触发重试。
 * - 【规则级别】《工程规范》 幂等读操作统一经本类退避重试；写操作由控制器直接调用模块契约接口并向管理员反馈明确结果。
 */
// 【注解】@Service（来自 Spring Framework）：
//   - 实际效果：将本类注册为 Spring 容器托管的单例业务 Bean，以便 RetryAnnotationBeanPostProcessor 为其织入 @Retryable 代理。
//   - 等效写法：@Component 在容器扫描效果上完全一致，但缺少“业务服务层”语义标记。
//   - 选择原因：明确归属 service 层，与控制器层（@Controller）和配置层（@Configuration）职责区分清晰。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：
//   - 实际效果：编译期自动生成 public AdminGatewayService(ResumeModuleApi resumeModuleApi, VisitorModuleApi visitorModuleApi)，
//     Spring 检测到类只有一个构造方法时会自动执行构造器注入（无需额外贴 @Autowired）。
//   - 等效写法：手写两参构造器（或在字段上使用 @Autowired，但字段注入不利于不可变 final 与单测构造）。
//   - 选择原因：保证依赖字段为 private final 不可变且省去构造器样板代码。
@RequiredArgsConstructor
public class AdminGatewayService {

    // 同进程简历域契约接口（生产注入 spring/svc_resume_jpa/.../ResumeJpaService，单测由 @MockitoBean 替身注入）
    private final ResumeModuleApi resumeModuleApi;
    // 同进程访客域契约接口（生产注入 spring/svc_visitor_jpa/.../VisitorService，单测由 @MockitoBean 替身注入）
    private final VisitorModuleApi visitorModuleApi;

    // =========================================================================
    // 【分区】一、简历模块（ResumeModuleApi）带退避重试的只读查询
    // =========================================================================

    /**
     * 【作用与原理】同进程拉取简历聚合数据包（个人档案、项目列表、技能列表、工作经历列表），
     * 供 {@code AdminDashboardController#dashboard} 汇总仪表盘 KPI 与个人档案表单回显；
     * 首次抛异常后最多额外自动重试 2 次（总计最多尝试 3 次）。
     *
     * @return 来自 {@code ResumeModuleApi#getBundle()} 的完整 {@link ResumeBundleDto} 快照。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：
    //   - 实际效果：拦截任意异常并在首次失败后最多再重试 2 次（maxRetries = 2），首次退避 100ms（delay = 100），
    //     每次乘以 2.0 指数拉长间隔（multiplier = 2.0），并叠加 ±20ms 随机抖动（jitter = 20）防止重试尖峰同步碰撞。
    //   - 等效写法：可手动编写循环 + Thread.sleep 退避逻辑，或引入 Resilience4j @Retry 注解并写 YAML 规则。
    //   - 选择原因：Spring Framework 7 内置标准注解，零外部依赖、参数就近可见且由 AdminResilienceConfig 统一启用。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ResumeBundleDto fetchResumeBundle() {
        // 同进程直调 ResumeModuleApi#getBundle()，生产环境先查托管 Redis 缓存未命中再查 PostgreSQL 17
        return resumeModuleApi.getBundle();
    }

    /**
     * 【作用与原理】同进程拉取全部作品集项目列表，供 {@code ResumeAdminController#listProjects} 渲染作品集管理表格；
     * 首次失败后最多自动再重试 2 次。
     *
     * @return 来自 {@code ResumeModuleApi#listProjects()} 的不可变 {@link ProjectDto} 列表。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：
    //   - 实际效果：失败后最多额外重试 2 次，首次延迟 50ms、2 倍指数增长、±10ms 随机抖动；较短的初始延迟既能快速跨过瞬时抖动，
    //     也让 AdminVanillaSecurityTest 中的重试单测在毫秒级完成。
    //   - 等效写法：手写重试循环或使用 Resilience4j @Retry。
    //   - 选择原因：只读列表查询天然幂等，适合直接使用轻量声明式重试。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public List<ProjectDto> fetchProjects() {
        // 同进程直调 ResumeModuleApi#listProjects() 获取按 displayOrder 排序的全部项目
        return resumeModuleApi.listProjects();
    }

    // =========================================================================
    // 【分区】二、访客模块（VisitorModuleApi）带退避重试的只读查询
    // =========================================================================

    /**
     * 【作用与原理】同进程拉取全量访客留言与面试邀约列表（含待审核与已公开记录），
     * 供 {@code AdminDashboardController#dashboard} 计算待审核数量以及 {@code VisitorAdminController#listVisitors} 渲染审核表格。
     *
     * @return 来自 {@code VisitorModuleApi#listAllMessages()} 的全量 {@link VisitorMessageDto} 列表。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：
    //   - 实际效果：首次查询抛出异常后最多再重试 2 次（初始延迟 100ms、2 倍增长、±20ms 随机抖动），吸收短暂网络或连接池抖动。
    //   - 等效写法：手写退避重试代码或引入外部重试框架。
    //   - 选择原因：与本类其他只读查询保持统一重试策略，零额外运维依赖。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<VisitorMessageDto> fetchAllMessages() {
        // 同进程直调 VisitorModuleApi#listAllMessages() 查询 visitor.t_visitor_message 全部记录
        return visitorModuleApi.listAllMessages();
    }

    /**
     * 【作用与原理】同进程拉取各作品集的累计点赞与浏览统计数据，供 {@code AdminDashboardController#dashboard}
     * 求和渲染仪表盘第 4 张 KPI 卡片（作品累计获赞）。
     *
     * @return 来自 {@code VisitorModuleApi#listProjectStats()} 的各项目 {@link ProjectLikeStatsDto} 统计列表。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：
    //   - 实际效果：统计查询偶发异常时按 100ms 起始、2 倍指数退避、±20ms 抖动最多再试 2 次，降低仪表盘点赞总数误降级显示为 0 的概率。
    //   - 等效写法：手写退避重试循环或外部重试切面。
    //   - 选择原因：保持 4 个只读网关方法容错行为一致。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public List<ProjectLikeStatsDto> fetchProjectStats() {
        // 同进程直调 VisitorModuleApi#listProjectStats() 统计 visitor.t_project_like 数据
        return visitorModuleApi.listProjectStats();
    }
}
