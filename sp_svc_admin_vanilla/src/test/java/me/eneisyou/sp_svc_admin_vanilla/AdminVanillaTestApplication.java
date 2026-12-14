// 声明当前测试引导类所属的根包路径，位于 sp_svc_admin_vanilla 业务模块包根下
package me.eneisyou.sp_svc_admin_vanilla;

// 导入 @SpringBootApplication 组合注解，用于为本模块独立测试提供 Spring Boot 自动装配与组件扫描入口
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】`sp_svc_admin_vanilla` 独立测试引导类（`sp_svc_admin_vanilla/src/test/java/me/eneisyou/sp_svc_admin_vanilla/AdminVanillaTestApplication.java`）
///
/// - 所属层级：模块独立自动化测试引导层（仅位于 `src/test/java`，不会被打包进生产 JAR 或 `sp-app-flsp-jpa` 镜像）。
/// - 【作用与原理】
///   在模块化单体架构下，`sp_svc_admin_vanilla` 是 `java-library` 业务实现库，本身不包含 `main` 启动类，
///   正式生产启动入口统一收口在 `sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java`；
///   而在本模块单独执行 `./gradlew :sp_svc_admin_vanilla:test` 或 `:integrationTest` 时，
///   `@SpringBootTest` 需要找到一个 `@SpringBootConfiguration` 引导类，因此本类专门为安全测试
///   `AdminVanillaSecurityTest` 与 Playwright 集成测试 `AdminVanillaPlaywrightIT` 提供测试期扫描根路径。
/// - 【依赖来源】
///   - `me.eneisyou.sp_svc_admin_vanilla`：扫描加载本模块全部 `config/`、`controller/`、`service/` 组件；
///   - `me.eneisyou.sp_lib_config`：扫描加载公共配置库中的自动装配基座与异常处理器，复现真实单体装配环境。
// 【注解】@SpringBootApplication(scanBasePackages = ...)（来自 Spring Boot）：
//   - 实际效果：等价于组合标注 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan，
//     并显式指定扫描本模块与公共基座 sp_lib_config 两个根包，让 @SpringBootTest 启动完整测试容器。
//   - 等效写法：分别手写 @SpringBootConfiguration、@EnableAutoConfiguration 与 @ComponentScan({"me.eneisyou.sp_svc_admin_vanilla", "me.eneisyou.sp_lib_config"})。
//   - 选择原因：复合注解一行写完且与生产总装入口 sp_app_flsp_jpa/.../FlspJpaApplication.java 风格保持一致。
@SpringBootApplication(scanBasePackages = {"me.eneisyou.sp_svc_admin_vanilla", "me.eneisyou.sp_lib_config"})
public class AdminVanillaTestApplication {
    // 仅作为 @SpringBootTest 自动向上查找的配置引导类，无需编写 main 方法
}
