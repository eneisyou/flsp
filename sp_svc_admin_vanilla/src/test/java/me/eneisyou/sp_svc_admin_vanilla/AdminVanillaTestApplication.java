package me.eneisyou.sp_svc_admin_vanilla;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/// 【文件定位】`sp_svc_admin_vanilla` 独立测试引导类（sp_svc_admin_vanilla/src/test/.../AdminVanillaTestApplication.java）
///
/// - 所属层级：模块独立自动化测试引导层（仅位于 `src/test/java`，不打包进生产 JAR）。
/// - 【作用与原理】
///   在模块化单体架构下，正式启动入口收口至总装模块 `sp_app_flsp`；本引导类仅在模块级 `test` 与 `integrationTest`
///   运行期提供 `@SpringBootApplication` 扫描根路径，让纯原生 SSR 安全切片测试与 Playwright 浏览器验收继续独立运行。
@SpringBootApplication(scanBasePackages = {"me.eneisyou.sp_svc_admin_vanilla", "me.eneisyou.sp_lib_config"})
public class AdminVanillaTestApplication {
}
