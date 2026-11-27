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

    public List<Map<String, Object>> contents(String username) {
        User user = account(username);
        var rows = switch (user.getRole()) {
            case UTP -> db.queryForList("SELECT * FROM contenidos ORDER BY creado_en DESC, id DESC");
            case DOCENTE -> db.queryForList("SELECT * FROM contenidos WHERE docente_id = ? ORDER BY creado_en DESC, id DESC", user.getId());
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
        for (var row : rows) {
            for (String key : List.of("recursos", "interactivos", "objetivos")) {
                row.put(key, read(row.get(key)));
            }
        }
        return rows;
    }

    private Map<String, Object> visibleContent(String username, String id) {
        return contents(username).stream().filter(row -> id.equals(row.get("id"))).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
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
        int changed = db.update("UPDATE contenidos SET estado='PENDIENTE', observaciones=NULL WHERE id=? AND docente_id=?", id, account(username).getId());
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
                estado='PENDIENTE', observaciones=NULL WHERE id=? AND docente_id=? AND asignatura_id=?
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
        for (JsonNode question : questions) {
            ((com.fasterxml.jackson.databind.node.ObjectNode) question).remove("correctIndex");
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
        return new Result(displayedAttempt, score, questions.size(), correctAnswers);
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
        String snapshot = json.valueToTree(report).toString();
        db.update("""
            INSERT INTO informes_pedagogicos (contenido_id, datos) VALUES (?, ?)
            ON DUPLICATE KEY UPDATE datos = ?, validado = CURRENT_TIMESTAMP
            """, id, snapshot, snapshot);
    }

    @Transactional(readOnly = true)
    public String downloadReport(String username, String id) {
        visibleContent(username, id);
        var reports = db.queryForList("SELECT datos FROM informes_pedagogicos WHERE contenido_id = ?", String.class, id);
        if (reports.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Valida el informe primero");
        return read(reports.get(0)).toPrettyString();
    }

    private JsonNode read(Object value) {
        try {
            return json.readTree((String) value);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("JSON de catálogo inválido", e);
        }
    }
}
