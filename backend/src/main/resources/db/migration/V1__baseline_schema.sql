-- Esquema base administrado por LegacyCatalogSeed.
-- Esta migración crea el marcador versionado para que futuras modificaciones
-- de tablas y datos se apliquen de forma incremental mediante Flyway.
CREATE TABLE IF NOT EXISTS flyway_app_schema_marker (
    id INT PRIMARY KEY,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
INSERT INTO flyway_app_schema_marker (id) VALUES (1)
    ON DUPLICATE KEY UPDATE id = id;
