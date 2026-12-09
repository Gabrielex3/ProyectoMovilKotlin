CREATE TABLE IF NOT EXISTS users (id BIGINT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(255) NOT NULL UNIQUE, password VARCHAR(255) NOT NULL, role VARCHAR(32) NOT NULL);
CREATE TABLE IF NOT EXISTS asignaturas (
              id VARCHAR(40) PRIMARY KEY, nombre VARCHAR(255) NOT NULL,
              subtitulo VARCHAR(255) NOT NULL, progreso INT NOT NULL, color BIGINT NOT NULL
            );
CREATE TABLE IF NOT EXISTS contenidos (
              id VARCHAR(40) PRIMARY KEY, asignatura_id VARCHAR(40) NOT NULL,
              docente_id BIGINT, numero_unidad INT NOT NULL, titulo VARCHAR(255) NOT NULL,
              descripcion TEXT NOT NULL, progreso INT NOT NULL,
              estado VARCHAR(32) NOT NULL, observaciones TEXT,
              recursos JSON NOT NULL, interactivos JSON NOT NULL, objetivos JSON NOT NULL,
              FOREIGN KEY (asignatura_id) REFERENCES asignaturas(id),
              FOREIGN KEY (docente_id) REFERENCES users(id)
            );
CREATE TABLE IF NOT EXISTS actividades (
              id VARCHAR(40) PRIMARY KEY, contenido_id VARCHAR(40) NOT NULL,
              titulo VARCHAR(255) NOT NULL, max_intentos INT NOT NULL CHECK (max_intentos >= 1),
              preguntas JSON NOT NULL,
              FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
            );
CREATE TABLE IF NOT EXISTS intentos_actividades (
              id BIGINT AUTO_INCREMENT PRIMARY KEY, actividad_id VARCHAR(40) NOT NULL,
              estudiante_id BIGINT NOT NULL, numero_intento INT NOT NULL, respuestas JSON NOT NULL,
              puntaje INT NOT NULL, total INT NOT NULL, fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
              UNIQUE (actividad_id, estudiante_id, numero_intento),
              FOREIGN KEY (actividad_id) REFERENCES actividades(id),
              FOREIGN KEY (estudiante_id) REFERENCES users(id)
            );
CREATE TABLE IF NOT EXISTS informes_pedagogicos (
              contenido_id VARCHAR(40) PRIMARY KEY, datos JSON NOT NULL,
              validado TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
              FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
            );
CREATE TABLE IF NOT EXISTS catalogo_configuracion (
              clave VARCHAR(40) PRIMARY KEY, datos JSON NOT NULL
            );