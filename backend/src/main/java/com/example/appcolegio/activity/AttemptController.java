package com.example.appcolegio.activity;
import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.web.bind.annotation.*; import java.util.List;
@RestController @RequestMapping("/api")
public class AttemptController { private final AttemptRepository repo; public AttemptController(AttemptRepository repo){this.repo=repo;}
 @PostMapping("/estudiante/quizzes/{id}/intentos") @PreAuthorize("hasRole('ESTUDIANTE')") public Attempt submit(@PathVariable Long id,@RequestParam String username,@RequestParam int score){return repo.save(new Attempt(username,id,score));}
 @GetMapping("/docente/quizzes/{id}/intentos") @PreAuthorize("hasRole('DOCENTE')") public List<Attempt> report(@PathVariable Long id){return repo.findAll().stream().filter(a->a.getQuizId().equals(id)).toList();}
}