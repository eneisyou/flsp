package me.eneisyou.sp_svc_admin_vendor.service;

import lombok.RequiredArgsConstructor;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ProjectLikeStatsDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.ResumeBundleDto;
import me.eneisyou.ja_lib_common.dto.ResumeContracts.VisitorMessageDto;
import me.eneisyou.ja_lib_common.model.ApiResponse;
import me.eneisyou.sp_svc_admin_vendor.client.ResumeAdminClient;
import me.eneisyou.sp_svc_admin_vendor.client.VisitorAdminClient;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 【文件定位】后台下游只读查询重试服务（sp_svc_admin_vendor/.../service/AdminGatewayService.java）
 * <p>
 * - 所属层级：后端业务服务层（service/）。
 * - 【作用与原理】
 *   专门封装对下游 {@code sp_svc_resume}（8081）和 {@code sp_svc_visitor}（8082）的<b>幂等只读 GET</b> 查询，
 *   并在每个查询方法上标注 Spring Framework 7 原生 {@code @Retryable} 注解。
 *   当下游服务刚启动出现冷启动延迟或发生短暂网络波动时，代理会自动按指数退避策略重试，避免后台页面偶发报错或误显示离线。
 * - 【依赖来源】
 *   <ul>
 *     <li>{@code resumeAdminClient} 与 {@code visitorAdminClient} 均由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminHttpClientConfig} 创建动态代理 Bean 并通过构造器注入；</li>
 *     <li>本服务方法上的 {@code @Retryable} 由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminResilienceConfig} 上的 {@code @EnableResilientMethods} 激活；</li>
 *     <li>本服务实例会被 {@code AdminDashboardController}、{@code ResumeAdminController} 和 {@code VisitorAdminController} 注入使用。</li>
 *   </ul>
 * - 【规则级别】[架构取舍] 分布式幂等性原则：只读 GET 请求执行多次不会改变下游数据状态，因此适合自动重试；
 *   新建项目（POST）等非幂等写操作绝不放在这里重试，由控制器直接调用客户端，避免上游实际已保存但响应超时时被重试出重复记录。
 * - 【避坑提醒】
 *   Spring 7 原生 {@code @Retryable(maxRetries = 2, ...)} 表示「首次调用失败后再额外重试 2 次（总共最多执行 3 次）」，
 *   配置 {@code jitter} 随机抖动可以防止多个请求在同一毫秒同时重试引发重试风暴。
 */
// 【注解】@Service（来自 Spring Framework）：把本服务注册为业务层单例 Bean，这样 Spring 才能为它生成代理对象以拦截执行 @Retryable 的重试逻辑。
@Service
// 【注解】@RequiredArgsConstructor（来自 Lombok）：在编译期自动生成包含全部 final 字段的构造器，供 Spring 容器完成不可变构造器注入。
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeAdminClient resumeAdminClient;
    private final VisitorAdminClient visitorAdminClient;

    // =========================================================================
    // 【分区】一、下游简历服务（sp_svc_resume）只读重试查询
    // =========================================================================

    /**
     * 【作用与原理】带指数退避重试地拉取简历服务聚合包（包含个人档案、项目列表、技能与工作经历）。
     * 【调用链路】{@code AdminDashboardController#dashboard} -> 本方法（失败自动重试）-> {@code ResumeAdminClient#getBundle} -> {@code GET /api/v1/resume/bundle}。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：首次调用抛异常后最多再重试 2 次，初始等待 100ms、按 2.0 倍递增并附加 20ms 随机抖动。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<ResumeBundleDto> fetchResumeBundle() {
        return resumeAdminClient.getBundle();
    }

    /**
     * 【作用与原理】带自动重试地拉取全部作品集项目列表。
     * 【调用链路】{@code ResumeAdminController#listProjects} -> 本方法 -> {@code ResumeAdminClient#listProjects}；
     * 并在 {@code AdminVendorSecurityTest#shouldRetryTransientReadFailureViaSpring7Retryable} 中验证了首调抛异常后自动重试恢复的行为。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：针对作品集列表只读查询配置最多 2 次额外重试（初始延迟 50ms、2.0 倍退避、10ms 随机抖动）。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public ApiResponse<List<ProjectDto>> fetchProjects() {
        return resumeAdminClient.listProjects();
    }

    // =========================================================================
    // 【分区】二、下游访客服务（sp_svc_visitor）只读重试查询
    // =========================================================================

    /**
     * 【作用与原理】带自动重试地拉取包含待审核与已公开记录在内的全部访客留言和面试邀约。
     * 【调用链路】{@code AdminDashboardController#dashboard} 与 {@code VisitorAdminController#listVisitors} -> 本方法 -> {@code VisitorAdminClient#listAllMessages}。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：抵御 sp_svc_visitor 短暂网络波动或冷启动延迟，最多重试 2 次（初始延迟 100ms、2.0 倍退避、20ms 抖动）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<VisitorMessageDto>> fetchAllMessages() {
        return visitorAdminClient.listAllMessages();
    }

    /**
     * 【作用与原理】带自动重试地拉取全部作品的累计点赞与浏览统计数据，供仪表盘总览卡片汇总显示。
     * 【调用链路】{@code AdminDashboardController#dashboard} -> 本方法 -> {@code VisitorAdminClient#listStats}。
     */
    // 【注解】@Retryable（来自 Spring Framework 7）：当只读统计汇总接口偶发失败时，按指数退避策略最多自动再试 2 次，降低仪表盘数据偶发空白的概率。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<ProjectLikeStatsDto>> fetchProjectStats() {
        return visitorAdminClient.listStats();
    }
}
