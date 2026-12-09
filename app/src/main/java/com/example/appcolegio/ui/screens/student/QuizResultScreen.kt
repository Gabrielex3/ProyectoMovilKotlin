package com.example.appcolegio.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.QuizQuestion

@Composable
fun QuizResultScreen(
    evaluationTitle: String,
    unitTitle: String,
    returnLabel: String,
    score: Int,
    total: Int,
    questions: List<QuizQuestion>,
    attemptsLeft: Int,
    onRetry: () -> Unit,
    onReturn: () -> Unit
) {
    val incorrectCount = maxOf(0, total - score)
    val percentage = if (total > 0) (score * 100) / total else 0
    val (resultBackground, resultText) = when (percentage) {
        in 0..39 -> Color(0xFF9A252D) to Color.White
        in 40..59 -> Color(0xFFFFD65A) to Color(0xFF332500)
        else -> Color(0xFF16653A) to Color.White
    }
    val stars = when {
        percentage >= 80 -> 3
        percentage >= 50 -> 2
        percentage > 0 -> 1
        else -> 0
    }
    val (emoji, headline) = when {
        percentage >= 80 -> "🏆" to "¡Excelente trabajo!"
        percentage >= 50 -> "🎉" to "¡Buen trabajo!"
        else -> "💪" to "¡Sigue intentando!"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            KidsTopBar(
                section = "",
                compact = true,
                title = evaluationTitle,
                subtitle = unitTitle,
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        )
                    )
                )
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = resultBackground, contentColor = resultText)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(emoji, style = MaterialTheme.typography.headlineSmall)
                        Column(Modifier.weight(1f)) {
                            Text(headline, style = MaterialTheme.typography.titleMedium)
                            Text("$score buenas · $incorrectCount malas",
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("$percentage%", style = MaterialTheme.typography.titleLarge)
                    }
                    Text("⭐".repeat(stars) + "☆".repeat(3 - stars), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (attemptsLeft > 0) "Intentos disponibles: $attemptsLeft" else "Sin intentos disponibles",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (attemptsLeft > 0) {
                Spacer(Modifier.height(12.dp))
                Text("Podrás revisar tus respuestas cuando ya no tengas intentos disponibles.",
                    style = MaterialTheme.typography.bodyMedium)
            }

            val reviewQuestions = if (attemptsLeft == 0) questions else emptyList()
            if (reviewQuestions.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Revisa tus respuestas", modifier = Modifier.align(Alignment.Start),
                    style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
            }

            reviewQuestions.forEachIndexed { index, q ->
                AnswerReviewCard(
                    number = index + 1,
                    question = q.contextText,
                    selectedAnswer = q.userSelectedIndex?.let { q.options.getOrNull(it) },
                    correctAnswer = q.options.getOrNull(q.correctIndex),
                    isCorrect = q.userSelectedIndex != null && q.userSelectedIndex == q.correctIndex
                )
                Spacer(Modifier.height(6.dp))
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onReturn,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(2.dp, KidBlue)
                ) {
                    Text(returnLabel, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                }

                if (attemptsLeft > 0) {
                    Button(
                        onClick = { onRetry() },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = KidOrange)
                    ) {
                        Text("🔁 Reintentar ($attemptsLeft)", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AnswerReviewCard(
    number: Int,
    question: String,
    selectedAnswer: String?,
    correctAnswer: String?,
    isCorrect: Boolean
) {
    val accent = if (isCorrect) KidGreen else KidRed
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$number", color = Color.White, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Pregunta $number",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Spacer(Modifier.weight(1f))
                KidsChip(
                    text = if (isCorrect) "✅ Correcta" else "❌ Incorrecta",
                    bg = accent,
                    fg = Color.White
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = question,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            AnswerLine("Tu respuesta", selectedAnswer ?: "Sin respuesta", if (isCorrect) KidGreen else KidRed)
            if (!isCorrect) {
                Spacer(Modifier.height(6.dp))
                AnswerLine("Respuesta correcta", correctAnswer ?: "No disponible", KidGreen)
            }
        }
    }
}

@Composable
private fun AnswerLine(label: String, value: String, color: Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
            Text(value, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun ResultAnswerItem(
    number: Int,
    title: String,
    subtitle: String,
    isCorrect: Boolean
) {
    val accent = if (isCorrect) KidGreen else KidRed

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f)),
        border = BorderStroke(2.dp, accent),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Text("$number", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                Text("Respuesta correcta: $subtitle", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(if (isCorrect) "✅" else "❌", fontSize = 26.sp)
        }
    }
}
