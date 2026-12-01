# ==============================================================================
# 【L1 文件定位】自定义多阶段 GraalVM Native Image Dockerfile（对照教学方案 B）
# ------------------------------------------------------------------------------
# - 职责：演示如何不依赖 Spring Boot Buildpacks，而是通过标准 Docker 多阶段构建
#   （Multi-Stage Build）手动将任意 `sp_svc_*` 微服务编译为极简 Distroless 原生镜像。
# - 对照关系：
#   * 方案 A（自动化）：根 build.gradle.kts 中的 `bootBuildImage`（Cloud Native Buildpacks），
#     零 Dockerfile、自动管理安全补丁与分层缓存，为本仓库 CI/CD 默认方案；
#   * 方案 B（精细手控）：本文件，适合需要自定义系统库（如字体、glibc 参数、内部私服证书）
#     或企业自建 Docker 构建集群的场景。
# - 构建示例（在仓库根目录执行，通过 --build-arg SERVICE 复用同一份 Dockerfile）：
#   docker build -f docker/native.Dockerfile --build-arg SERVICE=sp_svc_resume \
#     -t ghcr.io/eneisyou/sp-svc-resume:native .
# ==============================================================================

# ------------------------------------------------------------------------------
# 阶段 1（builder）：包含 GraalVM JDK 25 的编译环境（仅用于编译，不进入最终产物）
# ------------------------------------------------------------------------------
FROM ghcr.io/graalvm/native-image-community:25 AS builder

# 【作用】通过构建参数指定要编译的微服务模块名（支持 4 个 sp_svc_* 共享同一 Dockerfile）
# 【性质】[Docker 最佳实践] 参数化单模板避免为每个微服务复制 4 份雷同 Dockerfile
ARG SERVICE=sp_svc_resume

WORKDIR /workspace

# 【作用】先复制 Gradle Wrapper 与依赖声明文件，充分利用 Docker 层缓存（Layer Cache）
# 【原理】只要 libs.versions.toml 与 build.gradle.kts 没变，依赖下载层就能直接命中缓存
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle

# 【作用】复制公共基座与全部微服务源码（多模块工程需同时可见 ja_lib_common 与 sp_lib_config）
COPY ja_lib_common ./ja_lib_common
COPY sp_lib_config ./sp_lib_config
COPY sp_svc_resume ./sp_svc_resume
COPY sp_svc_visitor ./sp_svc_visitor
COPY sp_svc_twin ./sp_svc_twin
COPY sp_svc_admin ./sp_svc_admin

# 【作用】执行 Spring Boot 4 AOT 预处理 + GraalVM nativeCompile，产出独立原生二进制文件
# 【联动】编译期会自动扫描 sp_lib_config 中的 SpLibConfigRuntimeHints，把 Liquibase YAML
#         与 Thymeleaf 模板打包进二进制资源表，防止原生运行期找不到文件。
# 【性质】[性能取舍] 跳过单元测试（CI 前置阶段已跑完），专注原生二进制编译
RUN chmod +x ./gradlew \
    && ./gradlew :${SERVICE}:nativeCompile -x test --no-daemon \
    && cp ${SERVICE}/build/native/nativeCompile/${SERVICE} /workspace/app-native

# ------------------------------------------------------------------------------
# 阶段 2（runtime）：Google Distroless 极简运行时镜像（最终产物仅 ~80-120MB）
# 【原理】彻底剥离 JDK、Gradle、源码、甚至连 bash/sh 与包管理器都没有：
#   1) 攻击面极小（容器被入侵后无 Shell 可执行横向渗透）；
#   2) 冷启动耗时仅几十毫秒，完美适配 GCP Cloud Run / 阿里云 FC 的按量缩容到零。
# ------------------------------------------------------------------------------
FROM gcr.io/distroless/base-debian12:nonroot

WORKDIR /app

# 【作用】仅从 builder 阶段拷贝最终编译好的单一可执行二进制文件，丢弃上 GB 的编译环境
COPY --from=builder /workspace/app-native /app/app-native

# 【性质】[安全规范] 使用 Distroless 内置非 root 用户（UID 65532），防止容器逃逸提权
USER nonroot:nonroot

# 【联动】与各服务 application.yaml 中的 `server.port: ${PORT:808x}` 配合，云平台自动注入 PORT
ENV PORT=8080
EXPOSE 8080

# 【作用】使用 exec 数组形式启动（让原生进程直接作为 PID 1 接收 SIGTERM，配合
#         `server.shutdown: graceful` 实现零丢包优雅停机）
# 【性质】[Serverless/K8s 强制规范]
ENTRYPOINT ["/app/app-native"]
