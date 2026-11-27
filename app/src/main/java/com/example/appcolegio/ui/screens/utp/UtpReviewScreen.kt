package com.example.appcolegio.ui.screens.utp

import androidx.compose.foundation.BorderStroke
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
import com.example.appcolegio.data.model.QuizQuestion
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
import com.example.appcolegio.ui.screens.teacher.TeacherMuted
import com.example.appcolegio.ui.screens.teacher.TeacherOk
import com.example.appcolegio.ui.screens.teacher.TeacherProgressBar
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeader
import com.example.appcolegio.ui.screens.teacher.TeacherStatusPill
import com.example.appcolegio.ui.screens.teacher.TeacherTopBar
import com.example.appcolegio.ui.screens.teacher.TeacherWarn

@Composable
fun UtpReviewScreen(
    unit: UnitItem?,
    questions: (String) -> List<QuizQuestion>,
    save: (String, String, String?, (String?) -> Unit) -> Unit,
    back: () -> Unit
) {
    var busy by remember(unit?.id) { mutableStateOf(false) }
    var error by remember(unit?.id) { mutableStateOf<String?>(null) }
    var notes by remember(unit?.id) { mutableStateOf(unit?.observations.orEmpty()) }
    Scaffold(topBar = {
        TeacherTopBar(title = "Revisión de unidad", subtitle = unit?.subjectName.orEmpty(), onBack = back)
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (unit == null) {
                Text("Selecciona una unidad en Solicitudes UTP.")
                OutlinedButton(onClick = back) { Text("Volver") }
                return@Column
            }
            Text("Unidad ${unit.unitNumber} · ${unit.unitTitle}", style = MaterialTheme.typography.headlineSmall)
            TeacherStatusPill(unit.approvalStatus.replace('_', ' '), TeacherMuted)
            Text(unit.description)
            ReviewSection("Objetivos de aprendizaje", unit.learningObjectives.map { "${it.code} · ${it.description}" })
            ReviewSection("Material de estudio", unit.contents.map { "${it.title}\n${it.bodyText}" })
            ReviewSection("Contenido interactivo", unit.interactiveContents.map { "${it.title}\n${it.description}" })
            TeacherSectionHeader("Quizzes")
            if (unit.quizzes.isEmpty()) Text("Sin quizzes asociados.")
            unit.quizzes.forEach { quiz ->
                val items = questions(quiz.id)
                ReviewSection(quiz.title, listOf("Máximo de intentos: ${quiz.maxAttempts}") +
                    if (items.isEmpty()) listOf("Sin preguntas disponibles.") else items.mapIndexed { i, q ->
                        "${i + 1}. ${q.contextText}\n" + q.options.joinToString("\n")
                    })
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, enabled = !busy,
                label = { Text("Observaciones") }, modifier = Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            listOf("AUTORIZADO" to "Autorizar", "CAMBIOS_SOLICITADOS" to "Solicitar cambios", "RECHAZADO" to "Rechazar").forEach { (status, label) ->
                OutlinedButton(enabled = !busy, onClick = {
                    busy = true
                    save(unit.id, status, notes.trim().ifEmpty { null }) { message ->
                        busy = false
                        error = message
                        if (message == null) back()
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(label) }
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