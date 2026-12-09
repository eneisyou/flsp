// ==============================================================================
// 【文件定位】本地 PlantUML 渲染服务器启停脚本（gradle/plantuml.gradle.kts）
// ------------------------------------------------------------------------------
// - 所属层级：仓库根目录 -> Gradle 辅助文档工具脚本（通过根 build.gradle.kts 的 `apply(from = ...)` 挂载）。
// - 【作用与原理】
//   提供一个零第三方 Gradle 插件依赖、仅调用本机 Docker CLI 的文档辅助任务组（`group = "documentation"`），
//   用于在本地 18080 端口一键启停官方 Jetty 版 PlantUML 渲染服务器，供 VS Code PlantUML 插件实时预览：
//   1. `doc/design/*.md` 中内嵌的 ```plantuml 代码块；
//   2. `doc/design/uml/*.puml` 中的跨文档全仓共享全景图；
//   3. Java / Dart / Terraform 等源码普通块注释（`/* @startuml ... @enduml */`，无行前缀）里的核心机制图。
// - 【规则级别】[工程规范] 本脚本仅挂在根项目上（不可放入 `subprojects {}`），确保 10 个后端子模块不重复注册。
// - 【调用链路】
//   * 由根目录 `build.gradle.kts` 末尾通过 `apply(from = "gradle/plantuml.gradle.kts")` 加载；
//   * 终端命令：`./gradlew startPlantumlServer`（启动） / `./gradlew stopPlantumlServer`（停止清理）。
// ==============================================================================

// ------------------------------------------------------------------------------
// 停止并移除本地运行的 PlantUML 渲染服务器容器。
//
// 使用方式：
//   ./gradlew stopPlantumlServer
//
// 说明：
//   1. 该任务会被 `startPlantumlServer` 自动前置调用，用于清理残留的同名旧容器。
//   2. 即使当前没有正在运行的容器，任务也会静默忽略错误并正常结束，不会导致构建失败。
// ------------------------------------------------------------------------------
tasks.register<Exec>("stopPlantumlServer") { // 注册一个名为 stopPlantumlServer 的命令行执行（Exec）类型任务
    group = "documentation" // 将任务归类到 Gradle 的 documentation（文档）分组中，便于在 IDE 任务面板查找
    description = "停止并删除本地的 plantuml-server Docker 容器" // 设置任务描述，运行 ./gradlew tasks 时会展示该说明
    isIgnoreExitValue = true // 忽略命令非零退出码（容器不存在时 docker rm 会返回错误，开启此项可防止构建报错中断）
    commandLine( // 配置要在系统终端中执行的完整命令及参数列表
        "docker", // 调用本机的 Docker CLI 可执行程序
        "rm", // 执行删除容器的子命令
        "-f", // 强制（force）停止并删除正在运行中的容器，无需提前手动执行 docker stop
        "plantuml-server" // 指定要删除的目标容器名称
    ) // 结束 commandLine 参数列表
} // 结束 stopPlantumlServer 任务配置块

// ------------------------------------------------------------------------------
// 在后台启动基于 Eclipse Jetty 的本地 PlantUML 渲染服务器。
//
// 使用方式：
//   ./gradlew startPlantumlServer
//
// 前置条件：
//   本机需已安装并启动 Docker Desktop（或 Colima / OrbStack / Docker Engine）。
//
// 启动后访问地址：
//   - 浏览器调试页：http://localhost:18080
//   - VS Code 配置："plantuml.server": "http://localhost:18080"
// ------------------------------------------------------------------------------
tasks.register<Exec>("startPlantumlServer") { // 注册一个名为 startPlantumlServer 的命令行执行（Exec）类型任务
    group = "documentation" // 将任务归类到 Gradle 的 documentation（文档）分组中，便于在 IDE 任务面板查找
    description = "在后台启动本地 plantuml-server (Jetty) 容器，监听端口 18080" // 设置任务描述信息
    dependsOn("stopPlantumlServer") // 声明任务依赖：启动前先执行 stopPlantumlServer 清理旧容器，防止容器重名冲突
    commandLine( // 配置启动 Docker 容器的完整命令及参数列表
        "docker", // 调用本机的 Docker CLI 可执行程序
        "run", // 执行创建并运行新容器的子命令
        "-d", // 以分离模式（detached）在后台运行容器，执行完立即释放当前终端窗口
        "--name", // 指定后续参数作为该容器的自定义名称
        "plantuml-server", // 直接指定容器名称，方便后续通过名称管理或停止
        "-p", // 指定后续参数作为宿主机与容器之间的端口映射规则
        "18080:8080", // 将宿主机 18080 端口（避开常见 Web 服务及系统临时端口区间）映射到容器内部的 8080 端口
        "plantuml/plantuml-server:jetty" // 指定要拉取并运行的官方 Jetty 版 PlantUML 服务端镜像
    ) // 结束 commandLine 参数列表
} // 结束 startPlantumlServer 任务配置块
