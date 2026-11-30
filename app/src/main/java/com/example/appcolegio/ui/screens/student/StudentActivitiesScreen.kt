package com.example.appcolegio.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.SubjectItem
import com.example.appcolegio.data.model.UnitItem
import com.example.appcolegio.ui.AppScreen

data class StudentActivityItem(
    val id: String,
    val subjectId: String,
    val subjectName: String,
    val title: String,
    val unitTitle: String,
    val priority: String,
    val isCompleted: Boolean = false,
    val attemptsUsed: Int = 0,
    val maxAttempts: Int = 0
)

@Composable
fun StudentActivitiesScreen(
    subjects: List<SubjectItem>,
    units: List<UnitItem>,
    bestScores: Map<String, Pair<Int, Int>>,
    canTake: (String) -> Boolean,
    onSelectSubject: (String) -> Unit,
    onSelectQuiz: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    var selectedFilterSubjectId by rememberSaveable { mutableStateOf("ALL") }
    var selectedFilterStatus by rememberSaveable { mutableStateOf("Disponibles") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }

    val dynamicActivities = mutableListOf<StudentActivityItem>()
    units.forEach { unit ->
        val subject = subjects.find { it.id == unit.subjectId }
        unit.quizzes.forEach { quiz ->
            dynamicActivities.add(
                StudentActivityItem(
                    id = quiz.id,
                    subjectId = unit.subjectId,
                    subjectName = subject?.name ?: unit.subjectName,
                    title = quiz.title,
                    unitTitle = unit.unitTitle,
                    priority = "Alta",
                    isCompleted = bestScores.containsKey(quiz.id),
                    attemptsUsed = quiz.used,
                    maxAttempts = quiz.maxAttempts
                )
            )
        }
    }

    val distinctActivities = dynamicActivities.distinctBy { it.id }

    val visibleActivities = distinctActivities.filter { activity ->
        (selectedFilterSubjectId == "ALL" || activity.subjectId == selectedFilterSubjectId) &&
            when (selectedFilterStatus) {
                "Disponibles" -> canTake(activity.id)
                "Realizados" -> activity.isCompleted || activity.attemptsUsed > 0
                else -> true
            }
    }

    if (filterOpen) {
        var draftSubject by rememberSaveable { mutableStateOf(selectedFilterSubjectId) }
        var draftStatus by rememberSaveable { mutableStateOf(selectedFilterStatus) }
        AlertDialog(
            onDismissRequest = { filterOpen = false },
            title = { Text("Filtrar actividades") },
            text = {
                Column(
                    Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Asignatura", style = MaterialTheme.typography.titleSmall)
                    ActivityFilterChip("Todas las asignaturas", draftSubject == "ALL") { draftSubject = "ALL" }
                    subjects.forEach { subject ->
                        ActivityFilterChip(subject.name, draftSubject == subject.id) { draftSubject = subject.id }
                    }
                    Text("Estado", style = MaterialTheme.typography.titleSmall)
                    listOf("Disponibles", "Realizados", "Todos").forEach { status ->
                        ActivityFilterChip(status, draftStatus == status) { draftStatus = status }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedFilterSubjectId = draftSubject
                    selectedFilterStatus = draftStatus
                    filterOpen = false
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { filterOpen = false }) { Text("Cancelar") } }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KidsTopBar(
                section = "Apartado Actividades",
                title = "Mis actividades",
                color = KidOrange,
                trailing = {
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(onClick = { filterOpen = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filtrar actividades")
                    }
                }
            )
        },
        bottomBar = { StudentBottomBar(selected = 2, onNavigate = onNavigate) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            KidsSectionTitle("🏁 Evaluaciones y Quizzes")
            Text(
                "${subjects.firstOrNull { it.id == selectedFilterSubjectId }?.name ?: "Todas las asignaturas"} · $selectedFilterStatus",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            if (visibleActivities.isEmpty()) {
                Text("No hay actividades para este filtro.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                visibleActivities.forEach { act ->
                    val isAvailable = selectedFilterStatus != "Realizados" && canTake(act.id)
                    val bestScore = bestScores[act.id]

                    ActivityCard(
                        activity = act,
                        isAvailable = isAvailable,
                        bestScore = bestScore,
                        onAction = {
                            onSelectSubject(act.subjectId)
                            onSelectQuiz(act.id)
                            if (isAvailable) {
                                onNavigate(AppScreen.QUIZ_SESSION)
                            } else {
                                onNavigate(AppScreen.QUIZ_RESULT)
                            }
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun ActivityFilterChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable { onClick() },
        shape = RoundedCornerShape(50),
        color = if (isSelected) KidBlue else MaterialTheme.colorScheme.surface,
        border = BorderStroke(2.dp, KidBlue)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ActivityCard(
    activity: StudentActivityItem,
    isAvailable: Boolean,
    bestScore: Pair<Int, Int>?,
    onAction: () -> Unit
) {
    val style = kidSubjectStyle(activity.subjectName)
    val remaining = (activity.maxAttempts - activity.attemptsUsed).coerceAtLeast(0)
    Card(
        onClick = onAction,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surface, style.color, 0.21f)),
        border = BorderStroke(1.dp, style.color.copy(alpha = 0.78f))
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = style.color.copy(alpha = 0.36f)) {
                    Text(style.emoji, Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelLarge)
                }
                Text(activity.subjectName, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Text(
                    when {
                        isAvailable -> "Disponible"
                        activity.isCompleted || activity.attemptsUsed > 0 -> "Realizado"
                        else -> "Sin intentos"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAvailable) Color(0xFF08753D).let { green ->
                        if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF84E8A3) else green
                    } else MaterialTheme.colorScheme.error
                )
            }
            Text(activity.title, style = MaterialTheme.typography.titleSmall)
            if (activity.unitTitle.isNotBlank()) {
                Text("Unidad: ${activity.unitTitle}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    if (isAvailable) Text("$remaining de ${activity.maxAttempts} intentos disponibles",
                        style = MaterialTheme.typography.labelSmall)
                    if (bestScore != null) Text("Mejor resultado: ${bestScore.first}/${bestScore.second}",
                        style = MaterialTheme.typography.labelSmall)
                }
                KidsChip(
                    if (isAvailable) "Empezar ›" else "Ver resultado ›",
                    style.color.copy(alpha = 0.38f),
                    MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
@androidx.compose.ui.tooling.preview.Preview(name = "Estudiante · Actividades", showBackground = true)
@Composable
private fun StudentActivitiesPreview() {
    val subject = SubjectItem("preview", "Matemática", "", 0, 0xFF1565C0)
    val unit = UnitItem("unidad", subject.id, subject.name, 1, "Fracciones", "", 0,
        quizzes = mutableListOf(com.example.appcolegio.data.model.QuizItem("quiz", "Comparar fracciones", emptyList(), 3, 1)))
    MaterialTheme {
        StudentActivitiesScreen(listOf(subject), listOf(unit), emptyMap(), { true }, {}, {}, {})
    }
}
