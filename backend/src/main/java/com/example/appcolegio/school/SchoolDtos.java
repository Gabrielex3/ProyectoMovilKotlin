package com.example.appcolegio.school;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;

public final class SchoolDtos {
    private SchoolDtos() {}

    public record Question(@NotBlank String title, @NotBlank String contextText,
        @Size(min = 2, max = 6) List<@NotBlank String> options, @Min(0) int correctIndex) {}
    public record Quiz(@NotBlank String title, @Min(1) int maxIntentos,
        @NotEmpty List<@NotNull @Valid Question> questions) {}
    public record Content(@NotBlank String subjectId, @Min(1) int unitNumber,
        @NotBlank String title, String description, @NotNull List<@NotNull @Valid Quiz> quizzes,
        List<Map<String, Object>> recursos, List<Map<String, Object>> interactivos,
        List<Map<String, Object>> objetivos) {
        public Content {
            recursos = recursos == null ? List.of() : recursos;
            interactivos = interactivos == null ? List.of() : interactivos;
            objetivos = objetivos == null ? List.of() : objetivos;
        }
    }
    public enum Approval { PENDIENTE, AUTORIZADO, CAMBIOS_SOLICITADOS, RECHAZADO }
    public record Review(@NotNull Approval estado, String observaciones) {}
    public record Limit(@Min(1) int maxIntentos) {}
    public record Submission(@NotEmpty Map<Integer, Integer> answers) {}
    public record Progress(@Min(0) @Max(100) int porcentaje, @NotBlank String tipo, @NotBlank String elementoId) {}
    public record Result(int intento, int puntaje, int total, Map<Integer, Integer> correctAnswers) {}
}
