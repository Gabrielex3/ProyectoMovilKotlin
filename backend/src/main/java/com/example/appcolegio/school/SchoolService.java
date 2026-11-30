package com.example.appcolegio.school;

import static com.example.appcolegio.school.SchoolDtos.*;

import com.example.appcolegio.user.User;
import com.example.appcolegio.user.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SchoolService {
    private final JdbcTemplate db;
    private final UserRepository users;
    private final ObjectMapper json;

    public SchoolService(JdbcTemplate db, UserRepository users, ObjectMapper json) {
        this.db = db;
        this.users = users;
        this.json = json;
    }

    private User account(String username) {
        return users.findByUsername(username).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    public List<Map<String, Object>> subjects() {
        return db.queryForList("SELECT * FROM asignaturas ORDER BY id");
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> courseProgress(String username) {
        return db.queryForList("""
            SELECT u.username AS estudiante, s.nombre AS asignatura,
                   SUM(1 + JSON_LENGTH(c.recursos) + JSON_LENGTH(c.interactivos) +
                       (SELECT COUNT(*) FROM actividades a WHERE a.contenido_id = c.id)) AS total,
                   SUM((SELECT COUNT(*) FROM progreso_elementos p
                        WHERE p.contenido_id = c.id AND p.estudiante_id = u.id AND p.tipo <> 'QUIZ') +
                       (SELECT COUNT(DISTINCT a.id) FROM actividades a JOIN intentos_actividades i
                        ON i.actividad_id = a.id WHERE a.contenido_id = c.id AND i.estudiante_id = u.id)) AS completados
            FROM users u CROSS JOIN contenidos c JOIN asignaturas s ON s.id = c.asignatura_id
            WHERE u.role = 'ESTUDIANTE' AND c.docente_id = ? AND c.estado = 'AUTORIZADO'
            GROUP BY u.id, u.username, s.id, s.nombre ORDER BY u.username, s.nombre
            """, account(username).getId());
    }

    public List<Map<String, Object>> contents(String username) {
        User user = account(username);
        var rows = switch (user.getRole()) {
            case UTP -> db.queryForList("SELECT * FROM contenidos ORDER BY creado_en DESC, id DESC");
            case DOCENTE -> db.queryForList("""
                SELECT c.*, EXISTS(SELECT 1 FROM informes_pedagogicos i WHERE i.contenido_id = c.id) + 0 AS informe_validado
                FROM contenidos c WHERE c.docente_id = ? ORDER BY c.creado_en DESC, c.id DESC
                """, user.getId());
            case ESTUDIANTE -> db.queryForList("""
                SELECT c.*,
                  COALESCE((SELECT COUNT(*) * 100 /
                    (1 + JSON_LENGTH(c.recursos) + JSON_LENGTH(c.interactivos) +
                     (SELECT COUNT(*) FROM actividades a WHERE a.contenido_id = c.id))
                    FROM progreso_elementos pe WHERE pe.contenido_id = c.id AND pe.estudiante_id = ?), c.progreso) AS progreso_personalizado
                FROM contenidos c
                WHERE c.estado = 'AUTORIZADO'
                ORDER BY c.asignatura_id, c.numero_unidad, c.creado_en DESC
                """, user.getId());
        };
        rows.forEach(this::decodeContent);
        if (user.getRole() == com.example.appcolegio.user.Role.DOCENTE) {
            var quizzesByContent = new HashMap<Object, List<Map<String, Object>>>();
            for (var quiz : db.queryForList("""
                SELECT a.contenido_id, a.id, a.titulo, a.max_intentos,
                       JSON_LENGTH(a.preguntas) AS total_preguntas, 0 AS intentos_realizados
                FROM actividades a JOIN contenidos c ON c.id = a.contenido_id
                WHERE c.docente_id = ? ORDER BY a.id
                """, user.getId())) {
                quizzesByContent.computeIfAbsent(quiz.get("contenido_id"), key -> new ArrayList<>()).add(quiz);
            }
            rows.forEach(row -> row.put("quizzes", quizzesByContent.getOrDefault(row.get("id"), List.of())));
        }
        if (user.getRole() == com.example.appcolegio.user.Role.ESTUDIANTE) {
            var quizzesByContent = new HashMap<Object, List<Map<String, Object>>>();
            for (var quiz : db.queryForList("""
                SELECT a.contenido_id, a.id, a.titulo, a.max_intentos,
                       JSON_LENGTH(a.preguntas) AS total_preguntas,
                       MAX(i.puntaje) AS mejor_puntaje,
                       CASE WHEN MAX(i.puntaje = i.total) = 1
                            THEN a.max_intentos ELSE COUNT(i.id) END AS intentos_realizados
                FROM actividades a JOIN contenidos c ON c.id = a.contenido_id
                LEFT JOIN intentos_actividades i ON i.actividad_id = a.id AND i.estudiante_id = ?
                WHERE c.estado = 'AUTORIZADO'
                GROUP BY a.contenido_id, a.id, a.titulo, a.max_intentos, a.preguntas
                ORDER BY a.id
                """, user.getId())) {
                quizzesByContent.computeIfAbsent(quiz.get("contenido_id"), key -> new ArrayList<>()).add(quiz);
            }
            rows.forEach(row -> row.put("quizzes", quizzesByContent.getOrDefault(row.get("id"), List.of())));
        }
        return rows;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> studentCatalog(String username) {
        return Map.of("subjects", subjects(), "contents", contents(username));
    }

    private Map<String, Object> visibleContent(String username, String id) {
        User user = account(username);
        var rows = switch (user.getRole()) {
            case UTP -> db.queryForList("SELECT * FROM contenidos WHERE id = ?", id);
            case DOCENTE -> db.queryForList("SELECT * FROM contenidos WHERE id = ? AND docente_id = ?", id, user.getId());
            case ESTUDIANTE -> db.queryForList("""
                SELECT c.*, COALESCE((SELECT COUNT(*) * 100 /
                    (1 + JSON_LENGTH(c.recursos) + JSON_LENGTH(c.interactivos) +
                     (SELECT COUNT(*) FROM actividades a WHERE a.contenido_id = c.id))
                    FROM progreso_elementos p WHERE p.contenido_id = c.id AND p.estudiante_id = ?), c.progreso) AS progreso_personalizado
                FROM contenidos c WHERE c.id = ? AND c.estado = 'AUTORIZADO'
                """, user.getId(), id);
        };
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var content = rows.get(0);
        decodeContent(content);
        return content;
    }

    private void decodeContent(Map<String, Object> content) {
        for (String key : List.of("recursos", "interactivos", "objetivos")) {
            content.put(key, read(content.get(key)));
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detail(String username, String id) {
        var content = visibleContent(username, id);
        Long userId = account(username).getId();
        var quizzes = db.queryForList("""
            SELECT a.id, a.titulo, a.max_intentos,
                   JSON_LENGTH(a.preguntas) AS total_preguntas,
                   MAX(i.puntaje) AS mejor_puntaje,
                   CASE WHEN MAX(i.total) IS NOT NULL AND MAX(i.puntaje) = MAX(i.total)
                        THEN a.max_intentos ELSE COUNT(i.id) END AS intentos_realizados
            FROM actividades a LEFT JOIN intentos_actividades i ON i.actividad_id = a.id AND i.estudiante_id = ?
            WHERE a.contenido_id = ? GROUP BY a.id, a.titulo, a.max_intentos, a.preguntas ORDER BY a.id
            """, userId, id);
        content.put("quizzes", quizzes);
        return content;
    }

    @Transactional
    public String create(String username, Content request) {
        var teacher = account(username);
        if (Boolean.FALSE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM asignaturas WHERE id = ?)", Boolean.class, request.subjectId()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Asignatura desconocida");
        }
        String id = UUID.randomUUID().toString();
        db.update("""
            INSERT INTO contenidos (id, asignatura_id, docente_id, numero_unidad, titulo, descripcion,
                progreso, estado, recursos, interactivos, objetivos)
            VALUES (?, ?, ?, ?, ?, ?, 0, 'PENDIENTE', ?, ?, ?)
            """, id, request.subjectId(), teacher.getId(), request.unitNumber(), request.title(), request.description(),
            json.valueToTree(request.recursos()).toString(), json.valueToTree(request.interactivos()).toString(),
            json.valueToTree(request.objetivos()).toString());
        for (Quiz quiz : request.quizzes()) {
            insertQuiz(id, quiz);
        }
        return id;
    }

    @Transactional
    public void appendQuiz(String username, String id, Quiz quiz) {
        int changed = db.update("UPDATE contenidos SET estado='PENDIENTE', observaciones=NULL, creado_en=CURRENT_TIMESTAMP(6) WHERE id=? AND docente_id=?", id, account(username).getId());
        if (changed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        insertQuiz(id, quiz);
    }

    private void insertQuiz(String id, Quiz quiz) {
            var questions = json.createArrayNode();
            for (Question question : quiz.questions()) {
                if (question.correctIndex() >= question.options().size()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Respuesta correcta fuera de rango");
                }
                var node = questions.addObject();
                node.put("id", questions.size());
                node.put("title", question.title());
                node.put("contextText", question.contextText());
                node.set("options", json.valueToTree(question.options()));
                node.put("correctIndex", question.correctIndex());
            }
            db.update("INSERT INTO actividades VALUES (?, ?, ?, ?, ?)", UUID.randomUUID().toString(),
                id, quiz.title(), quiz.maxIntentos(), questions.toString());
    }

    @Transactional
    public void edit(String username, String id, Content request) {
        if (db.update("""
            UPDATE contenidos SET titulo=?, descripcion=?, recursos=?, interactivos=?, objetivos=?,
                estado='PENDIENTE', observaciones=NULL, creado_en=CURRENT_TIMESTAMP(6) WHERE id=? AND docente_id=? AND asignatura_id=?
            """, request.title(), request.description(), json.valueToTree(request.recursos()).toString(),
            json.valueToTree(request.interactivos()).toString(), json.valueToTree(request.objetivos()).toString(),
            id, account(username).getId(), request.subjectId()) == 0)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @Transactional
    public void review(String id, Review request) {
        if (db.update("UPDATE contenidos SET estado = ?, observaciones = ? WHERE id = ?",
            request.estado().name(), request.observaciones(), id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    private Map<String, Object> activity(String id, boolean lock) {
        return db.queryForList("SELECT * FROM actividades WHERE id = ?" + (lock ? " FOR UPDATE" : ""), id)
            .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional
    public void limit(String username, String id, Limit request) {
        var quiz = activity(id, true);
        visibleContent(username, (String) quiz.get("contenido_id"));
        db.update("UPDATE actividades SET max_intentos = ? WHERE id = ?", request.maxIntentos(), id);
    }

    @Transactional(readOnly = true)
    public JsonNode questions(String username, String id) {
        var quiz = activity(id, false);
        visibleContent(username, (String) quiz.get("contenido_id"));
        JsonNode questions = read(quiz.get("preguntas"));
        if (account(username).getRole() != com.example.appcolegio.user.Role.UTP) {
            for (JsonNode question : questions) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) question).remove("correctIndex");
            }
        }
        return questions;
    }

    @Transactional
    public void progress(String username, String id, Progress request) {
        var student = account(username);
        visibleContent(username, id);
        String type = request.tipo().toUpperCase(Locale.ROOT);
        if (!Set.of("OPEN", "STUDY", "INTERACTIVE", "QUIZ").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de progreso inválido");
        }
        db.update("""
            INSERT IGNORE INTO progreso_elementos (estudiante_id, contenido_id, tipo, elemento_id)
            VALUES (?, ?, ?, ?)
            """, student.getId(), id, type, request.elementoId());
        int total = 1 + jsonLength(id, "recursos") + jsonLength(id, "interactivos") +
            ((Number) db.queryForObject("SELECT COUNT(*) FROM actividades WHERE contenido_id = ?", Integer.class, id)).intValue();
        int completed = db.queryForObject("SELECT COUNT(*) FROM progreso_elementos WHERE estudiante_id = ? AND contenido_id = ?",
            Integer.class, student.getId(), id);
        db.update("UPDATE contenidos SET progreso = ? WHERE id = ?", Math.min(100, completed * 100 / Math.max(1, total)), id);
    }

    private int jsonLength(String contentId, String column) {
        Integer length = db.queryForObject("SELECT JSON_LENGTH(" + column + ") FROM contenidos WHERE id = ?", Integer.class, contentId);
        return length == null ? 0 : length;
    }

    @Transactional(readOnly = true)
    public JsonNode feedback(String username, String id) {
        var quiz = activity(id, false);
        visibleContent(username, (String) quiz.get("contenido_id"));
        Long student = account(username).getId();
        var attempts = db.queryForList("""
            SELECT respuestas, puntaje, total, COUNT(*) OVER () AS intentos
            FROM intentos_actividades WHERE actividad_id = ? AND estudiante_id = ?
            ORDER BY puntaje DESC, numero_intento DESC LIMIT 1
            """, id, student);
        if (attempts.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var best = attempts.get(0);
        int used = ((Number) best.get("intentos")).intValue();
        int limit = ((Number) quiz.get("max_intentos")).intValue();
        if (used < limit && !best.get("puntaje").equals(best.get("total"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Aún puedes reintentar");
        }
        var answers = read(best.get("respuestas"));
        var questions = read(quiz.get("preguntas"));
        for (JsonNode question : questions) {
            var selected = answers.get(question.path("id").asText());
            if (selected != null) {
                ((com.fasterxml.jackson.databind.node.ObjectNode) question).set("userSelectedIndex", selected);
            }
        }
        return questions;
    }

    @Transactional
    public Result submit(String username, String id, Submission request) {
        var quiz = activity(id, true);
        String contentId = (String) quiz.get("contenido_id");
        String state = db.queryForObject("SELECT estado FROM contenidos WHERE id = ? FOR UPDATE", String.class, contentId);
        if (!"AUTORIZADO".equals(state)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Contenido sin autorización");
        }
        Long student = account(username).getId();
        int used = db.queryForObject("SELECT COUNT(*) FROM intentos_actividades WHERE actividad_id = ? AND estudiante_id = ?",
            Integer.class, id, student);
        Integer perfect = db.queryForObject("SELECT COUNT(*) FROM intentos_actividades WHERE actividad_id = ? AND estudiante_id = ? AND puntaje = total",
            Integer.class, id, student);
        int maxAttempts = ((Number) quiz.get("max_intentos")).intValue();
        if (used >= maxAttempts || (perfect != null && perfect > 0)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Límite de intentos alcanzado");
        }
        JsonNode questions = read(quiz.get("preguntas"));
        if (request.answers().size() != questions.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Responde todas las preguntas");
        }
        int score = 0;
        Map<Integer, Integer> correctAnswers = new LinkedHashMap<>();
        for (JsonNode question : questions) {
            int questionId = question.path("id").asInt();
            Integer selected = request.answers().get(questionId);
            if (selected == null || selected < 0 || selected >= question.path("options").size()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Respuesta inválida");
            }
            int correctIndex = question.path("correctIndex").asInt();
            correctAnswers.put(questionId, correctIndex);
            if (selected == correctIndex) score++;
        }
        db.update("""
            INSERT INTO intentos_actividades (actividad_id, estudiante_id, numero_intento, respuestas, puntaje, total)
            VALUES (?, ?, ?, ?, ?, ?)
            """, id, student, used + 1, json.valueToTree(request.answers()).toString(), score, questions.size());
        int displayedAttempt = score == questions.size() ? maxAttempts : used + 1;
        return new Result(displayedAttempt, score, questions.size(),
            displayedAttempt >= maxAttempts ? correctAnswers : Map.of());
    }

    @Transactional
    public void validateReport(String username, String id) {
        var report = detail(username, id);
        var results = db.queryForList("""
            SELECT a.titulo AS quiz, u.username AS estudiante, i.numero_intento, i.puntaje, i.total, i.fecha
            FROM intentos_actividades i JOIN actividades a ON a.id = i.actividad_id
            JOIN users u ON u.id = i.estudiante_id WHERE a.contenido_id = ? ORDER BY a.id, i.estudiante_id, i.numero_intento
            """, id);
        report.put("resultados", results);
        report.put("docente", username);
        report.put("asignatura", subjectName(report));
        String snapshot = json.valueToTree(report).toString();
        db.update("""
            INSERT INTO informes_pedagogicos (contenido_id, datos) VALUES (?, ?)
            ON DUPLICATE KEY UPDATE datos = ?, validado = CURRENT_TIMESTAMP
            """, id, snapshot, snapshot);
    }

    @Transactional(readOnly = true)
    public String downloadReport(String username, String id) {
        var content = visibleContent(username, id);
        var reports = db.queryForList("SELECT datos, validado FROM informes_pedagogicos WHERE contenido_id = ?", id);
        if (reports.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Valida el informe primero");
        var row = reports.get(0);
        var report = read(row.get("datos"));
        var text = new StringBuilder()
            .append("ESCUELA ESCRITORA MARCELA PAZ\n")
            .append("INFORME PEDAGÓGICO DE UNIDAD\n")
            .append("================================\n\n")
            .append("Curso: 6.º Año Básico\n")
            .append("Asignatura: ").append(report.path("asignatura").asText(subjectName(content))).append('\n')
            .append("Unidad ").append(report.path("numero_unidad").asText()).append(": ")
            .append(report.path("titulo").asText()).append('\n')
            .append("Docente responsable: ").append(report.path("docente").asText(username)).append('\n')
            .append("Validado el: ").append(row.get("validado")).append('\n')
            .append("Estado de autorización al validar: ").append(report.path("estado").asText()).append("\n\n")
            .append("DESCRIPCIÓN\n").append(report.path("descripcion").asText()).append("\n\n")
            .append("OBJETIVOS DE APRENDIZAJE\n");
        var objectives = report.path("objetivos");
        if (objectives.isEmpty()) text.append("Sin objetivos registrados.\n");
        for (var objective : objectives) {
            text.append("- ").append(objective.path("code").asText()).append(": ")
                .append(objective.path("description").asText()).append('\n');
        }
        text.append("\nRESULTADOS DE EVALUACIÓN\n");
        var results = report.path("resultados");
        if (results.isEmpty()) text.append("Sin intentos registrados en la fecha de validación.\n");
        for (var result : results) {
            text.append("- ").append(result.path("quiz").asText()).append(" | Estudiante: ")
                .append(result.path("estudiante").asText()).append(" | Intento ")
                .append(result.path("numero_intento").asInt()).append(" | Puntaje: ")
                .append(result.path("puntaje").asInt()).append('/').append(result.path("total").asInt())
                .append(" | Fecha: ").append(result.path("fecha").asText()).append('\n');
        }
        return text.toString();
    }

    private String subjectName(Map<String, Object> content) {
        return db.queryForObject("SELECT nombre FROM asignaturas WHERE id = ?", String.class, content.get("asignatura_id"));
    }

    private JsonNode read(Object value) {
        try {
            return json.readTree((String) value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("JSON de catálogo inválido", e);
        }
    }
}
