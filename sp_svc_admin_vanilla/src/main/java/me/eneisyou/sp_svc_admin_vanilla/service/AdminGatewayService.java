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
 * 【L1 文件定位】后台下游读取网关服务（Spring Framework 7 原生 {@code @Retryable} 容错封装）
 * <p>
 * - 职责：集中代理管理后台对 {@code sp_svc_resume} 与 {@code sp_svc_visitor} 的<b>幂等只读 GET</b> 查询，
 *   并在遇到下游短时网络抖动或冷启动超时时自动按指数退避策略重试。
 * - 幂等设计原则：仅对只读 GET 查询叠加自动重试，绝不对非幂等 POST 新增操作盲目重试，防止重复写入脏数据。
 * - 上下游联动：由 {@link me.eneisyou.sp_svc_admin_vanilla.config.AdminResilienceConfig} 的 {@code @EnableResilientMethods} 激活，
 *   并由 {@code AdminVanillaSecurityTest} 进行端到端首调失败自动重试验证。
 */
// 【注解】@Service：将本读取网关注册为 Spring 业务层单例 Bean，这样容器才能给它套上代理对象，在查询失败时自动执行 Spring 7 原生 @Retryable 退避重试逻辑。
@Service
// 【注解】@RequiredArgsConstructor：Lombok 自动生成包含所有 final 依赖的构造器完成不可变注入。
@RequiredArgsConstructor
public class AdminGatewayService {

    private final ResumeAdminClient resumeAdminClient;
    private final VisitorAdminClient visitorAdminClient;

    /**
     * 【作用】带 Spring 7 原生自动重试的简历聚合包拉取（1 次首次执行 + 最多 2 次指数退避重试）。
     */
    // 【注解】@Retryable：Spring 7 原生零外部依赖重试注解，首次异常后最多再重试 2 次（初始延迟 100ms、2 倍增长、20ms 随机抖动）。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<ResumeBundleDto> fetchResumeBundle() {
        return resumeAdminClient.getBundle();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的项目列表拉取（验证用例见 {@code AdminVanillaSecurityTest}）。
     */
    // 【注解】@Retryable：为作品集只读查询配置最多 2 次额外重试（初始退避 50ms、2 倍增长、10ms 随机抖动）。
    @Retryable(maxRetries = 2, delay = 50, multiplier = 2.0, jitter = 10)
    public ApiResponse<List<ProjectDto>> fetchProjects() {
        return resumeAdminClient.listProjects();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的全量访客留言拉取。
     */
    // 【注解】@Retryable：对抗 sp_svc_visitor 短暂抖动或冷启动延迟，最多额外重试 2 次。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<VisitorMessageDto>> fetchAllMessages() {
        return visitorAdminClient.listAllMessages();
    }

    /**
     * 【作用】带 Spring 7 原生自动重试的项目点赞与浏览统计拉取。
     */
    // 【注解】@Retryable：告诉 Spring 7 重试拦截器在拉取点赞统计汇总数据偶发失败时，按指数退避策略自动再重试最多 2 次，降低页面统计偶发归零的概率。
    @Retryable(maxRetries = 2, delay = 100, multiplier = 2.0, jitter = 20)
    public ApiResponse<List<ProjectLikeStatsDto>> fetchProjectStats() {
        return visitorAdminClient.listStats();
    }
}
