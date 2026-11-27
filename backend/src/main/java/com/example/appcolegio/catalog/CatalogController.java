package com.example.appcolegio.catalog;
import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.web.bind.annotation.*; import java.util.List;
@RestController @RequestMapping("/api")
public class CatalogController {
 private final SubjectRepository subjects; private final QuizRepository quizzes;
 public CatalogController(SubjectRepository subjects,QuizRepository quizzes){this.subjects=subjects;this.quizzes=quizzes;}
 @GetMapping("/asignaturas") public List<Subject> subjects(){return subjects.findAll();}
 @GetMapping("/asignaturas/{id}/quizzes") public List<Quiz> quizzes(@PathVariable Long id){return quizzes.findBySubjectId(id);}
 @PostMapping("/docente/asignaturas") @PreAuthorize("hasRole('DOCENTE')") public Subject createSubject(@RequestBody Subject s){return subjects.save(s);}
 @PostMapping("/docente/quizzes") @PreAuthorize("hasRole('DOCENTE')") public Quiz createQuiz(@RequestBody Quiz q){return quizzes.save(q);}
 @PostMapping("/utp/quizzes/{id}/autorizar") @PreAuthorize("hasRole('UTP')") public Quiz authorize(@PathVariable Long id){Quiz q=quizzes.findById(id).orElseThrow();q.setAuthorized(true);return quizzes.save(q);}
 @PostMapping("/docente/quizzes/{id}/intentos") @PreAuthorize("hasRole('DOCENTE')") public Quiz attempts(@PathVariable Long id,@RequestParam int max){Quiz q=quizzes.findById(id).orElseThrow();q.setMaxAttempts(max);return quizzes.save(q);}
}