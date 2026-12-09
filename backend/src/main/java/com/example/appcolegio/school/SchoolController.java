package com.example.appcolegio.school;

import static com.example.appcolegio.school.SchoolDtos.*;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SchoolController {
    private final SchoolService service;

    public SchoolController(SchoolService service) {
        this.service = service;
    }

    @GetMapping("/asignaturas")
    public List<Map<String, Object>> subjects() {
        return service.subjects();
    }

    @GetMapping("/estudiante/catalogo")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    public Map<String, Object> studentCatalog(Principal principal) {
        return service.studentCatalog(principal.getName());
    }

    @GetMapping("/contenidos")
    public List<Map<String, Object>> contents(Principal principal) {
        return service.contents(principal.getName());
    }

    @GetMapping("/contenidos/{id}")
    public Map<String, Object> detail(Principal principal, @PathVariable String id) {
        return service.detail(principal.getName(), id);
    }

    @org.springframework.web.bind.annotation.PutMapping("/contenidos/{id}")
    @PreAuthorize("hasRole('DOCENTE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void edit(Principal principal, @PathVariable String id, @Valid @RequestBody Content request) {
        service.edit(principal.getName(), id, request);
    }

    @PostMapping("/contenidos/{id}/quizzes")
    @PreAuthorize("hasRole('DOCENTE')")
    @ResponseStatus(HttpStatus.CREATED)
    public void appendQuiz(Principal principal, @PathVariable String id, @Valid @RequestBody SchoolDtos.Quiz quiz) {
        service.appendQuiz(principal.getName(), id, quiz);
    }

    @PostMapping("/contenidos")
    @PreAuthorize("hasRole('DOCENTE')")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> create(Principal principal, @Valid @RequestBody Content request) {
        return Map.of("id", service.create(principal.getName(), request));
    }

    @PatchMapping("/contenidos/{id}/autorizar")
    @PreAuthorize("hasRole('UTP')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@PathVariable String id, @Valid @RequestBody Review request) {
        service.review(id, request);
    }

    @PatchMapping("/actividades/{id}/intentos")
    @PreAuthorize("hasRole('DOCENTE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void limit(Principal principal, @PathVariable String id, @Valid @RequestBody Limit request) {
        service.limit(principal.getName(), id, request);
    }

    @GetMapping("/actividades/{id}/preguntas")
    public JsonNode questions(Principal principal, @PathVariable String id) {
        return service.questions(principal.getName(), id);
    }

    @GetMapping("/actividades/{id}/retroalimentacion")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    public JsonNode feedback(Principal principal, @PathVariable String id) {
        return service.feedback(principal.getName(), id);
    }

    @PostMapping("/actividades/{id}/intentos")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @ResponseStatus(HttpStatus.CREATED)
    public Result submit(Principal principal, @PathVariable String id, @Valid @RequestBody Submission request) {
        return service.submit(principal.getName(), id, request);
    }

    @PostMapping("/progreso/{id}")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    public void progress(Principal principal, @PathVariable String id, @Valid @RequestBody Progress request) {
        service.progress(principal.getName(), id, request);
    }

    @GetMapping("/docente/progreso")
    @PreAuthorize("hasRole('DOCENTE')")
    public List<Map<String, Object>> courseProgress(Principal principal) {
        return service.courseProgress(principal.getName());
    }

    @PostMapping("/docente/informes/{id}/validar")
    @PreAuthorize("hasRole('DOCENTE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void validateReport(Principal principal, @PathVariable String id) {
        service.validateReport(principal.getName(), id);
    }

    @GetMapping("/docente/informes/{id}/descargar")
    @PreAuthorize("hasRole('DOCENTE')")
    public ResponseEntity<String> downloadReport(Principal principal, @PathVariable String id) {
        String report = service.downloadReport(principal.getName(), id);
        return ResponseEntity.ok().contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"informe-pedagogico.txt\"")
            .body(report);
    }
}
