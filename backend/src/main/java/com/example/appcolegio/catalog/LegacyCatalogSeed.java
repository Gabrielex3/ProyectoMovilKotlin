package com.example.appcolegio.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Imports the original Android catalog once, retaining the identifiers used by the app. */
@Component
public class LegacyCatalogSeed implements CommandLineRunner {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final TransactionTemplate transactions;

    public LegacyCatalogSeed(JdbcTemplate jdbc, ObjectMapper json, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.json = json;
        this.transactions = transactions;
    }

    @Override
    public void run(String... args) throws Exception {
        JsonNode catalog;
        try (var input = new ClassPathResource("seed/legacy-catalog.json").getInputStream()) {
            catalog = json.readTree(input);
        }
        JsonNode screenData;
        try (var input = new ClassPathResource("seed/legacy-screen-data.json").getInputStream()) {
            screenData = json.readTree(input);
        }
        createTables();
        transactions.executeWithoutResult(status -> {
            importCatalog(catalog);
            if (Boolean.FALSE.equals(jdbc.queryForObject(
                    "SELECT EXISTS(SELECT 1 FROM catalogo_configuracion WHERE clave = 'legacy-screen-v1')",
                    Boolean.class))) {
                jdbc.update("""
                    UPDATE contenidos SET recursos = JSON_ARRAY_APPEND(recursos, '$', CAST(? AS JSON))
                    WHERE id = 'U_CIE_2'
                    """, screenData.path("lesson").toString());
                jdbc.update("INSERT INTO catalogo_configuracion (clave, datos) VALUES ('legacy-screen-v1', ?)",
                    screenData.toString());
            }
        });
    }

    private void createTables() {
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS asignaturas (
              id VARCHAR(40) PRIMARY KEY, nombre VARCHAR(255) NOT NULL,
              subtitulo VARCHAR(255) NOT NULL, progreso INT NOT NULL, color BIGINT NOT NULL
            )
            """);
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS contenidos (
              id VARCHAR(40) PRIMARY KEY, asignatura_id VARCHAR(40) NOT NULL,
              docente_id BIGINT, numero_unidad INT NOT NULL, titulo VARCHAR(255) NOT NULL,
              descripcion TEXT NOT NULL, progreso INT NOT NULL,
              estado VARCHAR(32) NOT NULL, observaciones TEXT,
              recursos JSON NOT NULL, interactivos JSON NOT NULL, objetivos JSON NOT NULL,
              FOREIGN KEY (asignatura_id) REFERENCES asignaturas(id),
              FOREIGN KEY (docente_id) REFERENCES users(id)
            )
            """);
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS actividades (
              id VARCHAR(40) PRIMARY KEY, contenido_id VARCHAR(40) NOT NULL,
              titulo VARCHAR(255) NOT NULL, max_intentos INT NOT NULL CHECK (max_intentos >= 1),
              preguntas JSON NOT NULL,
              FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
            )
            """);
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS intentos_actividades (
              id BIGINT AUTO_INCREMENT PRIMARY KEY, actividad_id VARCHAR(40) NOT NULL,
              estudiante_id BIGINT NOT NULL, numero_intento INT NOT NULL, respuestas JSON NOT NULL,
              puntaje INT NOT NULL, total INT NOT NULL, fecha TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
              UNIQUE (actividad_id, estudiante_id, numero_intento),
              FOREIGN KEY (actividad_id) REFERENCES actividades(id),
              FOREIGN KEY (estudiante_id) REFERENCES users(id)
            )
            """);
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS informes_pedagogicos (
              contenido_id VARCHAR(40) PRIMARY KEY, datos JSON NOT NULL,
              validado TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
              FOREIGN KEY (contenido_id) REFERENCES contenidos(id)
            )
            """);
        jdbc.execute("""
            CREATE TABLE IF NOT EXISTS catalogo_configuracion (
              clave VARCHAR(40) PRIMARY KEY, datos JSON NOT NULL
            )
            """);
    }

    private void importCatalog(JsonNode catalog) {
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM catalogo_configuracion WHERE clave = 'legacy-v1')",
                Boolean.class))) {
            return;
        }
        for (JsonNode subject : catalog.path("subjects")) {
            jdbc.update("""
                INSERT INTO asignaturas (id, nombre, subtitulo, progreso, color) VALUES (?, ?, ?, ?, ?)
                """, subject.path("id").asText(), subject.path("name").asText(), subject.path("subtitle").asText(),
                subject.path("progressPercent").asInt(), subject.path("colorHex").asLong());
        }
        int maxAttempts = catalog.path("assignmentConfig").path("maxAttempts").asInt();
        for (JsonNode unit : catalog.path("units")) {
            String unitId = unit.path("id").asText();
            jdbc.update("""
                INSERT INTO contenidos
                  (id, asignatura_id, docente_id, numero_unidad, titulo, descripcion, progreso, estado,
                   recursos, interactivos, objetivos)
                VALUES (?, ?, (SELECT id FROM users WHERE username = 'profe1'), ?, ?, ?, ?, 'AUTORIZADO', ?, ?, ?)
                """, unitId, unit.path("subjectId").asText(), unit.path("unitNumber").asInt(),
                unit.path("unitTitle").asText(), unit.path("description").asText(),
                unit.path("progressPercent").asInt(), unit.path("contents").toString(),
                unit.path("interactiveContents").toString(), unit.path("learningObjectives").toString());
            for (JsonNode quiz : unit.path("quizzes")) {
                jdbc.update("""
                    INSERT INTO actividades (id, contenido_id, titulo, max_intentos, preguntas)
                    VALUES (?, ?, ?, ?, ?)
                    """, quiz.path("id").asText(), unitId, quiz.path("title").asText(), maxAttempts,
                    quiz.path("questions").toString());
            }
        }
        for (String key : new String[]{"profiles", "learningObjectives", "assignmentConfig", "utpApprovalState"}) {
            jdbc.update("INSERT INTO catalogo_configuracion (clave, datos) VALUES (?, ?)",
                key, catalog.path(key).toString());
        }
        jdbc.update("INSERT INTO catalogo_configuracion (clave, datos) VALUES ('legacy-v1', 'true')");
    }
}
