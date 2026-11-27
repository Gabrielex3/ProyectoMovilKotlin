CREATE TABLE IF NOT EXISTS progreso_estudiantes (
    estudiante_id BIGINT NOT NULL,
    contenido_id VARCHAR(40) NOT NULL,
    porcentaje INT NOT NULL DEFAULT 0,
    actualizado TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (estudiante_id, contenido_id),
    FOREIGN KEY (estudiante_id) REFERENCES users(id),
    FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
);
