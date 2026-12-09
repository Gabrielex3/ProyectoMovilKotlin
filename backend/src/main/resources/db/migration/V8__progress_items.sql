CREATE TABLE IF NOT EXISTS progreso_elementos (
    estudiante_id BIGINT NOT NULL,
    contenido_id VARCHAR(40) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    elemento_id VARCHAR(255) NOT NULL,
    actualizado TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (estudiante_id, contenido_id, tipo, elemento_id),
    FOREIGN KEY (estudiante_id) REFERENCES users(id),
    FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
);
