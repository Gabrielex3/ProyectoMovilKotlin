package com.example.appcolegio.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.InteractiveItem
import com.example.appcolegio.data.model.UnitItem
import com.example.appcolegio.ui.AppScreen

@Composable
fun DidacticContentScreen(
    interactive: InteractiveItem?,
    unit: UnitItem?,
    onNavigate: (AppScreen) -> Unit
) {
    val style = kidSubjectStyle(unit?.subjectName.orEmpty())
    val typeLabel = when (interactive?.type?.lowercase()) {
        "audio" -> "Audio guiado"
        "diagram" -> "Exploración visual"
        else -> "Simulación interactiva"
    }
    val typeEmoji = when (interactive?.type?.lowercase()) {
        "audio" -> "🎧"
        "diagram" -> "🧩"
        else -> "⚡"
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KidsTopBar(
                title = style.emoji + " " + (unit?.subjectName ?: "Asignatura"),
                subtitle = "Unidad " + (unit?.unitNumber ?: "") + " · Contenido interactivo",
                color = style.color,
                onBack = { onNavigate(AppScreen.UNIT_DETAIL) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = style.color),
                elevation = CardDefaults.cardElevation(7.dp)
            ) {
                Column(modifier = Modifier.padding(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(76.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(typeEmoji, fontSize = 42.sp)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(typeLabel.uppercase(), color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(
                                interactive?.title ?: "Recurso no disponible",
                                color = Color.White,
                                fontSize = 23.sp,
                                lineHeight = 27.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        interactive?.description?.ifBlank { "Explora este recurso para reforzar lo aprendido." }
                            ?: "Este recurso todavía no está disponible.",
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Explora este recurso", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                KidsChip(typeLabel, style.color, Color.White)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = style.color.copy(alpha = 0.10f)),
                border = BorderStroke(1.dp, style.color.copy(alpha = 0.3f))
            ) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(typeEmoji, fontSize = 40.sp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Listo para descubrir", fontWeight = FontWeight.ExtraBold, color = style.color)
                        Text("Observa, relaciona y comprueba lo aprendido en la unidad.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
                    }
                }
            }
            Text("Aprende haciendo", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, style.color.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    LearningStep("1", "Observa", "Mira los elementos y reconoce la idea principal.", style.color)
                    LearningStep("2", "Relaciona", "Conecta lo que ves con el contenido de la unidad.", style.color)
                    LearningStep("3", "Comprueba", "Explica con tus palabras qué descubriste.", style.color)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(style.color.copy(alpha = 0.10f))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.School, contentDescription = null, tint = style.color, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        "Unidad " + (unit?.unitNumber ?: "") + ": " + (unit?.unitTitle ?: "Aprendizaje"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Recurso de " + (unit?.subjectName ?: "la asignatura"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = { onNavigate(AppScreen.UNIT_DETAIL) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Volver a Unidad " + (unit?.unitNumber ?: ""))
            }
        }
    }
}

@Composable
private fun LearningStep(number: String, title: String, text: String, color: Color) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(shape = CircleShape, color = color, modifier = Modifier.size(32.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.ExtraBold, color = color)
            Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        }
    }
}
