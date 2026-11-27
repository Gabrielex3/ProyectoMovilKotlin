ALTER TABLE contenidos ADD COLUMN creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
CREATE INDEX idx_contenidos_creado_en ON contenidos (creado_en);
