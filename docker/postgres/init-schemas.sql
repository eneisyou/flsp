-- =============================================================================
-- 【文件定位】PostgreSQL 17 首次初始化命名空间（Schema）脚本（docker/postgres/init-schemas.sql）
-- -----------------------------------------------------------------------------
-- - 所属层级：仓库根目录 -> 本地数据库初始化脚本。
-- - 【作用与原理】
--   在同一个 PostgreSQL 数据库实例里，按模块化单体业务边界建出 3 个独立的 Schema（命名空间），
--   防止不同业务模块的表名互相冲突，落实「单库多 Schema 逻辑隔离」的日本 SIer 模块化单体最佳实践。
-- - 【调用链路】
--   * 被 `.github/workflows/cd.yaml`（Stage 2 单容器冒烟与 Stage 3 全栈 E2E）以及根目录 `docker-compose.yaml` 只读挂载到 `/docker-entrypoint-initdb.d/01-init-schemas.sql`，首次建库时自动执行（CI/CD 强依赖文件，切勿误删）；
--   * `resume` Schema：归属简历域模块（`sp_svc_resume_mybatis` 与 `sp_svc_resume_jpa` 共用同一份 `logicalFilePath` 迁移清单）；
--   * `visitor` Schema：归属访客互动模块（`sp_svc_visitor_mybatis` 与 `sp_svc_visitor_jpa` 共用同一份 `logicalFilePath` 迁移清单）；
--   * `twin` Schema：预留给 AI 数字分身模块（`sp_svc_twin_vt` / `sp_svc_twin_r4j`）未来扩展 pgvector 向量知识库或审计表。
-- - 【规则级别】《架构取舍》 模块化单体阶段单库按 Schema 强隔离（各模块实体/SQL 均显式声明 Schema）；未来某业务域确需物理拆库时只需独立数据源，表结构零冲突。
-- =============================================================================

-- 【作用与原理】使用 `IF NOT EXISTS` 保证脚本即使被重复执行也不会报错。
CREATE SCHEMA IF NOT EXISTS resume;
CREATE SCHEMA IF NOT EXISTS visitor;
CREATE SCHEMA IF NOT EXISTS twin;
