-- A politica de separacao (FIFO/FEFO) foi removida do sistema.
-- Nunca edite uma migracao ja aplicada (V1): o Flyway valida o checksum.
-- Mudancas de schema sempre entram em um arquivo novo, como este.

ALTER TABLE products DROP COLUMN policy;

DROP INDEX IF EXISTS idx_lots_fefo;
ALTER INDEX IF EXISTS idx_lots_fifo RENAME TO idx_lots_available;
