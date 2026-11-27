package com.example.appcolegio.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.appcolegio.data.remote.*

@Composable
fun RemoteSchoolScreen(viewModel: RemoteSchoolViewModel) {
    val state by viewModel.state.collectAsState()
    val role = state.user?.role
    key(state.user?.id, role) {
        val navigation = rememberNavController()
        NavHost(navigation, startDestination = role ?: "login") {
            if (role == null) {
                composable("login") { SignIn(state, viewModel::login) }
            } else {
                composable(role) { RoleDashboard(role, state, viewModel) }
            }
        }
    }
}

@Composable
private fun SignIn(state: SchoolState, login: (String, String) -> Unit) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Page {
        Text("MPAZ PRO 6.º", style = MaterialTheme.typography.headlineLarge)
        Text("Escuela Escritora Marcela Paz")
        OutlinedTextField(username, { username = it }, label = { Text("Usuario") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Contraseña") },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth())
        Button(onClick = { login(username, password) },
            enabled = !state.busy && username.isNotBlank() && password.isNotBlank()) {
            Text("Iniciar sesión")
        }
        RequestStatus(state)
    }
}

@Composable
private fun RoleDashboard(role: String, state: SchoolState, model: RemoteSchoolViewModel) {
    var creating by rememberSaveable { mutableStateOf(false) }
    val content = state.content
    val quiz = state.quiz
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), model::saveReport)
    LaunchedEffect(state.report) {
        if (state.report != null) save.launch("informe-pedagogico.json")
    }
    BackHandler(enabled = creating || content != null) {
        if (!state.busy) {
            when {
                creating -> creating = false
                quiz != null -> model.closeQuiz()
                else -> model.closeDetail()
            }
        }
    }
    Page {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(when (role) {
                    "DOCENTE" -> "Docente"
                    "ESTUDIANTE" -> "Estudiante"
                    else -> "UTP"
                }, style = MaterialTheme.typography.headlineSmall)
                Text(state.user?.username.orEmpty())
            }
            TextButton(onClick = model::logout, enabled = !state.busy) { Text("Cerrar sesión") }
        }
        RequestStatus(state)
        when {
            creating && role == "DOCENTE" -> {
                TextButton(onClick = { creating = false }, enabled = !state.busy) { Text("Volver") }
                ContentForm(state.subjects, state.busy) { request ->
                    model.create(request) { creating = false }
                }
            }
            quiz != null && role == "ESTUDIANTE" -> StudentQuiz(quiz, state, model)
            content != null -> ContentDetail(content, role, state.busy, model)
            else -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = model::refresh, enabled = !state.busy) { Text("Actualizar") }
                    if (role == "DOCENTE") Button(onClick = { creating = true }, enabled = !state.busy) {
                        Text("Crear contenido")
                    }
                }
                if (state.contents.isEmpty() && !state.busy) Text("No hay contenidos disponibles.")
                state.subjects.forEach { subject ->
                    val contents = state.contents.filter { it.subjectId == subject.id }
                    if (contents.isNotEmpty()) {
                        Text(subject.nombre, style = MaterialTheme.typography.titleLarge)
                        Text(subject.subtitulo)
                        contents.forEach { item ->
                            OutlinedButton(onClick = { model.selectContent(item.id) },
                                enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    Text(item.titulo)
                                    if (role != "ESTUDIANTE") Text(statusLabel(item.estado))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentDetail(content: ApiContent, role: String, busy: Boolean, model: RemoteSchoolViewModel) {
    var notes by rememberSaveable(content.id) { mutableStateOf(content.observaciones.orEmpty()) }
    Row {
        TextButton(onClick = model::closeDetail, enabled = !busy) { Text("Volver") }
        TextButton(onClick = model::refresh, enabled = !busy) { Text("Actualizar") }
    }
    Text(content.titulo, style = MaterialTheme.typography.headlineSmall)
    Text(content.descripcion)
    if (role != "ESTUDIANTE") {
        Text(statusLabel(content.estado))
        content.observaciones?.takeIf { it.isNotBlank() }?.let { Text(it) }
    }
    content.objetivos.orEmpty().forEach { Text(it.code + " · " + it.description) }
    (content.recursos.orEmpty() + content.interactivos.orEmpty()).forEach { item ->
        Text(item.title, style = MaterialTheme.typography.titleMedium)
        Text(item.bodyText ?: item.description.orEmpty())
    }
    when (role) {
        "UTP" -> {
            OutlinedTextField(notes, { notes = it }, label = { Text("Observaciones") },
                modifier = Modifier.fillMaxWidth(), enabled = !busy)
            Button(onClick = { model.review(content, "AUTORIZADO", notes) }, enabled = !busy) { Text("Autorizar") }
            OutlinedButton(onClick = { model.review(content, "CAMBIOS_SOLICITADOS", notes) },
                enabled = !busy) { Text("Solicitar cambios") }
            OutlinedButton(onClick = { model.review(content, "RECHAZADO", notes) }, enabled = !busy) { Text("Rechazar") }
        }
        "DOCENTE" -> {
            content.quizzes.orEmpty().forEach { quiz -> key(quiz.id, quiz.max) {
                var limit by rememberSaveable { mutableStateOf(quiz.max.toString()) }
                Text(quiz.titulo, style = MaterialTheme.typography.titleMedium)
                NumberField(limit, { limit = it }, "Máximo de intentos")
                val number = limit.toIntOrNull()
                OutlinedButton(onClick = { number?.let { model.limit(content, quiz, it) } },
                    enabled = !busy && number != null && number >= 1) { Text("Guardar límite") }
            } }
            Button(onClick = { model.validate(content) }, enabled = !busy) { Text("Validar informe pedagógico") }
            OutlinedButton(onClick = { model.download(content) }, enabled = !busy) { Text("Descargar informe") }
        }
        "ESTUDIANTE" -> content.quizzes.orEmpty().forEach { quiz ->
            Text(quiz.titulo, style = MaterialTheme.typography.titleMedium)
            Text("Intentos realizados ${quiz.used} / ${quiz.max}")
            Button(onClick = { model.startQuiz(quiz) }, enabled = !busy && quiz.used < quiz.max) {
                Text(if (quiz.used < quiz.max) "Responder actividad" else "Límite alcanzado")
            }
        }
    }
}

@Composable
private fun StudentQuiz(quiz: ApiQuiz, state: SchoolState, model: RemoteSchoolViewModel) {
    val answers = remember(quiz.id) { mutableStateMapOf<Int, Int>() }
    TextButton(onClick = model::closeQuiz, enabled = !state.busy) { Text("Volver al contenido") }
    Text(quiz.titulo, style = MaterialTheme.typography.headlineSmall)
    Text("Intentos realizados ${quiz.used} / ${quiz.max}")
    val result = state.result
    if (result != null) {
        Text("Puntaje ${result.puntaje} / ${result.total}", style = MaterialTheme.typography.headlineSmall)
    } else {
        state.questions.forEach { question ->
            Text(question.title, style = MaterialTheme.typography.titleMedium)
            Text(question.contextText)
            question.options.forEachIndexed { index, option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = answers[question.id] == index,
                        onClick = { answers[question.id] = index }, enabled = !state.busy)
                    Text(option)
                }
            }
        }
        Button(onClick = { model.submit(quiz, answers.toMap()) }, enabled =
            !state.busy && quiz.used < quiz.max && state.questions.isNotEmpty() && answers.size == state.questions.size) {
            Text("Enviar respuestas")
        }
    }
}

@Composable
private fun ContentForm(subjects: List<ApiSubject>, busy: Boolean, submit: (NewContent) -> Unit) {
    var subject by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("1") }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var quiz by rememberSaveable { mutableStateOf("") }
    var limit by rememberSaveable { mutableStateOf("3") }
    var question by rememberSaveable { mutableStateOf("") }
    var optionA by rememberSaveable { mutableStateOf("") }
    var optionB by rememberSaveable { mutableStateOf("") }
    var optionC by rememberSaveable { mutableStateOf("") }
    var optionD by rememberSaveable { mutableStateOf("") }
    var correct by rememberSaveable { mutableIntStateOf(0) }
    val questions = remember { mutableStateListOf<NewQuestion>() }
    val quizzes = remember { mutableStateListOf<NewQuiz>() }
    val options = listOf(optionA, optionB, optionC, optionD)
    val max = limit.toIntOrNull()
    val unitNumber = unit.toIntOrNull()
    Text("Nuevo contenido", style = MaterialTheme.typography.headlineSmall)
    Text("Asignatura")
    subjects.forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = subject == item.id, onClick = { subject = item.id })
            Text(item.nombre)
        }
    }
    NumberField(unit, { unit = it }, "Número de unidad")
    Field(title, { title = it }, "Título del contenido")
    Field(description, { description = it }, "Descripción")
    quizzes.forEach { Text(it.title + " · " + it.maxIntentos + " intentos") }
    Text("Actividad", style = MaterialTheme.typography.titleLarge)
    Field(quiz, { quiz = it }, "Título del quiz")
    NumberField(limit, { limit = it }, "Máximo de intentos del quiz")
    questions.forEach { Text(it.contextText) }
    Field(question, { question = it }, "Pregunta")
    Field(optionA, { optionA = it }, "Opción A")
    Field(optionB, { optionB = it }, "Opción B")
    Field(optionC, { optionC = it }, "Opción C")
    Field(optionD, { optionD = it }, "Opción D")
    Text("Respuesta correcta")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("A", "B", "C", "D").forEachIndexed { index, letter ->
            FilterChip(selected = correct == index, onClick = { correct = index }, label = { Text(letter) })
        }
    }
    OutlinedButton(onClick = {
        questions.add(NewQuestion(question.trim(), question.trim(), options.map(String::trim), correct))
        question = ""; optionA = ""; optionB = ""; optionC = ""; optionD = ""; correct = 0
    }, enabled = !busy && question.isNotBlank() && options.all { it.isNotBlank() }) { Text("Agregar pregunta") }
    OutlinedButton(onClick = {
        if (max != null) quizzes.add(NewQuiz(quiz.trim(), max, questions.toList()))
        questions.clear()
        quiz = ""
    }, enabled = !busy && quiz.isNotBlank() && questions.isNotEmpty() && max != null && max >= 1) { Text("Agregar quiz") }
    Button(onClick = {
        if (unitNumber != null) submit(NewContent(subject, unitNumber, title.trim(), description.trim(), quizzes.toList()))
    }, enabled = !busy && subject.isNotBlank() && title.isNotBlank() && description.isNotBlank() &&
        unitNumber != null && unitNumber >= 1 && quizzes.isNotEmpty() && quiz.isBlank() && questions.isEmpty() && question.isBlank()) {
        Text("Enviar a UTP")
    }
}

@Composable
private fun NumberField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, { next -> if (next.all(Char::isDigit)) onChange(next) },
        label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(value, onChange, label = { Text(label) }, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun RequestStatus(state: SchoolState) {
    if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    state.message?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).systemBarsPadding().imePadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content
    )
}

private fun statusLabel(status: String) = when (status) {
    "AUTORIZADO" -> "Autorizado"
    "RECHAZADO" -> "Rechazado"
    "CAMBIOS_SOLICITADOS" -> "Cambios solicitados"
    else -> "Pendiente"
}
