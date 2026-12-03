-- =============================================================================
-- 【L1 文件定位】PostgreSQL 17 首次初始化 Schema 隔离脚本
-- -----------------------------------------------------------------------------
-- - 职责：在单个 PostgreSQL 实例内按微服务领域创建独立 Schema，避免多微服务表名冲突，
--   同时让每个微服务各自维护一套独立的 Liquibase DATABASECHANGELOG 迁移历史表。
-- - 上下游引用：
--   * 被 docker-compose.yml 挂载到 /docker-entrypoint-initdb.d/01-init-schemas.sql；
--   * `resume` Schema 由 sp_svc_resume_jpa 与 sp_svc_resume_mybatis 共享（两者使用完全一致的 Liquibase logicalFilePath）；
--   * `visitor` Schema 由 sp_svc_visitor_jpa 与 sp_svc_visitor_mybatis 共享（两者同样使用一致的 logicalFilePath）；
--   * `twin` Schema 预留给 sp_svc_twin_r4j / sp_svc_twin_vt 后续扩展持久化知识向量或会话审计表。
-- - 性质：[微服务数据隔离最佳实践] 生产中可按需拆分为独立物理实例，代码零修改（仅改 JDBC URL）。
-- =============================================================================

-- 【作用】幂等创建各服务独立命名空间（`IF NOT EXISTS` 确保重复执行不报错）
CREATE SCHEMA IF NOT EXISTS resume;
CREATE SCHEMA IF NOT EXISTS visitor;
CREATE SCHEMA IF NOT EXISTS twin;
