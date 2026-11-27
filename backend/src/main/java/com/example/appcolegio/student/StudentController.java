package com.example.appcolegio.student;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/estudiante")
public class StudentController {
  @GetMapping("/contenidos") @PreAuthorize("hasRole('ESTUDIANTE')") public String verContenido() { return "Contenidos autorizados"; }
  @PostMapping("/actividades/{id}/intentos") @PreAuthorize("hasRole('ESTUDIANTE')") public String realizar(@PathVariable Long id) { return "Intento registrado para " + id; }
}