# ==============================================================================
# 【文件定位】通用多阶段 GraalVM 原生容器镜像构建脚本（docker/native.Dockerfile）
# ------------------------------------------------------------------------------
# - 所属层级：仓库根目录 -> 容器构建方案 B（手工精细控制多阶段 Dockerfile）。
# - 【作用与原理】
#   全部 8 个后端微服务共用这一份参数化 Dockerfile：第 1 阶段使用带 GraalVM JDK 25 的编译容器镜像，
#   把指定微服务提前编译成独立的机器码可执行文件；第 2 阶段只把这个可执行文件拷贝进极简的
#   Google Distroless 运行容器镜像，彻底扔掉庞大的 JDK 和源码，最终成品体积仅约 80~120MB，冷启动几十毫秒。
# - 【对比学习】
#   * 方案 A（全自动推荐）：根目录 `build.gradle.kts` 里配置的 `bootBuildImage`（Cloud Native Buildpacks），
#     不用手写 Dockerfile，自动维护系统安全补丁与缓存层，是 `.github/workflows/cd.yaml` 的默认打包方式；
#   * 方案 B（手工可控）：本文件，适合需要往容器里额外安装字体、本地系统库或企业自签名证书的场景。
# - 【调用链路】在仓库根目录运行下面命令即可通过 `--build-arg SERVICE=...` 编译任意一个微服务：
#   docker build -f docker/native.Dockerfile --build-arg SERVICE=sp_svc_resume_jpa \
#     -t ghcr.io/eneisyou/sp-svc-resume-jpa:native .
# ==============================================================================

# ------------------------------------------------------------------------------
# 【分区】阶段 1（builder）：GraalVM JDK 25 编译阶段（所有构建工具只留在这一层，不进最终容器镜像）
# ------------------------------------------------------------------------------
FROM ghcr.io/graalvm/native-image-community:25 AS builder

# 【作用与原理】用构建参数 `SERVICE` 指定要打包哪一个微服务，8 个 `sp_svc_*` 共用这一份脚本，避免复制粘贴 8 份重复文件。
# 【规则级别】[工程规范] 参数化模板是 Monorepo 管理多微服务镜像的常见做法。
ARG SERVICE=sp_svc_resume_jpa

WORKDIR /workspace

# 【作用与原理】先只拷贝 Gradle 脚本和版本目录，充分利用 Docker 的分层缓存机制：
#   只要依赖清单没变，前面下载依赖的镜像层就能直接复用，无需每次改一行业务代码都重新下载所有 Jar 包。
COPY gradlew settings.gradle.kts build.gradle.kts lombok.config ./
COPY gradle ./gradle
COPY config ./config

# 【作用与原理】把公共库与全部 8 个后端微服务目录都拷贝进来，因为根目录 `settings.gradle.kts` 注册了全部 10 个后端子模块。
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

# 【作用与原理】执行 Spring Boot 4 AOT 预处理和 GraalVM `nativeCompile`，编译出独立的原生二进制文件。
# 【调用链路】编译期间会自动读取 `sp_lib_config/.../SpLibConfigRuntimeHints`，把 Liquibase YAML 脚本、
#   Thymeleaf HTML 模板以及 `static/` 里的前端静态文件一并打包进原生可执行程序的资源表中。
# 【规则级别】[架构取舍] 这里加上 `-x test` 跳过测试（测试已在前置 CI 流水线全量跑完），把时间集中在耗时的原生编译上。
RUN chmod +x ./gradlew \
    && ./gradlew :${SERVICE}:nativeCompile -x test --no-daemon \
    && cp ${SERVICE}/build/native/nativeCompile/${SERVICE} /workspace/app-native

# ------------------------------------------------------------------------------
# 【分区】阶段 2（runtime）：Google Distroless 极简运行容器镜像
# 【作用与原理】这个基础容器镜像里没有任何 JDK、Gradle、源码，甚至连 `bash`/`sh` 和 `apt` 都没有：
#   1. 安全性极高（即使程序被入侵，攻击者也找不到命令行 Shell 继续渗透）；
#   2. 体积小、冷启动只有几十毫秒，非常适合谷歌云 Cloud Run 和阿里云函数计算 FC 3.0（Custom Container）按流量缩容到零的场景。
# ------------------------------------------------------------------------------
FROM gcr.io/distroless/base-debian12:nonroot

WORKDIR /app

# 【作用与原理】只把第 1 阶段编译好的单个原生可执行文件拷贝过来，直接抛弃上 GB 的编译环境。
COPY --from=builder /workspace/app-native /app/app-native

# 【规则级别】[工程规范] 明确使用 Distroless 内置的非 root 普通用户（UID 65532）运行程序，降低容器提权风险。
USER nonroot:nonroot

# 【调用链路】各微服务的 `application.yaml` 都写了 `server.port: ${PORT:xxxx}`，云平台启动容器时会自动覆盖 `PORT` 环境变量。
ENV PORT=8080
EXPOSE 8080

# 【作用与原理】使用 JSON 数组写法（exec 形式）启动程序，让原生二进制直接作为 1 号进程接收系统的 `SIGTERM` 关机信号，
#   从而触发各微服务配置好的 `server.shutdown: graceful`（优雅停机，等正在处理的请求完成后再退出）。
# 【规则级别】[框架强制] 在 Kubernetes 与 Serverless 平台上，容器入口必须用数组形式，否则关机信号会被外层 Shell 吞掉。
ENTRYPOINT ["/app/app-native"]
