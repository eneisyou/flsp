# ==============================================================================
# 【L1 文件定位】自定义多阶段 GraalVM Native Image Dockerfile（对照教学方案 B）
# ------------------------------------------------------------------------------
# - 职责：演示不依赖 Spring Boot Buildpacks，而是通过标准 Docker 多阶段构建
#   （Multi-Stage Build），手动把任意一个 `sp_svc_*` 微服务（共 8 个）编译为极简
#   Distroless 原生二进制镜像。
# - 对照关系：
#   * 方案 A（自动化）：根 build.gradle.kts 中的 `bootBuildImage`（Cloud Native Buildpacks），
#     不需要维护 Dockerfile，自动处理系统安全补丁与分层缓存，是 .github/workflows/cd.yaml 默认方案；
#   * 方案 B（精细手控）：本文件，适合需要自定义底层系统库、字体或企业私服证书的场景。
# - 构建示例（在仓库根目录执行，通过 --build-arg SERVICE 复用同一份 Dockerfile）：
#   docker build -f docker/native.Dockerfile --build-arg SERVICE=sp_svc_resume_jpa \
#     -t ghcr.io/eneisyou/sp-svc-resume-jpa:native .
# ==============================================================================

# ------------------------------------------------------------------------------
# 阶段 1（builder）：包含 GraalVM JDK 25 的编译环境（只用来编译，不会进入最终镜像）
# ------------------------------------------------------------------------------
FROM ghcr.io/graalvm/native-image-community:25 AS builder

# 【作用】通过构建参数指定要编译哪一个微服务模块（全部 8 个 sp_svc_* 共用这一份 Dockerfile）
# 【性质】[Docker 最佳实践] 用一个参数化模板替代 8 份几乎一模一样的 Dockerfile，减少重复维护
ARG SERVICE=sp_svc_resume_jpa

WORKDIR /workspace

# 【作用】先复制 Gradle Wrapper 与根依赖版本目录，充分利用 Docker 分层缓存（Layer Cache）
# 【原理】只要 libs.versions.toml 和根 build.gradle.kts 没改动，前面下载依赖的镜像层就能直接命中缓存
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle

# 【作用】复制公共基座与全部 8 个微服务源码（因为 settings.gradle.kts 注册了这 10 个平铺子模块）
COPY ja_lib_common ./ja_lib_common
COPY sp_lib_config ./sp_lib_config
COPY sp_svc_resume_jpa ./sp_svc_resume_jpa
COPY sp_svc_resume_mybatis ./sp_svc_resume_mybatis
COPY sp_svc_visitor_jpa ./sp_svc_visitor_jpa
COPY sp_svc_visitor_mybatis ./sp_svc_visitor_mybatis
COPY sp_svc_twin_r4j ./sp_svc_twin_r4j
COPY sp_svc_twin_vt ./sp_svc_twin_vt
COPY sp_svc_admin_vendor ./sp_svc_admin_vendor
COPY sp_svc_admin_vanilla ./sp_svc_admin_vanilla

# 【作用】执行 Spring Boot 4 AOT 预处理与 GraalVM nativeCompile，产出独立的可执行原生二进制文件
# 【联动】编译期会自动扫描 sp_lib_config 中的 SpLibConfigRuntimeHints，把 Liquibase YAML、
#         Thymeleaf 模板和 static/ 下的静态文件一起打包进原生资源表，防止上线后找不到文件。
# 【性质】[构建性能取舍] 跳过单元测试（因为前置 CI 已经全量跑过），专注耗时较长的原生编译
RUN chmod +x ./gradlew \
    && ./gradlew :${SERVICE}:nativeCompile -x test --no-daemon \
    && cp ${SERVICE}/build/native/nativeCompile/${SERVICE} /workspace/app-native

# ------------------------------------------------------------------------------
# 阶段 2（runtime）：Google Distroless 极简运行时镜像（最终体积通常仅 ~80-120MB）
# 【原理】彻底剥离 JDK、Gradle、源码、甚至连 bash/sh 和 apt 包管理器都没有：
#   1) 攻击面极小（即使容器被攻破也找不到 Shell 执行横向渗透）；
#   2) 冷启动耗时仅几十毫秒，完美适配 GCP Cloud Run 和阿里云 FC 的按量缩容到零特性。
# ------------------------------------------------------------------------------
FROM gcr.io/distroless/base-debian12:nonroot

WORKDIR /app

# 【作用】只从 builder 阶段把编好的单个可执行文件拷贝过来，直接丢弃上 GB 的编译环境
COPY --from=builder /workspace/app-native /app/app-native

# 【性质】[容器安全规范] 使用 Distroless 内置的非 root 低权限用户（UID 65532），防止容器逃逸提权
USER nonroot:nonroot

# 【联动】与各服务 application.yaml 中的 `server.port: ${PORT:xxxx}` 配合，云平台会在启动时自动注入 PORT
ENV PORT=8080
EXPOSE 8080

# 【作用】使用 exec 数组形式启动，让原生程序直接作为 PID 1 接收 SIGTERM 信号，
#         配合各服务的 `server.shutdown: graceful` 实现不丢请求的优雅停机
# 【性质】[Serverless / K8s 强制规范]
ENTRYPOINT ["/app/app-native"]
