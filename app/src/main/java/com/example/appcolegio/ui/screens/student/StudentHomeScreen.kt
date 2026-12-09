package com.example.appcolegio.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.SubjectItem
import com.example.appcolegio.data.model.UnitItem
import com.example.appcolegio.data.model.UserProfile
import com.example.appcolegio.ui.AppScreen
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeaderBar
import com.example.appcolegio.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StudentHomeScreen(
    user: UserProfile,
    catalogLoading: Boolean = false,
    catalogError: Boolean = false,
    onRetryCatalog: () -> Unit = {},
    subjects: List<SubjectItem>,
    units: List<UnitItem> = emptyList(),
    onSelectQuiz: (String) -> Unit = {},
    onSelectUnit: (UnitItem) -> Unit = {},
    onSelectSubject: (String) -> Unit,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    val overall = when {
        units.isNotEmpty() -> units.map { it.progressPercent }.average().toInt()
        subjects.isNotEmpty() -> subjects.map { it.progressPercent }.average().toInt()
        else -> 0
    }
    val level = overall / 10 + 1
    val todayLabel = SimpleDateFormat("EEEE d 'de' MMMM 'de' yyyy", Locale("es", "CL"))
        .format(Date())
        .replaceFirstChar { it.uppercase() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TeacherSectionHeaderBar(
                section = "Apartado estudiante",
                name = user.name,
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                onExit = { onNavigate(AppScreen.PROFILE_SELECTION) }
            )
        },
        bottomBar = { StudentBottomBar(selected = 0, onNavigate = onNavigate) }
    ) { innerPadding ->
        if (catalogLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp
                    )
                    Text("Cargando contenido…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            if (catalogError) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No se pudieron cargar tus asignaturas.")
                    androidx.compose.material3.OutlinedButton(onClick = onRetryCatalog) { Text("Reintentar") }
                }
                return@Column
            }

            Card(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF174C9B), contentColor = Color.White)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(todayLabel, style = MaterialTheme.typography.labelMedium)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mi avance en el curso", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        KidsChip("⭐ Nivel $level", KidYellow, KidInk)
                    }
                    Text("$overall % completado", style = MaterialTheme.typography.headlineSmall)
                    KidsProgressBar(overall / 100f, KidYellow, Color(0xFF12366D), 12.dp)
                    Text(
                        if (overall >= 100) "¡Completaste el curso!" else "Lee y completa actividades para seguir avanzando.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // ---------- Contenido ----------
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KidsSectionTitle("🚀 Tus aventuras de aprendizaje")
                    Text(
                        text = "Ver todas ➔",
                        fontSize = 13.sp,
                        color = KidBlue,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.clickable { onNavigate(AppScreen.SUBJECTS_LIST) }
                    )
                }

                Spacer(Modifier.height(12.dp))

                subjects.take(4)
                    .chunked(2)
                    .forEach { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { subject ->
                                val unitCount = units.count { it.subjectId == subject.id }
                                SubjectCard(
                                    title = subject.name,
                                    subtitle = "$unitCount ${if (unitCount == 1) "unidad" else "unidades"}",
                                    percent = subject.progressPercent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = {
                                        onSelectSubject(subject.id)
                                        onNavigate(AppScreen.UNIT_DETAIL)
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                Spacer(Modifier.height(12.dp))
                KidsSectionTitle("📅 Para hoy")
                Spacer(Modifier.height(10.dp))

                val todayUnit = units.firstOrNull { unit ->
                    unit.contents.isNotEmpty() || unit.learningObjectives.isNotEmpty() || unit.interactiveContents.isNotEmpty()
                } ?: units.firstOrNull()

                if (todayUnit != null) {
                    val unit = todayUnit
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                onSelectSubject(unit.subjectId)
                                onSelectUnit(unit)
                                onNavigate(AppScreen.UNIT_DETAIL)
                            },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = KidOrange.copy(alpha = 0.14f)),
                        border = BorderStroke(2.dp, KidOrange),
                        elevation = CardDefaults.cardElevation(0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📚", fontSize = 36.sp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${unit.subjectName}: ${unit.unitTitle}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    unit.description.ifBlank { "Repasa los conceptos y contenidos de esta unidad." },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            KidsChip("Estudiar", KidBlue, Color.White)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun SubjectCard(
    title: String,
    subtitle: String,
    percent: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val style = kidSubjectStyle(title)

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(3.dp, style.color),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(style.color.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) { Text(style.emoji, fontSize = 28.sp) }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (percent >= 100) "🏆" else "$percent%",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = style.color
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column {
                Spacer(Modifier.height(10.dp))
                KidsProgressBar(percent / 100f, style.color, style.color.copy(alpha = 0.18f), 10.dp)
            }
        }
    }
}
