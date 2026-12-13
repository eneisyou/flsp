-- =============================================================================
-- 【文件定位】PostgreSQL 17 首次初始化命名空间（Schema）脚本（docker/postgres/init-schemas.sql）
-- -----------------------------------------------------------------------------
-- - 所属层级：仓库根目录 -> 本地数据库初始化脚本。
-- - 【作用与原理】
--   在同一个 PostgreSQL 数据库实例里，按业务领域建出 3 个独立的 Schema（命名空间），
--   防止不同微服务的表名互相冲突，同时让每组服务各自独立维护自己的 Liquibase 建表历史记录表（`DATABASECHANGELOG`）。
-- - 【调用链路】
--   * 被 `.github/workflows/cd.yaml`（Stage 2 单镜像冒烟与 Stage 3 全栈 E2E）以及根目录 `docker-compose.yaml` 只读挂载到 `/docker-entrypoint-initdb.d/01-init-schemas.sql`，首次建库时自动执行（CI/CD 强依赖文件，切勿误删）；
--   * `resume` Schema：由 `sp_svc_resume_jpa`（8081）和 `sp_svc_resume_mybatis`（8181）共享（两者的 Liquibase 变更集使用完全相同的 `logicalFilePath`）；
--   * `visitor` Schema：由 `sp_svc_visitor_jpa`（8082）和 `sp_svc_visitor_mybatis`（8182）共享（同样使用一致的 `logicalFilePath`）；
--   * `twin` Schema：预留给 `sp_svc_twin_r4j`（8083）和 `sp_svc_twin_vt`（8183）未来扩展向量知识库或审计表。
-- - 【规则级别】《架构取舍》 开发期单实例按 Schema 逻辑隔离、节省资源；生产环境需要物理隔离时只需修改各自 JDBC 连接地址，业务代码一行不用改。
-- =============================================================================

-- 【作用与原理】使用 `IF NOT EXISTS` 保证脚本即使被重复执行也不会报错。
CREATE SCHEMA IF NOT EXISTS resume;
CREATE SCHEMA IF NOT EXISTS visitor;
CREATE SCHEMA IF NOT EXISTS twin;
