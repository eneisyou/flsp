package me.eneisyou.sp_svc_admin_vanilla.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vanilla.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vanilla.client.VisitorAdminClient;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 【文件定位】后台下游只读查询网关服务（sp_svc_admin_vanilla/.../service/AdminGatewayService.java）
 * <p>
 * - 所属层级：后端业务服务层（service/）。
 * - 【作用与原理】
 *   集中封装管理后台对下游 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）的全部<b>幂等只读 GET 查询</b>，
 *   并在每个查询方法上叠加 Spring Framework 7 原生 {@code @Retryable} 注解。当下游服务刚启动、出现短暂网络抖动或临时超时时，
 *   Spring 自动生成的代理对象会按照“指数退避 + 随机抖动”策略重试，避免管理员一刷新页面就直接看到报错或空白数据。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@link ResumeAdminClient} 与 {@link VisitorAdminClient}：来自 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminHttpClientConfig} 的两个 {@code @Bean} 方法，通过构造器注入；</li>
 *     <li>重试代理开关：依赖 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminResilienceConfig} 上的 {@code @EnableResilientMethods} 才能在运行期生效。</li>
 *   </ul>
 * - 【调用链路】
 *   {@code AdminDashboardController} / {@code ResumeAdminController} / {@code VisitorAdminController} →
 *   本类 {@code @Retryable} 代理方法 → {@code ResumeAdminClient} / {@code VisitorAdminClient} → 下游 REST 接口；
 *   自动化验证用例见 {@code AdminVanillaSecurityTest#shouldRetryTransientReadFailureViaSpring7Retryable}。
 * - 【避坑提醒】
 *   1. 只对<b>幂等只读 GET 查询</b>开启自动重试，绝不把新建项目（POST）这类非幂等写操作放进来盲目重试，否则网络超时重试会导致数据库产生两条重复项目；
 *   2. {@code @Retryable} 基于 Spring AOP 代理工作，必须由外部 Bean（如控制器）调用本类方法才会触发重试，同类内部 {@code this.xxx()} 自调用会绕过代理。
 * - 【规则级别】[工程规范] 读操作可安全退避重试，非幂等写操作由控制器直接调用下游客户端并向用户展示明确成败结果。
 */
// 【注解】@Service（来自 Spring Framework）：把本类注册为业务层单例 Bean，这样 Spring 容器才会为它创建带 @Retryable 拦截逻辑的运行期代理对象。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：编译期自动生成包含两个 final 客户端字段的构造方法，Spring 识别唯一构造器后自动完成依赖注入。
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeAdminClient resumeAdminClient;
    private final VisitorAdminClient visitorAdminClient;

    // =========================================================================
    // 【分区】一、下游简历服务（sp_svc_resume）带退避重试的只读查询
    // =========================================================================

    /**
     * 【作用与原理】拉取简历聚合数据包（档案、项目、技能、经历），首次失败后最多自动重试 2 次（共最多尝试 3 次），供总览仪表盘使用。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：开启原生零外部依赖自动重试；
    //   maxRetries = 2 表示首次异常后最多再重试 2 次，delay = 100 表示首次重试等待 100ms，multiplier = 2.0 按 2 倍指数退避，jitter = 20 加入 ±20ms 随机抖动防止多请求同时撞击下游。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<ResumeBundleDto> fetchResumeBundle() {
        return resumeAdminClient.getBundle();
    }

    /**
     * 【作用与原理】拉取全部作品集项目列表，首次失败后最多自动重试 2 次，供作品集管理页使用。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：为作品集列表查询设置最多 2 次额外重试，初始间隔 50ms、2 倍增长、随机抖动 10ms，同时兼顾快速恢复与测试执行速度。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public ApiResponse<List<ProjectDto>> fetchProjects() {
        return resumeAdminClient.listProjects();
    }

    // =========================================================================
    // 【分区】二、下游访客服务（sp_svc_visitor）带退避重试的只读查询
    // =========================================================================

    /**
     * 【作用与原理】拉取包含待审核与已公开项在内的全量访客留言列表，在下游偶发抖动时自动重试恢复。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：对抗访客服务短暂网络波动或冷启动延迟，最多额外重试 2 次（初始延迟 100ms、2 倍增长、随机抖动 20ms）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<VisitorMessageDto>> fetchAllMessages() {
        return visitorAdminClient.listAllMessages();
    }

    /**
     * 【作用与原理】拉取各作品集的累计点赞与浏览统计数据，供仪表盘总览卡片汇总显示。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：在统计查询偶发失败时按指数退避策略自动再重试最多 2 次，降低仪表盘点赞总数偶发显示为 0 的概率。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<ProjectLikeStatsDto>> fetchProjectStats() {
        return visitorAdminClient.listStats();
    }
}
