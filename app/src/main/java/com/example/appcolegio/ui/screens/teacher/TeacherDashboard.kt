package com.example.appcolegio.ui.screens.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.appcolegio.data.model.UnitItem
import com.example.appcolegio.data.remote.CourseProgress
import com.example.appcolegio.ui.AppScreen
import com.example.appcolegio.ui.MainViewModel
import com.example.appcolegio.ui.theme.ThemeMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.example.appcolegio.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TeacherDashboard(page: AppScreen, viewModel: MainViewModel, navigate: (AppScreen) -> Unit) {
    val themeMode by viewModel.themeMode.collectAsState()
    val home = page == AppScreen.TEACHER_HOME
    val course = page == AppScreen.TEACHER_COURSE
    val quizzes = page == AppScreen.TEACHER_QUIZZES
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var units by remember { mutableStateOf(emptyList<UnitItem>()) }
    var progress by remember { mutableStateOf(emptyList<CourseProgress>()) }
    var subject by remember { mutableStateOf<String?>(null) }
    var pendingFile by remember { mutableStateOf<ByteArray?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val bytes = pendingFile
        pendingFile = null
        if (uri != null && bytes != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
                }
                snackbar.showSnackbar("Informe descargado con éxito")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                snackbar.showSnackbar("No se pudo guardar el archivo")
            }
        }
    }

    fun action(failure: String, run: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                run()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                scope.launch { snackbar.showSnackbar(failure) }
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(page, reload) {
        loading = true
        error = false
        try {
            if (home || course) progress = viewModel.courseProgress() else units = viewModel.loadTeacherUnits()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = true
        } finally {
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TeacherSectionHeaderBar(
                section = when {
                    home -> "Apartado docente"
                    course -> "Apartado Curso"
                    quizzes -> "Apartado Quizzes"
                    else -> "Apartado Informes"
                },
                name = viewModel.defaultProfiles().firstOrNull()?.name.orEmpty(),
                themeMode = themeMode,
                onThemeChange = viewModel::setThemeMode,
                onExit = { navigate(AppScreen.PROFILE_SELECTION) }
            )
        },
        bottomBar = { TeacherBottomBar(if (home) 0 else if (course) 4 else if (quizzes) 3 else 2, navigate) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when {
                home -> {
                    item {
                        Spacer(Modifier.height(12.dp))
                        TeacherQuickActions(navigate)
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text("Resumen del curso", style = MaterialTheme.typography.titleLarge)
                    }
                    when {
                        loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        error -> item { TextButton(onClick = { reload++ }) { Text("Reintentar carga del resumen") } }
                        progress.isEmpty() -> item { Text("Aún no hay progreso de unidades autorizadas para mostrar.") }
                        else -> {
                            item { CourseOverview(progress) }
                            item { Text("Avance por asignatura", style = MaterialTheme.typography.titleMedium) }
                            items(progress.groupBy { it.asignatura }.toSortedMap().entries.toList(), key = { it.key }) { (name, rows) ->
                                OutlinedCard(Modifier.fillMaxWidth()) {
                                    SubjectProgressRow(name, rows, Modifier.padding(14.dp))
                                }
                            }
                        }
                    }
                }
                loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                error -> item { Button(onClick = { reload++ }) { Text("Error al cargar · Reintentar") } }
                course -> {
                    item { DashboardBanner(progressLabel(progress), "Progreso total del curso") }
                    if (progress.isEmpty()) item { Text("Todavía no hay unidades autorizadas o estudiantes.") }
                    progress.groupBy { it.asignatura }.forEach { (name, rows) ->
                        item { ProgressCard(name, rows) }
                    }
                    if (progress.isNotEmpty()) item { Text("Avance por estudiante", style = MaterialTheme.typography.titleLarge) }
                    items(progress.groupBy { it.estudiante }.entries.toList(), key = { it.key }) { (student, rows) ->
                        ExpandableStudentProgress(student, rows)
                    }
                }
                quizzes -> {
                    item { DashboardBanner("Evaluaciones", "Selecciona una asignatura para editar los intentos por quiz.") }
                    item { Button(onClick = { navigate(AppScreen.CREATE_QUIZ) }, modifier = Modifier.fillMaxWidth()) { Text("Crear quiz") } }
                    if (units.isEmpty()) item { Text("Crea una unidad para empezar a gestionar sus quizzes.") }
                    items(units.distinctBy { it.subjectId }, key = { it.subjectId }) { unit ->
                        val count = units.filter { it.subjectId == unit.subjectId }.sumOf { it.quizzes.size }
                        DashboardLink(unit.subjectName, if (count == 1) "1 quiz" else "$count quizzes") { subject = unit.subjectId }
                    }
                }
                else -> {
                    item { DashboardBanner("Informes por unidad", "Valida el informe antes de descargarlo.") }
                    if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (units.isEmpty()) item { Text("Todavía no tienes unidades para generar informes.") }
                    units.groupBy { it.subjectName }.toSortedMap().forEach { (subjectName, subjectUnits) ->
                        item { Text(subjectName, style = MaterialTheme.typography.titleLarge) }
                        items(subjectUnits.sortedBy { it.unitNumber }, key = { it.id }) { unit ->
                            TeacherCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Unidad ${unit.unitNumber} · ${unit.unitTitle}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        if (unit.reportValidated) "Validado" else "No validado",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (unit.reportValidated) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(enabled = !busy, onClick = {
                                            action("No se pudo validar el informe") {
                                                viewModel.validateReport(unit.id)
                                                units = units.map { if (it.id == unit.id) it.copy(reportValidated = true) else it }
                                                scope.launch { snackbar.showSnackbar("Informe validado") }
                                            }
                                        }) { Text(if (unit.reportValidated) "Actualizar" else "Validar") }
                                        FilledTonalButton(enabled = unit.reportValidated && !busy && pendingFile == null, onClick = {
                                            action("No se pudo descargar el informe") {
                                                pendingFile = viewModel.downloadReport(unit.id)
                                                saveFile.launch("informe-unidad-${unit.unitNumber}.txt")
                                            }
                                        }) { Text("Descargar TXT") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    subject?.let { id ->
        val selected = units.filter { it.subjectId == id }
        AlertDialog(
            onDismissRequest = { if (!busy) subject = null },
            title = { Text(selected.firstOrNull()?.subjectName.orEmpty()) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val entries = selected.flatMap { unit -> unit.quizzes.map { unit.unitTitle to it } }
                    if (entries.isEmpty()) item { Text("Esta asignatura todavía no tiene quizzes.") }
                    items(entries, key = { it.second.id }) { (unitTitle, quiz) ->
                        var limit by remember(quiz.maxAttempts) { mutableStateOf(quiz.maxAttempts.toString()) }
                        val value = limit.toIntOrNull()
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(unitTitle, style = MaterialTheme.typography.labelMedium)
                        Text(quiz.title, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = limit, onValueChange = { limit = it.filter(Char::isDigit) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Máximo de intentos") }, singleLine = true, enabled = !busy,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Button(enabled = !busy && value != null && value > 0 && value != quiz.maxAttempts,
                            onClick = {
                                val newLimit = value ?: return@Button
                                action("No se pudo guardar el límite") {
                                    viewModel.setQuizAttempts(quiz.id, newLimit)
                                    units = units.map { unit ->
                                        unit.copy(quizzes = unit.quizzes.map {
                                            if (it.id == quiz.id) it.copy(maxAttempts = newLimit) else it
                                        }.toMutableList())
                                    }
                                }
                            }) { Text("Guardar intentos") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = { subject = null }) { Text("Cerrar") } }
        )
    }
}

@Composable
private fun DashboardBanner(title: String, subtitle: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DashboardLink(title: String, description: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium)
            }
            Text("›", Modifier.padding(start = 12.dp), style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun CourseOverview(rows: List<CourseProgress>) {
    val progress = progressFraction(rows)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Avance general", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text("${(progress * 100).toInt()} %", style = MaterialTheme.typography.headlineSmall)
            }
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(
                "${rows.map { it.estudiante }.distinct().size} estudiantes · ${rows.map { it.asignatura }.distinct().size} asignaturas",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun ExpandableStudentProgress(student: String, rows: List<CourseProgress>) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(student, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text("${(progressFraction(rows) * 100).toInt()} %", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary)
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Ocultar asignaturas" else "Mostrar asignaturas"
            )
        }
        if (expanded) {
            HorizontalDivider()
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.groupBy { it.asignatura }.toSortedMap().forEach { (subject, subjectRows) ->
                    SubjectProgressRow(subject, subjectRows)
                }
            }
        }
    }
}

@Composable
private fun SubjectProgressRow(title: String, rows: List<CourseProgress>, modifier: Modifier = Modifier) {
    val progress = progressFraction(rows)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text("${(progress * 100).toInt()} %", style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
}

private fun progressFraction(rows: List<CourseProgress>): Float {
    val total = rows.sumOf { it.total }
    if (total <= 0) return 0f
    return rows.sumOf { it.completados.coerceIn(0, it.total) }.toFloat() / total
}

@Composable
private fun ProgressCard(title: String, rows: List<CourseProgress>) {
    val total = rows.sumOf { it.total }
    val completed = rows.sumOf { it.completados.coerceIn(0, it.total) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(
                progress = { if (total > 0) completed.toFloat() / total else 0f },
                modifier = Modifier.fillMaxWidth()
            )
            Text(progressLabel(rows), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun TeacherQuickActions(navigate: (AppScreen) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickAction("Curso", "Avance y estudiantes", Icons.Default.School, CardDefaults.cardColors(colors.primaryContainer, colors.onPrimaryContainer), Modifier.weight(1f)) { navigate(AppScreen.TEACHER_COURSE) }
            QuickAction("Asignar", "Contenidos por unidad", Icons.AutoMirrored.Filled.Assignment, CardDefaults.cardColors(colors.secondaryContainer, colors.onSecondaryContainer), Modifier.weight(1f)) { navigate(AppScreen.CONTENT_ASSIGNMENT) }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickAction("Quizzes", "Evaluaciones e intentos", Icons.Default.Quiz, CardDefaults.cardColors(colors.tertiaryContainer, colors.onTertiaryContainer), Modifier.weight(1f)) { navigate(AppScreen.TEACHER_QUIZZES) }
            QuickAction("Informes", "Validar y descargar", Icons.Default.Analytics, CardDefaults.cardColors(colors.surfaceVariant, colors.onSurfaceVariant), Modifier.weight(1f)) { navigate(AppScreen.PEDAGOGICAL_REPORT) }
        }
    }
}

@Composable
private fun QuickAction(title: String, description: String, icon: ImageVector, colors: CardColors, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.fillMaxHeight(), colors = colors, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun TeacherSectionHeaderBar(
    section: String,
    name: String,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onExit: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(if (onBack == null) 10.dp else 16.dp),
                color = if (onBack == null) androidx.compose.ui.graphics.Color.White
                else MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                if (onBack == null) {
                    Image(
                        painter = painterResource(R.drawable.logoapp),
                        contentDescription = null,
                        modifier = Modifier.size(52.dp)
                    )
                } else {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Escuela Escritora Marcela Paz", style = MaterialTheme.typography.titleMedium)
                Text(section, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (name.isNotBlank()) Text("Hola, ${name.trim()}", style = MaterialTheme.typography.bodyMedium)
            }
            Box {
                var expanded by remember { mutableStateOf(false) }
                FilledTonalIconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "Configuración")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf(
                        ThemeMode.SYSTEM to "Tema del sistema",
                        ThemeMode.LIGHT to "Modo claro",
                        ThemeMode.DARK to "Modo oscuro"
                    ).forEach { (mode, label) ->
                        DropdownMenuItem(
                            text = { Text(if (themeMode == mode) "✓  $label" else label) },
                            onClick = {
                                onThemeChange(mode)
                                expanded = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Cerrar sesión", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            expanded = false
                            onExit()
                        }
                    )
                }
            }
        }
    }
}

private fun progressLabel(rows: List<CourseProgress>): String {
    val total = rows.sumOf { it.total }
    if (total == 0L) return "0 %"
    val completed = rows.sumOf { it.completados.coerceIn(0, it.total) }
    return "${completed * 100 / total} % ($completed/$total)"
}
