package com.example.appcolegio.ui

import android.app.Application
import android.content.ContentValues
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.appcolegio.data.remote.*
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

data class SchoolState(
    val user: LoginResponse? = null,
    val subjects: List<ApiSubject> = emptyList(),
    val contents: List<ApiContent> = emptyList(),
    val content: ApiContent? = null,
    val quiz: ApiQuiz? = null,
    val questions: List<ApiQuestion> = emptyList(),
    val result: ApiResult? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val report: ByteArray? = null
)

class RemoteSchoolViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RemoteSchoolRepository(
        application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        if (Build.FINGERPRINT.startsWith("generic") || Build.MODEL.contains("sdk_gphone")) {
            "http://localhost:8080/"
        } else "http://localhost:8080/"
    )
    private val api = repository.api
    private val mutableState = MutableStateFlow(SchoolState())
    val state = mutableState.asStateFlow()

    private fun request(action: suspend () -> Unit) {
        if (state.value.busy) return
        mutableState.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                action()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val message = when (error) {
                    is HttpException -> when (error.code()) {
                        400 -> "Revisa los datos ingresados."
                        401 -> "Usuario o contraseña incorrectos."
                        403 -> "Operación no permitida. Actualiza el contenido para revisar su estado y los intentos."
                        404 -> "El recurso ya no está disponible o el informe aún no se ha validado."
                        else -> "La API devolvió un error HTTP " + error.code() + "."
                    }
                    is IOException -> "No se pudo completar la operación. Revisa la conexión con el backend."
                    else -> "No se pudo procesar la respuesta de la API."
                }
                mutableState.update { it.copy(message = message) }
            } finally {
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    fun login(username: String, password: String) = request {
        val user = repository.login(username.trim(), password)
        if (user.role !in setOf("DOCENTE", "UTP", "ESTUDIANTE")) {
            repository.logout()
            mutableState.update { it.copy(message = "La cuenta no tiene un rol compatible.") }
            return@request
        }
        mutableState.update { it.copy(user = user) }
        loadCatalog()
    }

    fun logout() {
        if (state.value.busy) return
        repository.logout()
        mutableState.value = SchoolState()
    }

    private suspend fun loadCatalog() {
        val subjects = api.subjects()
        val contents = api.contents()
        mutableState.update { it.copy(subjects = subjects, contents = contents) }
    }

    fun refresh() = request {
        loadCatalog()
        state.value.content?.let { current ->
            mutableState.update { it.copy(quiz = null, result = null) }
            val updated = api.content(current.id)
            mutableState.update { it.copy(content = updated) }
        }
    }

    fun selectContent(id: String) = request {
        val content = api.content(id)
        mutableState.update { it.copy(content = content, quiz = null, result = null) }
    }

    fun closeDetail() {
        if (state.value.busy) return
        mutableState.update { it.copy(content = null, quiz = null, result = null, message = null) }
    }

    fun create(content: NewContent, onSaved: () -> Unit) = request {
        api.create(content)
        onSaved()
        loadCatalog()
    }

    fun review(content: ApiContent, status: String, notes: String) = request {
        api.review(content.id, ReviewContent(status, notes.ifBlank { null }))
        val updated = api.content(content.id)
        mutableState.update { it.copy(content = updated) }
        loadCatalog()
    }

    fun limit(content: ApiContent, quiz: ApiQuiz, max: Int) = request {
        api.limit(quiz.id, AttemptLimit(max))
        val updated = api.content(content.id)
        mutableState.update { it.copy(content = updated) }
    }

    fun startQuiz(quiz: ApiQuiz) = request {
        if (quiz.used >= quiz.max) return@request
        val questions = api.questions(quiz.id)
        mutableState.update { it.copy(quiz = quiz, questions = questions, result = null) }
    }

    fun closeQuiz() {
        if (state.value.busy) return
        mutableState.update { it.copy(quiz = null, questions = emptyList(), result = null) }
    }

    fun submit(quiz: ApiQuiz, answers: Map<Int, Int>) = request {
        if (quiz.used >= quiz.max || state.value.result != null) return@request
        val result = api.submit(quiz.id, QuizSubmission(answers))
        mutableState.update { it.copy(result = result, quiz = quiz.copy(used = result.intento)) }
        state.value.content?.let { current ->
            val updated = api.content(current.id)
            mutableState.update { it.copy(content = updated) }
        }
    }

    fun validate(content: ApiContent) = request {
        api.validate(content.id)
        mutableState.update { it.copy(message = "Informe validado.") }
    }

    fun download(content: ApiContent) = request {
        val bytes = withContext(Dispatchers.IO) { api.download(content.id).use { it.bytes() } }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            mutableState.update { it.copy(report = bytes) }
            return@request
        }
        withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "informe-${content.id}.json")
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("No se pudo crear el archivo")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IOException("No se pudo abrir el archivo")
                resolver.update(uri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null)
            } catch (error: Exception) {
                resolver.delete(uri, null, null)
                throw error
            }
        }
        mutableState.update { it.copy(message = "Informe guardado en Descargas.") }
    }

    fun saveReport(uri: android.net.Uri?) = request {
        val bytes = state.value.report ?: return@request
        mutableState.update { it.copy(report = null) }
        if (uri == null) return@request
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IOException("No se pudo guardar el archivo")
        }
        mutableState.update { it.copy(message = "Informe guardado.") }
    }
}
