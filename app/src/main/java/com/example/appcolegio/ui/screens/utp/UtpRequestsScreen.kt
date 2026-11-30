package com.example.appcolegio.ui.screens.utp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.appcolegio.data.model.SubjectItem
import com.example.appcolegio.data.model.UnitItem
import com.example.appcolegio.ui.AppScreen
import com.example.appcolegio.ui.screens.teacher.TeacherCard
import com.example.appcolegio.ui.screens.teacher.TeacherDanger
import com.example.appcolegio.ui.screens.teacher.TeacherInfo
import com.example.appcolegio.ui.screens.teacher.TeacherOk
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeader
import com.example.appcolegio.ui.screens.teacher.TeacherStatusPill
import com.example.appcolegio.ui.screens.teacher.TeacherSectionHeaderBar
import com.example.appcolegio.ui.theme.ThemeMode
import com.example.appcolegio.ui.screens.teacher.TeacherWarn

@Composable
fun UtpRequestsScreen(
    name: String,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onExit: () -> Unit,
    utpStatus: String,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    units: List<UnitItem> = emptyList(),
    subjects: List<SubjectItem> = emptyList(),
    onSelectRequest: (String) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    statusForRequest: (String) -> String = { utpStatus }
) {
    var selectedSubject by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedStatus by rememberSaveable { mutableStateOf<String?>("PENDIENTE") }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    val statuses = listOf(null to "Todos", "PENDIENTE" to "Pendientes",
        "AUTORIZADO" to "Autorizadas", "CAMBIOS_SOLICITADOS" to "Cambios solicitados", "RECHAZADO" to "Rechazadas")
    val latestUnits = units.filter { unit ->
        (selectedSubject == null || unit.subjectId == selectedSubject) &&
            (selectedStatus == null || statusForRequest(unit.id) == selectedStatus)
    }.sortedWith(
        compareByDescending<UnitItem> { it.createdAt.orEmpty() }.thenByDescending { it.id }
    )

    if (filterOpen) {
        var subjectDraft by rememberSaveable { mutableStateOf(selectedSubject) }
        var statusDraft by rememberSaveable { mutableStateOf(selectedStatus) }
        AlertDialog(
            onDismissRequest = { filterOpen = false },
            title = { Text("Filtrar solicitudes") },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    Text("Asignatura", style = MaterialTheme.typography.titleSmall)
                    FilterChip(selected = subjectDraft == null, onClick = { subjectDraft = null },
                        label = { Text("Todas las asignaturas") })
                    subjects.forEach { subject ->
                        FilterChip(selected = subjectDraft == subject.id, onClick = { subjectDraft = subject.id },
                            label = { Text(subject.name) })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Estado", style = MaterialTheme.typography.titleSmall)
                    statuses.forEach { (status, label) ->
                        FilterChip(selected = statusDraft == status, onClick = { statusDraft = status },
                            label = { Text(label) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedSubject = subjectDraft
                    selectedStatus = statusDraft
                    filterOpen = false
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { filterOpen = false }) { Text("Cancelar") } }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TeacherSectionHeaderBar(
                section = "Apartado UTP · Autorizar contenido",
                name = name,
                themeMode = themeMode,
                onThemeChange = onThemeChange,
                onExit = onExit
            )
        },
        bottomBar = { UtpBottomBar(selected = 0, onNavigate = onNavigate) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (loading || failed) {
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    Text("No se pudieron cargar las solicitudes.")
                    TextButton(onClick = onRetry) { Text("Reintentar") }
                }
                return@Column
            }
            TeacherSectionHeader(
                title = "Solicitudes recientes",
                caption = latestUnits.size.toString() + " " + if (latestUnits.size == 1) "solicitud" else "solicitudes"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "${subjects.firstOrNull { it.id == selectedSubject }?.name ?: "Todas las asignaturas"} · ${statuses.first { it.first == selectedStatus }.second}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                FilledTonalButton(onClick = { filterOpen = true }) { Text("Filtrar") }
            }
            Spacer(Modifier.height(12.dp))

            if (latestUnits.isEmpty()) {
                Text("No hay solicitudes que coincidan con los filtros.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            latestUnits.forEach { unit ->
                val subjectName = subjects.find { it.id == unit.subjectId }?.name ?: unit.subjectName
                RequestCard(
                    subjectName = subjectName,
                    unitTitle = "Unidad " + unit.unitNumber + ": " + unit.unitTitle,
                    status = statusForRequest(unit.id),
                    onClick = {
                        onSelectRequest(unit.id)
                        onNavigate(AppScreen.UTP_REVIEW)
                    }
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun RequestCard(subjectName: String, unitTitle: String, status: String, onClick: () -> Unit) {
    val isAutorizado = status == "AUTORIZADO"
    val isCambios = status == "CAMBIOS_SOLICITADOS"
    val statusColor = when {
        isAutorizado -> TeacherOk
        isCambios -> TeacherDanger
        else -> TeacherWarn
    }
    val statusText = when {
        isAutorizado -> "Autorizado"
        status == "RECHAZADO" -> "Rechazado"
        isCambios -> "Cambios solicitados"
        else -> "Pendiente"
    }

    TeacherCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeacherStatusPill(subjectName, TeacherInfo)
                TeacherStatusPill(statusText, statusColor)
            }
            Spacer(Modifier.height(10.dp))
            Text(unitTitle, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text("Revisar solicitud", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = UtpAccent)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = UtpAccent, modifier = Modifier.size(18.dp))
            }
        }
    }
}
