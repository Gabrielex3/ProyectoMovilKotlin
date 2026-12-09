package com.example.appcolegio.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.appcolegio.data.model.*
import com.example.appcolegio.data.repository.AppRepository
import com.example.appcolegio.data.remote.LoginRequest
import com.example.appcolegio.data.remote.NewContent
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.example.appcolegio.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _selectedSubjectId = MutableStateFlow("SUBJ_1")
    val selectedSubjectId: StateFlow<String> = _selectedSubjectId.asStateFlow()

    private val _currentQuizId = MutableStateFlow("DEFAULT_QUIZ")
    val currentQuizId: StateFlow<String> = _currentQuizId.asStateFlow()

    private val _selectedInteractive = MutableStateFlow<InteractiveItem?>(null)
    val selectedInteractive: StateFlow<InteractiveItem?> = _selectedInteractive.asStateFlow()

    private val _selectedUnitId = MutableStateFlow<String?>(null)
    val selectedUnitId: StateFlow<String?> = _selectedUnitId.asStateFlow()

    private val _progressVersion = MutableStateFlow(0)
    val progressVersion: StateFlow<Int> = _progressVersion.asStateFlow()

    fun selectUnit(unit: UnitItem) {
        _selectedUnitId.value = unit.id
        _selectedSubjectId.value = unit.subjectId
        markProgress(unit.id, "OPEN", unit.id)
    }

    fun selectInteractive(unit: UnitItem, item: InteractiveItem) {
        selectUnit(unit)
        _selectedInteractive.value = item
        markProgress(unit.id, "INTERACTIVE", item.id)
    }

    fun markStudy(unit: UnitItem, contentId: String) = markProgress(unit.id, "STUDY", contentId)

    private fun markProgress(contentId: String, type: String, elementId: String) {
        viewModelScope.launch {
            runCatching {
                repository.markProgress(contentId, type, elementId)
                repository.refresh()
                _progressVersion.value += 1
            }
        }
    }

    fun selectedInteractiveUnit(): UnitItem? =
        _selectedUnitId.value?.let { id -> repository.getAllUnits().find { it.id == id } }

    private val _currentUsername = MutableStateFlow("alumno1")
    val currentUsername: StateFlow<String> = _currentUsername.asStateFlow()

    private val _utpStatusState = MutableStateFlow(repository.getUtpStatus())
    val utpStatusState: StateFlow<UtpApprovalState> = _utpStatusState.asStateFlow()
    private val _selectedUtpRequestId = MutableStateFlow<String?>(null)
    fun selectUtpRequest(id: String) { _selectedUtpRequestId.value = id }
    fun selectedReviewUnit() = getAllUnits().find { it.id == _selectedUtpRequestId.value }
    suspend fun loadSelectedReviewUnit() = selectedReviewUnit()?.let { repository.loadReviewUnit(it) }
    fun getUtpStatusForRequest(id: String) = getAllUnits().find { it.id == id }?.approvalStatus.orEmpty()

    private val _assignmentConfigState = MutableStateFlow(repository.getAssignmentConfig())
    val assignmentConfigState: StateFlow<AssignmentConfig> = _assignmentConfigState.asStateFlow()

    private val _quizResultScore = MutableStateFlow(3)
    val quizResultScore: StateFlow<Int> = _quizResultScore.asStateFlow()

    private val _quizTotalQuestions = MutableStateFlow(5)
    val quizTotalQuestions: StateFlow<Int> = _quizTotalQuestions.asStateFlow()

    private var submitting = false

    private val _answeredQuestionsState = MutableStateFlow<List<QuizQuestion>>(emptyList())
    val answeredQuestionsState: StateFlow<List<QuizQuestion>> = _answeredQuestionsState.asStateFlow()

    fun logoutSession() {
        repository.logoutSession()
        _currentUsername.value = ""
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun login(username: String, pass: String): String? {
        val role = repository.login(username, pass)
        if (role != null) _currentUsername.value = username
        return role
    }

    private val _catalogLoading = MutableStateFlow(false)
    val catalogLoading = _catalogLoading.asStateFlow()
    private val _catalogError = MutableStateFlow(false)
    val catalogError = _catalogError.asStateFlow()

    fun retryCatalog() {
        if (_catalogLoading.value) return
        viewModelScope.launch { loadCatalog() }
    }

    private suspend fun loadCatalog() {
        _catalogLoading.value = true
        _catalogError.value = false
        try {
            repository.refresh()
            _progressVersion.value += 1
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            _catalogError.value = true
        } finally {
            _catalogLoading.value = false
        }
    }

    fun loginFromApi(username: String, pass: String, onResult: (String?, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val role = repository.loginFromApi(username, pass)
                _currentUsername.value = username
                _catalogLoading.value = true
                onResult(role, null)
                loadCatalog()
            } catch (error: Exception) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                val detail = error.message?.takeIf { it.isNotBlank() } ?: error.javaClass.simpleName
                onResult(null, detail)
            }
        }
    }

    fun getCurrentStudentProfile(): UserProfile {
        val uname = _currentUsername.value
        val name = when (uname) {
            "alumno2" -> "Benjamín Silva"
            "alumno3" -> "Sofía Morales"
            else -> "Antonia Soto"
        }
        return UserProfile(uname, name, "Estudiante", "6.° A - Estudiante", name.take(2).uppercase())
    }

    fun getCurrentTeacherProfile(): UserProfile {
        val apiProfile = repository.currentProfile()
        val uname = _currentUsername.value
        val name = apiProfile.name.ifBlank { uname }
        return UserProfile(uname, name, "Docente", "Docente conectado a la API", name.take(2).uppercase())
    }

    fun selectSubject(subjectId: String) {
        _selectedSubjectId.value = subjectId
    }

    var quizOrigin: AppScreen = AppScreen.STUDENT_ACTIVITIES
        private set

    fun currentQuizUnit(): UnitItem? =
        repository.getAllUnits().firstOrNull { unit -> unit.quizzes.any { it.id == _currentQuizId.value } }

    fun currentQuizTitle(): String =
        currentQuizUnit()?.quizzes?.firstOrNull { it.id == _currentQuizId.value }?.title ?: "Evaluación"

    fun setCurrentQuizId(quizId: String) = selectQuiz(quizId, AppScreen.STUDENT_ACTIVITIES)

    fun selectQuiz(quizId: String, origin: AppScreen) {
        _currentQuizId.value = quizId
        quizOrigin = origin
        val unit = currentQuizUnit()
        if (origin == AppScreen.UNIT_DETAIL && unit != null) {
            _selectedUnitId.value = unit.id
            _selectedSubjectId.value = unit.subjectId
        }
        val best = unit?.quizzes?.firstOrNull { it.id == quizId }?.best
        _quizResultScore.value = best?.first ?: 0
        _quizTotalQuestions.value = best?.second ?: 0
        _answeredQuestionsState.value = emptyList()
    }

    fun getUnitForSelectedSubject(): List<UnitItem> {
        return repository.getUnitsForSelectedSubject(_selectedSubjectId.value)
    }

    fun getAllUnits(): List<UnitItem> = repository.getAllUnits()

    fun getQuestionsForSelectedSubject(): List<QuizQuestion> {
        return repository.getQuestionsForSelectedSubject(_selectedSubjectId.value)
    }

    suspend fun loadQuestionsForCurrentQuiz() = repository.questionsForQuiz(_currentQuizId.value)

    private fun quizzes() = repository.getAllUnits().flatMap { it.quizzes }
    fun getBestScoresForCurrentUser() = quizzes().mapNotNull { q -> q.best?.let { q.id to it } }.toMap()
    fun getAttemptsLeftForQuiz(id: String) = quizzes().find { it.id == id }?.let { (it.maxAttempts - it.used).coerceAtLeast(0) } ?: 0
    suspend fun currentQuizFeedback() = repository.quizFeedback(_currentQuizId.value)
    fun getAttemptsLeft() = getAttemptsLeftForQuiz(_currentQuizId.value)
    fun canTakeQuiz() = getAttemptsLeft() > 0

    fun submitQuiz(questions: List<QuizQuestion>, done: (String?) -> Unit) {
        if (submitting) return
        val id = _currentQuizId.value
        submitting = true
        viewModelScope.launch {
            try {
                val result = repository.submit(id, questions.associate { it.id to requireNotNull(it.userSelectedIndex) })
                _quizResultScore.value = result.puntaje
                _quizTotalQuestions.value = result.total
                _answeredQuestionsState.value = questions.map { question ->
                    question.copy(correctIndex = result.correctAnswers[question.id] ?: question.correctIndex)
                }
                repository.confirmAttempt(id, result)
                done(null)
                viewModelScope.launch {
                    try {
                        repository.contentIdForQuiz(id)?.let { repository.markProgress(it, "QUIZ", id) }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // The submitted attempt is already saved and remains the source for its result.
                    }
                }
            } catch (e: retrofit2.HttpException) {
                if (e.code() == 403) runCatching { repository.refresh() }
                done(if (e.code() == 403) "Intento no permitido" else "Error al enviar: HTTP ${e.code()}")
            } catch (e: java.io.IOException) {
                done("No se pudo confirmar el envío. Revisa tus intentos antes de reintentar.")
            } finally {
                submitting = false
            }
        }
    }

    fun createContent(id: String?, content: NewContent, done: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { repository.saveContent(id, content) }
            done(result.exceptionOrNull()?.let { it.localizedMessage ?: "Error al guardar" })
        }
    }

    fun createQuiz(id: String, quiz: com.example.appcolegio.data.remote.NewQuiz, done: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { repository.createQuiz(id, quiz) }
            done(result.exceptionOrNull()?.let { it.localizedMessage ?: "Error al guardar" })
        }
    }

    fun defaultProfiles(): List<UserProfile> {
        return repository.defaultProfiles()
    }

    fun getInitialQuestions(): List<QuizQuestion> {
        return repository.getInitialQuestions()
    }

    fun getAssignmentConfig(): AssignmentConfig {
        return _assignmentConfigState.value
    }

    fun updateAssignmentConfig(config: AssignmentConfig) {
        repository.updateAssignmentConfig(config)
        _assignmentConfigState.value = repository.getAssignmentConfig()
    }

    fun getUtpStatus(): UtpApprovalState {
        return _utpStatusState.value
    }

    fun reviewUnit(id: String, status: String, notes: String?, done: (String?) -> Unit) {
        viewModelScope.launch {
            val result = runCatching { repository.review(id, status, notes) }
            if (result.isSuccess) _progressVersion.value += 1
            done(result.exceptionOrNull()?.let { it.localizedMessage ?: "Error al guardar" })
        }
    }

    fun getSubjects(): List<SubjectItem> {
        return repository.getSubjects()
    }

    fun getLearningObjectives(): List<LearningObjective> {
        return repository.getLearningObjectives()
    }

    suspend fun loadTeacherUnits(): List<UnitItem> {
        repository.refresh()
        return repository.getAllUnits()
    }

    suspend fun courseProgress() = repository.courseProgress()
    suspend fun setQuizAttempts(id: String, max: Int) = repository.setAttempts(id, max)
    suspend fun validateReport(id: String) = repository.validateReport(id)
    suspend fun downloadReport(id: String) = repository.downloadReport(id)
}
