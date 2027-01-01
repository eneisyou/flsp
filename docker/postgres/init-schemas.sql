-- =============================================================================
-- 【文件定位】PostgreSQL 17 业务域命名空间（Schema）初始化脚本（docker/postgres/init-schemas.sql）
-- -----------------------------------------------------------------------------
-- - 所属层级：仓库 docker/postgres/ 目录 -> 跨环境数据库首次建库初始化脚本（绝对不可删除）。
-- - 【作用与原理】
--   本仓库采用日本 SIer 主流模块化单体「单数据库实例 + 按业务域分 Schema 隔离」架构：
--   全部业务表共享同一台 PostgreSQL 17 实例，但强制拆到各自独立的 Schema 中，且严禁跨 Schema 直接 JOIN。
--   Liquibase 启动时负责在对应 Schema 内建表，但 PostgreSQL 要求目标 Schema 必须先存在，因此本脚本先建好 3 个 Schema。
-- - 【多对多关联文件】
--   * 本地预览与 SIT 真容器 E2E 自动挂载方：
--     - docker-compose.yml（只读挂载到 /docker-entrypoint-initdb.d/01-init-schemas.sql，首次初始化空库时自动执行）
--     - .github/workflows/sit.yml（直接复用 docker-compose.yml 拉起 PG 17 进行真容器 E2E）
--   * 生产云托管 PostgreSQL 首次建库手动执行（见 infra/gcp/network_and_data.tf 与 infra/aliyun/network_and_data.tf 注释说明）：
--     - psql "<云托管 PostgreSQL 连接串>" -f docker/postgres/init-schemas.sql
--   * 在这 3 个 Schema 中建表和读写的后端模块：
--     - resume  Schema：spring/svc_resume_mybatis/src/main/resources/db/changelog/resume/ 与 spring/svc_resume_jpa/src/main/resources/db/changelog/resume/
--     - visitor Schema：spring/svc_visitor_mybatis/src/main/resources/db/changelog/visitor/ 与 spring/svc_visitor_jpa/src/main/resources/db/changelog/visitor/
--     - twin    Schema：预留给 spring/svc_twin_vt 与 spring/svc_twin_r4j 未来扩展 pgvector 向量检索表或对话审计表
-- - 【规则级别】《架构取舍》 单库分 Schema 隔离既避免单体进程维护多套连接池的开销，又保证未来按域拆库时零表名冲突。
-- =============================================================================

-- 作用：创建简历与作品集业务域专属 Schema（存放 t_profile、t_experience、t_project、t_skill 四张表）。
-- 语法说明：IF NOT EXISTS 保证脚本幂等——即使在已有 Schema 的数据库上重复执行，也不会报错中断。
CREATE SCHEMA IF NOT EXISTS resume;

-- 作用：创建访客互动业务域专属 Schema（存放 t_visitor_message、t_project_stats、t_visitor_audit_log 三张表）。
CREATE SCHEMA IF NOT EXISTS visitor;

-- 作用：创建 AI 数字分身业务域预留 Schema（当前会话存托管 Redis，预留此命名空间供后续持久化知识向量或审计数据）。
CREATE SCHEMA IF NOT EXISTS twin;
