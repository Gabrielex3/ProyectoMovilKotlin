package com.example.appcolegio.content;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api")
public class ContentController {
  public record ContentRequest(String title, String body) {}
  @PostMapping("/docente/contenidos") @PreAuthorize("hasRole('DOCENTE')") public ContentRequest crear(@RequestBody ContentRequest c) { return c; }
  @PostMapping("/utp/contenidos/{id}/autorizar") @PreAuthorize("hasRole('UTP')") public String autorizar(@PathVariable Long id) { return "AUTORIZADO:" + id; }
}