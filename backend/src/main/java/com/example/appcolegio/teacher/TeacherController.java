package com.example.appcolegio.teacher;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/docente")
public class TeacherController {
  @GetMapping("/informes/{id}/descargar") @PreAuthorize("hasRole('DOCENTE')") public String descargar(@PathVariable Long id) { return "Informe pedagógico " + id; }
  @GetMapping("/contenidos/{id}/validar") @PreAuthorize("hasRole('DOCENTE')") public String validar(@PathVariable Long id) { return "VALIDADO:" + id; }
  @PostMapping("/actividades/{id}/intentos") @PreAuthorize("hasRole('DOCENTE')") public String definirIntentos(@PathVariable Long id, @RequestParam int max) { return "Actividad " + id + ", intentos=" + max; }
}