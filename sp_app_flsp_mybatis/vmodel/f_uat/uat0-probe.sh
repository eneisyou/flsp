#!/usr/bin/env bash
# ==============================================================================
# 【文件定位】MyBatis 静态单体只读 UAT-0 探活脚本（sp_app_flsp_mybatis/vmodel/f_uat/uat0-probe.sh）
# ------------------------------------------------------------------------------
# - 所属层级：V 字模型第 6 阶段（UAT 验收与运用测试）-> GCP Cloud Run / 本地 MyBatis 单体只读探针。
# - 【作用与原理】
#   与 `.github/workflows/uat.yml` 中 `deploy-backend-gcp` 阶段的 UAT-0 探活逻辑保持完全一致：
#   1. 严格只读：仅发送 GET 请求检查健康探针与公开简历聚合接口，绝不向生产数据库写入任何测试脏数据；
#   2. 轮询重试：在服务刚完成滚动更新或冷启动期间，按指定间隔重试，避免瞬时未就绪造成误报失败；
#   3. 双重校验：必须同时满足 `/actuator/health` 含 `"status":"UP"` 且 `/api/v1/resume/bundle` 返回 HTTP 200
#      并且响应体为有效业务 JSON（包含 `"code":200` 或 `"projects"` 字段）。
# - 【调用链路】
#   * 本地容器演练：`./sp_app_flsp_mybatis/vmodel/f_uat/uat0-probe.sh http://127.0.0.1:8080`
#   * 线上只读巡检：`UAT_BASE_URL=https://api.eneisyou.me ./sp_app_flsp_mybatis/vmodel/f_uat/uat0-probe.sh`
#   * 对称 CI 逻辑：`.github/workflows/uat.yml` -> `deploy-backend-gcp` 步骤。
# - 【规则级别】《工程规范》 UAT/OT 运维脚本严禁包含任何 POST/PUT/PATCH/DELETE 写操作。
# ==============================================================================

# 开启 Bash 严格模式：
# -e：任意命令返回非零状态码时立即退出脚本，防止错误被后续命令掩盖；
# -u：引用未定义变量时立即报错退出，避免拼写错误把 URL 拼接成空路径；
# -o pipefail：管道中任意一段命令失败时，整个管道都判定为失败。
set -euo pipefail

# 读取目标服务基础地址：优先取第 1 个命令行位置参数，其次取环境变量 UAT_BASE_URL，都未传时默认探测本地 8080 端口。
RAW_BASE_URL="${1:-${UAT_BASE_URL:-http://127.0.0.1:8080}}"
# 去掉地址末尾可能多余的斜杠（/），确保后面拼接 /actuator/health 时不会出现双斜杠 //。
BASE_URL="${RAW_BASE_URL%/}"
# 最大轮询重试次数：默认 12 次（配合默认 5 秒间隔，总计最多等待 60 秒，与 uat.yml 一致）。
MAX_ATTEMPTS="${UAT_MAX_ATTEMPTS:-12}"
# 每次失败后等待再次探测的秒数：默认 5 秒，降低刚启动时的无效请求频率。
INTERVAL_SECONDS="${UAT_INTERVAL_SECONDS:-5}"
# 单次 curl 请求的超时上限（秒）：默认 10 秒，避免网络挂起导致脚本无限等待。
CURL_TIMEOUT_SECONDS="${UAT_TIMEOUT_SECONDS:-10}"

# 定义用于临时保存简历接口响应体的文件，方便校验 HTTP 状态码后继续核验 JSON 内容。
BODY_FILE="$(mktemp -t flsp-mybatis-uat0.XXXXXX)"
# 注册退出钩子：无论脚本正常通过还是异常失败退出，都自动删除临时响应体文件，避免在 /tmp 留下垃圾文件。
trap 'rm -f "${BODY_FILE}"' EXIT

# 打印本次 UAT-0 探活的目标地址与重试参数，方便在终端或 CI 日志中快速核对配置。
echo "[UAT-0][sp-app-flsp-mybatis] 开始只读探活：base=${BASE_URL}, max_attempts=${MAX_ATTEMPTS}, interval=${INTERVAL_SECONDS}s"

# 使用循环按顺序执行最多 MAX_ATTEMPTS 次只读健康检查与业务只读接口校验。
for attempt in $(seq 1 "${MAX_ATTEMPTS}"); do
  # 请求 Spring Boot Actuator 健康探针（仅包含数据库与 Redis 等组件汇总状态）；失败时置空而不立刻中断循环，交由下方判断重试。
  HEALTH_BODY="$(curl -fsS --max-time "${CURL_TIMEOUT_SECONDS}" "${BASE_URL}/actuator/health" 2>/dev/null || true)"
  # 请求公开只读简历聚合接口，将响应体写入临时文件，并仅把 HTTP 数字状态码捕获到变量 BUNDLE_CODE 中。
  BUNDLE_CODE="$(curl -sS --max-time "${CURL_TIMEOUT_SECONDS}" -o "${BODY_FILE}" -w "%{http_code}" "${BASE_URL}/api/v1/resume/bundle" 2>/dev/null || echo "000")"

  # 检查健康探针 JSON 是否明确包含 "status":"UP"，确认进程本身、PostgreSQL 连接池与 Redis（若启用）均处于健康状态。
  HEALTH_OK="false"
  if echo "${HEALTH_BODY}" | grep -q '"status":"UP"'; then
    HEALTH_OK="true"
  fi

  # 检查简历聚合接口响应体是否为有效成功响应（包含 ApiResponse 标准码 "code":200 或项目列表字段 "projects"）。
  BUNDLE_JSON_OK="false"
  if [ "${BUNDLE_CODE}" = "200" ] && grep -Eq '"code":200|"projects"' "${BODY_FILE}"; then
    BUNDLE_JSON_OK="true"
  fi

  # 仅当健康探针 UP、业务接口 HTTP 200 且 JSON 内容有效三项同时满足时，才判定 UAT-0 探活通过并以退出码 0 结束。
  if [ "${HEALTH_OK}" = "true" ] && [ "${BUNDLE_JSON_OK}" = "true" ]; then
    echo "[UAT-0][sp-app-flsp-mybatis] 探活通过（第 ${attempt}/${MAX_ATTEMPTS} 次）：/actuator/health=UP, /api/v1/resume/bundle=HTTP 200（JSON 校验通过）"
    exit 0
  fi

  # 若当前尝试尚未全部通过，打印本次观测到的真实状态，便于排查到底是进程未起还是数据库连接失败。
  echo "[UAT-0][sp-app-flsp-mybatis] 第 ${attempt}/${MAX_ATTEMPTS} 次未就绪：health_ok=${HEALTH_OK}, bundle_http=${BUNDLE_CODE}, bundle_json_ok=${BUNDLE_JSON_OK}"

  # 若尚未达到最大重试次数，则休眠指定间隔后再发起下一轮探测。
  if [ "${attempt}" -lt "${MAX_ATTEMPTS}" ]; then
    sleep "${INTERVAL_SECONDS}"
  fi
done

# 全部重试耗尽仍未通过时，向标准错误输出明确诊断提示和最后一次观测到的摘要内容，并返回退出码 1 阻断发布或验收。
echo "[UAT-0][sp-app-flsp-mybatis] 探活失败：已达最大重试次数（${MAX_ATTEMPTS} 次），请检查容器日志、托管数据库与 Redis 连通性。" >&2
echo "[UAT-0][sp-app-flsp-mybatis] 最后一次 /actuator/health 响应：${HEALTH_BODY:-<空>}" >&2
echo "[UAT-0][sp-app-flsp-mybatis] 最后一次 /api/v1/resume/bundle 状态码：${BUNDLE_CODE:-000}" >&2
exit 1
