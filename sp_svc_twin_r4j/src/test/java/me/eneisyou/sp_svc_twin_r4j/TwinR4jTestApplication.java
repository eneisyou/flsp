package me.eneisyou.sp_svc_twin_r4j;

// 导入 Spring Boot 组合启动注解，为本业务域库的独立测试提供自动装配与组件扫描根
import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】Resilience4j 版数字分身模块测试专用启动引导类（sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jTestApplication.java）
///
/// - 所属层级：后端 AI 数字分身域（Resilience4j 路线）-> 测试引导层（`src/test/java`，绝不打入生产 JAR）。
/// - 【作用与原理】
///   `sp_svc_twin_r4j` 是纯 `java-library` 业务域实现库，`src/main/java` 下不包含 `@SpringBootApplication` 启动类
///   （生产环境统一由总装入口 `sp_app_flsp_jpa/src/main/java/me/eneisyou/sp_app_flsp_jpa/FlspJpaApplication.java` 静态装入并启动）。
///   在 `src/test/java` 根包下提供本空壳启动类后，`@SpringBootTest` 可自动发现它，脱离总装单体独立拉起测试容器运行 Resilience4j 代理测试与 Redis 真容器测试。
/// - 【多对多关联文件】
///   * 复用本启动类的测试类：
///     - `sp_svc_twin_r4j/src/test/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jResilienceIntegrationTest.java`（同源码集 `src/test`）
///     - `sp_svc_twin_r4j/src/integrationTest/java/me/eneisyou/sp_svc_twin_r4j/TwinR4jRedisIntegrationTest.java`（经 `me.eneisyou.sit-test` 继承 `testSourceSetOutput` 复用本类）
///   * 自动扫描加载的本模块组件：`controller/TwinController.java`、`service/TwinChatService.java`、`service/TwinKnowledgeService.java`、`manager/TwinSessionManager.java`、`ai/TwinResumeAiTools.java`
///   * 配套基础配置文件：`sp_svc_twin_r4j/src/test/resources/application.yaml`
// 【注解】@SpringBootApplication（来自 Spring Boot）：
//   作用与效果：组合注解（等价于 @SpringBootConfiguration + @EnableAutoConfiguration + @ComponentScan），
//   自动扫描 me.eneisyou.sp_svc_twin_r4j 包及子包并激活 Spring Boot 4、Resilience4j 四件套与 sp_lib_config 自动装配。
//   等效说明：与拆写上述 3 个基础注解完全等效。
@SpringBootApplication
public class TwinR4jTestApplication {
    // 无需 main() 方法：仅作为 @SpringBootTest 自动向上检索配置根时的标记类
}
