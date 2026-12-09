package com.example.appcolegio.ui.screens.utp

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.appcolegio.data.model.QuizItem
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.appcolegio.data.model.UnitItem
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.UtpCriterion
import com.example.appcolegio.ui.AppScreen
import com.example.appcolegio.ui.screens.teacher.TeacherActionBar
import com.example.appcolegio.ui.screens.teacher.TeacherCard
import com.example.appcolegio.ui.screens.teacher.TeacherDanger
import com.example.appcolegio.ui.screens.teacher.TeacherOk
import com.example.appcolegio.ui.screens.teacher.TeacherProgressBar
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeader
import com.example.appcolegio.ui.screens.teacher.TeacherStatusPill
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeaderBar
import com.example.appcolegio.ui.theme.ThemeMode
import com.example.appcolegio.ui.screens.teacher.TeacherWarn

@Composable
fun UtpReviewScreen(
    name: String,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onExit: () -> Unit,
    unit: UnitItem?,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    save: (String, String, String?, (String?) -> Unit) -> Unit,
    back: () -> Unit
) {
    var confirmRejection by remember(unit?.id) { mutableStateOf(false) }
    var busy by remember(unit?.id) { mutableStateOf(false) }
    var error by remember(unit?.id) { mutableStateOf<String?>(null) }
    var notes by remember(unit?.id) { mutableStateOf(unit?.observations.orEmpty()) }
    val context = androidx.compose.ui.platform.LocalContext.current

    fun decide(status: String) {
        val item = unit ?: return
        if (busy) return
        busy = true
        error = null
        save(item.id, status, notes.trim().ifEmpty { null }) { message ->
            busy = false
            error = message
            if (message == null) {
                android.widget.Toast.makeText(context,
                    if (status == "AUTORIZADO") "Solicitud aprobada" else "Solicitud rechazada",
                    android.widget.Toast.LENGTH_SHORT).show()
                back()
            }
        }
    }

    if (confirmRejection) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmRejection = false },
            title = { Text("¿Rechazar esta unidad?") },
            text = { Text("La unidad quedará rechazada y el docente podrá consultar tus observaciones.") },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    confirmRejection = false
                    decide("RECHAZADO")
                }) { Text("Rechazar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmRejection = false }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(topBar = {
        TeacherSectionHeaderBar(
            section = "Apartado UTP · Revisar unidad",
            name = name,
            themeMode = themeMode,
            onThemeChange = onThemeChange,
            onExit = onExit,
            onBack = back
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading || failed) {
                if (loading) {
                    androidx.compose.material3.CircularProgressIndicator()
                    Text("Cargando la unidad…")
                } else {
                    Text("No se pudo cargar la unidad.")
                    OutlinedButton(onClick = onRetry) { Text("Reintentar") }
                }
                return@Column
            }
            if (unit == null) {
                Text("Selecciona una unidad en Solicitudes UTP.")
                OutlinedButton(onClick = back) { Text("Volver") }
                return@Column
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${unit.subjectName} · Unidad ${unit.unitNumber}", style = MaterialTheme.typography.labelLarge)
                    Text(unit.unitTitle, style = MaterialTheme.typography.headlineSmall)
                    val (statusLabel, statusColor) = when (unit.approvalStatus) {
                        "AUTORIZADO" -> "Autorizado" to Color(0xFF17643C)
                        "RECHAZADO" -> "Rechazado" to Color(0xFFA22632)
                        "PENDIENTE" -> "Pendiente" to Color(0xFF994500)
                        "CAMBIOS_SOLICITADOS" -> "Cambios solicitados" to Color(0xFF994500)
                        else -> unit.approvalStatus.replace('_', ' ') to MaterialTheme.colorScheme.inverseSurface
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = statusColor,
                        contentColor = if (statusColor == MaterialTheme.colorScheme.inverseSurface)
                            MaterialTheme.colorScheme.inverseOnSurface else Color.White
                    ) {
                        Text(
                            statusLabel,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (unit.description.isNotBlank()) Text(unit.description, style = MaterialTheme.typography.bodyMedium)
                }
            }
            ReviewSection("Objetivos de aprendizaje", unit.learningObjectives.map { "${it.code} · ${it.description}" })
            ReviewSection("Material de estudio", unit.contents.map { "${it.title}\n${it.bodyText}" })
            ReviewSection("Contenido interactivo", unit.interactiveContents.map { "${it.title}\n${it.description}" })
            TeacherSectionHeader("Quizzes")
            if (unit.quizzes.isEmpty()) Text("Sin quizzes asociados.")
            unit.quizzes.forEach { quiz ->
                key(quiz.id) { EvaluationReviewCard(quiz) }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, enabled = !busy,
                label = { Text("Observaciones para el docente") }, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = { confirmRejection = true },
                    modifier = Modifier.weight(1f)
                ) { Text("Rechazar", color = MaterialTheme.colorScheme.error) }
                androidx.compose.material3.Button(
                    enabled = !busy,
                    onClick = { decide("AUTORIZADO") },
                    modifier = Modifier.weight(1f)
                ) { Text("Autorizar") }
            }
        }
    }
}

@Composable
private fun EvaluationReviewCard(quiz: QuizItem) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Surface(color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(
                    onClickLabel = if (expanded) "Ocultar preguntas" else "Mostrar preguntas"
                ) { expanded = !expanded }.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                    Text("Máximo de intentos: ${quiz.maxAttempts}", style = MaterialTheme.typography.bodySmall)
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
        }
        if (expanded) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (quiz.questions.isEmpty()) Text("Sin preguntas disponibles.")
                quiz.questions.forEachIndexed { index, question ->
                    if (index > 0) HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Pregunta ${index + 1}", style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary)
                        val optionLine = Regex("""^\s*[A-Za-z][.)]\s+.*""")
                        val prompt = question.contextText.lineSequence()
                            .takeWhile { !optionLine.matches(it) }.joinToString("\n").trim()
                        Text(prompt.ifBlank { question.title }, style = MaterialTheme.typography.titleSmall)
                        question.options.forEachIndexed { option, answer ->
                            val correct = option == question.correctIndex
                            Text(
                                "${'A' + option}. ${answer.trim().replaceFirst(Regex("""^[A-Za-z][.)]\s+"""), "")}" +
                                    if (correct) " · Correcta" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (correct) FontWeight.Bold else FontWeight.Normal,
                                color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewSection(title: String, rows: List<String>) {
    TeacherCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            rows.ifEmpty { listOf("Sin registros.") }.forEach { Text(it) }
        }
    }
}

@Composable
fun TagChip(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun CriterionCard(title: String, subtitle: String, status: String) {
    val isConforme = status == "Conforme"
    val color = if (isConforme) TeacherOk else TeacherWarn

    TeacherCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isConforme) Icons.Default.Check else Icons.Default.Warning,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.width(8.dp))

            TeacherStatusPill(status, color)
        }
    }
}