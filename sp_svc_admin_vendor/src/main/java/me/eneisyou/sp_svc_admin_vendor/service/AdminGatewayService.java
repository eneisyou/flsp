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
 * 【L1 文件定位】后台下游读取网关服务（Spring Framework 7 原生 {@code @Retryable} 容错封装）
 * <p>
 * - 职责：统一代理对下游 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的<b>幂等只读 GET</b> 查询，
 *   在遇到下游冷启动或短暂网络抖动时自动指数退避重试，避免后台页面偶发白屏或误报离线。
 * - 分布式幂等性铁律：
 *   只读 GET 查询重复执行多次结果完全一致，因此适合自动重试；而新建项目等非幂等 POST 写操作绝不随意叠加自动重试，
 *   以防上游已入库但响应超时导致重复创建脏数据。
 * - Spring Framework 7 原生 {@code @Retryable} 关键特性：
 *   直接内置在核心框架中（由 {@link me.eneisyou.sp_svc_admin_vendor.config.AdminResilienceConfig} 的 {@code @EnableResilientMethods} 激活），
 *   其中 {@code maxRetries = 2} 表示「首次失败后再额外重试 2 次（总共最多执行 3 次）」，自带指数退避与随机抖动以防止重试风暴。
 */
// 【注解】@Service：将本读取网关注册为 Spring 业务层单例 Bean，这样容器才能给它套上代理对象，在查询方法失败时自动执行 @Retryable 的退避重试逻辑。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 自动生成包含全部 final 依赖字段的构造器，实现不可变构造器注入。
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeAdminClient resumeAdminClient;
    private final VisitorAdminClient visitorAdminClient;

    /**
     * 【作用】带 Spring 7 原生指数退避重试的简历聚合包查询，供控制台首页汇总档案、项目与技能数量。
     */
    // 【注解】@Retryable：Spring 7 原生声明式重试注解，首次调用抛异常后最多再重试 2 次（初始延迟 100ms、2 倍指数退避、20ms 随机抖动）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<ResumeBundleDto> fetchResumeBundle() {
        return resumeAdminClient.getBundle();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的作品集项目列表查询，由 {@code AdminVendorSecurityTest} 验证首调异常后的自动恢复行为。
     */
    // 【注解】@Retryable：针对项目列表幂等读取配置最多 2 次额外重试（初始延迟 50ms、2 倍递增、10ms 随机抖动）。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public ApiResponse<List<ProjectDto>> fetchProjects() {
        return resumeAdminClient.listProjects();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的全量访客留言查询（含待审核与已公开留言）。
     */
    // 【注解】@Retryable：对抗 sp_svc_visitor 短时网络抖动或 Serverless 冷启动延迟，最多重试 2 次。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<VisitorMessageDto>> fetchAllMessages() {
        return visitorAdminClient.listAllMessages();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的项目点赞与浏览统计查询。
     */
    // 【注解】@Retryable：告诉 Spring 7 重试拦截器在调用点赞统计只读汇总接口偶发失败时，按指数退避策略自动再试最多 2 次，降低仪表盘数据偶发丢失的概率。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<ProjectLikeStatsDto>> fetchProjectStats() {
        return visitorAdminClient.listStats();
    }
}
